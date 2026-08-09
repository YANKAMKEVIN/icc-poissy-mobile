package com.kevin.icc.core.platform

import android.content.Context
import androidx.appcompat.app.AppCompatActivity

/** Holds the application context and current activity for platform actuals. */
object AndroidContextProvider {
    private var appContext: Context? = null
    private var activity: AppCompatActivity? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (context is AppCompatActivity) {
            activity = context
        }
    }

    fun requireContext(): Context =
        appContext ?: error("AndroidContextProvider.initialize() must be called in MainActivity.onCreate")

    fun getActivity(): AppCompatActivity? = activity
}
