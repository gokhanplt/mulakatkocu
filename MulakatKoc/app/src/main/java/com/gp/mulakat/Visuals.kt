package com.gp.mulakat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

// ------------------------------------------------------------------ Görsel tanımları
/** Konu anlatımındaki çizimler. Her biri kısa bir başlıkla (caption) gösterilir. */
sealed class Viz(val caption: String) {
    /** Dizi gözleri. linked = bağlı liste (oklar), vertical = yığın gibi dikey. ptr: göz indeksi -> üstte etiket (front, top…). */
    class Cells(caption: String, val cells: List<String>, val idx: List<String>? = null, val hi: Set<Int> = emptySet(),
                val dim: Set<Int> = emptySet(), val ptr: Map<Int, String> = emptyMap(), val linked: Boolean = false,
                val vertical: Boolean = false, val circular: Boolean = false) : Viz(caption)
    /** İkili ağaç; düzey sırası (heap dizisi gibi) liste, null = boş. note: düğüm altında küçük not (denge faktörü vb.). */
    class Tree(caption: String, val nodes: List<String?>, val hi: Set<Int> = emptySet(), val note: Map<Int, String> = emptyMap(),
               val bad: Set<Int> = emptySet()) : Viz(caption)
    /** Genel ağaç (B-ağacı vb.): her düzey bir satır, her düğüm "10|20" gibi çok anahtarlı kutu; children: üst düğüm -> alt düğüm indeksleri. */
    class MultiTree(caption: String, val levels: List<List<String>>, val children: List<List<Int>>, val hi: Set<String> = emptySet()) : Viz(caption)
    /** Graf: düğüm adı ve 0..1 koordinat. */
    class Graph(caption: String, val nodes: List<N>, val edges: List<E>, val directed: Boolean = false,
                val hiNodes: Set<String> = emptySet(), val tag: Map<String, String> = emptyMap()) : Viz(caption)
    /** Tablo: ilk satır başlık. hi: (satır, sütun) vurgulu hücreler. */
    class Grid(caption: String, val rows: List<List<String>>, val hi: Set<Pair<Int, Int>> = emptySet(),
               val header: Boolean = true, val bad: Set<Pair<Int, Int>> = emptySet()) : Viz(caption)
    /** Karmaşıklık sınıflarının büyüme eğrileri. */
    class Curves(caption: String) : Viz(caption)
    /** Adım adım akış (kutular + oklar). */
    class Flow(caption: String, val steps: List<String>, val hi: Set<Int> = emptySet(), val vertical: Boolean = false) : Viz(caption)
    /** Çubuk grafik (sıralama adımları). split: dikey bölme çizgisi indeksi. */
    class Bars(caption: String, val values: List<Int>, val hi: Set<Int> = emptySet(), val done: Set<Int> = emptySet(), val split: Int? = null) : Viz(caption)
    /** Önce → sonra: iki görsel yan yana. */
    class Side(caption: String, val left: Viz, val right: Viz, val mid: String = "→") : Viz(caption)
    /** Kümeler / katmanlar: iç içe halkalar (P ⊆ NP, ANSI/SPARC gibi). */
    class Layers(caption: String, val items: List<String>, val nested: Boolean = true) : Viz(caption)
}

data class N(val id: String, val x: Float, val y: Float)
data class E(val a: String, val b: String, val w: String = "", val hi: Boolean = false)

// ------------------------------------------------------------------ Renkler
private val Blue = Color(0xFF7C9CFF)
private val Green = Color(0xFF4FD1A5)
private val Yellow = Color(0xFFFFD54F)
private val Red = Color(0xFFFF7A85)
private val Ink = Color(0xFFE8EAF6)
private val Soft = Color(0xFF2B3150)
private val Panel = Color(0xFF151A2C)

// ------------------------------------------------------------------ Kutu: başlık + çizim
@Composable
fun VizBox(viz: Viz) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("🎨 ${viz.caption}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Yellow)
        VizCanvas(viz, Modifier.fillMaxWidth())
    }
}

