package com.example.game.core

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Pure-JVM-safe text abstraction for simulation toasts and context prompts.
 * Resolves via Android string resources in Compose while keeping JVM unit tests decoupled from Context.
 */
sealed interface UiText {
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList(),
        val fallback: String = "",
    ) : UiText

    data class Literal(val value: String) : UiText
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Resource -> if (args.isEmpty()) {
        stringResource(resId)
    } else {
        stringResource(resId, *args.toTypedArray())
    }
    is UiText.Literal -> value
}

fun UiText.fallbackText(): String = when (this) {
    is UiText.Resource -> fallback
    is UiText.Literal -> value
}
