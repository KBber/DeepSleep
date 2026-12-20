package com.deepsleep.recorder

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.deepsleep.recorder.ui.CheckoutScreen
import com.deepsleep.recorder.ui.MainViewModel
import com.deepsleep.recorder.ui.MonitorScreen
import com.deepsleep.recorder.ui.OledClockOverlay
import com.deepsleep.recorder.ui.RecordingsScreen
import com.deepsleep.recorder.ui.theme.DeepSleepTheme
import com.deepsleep.recorder.ui.theme.MoonlightIndigo
import com.deepsleep.recorder.ui.theme.ObsidianCard
import com.deepsleep.recorder.ui.theme.PureBlack
import com.deepsleep.recorder.ui.theme.TextMutedNight
import com.deepsleep.recorder.ui.theme.WarmAmber

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        setContent {
            DeepSleepTheme {
                val isOledClock by viewModel.isOledClockMode.collectAsState()
                ApplyOledWindowPolicy(enabled = isOledClock)

                DeepSleepAppContent(
                    viewModel = viewModel,
                    onRequestBatteryExemption = { launchBatteryExemptionIntent() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBatteryOptimizationState()
    }

    @Composable
    private fun ApplyOledWindowPolicy(enabled: Boolean) {
        DisposableEffect(enabled) {
            val win = window
            val insetsController = WindowCompat.getInsetsController(win, win.decorView)
            val lp = win.attributes

            if (enabled) {
                win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                lp.screenBrightness = 0.02f // Ultra-dim bedside luminance
                win.attributes = lp
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }

            onDispose {
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val resetLp = win.attributes
                resetLp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = resetLp
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    @SuppressLint("BatteryLife")
    private fun launchBatteryExemptionIntent() {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Throwable) {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }
}

@Composable
private fun DeepSleepAppContent(
    viewModel: MainViewModel,
    onRequestBatteryExemption: () -> Unit
) {
    val context = LocalContext.current
    val monitorState by viewModel.monitorState.collectAsState()
    val sessions by viewModel.sessions.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val pendingAsrCount by viewModel.pendingAsrCount.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val isOledClockMode by viewModel.isOledClockMode.collectAsState()
    val isBatteryExempt by viewModel.isBatteryExempt.collectAsState()
    val clipFilter by viewModel.clipFilter.collectAsState()
    val isExportingZip by viewModel.isExportingZip.collectAsState()
    val checkoutState by viewModel.checkoutState.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        if (micGranted) {
            viewModel.startMonitoring()
        } else {
            Toast.makeText(
                context,
                "需要授予麦克风权限才能进行夜间睡眠声音监测",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val requestStartWithPermissions = {
        val needed = ArrayList<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isEmpty()) {
            viewModel.startMonitoring()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    if (isOledClockMode) {
        OledClockOverlay(
            monitorState = monitorState,
            onExit = { viewModel.setOledClockMode(false) }
        )
        return
    }

    val totalClipsCount = sessions.sumOf { it.clips.size }

    Scaffold(
        containerColor = PureBlack,
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianCard,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = "床头监测"
                        )
                    },
                    label = { Text("床头监测") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MoonlightIndigo,
                        selectedTextColor = MoonlightIndigo,
                        indicatorColor = MoonlightIndigo.copy(alpha = 0.16f),
                        unselectedIconColor = TextMutedNight,
                        unselectedTextColor = TextMutedNight
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (totalClipsCount > 0) {
                                    Badge(
                                        containerColor = WarmAmber,
                                        contentColor = Color(0xFF1C1917)
                                    ) {
                                        Text(
                                            if (totalClipsCount > 99) "99+" else "$totalClipsCount"
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Analytics,
                                contentDescription = "声学报告"
                            )
                        }
                    },
                    label = { Text("声学报告") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MoonlightIndigo,
                        selectedTextColor = MoonlightIndigo,
                        indicatorColor = MoonlightIndigo.copy(alpha = 0.16f),
                        unselectedIconColor = TextMutedNight,
                        unselectedTextColor = TextMutedNight
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = "演示结账"
                        )
                    },
                    label = { Text("演示结账") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MoonlightIndigo,
                        selectedTextColor = MoonlightIndigo,
                        indicatorColor = MoonlightIndigo.copy(alpha = 0.16f),
                        unselectedIconColor = TextMutedNight,
                        unselectedTextColor = TextMutedNight
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedTab == 0) {
                MonitorScreen(
                    monitorState = monitorState,
                    settings = settings,
                    pendingAsrCount = pendingAsrCount,
                    isBatteryExempt = isBatteryExempt,
                    onRequestStart = requestStartWithPermissions,
                    onRequestStop = { viewModel.stopMonitoring() },
                    onEnterOledClock = { viewModel.setOledClockMode(true) },
                    onRequestBatteryExemption = onRequestBatteryExemption,
                    onSensitivityChanged = { viewModel.updateSensitivityLevel(it) },
                    onMicGainDbChanged = { viewModel.updateMicGainDb(it) },
                    onApplyPreset = { thresh, gainDb -> viewModel.applyAcousticPreset(thresh, gainDb) },
                    onAutoTranscribeChanged = { viewModel.updateAutoTranscribe(it) },
                    onCaptureSnoreChanged = { viewModel.updateCaptureLoudSnore(it) },
                    onDismissError = { viewModel.dismissError() }
                )
            } else if (selectedTab == 1) {
                RecordingsScreen(
                    sessions = sessions,
                    playbackState = playbackState,
                    clipFilter = clipFilter,
                    isExportingZip = isExportingZip,
                    onFilterChange = { viewModel.setClipFilter(it) },
                    onTogglePlayClip = { sId, clip -> viewModel.togglePlayClip(sId, clip) },
                    onSeekPlayback = { frac -> viewModel.seekToFraction(frac) },
                    onTranscribeClip = { sId, clip -> viewModel.transcribeClip(sId, clip) },
                    onTranscribeAllPending = { session -> viewModel.transcribeAllPendingInSession(session) },
                    onToggleStarClip = { sId, cId -> viewModel.toggleStarClip(sId, cId) },
                    onShareClip = { sId, clip -> viewModel.shareClipWav(context, sId, clip) },
                    onExportSessionZip = { session -> viewModel.exportAndShareSessionZip(context, session) },
                    onDeleteClip = { sId, cId -> viewModel.deleteClip(sId, cId) },
                    onDeleteSession = { sId -> viewModel.deleteSession(sId) }
                )
            } else {
                CheckoutScreen(
                    checkoutState = checkoutState,
                    onOpenSheet = { viewModel.openCheckoutSheet() },
                    onDismissSheet = { viewModel.dismissCheckoutSheet() },
                    onConfirmPay = { viewModel.confirmDemoGooglePay() },
                    onShowReceipt = { viewModel.showCheckoutReceipt() },
                    onDismissReceipt = { viewModel.dismissCheckoutReceipt() },
                    onResetDemo = { viewModel.resetCheckoutDemo() }
                )
            }
        }
    }
}
