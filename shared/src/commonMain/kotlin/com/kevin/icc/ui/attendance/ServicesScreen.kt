package com.kevin.icc.ui.attendance

import androidx.compose.foundation.background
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import com.kevin.icc.domain.model.serviceMomentLabel
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.attendance_details_action
import iccmobile.shared.generated.resources.attendance_next_service
import iccmobile.shared.generated.resources.attendance_scan_action
import org.jetbrains.compose.resources.stringResource

/** Step 1: pick a week. The culte closest to now sits on top, one tap away from its scanner. */
@Composable
fun WeekPickerScreen(
    weeks: List<WeekGroup>,
    nextService: Service?,
    canCheckIn: Boolean,
    canMonitor: Boolean,
    onCheckIn: (Service) -> Unit,
    onMonitor: (Service) -> Unit,
    onWeekSelected: (WeekGroup) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (nextService != null && (canCheckIn || canMonitor)) {
            item {
                NextServiceCard(
                    service = nextService,
                    canCheckIn = canCheckIn,
                    canMonitor = canMonitor,
                    onCheckIn = { onCheckIn(nextService) },
                    onMonitor = { onMonitor(nextService) }
                )
            }
        }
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

/** Big blue card for the culte closest to now: a 56 dp "Scanner" starts the check-in in one tap. */
@Composable
private fun NextServiceCard(
    service: Service,
    canCheckIn: Boolean,
    canMonitor: Boolean,
    onCheckIn: () -> Unit,
    onMonitor: () -> Unit
) {
    val blue = com.kevin.icc.ui.theme.IccColors.Blue
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(blue)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            stringResource(Res.string.attendance_next_service).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.85f)
        )
        Text(service.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White)
        Text(
            listOfNotNull(serviceMomentLabel(service), service.location).joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.9f)
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canCheckIn) {
                Button(
                    onClick = onCheckIn,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = blue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(56.dp)
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(
                        stringResource(Res.string.attendance_scan_action),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            if (canMonitor) {
                OutlinedButton(
                    onClick = onMonitor,
                    border = BorderStroke(1.5.dp, Color.White),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(56.dp).then(if (canCheckIn) Modifier else Modifier.weight(1f))
                ) {
                    Text(stringResource(Res.string.attendance_details_action), fontWeight = FontWeight.Bold)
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
            if (present != null) {
                AttendanceGauge(present = present, capacity = service.capacity, onColored = isClosest)
            }
            if (canCheckIn || canMonitor) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canCheckIn) {
                        Button(
                            onClick = onCheckIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isClosest) Color.White else blue,
                                contentColor = if (isClosest) blue else Color.White
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(stringResource(Res.string.attendance_scan_action), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    if (canMonitor) {
                        val outline = if (isClosest) Color.White else blue
                        OutlinedButton(
                            onClick = onMonitor,
                            border = BorderStroke(1.dp, outline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = outline),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Outlined.BarChart, contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(stringResource(Res.string.attendance_details_action), fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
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
