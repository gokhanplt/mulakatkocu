package com.gp.mulakat

import androidx.compose.runtime.saveable.rememberSaveable

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale("tr", "TR") }
        val questions = loadQuestions(this)
        val engine = SearchEngine(questions)
        val progress = Progress(this)
        val settings = Settings(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF7C9CFF), secondary = Color(0xFF4FD1A5),
                background = Color(0xFF0F1220), surface = Color(0xFF181C2E),
                surfaceVariant = Color(0xFF22273D),
            )) {
                App(questions, engine, progress, settings, speak = { speak(it) }, stopSpeak = { tts?.stop() })
            }
        }
    }

    private fun speak(text: String) {
        tts?.speak(text.replace(Regex("[`*#]"), ""), TextToSpeech.QUEUE_FLUSH, null, "u")
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

enum class Tab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Home("Plan", Icons.Default.Today), Study("Konular", Icons.Default.MenuBook), Cards("Kartlar", Icons.Default.Style),
    Quiz("Test", Icons.Default.Quiz), Mock("Mülakat", Icons.Default.RecordVoiceOver),
    Chat("Asistan", Icons.Default.ManageSearch),
}

/** Google ses tanıma: Türkçe + İngilizce karışık konuşmayı metne çevirir. */
@Composable
fun rememberVoiceInput(bias: List<String> = emptyList(), pick: (List<String>) -> String = { it.first() }, onResult: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }?.let { onResult(pick(it)) }
    }
    return {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // Android 13+: Türkçe cümle içindeki İngilizce terimleri de tanı, banka terimlerine öncelik ver
            .putStringArrayListExtra("android.speech.extra.BIASING_STRINGS", ArrayList(bias.take(400)))
            .putExtra("android.speech.extra.ENABLE_LANGUAGE_DETECTION", true)
            .putExtra("android.speech.extra.LANGUAGE_DETECTION_ALLOWED_LANGUAGES", arrayListOf("tr-TR", "en-US"))
            .putExtra("android.speech.extra.ENABLE_LANGUAGE_SWITCH", "balanced")
            .putExtra("android.speech.extra.LANGUAGE_SWITCH_ALLOWED_LANGUAGES", arrayListOf("tr-TR", "en-US"))
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Konuş…")
        runCatching { launcher.launch(i) }.onFailure {
            android.widget.Toast.makeText(ctx, "Cihazda ses tanıma bulunamadı (Google uygulamasını kontrol et)", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(allQs: List<Question>, engine: SearchEngine, progress: Progress, settings: Settings,
        speak: (String) -> Unit, stopSpeak: () -> Unit) {
    var levels by remember { mutableStateOf(settings.levels) }
    var track by remember { mutableStateOf(settings.track) }
    val qs = remember(levels, track) {
        val t = allQs.filter { inTrack(it, track) }
        t.filter { it.level in levels }.ifEmpty { t }
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) } // ekran yeniden kurulsa da sekme korunur
    var tick by remember { mutableIntStateOf(0) } // ilerleme değişince yeniden çiz
    var chatSeed by remember { mutableStateOf<String?>(null) }
    var cardsCat by remember { mutableStateOf<String?>(null) }
    var cardsFocus by remember { mutableStateOf<String?>(null) }
    var cardsPool by remember { mutableStateOf<Set<String>?>(null) } // hata tekrarı modu
    var studyFocus by remember { mutableStateOf<String?>(null) }
    var examDay by remember(track) { mutableStateOf(settings.examDay(track)) }
    val chat = remember { mutableStateListOf<ChatMsg>() }
    // Asistan yalnız seçili moddaki (özel sektör / öğretim görevliliği) sorularda arar
    val chatEngine = remember(track) { SearchEngine(allQs.filter { inTrack(it, track) }) }
    val onGraded: () -> Unit = { tick++; progress.snapshot(progress.mastery(qs)) }
    // Asistan ayrı sekme değil, üstte açılan katman: alttaki ekran (test, kart…) durumunu korur
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    if (tab == Tab.Chat) { tab = Tab.Home; chatOpen = true }
    val askAssistant: (String) -> Unit = { chatSeed = it; stopSpeak(); chatOpen = true }
    val openCard: (Question) -> Unit = { cardsCat = null; cardsPool = null; cardsFocus = it.id; tab = Tab.Cards }
    /** Konu anlatımında varsa orada, yoksa kartta açar. */
    val openStudy: (Question) -> Unit = { q ->
        if (STUDY_SUBJECTS.any { it.first == q.cat }) { studyFocus = q.id; tab = Tab.Study } else openCard(q)
    }
    val drillMistakes: (List<Question>) -> Unit = { l ->
        if (l.isNotEmpty()) { cardsCat = null; cardsFocus = null; cardsPool = l.take(15).map { it.id }.toSet(); tab = Tab.Cards }
    }
    var tempoMul by remember { mutableStateOf(settings.tempoMul) }
    // Geri tuşu: alt sekmelerden önce Plan'a döner, uygulamadan çıkıp test ilerlemesini kaybettirmez
    BackHandler(enabled = !chatOpen && tab != Tab.Home) { stopSpeak(); cardsPool = null; studyFocus = null; tab = Tab.Home }
    val plan = remember(qs, tick, examDay, tempoMul) { buildPlan(qs, progress, examDay, tempoMul) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.entries.filter { it != Tab.Chat }.forEach { t ->
                    NavigationBarItem(selected = tab == t, onClick = { stopSpeak(); chatOpen = false; if (tab != t) { cardsPool = null; studyFocus = null; tab = t } },
                        icon = { Icon(t.icon, null) },
                        label = { Text(if (t == Tab.Mock && track == TRACK_AKD) "Sözlü" else t.title, fontSize = 11.sp) })
                }
            }
        },
        floatingActionButton = {
            if (!chatOpen) FloatingActionButton(onClick = { stopSpeak(); chatOpen = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)) {
                Image(painterResource(R.drawable.ic_mascot), "Asistan", Modifier.size(52.dp))
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) { key(track) {
            when (tab) {
                Tab.Home -> HomeScreen(qs, progress, settings, tick, levels, track, plan, examDay,
                    onExamDay = { examDay = it; settings.setExamDay(track, it) },
                    tempoMul = tempoMul, onTempo = { tempoMul = it; settings.tempoMul = it },
                    onTask = { t -> when (t.kind) {
                        TaskKind.Study -> (plan.reread.firstOrNull()
                            ?: progress.smartOrder(qs.filter { q -> progress.seen(q.id) == 0 && STUDY_SUBJECTS.any { it.first == q.cat } }).firstOrNull())
                            ?.let(openStudy) ?: run { tab = Tab.Study }
                        TaskKind.Mistakes -> drillMistakes(plan.mistakes)
                        TaskKind.Cards -> { cardsCat = null; cardsPool = null; cardsFocus = null; tab = Tab.Cards }
                        TaskKind.Quiz -> tab = Tab.Quiz
                        TaskKind.Mock -> tab = Tab.Mock
                        TaskKind.Print -> tab = Tab.Study
                    } },
                    openStudy = openStudy, drillMistakes = { drillMistakes(plan.mistakes) },
                    askCoach = { askAssistant("Bugün ne çalışayım?") },
                    onTrack = { track = it; settings.track = it; cardsCat = null; cardsFocus = null; chat.clear() },
                    onLevels = { levels = it; settings.levels = it; cardsCat = null },
                    goCards = { cardsCat = it; cardsFocus = null; tab = Tab.Cards }, goQuiz = { tab = Tab.Quiz }, goMock = { tab = Tab.Mock })
                Tab.Study -> StudyScreen(qs, studyFocus)
                Tab.Cards -> CardsScreen(cardsPool?.let { ids -> qs.filter { it.id in ids }.ifEmpty { null } } ?: qs,
                    progress, cardsCat, cardsFocus, speak, askAssistant, onGraded, mistakeMode = cardsPool != null,
                    openStudy = openStudy)
                Tab.Quiz -> QuizScreen(qs, progress, onGraded, roundSize = if (track == TRACK_AKD) 20 else 10,
                    openStudy = openStudy, drill = drillMistakes, askAssistant = askAssistant)
                Tab.Mock -> MockScreen(qs, engine, progress, speak, askAssistant, onGraded, academic = track == TRACK_AKD)
                Tab.Chat -> {}
            }
        }
        if (chatOpen) {
            // Tam ekran katman: alt sayfa (bottom sheet) klavye/kenar boşluklarıyla kayıyordu.
            // Alt menü görünür kalır; geri tuşu veya ✕ kapatır, alttaki ekranın durumu korunur.
            val closeChat = { stopSpeak(); chatOpen = false }
            BackHandler(onBack = closeChat)
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.ic_mascot), null, Modifier.size(32.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Asistan", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                            Text(if (track == TRACK_AKD) "🎓 Öğretim görevliliği" else "💼 Özel sektör", maxLines = 1,
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                        }
                        IconButton(onClick = stopSpeak) { Icon(Icons.Default.VolumeOff, "Sesi durdur") }
                        IconButton(onClick = { chat.clear() }) { Icon(Icons.Default.DeleteSweep, "Temizle") }
                        val backTo = when (tab) { Tab.Quiz -> "Teste dön"; Tab.Cards -> "Kartlara dön"
                            Tab.Mock -> if (track == TRACK_AKD) "Sözlüye dön" else "Mülakata dön"; Tab.Study -> "Konuya dön"; else -> null }
                        if (backTo != null) Button(onClick = closeChat, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("◀ $backTo") }
                        else IconButton(onClick = closeChat) { Icon(Icons.Default.Close, "Kapat") }
                    }
                    ChatScreen(qs, chatEngine, settings, chat, chatSeed, { chatSeed = null }, speak, stopSpeak,
                        { q -> chatOpen = false; openCard(q) }, progress, plan,
                        { q -> chatOpen = false; openStudy(q) }, { l -> chatOpen = false; drillMistakes(l) },
                        academic = track == TRACK_AKD)
                }
            }
        }
        }
    }
}

