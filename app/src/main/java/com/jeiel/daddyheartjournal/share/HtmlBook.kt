package com.jeiel.daddyheartjournal.share

import android.util.Base64
import android.util.Base64OutputStream
import com.jeiel.daddyheartjournal.data.Letter
import com.jeiel.daddyheartjournal.domain.Days
import com.jeiel.daddyheartjournal.domain.Entry
import com.jeiel.daddyheartjournal.domain.Journal
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 앱이 없어도 웹 브라우저로 열리는 책. 받은 사람이 오래 뒤에 열 수 있게 인터넷 주소나 스크립트를 쓰지 않는다.
 * 사라진 파일은 그 자리에 없다고 적는다.
 */
object HtmlBook {
    /** 글 하나를 사진과 목소리까지 담은 웹 문서 하나로. */
    fun single(out: OutputStream, entry: Entry, media: (String) -> File) = out.use { o ->
        page(o, entry.headline, "", listOf(entry), media) { file, type ->
            o.text("data:$type;base64,")
            // 닫으면 바깥 문서까지 닫히므로 마지막 자투리만 내보내게 한다.
            Base64OutputStream(object : FilterOutputStream(o) {
                override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
                override fun close() = flush()
            }, Base64.NO_WRAP).use { encoder -> media(file).inputStream().use { it.copyTo(encoder) } }
        }
    }

    /** 여러 글을 압축 파일로. 안의 '열어 보기.html'을 열면 된다. */
    fun zip(out: OutputStream, title: String, subtitle: String, entries: List<Entry>, media: (String) -> File) = ZipOutputStream(out.buffered()).use { zip ->
        zip.putNextEntry(ZipEntry("열어 보기.html"))
        page(zip, title, subtitle, entries, media) { file, _ -> zip.text("파일/$file") }
        zip.closeEntry()
        zip.setLevel(0)
        entries.flatMap { e -> e.voices.map { it.file } + e.pictures.map { it.file } }.filter { media(it).isFile }.forEach { file ->
            zip.putNextEntry(ZipEntry("파일/$file"))
            media(file).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    private fun page(o: OutputStream, title: String, subtitle: String, entries: List<Entry>, media: (String) -> File, src: (String, String) -> Unit) {
        o.text("<!DOCTYPE html>\n<html lang=\"ko\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>${esc(title)}</title><style>$STYLE</style></head><body><main>\n")
        if (entries.size > 1 || subtitle.isNotEmpty()) {
            o.text("<header><h1>${esc(title)}</h1><p>${esc(subtitle)}</p></header>\n<nav><ol>\n")
            entries.forEach { o.text("<li><a href=\"#g${it.id}\"><time>${Days.dotted(it.letter.date)}</time> ${esc(it.headline)}</a></li>\n") }
            o.text("</ol></nav>\n")
        }
        entries.forEach { e ->
            o.text("<article id=\"g${e.id}\"><p class=\"date\">${esc(Days.long(e.letter.date))}</p>")
            address(e).takeIf { it.isNotEmpty() }?.let { o.text("<p class=\"to\">${esc(it)}</p>") }
            if (e.letter.title.isNotBlank()) o.text("<h2>${esc(e.letter.title.trim())}</h2>")
            if (e.letter.question.isNotBlank()) o.text("<p class=\"q\">${esc(e.letter.question)}</p>")
            if (e.letter.body.isNotBlank()) o.text("<div class=\"body\">${esc(e.letter.body.trim())}</div>")
            e.voices.forEach { v ->
                if (media(v.file).isFile) { o.text("<figure><audio controls preload=\"metadata\" src=\""); src(v.file, "audio/mp4"); o.text("\"></audio><figcaption>목소리 ${Journal.length(v.millis)}</figcaption></figure>") }
                else o.text("<p class=\"gone\">목소리 파일이 없습니다</p>")
            }
            e.pictures.forEach { p ->
                if (media(p.file).isFile) { o.text("<figure><img alt=\"\" src=\""); src(p.file, "image/jpeg"); o.text("\"></figure>") }
                else o.text("<p class=\"gone\">사진 파일이 없습니다</p>")
            }
            o.text("</article>\n")
        }
        o.text("</main></body></html>\n")
    }

    /** "민준(5살 3개월), 서연에게". */
    fun address(entry: Entry): String = if (entry.to.isEmpty()) "" else entry.to.joinToString(", ") { p -> p.name + Journal.age(p, entry.letter.date).let { if (it.isEmpty()) "" else "($it)" } } + "에게"

    fun fileName(letter: Letter, headline: String): String = "${letter.date} ${headline.take(30)}"

    private fun OutputStream.text(s: String) = write(s.toByteArray(Charsets.UTF_8))
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private const val STYLE = "body{margin:0;background:#E9EEF4;color:#16243A;font:18px/1.9 'Noto Serif KR','Nanum Myeongjo',AppleMyungjo,Batang,serif}" +
        "main{max-width:42rem;margin:0 auto;padding:2rem 1.2rem 5rem}header{padding:3rem 0 1rem}h1{font-size:2rem;line-height:1.4;margin:0}header p,.date,.to,.q,.gone,figcaption,time{color:#4C5B73;margin:0}" +
        "nav{border-top:2px solid #16243A;border-bottom:1px solid #C5D0DD;margin:1rem 0 2rem;padding:1rem 0}ol{list-style:none;margin:0;padding:0}a{color:inherit;text-decoration:none;display:block;padding:.2rem 0}a:hover{text-decoration:underline}time{display:inline-block;min-width:6.5rem;font-size:.85em}" +
        "article{background:#FBFCFE;padding:2.2rem 1.8rem;margin:0 0 1.5rem;border-top:6px solid;border-image:repeating-linear-gradient(115deg,#B3202C 0 14px,#FBFCFE 14px 24px,#24508F 24px 38px,#FBFCFE 38px 48px) 6}" +
        "h2{font-size:1.35rem;line-height:1.5;margin:1rem 0 .4rem}.q{margin-top:1rem;font-style:normal;border-left:3px solid #24508F;padding-left:.8rem}.body{white-space:pre-wrap;overflow-wrap:anywhere;margin:1rem 0}figure{margin:1.2rem 0 0}audio{width:100%}img{max-width:100%;height:auto;display:block}figcaption{font-size:.85em}" +
        "@media print{body{background:#fff}article{break-inside:avoid-page}}"
}
