package com.gongshui.timerrootassistant.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import java.io.IOException
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket

/**
 * Finds the port the device advertises for ADB pairing.
 *
 * The wireless debugging page publishes its pairing port over mDNS while the
 * pairing dialog is open, so the port can be picked up without the user
 * copying it down.  Only a service on this device counts: the pairing always
 * runs against the loopback address.
 *
 * Adapted from Shizuku's AdbMdns (Apache-2.0).
 */
class AdbMdns(
    context: Context,
    private val serviceType: String,
    private val onPort: (Int) -> Unit,
) {

    private var registered = false
    private var running = false
    private var serviceName: String? = null
    private val listener = DiscoveryListener(this)
    private val nsdManager: NsdManager = context.getSystemService(NsdManager::class.java)

    fun start() {
        if (running) return
        running = true
        if (!registered) {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stop() {
        if (!running) return
        running = false
        if (registered) {
            nsdManager.stopServiceDiscovery(listener)
        }
    }

    private fun onDiscoveryStart() {
        registered = true
    }

    private fun onDiscoveryStop() {
        registered = false
    }

    private fun onServiceFound(info: NsdServiceInfo) {
        nsdManager.resolveService(info, ResolveListener(this))
    }

    private fun onServiceLost(info: NsdServiceInfo) {
        if (info.serviceName == serviceName) serviceName = null
    }

    private fun onServiceResolved(resolved: NsdServiceInfo) {
        if (!running) return
        val onThisDevice = runCatching {
            NetworkInterface.getNetworkInterfaces()
                .asSequence()
                .any { networkInterface ->
                    networkInterface.inetAddresses
                        .asSequence()
                        .any { resolved.host.hostAddress == it.hostAddress }
                }
        }.getOrDefault(false)
        if (onThisDevice && isPortAvailable(resolved.port)) {
            serviceName = resolved.serviceName
            onPort(resolved.port)
        }
    }

    /** The port is free, so nothing else on the device is holding the pairing socket. */
    private fun isPortAvailable(port: Int): Boolean = try {
        ServerSocket().use {
            it.bind(InetSocketAddress("127.0.0.1", port), 1)
            false
        }
    } catch (e: IOException) {
        true
    }

    private class DiscoveryListener(private val mdns: AdbMdns) : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(serviceType: String) {
            mdns.onDiscoveryStart()
        }

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            Log.w(TAG, "mDNS discovery could not start: $errorCode")
        }

        override fun onDiscoveryStopped(serviceType: String) {
            mdns.onDiscoveryStop()
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
            Log.w(TAG, "mDNS discovery could not stop: $errorCode")
        }

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            mdns.onServiceFound(serviceInfo)
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            mdns.onServiceLost(serviceInfo)
        }
    }

    private class ResolveListener(private val mdns: AdbMdns) : NsdManager.ResolveListener {
        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            Log.w(TAG, "mDNS service could not be resolved: $errorCode")
        }

        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
            mdns.onServiceResolved(serviceInfo)
        }
    }

    companion object {
        private const val TAG = "GsRootMdns"

        /** The service the wireless debugging page advertises its pairing port on. */
        const val PAIRING_SERVICE = "_adb-tls-pairing._tcp"
    }
}
