package com.kevin.icc.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.core.platform.PlatformBackHandler
import com.kevin.icc.core.platform.rememberCameraCapture
import com.kevin.icc.core.platform.rememberImagePicker
import com.kevin.icc.data.api.UpdateMeRequest
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.Roles
import com.kevin.icc.ui.components.AdaptiveAlertDialog
import com.kevin.icc.ui.components.AdaptiveTextField
import com.kevin.icc.ui.components.Avatar
import com.kevin.icc.ui.theme.IccColors
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.profile_scan_sound
import iccmobile.shared.generated.resources.profile_scan_sound_hint
import iccmobile.shared.generated.resources.profile_section_checkin
import iccmobile.shared.generated.resources.profile_section_appearance
import iccmobile.shared.generated.resources.theme_dark
import iccmobile.shared.generated.resources.theme_light
import iccmobile.shared.generated.resources.theme_system
import com.kevin.icc.core.settings.ThemeMode
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    session: AuthSession,
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    scanSoundEnabled: Boolean,
    onToggleScanSound: (Boolean) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    viewModel: ProfileViewModel = koinViewModel()
) {
    val user = session.user
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val editState by viewModel.edit.collectAsStateWithLifecycle()
    val avatarBusy by viewModel.avatarBusy.collectAsStateWithLifecycle()
    val pickImage = rememberImagePicker { bytes -> bytes?.let(viewModel::uploadAvatar) }
    val takePhoto = rememberCameraCapture { bytes -> bytes?.let(viewModel::uploadAvatar) }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }

    if (showChangePassword) {
        ChangePasswordScreen(onBack = { showChangePassword = false })
        return
    }

    // Edit fields, re-seeded whenever the underlying user changes (e.g. after a successful save).
    var firstname by remember(user) { mutableStateOf(user.firstname.orEmpty()) }
    var lastname by remember(user) { mutableStateOf(user.lastname.orEmpty()) }
    var email by remember(user) { mutableStateOf(user.email.orEmpty()) }
    var phone by remember(user) { mutableStateOf(user.phone.orEmpty()) }

    fun cancelEdit() {
        editing = false
        viewModel.clearError()
        firstname = user.firstname.orEmpty(); lastname = user.lastname.orEmpty()
        email = user.email.orEmpty(); phone = user.phone.orEmpty()
    }

    // System back: leave edit mode first, otherwise close the profile.
    PlatformBackHandler { if (editing) cancelEdit() else onBack() }

    if (showLogoutConfirm) {
        AdaptiveAlertDialog(
            title = "Se déconnecter ?",
            message = "Vous devrez vous reconnecter pour accéder à l'application.",
            confirmText = "Se déconnecter",
            confirmDestructive = true,
            onConfirm = onLogout,
            onDismiss = { showLogoutConfirm = false }
        )
    }

    if (showAvatarSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(onDismissRequest = { showAvatarSheet = false }, sheetState = sheetState) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                AvatarActionRow("Prendre une photo", Icons.Default.PhotoCamera) {
                    showAvatarSheet = false; takePhoto()
                }
                AvatarActionRow("Choisir dans la galerie", Icons.Default.Image) {
                    showAvatarSheet = false; pickImage()
                }
                if (!user.avatar.isNullOrBlank()) {
                    AvatarActionRow("Supprimer la photo", Icons.Default.Delete, tint = Color.Red) {
                        showAvatarSheet = false; viewModel.removeAvatar()
                    }
                }
            }
        }
    }

    // Push-in entrance: slide from the right (iOS-like navigation push).
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val screenIn by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(300),
        label = "profileIn"
    )

    Scaffold(
        modifier = Modifier.graphicsLayer { translationX = (1f - screenIn) * size.width },
        topBar = {
            TopAppBar(
                title = { Text(if (editing) "Modifier le profil" else "Profil", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = { if (editing) cancelEdit() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    if (!editing) {
                        IconButton(onClick = { editing = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = IccColors.Blue)
                        }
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
            Box(contentAlignment = Alignment.BottomEnd) {
                Avatar(
                    url = user.avatar,
                    name = user.displayName,
                    sizeDp = 96,
                    modifier = if (editing) Modifier.clickable(enabled = !avatarBusy) { showAvatarSheet = true } else Modifier
                )
                if (avatarBusy) {
                    Box(
                        Modifier.size(96.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 2.dp) }
                }
                if (editing && !avatarBusy) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(IccColors.Blue).clickable { showAvatarSheet = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Changer la photo", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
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

            if (editing) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AdaptiveTextField(firstname, { firstname = it }, "Prénom")
                    AdaptiveTextField(lastname, { lastname = it }, "Nom")
                    AdaptiveTextField(
                        email, { email = it }, "Email",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    AdaptiveTextField(
                        phone, { phone = it }, "Téléphone",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }
                Spacer(Modifier.height(4.dp))

                editState.error?.let {
                    Text(it, color = Color.Red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
                }

                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { cancelEdit() },
                        enabled = !editState.saving,
                        modifier = Modifier.weight(1f)
                    ) { Text("Annuler") }
                    Button(
                        onClick = {
                            viewModel.save(
                                UpdateMeRequest(
                                    firstname = firstname.trim().ifBlank { null },
                                    lastname = lastname.trim().ifBlank { null },
                                    email = email.trim().ifBlank { null },
                                    phone = phone.trim().ifBlank { null }
                                )
                            ) { editing = false }
                        },
                        enabled = !editState.saving,
                        colors = ButtonDefaults.buttonColors(containerColor = IccColors.Blue),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (editState.saving) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Enregistrer", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            } else {
                // INFORMATIONS
                SectionHeader("Informations")
                InfoCard {
                    InfoRow(Icons.Outlined.Email, "Email", user.email)
                    HorizontalDivider(Modifier.padding(start = 52.dp))
                    InfoRow(Icons.Outlined.Phone, "Téléphone", user.phone)
                    HorizontalDivider(Modifier.padding(start = 52.dp))
                    InfoRow(Icons.Outlined.Person, "Genre", genderLabel(user.gender))
                }

                // SÉCURITÉ (mot de passe + biométrie regroupés)
                SectionHeader("Sécurité")
                InfoCard {
                    Row(
                        Modifier.fillMaxWidth().clickable { showChangePassword = true }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Changer le mot de passe", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                    }
                    HorizontalDivider(Modifier.padding(start = 52.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            thumbContent = null,
                            colors = iosSwitchColors()
                        )
                    }
                }

                // POINTAGE
                SectionHeader(stringResource(Res.string.profile_section_checkin))
                InfoCard {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(Res.string.profile_scan_sound), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(Res.string.profile_scan_sound_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = scanSoundEnabled,
                            onCheckedChange = onToggleScanSound,
                            thumbContent = null,
                            colors = iosSwitchColors()
                        )
                    }
                }

                // APPARENCE
                SectionHeader(stringResource(Res.string.profile_section_appearance))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        ThemeMode.Light to Res.string.theme_light,
                        ThemeMode.Dark to Res.string.theme_dark,
                        ThemeMode.System to Res.string.theme_system
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(stringResource(label)) }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Se déconnecter", color = Color.Red, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** iOS-style switch: system green when on, light grey when off, no thumb icon. */
@Composable
private fun iosSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Color(0xFF34C759), // iOS system green
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFFB9BEC7),
    uncheckedBorderColor = Color.Transparent
)

@Composable
private fun AvatarActionRow(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) { content() }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String?) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value?.takeIf { it.isNotBlank() } ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun RoleChip(role: String) {
    val color = roleColor(role)
    Text(
        roleLabel(role),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

private fun roleColor(role: String): Color = when (role) {
    Roles.STAR -> IccColors.Gold
    Roles.ADMIN -> Color(0xFF7B4DD6)
    Roles.AIDE -> IccColors.Teal
    Roles.USER -> IccColors.Blue
    else -> IccColors.Blue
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