// ------------------------------------------------------------------ PLAN
@Composable
fun HomeScreen(qs: List<Question>, progress: Progress, settings: Settings, tick: Int,
               levels: Set<String>, track: String, plan: DailyPlan, examDay: Long?,
               onExamDay: (Long?) -> Unit, tempoMul: Float, onTempo: (Float) -> Unit, onTask: (PlanTask) -> Unit, openStudy: (Question) -> Unit,
               drillMistakes: () -> Unit, askCoach: () -> Unit,
               onTrack: (String) -> Unit, onLevels: (Set<String>) -> Unit,
               goCards: (String?) -> Unit, goQuiz: () -> Unit, goMock: () -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    if (pickDate) ExamDateDialog(examDay, onExamDay) { pickDate = false }
    LaunchedEffect(Unit) { progress.snapshot(progress.mastery(qs)) }
    val cats = qs.map { it.cat }.distinct()
    var showSettings by remember { mutableStateOf(false) }
    val mcqCount = qs.sumOf { it.mcq.size }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val akd = track == TRACK_AKD
        Text("Mülakat Koçu", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(if (akd) "Öğretim görevliliği giriş sınavı · algoritma, veri yapıları, veritabanı · çevrimdışı"
             else "Bilgisayar mühendisliği & backend mülakat hazırlığı · tamamen çevrimdışı", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
        Text("Hedef", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!akd, { onTrack(TRACK_OZEL) }, { Text("💼 Özel sektör") }, Modifier.weight(1f))
            FilterChip(akd, { onTrack(TRACK_AKD) }, { Text("🎓 Öğretim görevliliği") }, Modifier.weight(1f))
        }
        CoachCard(coachMessage(plan, progress), askCoach)
        PlanCard(plan, examDay, akd, onSetDate = { pickDate = true }, onTask = onTask, tempoMul = tempoMul, onTempo = onTempo)
        MistakesCard(plan, progress, onReread = openStudy, onDrill = drillMistakes)
        ProgressHistory(progress, progress.mastery(qs))
        Text("Seviye", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val all = LEVELS.map { it.first }.toSet()
            FilterChip(levels == all, { onLevels(all) }, { Text("Hepsi") })
            levelLabels(track).forEach { (key, label) ->
                FilterChip(key in levels, {
                    // Hepsi seçiliyken bir seviyeye basmak sadece onu seçer; aksi halde aç/kapat (en az biri kalır)
                    val next = when {
                        levels == all -> setOf(key)
                        key in levels -> (levels - key).ifEmpty { levels }
                        else -> levels + key
                    }
                    onLevels(next)
                }, { Text(label) })
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .18f))) {
            Column(Modifier.padding(16.dp)) {
                val m = progress.mastery(qs)
                Text("Genel hakimiyet %${(m * 100).toInt()}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { m }, Modifier.fillMaxWidth().height(10.dp))
                Text("${qs.size} soru · ${cats.size} konu · $mcqCount test sorusu · ${progress.totalReviews()} tekrar",
                    fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        if (akd) ExamGuideCard()
        Text("Önerilen çalışma akışı", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        (if (akd) listOf(
            "1. Kartlar: konu başına tanım, formül ve ispat mantığını kâğıda yazarak cevapla (yazılı sınav klasik/tanım ağırlıklıdır)",
            "2. Test: 20 soruluk deneme turu; hesap sorularını (adres, hash, Master teoremi, kapanış) kâğıtta çöz",
            "3. Sözlü: jüri karşısında anlatır gibi cevapla; tanım → örnek → karmaşıklık sırasını koru",
            "4. Haftalık döngü: Pzt-Sal Algoritma, Çar-Per Veri Yapıları, Cum-Cmt Veritabanı, Pazar karışık deneme",
        ) else listOf(
            "1. Kartlar: akıllı sırayla 20-30 kart, önce yüksek sesle cevapla",
            "2. Test: 10 soruluk tur; yanlışların açıklamasını oku",
            "3. Sözlü mülakat: cevabını anlat, eksik anahtar noktaları gör",
            "4. Takıldığın kavramı Asistan'da ara (internet gerekmez)",
        )).forEach { Text(it, fontSize = 14.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { goCards(null) }, Modifier.weight(1f)) { Text("Kartlar") }
            Button(onClick = goQuiz, Modifier.weight(1f)) { Text("Test") }
            Button(onClick = goMock, Modifier.weight(1f)) { Text("Sözlü") }
        }

        Text("Konulara göre durum", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        cats.forEach { c ->
            val cq = qs.filter { it.cat == c }
            val m = progress.mastery(cq)
            Row(Modifier.fillMaxWidth().clip12().background(MaterialTheme.colorScheme.surface).clickable { goCards(c) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$c (${cq.size})", fontWeight = FontWeight.Medium)
                    LinearProgressIndicator(progress = { m }, Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = masteryColor(m))
                }
                Text(" %${(m * 100).toInt()}", color = masteryColor(m))
            }
        }

        OutlinedButton(onClick = { showSettings = !showSettings }) { Text(if (showSettings) "Ayarları gizle" else "⚙️ Ayarlar") }
        if (showSettings) {
            var auto by remember { mutableStateOf(settings.autoSpeak) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(auto, { auto = it; settings.autoSpeak = it }); Text("  Asistan cevaplarını sesli oku")
            }
            var confirm by remember { mutableStateOf(false) }
            TextButton(onClick = { if (confirm) { progress.reset(); confirm = false } else confirm = true }) {
                Text(if (confirm) "Emin misin? Tekrar bas" else "İlerlemeyi sıfırla", color = Color(0xFFFF8080))
            }
        }
    }
}

/** Öğretim görevliliği alım sürecinin özeti (2547 s. Kanun, 9.11.2018 tarihli yönetmelik). */
@Composable
fun ExamGuideCard() {
    var open by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0x334FD1A5))) {
        Column(Modifier.clickable { open = !open }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🎓 Sınav rehberi ${if (open) "▴" else "▾"}", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text("Öğretim görevlisi alımı: ALES ≥ 70, YDS ≥ 50 (ilana göre değişebilir) → ön değerlendirme → alan bilgisi giriş sınavı → nihai puan ≥ 65.",
                fontSize = 13.sp, lineHeight = 18.sp)
            if (open) {
                listOf(
                    "Dayanak: Öğretim Üyesi Dışındaki Öğretim Elemanı Kadrolarına Yapılacak Atamalarda Uygulanacak Merkezi Sınav ile Giriş Sınavlarına İlişkin Usul ve Esaslar Hakkında Yönetmelik (RG 9.11.2018).",
                    "Ön değerlendirme: kadro sayısının en fazla 10 katı aday giriş sınavına çağrılır. Meslek yüksekokullarında (ör. Bilgisayar Programcılığı) ağırlık ALES %70 + lisans notu %30.",
                    "Giriş sınavı: alan bilgisini ölçen yazılı sınav (bazı üniversitelerde senato kararıyla sözlü de yapılır). 60 altı başarısız sayılır.",
                    "Nihai puan (MYO): ALES %35 + lisans notu %30 + giriş sınavı %35. Fakülte kadrolarında yabancı dil de girer. 65 altı başarısız.",
                    "Konu kapsamı ilanda yazan alana göre belirlenir. Bilgisayar Programcılığı / Bilgisayar Mühendisliği ilanlarında sıkça: algoritma ve programlama, veri yapıları, veritabanı yönetim sistemleri.",
                    "Yazılı sınavda tanımlar, karşılaştırmalar, karmaşıklık hesabı, adım adım iz sürme (ağaç dolaşma, AVL rotasyonu, hash yerleşimi, normalizasyon) ve SQL yazma sık görülür.",
                    "Önemli: ilan metni ve üniversitenin uygulama yönergesi esastır. Puan ağırlıklarını ve sınav biçimini mutlaka ilandan kontrol et.",
                ).forEach { Text("• $it", fontSize = 13.sp, lineHeight = 19.sp) }
            }
        }
    }
}

fun Modifier.clip12() = this.clip(RoundedCornerShape(12.dp))

fun masteryColor(m: Float) = when {
    m < .34f -> Color(0xFFFF7A7A); m < .67f -> Color(0xFFFFC857); else -> Color(0xFF4FD1A5)
}

fun boxLabel(b: Int) = when (b) { 0 -> "Yeni/Zayıf"; 1 -> "Öğreniliyor"; 2 -> "Orta"; 3 -> "İyi"; else -> "Sağlam" }

// ------------------------------------------------------------------ KARTLAR
@Composable
fun CategoryChips(qs: List<Question>, selected: String?, onSelect: (String?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected == null, { onSelect(null) }, { Text("Tümü") })
        qs.map { it.cat }.distinct().forEach { c -> FilterChip(selected == c, { onSelect(c) }, { Text(c) }) }
    }
}

