package com.kevin.icc.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kevin.icc.ui.components.AppGlyph
import com.kevin.icc.ui.components.AppIcon
import com.kevin.icc.ui.theme.rememberIccLogo
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.biometric_title
import iccmobile.shared.generated.resources.nav_logout
import org.jetbrains.compose.resources.stringResource

@Composable
fun BiometricLockScreen(
    onRetry: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Current ICC branding (same vector logo as the login screen).
        Image(
            imageVector = rememberIccLogo(monogram = MaterialTheme.colorScheme.onBackground),
            contentDescription = "ICC Poissy",
            modifier = Modifier.size(112.dp)
        )

        Spacer(Modifier.height(20.dp))

        AppIcon(AppGlyph.Fingerprint, sizeDp = 40, tint = MaterialTheme.colorScheme.primary)

        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(Res.string.biometric_title),
            style = MaterialTheme.typography.headlineSmall
        )
        
        Spacer(Modifier.height(32.dp))
        
        Button(onClick = onRetry) {
            Text("Déverrouiller")
        }
        
        Spacer(Modifier.height(16.dp))
        
        TextButton(onClick = onLogout) {
            Text(stringResource(Res.string.nav_logout))
        }
    }
}
