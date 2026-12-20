package com.kevin.icc.ui.attendance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.kevin.icc.core.platform.PlatformBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kevin.icc.ui.components.shimmer
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.Capabilities
import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.WeekGroup
import com.kevin.icc.domain.model.groupServicesByWeek
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.LoadingState
import com.kevin.icc.ui.components.UiState
import com.kevin.icc.ui.components.pushTransform
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private sealed interface AttendanceStep {
    data object WeekPicker : AttendanceStep
    data class WeekServices(val week: WeekGroup) : AttendanceStep
    /** [fromPicker]: opened from the "Prochain culte" card, so back returns to the week list. */
    data class CheckIn(val service: Service, val fromPicker: Boolean = false) : AttendanceStep
    data class Monitor(val service: Service, val fromPicker: Boolean = false) : AttendanceStep
    /** Who is present at the service, opened from the monitoring screen. */
    data class Manage(val service: Service, val fromPicker: Boolean = false) : AttendanceStep
}

/** Navigation depth, to pick the push (forward) vs pop (back) transition direction. */
private fun stepDepth(step: AttendanceStep): Int = when (step) {
    AttendanceStep.WeekPicker -> 0
    is AttendanceStep.WeekServices -> 1
    is AttendanceStep.CheckIn -> 2
    is AttendanceStep.Monitor -> 2
    is AttendanceStep.Manage -> 3
}

/** Affluence navigation: pick a week, then a culte of that week, then check-in or monitor it. */
@Composable
fun AttendanceFlow(
    capabilities: Capabilities,
    onImmersiveChange: (Boolean) -> Unit = {},
    viewModel: ServicesViewModel = koinViewModel()
) {
    var step by remember { mutableStateOf<AttendanceStep>(AttendanceStep.WeekPicker) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Check-in is a full-screen (scan) experience: hide the app bar + tab bar while it's open.
    val immersive = step is AttendanceStep.CheckIn
    LaunchedEffect(immersive) { onImmersiveChange(immersive) }
    DisposableEffect(Unit) { onDispose { onImmersiveChange(false) } }

    // Where back leads from a culte: the week list when opened from the "Prochain culte" card,
    // otherwise the cultes of its week.
    fun backFrom(service: Service, fromPicker: Boolean): AttendanceStep =
        if (fromPicker) AttendanceStep.WeekPicker else AttendanceStep.WeekServices(weekOf(state, service))

    // System back navigates within the flow instead of leaving the app.
    PlatformBackHandler(enabled = step !is AttendanceStep.WeekPicker) {
        step = when (val s = step) {
            is AttendanceStep.CheckIn -> backFrom(s.service, s.fromPicker)
            is AttendanceStep.Monitor -> backFrom(s.service, s.fromPicker)
            is AttendanceStep.Manage -> AttendanceStep.Monitor(s.service, s.fromPicker)
            is AttendanceStep.WeekServices -> AttendanceStep.WeekPicker
            AttendanceStep.WeekPicker -> AttendanceStep.WeekPicker
        }
    }

    AnimatedContent(
        targetState = step,
        transitionSpec = { pushTransform(forward = stepDepth(targetState) >= stepDepth(initialState)) }
    ) { current ->
        when (current) {
            AttendanceStep.WeekPicker -> when (val s = state) {
                UiState.Loading -> AttendanceLoadingScreen()
                UiState.Empty -> EmptyState("Aucun culte disponible.", icon = androidx.compose.material.icons.Icons.Outlined.CalendarMonth)
                is UiState.Error -> ErrorState(s.message, onRetry = viewModel::load)
                is UiState.Content -> WeekPickerScreen(
                    weeks = groupServicesByWeek(s.data.services),
                    nextService = s.data.services.firstOrNull { it.id == s.data.closestId },
                    canCheckIn = capabilities.scan,
                    canMonitor = capabilities.affluenceView,
                    onCheckIn = { step = AttendanceStep.CheckIn(it, fromPicker = true) },
                    onMonitor = { step = AttendanceStep.Monitor(it, fromPicker = true) },
                    onWeekSelected = { step = AttendanceStep.WeekServices(it) }
                )
            }
            is AttendanceStep.WeekServices -> WeekServicesScreen(
                week = current.week,
                closestId = (state as? UiState.Content)?.data?.closestId,
                canCheckIn = capabilities.scan,
                canMonitor = capabilities.affluenceView,
                onCheckIn = { step = AttendanceStep.CheckIn(it) },
                onMonitor = { step = AttendanceStep.Monitor(it) },
                onBack = { step = AttendanceStep.WeekPicker }
            )
            is AttendanceStep.CheckIn -> CheckInScreen(
                service = current.service,
                onBack = { step = backFrom(current.service, current.fromPicker) }
            )
            is AttendanceStep.Monitor -> MonitoringScreen(
                service = current.service,
                onBack = { step = backFrom(current.service, current.fromPicker) },
                onManage = if (capabilities.affluenceManage) {
                    { step = AttendanceStep.Manage(current.service, current.fromPicker) }
                } else null
            )
            is AttendanceStep.Manage -> AttendanceManageScreen(
                service = current.service,
                onBack = { step = AttendanceStep.Monitor(current.service, current.fromPicker) }
            )
        }
    }
}

@Composable
private fun AttendanceLoadingScreen() {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(150.dp, 20.dp).clip(RoundedCornerShape(4.dp)).shimmer())
        repeat(3) {
            Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).shimmer())
        }
    }
}

/** Finds the week a service belongs to, to return there on back navigation. */
private fun weekOf(state: UiState<AttendanceRepository.Services>, service: Service): WeekGroup {
    val services = (state as? UiState.Content)?.data?.services ?: listOf(service)
    return groupServicesByWeek(services).firstOrNull { week ->
        week.services.any { it.id == service.id }
    } ?: WeekGroup("", "", listOf(service))
}
