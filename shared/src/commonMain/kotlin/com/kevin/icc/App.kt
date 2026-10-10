package com.kevin.icc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.di.appModule
import com.kevin.icc.ui.auth.LoginScreen
import com.kevin.icc.ui.auth.BiometricLockScreen
import com.kevin.icc.ui.root.RootScreen
import com.kevin.icc.ui.root.RootState
import com.kevin.icc.ui.root.RootViewModel
import com.kevin.icc.ui.theme.IccTheme
import androidx.compose.ui.platform.testTag
import com.kevin.icc.ui.components.TestTags
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.state_offline_mode
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinApplication
import org.koin.compose.viewmodel.koinViewModel
import org.koin.dsl.koinConfiguration

@Composable
fun App() {
    // Coil image loader with the Ktor network fetcher (required for network images on iOS/K-N).
    coil3.compose.setSingletonImageLoaderFactory { context ->
        coil3.ImageLoader.Builder(context)
            .components { add(coil3.network.ktor3.KtorNetworkFetcherFactory()) }
            .build()
    }
    KoinApplication(koinConfiguration { modules(appModule) }) {
        IccTheme {
            val rootViewModel = koinViewModel<RootViewModel>()
            val state by rootViewModel.state.collectAsStateWithLifecycle()
            val globalError by rootViewModel.globalError.collectAsStateWithLifecycle()
            
            val isConnected by rootViewModel.isConnected.collectAsStateWithLifecycle()
            
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(globalError) {
                globalError?.let { error ->
                    snackbarHostState.showSnackbar(error.userMessage())
                    rootViewModel.dismissGlobalError()
                }
            }

            androidx.compose.material3.Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { _ ->
                // Each screen (RootScreen / LoginScreen) owns its own Scaffold and window insets,
                // so we must NOT re-apply the Scaffold padding here — that would double the insets
                // and make the top/bottom bars too tall.
                Column(Modifier.fillMaxSize()) {
                    if (!isConnected) {
                        Box(
                            Modifier.fillMaxWidth().background(Color.Red.copy(alpha = 0.8f))
                                .statusBarsPadding().padding(4.dp).testTag(TestTags.OFFLINE_BANNER),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                stringResource(Res.string.state_offline_mode),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    
                    Box(Modifier.weight(1f)) {
                        when (val s = state) {
                            RootState.Restoring, RootState.LoggingOut -> com.kevin.icc.ui.components.LoadingState()
                            RootState.BiometricLocked -> BiometricLockScreen(
                                onRetry = rootViewModel::unlockWithBiometric,
                                onLogout = rootViewModel::logout
                            )
                            RootState.LoggedOut -> LoginScreen(onLoggedIn = rootViewModel::onLoggedIn)
                            // Screen ViewModels live in a per-session store, cleared at logout.
                            is RootState.LoggedIn -> androidx.compose.runtime.CompositionLocalProvider(
                                androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides
                                    rootViewModel.sessionViewModelStoreOwner
                            ) {
                                RootScreen(
                                    session = s.session,
                                    onLogout = rootViewModel::logout
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
