package com.jeiel.daddyheartjournal.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jeiel.daddyheartjournal.data.Voice
import com.jeiel.daddyheartjournal.domain.Journal
import com.jeiel.daddyheartjournal.ui.theme.LocalInk
import com.jeiel.daddyheartjournal.voice.Playing
import kotlin.math.cos
import kotlin.math.sin

private val AirRed = Color(0xFFB3202C)
private val AirBlue = Color(0xFF24508F)
private val EnvelopePaper = Color(0xFFF6F4EF)
private val EnvelopeShade = Color(0xFFD9D7D0)

/** 항공 우편 봉투의 빗금. */
private fun DrawScope.stripes(top: Float, height: Float, step: Float) = clipRect(0f, top, size.width, top + height) {
    var x = -height
    var red = true
    while (x < size.width) {
        drawPath(Path().apply { moveTo(x + height * .6f, top); lineTo(x + height * .6f + step, top); lineTo(x + step, top + height); lineTo(x, top + height); close() }, if (red) AirRed else AirBlue)
        x += step * 1.7f
        red = !red
    }
}

@Composable
fun AirmailEdge(modifier: Modifier = Modifier) = Canvas(modifier.fillMaxWidth().height(5.dp)) { stripes(0f, size.height, 14.dp.toPx()) }

/** 봉한 편지. 앱 아이콘과 같은 봉투이고 어두운 화면에서도 종이 색을 지킨다. */
@Composable
fun Envelope(modifier: Modifier = Modifier) = Canvas(modifier.aspectRatio(1.55f)) {
    val r = CornerRadius(size.width * .02f)
    val edge = size.width * .035f
    val center = Offset(size.width / 2, size.height * .56f)
    drawRoundRect(EnvelopePaper, cornerRadius = r)
    stripes(0f, edge, edge * 1.6f)
    stripes(size.height - edge, edge, edge * 1.6f)
    val fold = Stroke(size.width * .004f)
    drawPath(Path().apply { moveTo(0f, size.height - edge); lineTo(center.x, center.y - edge); lineTo(size.width, size.height - edge) }, EnvelopeShade, style = fold)
    val flap = Path().apply { moveTo(edge * .3f, edge); lineTo(center.x, center.y); lineTo(size.width - edge * .3f, edge); close() }
    drawPath(flap, EnvelopePaper)
    drawPath(flap, EnvelopeShade, style = fold)
    drawRoundRect(EnvelopeShade, cornerRadius = r, style = fold)
    wax(center, size.width * .1f)
}

/** 봉랍. 가운데에 소리 막대를 찍었다. */
private fun DrawScope.wax(center: Offset, radius: Float) {
    val edge = Path()
    for (i in 0..72) {
        val a = i / 72f * 6.2832f
        val r = radius * (1f + .045f * sin(a * 7) + .02f * cos(a * 4))
        if (i == 0) edge.moveTo(center.x + r * cos(a), center.y + r * sin(a)) else edge.lineTo(center.x + r * cos(a), center.y + r * sin(a))
    }
    edge.close()
    drawPath(edge, Color(0xFF9E1A25))
    drawCircle(AirRed, radius * .8f, center)
    val bar = radius * .13f
    listOf(.3f, .62f, 1f, .62f, .3f).forEachIndexed { i, h ->
        val height = radius * .95f * h
        drawRoundRect(Color(0xFFF3D9D6), Offset(center.x + (i - 2) * bar * 2 - bar / 2, center.y - height / 2), Size(bar, height), CornerRadius(bar / 2))
    }
}

/** 작은 봉랍. 봉한 편지 옆에 붙인다. */
@Composable
fun Wax(size: Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size)) { wax(center, this.size.width * .47f) }

/** 편지지의 줄. 글씨를 키우면 줄 높이가 글씨만큼 늘지 않으므로, 실제로 놓인 글줄([text])에 맞춰 긋고 남은 자리를 같은 간격으로 채운다. */
fun Modifier.ruled(text: TextLayoutResult?, color: Color): Modifier = drawBehind {
    if (text == null) return@drawBehind
    fun line(y: Float) = drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx() * .7f)
    for (i in 0 until text.lineCount) line(text.getLineBottom(i))
    val step = text.getLineBottom(0) - text.getLineTop(0)
    var y = text.getLineBottom(text.lineCount - 1) + step
    while (step > 0 && y <= size.height + 1) { line(y); y += step }
}

/** 소리 막대. [progress]까지는 진한 색으로 칠한다. */
@Composable
fun Waveform(levels: List<Int>, progress: Float, modifier: Modifier = Modifier, color: Color = LocalInk.current.blue, rest: Color = LocalInk.current.line) = Canvas(modifier) {
    if (levels.isEmpty()) return@Canvas
    val step = size.width / levels.size
    val bar = (step * .55f).coerceAtMost(4.dp.toPx())
    levels.forEachIndexed { i, level ->
        val h = size.height * (.12f + .88f * level / 9f)
        drawRoundRect(if ((i + .5f) / levels.size <= progress) color else rest, Offset(i * step + (step - bar) / 2, (size.height - h) / 2), Size(bar, h), CornerRadius(bar / 2))
    }
}

/** 녹음 하나. 막대를 누르면 그 자리로 옮겨 간다. */
@Composable
fun VoiceRow(voice: Voice, playing: Playing?, onToggle: () -> Unit, onSeek: (Float) -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = { Spacer(Modifier.width(4.dp)) }) {
    val ink = LocalInk.current
    val now = playing?.takeIf { it.voiceId == voice.id }
    // 되찾은 녹음은 소리 크기를 모른다. 고른 막대로 자리만 보인다.
    val levels = voice.levels.map { it - '0' }.ifEmpty { List(40) { 3 } }
    val progress = now?.let { if (it.length > 0) it.position.toFloat() / it.length else 0f } ?: 0f
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ink.sheet).heightIn(min = 64.dp).padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onToggle, Modifier.clip(CircleShape).background(ink.ink)) { Icon(if (now?.isPlaying == true) AppIcons.Pause else AppIcons.Play, if (now?.isPlaying == true) "멈추기" else "듣기", tint = ink.onInk) }
        Box(Modifier.weight(1f).height(48.dp).clearAndSetSemantics { }.pointerInput(voice.id) { detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) } }, contentAlignment = Alignment.Center) {
            Waveform(levels, progress, Modifier.fillMaxWidth().height(32.dp), rest = ink.soft.copy(alpha = .45f))
        }
        Text(Journal.length(if (now != null) now.position else voice.millis), style = MaterialTheme.typography.labelMedium, color = ink.soft)
        trailing()
    }
}
