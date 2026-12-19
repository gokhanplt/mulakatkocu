package com.gp.mulakat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

// ================================================================== HESAP

enum class Phase(val label: String, val desc: String) {
    Free("Serbest çalışma", "Sınav tarihi girilmedi; günlük hedef varsayılan tempoda."),
    Learn("Temel öğrenme", "Konuları sırayla oku, her gün yeni konu aç. Kartlarla ilk tekrarı yap."),
    Build("Pekiştirme", "Yeni konuları bitir, ağırlık tekrar ve testte. Hatalı konuları yeniden oku."),
    Drill("Deneme & hata kapama", "Yeni konu açma. Her gün deneme testi + hata tekrarı + sözlü prova."),
    Final("Son tekrar", "Sadece hatalar ve vurguladığın notlar. A4 çalışma notunu oku, yorulma."),
    Exam("Sınav günü", "Bugün yeni bir şey çalışma. Notlarına göz at, dinlen. Başarılar! 🍀"),
    Past("Sınav geçti", "Yeni bir tarih girerek planı yeniden başlatabilirsin."),
}

data class Tempo(val label: String, val color: Color)

data class DailyPlan(
    val daysLeft: Int?,
    val phase: Phase,
    val tempo: Tempo,
    /** Bugünkü toplam tekrar (kart + test + sözlü) hedefi. */
    val target: Int,
    /** Bugün açılması gereken yeni soru/konu sayısı. */
    val newTarget: Int,
    val doneToday: Int,
    val newToday: Int,
    val mistakes: List<Question>,
    /** Yanlışı tekrarlayan sorular: konu anlatımından yeniden okunmalı. */
    val reread: List<Question>,
    /** (konu, hakimiyet) en zayıftan güçlüye; sadece çalışılmış konular. */
    val weakCats: List<Pair<String, Float>>,
    val unseen: Int,
    val tasks: List<PlanTask>,
)

enum class TaskKind { Study, Mistakes, Cards, Quiz, Mock, Print }

data class PlanTask(val kind: TaskKind, val title: String, val detail: String, val done: Boolean)

private val DEFAULT_TARGET = 30

/**
 * Sınava kalan güne göre günlük tempoyu hesaplar.
 * Her sorunun "sağlam" (kutu 4) olması için kalan adım sayısı + bakım tekrarları,
 * son günler hafif tekrar için ayrılarak kalan günlere bölünür.
 */
