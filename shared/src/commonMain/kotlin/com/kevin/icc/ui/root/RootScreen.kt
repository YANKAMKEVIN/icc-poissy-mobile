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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.testTag
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.ui.components.TestTags
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.ui.components.GlassContainer
import com.kevin.icc.ui.attendance.AttendanceFlow
import com.kevin.icc.ui.attendance.StatsFlow
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.AppIcon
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

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen(
    session: AuthSession,
    onLogout: () -> Unit,
    viewModel: RootViewModel = koinViewModel()
) {
    val tabs = remember(session) { availableTabs(session) }
    var selected by remember(tabs) { mutableStateOf(tabs.first()) }
    // Check-in is a full-screen (scan) experience: hide the app bar + tab bar while it's open.
    var immersive by remember { mutableStateOf(false) }
    val pendingScans by viewModel.pendingScans.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    
    var showLogoutConfirm by remember { mutableStateOf(false) }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(stringResource(Res.string.action_logout_confirm_title), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(Res.string.action_logout_confirm_desc))
                    Spacer(Modifier.height(24.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.toggleBiometric(!biometricEnabled) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(Res.string.settings_biometric_enable), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = { viewModel.toggleBiometric(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = IccColors.Blue)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onLogout) {
                    Text(stringResource(Res.string.action_confirm), color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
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
                                        .clickable { /* pending scans replay automatically */ }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag(TestTags.SYNC_BADGE),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⟳", color = IccColors.Gold)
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
                        TextButton(onClick = { showLogoutConfirm = true }) {
                            Text(stringResource(Res.string.nav_logout), color = IccColors.Blue, fontWeight = FontWeight.Bold)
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
                            onImmersiveChange = { immersive = it }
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
