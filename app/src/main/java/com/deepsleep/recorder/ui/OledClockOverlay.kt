package com.deepsleep.recorder.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepsleep.recorder.audio.SpeechSegmenter
import com.deepsleep.recorder.service.LiveMonitorState
import com.deepsleep.recorder.ui.theme.PureBlack
import com.deepsleep.recorder.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen pure-black OLED bedside clock with periodic pixel shifting to prevent burn-in
 * and ultra-low luminance night colors so it never disturbs dark adaptation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OledClockOverlay(
    monitorState: LiveMonitorState,
    onExit: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val timeStr = remember(nowMs / 1000L) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
    }
    val dateStr = remember(nowMs / 60_000L) {
        SimpleDateFormat("MM月dd日 EEEE", Locale.CHINA).format(Date(nowMs))
    }

    // Subtle Lissajous drift every minute within ±26px X / ±42px Y to eliminate static OLED pixel wear
    val minuteTick = (nowMs / 60_000L).toDouble()
    val shiftX = (sin(minuteTick * 0.55) * 26.0).roundToInt()
    val shiftY = (cos(minuteTick * 0.37) * 42.0).roundToInt()

    val isRecordingClip = monitorState.segmenterState == SpeechSegmenter.State.RECORDING
    val dimClockColor = Color(0xFF78716C).copy(alpha = 0.68f)
    val dimSubColor = Color(0xFF57534E).copy(alpha = 0.62f)
    val dotColor = when {
        !monitorState.isMonitoring -> Color(0xFF44403C)
        isRecordingClip -> WarmAmber.copy(alpha = 0.78f)
        else -> Color(0xFF6366F1).copy(alpha = 0.55f)
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { /* Ignore single accidental pillow tap */ },
                onDoubleClick = onExit,
                onLongClick = onExit
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .offset { IntOffset(shiftX, shiftY) }
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = timeStr,
                fontSize = 84.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = 2.sp,
                color = dimClockColor
            )

            Text(
                text = dateStr,
                fontSize = 14.sp,
                color = dimSubColor
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val statusText = when {
                    !monitorState.isMonitoring -> "待机未监听"
                    isRecordingClip -> "捕获声音切片中 · 本晚 ${monitorState.capturedClipsCount} 段"
                    else -> "端侧静默守护中 · 本晚 ${monitorState.capturedClipsCount} 段"
                }
                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    color = dimSubColor
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            Text(
                text = "双击或长按屏幕任意处返回",
                fontSize = 11.sp,
                color = Color(0xFF3F3F46).copy(alpha = 0.55f)
            )
        }
    }
}
