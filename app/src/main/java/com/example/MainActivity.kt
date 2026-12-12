package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.diagnostics.DiagnosticsUiState
import com.example.diagnostics.DiagnosticsViewModel
import com.example.diagnostics.ToolkitDestination
import com.example.ui.components.ToolkitActionButton
import com.example.ui.screens.ConnectivityScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.RecoveryScreen
import com.example.ui.screens.UsbInspectorScreen
import com.example.ui.theme.RecoveryToolkitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            RecoveryToolkitTheme {
                RecoveryToolkitApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryToolkitApp(
    viewModel: DiagnosticsViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val destination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val usbProbes by viewModel.usbProbes.collectAsStateWithLifecycle()
    val usbEvents by viewModel.usbEvents.collectAsStateWithLifecycle()
    val isSensorStreamActive by viewModel.isSensorStreamActive.collectAsStateWithLifecycle()
    val liveSensorReadings by viewModel.liveSensorReadings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var initialPermissionPrompted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.usbFeedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDiagnostics()
        scope.launch {
            val message = if (granted) {
                "Bluetooth permission granted"
            } else {
                "Bluetooth permission denied; basic checks still work"
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        if (!initialPermissionPrompted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            initialPermissionPrompted = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDiagnostics()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.stopSensorStream()
    }

    if (destination != ToolkitDestination.DIAGNOSTICS) {
        BackHandler {
            viewModel.selectDestination(ToolkitDestination.DIAGNOSTICS)
        }
    }

    val openSettingsIntent: (String, String?) -> Unit = { action, fallbackAction ->
        val primary = Intent(action)
        val launched = runCatching { context.startActivity(primary) }.isSuccess
        if (!launched) {
            val fallbackLaunched = fallbackAction?.let { fb ->
                runCatching { context.startActivity(Intent(fb)) }.isSuccess
            } ?: false
            if (!fallbackLaunched) {
                scope.launch {
                    snackbarHostState.showSnackbar("System settings screen unavailable on this device")
                }
            }
        }
    }

    val openUrl: (String) -> Unit = { url ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            scope.launch {
                snackbarHostState.showSnackbar("No browser available to open support link")
            }
        }
    }

    val shareReport: () -> Unit = {
        val report = viewModel.buildShareReport()
        if (report != null) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, report)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                context.getString(R.string.share_chooser_title)
            )
            runCatching { context.startActivity(chooser) }
        }
    }

    val copyReport: () -> Unit = {
        val report = viewModel.buildShareReport()
        if (report != null) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Diagnostic Report", report))
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.report_copied))
            }
        }
    }

    val triggerRefresh: () -> Unit = {
        viewModel.refreshDiagnostics()
        scope.launch {
            snackbarHostState.showSnackbar(context.getString(R.string.diagnostics_refreshed))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (destination) {
                                ToolkitDestination.DIAGNOSTICS -> stringResource(R.string.app_name)
                                ToolkitDestination.USB_OTG -> stringResource(R.string.tab_usb_otg)
                                ToolkitDestination.CONNECTIVITY -> stringResource(R.string.tab_connectivity)
                                ToolkitDestination.RECOVERY -> stringResource(R.string.tab_recovery)
                            },
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = triggerRefresh,
                            modifier = Modifier.testTag("top_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.action_refresh)
                            )
                        }
                        IconButton(
                            onClick = shareReport,
                            modifier = Modifier.testTag("top_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.action_share_report)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.primary
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        ToolkitNavItems(
                            selected = destination,
                            onSelect = viewModel::selectDestination
                        ).forEach { item ->
                            val isSelected = destination == item.destination
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(text = item.label) },
                                modifier = Modifier.testTag(item.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        ToolkitNavItems(
                            selected = destination,
                            onSelect = viewModel::selectDestination
                        ).forEach { item ->
                            val isSelected = destination == item.destination
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(text = item.label) },
                                modifier = Modifier.testTag(item.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                    ) {
                        when (val state = uiState) {
                            is DiagnosticsUiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            is DiagnosticsUiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    ToolkitActionButton(
                                        text = stringResource(R.string.action_refresh),
                                        icon = Icons.Outlined.Refresh,
                                        testTag = "error_retry_button",
                                        emphasized = true,
                                        onClick = triggerRefresh,
                                        modifier = Modifier.padding(top = 16.dp)
                                    )
                                }
                            }

                            is DiagnosticsUiState.Ready -> {
                                Crossfade(
                                    targetState = destination,
                                    label = "destination_crossfade"
                                ) { currentDest ->
                                    when (currentDest) {
                                        ToolkitDestination.DIAGNOSTICS -> {
                                            DiagnosticsScreen(
                                                snapshot = state.snapshot,
                                                isRefreshing = state.isRefreshing,
                                                isSensorStreamActive = isSensorStreamActive,
                                                liveSensorReadings = liveSensorReadings,
                                                onToggleSensorStream = viewModel::toggleSensorStream,
                                                onRefresh = triggerRefresh,
                                                onShareReport = shareReport,
                                                onCopyReport = copyReport,
                                                onOpenUsbInspector = {
                                                    viewModel.selectDestination(ToolkitDestination.USB_OTG)
                                                }
                                            )
                                        }

                                        ToolkitDestination.USB_OTG -> {
                                            UsbInspectorScreen(
                                                snapshot = state.snapshot,
                                                usbProbes = usbProbes,
                                                usbEvents = usbEvents,
                                                isRefreshing = state.isRefreshing,
                                                onRescanUsb = triggerRefresh,
                                                onRequestUsbPermission = viewModel::requestUsbPermission,
                                                onProbeUsbDevice = viewModel::probeUsbDevice,
                                                onClearEventLog = viewModel::clearUsbEventLog,
                                                onOpenUsbSettings = {
                                                    openSettingsIntent(
                                                        Settings.ACTION_SETTINGS,
                                                        null
                                                    )
                                                },
                                                onOpenDeveloperOptions = {
                                                    openSettingsIntent(
                                                        Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                                                        Settings.ACTION_SETTINGS
                                                    )
                                                }
                                            )
                                        }

                                        ToolkitDestination.CONNECTIVITY -> {
                                            ConnectivityScreen(
                                                snapshot = state.snapshot,
                                                onRefresh = triggerRefresh,
                                                onOpenWifiSettings = {
                                                    openSettingsIntent(
                                                        Settings.ACTION_WIFI_SETTINGS,
                                                        Settings.ACTION_SETTINGS
                                                    )
                                                },
                                                onOpenBluetoothSettings = {
                                                    openSettingsIntent(
                                                        Settings.ACTION_BLUETOOTH_SETTINGS,
                                                        Settings.ACTION_SETTINGS
                                                    )
                                                },
                                                onRequestBluetoothPermission = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                        bluetoothPermissionLauncher.launch(
                                                            Manifest.permission.BLUETOOTH_CONNECT
                                                        )
                                                    } else {
                                                        viewModel.refreshDiagnostics()
                                                    }
                                                }
                                            )
                                        }

                                        ToolkitDestination.RECOVERY -> {
                                            RecoveryScreen(
                                                snapshot = state.snapshot,
                                                onOpenUrl = openUrl,
                                                onShareReport = shareReport
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NavItemSpec(
    val destination: ToolkitDestination,
    val label: String,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String
)

@Composable
private fun ToolkitNavItems(
    selected: ToolkitDestination,
    onSelect: (ToolkitDestination) -> Unit
): List<NavItemSpec> = listOf(
    NavItemSpec(
        destination = ToolkitDestination.DIAGNOSTICS,
        label = stringResource(R.string.tab_diagnostics),
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_diagnostics"
    ),
    NavItemSpec(
        destination = ToolkitDestination.USB_OTG,
        label = stringResource(R.string.tab_usb_otg),
        selectedIcon = Icons.Filled.Usb,
        unselectedIcon = Icons.Outlined.Usb,
        testTag = "nav_usb_otg"
    ),
    NavItemSpec(
        destination = ToolkitDestination.CONNECTIVITY,
        label = stringResource(R.string.tab_connectivity),
        selectedIcon = Icons.Filled.Wifi,
        unselectedIcon = Icons.Outlined.Wifi,
        testTag = "nav_connectivity"
    ),
    NavItemSpec(
        destination = ToolkitDestination.RECOVERY,
        label = stringResource(R.string.tab_recovery),
        selectedIcon = Icons.Filled.VerifiedUser,
        unselectedIcon = Icons.Outlined.VerifiedUser,
        testTag = "nav_recovery"
    )
)
