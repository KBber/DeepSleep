package com.deepsleep.recorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepsleep.recorder.audio.AudioGainProcessor
import com.deepsleep.recorder.audio.SpeechSegmenter
import com.deepsleep.recorder.data.UserSettings
import com.deepsleep.recorder.service.LiveMonitorState
import com.deepsleep.recorder.ui.theme.AuroraTeal
import com.deepsleep.recorder.ui.theme.DeepIndigo
import com.deepsleep.recorder.ui.theme.HairlineGlow
import com.deepsleep.recorder.ui.theme.MoonlightIndigo
import com.deepsleep.recorder.ui.theme.ObsidianBorder
import com.deepsleep.recorder.ui.theme.ObsidianCard
import com.deepsleep.recorder.ui.theme.ObsidianElevated
import com.deepsleep.recorder.ui.theme.ObsidianGlass
import com.deepsleep.recorder.ui.theme.PureBlack
import com.deepsleep.recorder.ui.theme.QuietEmerald
import com.deepsleep.recorder.ui.theme.RecordingCoral
import com.deepsleep.recorder.ui.theme.SkyCyan
import com.deepsleep.recorder.ui.theme.TextMutedNight
import com.deepsleep.recorder.ui.theme.TextPrimaryNight
import com.deepsleep.recorder.ui.theme.TextSecondaryNight
import com.deepsleep.recorder.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MonitorScreen(
    monitorState: LiveMonitorState,
    settings: UserSettings,
    pendingAsrCount: Int,
    isBatteryExempt: Boolean,
    onRequestStart: () -> Unit,
    onRequestStop: () -> Unit,
    onEnterOledClock: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onSensitivityChanged: (Float) -> Unit,
    onMicGainDbChanged: (Float) -> Unit,
    onApplyPreset: (startThreshold: Float, micGainDb: Float) -> Unit,
    onAutoTranscribeChanged: (Boolean) -> Unit,
    onCaptureSnoreChanged: (Boolean) -> Unit,
    onDismissError: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(monitorState.isMonitoring) {
        while (monitorState.isMonitoring) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val elapsedText = remember(monitorState.isMonitoring, monitorState.startedAtEpochMs, nowMs) {
        if (!monitorState.isMonitoring || monitorState.startedAtEpochMs <= 0L) {
            "00:00:00"
        } else {
            val sec = ((nowMs - monitorState.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
            val h = sec / 3600L
            val m = (sec % 3600L) / 60L
            val s = sec % 60L
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "halo_breathe")
    val breathePulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimalist Atmospheric Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(DeepIndigo.copy(alpha = 0.35f), SkyCyan.copy(alpha = 0.18f))
                            )
                        )
                        .border(1.dp, MoonlightIndigo.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NightlightRound,
                        contentDescription = null,
                        tint = MoonlightIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "DeepSleep",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                        color = TextPrimaryNight
                    )
                    Text(
                        text = "端侧 VAD · 离线声学守护",
                        fontSize = 11.sp,
                        color = TextMutedNight
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = AuroraTeal,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "全离线",
                            fontSize = 11.sp,
                            color = AuroraTeal,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Quick OLED Clock Pill in Top Bar
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianElevated,
                    border = BorderStroke(1.dp, HairlineGlow),
                    modifier = Modifier.clickable { onEnterOledClock() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = "微光时钟",
                            tint = MoonlightIndigo,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "时钟",
                            fontSize = 11.sp,
                            color = TextPrimaryNight,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Error Banner
        if (monitorState.lastError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF280A13)),
                border = BorderStroke(1.dp, RecordingCoral.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = monitorState.lastError,
                        color = Color(0xFFFECDD3),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissError) {
                        Text("关闭", color = RecordingCoral, fontSize = 12.sp)
                    }
                }
            }
        }

        // Battery Keep-Alive Strip
        BatteryKeepAliveBanner(
            isBatteryExempt = isBatteryExempt,
            onRequestBatteryExemption = onRequestBatteryExemption
        )

        // Hero Nocturnal Acoustic Chamber Card
        val heroBorderColor = when {
            !monitorState.isMonitoring -> ObsidianBorder
            monitorState.segmenterState == SpeechSegmenter.State.RECORDING -> WarmAmber.copy(alpha = 0.7f)
            monitorState.segmenterState == SpeechSegmenter.State.CANDIDATE -> SkyCyan.copy(alpha = 0.6f)
            else -> MoonlightIndigo.copy(alpha = 0.38f)
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, heroBorderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle nocturnal top-radial ambient glow
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    val glowColor = when {
                        !monitorState.isMonitoring -> MoonlightIndigo.copy(alpha = 0.08f)
                        monitorState.segmenterState == SpeechSegmenter.State.RECORDING -> WarmAmber.copy(alpha = 0.16f)
                        else -> MoonlightIndigo.copy(alpha = 0.14f)
                    }
                    val radius = size.width * 0.52f * if (monitorState.isMonitoring) breathePulse else 1f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.32f),
                            radius = radius
                        ),
                        center = Offset(size.width / 2f, size.height * 0.32f),
                        radius = radius
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Status Pill
                    StatusPillBadge(monitorState = monitorState, micGainDb = settings.micGainDb)

                    // Centerpiece Elapsed Time
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = elapsedText,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = 2.sp,
                            color = if (monitorState.isMonitoring) TextPrimaryNight else TextMutedNight
                        )
                        Text(
                            text = if (monitorState.isMonitoring) {
                                "正在实时分析 16kHz 远场音频流 · 2.5s 预缓冲待命"
                            } else {
                                "准备就绪 · 放于床头 50~100cm 即可清晰拾音"
                            },
                            fontSize = 11.sp,
                            color = TextMutedNight
                        )
                    }

                    // Mirrored Atmospheric Waveform + Trigger Threshold Canvas
                    LiveVadWaveformCanvas(
                        waveHistory = monitorState.liveWaveHistory,
                        vadProb = monitorState.currentVadProb,
                        threshold = settings.startThreshold,
                        segmenterState = monitorState.segmenterState,
                        isMonitoring = monitorState.isMonitoring
                    )

                    // 4-Column Crisp Telemetry Dock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianElevated.copy(alpha = 0.72f))
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 11.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TelemetryCell(
                            label = "人声概率",
                            value = if (monitorState.isMonitoring) "${(monitorState.currentVadProb * 100).roundToInt()}%" else "--",
                            accent = if (monitorState.currentVadProb >= settings.startThreshold) WarmAmber else MoonlightIndigo
                        )
                        TelemetryCell(
                            label = "增益声压",
                            value = if (monitorState.isMonitoring) "${monitorState.currentDbfs.roundToInt()} dB" else "--",
                            accent = TextPrimaryNight
                        )
                        TelemetryCell(
                            label = "已捕获",
                            value = "${monitorState.capturedClipsCount} 段",
                            accent = AuroraTeal
                        )
                        TelemetryCell(
                            label = "疑似梦话",
                            value = "${monitorState.dreamTalkClipsCount} 段",
                            accent = SkyCyan
                        )
                    }

                    if (pendingAsrCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SkyCyan.copy(alpha = 0.10f))
                                .border(1.dp, SkyCyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "本地 Vosk 引擎正在离线转写 $pendingAsrCount 段语音…",
                                fontSize = 12.sp,
                                color = SkyCyan
                            )
                        }
                    }

                    // Primary Tactile Pill CTA
                    if (!monitorState.isMonitoring) {
                        Button(
                            onClick = onRequestStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepIndigo,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "开始整晚睡眠监测",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = onRequestStop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF3A121E),
                                contentColor = Color(0xFFFDA4AF)
                            ),
                            border = BorderStroke(1.dp, RecordingCoral.copy(alpha = 0.4f))
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "结束监测并生成睡眠报告",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Far-Field Acoustic Pickup & Sensitivity Tuning Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MoonlightIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "远场拾音与触发灵敏度",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryNight
                        )
                    }
                    Text(
                        text = "实时生效",
                        fontSize = 11.sp,
                        color = AuroraTeal
                    )
                }

                // 3 Clear Bedside Distance Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AcousticPresetTile(
                        title = "枕边近场",
                        subtitle = "+6dB · 标准",
                        selected = abs(settings.micGainDb - 6f) <= 2f && abs(settings.startThreshold - 0.48f) <= 0.05f,
                        onClick = { onApplyPreset(0.48f, 6f) },
                        modifier = Modifier.weight(1f)
                    )
                    AcousticPresetTile(
                        title = "床头远场",
                        subtitle = "+14dB · 推荐",
                        selected = abs(settings.micGainDb - 14f) <= 2.5f && abs(settings.startThreshold - 0.35f) <= 0.06f,
                        onClick = { onApplyPreset(0.35f, 14f) },
                        modifier = Modifier.weight(1f)
                    )
                    AcousticPresetTile(
                        title = "极致远场",
                        subtitle = "+20dB · 超敏",
                        selected = settings.micGainDb >= 18f && settings.startThreshold <= 0.26f,
                        onClick = { onApplyPreset(0.22f, 20f) },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.7f))

                // Slider 1: Digital Mic Preamp Gain (0..+24 dB)
                val linearMult = AudioGainProcessor.dbToLinear(settings.micGainDb)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "麦克风远场增益",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimaryNight
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "+%.0f dB (%.1f×)", settings.micGainDb, linearMult),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SkyCyan
                        )
                    }
                    Text(
                        text = "带软限幅防爆音，手机放床头柜 1 米处也能清晰拾取轻声呢喃",
                        fontSize = 11.sp,
                        color = TextMutedNight
                    )
                    Slider(
                        value = settings.micGainDb,
                        onValueChange = onMicGainDbChanged,
                        valueRange = 0f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = SkyCyan,
                            activeTrackColor = SkyCyan,
                            inactiveTrackColor = ObsidianElevated
                        )
                    )
                }

                // Slider 2: Intuitive Sensitivity (Higher = MORE sensitive!)
                val sensPct = (settings.sensitivityLevel * 100f).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "梦话触发灵敏度（越往右越灵敏）",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimaryNight
                        )
                        Text(
                            text = "$sensPct% (阈值 ${String.format(Locale.US, "%.2f", settings.startThreshold)})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MoonlightIndigo
                        )
                    }
                    Slider(
                        value = settings.sensitivityLevel,
                        onValueChange = onSensitivityChanged,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MoonlightIndigo,
                            activeTrackColor = MoonlightIndigo,
                            inactiveTrackColor = ObsidianElevated
                        )
                    )
                }

                HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.7f))

                SettingSwitchRow(
                    title = "自动端侧离线转写梦话",
                    subtitle = "内置 Vosk 本地中文模型，切片保存后自动转为文字",
                    checked = settings.autoTranscribe,
                    onCheckedChange = onAutoTranscribeChanged
                )

                SettingSwitchRow(
                    title = "同时记录明显鼾声与夜间响动",
                    subtitle = "默认专注人声呓语；开启后也记录高分贝呼噜声",
                    checked = settings.captureLoudSnoreEvents,
                    onCheckedChange = onCaptureSnoreChanged
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun AcousticPresetTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MoonlightIndigo.copy(alpha = 0.16f) else ObsidianElevated.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MoonlightIndigo.copy(alpha = 0.75f) else ObsidianBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) TextPrimaryNight else TextSecondaryNight,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = if (selected) MoonlightIndigo else TextMutedNight,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BatteryKeepAliveBanner(
    isBatteryExempt: Boolean,
    onRequestBatteryExemption: () -> Unit
) {
    var expandedTips by remember { mutableStateOf(false) }

    if (isBatteryExempt) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, ObsidianBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandedTips = !expandedTips }
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(QuietEmerald)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "电池优化已豁免 · 息屏保活就绪",
                            fontSize = 12.sp,
                            color = TextSecondaryNight
                        )
                    }
                    Text(
                        text = if (expandedTips) "收起" else "锁屏提示",
                        fontSize = 11.sp,
                        color = MoonlightIndigo
                    )
                }
                AnimatedVisibility(visible = expandedTips) {
                    Text(
                        text = "澎湃OS / MIUI / ColorOS / 鸿蒙用户建议在系统「应用详情 → 省电策略」设为无限制，并在最近任务界面下拉锁定 DeepSleep。",
                        fontSize = 11.sp,
                        color = TextMutedNight,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1B1406),
            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BatteryAlert,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "开启后台保活白名单",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFDE68A)
                        )
                        Text(
                            text = "避免夜间息屏 8 小时被系统休眠杀后台",
                            fontSize = 11.sp,
                            color = Color(0xFFA8A29E)
                        )
                    }
                }
                Button(
                    onClick = onRequestBatteryExemption,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = Color(0xFF1C1917)
                    )
                ) {
                    Text("去开启", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatusPillBadge(
    monitorState: LiveMonitorState,
    micGainDb: Float
) {
    val (bg, dot, text) = when {
        !monitorState.isMonitoring -> Triple(
            ObsidianGlass,
            TextMutedNight,
            "待机 · 远场增益 +${micGainDb.roundToInt()}dB"
        )
        monitorState.segmenterState == SpeechSegmenter.State.RECORDING -> {
            val sec = String.format(Locale.US, "%.1fs", monitorState.currentClipDurationMs / 1000f)
            Triple(
                Color(0xFF332005),
                WarmAmber,
                "捕获梦话切片中 · $sec"
            )
        }
        monitorState.segmenterState == SpeechSegmenter.State.CANDIDATE -> Triple(
            Color(0xFF0A2536),
            SkyCyan,
            "检测到人声信号…"
        )
        else -> Triple(
            Color(0xFF121833),
            AuroraTeal,
            "远场静默监听中 (+${micGainDb.roundToInt()}dB)"
        )
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, dot.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimaryNight
        )
    }
}

@Composable
private fun LiveVadWaveformCanvas(
    waveHistory: List<Float>,
    vadProb: Float,
    threshold: Float,
    segmenterState: SpeechSegmenter.State,
    isMonitoring: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF040710))
            .border(1.dp, ObsidianBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerY = h / 2f
            val bars = waveHistory.ifEmpty { List(42) { 0.04f } }
            val count = bars.size
            val slotW = (w - 8.dp.toPx()) / count
            val barW = (slotW * 0.52f).coerceAtLeast(2f)

            // Center calm horizon line
            drawLine(
                color = ObsidianBorder.copy(alpha = 0.55f),
                start = Offset(0f, centerY),
                end = Offset(w - 8.dp.toPx(), centerY),
                strokeWidth = 1.dp.toPx()
            )

            // Dashed VAD trigger line
            val threshY = h * (1f - threshold.coerceIn(0.08f, 0.92f))
            drawLine(
                color = MoonlightIndigo.copy(alpha = 0.45f),
                start = Offset(0f, threshY),
                end = Offset(w - 8.dp.toPx(), threshY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            bars.forEachIndexed { index, value ->
                val clamped = if (isMonitoring) value.coerceIn(0.05f, 1f) else 0.05f
                val barH = (h * clamped * 0.92f).coerceAtLeast(4f)
                val x = index * slotW + (slotW - barW) / 2f
                val y = (h - barH) / 2f

                val barColor = when {
                    !isMonitoring -> Color(0xFF1E293B)
                    segmenterState == SpeechSegmenter.State.RECORDING && index >= count - 10 -> WarmAmber
                    clamped >= threshold -> SkyCyan
                    else -> MoonlightIndigo.copy(alpha = 0.7f)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }

            // Right-edge vertical live VAD probability needle
            if (isMonitoring) {
                val trackX = w - 3.dp.toPx()
                drawRoundRect(
                    color = ObsidianElevated,
                    topLeft = Offset(trackX, 0f),
                    size = Size(3.dp.toPx(), h),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                val probH = (h * vadProb.coerceIn(0.03f, 1f))
                drawRoundRect(
                    color = if (vadProb >= threshold) WarmAmber else AuroraTeal,
                    topLeft = Offset(trackX, h - probH),
                    size = Size(3.dp.toPx(), probH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, fontSize = 10.sp, color = TextMutedNight)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianElevated.copy(alpha = 0.55f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryNight
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = TextMutedNight
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = DeepIndigo,
                uncheckedThumbColor = TextSecondaryNight,
                uncheckedTrackColor = Color(0xFF1E293B)
            )
        )
    }
}
