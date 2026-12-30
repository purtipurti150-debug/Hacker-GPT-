package com.example.data

enum class SecurityToolType {
    PASSWORD,
    HASH,
    PORTS,
    WHOIS,
    TLS
}

enum class PortStatus {
    OPEN,
    CLOSED,
    FILTERED
}

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

sealed interface ChatUiState {
    data object Idle : ChatUiState
    data object Loading : ChatUiState
    data class Streaming(val partialText: String) : ChatUiState
    data class Error(val message: String) : ChatUiState
}

data class PasswordOptions(
    val length: Int = 18,
    val includeUpper: Boolean = true,
    val includeLower: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true
)

data class PasswordResult(
    val password: String,
    val entropyBits: Double,
    val strengthLabel: String
)

data class HashResult(
    val input: String,
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String,
    val base64: String
)

data class PortScanEntry(
    val port: Int,
    val service: String,
    val status: PortStatus,
    val latencyMs: Long
)

data class PortScanUiState(
    val host: String = "scanme.nmap.org",
    val isScanning: Boolean = false,
    val progress: Float = 0f,
    val results: List<PortScanEntry> = emptyList(),
    val error: String? = null,
    val completed: Boolean = false
)

data class WhoisResult(
    val domain: String,
    val ipAddresses: List<String>,
    val registrar: String,
    val createdDate: String,
    val expiryDate: String,
    val statuses: List<String>,
    val nameServers: List<String>,
    val source: String
)

data class WhoisUiState(
    val domain: String = "example.com",
    val isLoading: Boolean = false,
    val result: WhoisResult? = null,
    val error: String? = null
)

data class TlsHeaderCheck(
    val name: String,
    val present: Boolean,
    val value: String?
)

data class TlsCheckResult(
    val host: String,
    val protocol: String,
    val cipherSuite: String,
    val certSubject: String,
    val certIssuer: String,
    val validUntil: String,
    val daysRemaining: Long,
    val headers: List<TlsHeaderCheck>,
    val score: Int
)

data class TlsUiState(
    val host: String = "google.com",
    val isLoading: Boolean = false,
    val result: TlsCheckResult? = null,
    val error: String? = null
)

data class NetworkInfo(
    val isConnected: Boolean = false,
    val transportLabel: String = "Offline",
    val localIp: String = "Unavailable",
    val subnetPrefix: String = "",
    val interfaceName: String = "None",
    val dnsServers: List<String> = emptyList()
)

data class DiscoveredDevice(
    val ip: String,
    val hostname: String,
    val latencyMs: Long,
    val openPorts: List<Int>,
    val isLocalDevice: Boolean = false
)

data class NetworkScanUiState(
    val networkInfo: NetworkInfo = NetworkInfo(),
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 254,
    val devices: List<DiscoveredDevice> = emptyList(),
    val completed: Boolean = false,
    val error: String? = null
)

data class QuickSecurityTip(
    val id: String,
    val title: String,
    val detail: String,
    val checked: Boolean = false
)

data class SystemStatus(
    val aiConfigured: Boolean = false,
    val isNetworkConnected: Boolean = false,
    val networkLabel: String = "Offline",
    val toolRuns: Int = 0
)
