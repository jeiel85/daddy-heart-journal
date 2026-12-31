package com.jeiel.daddyheartjournal.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.jeiel.daddyheartjournal.R
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import java.io.OutputStream

/** 종이로 뽑을 책. A5 크기이고, 글마다 새 쪽에서 시작한다. */
class PdfBook(context: Context) {
    private val serif = ResourcesCompat.getFont(context, R.font.serif) ?: Typeface.SERIF
    private val sans = ResourcesCompat.getFont(context, R.font.sans_regular) ?: Typeface.DEFAULT
    private val bold = ResourcesCompat.getFont(context, R.font.sans_bold) ?: Typeface.DEFAULT_BOLD

    private fun paint(size: Float, face: Typeface, tone: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = tone }
    private val cover = paint(24f, serif, INK)
    private val head = paint(15f, bold, INK)
    private val body = paint(11f, serif, INK)
    private val small = paint(9f, sans, SOFT)

    fun write(out: OutputStream, title: String, subtitle: String, entries: List<Entry>, load: (String) -> Bitmap?) {
        val doc = PdfDocument()
        try {
            draw(title, subtitle, entries, load) { number, paint ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
                paint(page.canvas)
                doc.finishPage(page)
            }
            out.use(doc::writeTo)
        } finally {
            doc.close()
        }
    }

    /** 쪽마다 [page]를 불러 그린다. 시험은 PDF 대신 그림에 그려 모양을 본다. [subtitle]이 비면 표지를 만들지 않는다. */
    fun draw(title: String, subtitle: String, entries: List<Entry>, load: (String) -> Bitmap?, page: (Int, (Canvas) -> Unit) -> Unit) {
        var number = 0
        if (subtitle.isNotEmpty()) page(++number) { c ->
            stripes(c)
            val name = layout(title, cover, 1.4f)
            c.at(name, 250f)
            c.at(layout(subtitle, small, 1.6f), 250f + name.height + 14)
        }
        entries.forEach { e ->
            // 한 글에 놓을 것을 위에서부터 늘어놓고, 넘치면 다음 쪽으로 넘긴다.
            val steps = ArrayDeque<Step>()
            steps += Lines(layout(listOf(Days.long(e.letter.date), HtmlBook.address(e)).filter { it.isNotEmpty() }.joinToString("\n"), small, 1.5f), 14f)
            if (e.letter.title.isNotBlank()) steps += Lines(layout(e.letter.title.trim(), head, 1.4f), 8f)
            if (e.letter.question.isNotBlank()) steps += Lines(layout(e.letter.question, small, 1.5f), 12f)
            if (e.letter.body.isNotBlank()) steps += Lines(layout(e.letter.body.trim(), body, 1.8f), 14f)
            e.voices.forEach { steps += Lines(layout("목소리 ${Journal.length(it.millis)} (종이에는 담을 수 없어 웹 문서로 함께 보관해 주세요)", small, 1.5f), 8f) }
            e.pictures.forEach { steps += Photo(it.file) }
            while (steps.isNotEmpty()) page(++number) { c ->
                var y = TOP
                while (steps.isNotEmpty()) {
                    val rest = steps.first().draw(c, y, load) ?: break
                    steps.removeFirst()
                    rest.next?.let { steps.addFirst(it) }
                    y = rest.y
                    if (rest.next != null) break
                }
                c.drawText("$number", (WIDTH - small.measureText("$number")) / 2, HEIGHT - 28f, small)
            }
        }
    }

    /** 그리고 난 자리와, 다 못 그렸으면 남은 것. */
    private class Rest(val y: Float, val next: Step?)
    private abstract inner class Step { /** 이 쪽에 전혀 놓을 수 없으면 null. */ abstract fun draw(c: Canvas, y: Float, load: (String) -> Bitmap?): Rest? }

    private inner class Lines(val layout: StaticLayout, val gap: Float, val from: Int = 0) : Step() {
        override fun draw(c: Canvas, y: Float, load: (String) -> Bitmap?): Rest? {
            val start = layout.getLineTop(from)
            var end = from
            while (end < layout.lineCount && y + layout.getLineBottom(end) - start <= BOTTOM) end++
            if (end == from) return null
            c.save()
            c.translate(MARGIN, y - start)
            c.clipRect(-MARGIN, start.toFloat(), WIDTH.toFloat(), layout.getLineBottom(end - 1).toFloat())
            layout.draw(c)
            c.restore()
            return Rest(y + layout.getLineBottom(end - 1) - start + gap, if (end < layout.lineCount) Lines(layout, gap, end) else null)
        }
    }

    private inner class Photo(val file: String) : Step() {
        override fun draw(c: Canvas, y: Float, load: (String) -> Bitmap?): Rest? {
            val bitmap = load(file) ?: return Lines(layout("사진 파일이 없음", small, 1.5f), 8f).draw(c, y, load)
            try {
                val scale = minOf(INNER / bitmap.width, (if (bitmap.width >= bitmap.height) 236f else 330f) / bitmap.height)
                val w = bitmap.width * scale
                val h = bitmap.height * scale
                if (y + h > BOTTOM && y > TOP) return null
                c.drawBitmap(bitmap, null, RectF(MARGIN, y, MARGIN + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
                return Rest(y + h + 12, null)
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun layout(text: String, paint: TextPaint, spacing: Float) =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, INNER.toInt()).setLineSpacing(0f, spacing).setTextDirection(android.text.TextDirectionHeuristics.LTR).build()

    private fun Canvas.at(layout: StaticLayout, y: Float) { save(); translate(MARGIN, y); layout.draw(this); restore() }

    /** 항공 우편 봉투의 빗금을 표지 위아래에 두른다. */
    private fun stripes(c: Canvas) = listOf(0f, HEIGHT - 12f).forEach { top ->
        c.save()
        c.clipRect(0f, top, WIDTH.toFloat(), top + 12)
        var x = -12f
        var red = true
        while (x < WIDTH) {
            val p = Path().apply { moveTo(x + 6, top); lineTo(x + 20, top); lineTo(x + 14, top + 12); lineTo(x, top + 12); close() }
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (red) RED else BLUE })
            x += 24
            red = !red
        }
        c.restore()
    }

    companion object {
        const val WIDTH = 420
        const val HEIGHT = 595
        private const val MARGIN = 48f
        private const val INNER = WIDTH - MARGIN * 2
        private const val TOP = 52f
        private const val BOTTOM = HEIGHT - 52f
        private const val INK = 0xFF16243A.toInt()
        private const val SOFT = 0xFF4C5B73.toInt()
        private const val RED = 0xFFB3202C.toInt()
        private const val BLUE = 0xFF24508F.toInt()
    }
}
