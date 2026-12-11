package com.deepsleep.recorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepsleep.recorder.data.AcousticTag
import com.deepsleep.recorder.data.SleepClip
import com.deepsleep.recorder.data.SleepSession
import com.deepsleep.recorder.data.TranscriptState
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun RecordingsScreen(
    sessions: List<SleepSession>,
    playbackState: PlaybackUiState,
    clipFilter: ClipFilter,
    isExportingZip: Boolean,
    onFilterChange: (ClipFilter) -> Unit,
    onTogglePlayClip: (String, SleepClip) -> Unit,
    onSeekPlayback: (Float) -> Unit,
    onTranscribeClip: (String, SleepClip) -> Unit,
    onTranscribeAllPending: (SleepSession) -> Unit,
    onToggleStarClip: (String, String) -> Unit,
    onShareClip: (String, SleepClip) -> Unit,
    onExportSessionZip: (SleepSession) -> Unit,
    onDeleteClip: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val collapsedMap = remember { mutableStateMapOf<String, Boolean>() }
    var sessionPendingDelete by remember { mutableStateOf<SleepSession?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = "睡眠声学报告与梦话回放",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryNight
        )
        Text(
            text = "按晚汇总安静度指数、夜间声学时间轴与离线语音转写结果",
            fontSize = 12.sp,
            color = TextMutedNight
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClipFilter.entries.forEach { filter ->
                val selected = clipFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianCard,
                        labelColor = TextSecondaryNight,
                        selectedContainerColor = MoonlightIndigo.copy(alpha = 0.24f),
                        selectedLabelColor = MoonlightIndigo
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ObsidianBorder,
                        selectedBorderColor = MoonlightIndigo.copy(alpha = 0.65f)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (sessions.isEmpty()) {
            EmptySessionsPlaceholder()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(sessions, key = { it.sessionId }) { session ->
                    val filteredClips = remember(session.clips, clipFilter) {
                        when (clipFilter) {
                            ClipFilter.ALL -> session.clips
                            ClipFilter.DREAM_TALK_ONLY -> session.clips.filter {
                                it.tag == AcousticTag.DREAM_TALK || it.tag == AcousticTag.WHISPER
                            }
                            ClipFilter.WITH_TRANSCRIPT -> session.clips.filter {
                                it.transcript.isNotBlank()
                            }
                            ClipFilter.STARRED -> session.clips.filter { it.starred }
                        }
                    }

                    // Default expand the latest night session
                    val isExpanded = !(collapsedMap[session.sessionId] ?: false)

                    NightSessionReportCard(
                        session = session,
                        filteredClips = filteredClips,
                        isExpanded = isExpanded,
                        isExportingZip = isExportingZip,
                        playbackState = playbackState,
                        onToggleExpand = {
                            collapsedMap[session.sessionId] = isExpanded
                        },
                        onTogglePlayClip = { clip -> onTogglePlayClip(session.sessionId, clip) },
                        onSeekPlayback = onSeekPlayback,
                        onTranscribeClip = { clip -> onTranscribeClip(session.sessionId, clip) },
                        onTranscribeAllPending = { onTranscribeAllPending(session) },
                        onToggleStarClip = { clipId -> onToggleStarClip(session.sessionId, clipId) },
                        onShareClip = { clip -> onShareClip(session.sessionId, clip) },
                        onExportZip = { onExportSessionZip(session) },
                        onDeleteClip = { clipId -> onDeleteClip(session.sessionId, clipId) },
                        onRequestDeleteSession = { sessionPendingDelete = session }
                    )
                }
            }
        }
    }

    sessionPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { sessionPendingDelete = null },
            containerColor = ObsidianCard,
            titleContentColor = TextPrimaryNight,
            textContentColor = TextSecondaryNight,
            title = { Text("删除整晚记录？") },
            text = {
                Text("将永久删除 ${target.sessionId} 当晚的所有 ${target.clips.size} 段 WAV 音频与声学时间轴报告。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(target.sessionId)
                        sessionPendingDelete = null
                    }
                ) {
                    Text("确认删除", color = RecordingCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionPendingDelete = null }) {
                    Text("取消", color = TextSecondaryNight)
                }
            }
        )
    }
}

