package com.kevin.icc.ui.root

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.testTag
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.core.platform.PlatformBackHandler
import androidx.compose.material.icons.outlined.Lock
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.TestTags
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.ui.components.GlassContainer
import com.kevin.icc.ui.attendance.AttendanceFlow
import com.kevin.icc.ui.attendance.StatsFlow
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.AppIcon
import com.kevin.icc.ui.components.Avatar
import com.kevin.icc.ui.components.pushTransform
import com.kevin.icc.ui.profile.ProfileScreen
import com.kevin.icc.ui.navette.admin.AdminShuttlesScreen
import com.kevin.icc.ui.navette.driver.DriverScreen
import com.kevin.icc.ui.navette.passenger.PassengerScreen
import com.kevin.icc.ui.navigation.AppTab
import com.kevin.icc.ui.navigation.availableTabs
import com.kevin.icc.ui.theme.IccColors
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.jetbrains.compose.resources.pluralStringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen(
    session: AuthSession,
    onLogout: () -> Unit,
    viewModel: RootViewModel = koinViewModel()
) {
    val tabs = remember(session) { availableTabs(session) }
    // In prod a user may end up with no tabs (Navette hidden + no capability): show a stub, not a crash.
    if (tabs.isEmpty()) {
        NoAccessScreen(onLogout = onLogout)
        return
    }
    var selected by remember(tabs) { mutableStateOf(tabs.first()) }
    // Check-in is a full-screen (scan) experience: hide the app bar + tab bar while it's open.
    var immersive by remember { mutableStateOf(false) }
    val pendingScans by viewModel.pendingScans.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val lastSyncAttempt by viewModel.lastSyncAttempt.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    var showSync by remember { mutableStateOf(false) }
    // Nothing left to send: the sheet has no reason to stay open.
    LaunchedEffect(pendingScans) { if (pendingScans == 0) showSync = false }
    val biometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    val scanSoundEnabled by viewModel.isScanSoundEnabled.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    var showProfile by remember { mutableStateOf(false) }

    // The profile slides in and out like the Affluence steps, instead of replacing the screen at once.
    AnimatedContent(
        targetState = showProfile,
        transitionSpec = { pushTransform(forward = targetState) },
        label = "profile"
    ) { profileOpen ->
        if (profileOpen) {
            ProfileScreen(
                session = session,
                biometricEnabled = biometricEnabled,
                onToggleBiometric = viewModel::toggleBiometric,
                scanSoundEnabled = scanSoundEnabled,
                onToggleScanSound = viewModel::toggleScanSound,
                themeMode = themeMode,
                onThemeModeChange = viewModel::setThemeMode,
                onLogout = onLogout,
                onBack = { showProfile = false }
            )
            return@AnimatedContent
        }

        // From a secondary tab, system back returns to the first tab rather than leaving the app.
        // (Deeper flows like the check-in scan register their own BackHandler and take precedence.)
        PlatformBackHandler(enabled = !immersive && tabs.size > 1 && selected != tabs.first()) {
            selected = tabs.first()
        }

        if (showSync) {
            PendingScansSheet(
                count = pendingScans,
                syncing = syncing,
                lastAttempt = lastSyncAttempt,
                isConnected = isConnected,
                onSendNow = viewModel::sendPendingScans,
                onDismiss = { showSync = false }
            )
        }

        Scaffold(
            topBar = {
                if (!immersive) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(titleResFor(selected)), fontWeight = FontWeight.Black)
                                AnimatedVisibility(
                                    visible = pendingScans > 0,
                                    enter = fadeIn() + expandHorizontally(),
                                    exit = fadeOut() + shrinkHorizontally()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(start = 12.dp)
                                            .clip(CircleShape)
                                            .background(IccColors.Gold.copy(alpha = 0.15f))
                                            .clickable { showSync = true }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag(TestTags.SYNC_BADGE),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SyncIcon(spinning = syncing, sizeDp = 16)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            pendingScans.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = IccColors.Gold
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { showProfile = true }) {
                                Avatar(url = session.user.avatar, name = session.user.displayName, sizeDp = 34)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors()
                    )
                }
            },
            bottomBar = {
                // Android keeps an opaque Material NavigationBar. iOS uses a translucent glass bar
                // overlaid over the content (below) so the content shows through it.
                if (!immersive && tabs.size > 1 && !isIOS) {
                    NavigationBar(Modifier.testTag(TestTags.TAB_BAR)) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selected == tab,
                                onClick = { selected = tab },
                                icon = { AppIcon(glyphFor(tab), tint = LocalContentColor.current, sizeDp = 24) },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }
            },
            // iOS: let the content flow to the very bottom so it shows through the glass bar.
            contentWindowInsets = if (isIOS) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                Box(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = selected,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab"
                    ) { targetSelected ->
                        when (targetSelected) {
                            AppTab.Passenger -> PassengerScreen()
                            AppTab.Driver -> DriverScreen()
                            AppTab.AdminShuttles -> AdminShuttlesScreen()
                            AppTab.Attendance -> AttendanceFlow(
                                capabilities = session.capabilities,
                                onImmersiveChange = {
                                    immersive = it
                                    viewModel.setScannerOpen(it)
                                }
                            )
                            AppTab.Stats -> StatsFlow()
                        }
                    }
                }
                // iOS translucent (Liquid-Glass-like) tab bar over the content.
                if (!immersive && tabs.size > 1 && isIOS) {
                    IosTabBar(
                        tabs = tabs,
                        selected = selected,
                        onSelect = { selected = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

/** Gold sync arrows, turning while queued scans are being sent. */
@Composable
private fun SyncIcon(spinning: Boolean, sizeDp: Int) {
    val turn = rememberInfiniteTransition(label = "sync")
    val angle by turn.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "syncAngle"
    )
    AppIcon(
        AppGlyph.Sync,
        tint = IccColors.Gold,
        sizeDp = sizeDp,
        modifier = Modifier.graphicsLayer { rotationZ = if (spinning) angle else 0f }
    )
}

/**
 * What the gold badge means: scans kept on the phone, sent automatically when the network
 * comes back; when the last try was; and a way to send them right now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PendingScansSheet(
    count: Int,
    syncing: Boolean,
    lastAttempt: String?,
    isConnected: Boolean,
    onSendNow: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SyncIcon(spinning = syncing, sizeDp = 24)
                Text(
                    pluralStringResource(Res.plurals.sync_sheet_title, count, count),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(stringResource(Res.string.sync_sheet_explanation), style = MaterialTheme.typography.bodyMedium)
            Text(
                lastAttempt?.let { stringResource(Res.string.sync_sheet_last_attempt, it) }
                    ?: stringResource(Res.string.sync_sheet_no_attempt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isConnected) {
                Text(
                    stringResource(Res.string.sync_sheet_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onSendNow,
                enabled = !syncing,
                colors = ButtonDefaults.buttonColors(containerColor = IccColors.Blue),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(52.dp)
            ) {
                Text(
                    stringResource(if (syncing) Res.string.sync_sheet_sending else Res.string.sync_sheet_send_now),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Shown when the signed-in user has no available section (e.g. prod user without capabilities). */
@Composable
private fun NoAccessScreen(onLogout: () -> Unit) {
    EmptyState(
        message = "Aucune section disponible pour votre compte pour le moment.",
        icon = androidx.compose.material.icons.Icons.Outlined.Lock,
        action = { TextButton(onClick = onLogout) { Text(stringResource(Res.string.nav_logout)) } }
    )
}

/**
 * iOS 26 Liquid Glass tab bar: a floating rounded capsule, inset from the edges, whose background
 * is a real native `UIGlassEffect` (via [GlassContainer]) that refracts the Compose content behind it.
 */
@Composable
private fun IosTabBar(
    tabs: List<AppTab>,
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val inactive = Color(0xFF8E8E93)
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        GlassContainer(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(16.dp, shape, clip = false),
            cornerRadius = 30.dp
        ) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val active = selected == tab
                    val tint = if (active) IccColors.Blue else inactive
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AppIcon(glyphFor(tab), tint = tint, sizeDp = 26)
                        Text(
                            stringResource(tab.labelRes),
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun titleResFor(tab: AppTab): StringResource = when (tab) {
    AppTab.Passenger -> Res.string.nav_shuttle
    AppTab.Driver -> Res.string.nav_drive_title
    AppTab.AdminShuttles -> Res.string.nav_supervision_title
    AppTab.Attendance -> Res.string.nav_attendance
    AppTab.Stats -> Res.string.nav_stats_title
}

private fun glyphFor(tab: AppTab): AppGlyph = when (tab) {
    AppTab.Passenger -> AppGlyph.Bus
    AppTab.Driver -> AppGlyph.Steering
    AppTab.AdminShuttles -> AppGlyph.Radar
    AppTab.Attendance -> AppGlyph.People
    AppTab.Stats -> AppGlyph.BarChart
}
