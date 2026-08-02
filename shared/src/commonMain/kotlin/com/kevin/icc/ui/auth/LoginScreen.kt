package com.kevin.icc.ui.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import com.kevin.icc.ui.components.scaleOnClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.ui.theme.rememberIccLogo
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.login_button
import iccmobile.shared.generated.resources.login_error_invalid_email
import iccmobile.shared.generated.resources.login_password_label
import iccmobile.shared.generated.resources.login_title
import iccmobile.shared.generated.resources.login_username_label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.height

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import com.kevin.icc.ui.components.TestTags

@Composable
fun LoginScreen(
    onLoggedIn: (AuthSession) -> Unit,
    viewModel: LoginViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Surface errors as a floating snackbar instead of a raw inline message.
    LaunchedEffect(state.error) {
        state.error?.let { message ->
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long)
            viewModel.dismissError()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 10 })
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "LogoAnim")
                val logoScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = if (state.submitting) 1.1f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "Scale"
                )
                val logoAlpha by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = if (state.submitting) 0.7f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "Alpha"
                )

                Image(
                    imageVector = rememberIccLogo(monogram = MaterialTheme.colorScheme.onBackground),
                    contentDescription = "ICC Poissy",
                    modifier = Modifier
                        .size(148.dp)
                        .graphicsLayer {
                            scaleX = logoScale
                            scaleY = logoScale
                            alpha = logoAlpha
                        }
                )
                Text(
                    "POISSY",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    stringResource(Res.string.login_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 28.dp)
                )

                OutlinedTextField(
                    value = state.login,
                    onValueChange = viewModel::onLoginChange,
                    label = { Text(stringResource(Res.string.login_username_label)) },
                    singleLine = true,
                    isError = state.login.contains("@") && !com.kevin.icc.core.util.ValidationUtils.isValidEmail(state.login),
                    supportingText = {
                        if (state.login.contains("@") && !com.kevin.icc.core.util.ValidationUtils.isValidEmail(state.login)) {
                            Text(stringResource(Res.string.login_error_invalid_email))
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.LOGIN_FIELD)
                )

                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = { Text(stringResource(Res.string.login_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag(TestTags.PASSWORD_FIELD)
                )

                com.kevin.icc.ui.components.AdaptivePrimaryButton(
                    onClick = { viewModel.submit(onLoggedIn) },
                    enabled = state.canSubmit,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(50.dp).scaleOnClick(onClick = { viewModel.submit(onLoggedIn) }).testTag(TestTags.LOGIN_BUTTON)
                ) {
                    if (state.submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp).padding(end = 8.dp),
                            strokeWidth = 2.dp,
                            color = com.kevin.icc.ui.theme.IccColors.OnNavy
                        )
                    }
                    Text(stringResource(Res.string.login_button), fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
