package com.example.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiChatRepository
import com.example.data.ChatMessage
import com.example.data.ChatUiState
import com.example.data.FirebaseNotProvisionedException
import com.example.data.HashResult
import com.example.data.NetworkScanUiState
import com.example.data.NetworkScannerEngine
import com.example.data.PasswordOptions
import com.example.data.PasswordResult
import com.example.data.PortScanUiState
import com.example.data.QuickSecurityTip
import com.example.data.SecurityToolType
import com.example.data.SecurityToolsEngine
import com.example.data.SystemStatus
import com.example.data.TlsUiState
import com.example.data.WhoisUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "HackerGptViewModel"

class HackerGptViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository = AiChatRepository(application.applicationContext)
    private val networkEngine = NetworkScannerEngine(application.applicationContext)
    private val connectivityManager =
        application.getSystemService(ConnectivityManager::class.java)

    private var portScanJob: Job? = null
    private var networkScanJob: Job? = null
    private var chatJob: Job? = null

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _systemStatus = MutableStateFlow(
        SystemStatus(
            aiConfigured = aiRepository.isConfigured(),
            isNetworkConnected = networkEngine.getActiveNetworkInfo().isConnected,
            networkLabel = networkEngine.getActiveNetworkInfo().transportLabel,
            toolRuns = 0
        )
    )
    val systemStatus: StateFlow<SystemStatus> = _systemStatus.asStateFlow()

    private val _tips = MutableStateFlow(
        listOf(
            QuickSecurityTip("t1", "Use 16+ character passphrases", "Unique per account with a password manager"),
            QuickSecurityTip("t2", "Enable MFA / Passkeys", "Protect email, banking, and cloud accounts"),
            QuickSecurityTip("t3", "Harden Wi-Fi with WPA3", "Change default router password and turn off WPS"),
            QuickSecurityTip("t4", "Keep OS & apps patched", "Install security updates as soon as they drop"),
            QuickSecurityTip("t5", "Verify links before tapping", "Use a trusted VPN on untrusted public Wi-Fi")
        )
    )
    val tips: StateFlow<List<QuickSecurityTip>> = _tips.asStateFlow()

    // Chat state
    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                text = "Welcome to HackerGPT. Ask me about password hygiene, Wi-Fi hardening, phishing detection, TLS encryption, or defensive network scanning.",
                isUser = false
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatUiState = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val chatUiState: StateFlow<ChatUiState> = _chatUiState.asStateFlow()

    private var lastFailedPrompt: String? = null

    // Security tools state
    private val _selectedTool = MutableStateFlow(SecurityToolType.PASSWORD)
    val selectedTool: StateFlow<SecurityToolType> = _selectedTool.asStateFlow()

    private val _passwordOptions = MutableStateFlow(PasswordOptions())
    val passwordOptions: StateFlow<PasswordOptions> = _passwordOptions.asStateFlow()

    private val _passwordResult = MutableStateFlow(
        SecurityToolsEngine.generatePassword(PasswordOptions())
    )
    val passwordResult: StateFlow<PasswordResult> = _passwordResult.asStateFlow()

    private val _hashInput = MutableStateFlow("HackerGPT")
    val hashInput: StateFlow<String> = _hashInput.asStateFlow()

    private val _hashResult = MutableStateFlow<HashResult>(
        SecurityToolsEngine.computeHashes("HackerGPT")
    )
    val hashResult: StateFlow<HashResult> = _hashResult.asStateFlow()

    private val _portScanState = MutableStateFlow(PortScanUiState())
    val portScanState: StateFlow<PortScanUiState> = _portScanState.asStateFlow()

    private val _whoisState = MutableStateFlow(WhoisUiState())
    val whoisState: StateFlow<WhoisUiState> = _whoisState.asStateFlow()

    private val _tlsState = MutableStateFlow(TlsUiState())
    val tlsState: StateFlow<TlsUiState> = _tlsState.asStateFlow()

    // Network scanner state
    private val _networkScanState = MutableStateFlow(
        NetworkScanUiState(networkInfo = networkEngine.getActiveNetworkInfo())
    )
    val networkScanState: StateFlow<NetworkScanUiState> = _networkScanState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetworkTelemetry()
        }

        override fun onLost(network: Network) {
            refreshNetworkTelemetry()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: android.net.NetworkCapabilities
        ) {
            refreshNetworkTelemetry()
        }
    }

    init {
        try {
            connectivityManager?.registerNetworkCallback(
                NetworkRequest.Builder().build(),
                networkCallback
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register NetworkCallback", e)
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }

    fun dismissSplash() {
        _showSplash.value = false
    }

    fun toggleTip(id: String) {
        _tips.update { list ->
            list.map { if (it.id == id) it.copy(checked = !it.checked) else it }
        }
    }

    fun refreshNetworkTelemetry() {
        val info = networkEngine.getActiveNetworkInfo()
        _systemStatus.update {
            it.copy(
                aiConfigured = aiRepository.isConfigured(),
                isNetworkConnected = info.isConnected,
                networkLabel = info.transportLabel
            )
        }
        _networkScanState.update { it.copy(networkInfo = info) }
    }

    private fun incrementToolRuns() {
        _systemStatus.update { it.copy(toolRuns = it.toolRuns + 1) }
    }

    // ─── AI Chat ───
    fun sendChatMessage(rawText: String) {
        val prompt = rawText.trim()
        if (prompt.isEmpty()) return
        if (_chatUiState.value is ChatUiState.Loading || _chatUiState.value is ChatUiState.Streaming) {
            return
        }

        val priorHistory = _chatMessages.value
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = prompt,
            isUser = true
        )
        _chatMessages.update { it + userMsg }
        lastFailedPrompt = prompt
        _chatUiState.value = ChatUiState.Loading

        chatJob = viewModelScope.launch {
            try {
                val reply = aiRepository.streamReply(
                    history = priorHistory,
                    userPrompt = prompt,
                    onPartial = { partial ->
                        _chatUiState.value = ChatUiState.Streaming(partial)
                    }
                )
                _chatMessages.update {
                    it + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        text = reply,
                        isUser = false
                    )
                }
                lastFailedPrompt = null
                _chatUiState.value = ChatUiState.Idle
                incrementToolRuns()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                val msg = "Request timed out. Check your connection and retry."
                _chatUiState.value = ChatUiState.Error(msg)
                appendErrorBubble(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNotProvisionedException) {
                Log.w(TAG, "Firebase AI Logic is not yet provisioned", e)
                val msg = e.message ?: "Firebase AI setup is pending."
                _chatUiState.value = ChatUiState.Error(msg)
                appendErrorBubble(msg)
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach Gemini AI right now."
                _chatUiState.value = ChatUiState.Error(msg)
                appendErrorBubble(msg)
            }
        }
    }

    private fun appendErrorBubble(message: String) {
        _chatMessages.update {
            it + ChatMessage(
                id = UUID.randomUUID().toString(),
                text = message,
                isUser = false,
                isError = true
            )
        }
    }

    fun retryLastChatMessage() {
        val prompt = lastFailedPrompt ?: return
        _chatMessages.update { list ->
            val trimmed = list.toMutableList()
            if (trimmed.lastOrNull()?.isError == true) {
                trimmed.removeAt(trimmed.lastIndex)
            }
            if (trimmed.lastOrNull()?.isUser == true && trimmed.lastOrNull()?.text == prompt) {
                trimmed.removeAt(trimmed.lastIndex)
            }
            trimmed
        }
        _chatUiState.value = ChatUiState.Idle
        sendChatMessage(prompt)
    }

    fun clearChat() {
        chatJob?.cancel()
        lastFailedPrompt = null
        _chatUiState.value = ChatUiState.Idle
        _chatMessages.value = listOf(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                text = "Conversation cleared. What cybersecurity topic would you like to explore next?",
                isUser = false
            )
        )
    }

    // ─── Tools ───
    fun selectTool(tool: SecurityToolType) {
        _selectedTool.value = tool
    }

    fun updatePasswordOptions(options: PasswordOptions) {
        val safeOptions = if (!options.includeUpper && !options.includeLower &&
            !options.includeDigits && !options.includeSymbols
        ) {
            options.copy(includeLower = true)
        } else {
            options
        }
        _passwordOptions.value = safeOptions
        _passwordResult.value = SecurityToolsEngine.generatePassword(safeOptions)
    }

    fun regeneratePassword() {
        _passwordResult.value = SecurityToolsEngine.generatePassword(_passwordOptions.value)
        incrementToolRuns()
    }

    fun updateHashInput(text: String) {
        _hashInput.value = text
        _hashResult.value = SecurityToolsEngine.computeHashes(text)
    }

    fun computeHashesExplicit() {
        _hashResult.value = SecurityToolsEngine.computeHashes(_hashInput.value)
        incrementToolRuns()
    }

    fun updatePortHost(host: String) {
        _portScanState.update { it.copy(host = host, error = null) }
    }

    fun runPortScan(overrideHost: String? = null) {
        val targetHost = (overrideHost ?: _portScanState.value.host).trim()
        if (targetHost.isBlank()) {
            _portScanState.update { it.copy(error = "Enter a valid hostname or IP address.") }
            return
        }
        portScanJob?.cancel()
        _portScanState.value = PortScanUiState(
            host = targetHost,
            isScanning = true,
            progress = 0f,
            results = emptyList(),
            error = null,
            completed = false
        )
        portScanJob = viewModelScope.launch {
            try {
                val results = SecurityToolsEngine.scanPorts(targetHost) { progress, entries ->
                    _portScanState.update {
                        it.copy(progress = progress, results = entries)
                    }
                }
                _portScanState.update {
                    it.copy(
                        isScanning = false,
                        progress = 1f,
                        results = results,
                        completed = true
                    )
                }
                incrementToolRuns()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Port scan failed for $targetHost", e)
                _portScanState.update {
                    it.copy(
                        isScanning = false,
                        error = e.localizedMessage ?: "Unable to resolve or scan host."
                    )
                }
            }
        }
    }

    fun stopPortScan() {
        portScanJob?.cancel()
        _portScanState.update { it.copy(isScanning = false) }
    }

    fun updateWhoisDomain(domain: String) {
        _whoisState.update { it.copy(domain = domain, error = null) }
    }

    fun runWhoisLookup() {
        val domain = _whoisState.value.domain.trim()
        _whoisState.update { it.copy(isLoading = true, error = null, result = null) }
        viewModelScope.launch {
            try {
                val result = SecurityToolsEngine.lookupWhois(domain)
                _whoisState.update { it.copy(isLoading = false, result = result) }
                incrementToolRuns()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "WHOIS lookup failed for $domain", e)
                _whoisState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Domain lookup failed."
                    )
                }
            }
        }
    }

    fun updateTlsHost(host: String) {
        _tlsState.update { it.copy(host = host, error = null) }
    }

    fun runTlsCheck() {
        val host = _tlsState.value.host.trim()
        _tlsState.update { it.copy(isLoading = true, error = null, result = null) }
        viewModelScope.launch {
            try {
                val result = SecurityToolsEngine.checkTls(host)
                _tlsState.update { it.copy(isLoading = false, result = result) }
                incrementToolRuns()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "TLS check failed for $host", e)
                _tlsState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "TLS handshake or inspection failed."
                    )
                }
            }
        }
    }

    // ─── Network Scanner ───
    fun startNetworkScan() {
        val info = networkEngine.getActiveNetworkInfo()
        _networkScanState.update {
            it.copy(
                networkInfo = info,
                isScanning = true,
                scannedCount = 0,
                totalCount = 254,
                devices = emptyList(),
                completed = false,
                error = null
            )
        }
        if (!info.isConnected || info.subnetPrefix.isBlank()) {
            _networkScanState.update {
                it.copy(
                    isScanning = false,
                    error = "Connect to Wi-Fi or an active IPv4 network to scan local hosts."
                )
            }
            return
        }
        networkScanJob?.cancel()
        networkScanJob = viewModelScope.launch {
            try {
                val found = networkEngine.scanSubnet(info) { scanned, total, devices ->
                    _networkScanState.update {
                        it.copy(
                            scannedCount = scanned,
                            totalCount = total,
                            devices = devices
                        )
                    }
                }
                _networkScanState.update {
                    it.copy(
                        isScanning = false,
                        scannedCount = 254,
                        devices = found,
                        completed = true
                    )
                }
                incrementToolRuns()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Network scan failed", e)
                _networkScanState.update {
                    it.copy(
                        isScanning = false,
                        error = e.localizedMessage ?: "Network scan interrupted."
                    )
                }
            }
        }
    }

    fun stopNetworkScan() {
        networkScanJob?.cancel()
        _networkScanState.update { it.copy(isScanning = false) }
    }
}
