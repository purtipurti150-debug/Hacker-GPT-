package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

class NetworkScannerEngine(private val context: Context) {

    fun getActiveNetworkInfo(): NetworkInfo {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }

        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()

        val interfacePair = findPrimaryIpv4Interface()
        val localIp = interfacePair?.first ?: linkProps?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
            ?: "Unavailable"
        val ifaceName = linkProps?.interfaceName ?: interfacePair?.second ?: "None"
        val prefix = if (localIp.count { it == '.' } == 3) {
            localIp.substringBeforeLast('.')
        } else {
            ""
        }

        return NetworkInfo(
            isConnected = caps != null,
            transportLabel = transport,
            localIp = localIp,
            subnetPrefix = prefix,
            interfaceName = ifaceName,
            dnsServers = dnsServers
        )
    }

    private fun findPrimaryIpv4Interface(): Pair<String, String>? = try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        var found: Pair<String, String>? = null
        while (interfaces != null && interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            if (!ni.isUp || ni.isLoopback) continue
            val addrs = ni.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress ?: continue
                    found = host to ni.name
                    if (ni.name.startsWith("wlan") || ni.name.startsWith("eth")) {
                        return found
                    }
                }
            }
        }
        found
    } catch (_: Exception) {
        null
    }

    suspend fun scanSubnet(
        networkInfo: NetworkInfo,
        onProgress: (scanned: Int, total: Int, found: List<DiscoveredDevice>) -> Unit
    ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
        val prefix = networkInfo.subnetPrefix
        require(prefix.isNotBlank()) { "No active IPv4 subnet detected." }

        val discovered = mutableListOf<DiscoveredDevice>()
        val total = 254

        // Always include the local device first with real hostname.
        val localHostName = try {
            InetAddress.getByName(networkInfo.localIp).hostName
        } catch (_: Exception) {
            "This Device"
        }
        discovered.add(
            DiscoveredDevice(
                ip = networkInfo.localIp,
                hostname = if (localHostName == networkInfo.localIp) "This Device" else localHostName,
                latencyMs = 1L,
                openPorts = emptyList(),
                isLocalDevice = true
            )
        )
        onProgress(0, total, discovered.toList())

        val batchSize = 24
        val allHosts = (1..254).map { "$prefix.$it" }
        var scanned = 0

        for (batch in allHosts.chunked(batchSize)) {
            currentCoroutineContext().ensureActive()
            val hits = coroutineScope {
                batch.map { ip ->
                    async(Dispatchers.IO) {
                        if (ip == networkInfo.localIp) return@async null
                        val start = System.currentTimeMillis()
                        val addr = try {
                            InetAddress.getByName(ip)
                        } catch (_: Exception) {
                            return@async null
                        }
                        val reachable = try {
                            addr.isReachable(280)
                        } catch (_: Exception) {
                            false
                        }
                        val quickPorts = if (reachable) {
                            SecurityToolsEngine.probeCommonPortsQuick(ip, timeoutMs = 180)
                        } else {
                            // Try TCP connect on common router/web ports in case ICMP is blocked.
                            SecurityToolsEngine.probeCommonPortsQuick(ip, timeoutMs = 140)
                        }
                        if (!reachable && quickPorts.isEmpty()) {
                            return@async null
                        }
                        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                        val hostName = try {
                            val resolved = addr.canonicalHostName
                            if (resolved == ip) "Network Host" else resolved
                        } catch (_: Exception) {
                            "Network Host"
                        }
                        DiscoveredDevice(
                            ip = ip,
                            hostname = hostName,
                            latencyMs = elapsed,
                            openPorts = quickPorts,
                            isLocalDevice = false
                        )
                    }
                }.awaitAll().filterNotNull()
            }
            scanned += batch.size
            if (hits.isNotEmpty()) {
                discovered.addAll(hits)
            }
            onProgress(scanned.coerceAtMost(total), total, discovered.toList())
        }
        discovered.toList()
    }
}
