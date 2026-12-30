package com.example.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import kotlin.math.log2

object SecurityToolsEngine {

    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#$%^&*()-_=+[]{}?"
    private val secureRandom = SecureRandom()

    val commonPorts: List<Pair<Int, String>> = listOf(
        21 to "FTP",
        22 to "SSH",
        23 to "Telnet",
        25 to "SMTP",
        53 to "DNS",
        80 to "HTTP",
        110 to "POP3",
        143 to "IMAP",
        443 to "HTTPS",
        445 to "SMB",
        3306 to "MySQL",
        3389 to "RDP",
        5432 to "PostgreSQL",
        8080 to "HTTP-Alt"
    )

    fun generatePassword(options: PasswordOptions): PasswordResult {
        val pool = buildString {
            if (options.includeUpper) append(UPPER)
            if (options.includeLower) append(LOWER)
            if (options.includeDigits) append(DIGITS)
            if (options.includeSymbols) append(SYMBOLS)
            if (isEmpty()) append(LOWER + UPPER + DIGITS)
        }
        val length = options.length.coerceIn(8, 48)
        val chars = CharArray(length) {
            pool[secureRandom.nextInt(pool.length)]
        }
        val entropy = length * log2(pool.length.toDouble())
        val strength = when {
            entropy >= 100 -> "Military Grade"
            entropy >= 75 -> "Very Strong"
            entropy >= 55 -> "Strong"
            entropy >= 40 -> "Moderate"
            else -> "Weak"
        }
        return PasswordResult(
            password = String(chars),
            entropyBits = entropy,
            strengthLabel = strength
        )
    }

    fun computeHashes(rawInput: String): HashResult {
        val bytes = rawInput.toByteArray(Charsets.UTF_8)
        return HashResult(
            input = rawInput,
            md5 = digestHex("MD5", bytes),
            sha1 = digestHex("SHA-1", bytes),
            sha256 = digestHex("SHA-256", bytes),
            sha512 = digestHex("SHA-512", bytes),
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        )
    }

    private fun digestHex(algorithm: String, input: ByteArray): String =
        MessageDigest.getInstance(algorithm)
            .digest(input)
            .joinToString("") { "%02x".format(it) }

