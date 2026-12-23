package com.gleaped.italianlearning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gleaped.italianlearning.ui.theme.LocalUiStyle
import com.gleaped.italianlearning.ui.theme.Majorca
import com.gleaped.italianlearning.data.settings.UiStyle

/** True on a step of the day's session, where the session strip is the header and a screen's own bar stays plain. */
val LocalOnSessionStep = staticCompositionLocalOf { false }

/** The one header of the app: blue with a terracotta rule in the Majorca look, so every screen belongs to the same place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItalianoTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val dressed = LocalUiStyle.current == UiStyle.MAJORCA && !LocalOnSessionStep.current
    Column {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = if (dressed) {
                TopAppBarDefaults.topAppBarColors(
                    containerColor = Majorca.Blue,
                    titleContentColor = Majorca.Cream,
                    actionIconContentColor = Majorca.Cream,
                    navigationIconContentColor = Majorca.Cream,
                )
            } else {
                TopAppBarDefaults.topAppBarColors()
            },
        )
        // Terracotta rule under the blue header, like a tile border.
        if (dressed) Box(Modifier.fillMaxWidth().height(5.dp).background(Majorca.Terracotta))
    }
}
