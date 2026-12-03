package io.appfactory.fretpulse.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class Dynamic(val value: String) : UiText

    data class Resource(@StringRes val resId: Int, val args: List<Any> = emptyList()) : UiText {
        constructor(@StringRes resId: Int, vararg args: Any) : this(resId, args.toList())
    }

    @Composable
    fun asString(): String = when (this) {
        is Dynamic -> value
        is Resource ->
            if (args.isEmpty()) {
                stringResource(resId)
            } else {
                @Suppress("SpreadOperator")
                stringResource(resId, *args.toTypedArray())
            }
    }

    fun resolve(context: Context): String = when (this) {
        is Dynamic -> value
        is Resource ->
            if (args.isEmpty()) {
                context.getString(resId)
            } else {
                @Suppress("SpreadOperator")
                context.getString(resId, *args.toTypedArray())
            }
    }
}
