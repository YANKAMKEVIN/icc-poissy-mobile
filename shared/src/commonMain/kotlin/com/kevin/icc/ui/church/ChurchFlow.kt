package com.kevin.icc.ui.church

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kevin.icc.core.platform.PlatformBackHandler
import com.kevin.icc.core.platform.PlatformWebView
import com.kevin.icc.core.platform.WebViewState
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.navigation.AppTab
import com.kevin.icc.ui.theme.IccColors
import io.github.aakira.napier.Napier
import iccmobile.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * « Église » tab: the site's sections that have no mobile API yet, opened in a web view
 * (same login as the app, typed once on the site's own login page).
 *
 * @param nativeTabs the user's tabs: site links to a screen the app has natively switch to it.
 * @param onPageOpenChange true while a page is shown, so the root hides its own app bar.
 */
@Composable
fun ChurchFlow(
    nativeTabs: List<AppTab>,
    onOpenNativeTab: (AppTab) -> Unit,
    onPageOpenChange: (Boolean) -> Unit
) {
    var openPath by rememberSaveable { mutableStateOf<String?>(null) }
    val section = openPath?.let { path -> churchSectionGroups.flatMap { it.sections }.firstOrNull { it.path == path } }

    // Leaving the tab with a page open must give the root its app bar back.
    val pageOpenChange by rememberUpdatedState(onPageOpenChange)
    DisposableEffect(Unit) { onDispose { pageOpenChange(false) } }

    fun close() {
        openPath = null
        onPageOpenChange(false)
    }

    AnimatedContent(
        targetState = section,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "church"
    ) { current ->
        if (current == null) {
            ChurchSectionList(onOpen = {
                openPath = it.path
                onPageOpenChange(true)
            })
        } else {
            ChurchWebPage(
                section = current,
                nativeTabs = nativeTabs,
                onOpenNativeTab = { tab ->
                    close()
                    onOpenNativeTab(tab)
                },
                onClose = ::close
            )
        }
    }
}

@Composable
private fun ChurchSectionList(onOpen: (ChurchSection) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp,
            bottom = if (isIOS) 108.dp else 16.dp // clear the floating iOS tab bar
        )
    ) {
        item {
            Text(
                stringResource(Res.string.church_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
            )
        }
        items(churchSectionGroups, key = { it.titleRes.key }) { group ->
            Column {
                SectionHeader(stringResource(group.titleRes))
                SectionCard {
                    group.sections.forEachIndexed { index, section ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 52.dp))
                        SectionRow(section, onClick = { onOpen(section) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ChurchWebPage(
    section: ChurchSection,
    nativeTabs: List<AppTab>,
    onOpenNativeTab: (AppTab) -> Unit,
    onClose: () -> Unit
) {
    val state = remember(section.path) { WebViewState() }
    val uriHandler = LocalUriHandler.current
    val autofill = koinInject<SiteAutofill>()
    val autofillTitle = stringResource(Res.string.web_autofill_title)
    val autofillSubtitle = stringResource(Res.string.web_autofill_subtitle)

    // On the site's login page, sign in with the app account after a biometric check.
    LaunchedEffect(state, state.finishedLoads) {
        if (state.finishedLoads == 0) return@LaunchedEffect
        autofill.onPageLoaded(state.currentUrl, autofillTitle, autofillSubtitle)
            ?.let(state::evaluateJavascript)
    }

    // System back walks the site's history first, then returns to the section list.
    PlatformBackHandler {
        if (state.canGoBack) state.goBack() else onClose()
    }

    Column(
        Modifier.fillMaxSize().padding(bottom = if (isIOS) 108.dp else 0.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (state.canGoBack) state.goBack() else onClose() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.action_back))
            }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    stringResource(section.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "iccpoissy.fr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = state::reload) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(Res.string.web_reload))
            }
            IconButton(onClick = { openExternally(uriHandler, state.currentUrl ?: section.url) }) {
                Icon(Icons.Outlined.OpenInBrowser, contentDescription = stringResource(Res.string.web_open_browser))
            }
        }
        AnimatedVisibility(visible = state.isLoading, enter = fadeIn(), exit = fadeOut()) {
            LinearProgressIndicator(
                progress = { state.progress.coerceIn(0.05f, 1f) },
                color = IccColors.Blue,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PlatformWebView(
                url = section.url,
                state = state,
                shouldIntercept = { url ->
                    when (val action = WebLinkPolicy.decide(url, nativeTabs)) {
                        WebLinkAction.Load -> false
                        WebLinkAction.External -> { openExternally(uriHandler, url); true }
                        is WebLinkAction.Native -> { onOpenNativeTab(action.tab); true }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (state.errorMessage != null) {
                ErrorState(
                    message = stringResource(Res.string.web_error),
                    onRetry = state::reload,
                    modifier = Modifier.background(MaterialTheme.colorScheme.background)
                )
            }
        }
    }
}

private fun openExternally(uriHandler: androidx.compose.ui.platform.UriHandler, url: String) {
    runCatching { uriHandler.openUri(url) }
        .onFailure { Napier.w("cannot open $url", it, tag = "Church") }
}

// Same grouped-list style as the Profile screen.

@Composable
private fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) { content() }
}

@Composable
private fun SectionRow(section: ChurchSection, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(section.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(section.titleRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
    }
}