@Composable
fun CardsScreen(qs: List<Question>, progress: Progress, initialCat: String?, focusId: String?, speak: (String) -> Unit,
                askAssistant: (String) -> Unit, onGraded: () -> Unit, mistakeMode: Boolean = false,
                openStudy: (Question) -> Unit = {}) {
    var cat by remember { mutableStateOf(initialCat) }
    var current by remember(cat) {
        mutableStateOf(qs.firstOrNull { it.id == focusId && cat == null }
            ?: progress.smartOrder(qs.filter { cat == null || it.cat == cat }).first())
    }
    var revealed by remember(current) { mutableStateOf(current.id == focusId) }
    var done by remember { mutableIntStateOf(0) }

    fun next(result: Int) {
        progress.grade(current.id, result); done++; onGraded()
        current = progress.smartOrder(qs.filter { cat == null || it.cat == cat }).first()
    }

    Column(Modifier.fillMaxSize()) {
        if (mistakeMode) Text("❗ Hata tekrarı · ${qs.size} soru · yanlış yaptıkların burada döner", fontSize = 13.sp,
            color = Color(0xFFFF9A9A), modifier = Modifier.padding(start = 16.dp, top = 10.dp))
        else CategoryChips(qs, cat) { cat = it }
        AnimatedContent(current, label = "card") { q ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip({}, { Text(q.cat) })
                    Spacer(Modifier.width(6.dp))
                    AssistChip({}, { Text(levelLabels(q.track).firstOrNull { it.first == q.level }?.second ?: q.level) })
                    Spacer(Modifier.width(6.dp))
                    AssistChip({}, { Text(boxLabel(progress.box(q.id))) },
                        colors = AssistChipDefaults.assistChipColors(labelColor = masteryColor(progress.box(q.id) / 4f)))
                    if (q.prio == 3) Text(" ⭐", fontSize = 16.sp, maxLines = 1)
                    Spacer(Modifier.width(10.dp)); Text("$done ✓", fontSize = 13.sp, maxLines = 1)
                }
                Text(q.q, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                if (q.story.isNotEmpty()) {
                    var showStory by remember(q.id) { mutableStateOf(false) }
                    if (showStory) StoryCard(q.story, q.id)
                    else FilledTonalButton(onClick = { showStory = true }, Modifier.fillMaxWidth()) { Text("🎬 Animasyonlu anlatımı izle") }
                }
                if (!revealed) {
                    Text("Önce yüksek sesle cevapla, sonra kontrol et. Mülakatta da böyle anlatacaksın.", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                    Button(onClick = { revealed = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("Cevabı göster") }
                } else {
                    AnswerBlock(q)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { speak(q.a) }) { Icon(Icons.Default.VolumeUp, null); Text(" Dinle") }
                        OutlinedButton(onClick = { askAssistant(q.kw.firstOrNull() ?: q.q) }) {
                            Icon(Icons.Default.ManageSearch, null); Text(" İlgili")
                        }
                        if (STUDY_SUBJECTS.any { it.first == q.cat }) OutlinedButton(onClick = { openStudy(q) }) { Text("📖 Konu") }
                    }
                    Text("Ne kadar bildin?", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { next(0) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(Color(0xFFB84A4A))) { Text("Bilmedim") }
                        Button(onClick = { next(1) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(Color(0xFFB8892E))) { Text("Kısmen") }
                        Button(onClick = { next(2) }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(Color(0xFF2E9C76))) { Text("Bildim") }
                    }
                }
            }
        }
    }
}

