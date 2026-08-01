package com.kevin.icc.core.platform

import android.content.Context

/** Holds the application context for platform actuals (storage, location, camera). */
object AndroidContextProvider {
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        appContext ?: error("AndroidContextProvider.initialize() must be called in MainActivity.onCreate")
}
