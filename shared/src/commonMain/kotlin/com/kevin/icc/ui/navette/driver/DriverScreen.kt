package com.kevin.icc.ui.navette.driver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.core.platform.KeepScreenOn
import com.kevin.icc.domain.model.ShuttleDirection
import com.kevin.icc.domain.model.ShuttlePhase
import com.kevin.icc.ui.components.IconOptionCard
import com.kevin.icc.ui.components.SelectedStyle
import com.kevin.icc.core.platform.isIOS
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kevin.icc.core.util.formatDistanceFr
import com.kevin.icc.core.util.formatEtaFr
import com.kevin.icc.ui.components.AdaptiveAlertDialog
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.driver_eta_label
import iccmobile.shared.generated.resources.driver_stop_confirm
import iccmobile.shared.generated.resources.driver_stop_confirm_message
import iccmobile.shared.generated.resources.driver_stop_confirm_title
import iccmobile.shared.generated.resources.driver_stop_keep
import iccmobile.shared.generated.resources.driver_stop_service
import org.jetbrains.compose.resources.stringResource

@Composable
fun DriverScreen(viewModel: DriverViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    com.kevin.icc.ui.components.PollingEffect(viewModel::onResume) {}

    // Light tactile feedback when picking options / starting the shuttle (premium feel on the field).
    val haptic = remember { com.kevin.icc.core.platform.createHapticFeedback() }
    val palette = com.kevin.icc.ui.theme.statusPalette
    
    // Prevent the screen from sleeping while driving
    if (state.active) {
        KeepScreenOn()
    }

    // Ending the service hides the shuttle from passengers: ask first, a tap while driving is easy.
    var confirmStop by remember { mutableStateOf(false) }
    if (confirmStop) {
        AdaptiveAlertDialog(
            title = stringResource(Res.string.driver_stop_confirm_title),
            message = stringResource(Res.string.driver_stop_confirm_message),
            confirmText = stringResource(Res.string.driver_stop_confirm),
            dismissText = stringResource(Res.string.driver_stop_keep),
            confirmDestructive = true,
            onConfirm = { confirmStop = false; haptic.warning(); viewModel.stopService() },
            onDismiss = { confirmStop = false }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(16.dp)
            // iOS: the floating glass tab bar overlays the bottom; reserve space inside the scroll
            // so the "Démarrer la navette" CTA can be scrolled clear of it.
            .padding(bottom = if (isIOS) 108.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // GARE DE SERVICE
        Section("GARE DE SERVICE") {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconOptionCard("", "Gare de Poissy", state.stationId == 1, { haptic.selection(); viewModel.setStation(1) },
                    Modifier.weight(1f).fillMaxHeight(), enabled = !state.active,
                    iconContent = { tint -> com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Train, tint, sizeDp = 20) })
                IconOptionCard("", "Gare d'Achères-Ville", state.stationId == 2, { haptic.selection(); viewModel.setStation(2) },
                    Modifier.weight(1f).fillMaxHeight(), enabled = !state.active,
                    iconContent = { tint -> com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Train, tint, sizeDp = 20) })
            }
        }

        // PHASE DU SERVICE
        Section("PHASE DU SERVICE") {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconOptionCard("", "Matin", state.phase == ShuttlePhase.Morning, { haptic.selection(); viewModel.setPhase(ShuttlePhase.Morning) },
                    Modifier.weight(1f).fillMaxHeight(), enabled = !state.active, vertical = true, compact = true, selectedStyle = SelectedStyle.Blue,
                    iconContent = { tint -> com.kevin.icc.ui.components.PhaseIcon(com.kevin.icc.ui.components.ServicePhaseGlyph.Sunrise, tint) })
                IconOptionCard("", "Inter-culte", state.phase == ShuttlePhase.InterService, { haptic.selection(); viewModel.setPhase(ShuttlePhase.InterService) },
                    Modifier.weight(1f).fillMaxHeight(), enabled = !state.active, vertical = true, compact = true, selectedStyle = SelectedStyle.Blue,
                    iconContent = { tint -> com.kevin.icc.ui.components.PhaseIcon(com.kevin.icc.ui.components.ServicePhaseGlyph.Midday, tint) })
                IconOptionCard("", "Fin de culte", state.phase == ShuttlePhase.AfterService, { haptic.selection(); viewModel.setPhase(ShuttlePhase.AfterService) },
                    Modifier.weight(1f).fillMaxHeight(), enabled = !state.active, vertical = true, compact = true, selectedStyle = SelectedStyle.Blue,
                    iconContent = { tint -> com.kevin.icc.ui.components.PhaseIcon(com.kevin.icc.ui.components.ServicePhaseGlyph.Sunset, tint) })
            }
        }

        // DESTINATION
        Section("DESTINATION — mettre à jour à chaque trajet") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconOptionCard("", "Je vais à\nl'Église", state.direction == ShuttleDirection.StationToChurch,
                        { haptic.selection(); viewModel.setDirection(ShuttleDirection.StationToChurch) }, Modifier.weight(1f).fillMaxHeight(), enabled = !state.active, vertical = true,
                        iconContent = { tint -> com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Church, tint, sizeDp = 28) })
                    IconOptionCard("", "Je vais à\nla Gare", state.direction == ShuttleDirection.ChurchToStation,
                        { haptic.selection(); viewModel.setDirection(ShuttleDirection.ChurchToStation) }, Modifier.weight(1f).fillMaxHeight(), enabled = !state.active, vertical = true,
                        iconContent = { tint -> com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Train, tint, sizeDp = 28) })
                }
                IconOptionCard("", "En attente", state.direction == ShuttleDirection.Waiting,
                    { haptic.selection(); viewModel.setDirection(ShuttleDirection.Waiting) }, Modifier.fillMaxWidth(), enabled = !state.active,
                    iconContent = { tint -> com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Pause, tint, sizeDp = 20) })
            }
        }

        // Messages
        if (state.needsPermission) StatusMsg("Autorisation de localisation requise pour démarrer le service.", MaterialTheme.colorScheme.error)
        if (state.locationDisabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusMsg("La localisation du téléphone est désactivée. Sans elle, votre navette reste invisible pour les passagers.", MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = viewModel::openSettings) { Text("Activer la localisation") }
            }
        }
        if (state.awaitingFirstFix) StatusPill("● En attente de la première position GPS…", palette.infoPillBg, palette.infoPillFg)
        if (state.noFixWarning) StatusMsg("⚠ Aucune position GPS reçue. Vérifiez la localisation et sortez à l'extérieur.", MaterialTheme.colorScheme.error)
        if (state.error != null) StatusMsg(state.error!!, MaterialTheme.colorScheme.error)

        if (!state.active && !state.locationDisabled && !state.needsPermission) {
            StatusPill("● Prêt — choisissez les options puis Démarrer.", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Live status (ETA) once position is sent
        state.status?.let { status ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.successBg).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Check, palette.successFg, sizeDp = 18)
                    Text("Position envoyée — navette visible par les passagers", color = palette.successFg, style = MaterialTheme.typography.bodyMedium)
                }
                status.etaSeconds?.let {
                    Text(stringResource(Res.string.driver_eta_label), color = palette.successFg, style = MaterialTheme.typography.labelMedium)
                    Text(formatEtaFr(it), color = palette.successStrong, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                status.distanceMeters?.let { Text(formatDistanceFr(it), color = palette.successStrong) }
            }
        }

        // CTA
        if (!state.active) {
            Button(
                onClick = { haptic.success(); viewModel.startService() },
                enabled = !state.starting,
                colors = ButtonDefaults.buttonColors(containerColor = palette.selectedBg, contentColor = palette.selectedFg),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(64.dp)
            ) {
                com.kevin.icc.ui.components.AppIcon(com.kevin.icc.ui.components.AppGlyph.Play, palette.selectedFg, sizeDp = 20)
                Text("Démarrer la navette", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
            }
        } else {
            Button(
                onClick = { confirmStop = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E)),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(64.dp)
            ) { Text(stringResource(Res.string.driver_stop_service), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun StatusMsg(text: String, color: Color) {
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun StatusPill(text: String, bg: Color, fg: Color) {
    Text(
        text,
        color = fg,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).padding(14.dp)
    )
}
