package io.github.khaledbahaaeldin.emberbyte.i18n

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import org.robolectric.RuntimeEnvironment

/** The English text of a [UiText]; tests that assert words use it so they keep checking the shipped sentences. Needs a Robolectric runner. */
fun UiText.en(): String = resolve(RuntimeEnvironment.getApplication().resources)

/** The English text of a nullable [UiText], or null. */
fun UiText?.enOrNull(): String? = this?.en()
