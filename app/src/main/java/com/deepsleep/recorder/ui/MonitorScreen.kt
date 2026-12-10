package com.deepsleep.recorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepsleep.recorder.audio.SpeechSegmenter
import com.deepsleep.recorder.data.UserSettings
import com.deepsleep.recorder.service.LiveMonitorState
import com.deepsleep.recorder.ui.theme.DeepIndigo
import com.deepsleep.recorder.ui.theme.MoonlightIndigo
import com.deepsleep.recorder.ui.theme.ObsidianBorder
import com.deepsleep.recorder.ui.theme.ObsidianCard
import com.deepsleep.recorder.ui.theme.ObsidianElevated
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
    onThresholdChanged: (Float) -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.NightlightRound,
                        contentDescription = null,
                        tint = MoonlightIndigo,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DeepSleep",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryNight
                    )
                }
                Text(
                    text = "端侧 Silero VAD v5 · 离线梦话捕捉与睡眠声学",
                    fontSize = 12.sp,
                    color = TextMutedNight
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = QuietEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "100% 离线隐私",
                        fontSize = 11.sp,
                        color = QuietEmerald
                    )
                }
            }
        }

        // Error banner if any
        if (monitorState.lastError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2C0B14)),
                border = BorderStroke(1.dp, RecordingCoral.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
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
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissError) {
                        Text("知道了", color = RecordingCoral, fontSize = 12.sp)
                    }
                }
            }
        }

        // Battery Optimization Guard Card
        BatteryKeepAliveCard(
            isBatteryExempt = isBatteryExempt,
            onRequestBatteryExemption = onRequestBatteryExemption
        )

        // Live Acoustic Monitor Hero Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(
                1.dp,
                when (monitorState.segmenterState) {
                    SpeechSegmenter.State.RECORDING -> WarmAmber.copy(alpha = 0.65f)
                    SpeechSegmenter.State.CANDIDATE -> SkyCyan.copy(alpha = 0.55f)
                    SpeechSegmenter.State.IDLE -> ObsidianBorder
                }
            ),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status Pill + Timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(monitorState)
                    Text(
                        text = elapsedText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (monitorState.isMonitoring) TextPrimaryNight else TextMutedNight
                    )
                }

                // Live Waveform + VAD Threshold Overlay Canvas
                LiveVadWaveformCanvas(
                    waveHistory = monitorState.liveWaveHistory,
                    vadProb = monitorState.currentVadProb,
                    threshold = settings.startThreshold,
                    segmenterState = monitorState.segmenterState,
                    isMonitoring = monitorState.isMonitoring
                )

                // Live Telemetry Readouts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TelemetryStatItem(
                        label = "人声概率 (VAD)",
                        value = if (monitorState.isMonitoring) {
                            "${(monitorState.currentVadProb * 100).roundToInt()}%"
                        } else "--",
                        accent = if (monitorState.currentVadProb >= settings.startThreshold) WarmAmber else MoonlightIndigo
                    )
                    TelemetryStatItem(
                        label = "环境声压",
                        value = if (monitorState.isMonitoring) {
                            String.format(Locale.US, "%.0f dBFS", monitorState.currentDbfs)
                        } else "--",
                        accent = TextPrimaryNight
                    )
                    TelemetryStatItem(
                        label = "本晚已捕获",
                        value = "${monitorState.capturedClipsCount} 段",
                        accent = QuietEmerald
                    )
                    TelemetryStatItem(
                        label = "疑似梦话",
                        value = "${monitorState.dreamTalkClipsCount} 段",
                        accent = SkyCyan
                    )
                }

                if (pendingAsrCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianElevated)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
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
                            text = "端侧离线语音引擎正后台转写 $pendingAsrCount 段音频…",
                            fontSize = 12.sp,
                            color = SkyCyan
                        )
                    }
                }

                // Primary Start / Stop CTA + OLED Bedside Clock Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!monitorState.isMonitoring) {
                        Button(
                            onClick = onRequestStart,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepIndigo,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "开始整晚睡眠监测",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Button(
                            onClick = onRequestStop,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF3F121D),
                                contentColor = Color(0xFFFDA4AF)
                            )
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "结束监测并生成报告",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onEnterOledClock,
                        modifier = Modifier.height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = "OLED 床头时钟",
                            tint = MoonlightIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "微光时钟",
                            fontSize = 13.sp,
                            color = TextPrimaryNight
                        )
                    }
                }

                Text(
                    text = "建议夜间插上充电器并将手机麦克风朝向枕边 40~80cm 处，可直接锁屏息屏运行。",
                    fontSize = 11.sp,
                    color = TextMutedNight
                )
            }
        }

        // Sensitivity & Offline AI Settings Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(1.dp, ObsidianBorder),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "VAD 人声触发阈值",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryNight
                        )
                        Text(
                            text = "自带 2.5s 环形预缓冲，说梦话开头绝不丢字",
                            fontSize = 12.sp,
                            color = TextMutedNight
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.2f", settings.startThreshold),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MoonlightIndigo
                    )
                }

                Slider(
                    value = settings.startThreshold,
                    onValueChange = onThresholdChanged,
                    valueRange = 0.30f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = MoonlightIndigo,
                        activeTrackColor = MoonlightIndigo,
                        inactiveTrackColor = ObsidianElevated
                    )
                )

                // Quick sensitivity presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetChip(
                        label = "高灵敏 (0.40)",
                        selected = kotlin.math.abs(settings.startThreshold - 0.40f) < 0.03f,
                        onClick = { onThresholdChanged(0.40f) }
                    )
                    PresetChip(
                        label = "标准推荐 (0.55)",
                        selected = kotlin.math.abs(settings.startThreshold - 0.55f) < 0.03f,
                        onClick = { onThresholdChanged(0.55f) }
                    )
                    PresetChip(
                        label = "防误触 (0.70)",
                        selected = kotlin.math.abs(settings.startThreshold - 0.70f) < 0.03f,
                        onClick = { onThresholdChanged(0.70f) }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                SettingSwitchRow(
                    title = "自动端侧离线转写梦话",
                    subtitle = "内置 Vosk 本地中文语音模型，捕获切片后自动转写为文字",
                    checked = settings.autoTranscribe,
                    onCheckedChange = onAutoTranscribeChanged
                )

                SettingSwitchRow(
                    title = "同时捕获明显鼾声与夜间大声响动",
                    subtitle = "默认仅录制人声呓语；开启后也会记录高分贝呼噜声",
                    checked = settings.captureLoudSnoreEvents,
                    onCheckedChange = onCaptureSnoreChanged
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun BatteryKeepAliveCard(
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
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(QuietEmerald)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "已豁免系统电池优化 · 锁屏保活就绪",
                            fontSize = 12.sp,
                            color = TextSecondaryNight
                        )
                    }
                    Text(
                        text = if (expandedTips) "收起指南" else "国产系统提示",
                        fontSize = 11.sp,
                        color = MoonlightIndigo
                    )
                }
                AnimatedVisibility(visible = expandedTips) {
                    Text(
                        text = "澎湃OS / MIUI / ColorOS / 鸿蒙用户建议同时在系统「应用详情 → 省电策略」中设为“无限制”，并在最近任务列表中下拉锁定本应用，确保整晚 8 小时不中断。",
                        fontSize = 11.sp,
                        color = TextMutedNight,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1608)),
            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.BatteryAlert,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "建议开启后台无限制保活（防夜间杀后台）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFDE68A)
                    )
                }
                Text(
                    text = "夜间息屏监听长达 7~9 小时，未加入电池白名单可能导致凌晨录音被系统休眠中断。",
                    fontSize = 12.sp,
                    color = Color(0xFFD6D3D1)
                )
                Button(
                    onClick = onRequestBatteryExemption,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = Color(0xFF1C1917)
                    )
                ) {
                    Text("一键加入省电白名单", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(monitorState: LiveMonitorState) {
    val (bg, dot, text) = when {
        !monitorState.isMonitoring -> Triple(
            ObsidianElevated,
            TextMutedNight,
            "待机就绪"
        )
        monitorState.segmenterState == SpeechSegmenter.State.RECORDING -> {
            val sec = String.format(Locale.US, "%.1fs", monitorState.currentClipDurationMs / 1000f)
            Triple(
                Color(0xFF332006),
                WarmAmber,
                "正在切片保存 ($sec)"
            )
        }
        monitorState.segmenterState == SpeechSegmenter.State.CANDIDATE -> Triple(
            Color(0xFF0C2738),
            SkyCyan,
            "检测到疑似人声…"
        )
        else -> Triple(
            Color(0xFF141B33),
            MoonlightIndigo,
            "静默监听 (2.5s 预缓冲)"
        )
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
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
            .height(118.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF050811))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bars = waveHistory.ifEmpty { List(42) { 0.04f } }
            val count = bars.size
            val slotW = w / count
            val barW = (slotW * 0.56f).coerceAtLeast(2f)

            // Dashed VAD trigger threshold line
            val threshY = h * (1f - threshold.coerceIn(0.05f, 0.95f))
            drawLine(
                color = MoonlightIndigo.copy(alpha = 0.42f),
                start = Offset(0f, threshY),
                end = Offset(w, threshY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            bars.forEachIndexed { index, value ->
                val clamped = if (isMonitoring) value.coerceIn(0.04f, 1f) else 0.04f
                val barH = (h * clamped).coerceAtLeast(4f)
                val x = index * slotW + (slotW - barW) / 2f
                val y = (h - barH) / 2f

                val barColor = when {
                    !isMonitoring -> Color(0xFF1E293B)
                    segmenterState == SpeechSegmenter.State.RECORDING && index >= count - 8 -> WarmAmber
                    clamped >= threshold -> SkyCyan
                    else -> MoonlightIndigo.copy(alpha = 0.65f)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }

            // Live VAD probability indicator bar on right edge
            if (isMonitoring) {
                val probH = (h * vadProb.coerceIn(0.02f, 1f))
                drawRoundRect(
                    color = if (vadProb >= threshold) WarmAmber else QuietEmerald,
                    topLeft = Offset(w - 4.dp.toPx(), h - probH),
                    size = Size(3.dp.toPx(), probH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

@Composable
private fun TelemetryStatItem(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, fontSize = 11.sp, color = TextMutedNight)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = ObsidianElevated,
            labelColor = TextSecondaryNight,
            selectedContainerColor = MoonlightIndigo.copy(alpha = 0.22f),
            selectedLabelColor = MoonlightIndigo
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ObsidianBorder,
            selectedBorderColor = MoonlightIndigo.copy(alpha = 0.6f)
        )
    )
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
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianElevated.copy(alpha = 0.55f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
