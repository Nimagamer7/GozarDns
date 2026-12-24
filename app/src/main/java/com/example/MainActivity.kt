package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppDestination
import com.example.data.model.ConnectionPhase
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ServersScreen
import com.example.ui.screens.TunnelScreen
import com.example.ui.theme.GozarDnsTheme
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MainViewModel
import com.example.vpn.GozarVpnService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val appContainer = (application as GozarApplication).container
        setContent {
            GozarDnsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    GozarApp(container = appContainer)
                }
            }
        }
    }
}

private fun navIcon(dest: AppDestination, selected: Boolean): ImageVector = when (dest) {
    AppDestination.HOME -> if (selected) Icons.Rounded.Shield else Icons.Outlined.Shield
    AppDestination.SERVERS -> if (selected) Icons.Rounded.Dns else Icons.Outlined.Dns
    AppDestination.DIAGNOSTICS -> if (selected) Icons.Rounded.NetworkCheck else Icons.Outlined.NetworkCheck
    AppDestination.TUNNEL -> if (selected) Icons.Rounded.Hub else Icons.Outlined.Hub
}

@Composable
private fun GozarApp(container: AppContainer) {
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.HOME) }

    LaunchedEffect(Unit) {
        vm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns secondary tabs to Home
    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
    }

    val startVpnActual = remember(uiState.selectedServer, uiState.tunnelMode) {
        {
            val server = uiState.selectedServer
            if (server == null) {
                vm.emitMessage("ابتدا یک سرور DNS انتخاب کنید.")
            } else {
                GozarVpnService.start(
                    context = context,
                    serverName = server.name,
                    primaryIp = server.primaryIp,
                    secondaryIp = server.secondaryIp,
                    dohUrl = server.dohUrl,
                    mode = uiState.tunnelMode
                )
            }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpnActual()
        } else {
            vm.emitMessage(context.getString(R.string.vpn_permission_denied))
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with VPN preparation whether notification is granted or declined
        val prep = VpnService.prepare(context)
        if (prep != null) {
            vpnPermissionLauncher.launch(prep)
        } else {
            startVpnActual()
        }
    }

    fun handleToggleVpn() {
        if (uiState.tunnelMode == com.example.data.model.TunnelMode.DNSTT) {
            val profile = uiState.selectedTunnelProfile
            if (profile == null) {
                currentDestination = AppDestination.TUNNEL
                vm.emitMessage("ابتدا یک پروفایل dnstt اضافه یا ایمپورت کنید.")
            } else {
                vm.checkTunnelProfile(profile)
            }
            return
        }
        val phase = uiState.vpnStatus.phase
        if (phase == ConnectionPhase.CONNECTED || phase == ConnectionPhase.CONNECTING) {
            GozarVpnService.stop(context)
            return
        }
        val needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotifPerm) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        val prep = VpnService.prepare(context)
        if (prep != null) {
            vpnPermissionLauncher.launch(prep)
        } else {
            startVpnActual()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianDeep,
                        tonalElevation = 0.dp
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = navIcon(dest, selected),
                                        contentDescription = dest.labelFa
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.labelFa,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyanMuted,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianDeep,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = navIcon(dest, selected),
                                        contentDescription = dest.labelFa
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.labelFa,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyanMuted,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = currentDestination,
                    label = "screen_crossfade",
                    modifier = Modifier.weight(1f)
                ) { screen ->
                    when (screen) {
                        AppDestination.HOME -> HomeScreen(
                            uiState = uiState,
                            onToggleConnection = ::handleToggleVpn,
                            onSelectMode = vm::setTunnelMode,
                            onNavigateToServers = { currentDestination = AppDestination.SERVERS },
                            onNavigateToDiagnostics = { currentDestination = AppDestination.DIAGNOSTICS },
                            onNavigateToTunnel = { currentDestination = AppDestination.TUNNEL }
                        )
                        AppDestination.SERVERS -> ServersScreen(
                            uiState = uiState,
                            onSelectServer = vm::selectServer,
                            onFilterChange = vm::setServerFilter,
                            onBenchmarkOne = vm::benchmarkServer,
                            onBenchmarkAll = vm::benchmarkAllServers,
                            onAddCustomDns = vm::addCustomDns,
                            onDeleteCustomDns = vm::deleteCustomDns
                        )
                        AppDestination.DIAGNOSTICS -> DiagnosticsScreen(
                            uiState = uiState,
                            onRunDiagnostics = vm::runDiagnostics,
                            onClearHistory = vm::clearDiagnosticsHistory
                        )
                        AppDestination.TUNNEL -> TunnelScreen(
                            uiState = uiState,
                            onSelectProfile = vm::selectTunnelProfile,
                            onAddProfile = vm::addTunnelProfile,
                            onDeleteProfile = vm::deleteTunnelProfile,
                            onCheckProfile = vm::checkTunnelProfile,
                            onImportFromClipboard = vm::importDnsttFromText,
                            onAddSubscription = vm::addAndSyncSubscription,
                            onSyncSubscription = vm::syncSubscription,
                            onSyncAllSubscriptions = vm::syncAllSubscriptions,
                            onDeleteSubscription = vm::deleteSubscription,
                            onScanResolvers = vm::runResolverScanner,
                            onApplyResolverToProfile = vm::applyResolverToActiveProfile,
                            onCopyMessage = vm::emitMessage
                        )
                    }
                }
            }
        }
    }
}
