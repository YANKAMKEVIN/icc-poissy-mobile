package com.kevin.icc.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.core.platform.PlatformBackHandler
import com.kevin.icc.core.util.PasswordPolicy
import com.kevin.icc.core.util.PasswordStrength
import com.kevin.icc.ui.components.AdaptiveTextField
import com.kevin.icc.ui.theme.IccColors
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = koinViewModel()
) {
    var current by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    PlatformBackHandler { onBack() }
    LaunchedEffect(state.done) { if (state.done) onBack() }

    val strength = PasswordPolicy.evaluate(newPass)
    val mismatch = confirm.isNotEmpty() && newPass != confirm
    val matches = confirm.isNotEmpty() && newPass == confirm
    val canSubmit = current.isNotBlank() && PasswordPolicy.isAcceptable(newPass) &&
        newPass == confirm && !state.saving

    val transform: VisualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val eye: @Composable () -> Unit = {
        IconButton(onClick = { visible = !visible }) {
            Icon(
                if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (visible) "Masquer" else "Afficher"
            )
        }
    }
    val pwKeyboard = KeyboardOptions(keyboardType = KeyboardType.Password)

    // Push-in entrance: slide from the right (iOS-like navigation push).
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val screenIn by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(300),
        label = "changePwdIn"
    )

    Scaffold(
        modifier = Modifier.graphicsLayer { translationX = (1f - screenIn) * size.width },
        topBar = {
            TopAppBar(
                title = { Text("Mot de passe", fontWeight = FontWeight.Black) },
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AdaptiveTextField(
                value = current, onValueChange = { current = it },
                label = "Mot de passe actuel",
                visualTransformation = transform, keyboardOptions = pwKeyboard, trailingIcon = eye
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdaptiveTextField(
                    value = newPass, onValueChange = { newPass = it },
                    label = "Nouveau mot de passe",
                    visualTransformation = transform, keyboardOptions = pwKeyboard, trailingIcon = eye
                )
                PasswordStrengthMeter(strength)
                RequirementRow("Au moins 8 caractères", newPass.length >= PasswordPolicy.MIN_LENGTH)
                RequirementRow("Au moins un chiffre", PasswordPolicy.hasDigit(newPass))
                RequirementRow("Au moins un caractère spécial", PasswordPolicy.hasSpecial(newPass))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AdaptiveTextField(
                    value = confirm, onValueChange = { confirm = it },
                    label = "Confirmer le nouveau mot de passe",
                    isError = mismatch,
                    visualTransformation = transform, keyboardOptions = pwKeyboard
                )
                if (mismatch) {
                    Text("Les mots de passe ne sont pas identiques", color = Weak, style = MaterialTheme.typography.bodySmall)
                } else if (matches) {
                    Text("✓ Les mots de passe correspondent", color = Strong, style = MaterialTheme.typography.bodySmall)
                }
            }

            state.error?.let {
                Text(it, color = Weak, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { viewModel.submit(current, newPass, confirm) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = IccColors.Blue),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private val Weak = Color(0xFFEF4444)
private val Medium = Color(0xFFF59E0B)
private val Strong = Color(0xFF22C55E)

@Composable
private fun PasswordStrengthMeter(strength: PasswordStrength) {
    val (filled, color, label) = when (strength) {
        PasswordStrength.None -> Triple(0, Color.Gray, "")
        PasswordStrength.Weak -> Triple(1, Weak, "Faible")
        PasswordStrength.Medium -> Triple(2, Medium, "Moyen (accepté)")
        PasswordStrength.Excellent -> Triple(3, Strong, "Excellent")
    }
    val track = MaterialTheme.colorScheme.surfaceVariant
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i < filled) color else track)
                )
            }
        }
        if (label.isNotEmpty()) {
            Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RequirementRow(text: String, met: Boolean) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (met) "✓" else "•", color = if (met) Strong else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
