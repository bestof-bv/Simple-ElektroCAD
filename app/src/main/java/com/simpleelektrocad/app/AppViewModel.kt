package com.simpleelektrocad.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.simpleelektrocad.core.ai.ClaudeAssistant
import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.duplicate
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.shift
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.rules.Finding
import com.simpleelektrocad.core.rules.RuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val file = File(app.filesDir, "project.json")
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _project = MutableStateFlow(load())
    val project: StateFlow<Project> = _project.asStateFlow()

    val findings: StateFlow<List<Finding>> = _project
        .map { RuleEngine.check(it.root) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RuleEngine.check(_project.value.root))

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected.asStateFlow()

    private val undoStack = ArrayDeque<Project>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _apiKey = MutableStateFlow(prefs.getString("anthropic_api_key", "") ?: "")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    data class AiState(val busy: Boolean = false, val message: String = "", val isError: Boolean = false)
    private val _ai = MutableStateFlow(AiState())
    val ai: StateFlow<AiState> = _ai.asStateFlow()

    // ------------------------------------------------------------------ persistence

    private fun load(): Project = runCatching { ProjectJson.decode(file.readText()) }.getOrElse { Project() }

    private fun save(p: Project) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { file.writeText(ProjectJson.encode(p)) } }
    }

    private fun commit(p: Project) {
        undoStack.addLast(_project.value)
        while (undoStack.size > 50) undoStack.removeFirst()
        _canUndo.value = true
        _project.value = p
        save(p)
    }

    private fun editRoot(f: (Block) -> Block) {
        val p = _project.value
        val r = f(p.root)
        if (r != p.root) commit(p.copy(root = r))
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        _canUndo.value = undoStack.isNotEmpty()
        _project.value = prev
        save(prev)
    }

    // ------------------------------------------------------------------ editing

    fun select(id: String?) { _selected.value = id }

    fun selectedBlock(): Block? = _selected.value?.let { _project.value.root.find(it) }

    fun addChild(parentId: String, type: BlockType) {
        val b = Block.create(type)
        editRoot { it.insert(parentId, b) }
        _selected.value = b.id
    }

    fun updateBlock(b: Block) = editRoot { root -> root.update(b.id) { old -> b.copy(children = old.children) } }

    fun delete(id: String) {
        if (id == _project.value.root.id) return
        editRoot { it.remove(id) }
        if (_selected.value == id) _selected.value = null
    }

    fun shift(id: String, delta: Int) = editRoot { it.shift(id, delta) }
    fun duplicate(id: String) = editRoot { it.duplicate(id) }

    fun rename(name: String, address: String, installer: String) {
        commit(_project.value.copy(name = name, address = address, installer = installer))
    }

    fun newProject() {
        commit(Project())
        _selected.value = null
    }

    fun importJson(text: String): Boolean = runCatching {
        commit(ProjectJson.decode(text)); _selected.value = null
    }.isSuccess

    fun exportJson(): String = ProjectJson.encode(_project.value)

    // ------------------------------------------------------------------ AI: rules

    fun applyFix(f: Finding) {
        val fix = f.fix ?: return
        editRoot(fix.apply)
    }

    fun autoFixAll() = editRoot { RuleEngine.autoFix(it) }

    // ------------------------------------------------------------------ AI: generation

    fun generateOffline(text: String) {
        val r = TextParser.parse(text)
        if (r.spec.rooms.isEmpty()) {
            _ai.value = AiState(message = "Не удалось распознать ни одного элемента. Пример: «Кухня: 6 розеток, плита; Ванная: 2 светильника».", isError = true)
            return
        }
        val root = SchemaGenerator.generate(r.spec)
        commit(_project.value.copy(root = root))
        val rooms = r.spec.rooms.joinToString { "${it.name} (${it.items.sumOf { i -> i.count }})" }
        val skipped = if (r.unrecognized.isNotEmpty()) "\nНе распознано: ${r.unrecognized.joinToString("; ")}" else ""
        _ai.value = AiState(message = "Схема собрана офлайн. Помещения: $rooms.$skipped")
    }

    fun setApiKey(key: String) {
        _apiKey.value = key.trim()
        prefs.edit().putString("anthropic_api_key", key.trim()).apply()
    }

    private fun withAssistant(block: (ClaudeAssistant) -> Unit) {
        val key = _apiKey.value
        if (key.isBlank()) {
            _ai.value = AiState(message = "Укажите ключ Anthropic API в настройках.", isError = true); return
        }
        _ai.value = AiState(busy = true, message = "Claude думает…")
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ClaudeAssistant(key).use(block) }
            } catch (e: Exception) {
                _ai.value = AiState(message = "Ошибка Claude: ${e.message ?: e.javaClass.simpleName}", isError = true)
            }
        }
    }

    fun generateWithClaude(text: String) = withAssistant { a ->
        val d = a.designFromDescription(text)
        val root = SchemaGenerator.generate(d.spec)
        viewModelScope.launch {
            commit(_project.value.copy(root = root))
            _ai.value = AiState(message = "Схема собрана с помощью Claude.\n${d.notes}".trim())
        }
    }

    fun reviewWithClaude(question: String) = withAssistant { a ->
        val text = a.review(_project.value, findings.value, question)
        _ai.value = AiState(message = text)
    }
}
