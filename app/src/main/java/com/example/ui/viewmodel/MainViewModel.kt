package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.DiagnosticReport
import com.example.data.model.DnsCategory
import com.example.data.model.DnsServer
import com.example.data.model.TunnelMode
import com.example.data.model.TunnelProfile
import com.example.data.model.VpnStatus
import com.example.vpn.GozarVpnService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val servers: List<DnsServer> = emptyList(),
    val selectedServerId: Long = -1L,
    val tunnelMode: TunnelMode = TunnelMode.DOH,
    val vpnStatus: VpnStatus = VpnStatus(),
    val serverFilter: DnsCategory? = null,
    val testingServerIds: Set<Long> = emptySet(),
    val isBenchmarkingAll: Boolean = false,
    val isRunningDiagnostics: Boolean = false,
    val latestReport: DiagnosticReport? = null,
    val diagnosticHistory: List<DiagnosticReport> = emptyList(),
    val currentNetworkLabel: String = "—",
    val privateDnsStatus: String = "—",
    val tunnelProfiles: List<TunnelProfile> = emptyList(),
    val checkingTunnelIds: Set<Long> = emptySet()
) {
    val selectedServer: DnsServer?
        get() = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()

    val filteredServers: List<DnsServer>
        get() = if (serverFilter == null) {
            servers
        } else {
            servers.filter { it.categoryEnum == serverFilter }
        }
}

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferences
    private val diagnostics = container.diagnosticsEngine

    private val _localState = MutableStateFlow(LocalTransientState())
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private data class LocalTransientState(
        val serverFilter: DnsCategory? = null,
        val testingServerIds: Set<Long> = emptySet(),
        val isBenchmarkingAll: Boolean = false,
        val isRunningDiagnostics: Boolean = false,
        val currentNetworkLabel: String = "—",
        val privateDnsStatus: String = "—",
        val checkingTunnelIds: Set<Long> = emptySet()
    )

    val uiState: StateFlow<MainUiState> = combine(
        combine(repo.dnsServers, prefs.selectedDnsId, prefs.tunnelMode) { servers, selId, mode ->
            Triple(servers, selId, mode)
        },
        combine(GozarVpnService.status, repo.recentDiagnostics, repo.tunnelProfiles) { vpn, hist, tunnels ->
            Triple(vpn, hist, tunnels)
        },
        _localState
    ) { (servers, selId, mode), (vpn, hist, tunnels), local ->
        MainUiState(
            servers = servers,
            selectedServerId = selId,
            tunnelMode = mode,
            vpnStatus = vpn,
            serverFilter = local.serverFilter,
            testingServerIds = local.testingServerIds,
            isBenchmarkingAll = local.isBenchmarkingAll,
            isRunningDiagnostics = local.isRunningDiagnostics,
            latestReport = hist.firstOrNull(),
            diagnosticHistory = hist,
            currentNetworkLabel = local.currentNetworkLabel,
            privateDnsStatus = local.privateDnsStatus,
            tunnelProfiles = tunnels,
            checkingTunnelIds = local.checkingTunnelIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repo.seedDefaultsIfEmpty()
            refreshNetworkMetadata()
            val currentSel = prefs.selectedDnsId.first()
            if (currentSel <= 0L) {
                val first = repo.dnsServers.first().firstOrNull()
                if (first != null) prefs.setSelectedDnsId(first.id)
            }
        }
    }

    fun refreshNetworkMetadata() {
        _localState.update {
            it.copy(
                currentNetworkLabel = diagnostics.getCurrentNetworkLabel(),
                privateDnsStatus = diagnostics.getPrivateDnsStatus()
            )
        }
    }

    fun selectServer(server: DnsServer) {
        viewModelScope.launch {
            prefs.setSelectedDnsId(server.id)
            if (uiState.value.tunnelMode == TunnelMode.DOH && !server.supportsDoh) {
                prefs.setTunnelMode(TunnelMode.UDP)
                _events.emit("${server.name} فقط از UDP پشتیبانی می‌کند؛ حالت به UDP تغییر کرد.")
            } else {
                _events.emit("${server.name} انتخاب شد.")
            }
        }
    }

    fun setTunnelMode(mode: TunnelMode) {
        viewModelScope.launch {
            val selected = uiState.value.selectedServer
            if (mode == TunnelMode.DOH && selected != null && !selected.supportsDoh) {
                _events.emit("این سرور آدرس DoH ندارد. ابتدا سروری با پشتیبانی DoH انتخاب کنید.")
                return@launch
            }
            prefs.setTunnelMode(mode)
        }
    }

    fun setServerFilter(category: DnsCategory?) {
        _localState.update { it.copy(serverFilter = category) }
    }

    fun benchmarkServer(server: DnsServer) {
        if (server.id in _localState.value.testingServerIds) return
        viewModelScope.launch {
            _localState.update { it.copy(testingServerIds = it.testingServerIds + server.id) }
            val (ok, ms) = repo.benchmarkServer(server)
            _localState.update { it.copy(testingServerIds = it.testingServerIds - server.id) }
            if (ok && ms != null) {
                _events.emit("${server.name}: ${ms}ms")
            } else {
                _events.emit("${server.name}: بدون پاسخ")
            }
        }
    }

    fun benchmarkAllServers(autoSelectFastest: Boolean = false) {
        if (_localState.value.isBenchmarkingAll) return
        val targets = uiState.value.servers
        if (targets.isEmpty()) return

        viewModelScope.launch {
            _localState.update {
                it.copy(
                    isBenchmarkingAll = true,
                    testingServerIds = targets.map { s -> s.id }.toSet()
                )
            }
            val results = targets.map { server ->
                async {
                    val (ok, ms) = repo.benchmarkServer(server)
                    Triple(server, ok, ms)
                }
            }.awaitAll()

            _localState.update { it.copy(isBenchmarkingAll = false, testingServerIds = emptySet()) }

            val reachable = results.filter { it.second && it.third != null }.sortedBy { it.third }
            if (autoSelectFastest) {
                val fastest = reachable.firstOrNull()
                if (fastest != null) {
                    prefs.setSelectedDnsId(fastest.first.id)
                    if (uiState.value.tunnelMode == TunnelMode.DOH && !fastest.first.supportsDoh) {
                        prefs.setTunnelMode(TunnelMode.UDP)
                    }
                    _events.emit("سریع‌ترین سرور انتخاب شد: ${fastest.first.name} (${fastest.third}ms)")
                } else {
                    _events.emit("هیچ سرور DNS از شبکه فعلی پاسخ نداد.")
                }
            } else {
                _events.emit("${reachable.size} از ${targets.size} سرور در دسترس هستند.")
            }
        }
    }

    fun addCustomDns(
        name: String,
        primaryIp: String,
        secondaryIp: String,
        dohUrl: String
    ) {
        viewModelScope.launch {
            val server = DnsServer(
                name = name.trim(),
                providerTag = if (dohUrl.isNotBlank()) "سفارشی • DoH + UDP" else "سفارشی • UDP",
                category = DnsCategory.CUSTOM.name,
                primaryIp = primaryIp.trim(),
                secondaryIp = secondaryIp.trim(),
                dohUrl = dohUrl.trim(),
                isCustom = true
            )
            val id = repo.addCustomServer(server)
            prefs.setSelectedDnsId(id)
            _events.emit("سرور ${server.name} ذخیره و انتخاب شد.")
        }
    }

    fun deleteCustomDns(server: DnsServer) {
        viewModelScope.launch {
            repo.deleteServer(server)
            _events.emit("${server.name} حذف شد.")
        }
    }

    fun runDiagnostics() {
        if (_localState.value.isRunningDiagnostics) return
        viewModelScope.launch {
            refreshNetworkMetadata()
            _localState.update { it.copy(isRunningDiagnostics = true) }
            val report = diagnostics.runFullDiagnostics()
            repo.saveDiagnosticReport(report)
            _localState.update { it.copy(isRunningDiagnostics = false) }
            _events.emit(report.verdictTitle)
        }
    }

    fun clearDiagnosticsHistory() {
        viewModelScope.launch {
            repo.clearDiagnostics()
            _events.emit("تاریخچه عیب‌یابی پاک شد.")
        }
    }

    fun addTunnelProfile(
        name: String,
        domain: String,
        publicKeyHex: String,
        resolverEndpoint: String,
        transport: String,
        mtu: Int
    ) {
        viewModelScope.launch {
            val profile = TunnelProfile(
                name = name.trim(),
                domain = domain.trim().trimEnd('.'),
                publicKeyHex = publicKeyHex.trim().lowercase(),
                resolverEndpoint = resolverEndpoint.trim(),
                transport = transport,
                mtu = mtu
            )
            repo.addTunnelProfile(profile)
            _events.emit("پروفایل تونل «${profile.name}» ذخیره شد.")
        }
    }

    fun deleteTunnelProfile(profile: TunnelProfile) {
        viewModelScope.launch {
            repo.deleteTunnelProfile(profile)
            _events.emit("پروفایل حذف شد.")
        }
    }

    fun checkTunnelProfile(profile: TunnelProfile) {
        if (profile.id in _localState.value.checkingTunnelIds) return
        viewModelScope.launch {
            _localState.update { it.copy(checkingTunnelIds = it.checkingTunnelIds + profile.id) }
            val result = diagnostics.probeTunnelReadiness(profile)
            repo.updateTunnelCheck(profile.id, result.resolverOk, result.summaryFa)
            _localState.update { it.copy(checkingTunnelIds = it.checkingTunnelIds - profile.id) }
            _events.emit(
                if (result.resolverOk) "بررسی Resolver موفق (${result.resolverLatencyMs}ms)"
                else "Resolver پاسخ نداد"
            )
        }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(msg) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
