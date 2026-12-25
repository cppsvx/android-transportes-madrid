@file:OptIn(ExperimentalMaterial3Api::class)

package com.vxmad.transport.core.designsystem.component

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme

/**
 * Adds pull to refresh, with its indicator, to [content], which must scroll vertically.
 *
 * TalkBack users cannot pull, so the screen also needs another way to refresh.
 */
@Composable
fun RefreshableContent(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    RefreshableContent(isRefreshing, onRefresh, rememberPullToRefreshState(), modifier, content)
}

@Composable
private fun RefreshableContent(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    state: PullToRefreshState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        content = content,
    )
}

/** The indicator slides in with an animation, which a static preview does not run. Here it is already in place. */
private object IndicatorInPlace : PullToRefreshState {
    override val distanceFraction = 1f
    override val isAnimating = false

    override suspend fun animateToThreshold() = Unit

    override suspend fun animateToHidden() = Unit

    override suspend fun snapTo(targetValue: Float) = Unit
}

@ThemePreviews
@Composable
private fun RefreshableContentPreview() {
    TransporteMadridTheme {
        Surface {
            RefreshableContent(isRefreshing = true, onRefresh = {}, state = IndicatorInPlace) {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    listOf("Sol", "Atocha", "Nuevos Ministerios", "Chamartín").forEach { ListCell(title = it) }
                }
            }
        }
    }
}
