package com.kevin.icc.core.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private class AndroidConnectivityObserver : ConnectivityObserver {
    private val cm = AndroidContextProvider.requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    private val _isConnected = MutableStateFlow(checkNow())
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val activeNetworks = mutableSetOf<Network>()

    init {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activeNetworks.add(network)
                _isConnected.value = true
            }

            override fun onLost(network: Network) {
                activeNetworks.remove(network)
                _isConnected.value = activeNetworks.isNotEmpty()
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    activeNetworks.add(network)
                } else {
                    activeNetworks.remove(network)
                }
                _isConnected.value = activeNetworks.isNotEmpty()
            }
        })
    }

    private fun checkNow(): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

actual fun createConnectivityObserver(): ConnectivityObserver = AndroidConnectivityObserver()
