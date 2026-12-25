package io.github.khaledbahaaeldin.emberbyte.nav

import androidx.compose.runtime.Composable
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import io.github.khaledbahaaeldin.emberbyte.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import io.github.khaledbahaaeldin.emberbyte.ui.design.navbar.NavAccent
import io.github.khaledbahaaeldin.emberbyte.ui.design.navbar.NavBarItem

enum class Destination(val id: String, val route: String, @StringRes private val labelRes: Int, private val accent: NavAccent) {
    Home("home", "home", R.string.nav_home, NavAccent.Primary),
    Apps("apps", "apps", R.string.nav_apps, NavAccent.Tertiary),
    Plans("plans", "plans", R.string.nav_plans, NavAccent.Secondary),
    ;

    @Composable
    fun toNavBarItem(): NavBarItem = NavBarItem(
        id = id,
        label = stringResource(labelRes),
        accent = accent,
        icon = when (this) {
            Home -> Icons.Rounded.Home
            Apps -> Icons.Rounded.Apps
            Plans -> Icons.Rounded.AccountBalanceWallet
        },
    )

    companion object {
        fun fromRoute(route: String?): Destination =
            entries.firstOrNull { route == it.route || route?.startsWith(it.route + "/") == true } ?: Home
        fun fromId(id: String): Destination = entries.first { it.id == id }
    }
}
