package com.kevin.icc.ui.navette.passenger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.kevin.icc.data.repository.PassengerFeed
import com.kevin.icc.data.repository.StationWait
import com.kevin.icc.domain.model.GeoPoint
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.shimmer
import com.kevin.icc.ui.components.PollingEffect
import com.kevin.icc.ui.components.UiState
import com.kevin.icc.ui.components.scaleOnClick
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PassengerScreen(viewModel: PassengerViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    
    PollingEffect(viewModel::startPolling, viewModel::stopPolling)
    var selectedStationId by remember { mutableStateOf<Int?>(null) }
    
    val scrollState = rememberLazyListState()

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize()
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = state,
            // Animate Loading/Error/Content switches only: keyed on the data, every poll
            // rebuilt the whole screen (map recreated, scroll reset, charts replayed).
            contentKey = { it::class },
            transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }
        ) { s ->
            when (s) {
                UiState.Loading -> PassengerLoadingScreen()
                is UiState.Error -> ErrorState(s.message, onRetry = viewModel::refresh)
                UiState.Empty -> Unit
                is UiState.Content -> {
                    val feed = s.data
                    val selected = selectedStationId?.let { id -> feed.stations.firstOrNull { it.stationId == id } }
                    if (selected != null) {
                        StationDetailScreen(feed, selected, onBack = { selectedStationId = null })
                    } else {
                        FeedContent(feed, scrollState, onStationClick = { selectedStationId = it.stationId })
                    }
                }
            }
        }
    }
}

@Composable
private fun PassengerLoadingScreen() {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(150.dp, 20.dp).clip(RoundedCornerShape(4.dp)).shimmer())
        repeat(2) {
            Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).shimmer())
        }
    }
}

@Composable
private fun FeedContent(
    feed: PassengerFeed, 
    scrollState: androidx.compose.foundation.lazy.LazyListState, 
    onStationClick: (StationWait) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        state = scrollState,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Temps d'attente", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(feed.stations) { station -> StationCard(feed, station, onClick = { onStationClick(station) }) }
        item {
            val count = feed.buses.size
            Text(
                if (count == 0) "Aucune navette en circulation actuellement."
                else "$count navette(s) en circulation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StationCard(feed: PassengerFeed, station: StationWait, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().scaleOnClick(onClick = onClick)) {
      Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
        // Status dot: green = a shuttle is active for this station, grey = none.
        Box(
            Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape)
                .background(if (station.active) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stationLabel(feed, station.stationId), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            val display = station.display()
            val firstCard = (display as? StationDisplay.Live)?.takeUnless { it.stale }?.cards?.firstOrNull()
            val subtitle = display.summary() + (firstCard?.let { " · ${it.place.shortLabel()} : ${it.next}" } ?: "")
            androidx.compose.animation.AnimatedContent(
                targetState = subtitle,
                transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() }
            ) { text ->
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (station.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (station.active) {
                Text(
                    "Appuyez pour voir la carte",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
      }
    }
}

@Composable
private fun StationDetailScreen(feed: PassengerFeed, station: StationWait, onBack: () -> Unit) {
    val churchPoint = feed.config.church
    val stationPoint = stationGeo(feed, station.stationId)
    val bus = feed.buses.firstOrNull { it.stationId == station.stationId }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
            }
            Text(
                stationLabel(feed, station.stationId),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (val display = station.display()) {
                StationDisplay.Inactive ->
                    Text("Navette inactive pour cette gare.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                is StationDisplay.Parked ->
                    Text(display.summary(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                is StationDisplay.Live -> {
                    Text(display.summary(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                        color = if (display.stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    if (!display.stale) {
                        display.cards.forEachIndexed { i, card ->
                            DetailRow(card.title(), card.next, big = i == 0)
                            card.following?.let { DetailRow("Suivant", it) }
                        }
                        station.busDistanceMeters?.let { DetailRow("Distance du bus", formatDistance(it)) }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
        }

        Box(Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
            RealShuttleMap(churchPoint, stationPoint, bus, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (big) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun stationLabel(feed: PassengerFeed, stationId: Int): String = stationGeo(feed, stationId).label.ifBlank { "Gare $stationId" }

private fun stationGeo(feed: PassengerFeed, stationId: Int): GeoPoint = when (stationId) {
    1 -> feed.config.station1
    2 -> feed.config.station2
    else -> feed.config.station1
}

private fun com.kevin.icc.domain.model.StopPlace.shortLabel(): String = when (this) {
    com.kevin.icc.domain.model.StopPlace.Station -> "gare"
    com.kevin.icc.domain.model.StopPlace.Church -> "église"
}

private fun formatDistance(meters: Int): String =
    if (meters >= 1000) "${(meters / 100) / 10.0} km" else "$meters m"
