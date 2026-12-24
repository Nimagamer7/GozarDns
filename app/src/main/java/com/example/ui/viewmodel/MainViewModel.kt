package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.DiagnosticReport
import com.example.data.model.DnsCategory
import com.example.data.model.DnsServer
import com.example.data.model.ResolverScanResult
import com.example.data.model.TunnelMode
import com.example.data.model.TunnelProfile
import com.example.data.model.VpnStatus
import com.example.network.DnsttProtocol
import com.example.vpn.GozarVpnService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val servers: List<DnsServer> = emptyList(),
    val selectedServerId: Long = -1L,
    val selectedTunnelId: Long = -1L,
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
    val checkingTunnelIds: Set<Long> = emptySet(),
    val isImportingSubscription: Boolean = false,
    val isScanningResolvers: Boolean = false,
    val resolverScanResults: List<ResolverScanResult> = emptyList(),
    val activeDnsttProbeSummary: String? = null
) {
    val selectedServer: DnsServer?
        get() = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()

    val selectedTunnelProfile: TunnelProfile?
        get() = tunnelProfiles.firstOrNull { it.id == selectedTunnelId } ?: tunnelProfiles.firstOrNull()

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
    private val subscriptionImporter = container.subscriptionImporter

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
        val checkingTunnelIds: Set<Long> = emptySet(),
        val isImportingSubscription: Boolean = false,
        val isScanningResolvers: Boolean = false,
        val resolverScanResults: List<ResolverScanResult> = emptyList(),
        val activeDnsttProbeSummary: String? = null
    )

    private data class PrefsBundle(
        val servers: List<DnsServer>,
        val selectedDnsId: Long,
        val selectedTunnelId: Long,
        val mode: TunnelMode
    )

    val uiState: StateFlow<MainUiState> = combine(
        combine(repo.dnsServers, prefs.selectedDnsId, prefs.selectedTunnelId, prefs.tunnelMode) { servers, selId, tunId, mode ->
            PrefsBundle(servers, selId, tunId, mode)
        },
        combine(GozarVpnService.status, repo.recentDiagnostics, repo.tunnelProfiles) { vpn, hist, tunnels ->
            Triple(vpn, hist, tunnels)
        },
        _localState
    ) { bundle, (vpn, hist, tunnels), local ->
        MainUiState(
            servers = bundle.servers,
            selectedServerId = bundle.selectedDnsId,
            selectedTunnelId = bundle.selectedTunnelId,
            tunnelMode = bundle.mode,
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
            checkingTunnelIds = local.checkingTunnelIds,
            isImportingSubscription = local.isImportingSubscription,
            isScanningResolvers = local.isScanningResolvers,
            resolverScanResults = local.resolverScanResults,
            activeDnsttProbeSummary = local.activeDnsttProbeSummary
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

    fun selectTunnelProfile(profile: TunnelProfile) {
        viewModelScope.launch {
            prefs.setSelectedTunnelId(profile.id)
            _localState.update { it.copy(activeDnsttProbeSummary = profile.lastCheckNote.ifBlank { null }) }
            _events.emit("پروفایل «${profile.name}» انتخاب شد.")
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
            val id = repo.addTunnelProfile(profile)
            prefs.setSelectedTunnelId(id)
            _events.emit("پروفایل تونل «${profile.name}» ذخیره و انتخاب شد.")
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
            _localState.update {
                it.copy(
                    checkingTunnelIds = it.checkingTunnelIds - profile.id,
                    activeDnsttProbeSummary = result.summaryFa
                )
            }
            _events.emit(
                if (result.resolverOk) "بررسی TXT/EDNS0 انجام شد (${result.resolverLatencyMs}ms)"
                else "Resolver به درخواست TXT پاسخ نداد"
            )
        }
    }

    fun importDnsttFromText(rawText: String) {
        val parsed = DnsttProtocol.parseMultipleFromText(rawText)
        if (parsed.isEmpty()) {
            emitMessage("لینک dnstt:// معتبری در متن/کلیپ‌بورد پیدا نشد.")
            return
        }
        viewModelScope.launch {
            var lastId = -1L
            for (item in parsed) {
                lastId = repo.addTunnelProfile(
                    TunnelProfile(
                        name = item.name,
                        domain = item.domain,
                        publicKeyHex = item.publicKeyHex,
                        resolverEndpoint = item.resolverEndpoint,
                        transport = item.transport,
                        mtu = item.mtu
                    )
                )
            }
            if (lastId > 0L) prefs.setSelectedTunnelId(lastId)
            _events.emit("${parsed.size} پروفایل dnstt وارد شد.")
        }
    }

    fun importSubscriptionUrl(url: String) {
        if (_localState.value.isImportingSubscription) return
        viewModelScope.launch {
            _localState.update { it.copy(isImportingSubscription = true) }
            val result = subscriptionImporter.fetchFromUrl(url)
            _localState.update { it.copy(isImportingSubscription = false) }
            result.onSuccess { items ->
                var lastId = -1L
                for (item in items) {
                    lastId = repo.addTunnelProfile(
                        TunnelProfile(
                            name = item.name,
                            domain = item.domain,
                            publicKeyHex = item.publicKeyHex,
                            resolverEndpoint = item.resolverEndpoint,
                            transport = item.transport,
                            mtu = item.mtu
                        )
                    )
                }
                if (lastId > 0L) prefs.setSelectedTunnelId(lastId)
                _events.emit("${items.size} پروفایل از لینک اشتراک اضافه شد.")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "خطا در دریافت لینک اشتراک")
            }
        }
    }

    fun runResolverScanner() {
        if (_localState.value.isScanningResolvers) return
        viewModelScope.launch {
            _localState.update { it.copy(isScanningResolvers = true) }
            val candidates = buildList {
                uiState.value.servers.forEach { s ->
                    add(s.name to s.primaryIp)
                    if (s.supportsDoh) add("${s.name} (DoH)" to s.dohUrl)
                }
                add("Cloudflare 1.0.0.1" to "1.0.0.1")
                add("Google 8.8.4.4" to "8.8.4.4")
                add("Quad9 Alt" to "149.112.112.112")
            }.distinctBy { it.second }
            val results = diagnostics.scanTunnelResolvers(candidates)
            _localState.update {
                it.copy(isScanningResolvers = false, resolverScanResults = results)
            }
            val ready = results.count { it.txtReady }
            _events.emit("اسکن تمام شد: $ready Resolver آماده پاسخ TXT/EDNS0 هستند.")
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
