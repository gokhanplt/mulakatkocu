package com.gp.mulakat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Çoktan seçmeli soru. JSON'da ilk şık her zaman doğrudur; ekranda karıştırılır. */
data class Mcq(val q: String, val options: List<String>, val explain: String, val calc: Boolean = false)

/** Çözümlü hesap sorusu: soru, adımlar, sonuç. */
data class CalcEx(val q: String, val steps: List<String>, val result: String)

data class Question(
    val id: String,
    val cat: String,
    val prio: Int,
    val q: String,
    val a: String,
    val points: List<String>,
    val code: String?,
    val note: String?,
    val kw: List<String>,
    val followUp: String?,
    val followAnswer: String?,
    /** Gerçek hayattan benzetme: konuyu akılda kalıcı kılar. */
    val life: String?,
    val mcq: List<Mcq>,
    /** Animasyonlu anlatım sahneleri (opsiyonel). */
    val story: List<StoryScene> = emptyList(),
    /** junior | mid | senior */
    val level: String = "mid",
    /** ozel | akademik | ortak (iki modda da görünür) */
    val track: String = "ozel",
    /** Konu anlatımı ekranındaki kısa konu başlığı. */
    val title: String? = null,
    /** Akılda kalıcı kısa kodlama / benzetme. */
    val mn: String? = null,
    /** Adım adım çözümlü hesap soruları. */
    val calc: List<CalcEx> = emptyList(),
)

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }

private fun parseQuestion(o: JSONObject, defaultTrack: String): Question {
    val mcqArr = o.optJSONArray("mcq") ?: JSONArray()
    return Question(
        id = o.getString("id"),
        cat = o.getString("cat"),
        prio = o.optInt("prio", 2),
        q = o.getString("q"),
        a = o.getString("a"),
        points = o.optJSONArray("points").strings(),
        code = o.optString("code").ifBlank { null },
        note = o.optString("note").ifBlank { null },
        kw = o.optJSONArray("kw").strings(),
        followUp = o.optString("fu").ifBlank { null },
        followAnswer = o.optString("fa").ifBlank { null },
        life = o.optString("life").ifBlank { null },
        mcq = (0 until mcqArr.length()).map { i ->
            val m = mcqArr.getJSONObject(i)
            Mcq(m.getString("q"), m.getJSONArray("o").strings(), m.optString("e"), m.optInt("c", 0) == 1)
        },
        level = o.optString("level", "mid"),
        track = o.optString("track", defaultTrack),
        title = o.optString("t").ifBlank { null },
        mn = o.optString("mn").ifBlank { null },
        calc = o.optJSONArray("calc").let { arr ->
            if (arr == null) emptyList() else (0 until arr.length()).map { i ->
                val c = arr.getJSONObject(i)
                CalcEx(c.getString("q"), c.getJSONArray("s").strings(), c.optString("r"))
            }
        },
        story = o.optJSONArray("story").let { arr ->
            if (arr == null) emptyList() else (0 until arr.length()).map { i ->
                val sc = arr.getJSONObject(i)
                StoryScene(sc.optString("e"), sc.getString("t"), sc.optString("c", "blue"))
            }
        },
    )
}

/** Hem özel sektör hem öğretim görevliliği modunda gösterilen temel konu dosyaları. */
private val SHARED_FILES = setOf("06_sql.json", "08_ds.json", "09_algo.json")

/** assets/qa altındaki tüm JSON dosyalarını (dosya adı sırasıyla) yükler. */
fun loadQuestions(ctx: Context): List<Question> {
    val files = ctx.assets.list("qa").orEmpty().filter { it.endsWith(".json") }.sorted()
    return files.flatMap { f ->
        val text = ctx.assets.open("qa/$f").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        val def = if (f in SHARED_FILES) "ortak" else "ozel"
        (0 until arr.length()).map { parseQuestion(arr.getJSONObject(it), def) }
    }
}

/**
 * Leitner kutuları (0..4). 0 = hiç bilmiyor / yeni, 4 = sağlam.
 * Bilmedim -> 0, Kısmen -> en fazla 1, Bildim -> +1.
 */