    suspend fun scanPorts(
        rawHost: String,
        timeoutMs: Int = 700,
        onProgress: (Float, List<PortScanEntry>) -> Unit
    ): List<PortScanEntry> = withContext(Dispatchers.IO) {
        val host = rawHost.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
        require(host.isNotBlank()) { "Enter a valid hostname or IP address." }

        // Resolve once up front so invalid hosts fail fast.
        val resolved = InetAddress.getByName(host)
        val accumulated = mutableListOf<PortScanEntry>()

        commonPorts.forEachIndexed { index, (port, service) ->
            val start = System.currentTimeMillis()
            val status = try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(resolved, port), timeoutMs)
                    PortStatus.OPEN
                }
            } catch (_: java.net.SocketTimeoutException) {
                PortStatus.FILTERED
            } catch (_: Exception) {
                PortStatus.CLOSED
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            accumulated.add(
                PortScanEntry(
                    port = port,
                    service = service,
                    status = status,
                    latencyMs = elapsed
                )
            )
            onProgress((index + 1).toFloat() / commonPorts.size.toFloat(), accumulated.toList())
        }
        accumulated.toList()
    }

    suspend fun lookupWhois(rawDomain: String): WhoisResult = withContext(Dispatchers.IO) {
        val domain = rawDomain.trim()
            .lowercase(Locale.US)
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
        require(domain.contains('.') && !domain.contains(' ')) {
            "Enter a valid domain name (e.g. example.com)."
        }

        val ipList = try {
            InetAddress.getAllByName(domain).mapNotNull { it.hostAddress }.distinct()
        } catch (_: Exception) {
            emptyList()
        }

        // Primary: IANA RDAP over HTTPS (structured JSON, works on mobile networks)
        try {
            val url = URL("https://rdap.org/domain/$domain")
            val conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/rdap+json, application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                return@withContext parseRdapJson(domain, ipList, body)
            }
            conn.disconnect()
        } catch (_: Exception) {
            // Fall through to raw WHOIS port 43 query
        }

        // Fallback: Direct WHOIS TCP port 43 query to IANA then referral server
        val whoisRaw = queryWhoisPort43(domain)
        parseWhoisText(domain, ipList, whoisRaw)
    }

    private fun parseRdapJson(domain: String, ips: List<String>, rawJson: String): WhoisResult {
        val json = JSONObject(rawJson)
        val statuses = mutableListOf<String>()
        json.optJSONArray("status")?.let { arr ->
            for (i in 0 until arr.length()) {
                statuses.add(arr.optString(i))
            }
        }
        val nameservers = mutableListOf<String>()
        json.optJSONArray("nameservers")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("ldhName")?.takeIf { it.isNotBlank() }?.let {
                    nameservers.add(it.lowercase(Locale.US))
                }
            }
        }
        var created = "Unknown"
        var expiry = "Unknown"
        json.optJSONArray("events")?.let { arr ->
            for (i in 0 until arr.length()) {
                val event = arr.optJSONObject(i) ?: continue
                val action = event.optString("eventAction")
                val date = event.optString("eventDate").substringBefore("T")
                when (action) {
                    "registration" -> created = date
                    "expiration" -> expiry = date
                }
            }
        }
        var registrar = "Unknown"
        json.optJSONArray("entities")?.let { arr ->
            for (i in 0 until arr.length()) {
                val entity = arr.optJSONObject(i) ?: continue
                val roles = entity.optJSONArray("roles") ?: continue
                val isRegistrar = (0 until roles.length()).any { roles.optString(it) == "registrar" }
                if (isRegistrar) {
                    val vcard = entity.optJSONArray("vcardArray")?.optJSONArray(1)
                    if (vcard != null) {
                        for (j in 0 until vcard.length()) {
                            val entry = vcard.optJSONArray(j)
                            if (entry?.optString(0) == "fn") {
                                registrar = entry.optString(3).ifBlank { registrar }
                                break
                            }
                        }
                    }
                    break
                }
            }
        }
        return WhoisResult(
            domain = json.optString("ldhName").ifBlank { domain },
            ipAddresses = ips,
            registrar = registrar,
            createdDate = created,
            expiryDate = expiry,
            statuses = statuses.distinct().take(6),
            nameServers = nameservers.distinct().take(6),
            source = "RDAP (HTTPS)"
        )
    }

    private fun queryWhoisPort43(domain: String): String {
        val ianaResp = rawWhoisExchange("whois.iana.org", domain)
        val referral = ianaResp.lineSequence()
            .firstOrNull { it.startsWith("refer:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
        return if (!referral.isNullOrBlank()) {
            rawWhoisExchange(referral, domain)
        } else {
            ianaResp
        }
    }

    private fun rawWhoisExchange(server: String, query: String): String =
        Socket().use { socket ->
            socket.connect(InetSocketAddress(server, 43), 7000)
            socket.soTimeout = 7000
            val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
            writer.write("$query\r\n")
            writer.flush()
            BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)).readText()
        }

    private fun parseWhoisText(domain: String, ips: List<String>, raw: String): WhoisResult {
        fun findField(vararg prefixes: String): String =
            raw.lineSequence()
                .firstOrNull { line -> prefixes.any { line.trim().startsWith(it, ignoreCase = true) } }
                ?.substringAfter(":")
                ?.trim()
                ?.ifBlank { "Unknown" }
                ?: "Unknown"

        val ns = raw.lineSequence()
            .filter { it.trim().startsWith("Name Server:", ignoreCase = true) }
            .map { it.substringAfter(":").trim().lowercase(Locale.US) }
            .distinct()
            .take(6)
            .toList()

        val statuses = raw.lineSequence()
            .filter { it.trim().startsWith("Domain Status:", ignoreCase = true) }
            .map { it.substringAfter(":").trim().substringBefore(" ") }
            .distinct()
            .take(6)
            .toList()

        return WhoisResult(
            domain = domain,
            ipAddresses = ips,
            registrar = findField("Registrar:", "organisation:"),
            createdDate = findField("Creation Date:", "created:").substringBefore("T"),
            expiryDate = findField("Registry Expiry Date:", "Expiry Date:", "Expiration Date:")
                .substringBefore("T"),
            statuses = statuses,
            nameServers = ns,
            source = "WHOIS (Port 43)"
        )
    }

    suspend fun checkTls(rawHost: String): TlsCheckResult = withContext(Dispatchers.IO) {
        val host = rawHost.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
        require(host.isNotBlank() && host.contains('.')) {
            "Enter a valid HTTPS hostname (e.g. google.com)."
        }

        val url = URL("https://$host/")
        val conn = (url.openConnection() as HttpsURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        conn.connect()

        val protocol: String
        val cipher: String
        val cert: X509Certificate?
        try {
            val sslSocketFactory = conn.sslSocketFactory
            val sessionInfo = (sslSocketFactory.createSocket(host, 443) as SSLSocket).use { s ->
                s.soTimeout = 7000
                s.startHandshake()
                Triple(
                    s.session.protocol,
                    s.session.cipherSuite,
                    s.session.peerCertificates.firstOrNull() as? X509Certificate
                )
            }
            protocol = sessionInfo.first
            cipher = sessionInfo.second
            cert = sessionInfo.third
        } finally {
            // Read response headers before disconnecting
        }

        val headerNames = listOf(
            "Strict-Transport-Security",
            "Content-Security-Policy",
            "X-Frame-Options",
            "X-Content-Type-Options"
        )
        val headers = headerNames.map { name ->
            val value = conn.headerFields.entries
                .firstOrNull { it.key != null && it.key.equals(name, ignoreCase = true) }
                ?.value
                ?.firstOrNull()
            TlsHeaderCheck(
                name = name,
                present = !value.isNullOrBlank(),
                value = value
            )
        }
        conn.disconnect()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val validUntil = cert?.notAfter?.let { dateFormat.format(it) } ?: "Unknown"
        val daysRemaining = cert?.notAfter?.let {
            TimeUnit.MILLISECONDS.toDays(it.time - System.currentTimeMillis())
        } ?: 0L

        var score = 0
        score += when (protocol) {
            "TLSv1.3" -> 35
            "TLSv1.2" -> 28
            else -> 10
        }
        if (cipher.contains("GCM") || cipher.contains("CHACHA20")) score += 20 else score += 10
        if (daysRemaining > 30) score += 15 else if (daysRemaining > 0) score += 8
        headers.forEach { if (it.present) score += 7 }
        score = (score + 2).coerceIn(0, 100)

        TlsCheckResult(
            host = host,
            protocol = protocol,
            cipherSuite = cipher,
            certSubject = cert?.subjectX500Principal?.name
                ?.substringAfter("CN=")
                ?.substringBefore(",")
                ?: host,
            certIssuer = cert?.issuerX500Principal?.name
                ?.substringAfter("O=")
                ?.substringBefore(",")
                ?: "Unknown CA",
            validUntil = validUntil,
            daysRemaining = daysRemaining,
            headers = headers,
            score = score
        )
    }

    suspend fun probeCommonPortsQuick(ip: String, timeoutMs: Int = 220): List<Int> =
        coroutineScope {
            val quickPorts = listOf(22, 53, 80, 443, 445, 8080)
            quickPorts.map { port ->
                async(Dispatchers.IO) {
                    try {
                        Socket().use { socket ->
                            socket.connect(InetSocketAddress(ip, port), timeoutMs)
                            port
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
}