fun buildPlan(qs: List<Question>, p: Progress, examDay: Long?, mul: Float = 1f): DailyPlan {
    val d = today()
    val daysLeft = examDay?.let { (it - d).toInt() }
    val phase = when {
        daysLeft == null -> Phase.Free
        daysLeft < 0 -> Phase.Past
        daysLeft == 0 -> Phase.Exam
        daysLeft <= 3 -> Phase.Final
        daysLeft <= 14 -> Phase.Drill
        daysLeft <= 45 -> Phase.Build
        else -> Phase.Learn
    }
    val remainingSteps = qs.sumOf { 4 - p.box(it.id) }
    val unseen = qs.count { p.seen(it.id) == 0 }
    val maintenance = qs.size * 0.3 // sağlam kartların unutulmaması için
    val baseTarget = when (phase) {
        Phase.Free, Phase.Past -> DEFAULT_TARGET
        Phase.Exam -> 0
        Phase.Final -> (p.weakest(qs, 999).count { p.box(it.id) <= 2 }).coerceIn(10, 40)
        else -> {
            val studyDays = (daysLeft!! - 3).coerceAtLeast(1) // son 3 gün hafif tekrar
            ceil((remainingSteps * 1.3 + maintenance) / studyDays).toInt().coerceIn(10, 150)
        }
    }
    // Kullanıcının seçtiği tempo çarpanı (Hafif ×0,6 … Çok yoğun ×1,6)
    val target = if (baseTarget == 0) 0 else (baseTarget * mul).toInt().coerceIn(5, 250)
    val baseNew = when (phase) {
        Phase.Learn, Phase.Build -> ceil(unseen / (daysLeft!! - 14).coerceAtLeast(1).toDouble()).toInt()
        Phase.Free -> minOf(unseen, 8)
        Phase.Drill -> if (unseen > 0) ceil(unseen / (daysLeft!! - 3).coerceAtLeast(1).toDouble()).toInt() else 0
        else -> 0
    }
    val newTarget = if (baseNew == 0) 0 else ceil(baseNew * mul).toInt().coerceAtLeast(1)
    val tempo = when {
        phase == Phase.Exam || (phase == Phase.Final && mul <= 1f) -> Tempo("🧘 Hafif", Color(0xFF8CC4FF))
        target <= 30 -> Tempo("🟢 Rahat", Color(0xFF4FD1A5))
        target <= 60 -> Tempo("🟡 Normal", Color(0xFFFFC857))
        target <= 100 -> Tempo("🟠 Yoğun", Color(0xFFFF9F43))
        else -> Tempo("🔴 Çok yoğun", Color(0xFFFF7A7A))
    }

    val mistakes = qs.filter { p.wrong(it.id) > 0 && p.box(it.id) <= 1 }
        .sortedWith(compareByDescending<Question> { p.wrong(it.id) }.thenByDescending { p.lastWrongDay(it.id) })
    val reread = mistakes.filter { p.wrong(it.id) >= 2 }.take(5)
    val weakCats = qs.groupBy { it.cat }
        .filter { (_, l) -> l.any { p.seen(it.id) > 0 } }
        .map { (c, l) -> c to p.mastery(l) }.sortedBy { it.second }

    val done = p.dayCount(d); val newDone = p.dayNew(d)
    val tasks = buildList {
        if (newTarget > 0) add(PlanTask(TaskKind.Study, "Yeni konu: $newTarget soru/konu",
            "Konu anlatımından oku, sonra kartla ilk tekrarı yap · bugün $newDone açıldı", newDone >= newTarget))
        if (reread.isNotEmpty()) add(PlanTask(TaskKind.Study, "Konu tekrarı: ${reread.size} konu",
            "Birden çok kez yanlış yaptığın konuları baştan oku: " + reread.take(3).joinToString(", ") { it.title ?: it.cat }, false))
        if (mistakes.isNotEmpty()) add(PlanTask(TaskKind.Mistakes, "Hata tekrarı: ${minOf(mistakes.size, 15)} soru",
            "Yanlış yaptığın sorular kutu 2'ye çıkana kadar burada kalır", false))
        if (target > 0) add(PlanTask(TaskKind.Cards, "Günlük tekrar: $done / $target",
            "Kart, test ve sözlüde verdiğin her cevap sayılır", done >= target))
        if (phase == Phase.Drill || phase == Phase.Build) add(PlanTask(TaskKind.Quiz, "Deneme testi (20 soru)",
            "Sınav temposunda çöz, yanlışların otomatik hata listesine girer", false))
        if (phase == Phase.Drill || LocalDate.now().dayOfWeek.value == 7) add(PlanTask(TaskKind.Mock, "Sözlü prova (5 soru)",
            "Jüriye anlatır gibi: tanım → özellik → örnek → karmaşıklık", false))
        if (phase == Phase.Final || phase == Phase.Exam) add(PlanTask(TaskKind.Print, "A4 çalışma notunu oku",
            "Vurguladığın cümleler ve kendi notların", false))
    }
    return DailyPlan(daysLeft, phase, tempo, target, newTarget, done, newDone, mistakes, reread, weakCats, unseen, tasks)
}

/** Asistanın (koçun) duruma göre söyleyeceği kısa yönlendirme. */
fun coachMessage(plan: DailyPlan, p: Progress): String {
    val sb = StringBuilder()
    when (val dl = plan.daysLeft) {
        null -> sb.append("Sınav tarihini girersen temponu otomatik ayarlarım. ")
        else -> if (dl > 0) sb.append("Sınava $dl gün var · ${plan.phase.label} aşamasındasın, tempo ${plan.tempo.label}. ")
    }
    sb.append(plan.phase.desc).append(' ')
    val left = plan.target - plan.doneToday
    when {
        plan.phase == Phase.Exam -> {}
        left > 0 && plan.doneToday == 0 -> sb.append("Bugün henüz başlamadın; hedef ${plan.target} tekrar. ")
        left > 0 -> sb.append("Bugünkü hedefe $left tekrar kaldı. ")
        else -> sb.append("Bugünkü hedefi tamamladın 👏 İstersen hata tekrarıyla bitir. ")
    }
    if (plan.reread.isNotEmpty()) sb.append("\"${plan.reread.first().title ?: plan.reread.first().q}\" konusunda tekrar tekrar yanılıyorsun, önce konuyu yeniden oku. ")
    else if (plan.mistakes.isNotEmpty()) sb.append("${plan.mistakes.size} hatalı soru seni bekliyor. ")
    plan.weakCats.firstOrNull()?.takeIf { it.second < .5f }?.let { sb.append("En zayıf alanın: ${it.first} (%${(it.second * 100).toInt()}). ") }
    val s = p.streak()
    if (s >= 2) sb.append("$s gündür aralıksız çalışıyorsun 🔥")
    return sb.toString().trim()
}

