package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.LocalPlatform
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.pro.ProStatus

private fun ProStatus.money(amount: String) = (if (currency == "EUR") "€ " else "$currency ") + amount.replace('.', ',')

/** "€ 9,99 excl. BTW per month" from the plan the server announces. */
fun ProStatus.priceText(): String {
    if (price.isBlank()) return ""
    val per = when (interval.trim()) {
        "1 month" -> tr("в месяц")
        "12 months", "1 year" -> tr("в год")
        else -> interval
    }
    return if (priceExcl.isBlank()) "${money(price)} $per" else tr("{0} без BTW {1}", money(priceExcl), per)
}

/** "€ 12,09 incl. 21% BTW", the amount Mollie charges. */
fun ProStatus.grossText(): String =
    if (priceExcl.isBlank() || price.isBlank()) "" else tr("к оплате {0} с BTW {1}%", money(price), vatRate)


/** 2027-01-21T10:00:00Z -> 21.01.2027 */
fun isoDate(iso: String?): String = iso?.take(10)?.split('-')?.takeIf { it.size == 3 }?.let { (y, m, d) -> "$d.$m.$y" } ?: ""

/** What PRO adds, for the dialog and the AI tab. */
fun proPitch(): String =
    tr("PRO добавляет ИИ: сборку схемы из описания, схему щита по фото и анализ схемы. ") +
        tr("Ключ API не нужен — ИИ работает через сервер Simple ElektroCAD, пока подписка активна. ") +
        tr("Схема, план, щит, проверка AREI и печать остаются бесплатными.")

@Composable
fun ProDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val ui = LocalPlatform.current
    val st = pro.status
    var email by remember { mutableStateOf(st.email) }
    var code by remember { mutableStateOf("") }
    var confirmCancel by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Simple ElektroCAD PRO") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(proPitch(), style = MaterialTheme.typography.bodySmall)
                if (st.priceText().isNotBlank()) Text(st.priceText(), style = MaterialTheme.typography.titleMedium)
                if (st.grossText().isNotBlank()) Text(st.grossText(), style = MaterialTheme.typography.labelSmall, color = Tokens.Muted)
                when {
                    !pro.configured -> Text(tr("PRO пока недоступна в этой версии программы."), color = MaterialTheme.colorScheme.error)

                    !st.signedIn && pro.codeSentTo.isBlank() -> {
                        Text(tr("Войдите по e-mail: мы пришлём код из 6 цифр. Пароль не нужен."), style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            email, { email = it }, label = { Text("E-mail") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                        Button(onClick = { vm.proSendCode(email) }, enabled = !pro.busy && email.contains('@')) { Text(tr("Получить код")) }
                    }

                    !st.signedIn -> {
                        Text(tr("Введите код из письма, отправленного на {0}.", pro.codeSentTo), style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            code, { code = it.filter(Char::isDigit).take(8) }, label = { Text(tr("Код")) }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        )
                        Button(onClick = { vm.proVerify(code) }, enabled = !pro.busy && code.length >= 6) { Text(tr("Войти")) }
                        TextButton(onClick = { code = ""; vm.proCancelCode() }) { Text(tr("Другой e-mail")) }
                    }

                    else -> {
                        Text(tr("Вход: {0}", st.email), style = MaterialTheme.typography.bodyMedium)
                        val line = when {
                            st.active && st.renews -> tr("PRO активна, следующее продление {0}.", isoDate(st.until))
                            st.active -> tr("PRO активна до {0}, без продления.", isoDate(st.until))
                            st.status == "past_due" -> tr("Платёж не прошёл. Оформите PRO снова.")
                            st.status == "pending" -> tr("Оплата ещё не подтверждена. Нажмите «Обновить статус» через минуту.")
                            else -> tr("PRO не активна.")
                        }
                        Text(line, color = if (st.active) Tokens.Success else MaterialTheme.colorScheme.onSurface)
                        if (st.active) Text(tr("ИИ в этом месяце: {0} токенов", "%,d".format(st.aiTokens).replace(',', '\u00A0')), style = MaterialTheme.typography.bodySmall)
                        if (!st.active || !st.renews) Button(onClick = { vm.proCheckout(ui::openUrl) }, enabled = !pro.busy) {
                            Text(tr("Оформить PRO") + (st.priceText().takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
                        }
                        OutlinedButton(onClick = { vm.refreshPro(quiet = false) }, enabled = !pro.busy) { Text(tr("Обновить статус")) }
                        if (st.active && st.renews) {
                            if (!confirmCancel) TextButton(onClick = { confirmCancel = true }) { Text(tr("Отменить подписку")) }
                            else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr("Отменить? PRO будет работать до {0}.", isoDate(st.until)), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { confirmCancel = false; vm.proCancel() }) { Text(tr("Да, отменить"), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        TextButton(onClick = { vm.proSignOut() }, enabled = !pro.busy) { Text(tr("Выйти")) }
                    }
                }
                if (pro.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (pro.message.isNotBlank()) Text(
                    pro.message, style = MaterialTheme.typography.bodySmall,
                    color = if (pro.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(tr("Оплата через Mollie (Bancontact, iDEAL, карта). Подписку можно отменить здесь в любой момент."), style = MaterialTheme.typography.labelSmall, color = Tokens.Muted)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Закрыть")) } },
    )
}
