package com.kevin.icc.ui.attendance

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.AttendanceEntry
import com.kevin.icc.domain.model.Service
import com.kevin.icc.ui.components.EmptyState
import com.kevin.icc.ui.components.ErrorState
import com.kevin.icc.ui.components.LoadingState
import com.kevin.icc.ui.components.ScreenHeader
import com.kevin.icc.ui.components.UiState
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Management of a service's attendance: who is present, and cancelling a wrong entry. Managers only. */
@Composable
fun AttendanceManageScreen(
    service: Service,
    onBack: () -> Unit,
    viewModel: AttendanceManageViewModel = koinViewModel(key = "manage_${service.id}") { parametersOf(service.id) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busyId by viewModel.busyId.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Présences : ${service.name}", onBack = onBack)
        error?.let { message ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = viewModel::dismissError) { Text("OK") }
            }
        }
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "manage"
        ) { s ->
            when (s) {
                UiState.Loading -> LoadingState()
                UiState.Empty -> EmptyState("Personne n'est encore présent à ce culte.")
                is UiState.Error -> ErrorState(s.message, onRetry = viewModel::load)
                is UiState.Content -> AttendanceList(s.data, busyId, onCancel = viewModel::cancel)
            }
        }
    }
}

@Composable
private fun AttendanceList(
    entries: List<AttendanceEntry>,
    busyId: Int?,
    onCancel: (AttendanceEntry) -> Unit
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(entries, key = { it.id }) { entry ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${typeLabel(entry.type)} · ${entry.time ?: "ajouté après le culte"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(
                    onClick = { onCancel(entry) },
                    enabled = busyId == null,
                    colors = ButtonDefaults.outlinedButtonColors()
                ) {
                    Text(if (busyId == entry.id) "…" else "Annuler")
                }
            }
        }
    }
}

private fun typeLabel(type: String): String = when (type) {
    "child" -> "Moins de 12 ans"
    "guest" -> "Invité"
    else -> "Membre"
}