@Composable
private fun VizCanvas(viz: Viz, modifier: Modifier) {
    if (viz is Viz.Side) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { SmallCap(viz.left.caption); VizCanvas(viz.left, Modifier.fillMaxWidth()) }
            Text(viz.mid, fontSize = 22.sp, color = Yellow, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
            Column(Modifier.weight(1f)) { SmallCap(viz.right.caption); VizCanvas(viz.right, Modifier.fillMaxWidth()) }
        }
        return
    }
    val tm = rememberTextMeasurer()
    Canvas(modifier.height(heightOf(viz))) {
        when (viz) {
            is Viz.Cells -> drawCells(tm, viz)
            is Viz.Tree -> drawTree(tm, viz)
            is Viz.MultiTree -> drawMulti(tm, viz)
            is Viz.Graph -> drawGraph(tm, viz)
            is Viz.Grid -> drawGrid(tm, viz)
            is Viz.Curves -> drawCurves(tm)
            is Viz.Flow -> drawFlow(tm, viz)
            is Viz.Bars -> drawBars(tm, viz)
            is Viz.Layers -> drawLayers(tm, viz)
            is Viz.Side -> {}
        }
    }
}

@Composable
private fun SmallCap(s: String) {
    if (s.isNotBlank()) Text(s, fontSize = 11.sp, color = Ink.copy(alpha = .7f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

private fun heightOf(v: Viz): Dp = when (v) {
    is Viz.Cells -> if (v.vertical) (v.cells.size * 34 + 20).dp else if (v.circular) 190.dp else 86.dp
    is Viz.Tree -> (depth(v.nodes.size) * 58 + 16).dp
    is Viz.MultiTree -> (v.levels.size * 62 + 10).dp
    is Viz.Graph -> 190.dp
    is Viz.Grid -> (v.rows.size * 28 + 4).dp
    is Viz.Curves -> 200.dp
    is Viz.Flow -> if (v.vertical || v.steps.size > 4) (v.steps.size * 46).dp else 78.dp
    is Viz.Bars -> 130.dp
    is Viz.Layers -> 180.dp
    is Viz.Side -> 0.dp
}

private fun depth(n: Int) = if (n <= 0) 1 else floor(log2(n.toDouble())).toInt() + 1

// ------------------------------------------------------------------ Yardımcılar
private fun DrawScope.text(tm: TextMeasurer, s: String, c: Offset, color: Color = Ink, size: Int = 13,
                           bold: Boolean = false, maxW: Float? = null) {
    val style = TextStyle(color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center)
    val r = tm.measure(s, style, constraints = if (maxW != null) Constraints(maxWidth = max(1, maxW.toInt())) else Constraints())
    drawText(r, topLeft = Offset(c.x - r.size.width / 2f, c.y - r.size.height / 2f))
}

private fun DrawScope.arrow(from: Offset, to: Offset, color: Color, w: Float = 2.dp.toPx(), head: Boolean = true) {
    drawLine(color, from, to, w)
    if (!head) return
    val a = atan2(to.y - from.y, to.x - from.x); val l = 8.dp.toPx()
    val p = Path().apply {
        moveTo(to.x, to.y)
        lineTo(to.x - l * cos(a - .45f), to.y - l * sin(a - .45f))
        lineTo(to.x - l * cos(a + .45f), to.y - l * sin(a + .45f)); close()
    }
    drawPath(p, color)
}

private fun DrawScope.box(tl: Offset, sz: Size, fill: Color, stroke: Color = Blue, r: Float = 6.dp.toPx()) {
    drawRoundRect(fill, tl, sz, CornerRadius(r))
    drawRoundRect(stroke, tl, sz, CornerRadius(r), style = Stroke(1.5.dp.toPx()))
}

// ------------------------------------------------------------------ Çizimler
private fun DrawScope.drawCells(tm: TextMeasurer, v: Viz.Cells) {
    val n = v.cells.size
    if (v.circular) {
        val c = Offset(size.width / 2, size.height / 2); val R = min(size.width, size.height) / 2 - 26.dp.toPx(); val r = R - 30.dp.toPx()
        for (i in 0 until n) {
            val a0 = -90f + i * 360f / n
            val fill = when { i in v.hi -> Green.copy(.55f); i in v.dim -> Soft.copy(.3f); else -> Soft }
            drawArc(fill, a0, 360f / n, true, Offset(c.x - R, c.y - R), Size(2 * R, 2 * R))
            drawArc(Blue, a0, 360f / n, true, Offset(c.x - R, c.y - R), Size(2 * R, 2 * R), style = Stroke(1.5.dp.toPx()))
            val mid = Math.toRadians((a0 + 180f / n).toDouble())
            text(tm, v.cells[i], Offset(c.x + (R - 18.dp.toPx()) * cos(mid).toFloat(), c.y + (R - 18.dp.toPx()) * sin(mid).toFloat()), bold = true)
            text(tm, "$i", Offset(c.x + (R + 10.dp.toPx()) * cos(mid).toFloat(), c.y + (R + 10.dp.toPx()) * sin(mid).toFloat()), Ink.copy(.6f), 10)
            v.ptr[i]?.let { text(tm, it, Offset(c.x + (r - 22.dp.toPx()) * cos(mid).toFloat(), c.y + (r - 22.dp.toPx()) * sin(mid).toFloat()), Yellow, 11, true) }
        }
        drawCircle(Panel, r, c)
        return
    }
    if (v.vertical) {
        val w = min(size.width * .5f, 160.dp.toPx()); val h = 30.dp.toPx(); val x = (size.width - w) / 2
        for (i in 0 until n) {
            val y = 10.dp.toPx() + (n - 1 - i) * (h + 4.dp.toPx())
            box(Offset(x, y), Size(w, h), if (i in v.hi) Green.copy(.45f) else Soft)
            text(tm, v.cells[i], Offset(x + w / 2, y + h / 2), bold = true)
            v.ptr[i]?.let { arrow(Offset(x + w + 46.dp.toPx(), y + h / 2), Offset(x + w + 4.dp.toPx(), y + h / 2), Yellow); text(tm, it, Offset(x + w + 70.dp.toPx(), y + h / 2), Yellow, 12, true) }
        }
        return
    }
    val gap = if (v.linked) 22.dp.toPx() else 0f
    val extra = if (v.linked) 40.dp.toPx() else 0f
    val cw = min(58.dp.toPx(), (size.width - extra - gap * (n - 1)) / n)
    val total = n * cw + gap * (n - 1) + extra
    val x0 = (size.width - total) / 2; val y = 26.dp.toPx(); val h = 34.dp.toPx()
    for (i in 0 until n) {
        val x = x0 + i * (cw + gap)
        val fill = when { i in v.hi -> Green.copy(.45f); i in v.dim -> Soft.copy(.25f); else -> Soft }
        box(Offset(x, y), Size(cw, h), fill, if (i in v.dim) Blue.copy(.3f) else Blue, if (v.linked) 6.dp.toPx() else 2.dp.toPx())
        text(tm, v.cells[i], Offset(x + cw / 2, y + h / 2), if (i in v.dim) Ink.copy(.35f) else Ink, if (cw < 34.dp.toPx()) 11 else 13, true)
        v.idx?.getOrNull(i)?.let { text(tm, it, Offset(x + cw / 2, y + h + 11.dp.toPx()), Ink.copy(.6f), 10) }
        v.ptr[i]?.let { text(tm, it, Offset(x + cw / 2, 9.dp.toPx()), Yellow, 11, true); arrow(Offset(x + cw / 2, 15.dp.toPx()), Offset(x + cw / 2, y - 1), Yellow, 1.5.dp.toPx()) }
        if (v.linked) {
            val sx = x + cw; val ex = if (i < n - 1) x + cw + gap else x + cw + gap + 4.dp.toPx()
            arrow(Offset(sx - 6.dp.toPx(), y + h / 2), Offset(ex, y + h / 2), Yellow)
            if (i == n - 1) text(tm, "null", Offset(ex + 16.dp.toPx(), y + h / 2), Red, 11, true)
        }
    }
}

private fun DrawScope.drawTree(tm: TextMeasurer, v: Viz.Tree) {
    val d = depth(v.nodes.size); val lh = 58.dp.toPx(); val r = 16.dp.toPx()
    fun pos(i: Int): Offset {
        val lvl = floor(log2((i + 1).toDouble())).toInt(); val p = i + 1 - (1 shl lvl)
        return Offset((p + .5f) / (1 shl lvl) * size.width, 24.dp.toPx() + lvl * lh)
    }
    for (i in v.nodes.indices) if (v.nodes[i] != null && i > 0 && v.nodes[(i - 1) / 2] != null)
        drawLine(Blue.copy(.7f), pos((i - 1) / 2), pos(i), 2.dp.toPx())
    for (i in v.nodes.indices) {
        val s = v.nodes[i] ?: continue; val p = pos(i)
        val fill = when { i in v.bad -> Red.copy(.6f); i in v.hi -> Green.copy(.6f); else -> Soft }
        drawCircle(fill, r, p); drawCircle(if (i in v.bad) Red else Blue, r, p, style = Stroke(1.5.dp.toPx()))
        text(tm, s, p, size = if (s.length > 2) 11 else 13, bold = true)
        v.note[i]?.let { text(tm, it, Offset(p.x, p.y + r + 9.dp.toPx()), Yellow, 10, true) }
    }
    if (d == 0) return
}

private fun DrawScope.drawMulti(tm: TextMeasurer, v: Viz.MultiTree) {
    val lh = 62.dp.toPx(); val h = 28.dp.toPx()
    val centers = v.levels.mapIndexed { l, row ->
        row.mapIndexed { i, _ -> Offset((i + .5f) / row.size * size.width, 18.dp.toPx() + l * lh) }
    }
    v.levels.forEachIndexed { l, row ->
        row.forEachIndexed { i, s ->
            val keys = s.split("|"); val kw = 24.dp.toPx(); val w = keys.size * kw
            val c = centers[l][i]
            if (l + 1 < v.levels.size) v.children.getOrNull(centers.take(l).sumOf { it.size } + i)?.forEach { ch ->
                centers[l + 1].getOrNull(ch)?.let { drawLine(Blue.copy(.7f), Offset(c.x, c.y + h / 2), Offset(it.x, it.y - h / 2), 1.5.dp.toPx()) }
            }
            keys.forEachIndexed { k, key ->
                val tl = Offset(c.x - w / 2 + k * kw, c.y - h / 2)
                box(tl, Size(kw, h), if (key in v.hi) Green.copy(.55f) else Soft, Blue, 2.dp.toPx())
                text(tm, key, Offset(tl.x + kw / 2, c.y), size = 11, bold = true)
            }
        }
    }
}

private fun DrawScope.drawGraph(tm: TextMeasurer, v: Viz.Graph) {
    val pad = 22.dp.toPx(); val r = 15.dp.toPx()
    fun p(id: String) = v.nodes.first { it.id == id }.let { Offset(pad + it.x * (size.width - 2 * pad), pad + it.y * (size.height - 2 * pad)) }
    v.edges.forEach { e ->
        val a = p(e.a); val b = p(e.b); val col = if (e.hi) Green else Blue.copy(.6f)
        val dir = (b - a); val len = dir.getDistance(); val u = Offset(dir.x / len, dir.y / len)
        arrow(a + u * r, b - u * (r + 1), col, if (e.hi) 3.5.dp.toPx() else 2.dp.toPx(), v.directed)
        if (e.w.isNotEmpty()) {
            val m = (a + b) / 2f
            drawCircle(Panel, 10.dp.toPx(), m)
            text(tm, e.w, m, if (e.hi) Green else Yellow, 12, true)
        }
    }
    v.nodes.forEach { n ->
        val c = p(n.id)
        drawCircle(if (n.id in v.hiNodes) Green.copy(.6f) else Soft, r, c); drawCircle(Blue, r, c, style = Stroke(1.5.dp.toPx()))
        text(tm, n.id, c, bold = true)
        v.tag[n.id]?.let { text(tm, it, Offset(c.x, c.y - r - 9.dp.toPx()), Yellow, 11, true) }
    }
}

private fun DrawScope.drawGrid(tm: TextMeasurer, v: Viz.Grid) {
    val cols = v.rows.maxOf { it.size }; val rh = 28.dp.toPx()
    val cw = size.width / cols
    v.rows.forEachIndexed { r, row ->
        row.forEachIndexed { c, s ->
            val tl = Offset(c * cw, r * rh)
            val fill = when {
                r to c in v.bad -> Red.copy(.45f)
                r to c in v.hi -> Green.copy(.45f)
                v.header && r == 0 -> Blue.copy(.35f)
                else -> if (r % 2 == 0) Soft else Soft.copy(.6f)
            }
            drawRect(fill, tl, Size(cw, rh))
            drawRect(Panel, tl, Size(cw, rh), style = Stroke(1.dp.toPx()))
            text(tm, s, Offset(tl.x + cw / 2, tl.y + rh / 2), size = if (cols > 6) 10 else 12, bold = (v.header && r == 0) || r to c in v.hi,
                maxW = cw - 4.dp.toPx())
        }
    }
}

private fun DrawScope.drawCurves(tm: TextMeasurer) {
    val pad = 26.dp.toPx(); val w = size.width - 2 * pad - 50.dp.toPx(); val h = size.height - 2 * pad
    val o = Offset(pad, pad + h)
    arrow(o, Offset(pad + w + 10.dp.toPx(), o.y), Ink.copy(.6f), 1.5.dp.toPx())
    arrow(o, Offset(pad, pad - 10.dp.toPx()), Ink.copy(.6f), 1.5.dp.toPx())
    text(tm, "n", Offset(pad + w + 18.dp.toPx(), o.y), Ink.copy(.7f), 11)
    text(tm, "süre", Offset(pad + 16.dp.toPx(), pad - 14.dp.toPx()), Ink.copy(.7f), 11)
    val maxY = 64.0; val maxN = 16.0
    val fs = listOf<Triple<String, Color, (Double) -> Double>>(
        Triple("O(1)", Green, { 2.0 }), Triple("O(log n)", Color(0xFF8CE99A), { log2(it) * 2 }),
        Triple("O(n)", Yellow, { it }), Triple("O(n log n)", Color(0xFFFFA94D), { it * log2(it) / 2 }),
        Triple("O(n²)", Red, { it * it / 2 }), Triple("O(2ⁿ)", Color(0xFFDA77F2), { 2.0.pow(it) / 8 }))
    fs.forEach { (name, col, f) ->
        val path = Path(); var last = Offset.Zero; var first = true
        var n = 1.0
        while (n <= maxN) {
            val y = f(n); if (y > maxY) break
            val pt = Offset(o.x + (n / maxN * w).toFloat(), o.y - (y / maxY * h).toFloat())
            if (first) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y); first = false; last = pt; n += .25
        }
        drawPath(path, col, style = Stroke(2.5.dp.toPx()))
        text(tm, name, Offset(min(last.x + 30.dp.toPx(), size.width - 30.dp.toPx()), max(last.y, pad)), col, 11, true)
    }
}

private fun DrawScope.drawFlow(tm: TextMeasurer, v: Viz.Flow) {
    val n = v.steps.size
    if (v.vertical || n > 4) {
        val bh = 34.dp.toPx(); val step = 46.dp.toPx(); val w = size.width * .86f; val x = (size.width - w) / 2
        v.steps.forEachIndexed { i, s ->
            val y = i * step
            box(Offset(x, y), Size(w, bh), if (i in v.hi) Green.copy(.4f) else Soft)
            text(tm, s, Offset(size.width / 2, y + bh / 2), size = 12, bold = i in v.hi, maxW = w - 10.dp.toPx())
            if (i < n - 1) arrow(Offset(size.width / 2, y + bh), Offset(size.width / 2, y + step - 1), Yellow, 2.dp.toPx())
        }
    } else {
        val gap = 18.dp.toPx(); val bw = (size.width - gap * (n - 1)) / n; val bh = 62.dp.toPx(); val y = (size.height - bh) / 2
        v.steps.forEachIndexed { i, s ->
            val x = i * (bw + gap)
            box(Offset(x, y), Size(bw, bh), if (i in v.hi) Green.copy(.4f) else Soft)
            text(tm, s, Offset(x + bw / 2, y + bh / 2), size = 11, bold = i in v.hi, maxW = bw - 6.dp.toPx())
            if (i < n - 1) arrow(Offset(x + bw + 2, y + bh / 2), Offset(x + bw + gap - 2, y + bh / 2), Yellow)
        }
    }
}

private fun DrawScope.drawBars(tm: TextMeasurer, v: Viz.Bars) {
    val n = v.values.size; val mx = v.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val bw = size.width / n; val base = size.height - 16.dp.toPx(); val top = 16.dp.toPx()
    v.values.forEachIndexed { i, x ->
        val h = (base - top) * x / mx
        val col = when { i in v.hi -> Yellow; i in v.done -> Green; else -> Blue }
        drawRoundRect(col.copy(.85f), Offset(i * bw + bw * .15f, base - h), Size(bw * .7f, h), CornerRadius(3.dp.toPx()))
        text(tm, "$x", Offset(i * bw + bw / 2, base - h - 8.dp.toPx()), size = 11, bold = true)
        text(tm, "$i", Offset(i * bw + bw / 2, base + 8.dp.toPx()), Ink.copy(.5f), 10)
    }
    v.split?.let { s -> drawLine(Red, Offset(s * bw, top - 8.dp.toPx()), Offset(s * bw, base), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))) }
}

