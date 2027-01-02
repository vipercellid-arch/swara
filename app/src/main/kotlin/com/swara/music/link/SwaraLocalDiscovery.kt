package com.swara.music.link

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Swara v2.7.5 Cross-Device Local Discovery (mDNS / NSD + SSDP / UPnP).
 * Enables Huawei HarmonyOS / EMUI and non-GMS tablets to discover Swara Link,
 * Chromecast, and DLNA/UPnP speakers & TVs on the same Wi-Fi network without Google Play Services.
 */
data class LocalDiscoveredDevice(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val protocol: String, // "Swara Link", "Cast (mDNS)", "DLNA / UPnP"
)

object SwaraLocalDiscovery {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _devices = MutableStateFlow<List<LocalDiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<LocalDiscoveredDevice>> = _devices.asStateFlow()

    @Volatile private var activeNsd: NsdManager? = null
    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()

    fun startDiscovery(context: Context) {
        stopDiscovery()
        val appCtx = context.applicationContext
        val nsd = appCtx.getSystemService(Context.NSD_SERVICE) as? NsdManager
        activeNsd = nsd
        if (nsd != null) {
            discoverNsdType(nsd, "_swara-link._tcp.", "Swara Link")
            discoverNsdType(nsd, "_googlecast._tcp.", "Cast (mDNS)")
        }
        scope.launch { discoverSsdpUpnp() }
    }

    fun stopDiscovery() {
        val nsd = activeNsd ?: return
        listeners.forEach { listener -> runCatching { nsd.stopServiceDiscovery(listener) } }
        listeners.clear()
        activeNsd = null
    }

    private fun discoverNsdType(nsd: NsdManager, serviceType: String, protocol: String) {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val id = "${protocol}_${serviceInfo.serviceName}"
                _devices.value = _devices.value.filterNot { it.id == id }
            }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                runCatching {
                    @Suppress("DEPRECATION")
                    nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = info.host?.hostAddress ?: return
                            upsertDevice(
                                LocalDiscoveredDevice(
                                    id = "${protocol}_${info.serviceName}",
                                    name = info.serviceName.ifBlank { host },
                                    host = host,
                                    port = info.port,
                                    protocol = protocol,
                                ),
                            )
                        }
                    })
                }
            }
        }
        listeners.add(listener)
        runCatching { nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun discoverSsdpUpnp() {
        runCatching {
            val query = buildString {
                append("M-SEARCH * HTTP/1.1\r\n")
                append("HOST: 239.255.255.250:1900\r\n")
                append("MAN: \"ssdp:discover\"\r\n")
                append("MX: 2\r\n")
                append("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            DatagramSocket().use { socket ->
                socket.soTimeout = 2500
                val group = InetAddress.getByName("239.255.255.250")
                socket.send(DatagramPacket(query, query.size, group, 1900))
                val buf = ByteArray(2048)
                val endAt = System.currentTimeMillis() + 2600L
                while (System.currentTimeMillis() < endAt) {
                    val packet = DatagramPacket(buf, buf.size)
                    runCatching { socket.receive(packet) }.onFailure { break }
                    val resp = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val host = packet.address?.hostAddress ?: continue
                    val server = resp.lineSequence()
                        .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim().orEmpty()
                    val label = server.substringBefore("/").ifBlank { "Speaker / TV ($host)" }
                    upsertDevice(
                        LocalDiscoveredDevice(
                            id = "DLNA_$host",
                            name = label,
                            host = host,
                            port = 1900,
                            protocol = "DLNA / UPnP",
                        ),
                    )
                }
            }
        }
    }

    private fun upsertDevice(device: LocalDiscoveredDevice) {
        val current = _devices.value.filterNot { it.id == device.id }
        _devices.value = current + device
    }
}
