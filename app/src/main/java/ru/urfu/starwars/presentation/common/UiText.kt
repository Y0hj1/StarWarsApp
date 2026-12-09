package ru.urfu.starwars.presentation.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Текст для UI, который ViewModel отдаёт экрану.
 * ViewModel решает, какую строку показать и с какими аргументами, а сами тексты лежат в strings.xml:
 * так во ViewModel не нужен Context, а строки можно перевести или поменять без правки кода.
 */
sealed interface UiText {

    /** Текст, введённый пользователем или пришедший из данных, — показываем как есть. */
    data class Plain(val value: String) : UiText

    /** Строка из ресурсов с аргументами для форматирования. */
    data class Resource(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Resource(id, args.toList())

fun UiText.asString(context: Context): String = when (this) {
    is UiText.Plain -> value
    is UiText.Resource -> context.getString(id, *args.toTypedArray())
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Plain -> value
    is UiText.Resource -> stringResource(id, *args.toTypedArray())
}