private fun DrawScope.drawLayers(tm: TextMeasurer, v: Viz.Layers) {
    val n = v.items.size
    val cols = listOf(Blue, Green, Yellow, Red, Color(0xFFDA77F2))
    if (v.nested) {
        for (i in 0 until n) {
            val f = 1f - i * (0.78f / n)
            val w = size.width * .96f * f; val h = size.height * .96f * f
            val tl = Offset((size.width - w) / 2, size.height - h - 2.dp.toPx())
            drawRoundRect(cols[i % cols.size].copy(.18f), tl, Size(w, h), CornerRadius(h / 2.2f))
            drawRoundRect(cols[i % cols.size], tl, Size(w, h), CornerRadius(h / 2.2f), style = Stroke(1.5.dp.toPx()))
            text(tm, v.items[i], Offset(size.width / 2, tl.y + 13.dp.toPx() + if (i == n - 1) h / 2 - 13.dp.toPx() else 0f), cols[i % cols.size], 12, true, w * .8f)
        }
    } else {
        val bh = size.height / n
        v.items.forEachIndexed { i, s ->
            val tl = Offset(size.width * .04f * i, i * bh + 2.dp.toPx()); val w = size.width - 2 * tl.x
            box(tl, Size(w, bh - 6.dp.toPx()), cols[i % cols.size].copy(.25f), cols[i % cols.size])
            text(tm, s, Offset(size.width / 2, tl.y + (bh - 6.dp.toPx()) / 2), size = 12, bold = true, maxW = w - 8.dp.toPx())
        }
    }
}

