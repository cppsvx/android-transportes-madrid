package com.vxmad.transport.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.core.designsystem.theme.ThemePreviews
import com.vxmad.transport.core.designsystem.theme.TransporteMadridTheme
import com.vxmad.transport.ui.DataCredits

/** The introduction of the first start, one [OnboardingPage] after another. Skipping it calls [onFinish] too. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit, modifier: Modifier = Modifier) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = index > 0) { index-- }
    OnboardingContent(
        index = index,
        onSkip = onFinish,
        onNext = { if (index < OnboardingPage.entries.lastIndex) index++ else onFinish() },
        modifier = modifier,
    )
}

@Composable
private fun OnboardingContent(index: Int, onSkip: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val page = OnboardingPage.entries[index]
    val isLast = index == OnboardingPage.entries.lastIndex
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            // Each page starts at its top.
            key(page) {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) { Page(page, index) }
            }
            // With a large text, the buttons are one above the other.
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(Spacing.medium),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!isLast) {
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.onboarding_skip)) }
                }
                Button(onClick = onNext) {
                    Text(stringResource(if (isLast) R.string.onboarding_start else R.string.onboarding_next))
                }
            }
        }
    }
}

@Composable
private fun Page(page: OnboardingPage, index: Int) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.large, vertical = Spacing.extraLarge),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Icon(
            painter = painterResource(page.iconRes),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.onboarding_step, index + 1, OnboardingPage.entries.size),
            // TalkBack says that the page changed.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = stringResource(page.titleRes),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(text = stringResource(page.textRes), style = MaterialTheme.typography.bodyLarge)
    }
    if (page == OnboardingPage.DATA) DataCredits(Modifier.padding(horizontal = Spacing.small))
}

@ThemePreviews
@Composable
private fun OnboardingPreview() {
    TransporteMadridTheme { OnboardingContent(index = 0, onSkip = {}, onNext = {}) }
}

@ThemePreviews
@Composable
private fun OnboardingDataPreview() {
    TransporteMadridTheme { OnboardingContent(index = OnboardingPage.DATA.ordinal, onSkip = {}, onNext = {}) }
}
