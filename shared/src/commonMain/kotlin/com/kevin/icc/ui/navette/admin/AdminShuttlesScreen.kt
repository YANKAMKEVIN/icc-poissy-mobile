package com.kevin.icc.ui.navette.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.ShuttleStatus
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.LoadingState
import com.kevin.icc.ui.components.PollingEffect
import com.kevin.icc.ui.components.UiState
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AdminShuttlesScreen(viewModel: AdminShuttlesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PollingEffect(viewModel::startPolling, viewModel::stopPolling)

    when (val s = state) {
        UiState.Loading -> LoadingState()
        UiState.Empty -> EmptyState("Aucune navette active pour le moment.")
        is UiState.Error -> ErrorState(s.message, onRetry = viewModel::refresh)
        is UiState.Content -> LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(s.data) { shuttle -> ShuttleCard(shuttle) }
        }
    }
}

@Composable
private fun ShuttleCard(shuttle: ShuttleStatus) {
    val suspect = shuttle.health?.suspect == true
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (suspect) {
            CardDefaults.cardColors(containerColor = Color(0xFFFDECEA))
        } else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                shuttle.driver ?: "Navette ${shuttle.id ?: "?"}",
                style = MaterialTheme.typography.titleMedium,
                color = if (suspect) Color(0xFFB3261E) else MaterialTheme.colorScheme.onSurface
            )
            Text("Gare ${shuttle.stationId}", style = MaterialTheme.typography.bodyMedium)
            // Server-detected period and direction (parked / at quay included).
            val phase = com.kevin.icc.domain.model.ShuttlePhase.fromWire(shuttle.phase)?.label
            val direction = com.kevin.icc.domain.model.directionLabel(shuttle.direction, shuttle.stopAt)
                ?: "Direction en cours de détection"
            Text(listOfNotNull(phase, direction).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            shuttle.etaSeconds?.let { Text("ETA : ${it / 60} min", style = MaterialTheme.typography.bodySmall) }

            shuttle.health?.let { health ->
                if (health.suspect) {
                    val reasons = buildList {
                        if (health.far) add("éloignée de l'itinéraire")
                        if (health.stale) add("aucune position récente")
                    }.joinToString(", ")
                    Text(
                        "⚠ Oubli probable : $reasons" +
                            if (health.shouldAutoStop) " — arrêt auto imminent" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB3261E)
                    )
                }
            }
        }
    }
}
