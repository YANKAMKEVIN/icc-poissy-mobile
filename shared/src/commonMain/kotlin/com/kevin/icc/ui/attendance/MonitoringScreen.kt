package com.kevin.icc.ui.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.domain.model.Service
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.kevin.icc.ui.components.AnimatedNumber
import com.kevin.icc.ui.components.AttendanceGauge
import com.kevin.icc.ui.components.BarDatum
import com.kevin.icc.ui.components.ChartDetailDialog
import com.kevin.icc.ui.components.ChartKind
import com.kevin.icc.ui.components.ChartSeries
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.InitialsAvatar
import com.kevin.icc.ui.components.IconStatTile
import com.kevin.icc.ui.components.ScreenHeader
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.monitoring_first_visits
import org.jetbrains.compose.resources.stringResource
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.shimmer
import com.kevin.icc.ui.components.PollingEffect
import com.kevin.icc.ui.components.StatAccents
import com.kevin.icc.ui.components.UiState
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip

/** Uniform height for the affluence stat tiles so all cards match (some labels wrap to 2 lines). */
private val TILE_HEIGHT = 88.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MonitoringScreen(
    service: Service,
    onBack: () -> Unit,
    /** Shown only to managers: opens the list of present people. */
    onManage: (() -> Unit)? = null,
    viewModel: MonitoringViewModel = koinViewModel(key = "monitoring_${service.id}") { parametersOf(service.id) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val timeline by viewModel.timeline.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    
    PollingEffect(viewModel::startPolling, viewModel::stopPolling)

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(service.name, onBack = onBack)
            if (onManage != null) {
                androidx.compose.material3.TextButton(
                    onClick = onManage,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) { Text("Gérer les présences") }
            }
            
            androidx.compose.animation.AnimatedContent(
                targetState = state,
                transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() },
                label = "monitoring"
            ) { s ->
                when (s) {
                    UiState.Loading -> MonitoringLoadingScreen()
                    is UiState.Error -> ErrorState(s.message, onRetry = viewModel::refresh)
                    is UiState.Content -> Dashboard(s.data, timeline)
                    UiState.Empty -> Unit
                }
            }
        }
    }
}

@Composable
private fun MonitoringLoadingScreen() {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(14.dp)).shimmer())
            Box(Modifier.weight(1f).height(100.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        }
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(14.dp)).shimmer())
        Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).shimmer())
    }
}

@Composable
private fun Dashboard(m: Monitoring, timeline: TimelineState) {
    val scrollState = rememberLazyListState()
    
    // Auto-scroll to top when service changes (if the same VM is reused)
    LaunchedEffect(m.service.id) {
        scrollState.animateScrollToItem(0)
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        state = scrollState,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconStatTile(AppGlyph.People, m.total.toString(), "Total", StatAccents.Navy, Modifier.weight(1f).height(TILE_HEIGHT))
                IconStatTile(AppGlyph.BarChart, m.pct?.let { "$it %" } ?: "—", "Remplissage", StatAccents.Blue, Modifier.weight(1f).height(TILE_HEIGHT))
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Jauge de remplissage", style = MaterialTheme.typography.titleSmall)
                    AttendanceGauge(present = m.total, capacity = m.capacity)
                }
            }
        }
        item { AffluenceGraphCard(timeline) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconStatTile(AppGlyph.Person, m.adults.toString(), "Adultes", StatAccents.Navy, Modifier.weight(1f).height(TILE_HEIGHT))
                IconStatTile(AppGlyph.Child, m.children.toString(), "Enfants", StatAccents.Orange, Modifier.weight(1f).height(TILE_HEIGHT))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconStatTile(AppGlyph.Bolt, m.recent.toString(), "Récents (10 min)", StatAccents.Green, Modifier.weight(1f).height(TILE_HEIGHT))
                IconStatTile(AppGlyph.Star, m.firstVisit.toString(), stringResource(Res.string.monitoring_first_visits), StatAccents.Violet, Modifier.weight(1f).height(TILE_HEIGHT))
            }
        }
        if (m.recentScans.isNotEmpty()) {
            item {
                Text("Derniers pointages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(m.recentScans) { scan ->
                ListItem(
                    leadingContent = { InitialsAvatar(name = scan.name, sizeDp = 36) },
                    headlineContent = { Text(scan.name, fontWeight = FontWeight.SemiBold) },
                    trailingContent = {
                        scan.time?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun AffluenceGraphCard(timeline: TimelineState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Affluence dans le temps", style = MaterialTheme.typography.titleMedium)
            when (timeline) {
                TimelineState.Loading -> Text(
                    "Chargement…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TimelineState.Unavailable -> Text(
                    "Graphe indisponible : nécessite l'endpoint serveur " +
                        "GET /attendance/{id}/timeline (à ajouter côté back).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is TimelineState.Ready ->
                    if (timeline.buckets.isEmpty()) {
                        Text(
                            "Aucune arrivée enregistrée pour l'instant.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        var showDetail by remember { mutableStateOf(false) }
                        ArrivalChart(
                            timeline.buckets,
                            modifier = Modifier.clickable { showDetail = true }
                        )
                        if (showDetail) {
                            ChartDetailDialog(
                                title = "Affluence dans le temps",
                                series = listOf(
                                    ChartSeries("timeline", "", timeline.buckets.map { BarDatum(it.time, it.count) })
                                ),
                                kind = ChartKind.Bar,
                                subtitle = "Arrivées par tranche horaire",
                                onDismiss = { showDetail = false }
                            )
                        }
                    }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