/** Asistan ekranındaki plan/gelişim soruları. Eşleşmezse null (normal aramaya geçilir). */
fun coachAnswer(text: String, qs: List<Question>, p: Progress, plan: DailyPlan): Pair<String, List<Question>>? {
    val t = Text.normalize(text)
    fun has(vararg w: String) = w.any { t.contains(it) }
    return when {
        has("hata", "yanlis", "yanildi") -> if (plan.mistakes.isEmpty()) "Şu an hata listen boş. Test çöz, yanlışların buraya düşer." to emptyList()
            else ("${plan.mistakes.size} hatalı sorun var. En çok yanıldıkların aşağıda; birine dokunursan açıklamasını getiririm. " +
                (if (plan.reread.isNotEmpty()) "2+ kez yanlış yaptıklarını Konular sekmesinden baştan okumanı öneririm." else "")) to plan.mistakes.take(6)
        has("zayif", "eksik", "hangi konu") -> if (plan.weakCats.isEmpty()) "Henüz yeterli veri yok; birkaç kart/test çöz, zayıf konularını çıkarayım." to emptyList()
            else ("Konu hakimiyetin (zayıftan güçlüye):\n" + plan.weakCats.take(6).joinToString("\n") { "• ${it.first}: %${(it.second * 100).toInt()}" } +
                "\n\nEn zayıf konudan başla: önce konu anlatımı, sonra kart.") to
                p.weakest(qs.filter { it.cat == plan.weakCats.first().first }, 4)
        has("gelisim", "ilerleme", "istatistik", "nasil gidiyor", "durum") -> {
            val d = today()
            val week = (0..6).sumOf { p.dayCount(d - it) }; val ok = (0..6).sumOf { p.dayOk(d - it) }
            val m0 = (7 downTo 1).map { p.dayMastery(d - it) }.firstOrNull { it >= 0 }
            val m = p.mastery(qs)
            ("Son 7 günde $week tekrar, doğruluk %${if (week > 0) ok * 100 / week else 0}. Hakimiyet şu an %${(m * 100).toInt()}" +
                (m0?.let { " (bir hafta önce %${(it * 100).toInt()})" } ?: "") + ". Seri: ${p.streak()} gün. Ayrıntılı grafik Plan sekmesinde.") to emptyList()
        }
        has("plan", "bugun", "ne calis", "program", "takvim", "kac gun", "tempo", "sinav ne zaman", "hedef") ->
            (coachMessage(plan, p) + "\n\nBugünün görevleri:\n" + plan.tasks.joinToString("\n") { (if (it.done) "✅ " else "▫️ ") + it.title }) to emptyList()
        else -> null
    }
}

// ================================================================== ARAYÜZ

