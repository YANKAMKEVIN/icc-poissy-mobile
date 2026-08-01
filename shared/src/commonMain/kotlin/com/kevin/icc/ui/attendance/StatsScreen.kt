package com.kevin.icc.ui.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.StatsData
import com.kevin.icc.ui.components.AreaChart
import com.kevin.icc.ui.components.BarChart
import com.kevin.icc.ui.components.BarDatum
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.LoadingState
import com.kevin.icc.ui.components.UiState
import org.koin.compose.viewmodel.koinViewModel

/** Stats tab: statistics with a link into the dark live-monitoring view. */
@Composable
fun StatsFlow() {
    var live by remember { mutableStateOf(false) }
    if (live) MonitoringLiveScreen(onBack = { live = false })
    else StatsScreen(onOpenLive = { live = true })
}

@Composable
fun StatsScreen(
    onOpenLive: () -> Unit = {},
    viewModel: StatsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when (val s = state) {
        UiState.Loading -> LoadingState()
        UiState.Empty -> EmptyState("Aucune donnée d'affluence.")
        is UiState.Error -> ErrorState(s.message, onRetry = viewModel::load)
        is UiState.Content -> StatsContent(s.data, onOpenLive)
    }
}

@Composable
private fun StatsContent(stats: StatsData, onOpenLive: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onOpenLive,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B1120)),
            modifier = Modifier.fillMaxWidth()
        ) { Text("🔴  Monitoring live") }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Affluence par service", style = MaterialTheme.typography.titleMedium)
                if (stats.perService.isEmpty()) {
                    Placeholder()
                } else {
                    AreaChart(stats.perService.map { BarDatum(it.label, it.count) })
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Participation par dimanche", style = MaterialTheme.typography.titleMedium)
                if (stats.sundays.isEmpty()) {
                    Placeholder()
                } else {
                    BarChart(stats.sundays.map { BarDatum(it.label, it.total) })
                    if (!stats.distinctAvailable) {
                        Text(
                            "Totaux cumulés (une personne à 2 cultes compte 2×).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Placeholder() {
    Text(
        "Historique insuffisant pour le moment.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
