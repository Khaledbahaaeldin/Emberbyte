package io.github.khaledbahaaeldin.emberbyte.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.AppsType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette

/** Under an app that is over its budget: one tap to the Android page that can cut it off. */
@Composable
internal fun RestrictStrip(packageName: String, needsHint: Boolean, onRestrict: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalEmberbytePalette.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        TextButton(
            onClick = onRestrict,
            modifier = Modifier.heightIn(min = 48.dp).testTag("apps_restrict_$packageName"),
        ) {
            Text(stringResource(R.string.detail_restrict_in_settings), style = EmberbyteType.grotesk(AppsType.RowSub, 700), color = palette.text)
        }
        if (needsHint) {
            Text(stringResource(R.string.restrict_hint_mobile_data), style = EmberbyteType.grotesk(AppsType.RowSub, 500), color = palette.muted)
        }
    }
}
