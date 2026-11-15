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
import com.kevin.icc.data.repository.AttendanceRepository
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign

import androidx.compose.foundation.layout.statusBarsPadding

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
    var torchOn by remember { mutableStateOf(false) }
    
    // Visual feedback for scan
    var scanFlashColor by remember { mutableStateOf(Color.Transparent) }
    val animatedFlashColor by animateColorAsState(
        targetValue = scanFlashColor,
        animationSpec = tween(durationMillis = 300),
        finishedListener = { scanFlashColor = Color.Transparent }
    )

    com.kevin.icc.ui.components.PollingEffect(viewModel::startPolling, viewModel::stopPolling)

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
                    onResult = {
                        scanFlashColor = Color(0xFF34D399) // Success green
                        viewModel.onBadgeScanned(it)
                    },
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
                        state.feedback?.let { fb ->
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (fb.isError) Color(0xFF3A1215) else Color(0xFF0F3D2E))
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    fb.message,
                                    color = if (fb.isError) Color(0xFFFF6B6B) else Color(0xFF34D399),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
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

                    if (state.pendingCount > 0) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp)).background(Color(0xFF3A2E0B)).padding(8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(Res.string.attendance_pending_scans, state.pendingCount), color = IccColors.Gold, style = MaterialTheme.typography.labelSmall)
                            Text(
                                "  " + stringResource(Res.string.action_retry).uppercase(),
                                color = IccColors.Blue,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.clickable { viewModel.retryPending() }
                            )
                        }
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
                ActionCard("✍️", stringResource(Res.string.attendance_manual_entry).replace(" ", "\n"), IccColors.ScanCard, Color.White, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.MANUAL_ENTRY_CARD)) { showManual = true }
                ActionCard("⭐", stringResource(Res.string.attendance_guest), Color(0xFF3A2E0B), IccColors.Gold, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.GUEST_ENTRY_CARD)) { showGuest = true }
                ActionCard("🧒", stringResource(Res.string.attendance_child_under_12), Color(0xFF0B2A3A), Color(0xFF4FC3F7), Modifier.weight(1f).fillMaxHeight().testTag(TestTags.CHILD_ENTRY_CARD)) { viewModel.checkInChild() }
                ActionCard(state.count.toString(), stringResource(Res.string.attendance_presents), IccColors.ScanCard, Color.White, Modifier.weight(1f).fillMaxHeight().testTag(TestTags.SCAN_COUNT_BADGE), isCount = true) {}
            }
        }
    }

    if (showGuest) GuestSheet(onDismiss = { showGuest = false }) { fn, ln, g, fv ->
        viewModel.checkInGuest(fn, ln, g, fv); showGuest = false
    }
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
private fun ActionCard(icon: String, label: String, bg: Color, fg: Color, modifier: Modifier, isCount: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.scaleOnClick(onClick = onClick).clip(RoundedCornerShape(16.dp)).background(bg).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Text(icon, color = fg, fontWeight = FontWeight.Bold, style = if (isCount) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge)
        Text(label, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestSheet(onDismiss: () -> Unit, onSave: (String, String, Gender?, Boolean) -> Unit) {
    val sheet = rememberModalBottomSheetState()
    var firstname by remember { mutableStateOf("") }
    var lastname by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf<Gender?>(null) }
    var firstVisit by remember { mutableStateOf(false) }
    
    val focusManager = LocalFocusManager.current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Enregistrer un invité", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Prénom et nom optionnels", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            
            OutlinedTextField(
                value = firstname, 
                onValueChange = { firstname = it }, 
                label = { Text("Prénom (optionnel)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
            )
            
            OutlinedTextField(
                value = lastname, 
                onValueChange = { lastname = it }, 
                label = { Text("Nom (optionnel)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.kevin.icc.ui.components.IconOptionCard("♂", "Homme", gender == Gender.Male, { gender = Gender.Male }, Modifier.weight(1f))
                com.kevin.icc.ui.components.IconOptionCard("♀", "Femme", gender == Gender.Female, { gender = Gender.Female }, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(firstVisit, { firstVisit = it })
                Text("⭐ Première visite")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.action_cancel)) }
                Button(
                    onClick = { onSave(firstname, lastname, gender, firstVisit) },
                    colors = ButtonDefaults.buttonColors(containerColor = IccColors.Blue),
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(Res.string.action_save)) }
            }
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