@Composable
private fun EmptySessionsPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = null,
                tint = TextMutedNight,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "暂无睡眠声音记录",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondaryNight
            )
            Text(
                text = "在「床头监测」页开启整晚睡眠监测后，捕获到的疑似梦话与声学报告将自动归档于此。",
                fontSize = 13.sp,
                color = TextMutedNight
            )
        }
    }
}

@Composable
private fun NightSessionReportCard(
    session: SleepSession,
    filteredClips: List<SleepClip>,
    isExpanded: Boolean,
    isExportingZip: Boolean,
    playbackState: PlaybackUiState,
    onToggleExpand: () -> Unit,
    onTogglePlayClip: (SleepClip) -> Unit,
    onSeekPlayback: (Float) -> Unit,
    onTranscribeClip: (SleepClip) -> Unit,
    onTranscribeAllPending: () -> Unit,
    onToggleStarClip: (String) -> Unit,
    onShareClip: (SleepClip) -> Unit,
    onExportZip: () -> Unit,
    onDeleteClip: (String) -> Unit,
    onRequestDeleteSession: () -> Unit
) {
    val dateTitle = remember(session.startedAtEpochMs) {
        SimpleDateFormat("MM月dd日 EEEE", Locale.CHINA).format(Date(session.startedAtEpochMs))
    }
    val rangeText = remember(session.startedAtEpochMs, session.endedAtEpochMs) {
        val tf = SimpleDateFormat("HH:mm", Locale.getDefault())
        val start = tf.format(Date(session.startedAtEpochMs))
        val end = session.endedAtEpochMs?.let { tf.format(Date(it)) } ?: "监测进行中"
        "$start — $end"
    }

    val scoreColor = when {
        session.quietnessScore >= 85 -> QuietEmerald
        session.quietnessScore >= 70 -> SkyCyan
        else -> WarmAmber
    }
    val scoreTag = when {
        session.quietnessScore >= 88 -> "深睡静谧"
        session.quietnessScore >= 72 -> "轻度声响"
        else -> "夜间活跃"
    }

    val untranscribedCount = remember(session.clips) {
        session.clips.count {
            it.transcriptState == TranscriptState.PENDING || it.transcriptState == TranscriptState.FAILED
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Session Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryNight
                    )
                    Text(
                        text = "$rangeText · 守护 ${formatMinutes(session.totalMonitoredMinutes)}",
                        fontSize = 12.sp,
                        color = TextMutedNight
                    )
                }

                // Circular Quietness Score Ring Gauge
                QuietnessScoreRing(
                    score = session.quietnessScore,
                    scoreTag = scoreTag,
                    accent = scoreColor
                )

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = "展开/折叠",
                        tint = TextSecondaryNight
                    )
                }
            }

            // Summary Metrics Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianElevated.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric("捕获片段", "${session.clips.size} 段")
                MiniMetric("疑似梦话", "${session.dreamTalkCount} 段")
                MiniMetric("发声总长", "${session.totalClipDurationSeconds}s")
                MiniMetric("环境底噪", String.format(Locale.US, "%.0f dBFS", session.avgAmbientDbfs))
            }

            // Night Acoustic Timeline Visualization
            if (session.timeline.isNotEmpty() || session.clips.isNotEmpty()) {
                NightAcousticTimelineCanvas(session = session)
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Session Action Bar (Batch Transcribe + Export ZIP + Delete)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (untranscribedCount > 0) {
                                TextButton(
                                    onClick = onTranscribeAllPending,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Translate,
                                        contentDescription = null,
                                        tint = SkyCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "离线转写 ($untranscribedCount)",
                                        fontSize = 12.sp,
                                        color = SkyCyan
                                    )
                                }
                            }

                            TextButton(
                                onClick = onExportZip,
                                enabled = !isExportingZip,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.FolderZip,
                                    contentDescription = null,
                                    tint = MoonlightIndigo,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isExportingZip) "正在打包…" else "导出整晚报告",
                                    fontSize = 12.sp,
                                    color = MoonlightIndigo
                                )
                            }
                        }

                        IconButton(
                            onClick = onRequestDeleteSession,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "删除本晚",
                                tint = TextMutedNight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (filteredClips.isEmpty()) {
                        Text(
                            text = if (session.clips.isEmpty()) {
                                "本晚非常安静，未触发任何疑似人声或梦话切片。"
                            } else {
                                "当前筛选条件下没有匹配的录音片段。"
                            },
                            fontSize = 12.sp,
                            color = TextMutedNight,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        filteredClips.forEach { clip ->
                            val isThisClipPlaying = playbackState.playingClipId == clip.id
                            ClipItemCard(
                                clip = clip,
                                isSelectedPlayer = isThisClipPlaying,
                                isPlaying = isThisClipPlaying && playbackState.isPlaying,
                                playbackProgress = if (isThisClipPlaying) playbackState.progress else 0f,
                                onTogglePlay = { onTogglePlayClip(clip) },
                                onSeek = { frac ->
                                    if (isThisClipPlaying) onSeekPlayback(frac)
                                },
                                onTranscribe = { onTranscribeClip(clip) },
                                onToggleStar = { onToggleStarClip(clip.id) },
                                onShare = { onShareClip(clip) },
                                onDelete = { onDeleteClip(clip.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NightAcousticTimelineCanvas(session: SleepSession) {
    val tf = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val startMs = session.startedAtEpochMs
    val endMs = max(
        startMs + 60_000L,
        session.endedAtEpochMs
            ?: session.clips.maxOfOrNull { it.capturedAtEpochMs + it.durationMs }
            ?: session.timeline.maxOfOrNull { it.bucketStartEpochMs + 300_000L }
            ?: (startMs + 60_000L)
    )
    val spanMs = (endMs - startMs).coerceAtLeast(60_000L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF050811))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "夜间声音能量与梦话事件时间轴",
                fontSize = 11.sp,
                color = TextMutedNight
            )
            Text(
                text = "琥珀立柱 = 呓语事件",
                fontSize = 10.sp,
                color = WarmAmber.copy(alpha = 0.85f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            val w = size.width
            val h = size.height

            // Baseline
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(0f, h - 4f),
                end = Offset(w, h - 4f),
                strokeWidth = 1.dp.toPx()
            )

            // Ambient dBFS contour from 5-min buckets
            val buckets = session.timeline
            if (buckets.size >= 2) {
                val path = Path()
                buckets.forEachIndexed { idx, bucket ->
                    val x = (((bucket.bucketStartEpochMs - startMs).toFloat() / spanMs) * w).coerceIn(0f, w)
                    val norm = ((bucket.peakDbfs + 75f) / 60f).coerceIn(0.08f, 0.92f)
                    val y = h - 4f - norm * (h - 10f)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = MoonlightIndigo.copy(alpha = 0.55f),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }

            // Event spikes for each captured clip
            session.clips.forEach { clip ->
                val frac = ((clip.capturedAtEpochMs - startMs).toFloat() / spanMs).coerceIn(0.01f, 0.99f)
                val x = frac * w
                val spikeH = (clip.peakVadProb.coerceIn(0.32f, 1f) * (h - 8f))
                val color = when (clip.tag) {
                    AcousticTag.DREAM_TALK -> WarmAmber
                    AcousticTag.WHISPER -> SkyCyan
                    AcousticTag.SNORE_BREATH -> MoonlightIndigo
                    AcousticTag.NIGHT_NOISE -> RecordingCoral
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x - 2.dp.toPx(), h - 4f - spikeH),
                    size = Size(4.dp.toPx(), spikeH),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(tf.format(Date(startMs)), fontSize = 10.sp, color = TextMutedNight)
            Text(tf.format(Date(startMs + spanMs / 2)), fontSize = 10.sp, color = TextMutedNight)
            Text(tf.format(Date(endMs)), fontSize = 10.sp, color = TextMutedNight)
        }
    }
}

@Composable
private fun ClipItemCard(
    clip: SleepClip,
    isSelectedPlayer: Boolean,
    isPlaying: Boolean,
    playbackProgress: Float,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onTranscribe: () -> Unit,
    onToggleStar: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(clip.capturedAtEpochMs) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(clip.capturedAtEpochMs))
    }
    val durSecText = remember(clip.durationMs) {
        String.format(Locale.US, "%.1fs", clip.durationMs / 1000f)
    }

    val tagColor = when (clip.tag) {
        AcousticTag.DREAM_TALK -> WarmAmber
        AcousticTag.WHISPER -> SkyCyan
        AcousticTag.SNORE_BREATH -> MoonlightIndigo
        AcousticTag.NIGHT_NOISE -> RecordingCoral
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianElevated.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (isSelectedPlayer) MoonlightIndigo.copy(alpha = 0.65f) else ObsidianBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top row: Timestamp + Acoustic Tag + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryNight
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tagColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = clip.tag.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = tagColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "$durSecText · VAD ${(clip.peakVadProb * 100).roundToInt()}%",
                        fontSize = 11.sp,
                        color = TextMutedNight
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleStar, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (clip.starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "收藏",
                            tint = if (clip.starred) WarmAmber else TextMutedNight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "分享音频",
                            tint = TextSecondaryNight,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "删除",
                            tint = TextMutedNight,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // Play Button + Interactive Waveform Envelope Scrubber
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) WarmAmber else MoonlightIndigo)
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "暂停" else "播放",
                        tint = Color(0xFF090D16),
                        modifier = Modifier.size(21.dp)
                    )
                }

                ClipWaveformBarScrubber(
                    bars = clip.waveformBars,
                    progress = playbackProgress,
                    isActive = isSelectedPlayer,
                    onTapFraction = { frac ->
                        if (!isSelectedPlayer) {
                            onTogglePlay()
                        } else {
                            onSeek(frac)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                )
            }

            // Offline ASR Transcript Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF080C17))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val (transcriptDisplay, textColor) = when (clip.transcriptState) {
                    TranscriptState.DONE -> "「${clip.transcript}」" to TextPrimaryNight
                    TranscriptState.RUNNING -> "离线模型正在识别梦话内容…" to SkyCyan
                    TranscriptState.EMPTY -> "未识别出清晰词句（可能为轻声呢喃或呼吸声）" to TextMutedNight
                    TranscriptState.FAILED -> "离线转写未完成，点击右侧重试" to RecordingCoral
                    TranscriptState.PENDING -> "尚未转写，点击右侧按钮离线识别文字" to TextMutedNight
                }

                Text(
                    text = transcriptDisplay,
                    fontSize = 12.sp,
                    color = textColor,
                    modifier = Modifier.weight(1f)
                )

                if (clip.transcriptState != TranscriptState.RUNNING) {
                    Text(
                        text = if (clip.transcriptState == TranscriptState.DONE || clip.transcriptState == TranscriptState.EMPTY) {
                            "重转"
                        } else {
                            "转写"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkyCyan,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable { onTranscribe() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipWaveformBarScrubber(
    bars: List<Float>,
    progress: Float,
    isActive: Boolean,
    onTapFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayBars = remember(bars) {
        if (bars.isEmpty()) List(36) { 0.22f } else bars
    }

    Canvas(
        modifier = modifier.pointerInput(isActive) {
            detectTapGestures { offset ->
                if (size.width > 0) {
                    onTapFraction((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val n = displayBars.size
        val slotW = w / n
        val barW = (slotW * 0.58f).coerceAtLeast(2f)

        displayBars.forEachIndexed { i, amp ->
            val barFrac = (i + 0.5f) / n
            val barH = (h * amp.coerceIn(0.08f, 1f)).coerceAtLeast(3.dp.toPx())
            val x = i * slotW + (slotW - barW) / 2f
            val y = (h - barH) / 2f

            val color = when {
                isActive && barFrac <= progress -> WarmAmber
                isActive -> MoonlightIndigo.copy(alpha = 0.45f)
                else -> MoonlightIndigo.copy(alpha = 0.62f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun QuietnessScoreRing(
    score: Int,
    scoreTag: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 4.dp.toPx()
                drawArc(
                    color = ObsidianElevated,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx)
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = (score.coerceIn(0, 100) / 100f) * 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx)
                )
            }
            Text(
                text = "$score",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Text(
            text = scoreTag,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = accent
        )
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimaryNight)
        Text(text = label, fontSize = 10.sp, color = TextMutedNight)
    }
}

private fun formatMinutes(totalMin: Int): String {
    if (totalMin <= 0) return "<1分钟"
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}小时${m}分" else "${m}分钟"
}
