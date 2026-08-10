package com.kevin.icc.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.domain.model.AttendanceStatsResponse
import com.kevin.icc.domain.model.CulteAverage
import com.kevin.icc.domain.model.StatSeries
import com.kevin.icc.ui.components.AreaChart
import com.kevin.icc.ui.components.BarChart
import com.kevin.icc.ui.components.BarDatum
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.LoadingState
import com.kevin.icc.ui.components.UiState
import com.kevin.icc.ui.theme.IccColors
import org.koin.compose.viewmodel.koinViewModel

/** Stats tab: server-computed attendance statistics (GET /stats/attendance). */
@Composable
fun StatsFlow() {
    StatsScreen()
}

@Composable
fun StatsScreen(
    viewModel: StatsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when (val s = state) {
        UiState.Loading -> LoadingState()
        UiState.Empty -> EmptyState("Aucune donnée d'affluence.")
        is UiState.Error -> ErrorState(s.message, onRetry = viewModel::load)
        is UiState.Content -> StatsContent(s.data)
    }
}

private val seriesOrder = listOf("all", "first", "second", "ejp")
private val culteOrder = listOf("first", "second", "ejp")

@Composable
private fun StatsContent(stats: AttendanceStatsResponse) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(16.dp)
            .padding(bottom = if (isIOS) 108.dp else 0.dp), // clear the floating iOS tab bar
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary tiles
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                value = stats.lastSunday?.total?.toString() ?: "—",
                label = "Dernier dimanche",
                hint = stats.lastSunday?.date?.let(::prettyDate),
                accent = IccColors.Blue,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = stats.uniqueAttendees?.toString() ?: "—",
                label = "Participants uniques",
                hint = "sur la période",
                accent = IccColors.Navy,
                modifier = Modifier.weight(1f)
            )
        }

        // Participation par dimanche (per-service selector)
        val available = seriesOrder.mapNotNull { key -> stats.sunday.series[key]?.takeIf { it.data.isNotEmpty() }?.let { key to it } }
        val fallback = StatSeries(label = "Tous les cultes", labels = stats.sunday.labels, data = stats.sunday.data)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Participation par dimanche", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                var selected by remember(available) { mutableStateOf(available.firstOrNull()?.first ?: "all") }
                if (available.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        available.forEach { (key, s) ->
                            SeriesChip(s.label, key == selected) { selected = key }
                        }
                    }
                }
                val current = available.firstOrNull { it.first == selected }?.second ?: fallback
                if (current.data.isEmpty()) Placeholder()
                else AreaChart(current.labels.zip(current.data) { l, v -> BarDatum(l, v) })
            }
        }

        // Moyenne par culte + tendance
        if (stats.cultes.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Moyenne par culte", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val ordered = culteOrder.mapNotNull { k -> stats.cultes[k]?.let { k to it } } +
                        stats.cultes.filterKeys { it !in culteOrder }.toList()
                    ordered.forEach { (_, culte) -> CulteRow(culte) }
                }
            }
        }

        // Cultes en semaine (weekday)
        if (stats.weekday.data.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cultes en semaine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    BarChart(stats.weekday.labels.zip(stats.weekday.data) { l, v -> BarDatum(l, v) })
                }
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, hint: String?, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SeriesChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) IccColors.Blue else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = fg,
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun CulteRow(culte: CulteAverage) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(culte.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            culte.trend?.let { t ->
                Text(
                    "${trendArrow(t.colorClass)} ${t.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = trendColor(t.colorClass)
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(culte.average.toInt().toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("moyenne", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

private fun trendColor(colorClass: String): Color = when {
    "success" in colorClass -> Color(0xFF22C55E)
    "danger" in colorClass -> Color(0xFFEF4444)
    else -> Color(0xFF8E8E93)
}

private fun trendArrow(colorClass: String): String = when {
    "success" in colorClass -> "↗"
    "danger" in colorClass -> "↘"
    else -> "→"
}

/** "2026-08-09" -> "09/08". */
private fun prettyDate(iso: String): String {
    val parts = iso.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}" else iso
}
