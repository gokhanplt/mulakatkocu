package com.gp.mulakat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Konu anlatımı ekranındaki dersler (kategori adı → kısa ad). */
val STUDY_SUBJECTS = listOf(
    "Algoritmalar" to "🧮 Algoritma",
    "Veri Yapıları" to "🌲 Veri Yapıları",
    "Veritabanı & SQL" to "🗄 Veritabanı",
    "Arka-Yüz Yazılım" to "⚙️ Arka-Yüz",
    "Kişisel Mülakat" to "🎤 Kişisel",
)

/** Bir dersin konuları: önce akademik (müfredat sırası), sonra ortak/pratik sorular. */
fun studyTopics(qs: List<Question>, cat: String) =
    qs.filter { it.cat == cat }.sortedBy { if (it.track == TRACK_AKD) 0 else 1 }

enum class Pen(val label: String) { Read("👁 Oku"), Mark("🖍 Vurgula"), Strike("✏️ Üstünü çiz"), Erase("🧽 Sil") }

private val MarkStyle = SpanStyle(background = Color(0x66FFD54F), color = Color(0xFFFFF3C4), fontWeight = FontWeight.SemiBold)
private val StrikeStyle = SpanStyle(color = Color(0x80FFFFFF), textDecoration = TextDecoration.LineThrough)

/** Cümle cümle işaretlenebilen paragraf. parts: (anahtar, cümle). */
@Composable
fun PenText(parts: List<Pair<String, String>>, marks: Set<String>, strikes: Set<String>, active: Boolean,
            fontSize: TextUnit, lineHeight: TextUnit, onTap: (String) -> Unit) {
    val ranges = mutableListOf<Pair<IntRange, String>>()
    val text = buildAnnotatedString {
        parts.forEachIndexed { i, (key, sn) ->
            val start = length
            when (key) {
                in strikes -> withStyle(StrikeStyle) { append(sn) }
                in marks -> withStyle(MarkStyle) { append(sn) }
                else -> append(sn)
            }
            ranges += (start until length) to key
            if (i < parts.lastIndex) append(" ")
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(text, fontSize = fontSize, lineHeight = lineHeight, onTextLayout = { layout = it },
        modifier = if (!active) Modifier else Modifier.pointerInput(parts, marks, strikes) {
            detectTapGestures { pos ->
                val off = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                ranges.firstOrNull { off in it.first }?.let { onTap(it.second) }
            }
        })
}

@Composable
fun StudyScreen(qs: List<Question>, focusId: String? = null) {
    val ctx = LocalContext.current
    val notes = remember { Notes(ctx) }
    val subjects = STUDY_SUBJECTS.filter { (c, _) -> qs.any { it.cat == c } }
    val focus = qs.firstOrNull { it.id == focusId }
    var subject by rememberSaveable(focusId) { mutableStateOf(focus?.cat ?: subjects.firstOrNull()?.first) }
    var openId by rememberSaveable(focusId) { mutableStateOf(focus?.id) }
    var showPrint by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    if (subject == null) { Text("Bu modda konu anlatımı yok.", Modifier.padding(16.dp)); return }
    val topics = studyTopics(qs, subject!!)

    openId?.let { id ->
        val i = topics.indexOfFirst { it.id == id }
        if (i >= 0) {
            BackHandler { openId = null; refresh++ }
            TopicReader(topics[i], i + 1, topics.size, notes,
                onBack = { openId = null; refresh++ },
                onPrev = topics.getOrNull(i - 1)?.let { p -> { openId = p.id } },
                onNext = topics.getOrNull(i + 1)?.let { n -> { openId = n.id } })
            return
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Konu anlatımı", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Konuyu oku; önemli cümleleri vurgula, bildiklerinin üstünü çiz, kendi notunu ekle. Sonunda bunlardan A4 çalışma notu çıkar.",
            fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            subjects.forEach { (c, label) -> FilterChip(subject == c, { subject = c }, { Text(label) }) }
        }
        Button(onClick = { showPrint = true }, Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Default.Print, null); Text("  A4 çalışma notu oluştur")
        }
        key(refresh) {
            var lastAkd: Boolean? = null
            topics.forEachIndexed { i, q ->
                val akd = q.track == TRACK_AKD
                if (akd != lastAkd) {
                    lastAkd = akd
                    Text(if (akd) "Ders konuları" else "Mülakat / pratik sorular", fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 6.dp))
                }
                val m = notes.marks(q.id).size; val n = notes.note(q.id).isNotBlank()
                Row(Modifier.fillMaxWidth().clip12().background(MaterialTheme.colorScheme.surface)
                    .clickable { openId = q.id }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f)) {
                        Text(q.title ?: q.q, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                        Text(q.q, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f))
                    }
                    if (m > 0) Text(" 🖍$m", fontSize = 12.sp)
                    if (n) Text(" 📝", fontSize = 12.sp)
                }
            }
        }
    }
    if (showPrint) PrintDialog(qs, subject!!, notes) { showPrint = false }
}

