package com.kevin.icc.ui.attendance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import com.kevin.icc.core.platform.QrScannerView
import com.kevin.icc.domain.model.Gender
import com.kevin.icc.domain.model.Service
import androidx.compose.ui.platform.testTag
import com.kevin.icc.ui.components.TestTags
import com.kevin.icc.ui.components.ScannerFrame
import com.kevin.icc.ui.components.scaleOnClick
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import com.kevin.icc.ui.theme.IccColors
import iccmobile.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.background
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import com.kevin.icc.data.repository.AttendanceRepository
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.kevin.icc.ui.components.AnimatedNumber
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.AppIcon
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

private val Dim = Color(0xFF8E8E93)

@Composable
fun CheckInScreen(
    service: Service,
    onBack: () -> Unit,
    viewModel: CheckInViewModel = koinViewModel(key = "checkin_${service.id}") { parametersOf(service.id) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showGuest by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var showRecent by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    
    // Visual feedback for scan
    var scanFlashColor by remember { mutableStateOf(Color.Transparent) }
    val animatedFlashColor by animateColorAsState(
        targetValue = scanFlashColor,
        animationSpec = tween(durationMillis = 300),
        finishedListener = { scanFlashColor = Color.Transparent }
    )

    // The frame flashes with the colour of the actual result (green / amber / blue / red), once it is known,
    // instead of green on every decoded QR code, even a duplicate or a refused badge.
    LaunchedEffect(state.feedback) {
        state.feedback?.let { scanFlashColor = it.kind.style().accent }
    }

    com.kevin.icc.ui.components.PollingEffect(viewModel::startPolling, viewModel::stopPolling)
    // The phone stays ready between two arrivals instead of going to sleep at the door.
    com.kevin.icc.core.platform.KeepScreenOn()

    Box(Modifier.fillMaxSize().background(IccColors.ScanBg)) {
        Column(Modifier.fillMaxSize()) {
            // Header
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(service.name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(service.date, service.time, service.location).joinToString(" · "),
                        color = Dim, style = MaterialTheme.typography.labelSmall
                    )
                }
                Pill("✕ Quitter", onClick = onBack)
            }

            // Scanner with corner-bracket frame
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                QrScannerView(
                    onResult = { viewModel.onBadgeScanned(it) },
                    onError = {},
                    torchEnabled = torchOn,
                    modifier = Modifier.fillMaxSize()
                )

                // Visual frame with corners and flash feedback
                Box(
                    Modifier.fillMaxWidth(0.7f).aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    ScannerFrame(
                        modifier = Modifier.fillMaxSize(),
                        color = if (scanFlashColor != Color.Transparent) scanFlashColor else Color.White
                    )

                    // Subtle background inside the frame
                    Box(
                        Modifier.fillMaxSize(0.95f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.02f))
                    )
                }

                // Transient messages OVERLAY the camera (top-aligned). Being an overlay in this Box
                // instead of siblings in the outer Column, they float over the preview and never
                // reflow the layout — so they can't compress the camera or clip the header above.
                Column(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(
                        visible = state.feedback != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                        modifier = Modifier.testTag(TestTags.FEEDBACK_BANNER)
                    ) {
                        state.feedback?.let { fb -> FeedbackBanner(fb) }
                    }

                    if (state.canUndoChild) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0B2A3A))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(AppGlyph.Child, tint = Color(0xFF4FC3F7), sizeDp = 20)
                            Text(
                                stringResource(Res.string.attendance_undo_child),
                                color = Color(0xFF4FC3F7),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                stringResource(Res.string.action_cancel).uppercase(),
                                color = IccColors.Gold,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.clickable { viewModel.undoLastChild() }.testTag(TestTags.UNDO_CHILD_BUTTON)
                            )
                        }
                    }

                    if (state.isOffline || state.pendingCount > 0) {
                        SyncStatusCard(state.isOffline, state.pendingCount, onRetry = viewModel::retryPending)
                    }
                }

                // Torch toggle
                IconButton(
                    onClick = { torchOn = !torchOn },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).size(56.dp),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.5f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        if (torchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Lampe"
                    )
                }
            }

            // Bottom action row — IntrinsicSize.Min + fillMaxHeight so every card matches the
            // tallest one ("Saisie manuelle" wraps to 2 lines), instead of each sizing to its text.
            Row(
                Modifier.fillMaxWidth().padding(16.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionCard(AppGlyph.Pencil, stringResource(Res.string.attendance_manual_entry).replace(" ", "\n"), IccColors.ScanCard, Color.White, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.MANUAL_ENTRY_CARD)) { showManual = true }
                ActionCard(AppGlyph.Star, stringResource(Res.string.attendance_guest), Color(0xFF3A2E0B), IccColors.Gold, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.GUEST_ENTRY_CARD)) { showGuest = true }
                ActionCard(AppGlyph.Child, stringResource(Res.string.attendance_child_under_12), Color(0xFF0B2A3A), Color(0xFF4FC3F7), Modifier.weight(1f).fillMaxHeight().testTag(TestTags.CHILD_ENTRY_CARD)) { viewModel.checkInChild() }
                CountCard(state.count, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.SCAN_COUNT_BADGE)) { showRecent = true }
            }
        }
    }

    if (showGuest) GuestSheet(onDismiss = { showGuest = false }) { fn, ln, g, fv ->
        viewModel.checkInGuest(fn, ln, g, fv)
    }
    if (showRecent) RecentSheet(state.recent, onDismiss = { showRecent = false })
    if (showManual) ManualSheet(
        state, viewModel,
        onDismiss = {
            showManual = false
            viewModel.onQueryClear()
        },
        onGuest = {
            showManual = false
            viewModel.onQueryClear()
            showGuest = true
        }
    )
}