// ------------------------------------------------------------------ Akılda tut + çözümlü hesap
@Composable
fun MnemonicBox(text: String) {
    Column(Modifier.fillMaxWidth().background(Color(0x33DA77F2), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Text("🧠 Akılda tut", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFFE5B3FF))
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Çözümlü hesap sorusu: adımlar tek tek açılır, böylece öğrenci önce kendisi dener. */
@Composable
fun CalcBox(c: CalcEx, n: Int) {
    var shown by remember(c.q) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().background(Color(0x22FFD54F), RoundedCornerShape(10.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("🧮 Hesaplamalı sınav sorusu $n", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Yellow)
        Text(c.q, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
        c.steps.take(shown).forEachIndexed { i, s ->
            Row { Text("${i + 1}. ", fontWeight = FontWeight.Bold, color = Yellow, fontSize = 14.sp)
                Text(s, fontSize = 14.sp, lineHeight = 20.sp, fontFamily = if (s.contains('=') || s.contains('│')) androidx.compose.ui.text.font.FontFamily.Monospace else null) }
        }
        if (shown < c.steps.size) {
            Text(if (shown == 0) "✍️ Önce kâğıtta çöz, sonra adımları aç ▸" else "Sonraki adım ▸", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { shown++ }.padding(vertical = 4.dp))
        } else {
            Text("✅ Sonuç: ${c.result}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Green,
                modifier = Modifier.fillMaxWidth().background(Green.copy(.12f), RoundedCornerShape(8.dp)).padding(8.dp))
        }
    }
}