@Composable
fun TopicReader(q: Question, no: Int, total: Int, notes: Notes, onBack: () -> Unit, onPrev: (() -> Unit)?, onNext: (() -> Unit)?) {
    var marks by remember(q.id) { mutableStateOf(notes.marks(q.id)) }
    var strikes by remember(q.id) { mutableStateOf(notes.strikes(q.id)) }
    var note by remember(q.id) { mutableStateOf(notes.note(q.id)) }
    var pen by remember { mutableStateOf(Pen.Read) }
    val paras = remember(q.id) { q.a.split("\n\n").map(::sentences) }

    val tap: (String) -> Unit = { k ->
        when (pen) {
            Pen.Mark -> { marks = if (k in marks) marks - k else marks + k; strikes = strikes - k }
            Pen.Strike -> { strikes = if (k in strikes) strikes - k else strikes + k; marks = marks - k }
            Pen.Erase -> { marks = marks - k; strikes = strikes - k }
            Pen.Read -> {}
        }
        notes.setMarks(q.id, marks); notes.setStrikes(q.id, strikes)
    }
    val active = pen != Pen.Read

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Geri") }
            Text("${q.cat} · $no/$total", fontSize = 13.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { onPrev?.invoke() }, enabled = onPrev != null) { Icon(Icons.Default.ChevronLeft, "Önceki") }
            IconButton(onClick = { onNext?.invoke() }, enabled = onNext != null) { Icon(Icons.Default.ChevronRight, "Sonraki") }
        }
        // Kalem seçimi: ekranın üstünde sabit
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pen.entries.forEach { p -> FilterChip(pen == p, { pen = p }, { Text(p.label, fontSize = 13.sp) }) }
        }
        if (active) Text(when (pen) {
            Pen.Mark -> "Önemli cümleye dokun: vurgulanır ve çalışma notuna girer."
            Pen.Strike -> "Bildiğin ya da gereksiz cümleye dokun: üstü çizilir, çalışma notuna girmez."
            else -> "İşareti kaldırmak için cümleye dokun."
        }, fontSize = 12.sp, color = Color(0xFFFFD54F), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(q.title ?: q.q, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = .15f), RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("❓ Sınav sorusu", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(q.q, fontSize = 15.sp, lineHeight = 21.sp)
            }
            q.mn?.let { MnemonicBox(it) }
            val vizzes = TOPIC_VIZ[q.id].orEmpty()
            paras.forEachIndexed { pi, ss ->
                PenText(ss.mapIndexed { si, s -> "a$pi.$si" to s }, marks, strikes, active, 16.sp, 24.sp, tap)
                // Görseller metnin arasına dağıtılır: ilk paragraftan sonra 1., ortada 2., …
                vizzes.forEachIndexed { vi, v -> if (vizSlot(vi, vizzes.size, paras.size) == pi) VizBox(v) }
            }
            if (q.points.isNotEmpty()) {
                Text("Anahtar noktalar", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                q.points.forEachIndexed { i, p -> PenText(listOf("p$i" to "• $p"), marks, strikes, active, 14.sp, 20.sp, tap) }
            }
            q.code?.let { CodeBox(it) }
            q.life?.let { LifeBox(it) }
            q.calc.forEachIndexed { i, c -> CalcBox(c, i + 1) }
            q.note?.let {
                Text("⚠️ $it", fontSize = 13.sp, color = Color(0xFFFFC857),
                    modifier = Modifier.background(Color(0x33FFC857), RoundedCornerShape(8.dp)).padding(8.dp))
            }

            Text("📝 Kendi notum", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            OutlinedTextField(note, { note = it; notes.setNote(q.id, it) }, Modifier.fillMaxWidth(), minLines = 3,
                placeholder = { Text("Kendi cümlelerinle özetle, formül, ipucu…") })

            if (q.mcq.isNotEmpty()) {
                Text("Kendini sına", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                q.mcq.forEachIndexed { i, m ->
                    var open by remember(q.id, i) { mutableStateOf(false) }
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .clickable { open = !open }.padding(10.dp)) {
                        Text("${i + 1}. ${if (m.calc) "🧮 " else ""}${m.q}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        if (open) {
                            Text("✅ ${m.options.first()}", fontSize = 14.sp, color = Color(0xFF4FD1A5), modifier = Modifier.padding(top = 4.dp))
                            if (m.explain.isNotBlank()) Text(m.explain, fontSize = 13.sp, lineHeight = 18.sp)
                        } else Text("Cevap için dokun", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .5f))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { onPrev?.invoke() }, enabled = onPrev != null, modifier = Modifier.weight(1f)) { Text("← Önceki konu") }
                Button(onClick = { onNext?.invoke() }, enabled = onNext != null, modifier = Modifier.weight(1f)) { Text("Sonraki konu →") }
            }
        }
    }
}

@Composable
fun PrintDialog(qs: List<Question>, current: String, notes: Notes, close: () -> Unit) {
    val ctx = LocalContext.current
    var chosen by remember { mutableStateOf(setOf(current)) }
    var withPoints by remember { mutableStateOf(true) }
    AlertDialog(onDismissRequest = close,
        title = { Text("A4 çalışma notu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Vurguladığın cümleler ve kendi notların kompakt, iki sütunlu A4 sayfaya dizilir. Üstünü çizdiklerin dahil edilmez.", fontSize = 13.sp)
                STUDY_SUBJECTS.filter { (c, _) -> qs.any { it.cat == c } }.forEach { (c, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(c in chosen, { chosen = if (it) chosen + c else chosen - c }); Text(label)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(withPoints, { withPoints = it })
                    Text("  İşaretlemediğim konularda anahtar noktaları ekle", fontSize = 13.sp)
                }
                Text("Yazdırma ekranında \"PDF olarak kaydet\" ya da yazıcını seç.", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            }
        },
        confirmButton = {
            Button(enabled = chosen.isNotEmpty(), onClick = {
                val subj = STUDY_SUBJECTS.filter { it.first in chosen }
                printHtml(ctx, buildStudySheet(qs, subj, notes, withPoints), "Calisma-notu")
                close()
            }) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Vazgeç") } })
}

/** vi'inci görselin hangi paragraftan sonra gösterileceği (görseller metne eşit aralıkla dağılır). */
private fun vizSlot(vi: Int, nViz: Int, nPara: Int): Int =
    if (nPara <= 1) 0 else minOf(nPara - 1, (vi * nPara) / nViz.coerceAtLeast(1))
