package com.kevin.icc.ui.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.VisualTransformation
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.ui.theme.IccColors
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
import iccmobile.shared.generated.resources.login_forgot_message
import iccmobile.shared.generated.resources.login_forgot_password
import iccmobile.shared.generated.resources.login_forgot_title
import iccmobile.shared.generated.resources.login_version
import iccmobile.shared.generated.resources.action_understood
import androidx.compose.material3.TextButton
import com.kevin.icc.ui.components.AdaptiveAlertDialog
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
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotPassword by remember { mutableStateOf(false) }

    if (showForgotPassword) {
        AdaptiveAlertDialog(
            title = stringResource(Res.string.login_forgot_title),
            message = stringResource(Res.string.login_forgot_message),
            confirmText = stringResource(Res.string.action_understood),
            dismissText = null,
            onConfirm = { showForgotPassword = false },
            onDismiss = { showForgotPassword = false }
        )
    }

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
            val density = LocalDensity.current
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val imeVisible = imeBottomPx > 0
            // Bottom inset = max(navigation bar, keyboard) instead of stacking both:
            // the keyboard already sits over the nav bar, so adding both leaves a gap.
            val navBottomPx = with(density) { padding.calculateBottomPadding().toPx() }
            val bottomInset = with(density) { maxOf(imeBottomPx.toFloat(), navBottomPx).toDp() }
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
                    .padding(top = padding.calculateTopPadding(), bottom = bottomInset)
            ) {
              Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(24.dp),
                // Centered when idle; bottom-anchored when the keyboard is up so the
                // form hugs the keyboard (no white gap under the focused field).
                verticalArrangement = if (imeVisible) Arrangement.Bottom else Arrangement.Center,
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

                // Shrink the logo while the keyboard is up so the whole form fits above it.
                val logoSize by animateDpAsState(
                    targetValue = if (imeVisible) 72.dp else 148.dp,
                    label = "logoSize"
                )
                Image(
                    imageVector = rememberIccLogo(monogram = MaterialTheme.colorScheme.onBackground),
                    contentDescription = "ICC Poissy",
                    modifier = Modifier
                        .size(logoSize)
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
                    modifier = Modifier.padding(top = 6.dp, bottom = if (imeVisible) 16.dp else 28.dp)
                )

                val emailError = state.login.contains("@") &&
                    !com.kevin.icc.core.util.ValidationUtils.isValidEmail(state.login)
                val passwordTransform: VisualTransformation =
                    if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation()
                val eyeIcon: @Composable () -> Unit = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Masquer" else "Afficher"
                        )
                    }
                }

                if (isIOS) {
                    // iOS: both fields grouped in one rounded card, labels above, divider between.
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        IosLoginField(
                            label = stringResource(Res.string.login_username_label),
                            value = state.login,
                            onValueChange = viewModel::onLoginChange,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                            fieldModifier = Modifier.testTag(TestTags.LOGIN_FIELD)
                        )
                        HorizontalDivider(Modifier.padding(start = 16.dp))
                        IosLoginField(
                            label = stringResource(Res.string.login_password_label),
                            value = state.password,
                            onValueChange = viewModel::onPasswordChange,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            visualTransformation = passwordTransform,
                            trailing = eyeIcon,
                            fieldModifier = Modifier.testTag(TestTags.PASSWORD_FIELD)
                        )
                    }
                    if (emailError) {
                        Text(
                            stringResource(Res.string.login_error_invalid_email),
                            color = Color(0xFFFF3B30),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 4.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = state.login,
                        onValueChange = viewModel::onLoginChange,
                        label = { Text(stringResource(Res.string.login_username_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        isError = emailError,
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                        supportingText = { if (emailError) Text(stringResource(Res.string.login_error_invalid_email)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().testTag(TestTags.LOGIN_FIELD)
                    )
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = { Text(stringResource(Res.string.login_password_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                        trailingIcon = eyeIcon,
                        visualTransformation = passwordTransform,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag(TestTags.PASSWORD_FIELD)
                    )
                }

                com.kevin.icc.ui.components.AdaptivePrimaryButton(
                    onClick = { viewModel.submit(onLoggedIn) },
                    enabled = state.canSubmit,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(50.dp).scaleOnClick(onClick = { viewModel.submit(onLoggedIn) }).testTag(TestTags.LOGIN_BUTTON)
                ) {
                    if (state.submitting) {
                        CircularProgressIndicator(
                            // padding BEFORE size so the arc stays in a square box (no wobble).
                            modifier = Modifier.padding(end = 8.dp).size(18.dp),
                            strokeWidth = 2.dp,
                            color = com.kevin.icc.ui.theme.IccColors.OnNavy
                        )
                    }
                    Text(stringResource(Res.string.login_button), fontWeight = FontWeight.Black)
                }

                // A servant locked out on Sunday morning knows who can help, without looking for someone.
                TextButton(
                    onClick = { showForgotPassword = true },
                    modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)
                ) {
                    Text(stringResource(Res.string.login_forgot_password), color = IccColors.Blue, fontWeight = FontWeight.SemiBold)
                }
              }
              val version = com.kevin.icc.core.platform.AppBuildConfig.versionName
              if (version.isNotBlank() && !imeVisible) {
                  Text(
                      stringResource(Res.string.login_version, version),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                  )
              }
            }
        }
    }
}

/** One field inside the iOS grouped login card: uppercase label above + inline input (no icon). */
@Composable
private fun IosLoginField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    fieldModifier: Modifier = Modifier
) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp)
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(IccColors.Blue),
                modifier = Modifier.fillMaxWidth().then(fieldModifier)
            )
        }
        if (trailing != null) trailing()
    }
}
