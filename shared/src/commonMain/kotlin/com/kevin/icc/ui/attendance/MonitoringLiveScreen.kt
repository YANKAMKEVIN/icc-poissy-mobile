package com.kevin.icc.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.ui.components.AnimatedNumber
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.PollingEffect
import com.kevin.icc.ui.components.ScreenHeader
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.attendance_week_services
import iccmobile.shared.generated.resources.live_adults
import iccmobile.shared.generated.resources.live_children
import iccmobile.shared.generated.resources.live_first_visit_sub
import iccmobile.shared.generated.resources.live_first_visits
import iccmobile.shared.generated.resources.live_recent_arrivals
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.kevin.icc.ui.components.UiState
import com.kevin.icc.ui.components.shimmer
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith

private val Bg = Color(0xFF0B1120)
private val CardBg = Color(0xFF161F38)
private val GreenBg = Color(0xFF0F3D2E)
private val GreenAccent = Color(0xFF34D399)
private val BlueAccent = Color(0xFF60A5FA)
private val TextDim = Color(0xFF94A3B8)

@Composable
fun MonitoringLiveScreen(
    onBack: () -> Unit,
    viewModel: MonitoringLiveViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PollingEffect(viewModel::startPolling, viewModel::stopPolling)

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ScreenHeader(
                "Monitoring affluence",
                onBack = onBack,
                dark = true,
                leading = { Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFEF4444))) }
            )

            androidx.compose.animation.AnimatedContent(
                targetState = state,
                transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }
            ) { s ->
                when (s) {
                    UiState.Loading -> LiveLoadingScreen()
                    UiState.Empty -> Text("Aucun culte à suivre.", color = TextDim)
                    is UiState.Error -> ErrorState(s.message, onRetry = viewModel::refresh)
                    is UiState.Content -> LiveContent(s.data)
                }
            }
        }
    }
}

@Composable
private fun LiveLoadingScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(120.dp, 16.dp).clip(RoundedCornerShape(4.dp)).shimmer())
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(14.dp)).shimmer())
            Box(Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        }
        repeat(2) {
            Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        }
    }
}

@Composable
private fun LiveContent(day: LiveDay) {
    Text(day.dateLabel, color = TextDim)

    // Aggregate row
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AggCard(
            title = "AFFLUENCE TOTALE",
            value = day.totalCumulative.toString(),
            sub = listOf(
                pluralStringResource(Res.plurals.attendance_week_services, day.cultes.size, day.cultes.size),
                pluralStringResource(Res.plurals.live_adults, day.adults, day.adults),
                pluralStringResource(Res.plurals.live_children, day.children, day.children)
            ).joinToString(" · "),
            bg = GreenBg,
            accent = GreenAccent,
            modifier = Modifier.weight(1f)
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AggCard("ARRIVÉES (10 MIN)", day.recent.toString(), "tous cultes", CardBg, BlueAccent, Modifier.weight(1f))
        AggCard("NOUVEAUX", day.firstVisit.toString(), stringResource(Res.string.live_first_visit_sub), CardBg, Color(0xFFFBBF24), Modifier.weight(1f))
    }

    // Per-culte cards
    day.cultes.forEach { CulteCard(it) }
}

@Composable
private fun AggCard(title: String, value: String, sub: String, bg: Color, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = accent, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        val intValue = value.toIntOrNull()
        if (intValue != null) {
            AnimatedNumber(intValue, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        } else {
            Text(value, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        Text(sub, color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CulteCard(m: Monitoring) {
    val cap = m.capacity?.takeIf { it > 0 }
    val ratio = if (cap != null) (m.total.toFloat() / cap).coerceIn(0f, 1f) else 0f
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardBg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(m.service.name, color = Color.White, fontWeight = FontWeight.Bold, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            m.service.time?.let { Text(it, color = BlueAccent, fontWeight = FontWeight.Bold) }
        }
        m.service.location?.let { Text(it, color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) }
        AnimatedNumber(m.total, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        // gauge
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF243049))) {
            if (cap != null) {
                Box(
                    Modifier.fillMaxWidth(ratio).height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (ratio >= 0.9f) Color(0xFFEF4444) else if (ratio >= 0.7f) Color(0xFFF59E0B) else GreenAccent)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(cap?.let { "$it places" } ?: "", color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
            Text(
                pluralStringResource(Res.plurals.live_recent_arrivals, m.recent, m.recent) + " · " +
                    pluralStringResource(Res.plurals.live_first_visits, m.firstVisit, m.firstVisit),
                color = GreenAccent,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall
            )
        }
        if (m.recentScans.isNotEmpty()) {
            Text("DERNIERS SCANS", color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            m.recentScans.take(5).forEach { scan ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(scan.name, color = Color(0xFFCBD5E1), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    scan.time?.let { Text(it, color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) }
                }
            }
        } else {
            Text("Aucun scan pour l'instant", color = TextDim, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
        }
    }
}
