package com.jeiel.daddyheartjournal.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.jeiel.daddyheartjournal.data.Address
import com.jeiel.daddyheartjournal.data.JournalData
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.data.Person
import com.jeiel.daddyheartjournal.data.Picture
import com.jeiel.daddyheartjournal.data.Voice
import com.jeiel.daddyheartjournal.ui.components.PhotoLoader
import kotlin.math.abs
import kotlin.math.sin

/** 화면 그림과 시험에 쓰는 지어낸 기록. */
object Samples {
    const val TODAY = "2026-12-31"

    val people = listOf(
        Person(1, "민준", "첫째 아들", "2021-09-12"), Person(2, "서연", "둘째 딸", "2024-01-20"), Person(3, "여보", "아내", "1988-05-03"),
    )

    private val levels = (0 until 48).joinToString("") { i -> (abs(sin(i * .55) * 6 + sin(i * 1.7) * 3)).toInt().coerceIn(0, 9).toString() }

    val letters = listOf(
        Letter(9, "자전거 보조바퀴를 뗀 날", "오늘 공원에서 보조바퀴를 뗐다. 세 번 넘어지고 네 번째에 혼자 갔다.\n손을 놓은 줄도 모르고 \"아빠 꼭 잡아!\" 하고 소리치더라. 벤치까지 갔다가 뒤를 돌아보고는 한참 웃었다.\n무릎에는 노란 밴드를 붙였다. 집에 오는 길에 붕어빵 두 개를 먹었다.", "2026-12-27", "자전거 공원"),
        Letter(8, "", "서연이가 처음으로 양말을 혼자 신었다. 뒤꿈치가 발등에 가 있었지만 신은 건 신은 거다.", "2026-12-20"),
        Letter(7, "", "", "2026-12-13", question = "태어난 날 날씨와 그날 한 일을 말해 주세요."),
        Letter(6, "여보, 올해도 고생 많았어", "이사하고 정신없던 봄에 당신이 짐을 다 정리했지. 그때 고맙다는 말을 제대로 못 했다.", "2026-12-05"),
        Letter(5, "", "아침에 눈이 와서 셋이 문 앞까지만 나갔다 왔다. 눈사람은 주먹만 하게 만들었다.", "2026-11-28", "눈"),
        Letter(4, "할아버지 댁 감나무", "감을 따는 장대는 내가 어릴 때 쓰던 그 장대였다.", "2025-12-31"),
        Letter(3, "일곱 살 민준에게", "초등학교에 가는 너에게.", "2026-10-03", sealedUntil = "2028-09-12"),
        Letter(2, "스무 살 서연에게", "이 편지를 쓸 때 너는 두 살이다.", "2026-06-11", sealedUntil = "2044-01-20"),
        Letter(1, "지난해의 내가", "올해는 조금 일찍 퇴근했는지 궁금하다.", "2025-12-31", sealedUntil = "2026-12-31"),
    )

    val data = JournalData(
        people, letters,
        listOf(9 to 1, 8 to 2, 7 to 1, 6 to 3, 5 to 1, 5 to 2, 4 to 1, 3 to 1, 2 to 2).map { (l, p) -> Address(l.toLong(), p.toLong()) },
        listOf(Voice(1, 9, "ride.m4a", 84_000, levels), Voice(2, 7, "birth.m4a", 312_000, levels.reversed()), Voice(3, 2, "twenty.m4a", 95_000, levels)),
        listOf(Picture(1, 9, "park.jpg"), Picture(2, 9, "evening.jpg"), Picture(3, 5, "snow.jpg")),
    )

    /** 비트맵은 Robolectric 안에서만 만들 수 있어 처음 쓸 때 그린다. */
    fun bitmap(name: String): Bitmap = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).apply {
        density = Bitmap.DENSITY_NONE
        val c = Canvas(this)
        val (top, bottom, hill) = when {
            "snow" in name -> Triple(0xFFB9CBDD, 0xFFE8EFF5, 0xFFF7FAFC)
            "evening" in name -> Triple(0xFF3E4E7A, 0xFFF0A46B, 0xFF2B3A3F)
            else -> Triple(0xFF7FB4DE, 0xFFDDEBF2, 0xFF5E9150)
        }
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, 620f, top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP) })
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawCircle(900f, if ("evening" in name) 520f else 200f, 70f, p.apply { color = 0xFFFFF1C9.toInt() })
        for (layer in 0..2) {
            p.color = blend(hill.toInt(), bottom.toInt(), (2 - layer) * .3f)
            c.drawPath(Path().apply { moveTo(0f, 900f); for (x in 0..1200 step 20) lineTo(x.toFloat(), 560f + layer * 100 + 60 * sin(x * .004f * (layer + 1) + layer * 2)); lineTo(1200f, 900f); close() }, p)
        }
        p.color = blend(hill.toInt(), 0xFF000000.toInt(), .45f)
        listOf(160f, 260f, 1020f).forEach { x -> c.drawRect(x - 9, 560f, x + 9, 760f, p); c.drawCircle(x, 540f, 78f, p) }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int) = (((a shr shift and 255) * (1 - t)) + (b shr shift and 255) * t).toInt() shl shift
        return (255 shl 24) or ch(16) or ch(8) or ch(0)
    }

    val loader = object : PhotoLoader {
        private val cache = mutableMapOf<String, ImageBitmap>()
        override fun ready(name: String, edge: Int): ImageBitmap = cache.getOrPut(name) { bitmap(name).asImageBitmap() }
        override suspend fun load(name: String, edge: Int) = ready(name, edge)
    }
}