private val dateFmt = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", Locale("tr"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamDateDialog(current: Long?, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (current ?: (today() + 60)) * 86_400_000L,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / 86_400_000L >= today()
        })
    DatePickerDialog(onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = {
            state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()) }
            onDismiss()
        }) { Text("Kaydet") } },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onPick(null); onDismiss() }) { Text("Tarihi kaldır", color = Color(0xFFFF8080)) }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }) { DatePicker(state, title = { Text("Sınav tarihi", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
}

val TEMPO_CHOICES = listOf(0.6f to "🐢 Hafif", 0.8f to "🙂 Rahat", 1f to "⚖️ Önerilen", 1.3f to "🔥 Yoğun", 1.6f to "🚀 Çok yoğun")

@Composable
fun PlanCard(plan: DailyPlan, examDay: Long?, academic: Boolean, onSetDate: () -> Unit, onTask: (PlanTask) -> Unit,
             tempoMul: Float = 1f, onTempo: (Float) -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("📅 Çalışma takvimi", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text(examDay?.let { (if (academic) "Sınav: " else "Mülakat: ") + LocalDate.ofEpochDay(it).format(dateFmt) }
                        ?: "Tarih girilmedi", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
                }
                if (plan.daysLeft != null && plan.daysLeft >= 0) Column(horizontalAlignment = Alignment.End) {
                    Text("${plan.daysLeft}", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = plan.tempo.color)
                    Text("gün kaldı", fontSize = 12.sp)
                }
            }
            if (examDay == null) Button(onClick = onSetDate, Modifier.fillMaxWidth()) {
                Text(if (academic) "Sınav tarihini belirle" else "Mülakat tarihini belirle")
            } else TextButton(onClick = onSetDate, contentPadding = PaddingValues(0.dp)) { Text("Tarihi değiştir") }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip({}, { Text(plan.phase.label) })
                AssistChip({}, { Text("Tempo: ${plan.tempo.label}", color = plan.tempo.color) })
                if (plan.target > 0) AssistChip({}, { Text("Günde ${plan.target} tekrar") })
                if (plan.newTarget > 0) AssistChip({}, { Text("Günde ${plan.newTarget} yeni") })
            }
            Text(plan.phase.desc, fontSize = 13.sp, lineHeight = 18.sp)
            Text("Çalışma temposu", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TEMPO_CHOICES.forEach { (m, label) ->
                    FilterChip(tempoMul == m, { onTempo(m) }, { Text(label) })
                }
            }
            Text(if (tempoMul == 1f) "Hedefler sınav tarihine göre otomatik hesaplanıyor."
                else "Önerilen hedefin ×${"%.1f".format(tempoMul)} katı uygulanıyor.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            if (plan.target > 0) {
                val f = (plan.doneToday / plan.target.toFloat()).coerceIn(0f, 1f)
                Text("Bugün: ${plan.doneToday} / ${plan.target}", fontWeight = FontWeight.Medium)
                LinearProgressIndicator(progress = { f }, Modifier.fillMaxWidth().height(8.dp), color = masteryColor(f))
            }
            if (plan.unseen > 0) Text("Henüz açılmamış ${plan.unseen} soru var.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))

            Text("Bugünün görevleri", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            plan.tasks.forEach { t ->
                Row(Modifier.fillMaxWidth().clip12().background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onTask(t) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (t.done) "✅" else "▫️", fontSize = 18.sp, modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(t.detail, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                    }
                    Text("›", fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
fun CoachCard(text: String, onAsk: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .14f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🤖 Koçun diyor ki", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Text(text, fontSize = 14.sp, lineHeight = 20.sp)
            TextButton(onClick = onAsk, contentPadding = PaddingValues(0.dp)) { Text("Asistana sor ›") }
        }
    }
}

/** Hatalı sorular ve tekrar okunacak konular. */
@Composable
fun MistakesCard(plan: DailyPlan, p: Progress, onReread: (Question) -> Unit, onDrill: () -> Unit) {
    if (plan.mistakes.isEmpty()) return
    Card(colors = CardDefaults.cardColors(containerColor = Color(0x22FF7A7A))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("❗ Hatalarından konu tekrarı", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text("Yanlış yaptığın konular. Dokun → konu anlatımı açılır; okuduktan sonra hata tekrarına geç.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
            plan.mistakes.take(6).forEach { q ->
                Row(Modifier.fillMaxWidth().clip12().background(MaterialTheme.colorScheme.surface)
                    .clickable { onReread(q) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(q.title ?: q.q, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                        Text(q.cat, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f))
                    }
                    Text("✗${p.wrong(q.id)}", color = Color(0xFFFF7A7A), fontWeight = FontWeight.Bold)
                }
            }
            Button(onClick = onDrill, Modifier.fillMaxWidth()) { Text("Hata tekrarını başlat (${plan.mistakes.size})") }
        }
    }
}

/** Son 14 günün tekrar sayısı (çubuk), doğruluk ve hakimiyet eğilimi. */
@Composable
fun ProgressHistory(p: Progress, currentMastery: Float) {
    val d = today()
    val days = (13 downTo 0).map { d - it }
    val counts = days.map { p.dayCount(it) }
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    val week = (0..6).sumOf { p.dayCount(d - it) }
    val weekOk = (0..6).sumOf { p.dayOk(d - it) }
    val prevWeek = (7..13).sumOf { p.dayCount(d - it) }
    val m7 = (7 downTo 1).map { p.dayMastery(d - it) }.firstOrNull { it >= 0 }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("📈 Günlük gelişim", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Seri", "${p.streak()} gün", Modifier.weight(1f))
                Stat("7 gün", "$week tekrar", Modifier.weight(1f))
                Stat("Doğruluk", if (week > 0) "%${weekOk * 100 / week}" else "–", Modifier.weight(1f))
            }
            // Çubuk grafik: tekrar sayısı, renk = o günün doğruluğu
            Row(Modifier.fillMaxWidth().height(110.dp), verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                days.forEachIndexed { i, day ->
                    val n = counts[i]; val acc = if (n > 0) p.dayOk(day) / n.toFloat() else 0f
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        if (n > 0) Text("$n", fontSize = 9.sp, maxLines = 1)
                        Box(Modifier.fillMaxWidth().fillMaxHeight((n / max.toFloat()).coerceAtLeast(.02f) * .8f)
                            .background(if (n == 0) Color(0x33FFFFFF) else masteryColor(acc), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                        Text(LocalDate.ofEpochDay(day).dayOfMonth.toString(), fontSize = 9.sp,
                            fontWeight = if (day == d) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Text("Çubuk yüksekliği = tekrar sayısı · renk = o günkü doğruluk", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .5f))
            val trend = buildString {
                append("Hakimiyet: %${(currentMastery * 100).toInt()}")
                m7?.let { val diff = ((currentMastery - it) * 100).toInt(); append(" (7 gün önce %${(it * 100).toInt()}, ${if (diff >= 0) "+" else ""}$diff)") }
                if (prevWeek > 0) append(" · Tekrar sayısı geçen haftaya göre ${if (week >= prevWeek) "▲" else "▼"} %${kotlin.math.abs(week - prevWeek) * 100 / prevWeek}")
            }
            Text(trend, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
    }
}
