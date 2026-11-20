package com.kevin.icc.android

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.kevin.icc.App
import com.kevin.icc.core.logging.initLogger
import com.kevin.icc.core.platform.AndroidContextProvider
import com.kevin.icc.core.platform.AppBuildConfig
import com.kevin.icc.core.platform.AndroidPermissions
import kotlinx.coroutines.CompletableDeferred

class MainActivity : AppCompatActivity() {

    private var pendingPermission: CompletableDeferred<Boolean>? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingPermission?.complete(granted)
            pendingPermission = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Leave the launch theme (logo on the login background) for the regular one.
        setTheme(R.style.Theme_IccMobile)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AndroidContextProvider.initialize(this)
        AppBuildConfig.isDevEnvironment = BuildConfig.FLAVOR == "dev"
        AppBuildConfig.versionName = BuildConfig.VERSION_NAME
        initLogger()

        // Bridge suspend permission requests (e.g. driver GPS) to the system prompt.
        AndroidPermissions.bind { permission ->
            val deferred = CompletableDeferred<Boolean>()
            pendingPermission = deferred
            permissionLauncher.launch(permission)
            deferred.await()
        }

        setContent {
            App()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
