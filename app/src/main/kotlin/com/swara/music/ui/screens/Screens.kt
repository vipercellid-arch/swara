// Screens.kt

package com.swara.music.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.swara.music.R

@Immutable
sealed class Screens(
    @StringRes val titleId: Int,
    val iconIdInactive: Int,
    val iconIdActive: Int,
    val route: String,
) {
    object Home : Screens(
        titleId = R.string.home,
        iconIdInactive = R.drawable.ic_ph_house_regular,
        iconIdActive = R.drawable.ic_ph_house_fill,
        route = "home"
    )

    object Search : Screens(
        titleId = R.string.search,
        iconIdInactive = R.drawable.ic_ph_magnifying_glass_regular,
        iconIdActive = R.drawable.ic_ph_magnifying_glass_fill,
        route = "search_input"
    )

    object Library : Screens(
        titleId = R.string.your_library,
        iconIdInactive = R.drawable.ic_ph_books_regular,
        iconIdActive = R.drawable.ic_ph_books_fill,
        route = "library"
    )

    object Settings : Screens(
        titleId = R.string.settings,
        iconIdInactive = R.drawable.nav_mochy_outline,
        iconIdActive = R.drawable.nav_mochy_filled,
        route = "settings"
    )

    companion object {
        val MainScreens = listOf(Home, Search, Library, Settings)
    }
}

enum class NavigationTab {
    HOME, SEARCH
}

enum class DarkMode {
    AUTO, ON, OFF
}

enum class LyricsPosition {
    LEFT, CENTER, RIGHT
}

enum class OptionStats {
    WEEKS, MONTHS, YEARS, CONTINUOUS
}
