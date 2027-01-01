package io.github.khaledbahaaeldin.emberbyte.ui.design.tiles

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ForceLtr
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.formatBytes
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.ForecastUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.NetworkKindUi
import io.github.khaledbahaaeldin.emberbyte.ui.design.number.MorphingNumber
import io.github.khaledbahaaeldin.emberbyte.ui.design.shapes.Corner
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.R
import androidx.compose.ui.res.stringResource

@Composable
fun SpeedTile(
    rxBps: Long,
    txBps: Long,
    network: NetworkKindUi?,
    units: ByteUnits,
    modifier: Modifier = Modifier,
    corner: Corner? = Corner.BottomStart,
) {
    val palette = LocalEmberbytePalette.current
    val networkLabel = when (network) {
        NetworkKindUi.Wifi -> stringResource(R.string.design_wi_fi)
        NetworkKindUi.Mobile -> stringResource(R.string.design_mobile)
        null -> stringResource(R.string.design_offline)
    }
    val down = formatBytes(rxBps, units)
    val up = formatBytes(txBps, units)
    BentoTile(
        title = stringResource(R.string.design_live_network, networkLabel),
        modifier = modifier.fillMaxHeight(),
        container = TileContainer.Standard,
        corner = corner,
    ) {
        if (network == null) {
            Text(stringResource(R.string.design_no_connection), style = MaterialTheme.typography.headlineSmall, color = palette.text)
        } else {
            ForceLtr {
                MorphingNumber(
                    value = down.value,
                    unit = "${down.unit}/s",
                    prefix = "↓ ",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.text,
                )
                MorphingNumber(
                    value = up.value,
                    unit = "${up.unit}/s",
                    prefix = "↑ ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
        }
    }
}

@Composable
fun ForecastTile(
    model: ForecastUi,
    modifier: Modifier = Modifier,
    corner: Corner? = Corner.TopStart,
    container: TileContainer = TileContainer.Standard,
) {
    val palette = LocalEmberbytePalette.current
    BentoTile(
        title = stringResource(R.string.design_forecast),
        modifier = modifier.fillMaxHeight(),
        container = container,
        corner = corner,
    ) {
        ForceLtr {
            Text(model.headline, style = MaterialTheme.typography.headlineLarge, color = palette.text)
            Text(model.detail, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        }
    }
}

@Composable
fun EstimatedBadge(modifier: Modifier = Modifier) {
    val palette = LocalEmberbytePalette.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = palette.warn,
        contentColor = palette.onWarn,
    ) {
        Text(
            stringResource(R.string.design_estimated),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
