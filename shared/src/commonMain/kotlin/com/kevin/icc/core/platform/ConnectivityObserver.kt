package com.kevin.icc.core.platform

import kotlinx.coroutines.flow.StateFlow

/** Observes the device's internet connectivity status. */
interface ConnectivityObserver {
    val isConnected: StateFlow<Boolean>
}

expect fun createConnectivityObserver(): ConnectivityObserver
