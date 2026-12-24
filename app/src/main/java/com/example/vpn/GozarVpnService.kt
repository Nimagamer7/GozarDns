package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ConnectionPhase
import com.example.data.model.TunnelMode
import com.example.data.model.VpnStatus
import com.example.network.DnsClient
import com.example.network.DnsPacketCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * Real Android VpnService that establishes a local TUN interface routing DNS traffic (10.233.233.2/32)
 * through either encrypted DNS-over-HTTPS (RFC 8484) or a selected custom UDP DNS resolver.
 */
class GozarVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dnsClient = DnsClient()
    private val querySemaphore = Semaphore(16)
    private val writeLock = Any()

    private var vpnInterface: ParcelFileDescriptor? = null
    private var readerJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpnSession()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val serverName = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty().ifBlank { "DNS" }
                val primaryIp = intent.getStringExtra(EXTRA_PRIMARY_IP).orEmpty().ifBlank { "1.1.1.1" }
                val secondaryIp = intent.getStringExtra(EXTRA_SECONDARY_IP).orEmpty()
                val dohUrl = intent.getStringExtra(EXTRA_DOH_URL).orEmpty()
                val modeName = intent.getStringExtra(EXTRA_MODE).orEmpty()
                val requestedMode = runCatching { TunnelMode.valueOf(modeName) }.getOrDefault(TunnelMode.DOH)
                val effectiveMode = if (requestedMode == TunnelMode.DOH && dohUrl.startsWith("https://")) {
                    TunnelMode.DOH
                } else {
                    TunnelMode.UDP
                }
                startVpnSession(serverName, primaryIp, secondaryIp, dohUrl, effectiveMode)
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun startVpnSession(
        serverName: String,
        primaryIp: String,
        secondaryIp: String,
        dohUrl: String,
        mode: TunnelMode
    ) {
        stopReaderAndInterface()
        ensureNotificationChannel()

        val activeEndpoint = if (mode == TunnelMode.DOH) dohUrl else primaryIp
        _status.value = VpnStatus(
            phase = ConnectionPhase.CONNECTING,
            activeServerName = serverName,
            activeEndpoint = activeEndpoint,
            mode = mode
        )

        val notification = buildNotification(
            subtitle = "$serverName • ${mode.shortLabel}"
        )
        startForegroundCompat(notification)

        try {
            val builder = Builder()
                .setSession("Gozar Dns")
                .setMtu(1500)
                .addAddress(TUN_CLIENT_IP, 30)
                .addDnsServer(TUN_DNS_IP)
                .addRoute(TUN_DNS_IP, 32)
                .setBlocking(true)

            // Prevent our own outbound DNS/DoH probes from looping back into the TUN interface.
            runCatching { builder.addDisallowedApplication(packageName) }

            val pfd = builder.establish()
            if (pfd == null) {
                _status.value = _status.value.copy(
                    phase = ConnectionPhase.ERROR,
                    errorMessage = "ساخت رابط مجازی VPN ممکن نشد."
                )
                stopSelf()
                return
            }

            vpnInterface = pfd
            _status.value = VpnStatus(
                phase = ConnectionPhase.CONNECTED,
                activeServerName = serverName,
                activeEndpoint = activeEndpoint,
                mode = mode,
                connectedSinceMillis = System.currentTimeMillis()
            )

            readerJob = serviceScope.launch {
                runPacketLoop(pfd, primaryIp, secondaryIp, dohUrl, mode)
            }
        } catch (e: Exception) {
            _status.value = VpnStatus(
                phase = ConnectionPhase.ERROR,
                activeServerName = serverName,
                activeEndpoint = activeEndpoint,
                mode = mode,
                errorMessage = e.localizedMessage ?: "خطای نامشخص در راه‌اندازی سرویس VPN"
            )
            stopSelf()
        }
    }

    private suspend fun runPacketLoop(
        pfd: ParcelFileDescriptor,
        primaryIp: String,
        secondaryIp: String,
        dohUrl: String,
        mode: TunnelMode
    ) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)

        try {
            while (serviceScope.isActive && vpnInterface != null) {
                val readLen = input.read(buffer)
                if (readLen <= 0) {
                    if (readLen < 0) break
                    continue
                }
                val udp = DnsPacketCodec.parseIpv4Udp(buffer, readLen) ?: continue
                if (udp.dstPort != 53) continue

                _status.update { it.copy(queriesSent = it.queriesSent + 1) }

                serviceScope.launch {
                    querySemaphore.withPermit {
                        val result = resolveUpstream(
                            queryPayload = udp.payload,
                            mode = mode,
                            dohUrl = dohUrl,
                            primaryIp = primaryIp,
                            secondaryIp = secondaryIp
                        )
                        result.onSuccess { raw ->
                            val replyPacket = DnsPacketCodec.buildIpv4UdpReply(udp, raw.responseBytes)
                            synchronized(writeLock) {
                                runCatching { output.write(replyPacket) }
                            }
                            _status.update {
                                it.copy(
                                    queriesSucceeded = it.queriesSucceeded + 1,
                                    lastLatencyMs = raw.latencyMs
                                )
                            }
                        }.onFailure {
                            _status.update {
                                it.copy(queriesFailed = it.queriesFailed + 1)
                            }
                        }
                    }
                }
            }
        } catch (_: CancellationException) {
            // Normal stop
        } catch (_: IOException) {
            // Interface closed on disconnect
        } finally {
            stopReaderAndInterface()
        }
    }

    private suspend fun resolveUpstream(
        queryPayload: ByteArray,
        mode: TunnelMode,
        dohUrl: String,
        primaryIp: String,
        secondaryIp: String
    ): Result<DnsClient.RawDnsResult> {
        if (mode == TunnelMode.DOH && dohUrl.startsWith("https://")) {
            val dohResult = dnsClient.forwardDoh(dohUrl, queryPayload)
            if (dohResult.isSuccess) return dohResult
            // Fallback to primary UDP if DoH transiently fails
            if (DnsPacketCodec.isValidIpv4(primaryIp)) {
                return dnsClient.forwardUdp(
                    serverIp = primaryIp,
                    queryBytes = queryPayload,
                    protectSocket = { protect(it) }
                )
            }
            return dohResult
        }

        val first = dnsClient.forwardUdp(
            serverIp = primaryIp,
            queryBytes = queryPayload,
            protectSocket = { protect(it) }
        )
        if (first.isSuccess) return first
        if (secondaryIp.isNotBlank() && DnsPacketCodec.isValidIpv4(secondaryIp)) {
            return dnsClient.forwardUdp(
                serverIp = secondaryIp,
                queryBytes = queryPayload,
                protectSocket = { protect(it) }
            )
        }
        return first
    }

    private fun stopVpnSession() {
        stopReaderAndInterface()
        _status.value = VpnStatus(phase = ConnectionPhase.DISCONNECTED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopReaderAndInterface() {
        readerJob?.cancel()
        readerJob = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    override fun onRevoke() {
        stopVpnSession()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopReaderAndInterface()
        if (_status.value.phase != ConnectionPhase.ERROR) {
            _status.value = VpnStatus(phase = ConnectionPhase.DISCONNECTED)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
                setShowBadge(false)
            }
            mgr?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GozarVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.vpn_notif_title))
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.vpn_notif_stop), stopIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "gozar_dns_vpn_channel"
        private const val NOTIFICATION_ID = 4102
        private const val TUN_CLIENT_IP = "10.233.233.1"
        private const val TUN_DNS_IP = "10.233.233.2"

        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val EXTRA_SERVER_NAME = "extra_server_name"
        const val EXTRA_PRIMARY_IP = "extra_primary_ip"
        const val EXTRA_SECONDARY_IP = "extra_secondary_ip"
        const val EXTRA_DOH_URL = "extra_doh_url"
        const val EXTRA_MODE = "extra_mode"

        private val _status = MutableStateFlow(VpnStatus())
        val status: StateFlow<VpnStatus> = _status.asStateFlow()

        fun start(
            context: Context,
            serverName: String,
            primaryIp: String,
            secondaryIp: String,
            dohUrl: String,
            mode: TunnelMode
        ) {
            val intent = Intent(context, GozarVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SERVER_NAME, serverName)
                putExtra(EXTRA_PRIMARY_IP, primaryIp)
                putExtra(EXTRA_SECONDARY_IP, secondaryIp)
                putExtra(EXTRA_DOH_URL, dohUrl)
                putExtra(EXTRA_MODE, mode.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GozarVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
