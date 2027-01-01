package io.github.khaledbahaaeldin.emberbyte.ui.design.text

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * User-visible text that is not yet a String: a resource id plus its arguments.
 *
 * Code that is not a composable (mappers, ViewModels, notification builders) returns a [UiText]
 * and the UI turns it into a String when it draws, so the words follow the language that is
 * active at that moment and a retained ViewModel never holds stale text. Arguments may be
 * numbers, Strings or other [UiText]s. This is the only way non-composable code produces text.
 */
@Immutable
sealed interface UiText {

    fun resolve(resources: Resources): String

    /** Text that is already final and is not translated: a user-entered name, a package name. */
    @Immutable
    data class Raw(val value: String) : UiText {
        override fun resolve(resources: Resources): String = value
    }

    @Immutable
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText {
        override fun resolve(resources: Resources): String =
            if (args.isEmpty()) resources.getString(id) else resources.getString(id, *resolveArgs(args, resources))
    }

    @Immutable
    data class Plural(@PluralsRes val id: Int, val quantity: Int, val args: List<Any> = emptyList()) : UiText {
        override fun resolve(resources: Resources): String =
            resources.getQuantityString(id, quantity, *resolveArgs(args, resources))
    }

    /** Several pieces joined in order with no separator; each piece is resolved on its own. */
    @Immutable
    data class Joined(val parts: List<UiText>) : UiText {
        override fun resolve(resources: Resources): String = parts.joinToString("") { it.resolve(resources) }
    }

    companion object {
        fun raw(value: String): UiText = Raw(value)
        fun res(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
        fun plural(@PluralsRes id: Int, quantity: Int, vararg args: Any): UiText = Plural(id, quantity, args.toList())
        fun joined(vararg parts: UiText): UiText = Joined(parts.toList())
    }
}

private fun resolveArgs(args: List<Any>, resources: Resources): Array<Any> =
    Array(args.size) { i -> (args[i] as? UiText)?.resolve(resources) ?: args[i] }

/** Resolves in composition; reads the configuration so a language change redraws the text. */
@Composable
fun UiText.asString(): String {
    LocalConfiguration.current
    return resolve(LocalContext.current.resources)
}
