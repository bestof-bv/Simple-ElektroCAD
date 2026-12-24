package com.simpleelektrocad.core.i18n

/** Languages of the user interface. The drawings themselves stay in Dutch (Belgian practice). */
enum class Lang(val code: String, val native: String) {
    RU("ru", "Русский"), NL("nl", "Nederlands"), FR("fr", "Français"), EN("en", "English");

    companion object {
        fun of(code: String?): Lang? = entries.firstOrNull { it.code == code?.lowercase()?.take(2) }

        /** The language of the system if the app has it, else English. */
        fun system(): Lang = of(java.util.Locale.getDefault().language) ?: EN
    }
}

/**
 * Interface texts. The Russian text is the key; [table] holds its Dutch, French and English translation
 * (resources/i18n/texts.tsv: ru, nl, fr, en separated by tabs; "\n" for a line break; {0}, {1}… for values).
 */
object I18n {
    @Volatile var lang: Lang = Lang.RU

    private val table: Map<String, List<String>> by lazy { load() }

    private fun load(): Map<String, List<String>> {
        val text = I18n::class.java.getResourceAsStream("/i18n/texts.tsv")?.bufferedReader(Charsets.UTF_8)?.readText() ?: return emptyMap()
        return text.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split('\t').map { it.replace("\\n", "\n").replace("\\t", "\t") } }
            .filter { it.size >= 4 }
            .associate { it[0] to it.subList(1, 4) }
    }

    /** Every key of the table with its translations (tests). */
    fun entries(): Map<String, List<String>> = table

    /** The text of [ru] in the current language; untranslated texts stay as they are. */
    fun text(ru: String, l: Lang = lang): String {
        if (l == Lang.RU) return ru
        val row = table[ru] ?: return ru
        return row[l.ordinal - 1].ifEmpty { ru }
    }

    fun format(pattern: String, args: Array<out Any?>): String {
        if (args.isEmpty()) return pattern
        var s = pattern
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a?.toString() ?: "null") }
        return s
    }
}

/** [ru] translated to the interface language, with {0}, {1}… replaced by [args]. */
fun tr(ru: String, vararg args: Any?): String = I18n.format(I18n.text(ru), args)
