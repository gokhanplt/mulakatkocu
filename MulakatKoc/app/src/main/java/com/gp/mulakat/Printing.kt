package com.gp.mulakat

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>")

/**
 * Kullanıcının vurguladığı cümleler + kendi notları + (isteğe bağlı) anahtar noktalardan
 * A4'e göre dizilmiş, iki sütunlu, siyah-beyaz yazıcıya uygun çalışma notu üretir.
 * Üstü çizilen cümle ve anahtar noktalar dahil edilmez.
 */
fun buildStudySheet(qs: List<Question>, subjects: List<Pair<String, String>>, notes: Notes, withPoints: Boolean): String {
    val date = SimpleDateFormat("d MMMM yyyy", Locale("tr")).format(Date())
    val body = StringBuilder()
    subjects.forEachIndexed { si, (cat, label) ->
        val topics = studyTopics(qs, cat)
        body.append("<section class='subj${if (si > 0) " brk" else ""}'><header><h1>${esc(label.substringAfter(' '))}</h1>")
            .append("<span>Çalışma notu · $date</span></header><div class='cols'>")
        var count = 0
        topics.forEach { q ->
            val marks = notes.marks(q.id); val strikes = notes.strikes(q.id); val note = notes.note(q.id).trim()
            val paras = q.a.split("\n\n").map(::sentences)
            val marked = paras.flatMapIndexed { pi, ss -> ss.filterIndexed { i, _ -> "a$pi.$i" in marks && "a$pi.$i" !in strikes } }
            val markedPts = q.points.filterIndexed { i, _ -> "p$i" in marks && "p$i" !in strikes }
            val touched = marks.isNotEmpty() || strikes.isNotEmpty() || note.isNotEmpty()
            val pts = when {
                touched -> markedPts
                withPoints -> q.points
                else -> emptyList()
            }
            if (marked.isEmpty() && pts.isEmpty() && note.isEmpty()) return@forEach
            count++
            body.append("<article><h2>${esc(q.title ?: q.q)}</h2>")
            if (marked.isNotEmpty()) body.append("<ul class='m'>").append(marked.joinToString("") { "<li>${esc(it)}</li>" }).append("</ul>")
            if (pts.isNotEmpty()) body.append("<ul>").append(pts.joinToString("") { "<li>${esc(it)}</li>" }).append("</ul>")
            if (note.isNotEmpty()) body.append("<div class='note'><b>Notum:</b> ${esc(note)}</div>")
            body.append("</article>")
        }
        if (count == 0) body.append("<p class='empty'>Bu derste henüz vurgu ya da not yok.</p>")
        body.append("</div></section>")
    }
    return """<!DOCTYPE html><html lang="tr"><head><meta charset="utf-8"><style>
@page { size: A4; margin: 10mm 10mm 12mm 10mm; }
* { box-sizing: border-box; }
body { font-family: 'Noto Sans', 'Roboto', sans-serif; font-size: 8.6pt; line-height: 1.32; color: #000; margin: 0; }
header { display: flex; justify-content: space-between; align-items: baseline; border-bottom: 1.5pt solid #000; margin-bottom: 4mm; padding-bottom: 1mm; }
h1 { font-size: 15pt; margin: 0; }
header span { font-size: 8pt; color: #444; }
.brk { break-before: page; page-break-before: always; }
.cols { column-count: 2; column-gap: 6mm; column-rule: 0.5pt solid #bbb; }
article { break-inside: avoid; page-break-inside: avoid; margin: 0 0 3mm; }
h2 { font-size: 9.6pt; margin: 0 0 1mm; padding: 0.6mm 1.5mm; background: #e8e8e8; border-left: 2.5pt solid #000; }
ul { margin: 0 0 1mm; padding-left: 4mm; }
li { margin: 0.4mm 0; }
ul.m li { font-weight: 600; }
.note { border: 0.6pt dashed #555; padding: 1mm 1.5mm; margin-top: 1mm; font-style: italic; }
.empty { color: #666; }
</style></head><body>$body</body></html>"""
}

/** WebView yazdırma işi bitene kadar çöp toplayıcıya gitmesin. */
private var printView: WebView? = null

/** Sistem yazdırma ekranını A4 ile açar (yazıcı ya da "PDF olarak kaydet"). */
fun printHtml(ctx: Context, html: String, jobName: String) {
    val wv = WebView(ctx)
    printView = wv
    wv.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val attrs = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            pm.print(jobName, view.createPrintDocumentAdapter(jobName), attrs)
        }
    }
    wv.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
}
