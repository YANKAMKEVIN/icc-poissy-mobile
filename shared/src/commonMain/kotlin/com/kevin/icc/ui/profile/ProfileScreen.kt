package com.kevin.icc.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.kevin.icc.core.platform.PlatformBackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.Roles
import com.kevin.icc.ui.components.InitialsAvatar
import com.kevin.icc.ui.theme.IccColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    session: AuthSession,
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    val user = session.user
    var showLogoutConfirm by remember { mutableStateOf(false) }

    // System back closes the profile instead of leaving the app.
    PlatformBackHandler { onBack() }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Se déconnecter ?", fontWeight = FontWeight.Bold) },
            text = { Text("Vous devrez vous reconnecter pour accéder à l'application.") },
            confirmButton = {
                TextButton(onClick = onLogout) {
                    Text("Se déconnecter", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Annuler") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profil", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            InitialsAvatar(name = user.displayName, sizeDp = 96)
            Spacer(Modifier.height(8.dp))
            Text(user.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("@${user.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (user.roles.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    user.roles.forEach { RoleChip(it) }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Infos
            InfoCard {
                InfoRow("Email", user.email)
                HorizontalDivider()
                InfoRow("Téléphone", user.phone)
                HorizontalDivider()
                InfoRow("Genre", genderLabel(user.gender))
            }

            // Réglages : biométrie
            InfoCard {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Déverrouillage biométrique", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Face ID / empreinte à l'ouverture",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = onToggleBiometric,
                        colors = SwitchDefaults.colors(checkedThumbColor = IccColors.Blue)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = { showLogoutConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Se déconnecter", color = Color.Red, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) { content() }
}

@Composable
private fun InfoRow(label: String, value: String?) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value?.takeIf { it.isNotBlank() } ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RoleChip(role: String) {
    Text(
        roleLabel(role),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = IccColors.Blue,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(IccColors.Blue.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

private fun roleLabel(role: String): String = when (role) {
    Roles.ADMIN -> "Admin"
    Roles.STAR -> "Star"
    Roles.AIDE -> "Aide"
    Roles.USER -> "Membre"
    else -> role.removePrefix("ROLE_").lowercase().replaceFirstChar { it.uppercase() }
}

private fun genderLabel(gender: String?): String? = when (gender?.lowercase()) {
    null, "" -> null
    "m", "male", "homme", "h" -> "Homme"
    "f", "female", "femme" -> "Femme"
    else -> gender
}
