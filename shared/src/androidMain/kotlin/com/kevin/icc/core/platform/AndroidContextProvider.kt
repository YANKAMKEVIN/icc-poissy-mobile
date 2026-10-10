package com.kevin.icc.core.platform

import android.content.Context
import androidx.appcompat.app.AppCompatActivity

/** Holds the application context and current activity for platform actuals. */
object AndroidContextProvider {
    private var appContext: Context? = null
    // Weak: a static strong ref leaked every destroyed Activity (and its Compose tree), e.g. while
    // the driver foreground service keeps the process alive after the UI is gone.
    private var activity: java.lang.ref.WeakReference<AppCompatActivity>? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (context is AppCompatActivity) {
            activity = java.lang.ref.WeakReference(context)
        }
    }

    fun requireContext(): Context =
        appContext ?: error("AndroidContextProvider.initialize() must be called in MainActivity.onCreate")

    fun getActivity(): AppCompatActivity? = activity?.get()?.takeUnless { it.isDestroyed || it.isFinishing }
}
