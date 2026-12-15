package com.gp.mulakat

import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Tamamen çevrimdışı arama ve değerlendirme. Yapay zekâ ya da internet kullanmaz;
 * soru bankasındaki metinler üzerinde BM25 benzeri puanlama yapar.
 */
object Text {
    private val trLocale = Locale("tr", "TR")
    private val fold = mapOf('ç' to 'c', 'ğ' to 'g', 'ı' to 'i', 'ö' to 'o', 'ş' to 's', 'ü' to 'u', 'â' to 'a', 'î' to 'i', 'û' to 'u')

    private val stop = setOf(
        "ve", "veya", "ile", "bir", "bu", "su", "o", "da", "de", "ki", "mi", "mu", "ne", "nedir", "neden", "nasil",
        "icin", "gibi", "daha", "en", "cok", "az", "her", "hangi", "ya", "yani", "ise", "ama", "fakat", "sadece",
        "olarak", "olan", "olur", "oldugu", "var", "yok", "degil", "kadar", "sonra", "once", "anlat", "acikla",
        "farki", "fark", "arasindaki", "arasinda", "ornek", "ornekle", "ver", "bana", "beni", "sen", "ben", "biz",
        "the", "a", "an", "of", "to", "in", "is", "and", "or", "what", "how", "why", "with", "for", "on",
        "zaman", "kullanilir", "nelerdir", "tr", "turkce", "lazim", "istiyorum", "soyle", "bunu", "buna", "onu",
        "ile", "eder", "edilir", "yapar", "yapilir", "olarak", "uzerinde", "icinde", "tum", "bazi",
    )

    /** Küçük harf + Türkçe karakter katlama + noktalama temizliği. */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s.lowercase(trLocale)) {
            val f = fold[c] ?: c
            sb.append(if (f.isLetterOrDigit() || f == '#' || f == '+') f else ' ')
        }
        return sb.toString()
    }

    /** Basit kök: Türkçe eklemeli olduğu için uzun kelimelerin ilk 6 harfini al. */
    fun stem(w: String): String = if (w.length > 6) w.take(6) else w

    fun tokens(s: String): List<String> =
        normalize(s).split(' ').filter { it.isNotBlank() && it !in stop && (it.length > 1 || it[0].isDigit()) }.map(::stem)

    /** Türkçe/İngilizce okunuştan bağımsız ünsüz iskeleti: deadlock, dedlok -> "dlk". */
    fun skeleton(w: String): String {
        var x = w.replace("ph", "f").replace("th", "t").replace("sh", "s").replace("ch", "c").replace("ck", "k")
            .replace("x", "ks").replace("qu", "kv")
        val sb = StringBuilder()
        for (c in x) {
            val m = when (c) { 'c', 'q' -> 'k'; 'w' -> 'v'; 'z' -> 's'; 'j' -> 'c'; 'y', 'h' -> null; else -> c }
            if (m == null || m in "aeiou" || !m.isLetter()) continue
            if (sb.isEmpty() || sb.last() != m) sb.append(m)
        }
        return sb.toString()
    }

    /** a, b'nin önekiyse ya da tersi (en az 4 harf) eşleşme sayılır. */
    fun fuzzyEq(a: String, b: String): Boolean =
        a == b || (minOf(a.length, b.length) >= 4 && (a.startsWith(b) || b.startsWith(a)))
}

data class Hit(val q: Question, val score: Double)

class SearchEngine(private val qs: List<Question>) {
    private class Doc(val q: Question, val tf: Map<String, Double>, val len: Double, val phrases: List<String>)

    private val docs: List<Doc>
    private val idf: Map<String, Double>
    private val avgLen: Double

    init {
        docs = qs.map { q ->
            val tf = HashMap<String, Double>()
            fun add(text: String, w: Double) = Text.tokens(text).forEach { tf[it] = (tf[it] ?: 0.0) + w }
            add(q.q, 3.0)
            q.kw.forEach { add(it, 3.0) }
            q.points.forEach { add(it, 1.5) }
            add(q.cat, 1.0)
            add(q.a, 1.0)
            q.followUp?.let { add(it, 0.8) }
            q.followAnswer?.let { add(it, 0.5) }
            q.code?.let { add(it, 0.3) }
            Doc(q, tf, tf.values.sum(), (q.kw + q.q).map { Text.normalize(it).trim().replace(Regex("\\s+"), " ") })
        }
        avgLen = docs.map { it.len }.average().coerceAtLeast(1.0)
        val df = HashMap<String, Int>()
        docs.forEach { d -> d.tf.keys.forEach { df[it] = (df[it] ?: 0) + 1 } }
        val n = docs.size.toDouble()
        idf = df.mapValues { (_, f) -> ln(1 + (n - f + 0.5) / (f + 0.5)) }
    }

    private fun termWeight(d: Doc, t: String): Double {
        d.tf[t]?.let { return it }
        // önek eşleşmesi: "polimorfizm" ~ "polimo" gibi
        var best = 0.0
        if (t.length >= 4) for ((k, v) in d.tf) if (Text.fuzzyEq(k, t)) best = maxOf(best, v * 0.7)
        return best
    }