class Progress(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("progress", Context.MODE_PRIVATE)

    fun box(id: String): Int = prefs.getInt("box_$id", 0)
    fun seen(id: String): Int = prefs.getInt("seen_$id", 0)
    private fun last(id: String): Long = prefs.getLong("last_$id", 0)

    fun grade(id: String, result: Int) { // 0 bilmedim, 1 kısmen, 2 bildim
        val b = box(id)
        val nb = when (result) {
            0 -> 0
            1 -> minOf(b, 1)
            else -> minOf(4, b + 1)
        }
        val d = today()
        val e = prefs.edit()
            .putInt("box_$id", nb)
            .putInt("seen_$id", seen(id) + 1)
            .putLong("last_$id", System.currentTimeMillis())
            .putInt("total_reviews", totalReviews() + 1)
            .putInt("dn_$d", dayCount(d) + 1)
        if (result == 2) e.putInt("dok_$d", dayOk(d) + 1)
        if (seen(id) == 0) e.putInt("dnew_$d", dayNew(d) + 1)
        if (result == 0) e.putInt("wrong_$id", wrong(id) + 1).putLong("wday_$id", d)
        e.apply()
    }

    // ---- Günlük gelişim kaydı (gün = epochDay)
    fun dayCount(d: Long) = prefs.getInt("dn_$d", 0)
    fun dayOk(d: Long) = prefs.getInt("dok_$d", 0)
    fun dayNew(d: Long) = prefs.getInt("dnew_$d", 0)
    /** O günün sonundaki hakimiyet (0..1), kayıt yoksa -1. */
    fun dayMastery(d: Long) = prefs.getFloat("dm_$d", -1f)
    fun snapshot(m: Float) = prefs.edit().putFloat("dm_${today()}", m).apply()

    /** Kaç kez yanlış yapıldı ve en son ne zaman. */
    fun wrong(id: String) = prefs.getInt("wrong_$id", 0)
    fun lastWrongDay(id: String) = prefs.getLong("wday_$id", -1)

    /** Bugün ya da dün biten ardışık çalışma günü sayısı. */
    fun streak(): Int {
        var d = today(); if (dayCount(d) == 0) d--
        var n = 0
        while (dayCount(d) > 0) { n++; d-- }
        return n
    }

    fun gradeFromScore(id: String, score: Int) = grade(id, if (score >= 8) 2 else if (score >= 5) 1 else 0)

    fun totalReviews() = prefs.getInt("total_reviews", 0)

    /** 0..1 arası hakimiyet. */
    fun mastery(qs: List<Question>): Float =
        if (qs.isEmpty()) 0f else qs.sumOf { box(it.id) }.toFloat() / (qs.size * 4)

    /** Akıllı sıra: düşük kutu, yüksek öncelik, uzun süredir görülmeyen önce. */
    fun smartOrder(qs: List<Question>): List<Question> {
        val now = System.currentTimeMillis()
        // Puan (rastgelelik dahil) her soru için BİR kez hesaplanır; sortedBy içinde Math.random()
        // kullanmak karşılaştırmayı tutarsız yapıp TimSort'u çökertiyordu.
        return qs.map { q ->
            val ageMin = (now - last(q.id)) / 60000.0
            val recentPenalty = if (ageMin < 3) 50.0 else 0.0 // az önce görülen kartı hemen tekrar getirme
            q to (box(q.id) * 10.0 - q.prio * 4.0 - minOf(ageMin, 600.0) / 120.0 + recentPenalty + Math.random() * 3)
        }.sortedBy { it.second }.map { it.first }
    }

    fun weakest(qs: List<Question>, n: Int) = smartOrder(qs).take(n)

    fun reset() = prefs.edit().clear().apply()
}

class Settings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    /** Tempo çarpanı: 0 = otomatik (1.0). Kullanıcı Plan ekranından seçer. */
    var tempoMul: Float
        get() = prefs.getFloat("tempo_mul", 1f)
        set(v) = prefs.edit().putFloat("tempo_mul", v).apply()

    var autoSpeak: Boolean
        get() = prefs.getBoolean("auto_speak", false)
        set(v) = prefs.edit().putBoolean("auto_speak", v).apply()

    /** Seçili seviyeler; varsayılan hepsi. */
    var levels: Set<String>
        get() = prefs.getStringSet("levels", null)?.toSet()?.takeIf { it.isNotEmpty() } ?: LEVELS.map { it.first }.toSet()
        set(v) = prefs.edit().putStringSet("levels", v).apply()

    /** Çalışma modu: ozel (özel sektör mülakatı) | akademik (öğretim görevliliği giriş sınavı). */
    var track: String
        get() = prefs.getString("track", "ozel")!!
        set(v) = prefs.edit().putString("track", v).apply()

    /** Sınav/mülakat tarihi (epochDay), mod başına ayrı. Yoksa null. */
    fun examDay(track: String): Long? = prefs.getLong("exam_$track", -1).takeIf { it >= 0 }
    fun setExamDay(track: String, d: Long?) = prefs.edit().putLong("exam_$track", d ?: -1).apply()
}

fun today(): Long = java.time.LocalDate.now().toEpochDay()

const val TRACK_OZEL = "ozel"
const val TRACK_AKD = "akademik"

fun inTrack(q: Question, track: String) = q.track == "ortak" || q.track == track

/** Akademik modda seviye adları sınav diline göre. */
fun levelLabels(track: String) = if (track == TRACK_AKD)
    listOf("junior" to "📘 Temel", "mid" to "📗 Orta", "senior" to "📕 İleri") else LEVELS

val LEVELS = listOf("junior" to "🌱 Junior", "mid" to "🌿 Mid", "senior" to "🌳 Senior")


/** Kullanıcının altını çizdiği cümleler ve kart başına kişisel notu. */
class Notes(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("notes", Context.MODE_PRIVATE)
    fun marks(id: String): Set<String> = prefs.getStringSet("mark_$id", emptySet())!!.toSet()
    fun setMarks(id: String, v: Set<String>) = prefs.edit().putStringSet("mark_$id", v).apply()
    fun note(id: String): String = prefs.getString("note_$id", "")!!
    fun setNote(id: String, v: String) = prefs.edit().putString("note_$id", v).apply()
    /** Üstü çizilen cümleler ("biliyorum / gereksiz"): çalışma notuna girmez. */
    fun strikes(id: String): Set<String> = prefs.getStringSet("strike_$id", emptySet())!!.toSet()
    fun setStrikes(id: String, v: Set<String>) = prefs.edit().putStringSet("strike_$id", v).apply()
    fun hasAny(id: String) = marks(id).isNotEmpty() || note(id).isNotBlank()
}
