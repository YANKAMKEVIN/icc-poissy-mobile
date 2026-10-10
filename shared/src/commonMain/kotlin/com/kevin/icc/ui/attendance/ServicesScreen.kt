package com.kevin.icc.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.WeekGroup
import com.kevin.icc.domain.model.WeekSummary
import com.kevin.icc.ui.components.AttendanceGauge
import com.kevin.icc.ui.components.scaleOnClick
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

/** Step 1: pick a week. */
@Composable
fun WeekPickerScreen(
    weeks: List<WeekGroup>,
    onWeekSelected: (WeekGroup) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Choisir une semaine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(weeks) { week ->
            Card(
                modifier = Modifier.fillMaxWidth().scaleOnClick { onWeekSelected(week) }
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(week.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${week.services.size} culte(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Step 2: the cultes of the chosen week. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekServicesScreen(
    week: WeekGroup,
    closestId: Int?,
    canCheckIn: Boolean,
    canMonitor: Boolean,
    onCheckIn: (Service) -> Unit,
    onMonitor: (Service) -> Unit,
    onBack: () -> Unit,
    summaryViewModel: WeekSummaryViewModel =
        koinViewModel(key = "weeksum_${week.weekStartIso}") { parametersOf(week.services) }
) {
    val summary by summaryViewModel.summary.collectAsStateWithLifecycle()
    val counts by summaryViewModel.counts.collectAsStateWithLifecycle()
    val refreshing by summaryViewModel.loading.collectAsStateWithLifecycle()
    
    val scrollState = rememberLazyListState()
    
    // Auto-scroll to top when week changes
    LaunchedEffect(week.weekStartIso) {
        scrollState.animateScrollToItem(0)
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { summaryViewModel.refresh() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxSize()) {
            // New, more visible back button header
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                Text(
                    week.label, 
                    style = MaterialTheme.typography.titleMedium, 
                    fontWeight = FontWeight.Black, 
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                state = scrollState,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                summary?.let { item { WeekSummaryCard(it) } }
                items(week.services, key = { it.id }) { service ->
                    ServiceCard(
                        service = service,
                        isClosest = service.id == closestId,
                        present = counts[service.id],
                        canCheckIn = canCheckIn,
                        canMonitor = canMonitor,
                        onCheckIn = { onCheckIn(service) },
                        onMonitor = { onMonitor(service) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekSummaryCard(summary: WeekSummary) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SummaryFigure("2 premiers cultes", summary.twoFirstCultesTotal, Modifier.weight(1f))
                SummaryFigure("Total semaine", summary.weekTotalCumulative, Modifier.weight(1f))
            }
            if (!summary.distinctAvailable) {
                Text(
                    "Cumulé : une personne présente à 2 cultes compte 2×.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SummaryFigure(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ServiceCard(
    service: Service,
    isClosest: Boolean,
    present: Int?,
    canCheckIn: Boolean,
    canMonitor: Boolean,
    onCheckIn: () -> Unit,
    onMonitor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val blue = com.kevin.icc.ui.theme.IccColors.Blue
    val onCard = if (isClosest) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isClosest) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isClosest) blue else MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(service.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onCard)
                if (isClosest) ProchainBadge()
            }
            Text(
                listOfNotNull(service.date, service.time, service.location).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = subColor
            )
            if (present != null && !isClosest) {
                AttendanceGauge(present = present, capacity = service.capacity)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val actionColor = if (isClosest) Color.White else com.kevin.icc.ui.theme.IccColors.Blue
                if (canCheckIn) ServiceAction(Icons.Outlined.QrCodeScanner, "Scan", actionColor, onCheckIn)
                if (canMonitor) ServiceAction(Icons.Outlined.BarChart, "Détails", actionColor, onMonitor)
            }
        }
    }
}

@Composable
private fun ServiceAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(label, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProchainBadge() {
    // Solid white pill with blue text: pops on the blue "closest service" card.
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            "PROCHAIN",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = com.kevin.icc.ui.theme.IccColors.Blue
        )
    }
}