@Composable
fun CodeBox(code: String) {
    Text(code, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().background(Color(0xFF0A0D18), RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState()).padding(10.dp))
}

@Composable
fun LifeBox(text: String) {
    Column(Modifier.fillMaxWidth().background(Color(0x334FA3FF), RoundedCornerShape(8.dp)).padding(10.dp)) {
        Text("🏠 Hayattan örnek", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFF8CC4FF))
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Metni cümlelere böler; her cümle altı çizilebilir bir birimdir. */
fun sentences(p: String): List<String> = p.split(Regex("(?<=[.!?:])\\s+")).filter { it.isNotBlank() }

/** Altı çizili cümleler sarı fosforlu + alt çizgiyle gösterilir; işaretleme modunda cümleye dokunmak açar/kapatır. */
@Composable
fun MarkableText(parts: List<String>, keyPrefix: String, marks: Set<String>, markMode: Boolean,
                 fontSize: androidx.compose.ui.unit.TextUnit, lineHeight: androidx.compose.ui.unit.TextUnit,
                 toggle: (String) -> Unit) {
    val ranges = mutableListOf<Pair<IntRange, String>>()
    val text = androidx.compose.ui.text.buildAnnotatedString {
        parts.forEachIndexed { i, sn ->
            val key = "$keyPrefix$i"
            val start = length
            if (key in marks) withStyle(androidx.compose.ui.text.SpanStyle(
                background = Color(0x66FFD54F), color = Color(0xFFFFF3C4), fontWeight = FontWeight.SemiBold,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)) { append(sn) }
            else append(sn)
            ranges += (start until length) to key
            if (i < parts.lastIndex) append(" ")
        }
    }
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    Text(text, fontSize = fontSize, lineHeight = lineHeight, onTextLayout = { layout = it },
        modifier = if (!markMode) Modifier else Modifier
            .background(Color(0x14FFD54F), RoundedCornerShape(4.dp))
            .pointerInput(parts, marks) {
                detectTapGestures { pos ->
                    val off = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                    ranges.firstOrNull { off in it.first }?.let { toggle(it.second) }
                }
            })
}

@Composable
fun AnswerBlock(q: Question, showFollowUp: Boolean = true) {
    val ctx = LocalContext.current
    val notes = remember { Notes(ctx) }
    var marks by remember(q.id) { mutableStateOf(notes.marks(q.id)) }
    var note by remember(q.id) { mutableStateOf(notes.note(q.id)) }
    var markMode by remember(q.id) { mutableStateOf(false) }
    var noteOpen by remember(q.id) { mutableStateOf(note.isNotBlank()) }
    val toggle: (String) -> Unit = { k -> marks = if (k in marks) marks - k else marks + k; notes.setMarks(q.id, marks) }
    val paras = remember(q.id) { q.a.split("\n\n").map(::sentences) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(markMode, { markMode = !markMode }, { Text(if (markMode) "🖍 Çizme açık" else "🖍 Altını çiz") })
                FilterChip(noteOpen, { noteOpen = !noteOpen }, { Text("📝 Not") })
                if (marks.isNotEmpty()) TextButton(onClick = { marks = emptySet(); notes.setMarks(q.id, marks) }) { Text("Temizle", fontSize = 12.sp) }
            }
            if (markMode) Text("Önemli cümleye dokun → altı çizilir. Tekrar dokun → kaldırılır.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            if (noteOpen) OutlinedTextField(note, { note = it; notes.setNote(q.id, it) }, Modifier.fillMaxWidth(),
                label = { Text("Kendi notun") }, minLines = 2)
            if (!markMode && marks.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().background(Color(0x22FFD54F), RoundedCornerShape(8.dp)).padding(10.dp)) {
                    Text("🖍 Altını çizdiklerin", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFFFFD54F))
                    paras.forEachIndexed { pi, ss -> ss.forEachIndexed { si, sn -> if ("a$pi.$si" in marks) Text("• $sn", fontSize = 13.sp) } }
                    q.points.forEachIndexed { i, p -> if ("p$i" in marks) Text("• $p", fontSize = 13.sp) }
                }
            }
            paras.forEachIndexed { pi, ss -> MarkableText(ss, "a$pi.", marks, markMode, 16.sp, 23.sp, toggle) }
            if (q.points.isNotEmpty()) {
                Text("Anahtar noktalar", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                q.points.forEachIndexed { i, p -> MarkableText(listOf("• $p"), "p$i", marks.map { if (it == "p$i") "p${i}0" else it }.toSet(),
                    markMode, 14.sp, 20.sp) { toggle("p$i") } }
            }
            q.life?.let { LifeBox(it) }
            q.code?.let { CodeBox(it) }
            q.note?.let {
                Text("⚠️ $it", fontSize = 13.sp, color = Color(0xFFFFC857),
                    modifier = Modifier.background(Color(0x33FFC857), RoundedCornerShape(8.dp)).padding(8.dp))
            }
            if (showFollowUp && q.followUp != null) {
                var open by remember(q.id) { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                    .clickable { open = !open }.padding(10.dp)) {
                    Text("🎯 Mülakatçı devam ederse: ${q.followUp}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    if (open) Text(q.followAnswer ?: "", fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
                    else Text("Cevap için dokun", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .5f))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ TEST
private data class QuizItem(val q: Question, val mcq: Mcq, val options: List<String>, val correct: Int)

@Composable
fun QuizScreen(qs: List<Question>, progress: Progress, onGraded: () -> Unit, roundSize: Int = 10,
               openStudy: (Question) -> Unit = {}, drill: (List<Question>) -> Unit = {},
               askAssistant: (String) -> Unit = {}) {
    var cat by remember { mutableStateOf<String?>(null) }
    var round by remember { mutableIntStateOf(0) }
    var calcOnly by rememberSaveable { mutableStateOf(false) }
    val hasCalc = remember(qs) { qs.any { q -> q.mcq.any { it.calc } } }
    val items = remember(cat, round, calcOnly) {
        val ok: (Mcq) -> Boolean = { !calcOnly || it.calc }
        val pool = qs.filter { q -> q.mcq.any(ok) && (cat == null || q.cat == cat) }
        progress.smartOrder(pool).take(roundSize).map { q ->
            val m = q.mcq.filter(ok).random()
            val shuffled = m.options.withIndex().shuffled()
            QuizItem(q, m, shuffled.map { it.value }, shuffled.indexOfFirst { it.index == 0 })
        }
    }
    var idx by remember(cat, round, calcOnly) { mutableIntStateOf(0) }
    var score by remember(cat, round, calcOnly) { mutableIntStateOf(0) }
    var picked by remember(cat, round, calcOnly, idx) { mutableStateOf<Int?>(null) }
    val wrongs = remember(cat, round, calcOnly) { mutableStateListOf<Question>() }

    Column(Modifier.fillMaxSize()) {
        CategoryChips(qs.filter { it.mcq.isNotEmpty() }, cat) { cat = it }
        if (hasCalc) Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(!calcOnly, { calcOnly = false }, { Text("Tüm sorular") })
            FilterChip(calcOnly, { calcOnly = true }, { Text("🧮 Sadece hesaplamalı") })
        }
        if (items.isEmpty()) { Text("Bu konuda test sorusu yok.", Modifier.padding(16.dp)); return }
        if (idx >= items.size) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("$score / ${items.size}", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = masteryColor(score / items.size.toFloat()))
                Text(if (score >= items.size * 0.8) "Harika! Sözlüye geç." else "Yanlışların kartlarda öne alındı. Bir tur daha?")
                if (wrongs.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("🤖 Önerilen konu tekrarı", fontWeight = FontWeight.SemiBold)
                    Text("Bu turda yanlış yaptığın konular. Önce konuyu oku, sonra hata tekrarı yap.", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
                    wrongs.distinctBy { it.id }.forEach { w ->
                        Text("📖 ${w.title ?: w.q}", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().clickable { openStudy(w) }.padding(vertical = 6.dp))
                    }
                    OutlinedButton(onClick = { drill(wrongs.distinctBy { it.id }) }, Modifier.fillMaxWidth()) { Text("Bu yanlışları kartla tekrar et") }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = { round++ }) { Text("Yeni tur") }
            }
            return
        }
        val it = items[idx]
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LinearProgressIndicator(progress = { idx / items.size.toFloat() }, Modifier.fillMaxWidth())
            Text("Soru ${idx + 1}/${items.size} · Puan $score · ${it.q.cat}", fontSize = 13.sp)
            if (it.mcq.calc) Text("🧮 Hesaplamalı soru: kâğıt kalemle çöz", fontSize = 12.sp, color = Color(0xFFFFD54F))
            Text(it.mcq.q, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            // Soruyu çözerken takılırsan: asistan açılır, cevabı okuyunca "Teste dön" ile aynı soruya dönülür
            TextButton(onClick = { askAssistant(it.q.title ?: it.q.kw.firstOrNull() ?: it.q.q) },
                contentPadding = PaddingValues(0.dp)) { Text("🦉 Bu konuyu asistana sor") }
            it.options.forEachIndexed { i, o ->
                val bg = when {
                    picked == null -> MaterialTheme.colorScheme.surface
                    i == it.correct -> Color(0xFF1F5E48)
                    picked == i -> Color(0xFF6B2B2B)
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(12.dp))
                    .clickable(enabled = picked == null) {
                        picked = i
                        val ok = i == it.correct
                        if (ok) score++ else wrongs.add(it.q)
                        progress.grade(it.q.id, if (ok) 2 else 0); onGraded()
                    }.padding(14.dp)) {
                    Text("${'A' + i})  ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(o, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
            if (picked != null) {
                Text(if (picked == it.correct) "✅ Doğru" else "❌ Yanlış — doğru cevap: ${'A' + it.correct}",
                    fontWeight = FontWeight.SemiBold, color = if (picked == it.correct) Color(0xFF4FD1A5) else Color(0xFFFF7A7A))
                if (picked == it.correct) {
                    if (it.mcq.explain.isNotBlank()) Text(it.mcq.explain, fontSize = 14.sp, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(10.dp))
                } else {
                    WrongAnswerExplain(it.q, it.mcq, it.options[picked!!], it.options[it.correct])
                    if (STUDY_SUBJECTS.any { s -> s.first == it.q.cat }) OutlinedButton(onClick = { openStudy(it.q) }, Modifier.fillMaxWidth()) {
                        Text("📖 Bu konuyu konu anlatımından tekrar oku")
                    }
                }
                Button(onClick = { idx++ }, Modifier.fillMaxWidth()) { Text("Devam") }
            }
            Spacer(Modifier.height(80.dp)) // sağ alttaki asistan butonu son satırı örtmesin
        }
    }
}

/** Yanlış cevapta: neden yanlış → doğrusu + açıklama → hayattan örnek → kısa ideal cevap/kod. */
@Composable
private fun WrongAnswerExplain(q: Question, mcq: Mcq, pickedText: String, correctText: String) {
    var more by remember(q.id, mcq.q) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("❌ Senin seçimin: $pickedText", fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFFFF9A9A))
        Text("✅ Doğrusu: $correctText", fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF4FD1A5))
        if (mcq.explain.isNotBlank()) Text("💡 Neden: ${mcq.explain}", fontSize = 14.sp, lineHeight = 20.sp)
        q.life?.let { LifeBox(it) }
        if (!more) {
            Text("Konunun tam açıklamasını göster ▾", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { more = true })
        } else {
            Text(q.q, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            q.a.split("\n\n").forEach { p -> Text(p, fontSize = 14.sp, lineHeight = 20.sp) }
            if (q.points.isNotEmpty()) q.points.forEach { Text("• $it", fontSize = 13.sp) }
            q.code?.let { CodeBox(it) }
        }
    }
}

// ------------------------------------------------------------------ SÖZLÜ MÜLAKAT
@Composable
fun MockScreen(qs: List<Question>, engine: SearchEngine, progress: Progress, speak: (String) -> Unit,
               askAssistant: (String) -> Unit, onGraded: () -> Unit, academic: Boolean = false) {
    var session by remember { mutableIntStateOf(0) }
    var size by remember { mutableIntStateOf(5) }
    var cat by remember { mutableStateOf<String?>(null) }
    var started by remember { mutableStateOf(false) }
    val items = remember(session, size, cat) { progress.weakest(qs.filter { it.prio >= 2 && (cat == null || it.cat == cat) }, size) }
    var idx by remember(session) { mutableIntStateOf(0) }
    var inFollowUp by remember(session, idx) { mutableStateOf(false) }
    var answer by remember(session, idx, inFollowUp) { mutableStateOf("") }
    var eval by remember(session, idx, inFollowUp) { mutableStateOf<Evaluation?>(null) }
    val scores = remember(session) { mutableStateListOf<Int>() }
    val voice = rememberVoiceInput(engine.terms, pick = { engine.fixSpoken(it.first()) }) { answer = (answer + " " + it).trim() }

    if (!started) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (academic) "Giriş sınavı provası" else "Sözlü mülakat provası", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (academic) Text("Yazılı sınav gibi cevabını yaz ya da jüriye anlatır gibi sesli söyle. İyi bir akademik cevap: tanım → özellikler/formül → örnek → karmaşıklık/karşılaştırma.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary)
            Text("Soru sesli okunur, sen mikrofonla (veya yazarak) cevaplarsın. Cevabın, soru bankasındaki anahtar noktalarla karşılaştırılır: hangi noktaları söylediğini ve hangilerini atladığını görürsün. İnternet gerekmez.")
            Text("Konu")
            CategoryChips(qs, cat) { cat = it }
            Text("Kaç soru?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { n -> FilterChip(size == n, { size = n }, { Text("$n") }) }
            }
            Button(onClick = { started = true; items.firstOrNull()?.let { speak(it.q) } }, enabled = items.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Başla") }
        }
        return
    }

    if (idx >= items.size) {
        val avg = if (scores.isEmpty()) 0.0 else scores.average()
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Ortalama ${"%.1f".format(avg)} / 10", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = masteryColor((avg / 10).toFloat()))
            Text(when { avg >= 8 -> if (academic) "Giriş sınavına hazırsın!" else "Mülakata hazırsın!"; avg >= 6 -> "İyi gidiyor, eksik noktaları kartlardan tekrar et."; else -> "Zayıf sorular kartlarda en öne alındı. Kartlarla çalışıp tekrar dene." })
            Spacer(Modifier.height(16.dp))
            Button(onClick = { session++; started = false }) { Text("Yeni prova") }
        }
        return
    }

    val q = items[idx]
    val curQ = if (inFollowUp) q.followUp ?: q.q else q.q
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(progress = { idx / items.size.toFloat() }, Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Soru ${idx + 1}/${items.size} · ${q.cat}", fontSize = 13.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { speak(curQ) }) { Icon(Icons.Default.VolumeUp, "Soruyu oku") }
        }
        Text(curQ, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        if (inFollowUp) Text("(Takip sorusu – ana soru: ${q.q})", fontSize = 12.sp)

        if (eval == null) {
            OutlinedTextField(answer, { answer = it }, Modifier.fillMaxWidth().heightIn(min = 140.dp),
                label = { Text("Cevabın") }, placeholder = { Text("Mikrofona bas ve mülakattaki gibi anlat…") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(onClick = voice, Modifier.size(60.dp)) { Icon(Icons.Default.Mic, "Konuş", Modifier.size(30.dp)) }
                Button(enabled = answer.isNotBlank(), modifier = Modifier.weight(1f).height(52.dp), onClick = {
                    val e = if (inFollowUp) {
                        val fa = q.followAnswer.orEmpty()
                        Evaluator.evaluate(answer, Evaluator.sentencePoints(fa), emptyList(), fa)
                    } else Evaluator.evaluate(answer, q.points, q.kw, q.a.split("\n\n").first())
                    eval = e; scores.add(e.score)
                    if (!inFollowUp) { progress.gradeFromScore(q.id, e.score); onGraded() }
                    speak("Puan ${e.score}. ${e.feedback}")
                }) { Text("Değerlendir") }
            }
            TextButton(onClick = { answer = "Bilmiyorum" }) { Text("Bilmiyorum, cevabı göster") }
        } else {
            val e = eval!!
            Card(colors = CardDefaults.cardColors(containerColor = masteryColor(e.score / 10f).copy(alpha = .15f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${e.score} / 10", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = masteryColor(e.score / 10f))
                    Text(e.feedback)
                    if (e.covered.isNotEmpty()) {
                        Text("Söylediklerin", fontWeight = FontWeight.SemiBold, color = Color(0xFF4FD1A5))
                        e.covered.forEach { Text("✓ $it", fontSize = 14.sp) }
                    }
                    if (e.missing.isNotEmpty()) {
                        Text("Eksik kalanlar", fontWeight = FontWeight.SemiBold, color = Color(0xFFFF7A7A))
                        e.missing.forEach { Text("• $it", fontSize = 14.sp) }
                    }
                }
            }
            if (inFollowUp) {
                Text("İdeal cevap", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                Text(q.followAnswer.orEmpty(), fontSize = 15.sp)
            } else AnswerBlock(q, showFollowUp = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { speak(e.ideal) }) { Icon(Icons.Default.VolumeUp, null); Text(" İdeali dinle") }
                OutlinedButton(onClick = { askAssistant(q.kw.firstOrNull() ?: q.q) }) { Text("İlgili konular") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!inFollowUp && q.followUp != null) OutlinedButton(onClick = {
                    inFollowUp = true; speak(q.followUp)
                }) { Text("Takip sorusu") }
                Button(onClick = {
                    inFollowUp = false; idx++; if (idx < items.size) speak(items[idx].q)
                }, Modifier.weight(1f)) { Text(if (idx + 1 < items.size) "Sonraki soru" else "Bitir") }
            }
        }
    }
}

// ------------------------------------------------------------------ ASİSTAN (çevrimdışı arama)
data class ChatMsg(val fromUser: Boolean, val text: String, val hits: List<Hit> = emptyList(),
                   /** Koç cevabında önerilen sorular. */ val related: List<Question> = emptyList(), val coach: Boolean = false)

@Composable
fun ChatScreen(qs: List<Question>, engine: SearchEngine, settings: Settings, chat: MutableList<ChatMsg>,
               seed: String?, clearSeed: () -> Unit, speak: (String) -> Unit, stopSpeak: () -> Unit,
               openCard: (Question) -> Unit, progress: Progress, plan: DailyPlan,
               openStudy: (Question) -> Unit, drill: (List<Question>) -> Unit, academic: Boolean = false) {
    var input by remember { mutableStateOf("") }
    val suggestions = if (academic) listOf("Bugün ne çalışayım?", "Hatalarım", "Zayıf konularım",
        "Heap ekleme silme", "Hash doğrusal sondalama", "Sırt çantası problemi", "Preorder inorder ağaç kurma",
        "Master teoremi", "Dijkstra", "AVL rotasyon", "Normalizasyon", "Postfix dönüşümü")
    else listOf("Bugün ne çalışayım?", "Hatalarım", "Zayıf konularım", "Gelişimim nasıl?", "Saga pattern nedir",
        "IQueryable ile IEnumerable farkı", "Hash table çakışma nasıl çözülür", "Process ile thread farkı",
        "TCP ile UDP", "Singleton içine scoped servis")
    val listState = rememberLazyListState()

    fun send(text: String) {
        if (text.isBlank()) return
        chat.add(ChatMsg(true, text)); input = ""
        coachAnswer(text, qs, progress, plan)?.let { (msg, rel) ->
            chat.add(ChatMsg(false, msg, related = rel, coach = true))
            if (settings.autoSpeak) speak(msg)
            return
        }
        val hits = engine.search(text, 5)
        if (hits.isEmpty()) {
            chat.add(ChatMsg(false, "Soru bankasında bununla eşleşen bir konu bulamadım. Farklı kelimelerle dene " +
                "(ör. kavramın İngilizce adı: \"deadlock\", \"index\", \"dependency injection\"). Konular: " +
                qs.map { it.cat }.distinct().joinToString(", ") + "."))
        } else {
            val top = hits.first().q
            chat.add(ChatMsg(false, top.a, hits))
            if (settings.autoSpeak) speak(top.a)
        }
    }

    val voice = rememberVoiceInput(engine.terms, pick = engine::bestSpoken) { send(it) }
    LaunchedEffect(seed) { if (seed != null) { send(seed); clearSeed() } }
    LaunchedEffect(chat.size) { if (chat.isNotEmpty()) listState.animateScrollToItem(chat.size - 1) }

    Column(Modifier.fillMaxSize()) {
        if (chat.isEmpty()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bir kavram ya da soru yaz veya mikrofona konuş; soru bankasından cevabı, hesaplı örnekleri ve ilgili konuları getiririm. İnternet gerekmez.",
                    fontSize = 15.sp, lineHeight = 21.sp)
                Text("Aşağıdaki hazır sorulara dokunarak da başlayabilirsin.", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f))
            }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chat) { m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    if (m.fromUser) {
                        Text(m.text, fontSize = 15.sp, modifier = Modifier.widthIn(max = 320.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = .3f), RoundedCornerShape(14.dp)).padding(12.dp))
                    } else if (m.coach) {
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = .14f), RoundedCornerShape(14.dp))
                            .padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("🤖 Koç", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Text(m.text, fontSize = 15.sp, lineHeight = 21.sp)
                            m.related.forEach { r ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SuggestionChip({ send(r.q) }, { Text(r.title ?: r.q, fontSize = 13.sp, maxLines = 2) }, Modifier.weight(1f))
                                    if (STUDY_SUBJECTS.any { it.first == r.cat }) TextButton(onClick = { openStudy(r) }) { Text("📖") }
                                }
                            }
                            if (m.related.isNotEmpty()) OutlinedButton(onClick = { drill(m.related) }) { Text("Bunları kartla çalış") }
                        }
                    } else if (m.hits.isEmpty()) {
                        Text(m.text, fontSize = 15.sp, modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(12.dp))
                    } else {
                        val top = m.hits.first().q
                        Column(Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${top.cat} · ${top.q}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            var full by remember(m) { mutableStateOf(false) }
                            val paras = top.a.split("\n\n")
                            (if (full) paras else paras.take(2)).forEach { Text(it, fontSize = 15.sp, lineHeight = 21.sp) }
                            if (paras.size > 2) TextButton(onClick = { full = !full }, contentPadding = PaddingValues(0.dp)) {
                                Text(if (full) "Daha az göster ▲" else "Devamını oku (${paras.size - 2} paragraf) ▼") }
                            if (top.points.isNotEmpty()) {
                                Text("Anahtar noktalar", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                                top.points.forEach { Text("• $it", fontSize = 14.sp) }
                            }
                            top.code?.let { CodeBox(it) }
                            if (top.calc.isNotEmpty()) {
                                Text("Adım adım hesap örnekleri", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                                top.calc.forEachIndexed { i, c -> CalcBox(c, i + 1) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { speak(top.a) }) { Icon(Icons.Default.VolumeUp, null); Text(" Dinle") }
                                OutlinedButton(onClick = { openCard(top) }) { Text("Kartta aç") }
                            }
                            if (m.hits.size > 1) {
                                Text("İlgili sorular", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                m.hits.drop(1).forEach { h ->
                                    SuggestionChip({ send(h.q.q) }, { Text(h.q.q, fontSize = 13.sp) })
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEach { sg -> SuggestionChip({ send(sg) }, { Text(sg, fontSize = 13.sp) }) }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { v -> if (v.endsWith("\n")) send(v.trim()) else input = v }, Modifier.weight(1f), placeholder = { Text("Kavram ya da soru yaz…") }, maxLines = 4,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send(input) }))
            IconButton(onClick = { send(input) }, enabled = input.isNotBlank()) { Icon(Icons.Default.Send, "Ara") }
            FilledIconButton(onClick = voice, Modifier.size(52.dp)) { Icon(Icons.Default.Mic, "Sesli sor") }
        }
    }
}