/** Colours and symbol of each result; the symbol keeps them apart without relying on colour. */
private class FeedbackStyle(val symbol: AppGlyph, val accent: Color, val background: Color)

private fun FeedbackKind.style(): FeedbackStyle = when (this) {
    FeedbackKind.Success -> FeedbackStyle(AppGlyph.Check, Color(0xFF34D399), Color(0xFF0F3D2E))
    FeedbackKind.AlreadyPresent -> FeedbackStyle(AppGlyph.Alert, Color(0xFFFFC94D), Color(0xFF3A2E0B))
    FeedbackKind.Queued -> FeedbackStyle(AppGlyph.Hourglass, Color(0xFF4FC3F7), Color(0xFF0B2A3A))
    FeedbackKind.Error -> FeedbackStyle(AppGlyph.Close, Color(0xFFFF6B6B), Color(0xFF3A1215))
}

/** Large, high-contrast result of the last check-in, readable at arm's length and announced by screen readers. */
@Composable
private fun FeedbackBanner(feedback: Feedback) {
    val style = feedback.kind.style()
    val message = feedback.message ?: stringResource(
        when (feedback.kind) {
            FeedbackKind.AlreadyPresent -> Res.string.attendance_feedback_already
            FeedbackKind.Queued -> Res.string.attendance_feedback_queued
            FeedbackKind.Error -> Res.string.attendance_feedback_error
            FeedbackKind.Success -> Res.string.attendance_feedback_success
        }
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(style.background)
            .border(2.dp, style.accent, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(style.accent), contentAlignment = Alignment.Center) {
            AppIcon(style.symbol, tint = style.background, sizeDp = 26, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(
            message,
            color = style.accent,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Offline / pending-scans status, readable at a glance: whether the phone is offline, how many scans
 * wait on the phone, and a real 48 dp "Réessayer" button when the network is back but some are left.
 */
@Composable
private fun SyncStatusCard(isOffline: Boolean, pendingCount: Int, onRetry: () -> Unit) {
    val accent = Color(0xFFFFC94D)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF3A2E0B))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(if (isOffline) AppGlyph.Antenna else AppGlyph.Hourglass, tint = accent, sizeDp = 26, modifier = Modifier.clearAndSetSemantics {})
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    isOffline && pendingCount > 0 ->
                        stringResource(Res.string.attendance_offline) + " · " + pluralStringResource(Res.plurals.attendance_pending_scans, pendingCount, pendingCount)
                    isOffline -> stringResource(Res.string.attendance_offline)
                    else -> pluralStringResource(Res.plurals.attendance_pending_scans, pendingCount, pendingCount)
                },
                color = accent,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(if (isOffline) Res.string.attendance_offline_hint else Res.string.attendance_pending_hint),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (!isOffline && pendingCount > 0) {
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.action_retry).uppercase(), color = Color(0xFF4FC3F7), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    Text(
        text, color = Color.White, style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.scaleOnClick { onClick() }
            .clip(RoundedCornerShape(12.dp)).background(IccColors.ScanCard)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun ActionCard(icon: AppGlyph, label: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.scaleOnClick(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(bg).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        AppIcon(icon, tint = fg, sizeDp = 28)
        Text(label, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** Present count; bounces on each new presence and opens "Derniers pointages". */
@Composable
private fun CountCard(count: Int, modifier: Modifier, onClick: () -> Unit) {
    val bounce = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(count) }
    LaunchedEffect(count) {
        if (count > previous) {
            bounce.animateTo(1.18f, tween(120))
            bounce.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        previous = count
    }
    Column(
        modifier.scaleOnClick(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(IccColors.ScanCard).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        AnimatedNumber(
            count,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }
        )
        Text(stringResource(Res.string.attendance_presents), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** The last check-ins made on this phone: answers "did I really scan them?" without rescanning. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentSheet(recent: List<RecentCheckIn>, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(Res.string.attendance_recent_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                stringResource(Res.string.attendance_recent_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            if (recent.isEmpty()) {
                Text(
                    stringResource(Res.string.attendance_recent_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(recent, key = { it.id }) { entry ->
                        RecentRow(entry)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(entry: RecentCheckIn) {
    val name = entry.name ?: stringResource(
        when (entry.mode) {
            CheckInMode.Qr, CheckInMode.Manual -> Res.string.attendance_recent_badge
            CheckInMode.Guest -> Res.string.attendance_guest
            CheckInMode.Child -> Res.string.attendance_child_under_12
        }
    )
    val (label, color) = when {
        entry.pending -> stringResource(Res.string.attendance_mode_pending) to Color(0xFFB7791F)
        else -> when (entry.mode) {
            CheckInMode.Qr -> stringResource(Res.string.attendance_mode_qr) to IccColors.Blue
            CheckInMode.Manual -> stringResource(Res.string.attendance_mode_manual) to IccColors.Teal
            CheckInMode.Guest -> stringResource(Res.string.attendance_guest) to IccColors.Gold
            CheckInMode.Child -> stringResource(Res.string.attendance_mode_child) to Color(0xFF0288D1)
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(entry.time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Guest check-in. "Enregistrer et suivant" saves and clears the form without closing it, so a
 * family of visitors goes through in a row; the buttons stay above the keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestSheet(onDismiss: () -> Unit, onSave: (String, String, Gender?, Boolean) -> Unit) {
    // Fully open from the start, so the save buttons are on screen without dragging the sheet up.
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var firstname by remember { mutableStateOf("") }
    var lastname by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf<Gender?>(null) }
    var firstVisit by remember { mutableStateOf(false) }
    var added by remember { mutableStateOf(0) }

    val focusManager = LocalFocusManager.current
    val firstField = remember { FocusRequester() }

    fun save() = onSave(firstname, lastname, gender, firstVisit)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            // Only the form scrolls: the action buttons below stay visible right above the keyboard.
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Enregistrer un invité", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Prénom et nom optionnels", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (added > 0) {
                    Text(
                        pluralStringResource(Res.plurals.attendance_guests_added, added, added),
                        color = Color(0xFF1E7A46),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                OutlinedTextField(
                    value = firstname,
                    onValueChange = { firstname = it },
                    label = { Text("Prénom (optionnel)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(firstField),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )

                OutlinedTextField(
                    value = lastname,
                    onValueChange = { lastname = it },
                    label = { Text("Nom (optionnel)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.kevin.icc.ui.components.IconOptionCard("♂", "Homme", gender == Gender.Male, { gender = Gender.Male }, Modifier.weight(1f))
                    com.kevin.icc.ui.components.IconOptionCard("♀", "Femme", gender == Gender.Female, { gender = Gender.Female }, Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(firstVisit, { firstVisit = it })
                    AppIcon(AppGlyph.Star, tint = IccColors.Gold, sizeDp = 18)
                    Text("Première visite", modifier = Modifier.padding(start = 6.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        save()
                        added += 1
                        firstname = ""; lastname = ""; gender = null; firstVisit = false
                        firstField.requestFocus()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text(stringResource(Res.string.attendance_guest_save_next), textAlign = TextAlign.Center) }
                Button(
                    onClick = { save(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = IccColors.Blue),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text(stringResource(Res.string.action_save)) }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
            ) { Text(stringResource(if (added > 0) Res.string.attendance_guest_done else Res.string.action_cancel)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualSheet(state: CheckInUiState, viewModel: CheckInViewModel, onDismiss: () -> Unit, onGuest: () -> Unit) {
    val sheet = rememberModalBottomSheetState()
    val focusManager = LocalFocusManager.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Saisie manuelle", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                state.query, viewModel::onQueryChange,
                label = { Text(stringResource(Res.string.attendance_search_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().testTag(TestTags.MANUAL_SEARCH_FIELD)
            )
            val ready = state.query.trim().length >= AttendanceRepository.MIN_QUERY
            when {
                state.searching -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = IccColors.Blue)
                state.searchFailed -> SearchMessage(
                    stringResource(Res.string.attendance_search_error),
                    stringResource(Res.string.action_retry),
                    isError = true,
                    onAction = viewModel::retrySearch
                )
                ready && state.results.isEmpty() -> SearchMessage(
                    stringResource(Res.string.attendance_search_empty, state.query.trim()),
                    stringResource(Res.string.attendance_search_as_guest),
                    isError = false,
                    onAction = onGuest
                )
            }
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp).testTag(TestTags.MANUAL_SHEET_LIST),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(state.results) { member ->
                    Row(
                        Modifier.fillMaxWidth().clickable { viewModel.checkInMember(member); onDismiss() }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(member.name)
                        Text("Pointer", color = IccColors.Blue, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider()
                }
            }
            OutlinedButton(onClick = { 
                viewModel.onQueryClear()
                onDismiss() 
            }, modifier = Modifier.fillMaxWidth().testTag(TestTags.MANUAL_SHEET_CANCEL)) { Text("Annuler") }
        }
    }
}

/** Search outcome when there is nothing to list: no member found (offer to add a guest) or a failed request (retry). */
@Composable
private fun SearchMessage(text: String, action: String, isError: Boolean, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(action, color = IccColors.Blue, fontWeight = FontWeight.SemiBold)
        }
    }
}