    /**
     * Ses tanıma İngilizce terimleri Türkçe okunuşla yazabiliyor ("dedlok", "tred", "singılton").
     * Kelimelerin ünsüz iskeletini (deadlock ve dedlok -> "dlk") karşılaştırıp bankadaki terime çevirir.
     */
    /** Ses tanımaya ipucu olarak verilen İngilizce/teknik terimler. */
    val terms: List<String> = qs.flatMap { it.kw }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private val vocab: Set<String> = qs.flatMap { q -> (q.kw + q.q + q.points + q.cat).flatMap { Text.normalize(it).split(' ') } }
        .filter { it.length >= 3 }.toSet()
    private val phon: Map<String, String> = HashMap<String, String>().also { m ->
        qs.flatMap { q -> (q.kw + q.q + q.cat).flatMap { Text.normalize(it).split(' ') } }
            .filter { it.length >= 4 }.forEach { w -> val k = Text.skeleton(w); if (k.length >= 3) m.putIfAbsent(k, w) }
    }

    fun fixSpoken(text: String): String = text.split(Regex("\\s+")).joinToString(" ") { raw ->
        val w = Text.normalize(raw).trim()
        if (w.length < 4 || w.contains(' ') || w in vocab) raw
        else phon[Text.skeleton(w)]?.takeIf { Text.skeleton(w).length >= 3 } ?: raw
    }

    /** Ses tanımanın alternatifleri arasından (TR/EN) bankayla en iyi eşleşeni seçer. */
    fun bestSpoken(alts: List<String>): String =
        alts.map { fixSpoken(it) }.maxByOrNull { a -> search(a, 1).firstOrNull()?.score ?: 0.0 } ?: alts.first()

    fun search(rawQuery: String, limit: Int = 5): List<Hit> {
        val query = fixSpoken(rawQuery)
        val qt = Text.tokens(query).distinct()
        if (qt.isEmpty()) return emptyList()
        val nq = " " + Text.normalize(query).replace(Regex("\\s+"), " ") + " "
        val k1 = 1.4; val b = 0.6
        return docs.map { d ->
            var s = 0.0
            var matched = 0
            for (t in qt) {
                val tf = termWeight(d, t)
                if (tf <= 0) continue
                matched++
                val i = idf[t] ?: idf.entries.filter { Text.fuzzyEq(it.key, t) }.maxOfOrNull { it.value } ?: 1.0
                s += i * tf * (k1 + 1) / (tf + k1 * (1 - b + b * d.len / avgLen))
            }
            // Anahtar ifade aynen geçiyorsa (ör. "dependency injection") büyük bonus
            d.phrases.forEach { p -> if (p.length >= 3 && nq.contains(" $p ")) s += 4.0 + p.count { it == ' ' } * 2 }
            // Sorgu kelimelerinin çoğunu kapsayan dokümanı öne al
            s *= 0.5 + 0.5 * matched / qt.size
            Hit(d.q, s)
        }.filter { it.score > 0.5 }.sortedByDescending { it.score }.take(limit)
    }
}

/** Sözlü cevabı anahtar noktalara göre puanlayan çevrimdışı değerlendirici. */
data class Evaluation(
    val score: Int,
    val feedback: String,
    val covered: List<String>,
    val missing: List<String>,
    val ideal: String,
)

object Evaluator {
    private fun covers(answerTokens: List<String>, target: String): Boolean {
        val tt = Text.tokens(target).distinct()
        if (tt.isEmpty()) return false
        val hit = tt.count { t -> answerTokens.any { Text.fuzzyEq(it, t) } }
        val need = when { tt.size <= 2 -> 1; tt.size <= 4 -> 2; else -> (tt.size * 0.4).roundToInt() }
        return hit >= need
    }

    /** Takip sorusunun cevabını cümlelere bölüp kontrol noktası olarak kullanır. */
    fun sentencePoints(text: String): List<String> =
        text.split(Regex("(?<=[.;!?])\\s+")).map { it.trim() }.filter { it.length > 15 }.take(6)

    fun evaluate(answer: String, points: List<String>, kw: List<String>, ideal: String): Evaluation {
        val at = Text.tokens(answer)
        if (at.size < 3 || Text.normalize(answer).trim() in setOf("bilmiyorum", "fikrim yok", "gec")) {
            return Evaluation(0, "Cevap verilmedi. Aşağıdaki ideal cevabı ve anahtar noktaları sesli tekrar et.",
                emptyList(), points, ideal)
        }
        val covered = points.filter { covers(at, it) }
        val missing = points - covered.toSet()
        val kwHits = kw.count { covers(at, it) }
        val kwRatio = if (kw.isEmpty()) 0.0 else kwHits.toDouble() / minOf(kw.size, 6)
        val ptRatio = if (points.isEmpty()) kwRatio else covered.size.toDouble() / points.size
        val lengthBonus = when { at.size >= 40 -> 1.0; at.size >= 20 -> 0.6; at.size >= 10 -> 0.3; else -> 0.0 }
        val raw = 10 * (0.65 * ptRatio + 0.25 * kwRatio.coerceAtMost(1.0) + 0.1 * lengthBonus)
        val score = raw.roundToInt().coerceIn(0, 10)
        val fb = when {
            score >= 8 -> "Çok iyi! Anahtar noktaların ${covered.size}/${points.size} tanesini söyledin. Mülakatta da bu netlikte anlat."
            score >= 5 -> "Fena değil, ${covered.size}/${points.size} anahtar noktaya değindin. Eksik kalanları da cümleye katarsan cevap tamamlanır."
            else -> "Cevap yüzeysel kaldı (${covered.size}/${points.size} nokta). Önce tanımı söyle, sonra neden/nasıl kullanıldığını ve bir örnek ver."
        }
        return Evaluation(score, fb, covered, missing, ideal)
    }
}
