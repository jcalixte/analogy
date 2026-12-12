package dev.apoena.analogy.enforcement

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager

/**
 * Reports the SSID of the currently joined wifi network, or null when not on wifi.
 *
 * The Home Network is matched by name, never by access point: a mesh handover or a
 * 2.4/5GHz band switch changes the BSSID, and Restriction failing open silently would be
 * the worst possible failure mode.
 */
class HomeNetworkMonitor(
    context: Context,
    private val onSsidChanged: (String?) -> Unit,
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var current: String? = null

    private val callback = object : ConnectivityManager.NetworkCallback(
        FLAG_INCLUDE_LOCATION_INFO
    ) {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            emit(readSsid(capabilities))
        }

        override fun onLost(network: Network) = emit(null)
    }

    fun start() {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivity.registerNetworkCallback(request, callback)
    }

    fun stop() = runCatching { connectivity.unregisterNetworkCallback(callback) }.let { }

    /**
     * Android redacts the SSID per callback registration, so a permission granted or system
     * location switched on after [start] stays invisible until the callback is registered again.
     */
    fun restart() {
        stop()
        start()
    }

    private fun emit(ssid: String?) {
        if (ssid == current) return
        current = ssid
        onSsidChanged(ssid)
    }

    companion object {
        /**
         * Without precise location and system location on, Android reports every network as
         * unknown, which reads exactly like being off the Home Network.
         */
        fun canReadSsid(context: Context): Boolean =
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED &&
                context.getSystemService(LocationManager::class.java)?.isLocationEnabled == true

        /** WifiInfo hands back the SSID wrapped in quotes, and a placeholder when unreadable. */
        fun readSsid(capabilities: NetworkCapabilities): String? =
            (capabilities.transportInfo as? WifiInfo)?.ssid
                ?.removeSurrounding("\"")
                ?.takeUnless { it.isBlank() || it == WifiManager.UNKNOWN_SSID }
    }
}
