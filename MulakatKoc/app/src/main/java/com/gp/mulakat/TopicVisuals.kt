package com.gp.mulakat

/** Akademik konuların görselleri (konu id → çizimler). Örnekler, konu anlatımındaki hesap sorularıyla aynı verileri kullanır. */
val TOPIC_VIZ: Map<String, List<Viz>> = mapOf(
    // ============================================================ ALGORİTMA
    "ak_al1" to listOf(
        Viz.Grid("Akış şeması sembolleri", listOf(
            listOf("Sembol", "Adı", "Anlamı"),
            listOf("⬭", "Oval", "Başla / Bitir"),
            listOf("▭", "Dikdörtgen", "İşlem (atama, hesap)"),
            listOf("◇", "Eşkenar dörtgen", "Karar (koşul)"),
            listOf("▱", "Paralelkenar", "Girdi / Çıktı"))),
        Viz.Flow("Böhm–Jacopini: her algoritma 3 yapıyla yazılır", listOf("Sıra\n(adım adım)", "Seçim\n(if / else)", "Tekrar\n(döngü)"), hi = setOf(0, 1, 2))),
    "ak_al16" to listOf(
        Viz.Bars("Insertion sort değişmezi: yeşil kısım HER ZAMAN sıralı, sarı yerleşecek eleman", listOf(2, 4, 5, 6, 1, 3), hi = setOf(4), done = setOf(0, 1, 2, 3), split = 4),
        Viz.Flow("Döngü değişmeziyle doğruluk ispatı", listOf("Başlangıç\nilk turdan önce doğru", "Koruma\nher tur doğru bırakır", "Sonlanma\nbitince sonuç doğru"), hi = setOf(2))),
    "ak_al2" to listOf(
        Viz.Curves("Büyüme hızları: n büyüdükçe hangisi patlar?"),
        Viz.Grid("n = 1024 için adım sayıları", listOf(
            listOf("log n", "n", "n log n", "n²", "2ⁿ"),
            listOf("10", "1.024", "10.240", "1.048.576", "≈10³⁰⁸")), hi = setOf(1 to 4))),
    "ak_al3" to listOf(
        Viz.Tree("T(n) = 2T(n/2) + n özyineleme ağacı: her seviye toplam n iş, log n seviye", listOf("n", "n/2", "n/2", "n/4", "n/4", "n/4", "n/4"),
            note = mapOf(0 to "= n", 2 to "= n", 6 to "= n")),
        Viz.Grid("Master teoremi: f(n) ile n^(log_b a) yarışı", listOf(
            listOf("Durum", "Kim büyük?", "Sonuç"),
            listOf("1", "n^(log_b a) büyük", "Θ(n^(log_b a))"),
            listOf("2", "Berabere", "Θ(n^(log_b a)·log n)"),
            listOf("3", "f(n) büyük", "Θ(f(n))")), hi = setOf(2 to 2))),
    "ak_al13" to listOf(
        Viz.Side("Dizi dolunca kapasite 2 katına çıkar, eski elemanlar kopyalanır",
            Viz.Cells("kapasite 4 (dolu)", listOf("1", "2", "3", "4")),
            Viz.Cells("kapasite 8", listOf("1", "2", "3", "4", "5", "", "", ""), hi = setOf(4), dim = setOf(5, 6, 7))),
        Viz.Bars("Ekleme maliyetleri (1..9): nadir pahalı adımlar, ortalama sabit", listOf(1, 2, 3, 1, 5, 1, 1, 1, 9), hi = setOf(1, 2, 4, 8))),
    "ak_al14" to listOf(
        Viz.Cells("1. adım: 57 aranıyor, mid = 4 → 34 < 57, sağa git", listOf("3", "8", "15", "21", "34", "42", "57", "63", "77"),
            idx = (0..8).map { "$it" }, hi = setOf(4), ptr = mapOf(0 to "low", 4 to "mid", 8 to "high")),
        Viz.Cells("2. adım: sol yarı atıldı, mid = 6 → bulundu!", listOf("3", "8", "15", "21", "34", "42", "57", "63", "77"),
            idx = (0..8).map { "$it" }, hi = setOf(6), dim = setOf(0, 1, 2, 3, 4), ptr = mapOf(5 to "low", 6 to "mid", 8 to "high"))),
    "ak_al4" to listOf(
        Viz.Flow("Merge sort: böl (aşağı) → birleştir (yukarı)", listOf(
            "[38 27 43 3 9 82 10]", "böl → [38 27 43 3]  [9 82 10]", "böl → [38 27] [43 3] [9 82] [10]",
            "birleştir → [27 38] [3 43] [9 82] [10]", "birleştir → [3 27 38 43]  [9 10 82]", "birleştir → [3 9 10 27 38 43 82]"), hi = setOf(5)),
        Viz.Bars("Lomuto bölümleme sonucu: pivot 4 yerine oturdu (solu ≤ 4, sağı > 4)", listOf(2, 1, 3, 4, 7, 5, 6, 8), hi = setOf(3), done = setOf(0, 1, 2))),
    "ak_al5" to listOf(
        Viz.Tree("3 eleman için karar ağacı: 3! = 6 yaprak ⇒ en az ⌈log₂6⌉ = 3 karşılaştırma",
            listOf("a:b", "b:c", "a:c", "abc", "a:c", "bac", "b:c", null, null, "acb", "cab", null, null, "bca", "cba"),
            hi = setOf(3, 5, 9, 10, 13, 14)),
        Viz.Cells("Counting sort: C[i] = i değerinin adedi (A = 2 5 3 0 2 3 0 3)", listOf("2", "0", "2", "3", "0", "1"),
            idx = listOf("0", "1", "2", "3", "4", "5"), hi = setOf(3))),
    "ak_al6" to listOf(
        Viz.Grid("LCS tablosu: X = ABCB, Y = BDCAB → cevap sağ alt köşe = 3", listOf(
            listOf("", "B", "D", "C", "A", "B"),
            listOf("A", "0", "0", "0", "1", "1"),
            listOf("B", "1", "1", "1", "1", "2"),
            listOf("C", "1", "1", "2", "2", "2"),
            listOf("B", "1", "1", "2", "2", "3")), hi = setOf(2 to 1, 3 to 3, 4 to 5)),
        Viz.Grid("0/1 sırt çantası (W = 5): K[i][c]", listOf(
            listOf("eşya \\ c", "0", "1", "2", "3", "4", "5"),
            listOf("(2,3)", "0", "0", "3", "3", "3", "3"),
            listOf("(3,4)", "0", "0", "3", "4", "4", "7"),
            listOf("(4,5)", "0", "0", "3", "4", "5", "7"),
            listOf("(5,6)", "0", "0", "3", "4", "5", "7")), hi = setOf(4 to 6, 2 to 6))),
    "ak_al7" to listOf(
        Viz.Tree("Huffman ağacı (A:8 B:4 C:2 D:2): sol = 0, sağ = 1", listOf("16", "A:8", "8", null, null, "B:4", "4", null, null, null, null, null, null, "C:2", "D:2"),
            hi = setOf(1, 5, 13, 14), note = mapOf(1 to "0", 5 to "10", 13 to "110", 14 to "111")),
        Viz.Grid("Etkinlik seçimi: en erken BİTENİ al, çakışanı atla", listOf(
            listOf("Etkinlik", "(1,4)", "(3,5)", "(0,6)", "(5,7)", "(8,11)", "(12,16)"),
            listOf("Seçim", "✔", "✘", "✘", "✔", "✔", "✔")), hi = setOf(1 to 1, 1 to 4, 1 to 5, 1 to 6), bad = setOf(1 to 2, 1 to 3))),
    "ak_al12" to listOf(
        Viz.Grid("4-vezir çözümü (2, 4, 1, 3): aynı satır, sütun ve çaprazda vezir yok", listOf(
            listOf("", "♛", "", ""), listOf("", "", "", "♛"), listOf("♛", "", "", ""), listOf("", "", "♛", "")),
            header = false, hi = setOf(0 to 1, 1 to 3, 2 to 0, 3 to 2)),
        Viz.Flow("Geri izleme döngüsü", listOf("Seç\n(bir sonraki aday)", "Kontrol\n(kısıt sağlanıyor mu?)", "İlerle\nya da GERİ DÖN"), hi = setOf(2))),
    "ak_al8" to listOf(
        Viz.Graph("BFS dalgaları (A'dan uzaklık): A → B, C → D, E, F", listOf(
            N("A", .5f, 0f), N("B", .25f, .5f), N("C", .75f, .5f), N("D", .05f, 1f), N("E", .45f, 1f), N("F", .85f, 1f)),
            listOf(E("A", "B", hi = true), E("A", "C", hi = true), E("B", "D", hi = true), E("B", "E", hi = true), E("C", "F", hi = true), E("E", "F")),
            directed = true, hiNodes = setOf("A"), tag = mapOf("A" to "0", "B" to "1", "C" to "1", "D" to "2", "E" to "2", "F" to "2")),
        Viz.Side("Hangi yapı?", Viz.Cells("BFS = kuyruk (FIFO)", listOf("B", "C", "D"), ptr = mapOf(0 to "çık")),
            Viz.Cells("DFS = yığın (LIFO)", listOf("A", "B", "D"), vertical = true, ptr = mapOf(2 to "top")), mid = "vs")),
    "ak_al9" to listOf(
        Viz.Graph("Dijkstra (S'den): yeşil kenarlar en kısa yol ağacı, üstteki sayılar kesin uzaklık", listOf(
            N("S", 0f, .5f), N("A", .45f, 0f), N("B", 1f, 0f), N("C", .45f, 1f), N("D", 1f, 1f)),
            listOf(E("S", "A", "10"), E("S", "C", "5", true), E("C", "A", "3", true), E("A", "B", "1", true), E("C", "D", "2", true),
                E("C", "B", "9"), E("D", "B", "6")), directed = true, hiNodes = setOf("S"),
            tag = mapOf("S" to "0", "A" to "8", "B" to "9", "C" to "5", "D" to "7")),
        Viz.Flow("Gevşetme (relaxation)", listOf("d[u] + w(u,v)", "< d[v] ?", "d[v] güncelle,\nönceki[v] = u"), hi = setOf(2))),
    "ak_al10" to listOf(
        Viz.Graph("Kruskal MST: yeşil kenarlar seçildi, toplam = 1 + 2 + 2 + 5 = 10", listOf(
            N("A", 0f, .15f), N("B", .5f, 0f), N("C", .3f, .85f), N("D", .8f, .7f), N("E", 1f, .05f)),
            listOf(E("A", "B", "4"), E("A", "C", "1", true), E("B", "C", "2", true), E("B", "D", "5", true), E("C", "D", "8"),
                E("D", "E", "2", true), E("B", "E", "6"))),
        Viz.Grid("Kruskal adımları (ağırlık sırasıyla)", listOf(
            listOf("AC 1", "BC 2", "DE 2", "AB 4", "BD 5"), listOf("✔ al", "✔ al", "✔ al", "✘ döngü", "✔ al")),
            hi = setOf(1 to 0, 1 to 1, 1 to 2, 1 to 4), bad = setOf(1 to 3))),
    "ak_al15" to listOf(
        Viz.Grid("KMP önek tablosu: P = ABABACA", listOf(
            listOf("i", "0", "1", "2", "3", "4", "5", "6"),
            listOf("P[i]", "A", "B", "A", "B", "A", "C", "A"),
            listOf("π[i]", "0", "0", "1", "2", "3", "0", "1")), hi = setOf(2 to 4)),
        Viz.Flow("Rabin–Karp", listOf("Desen hash'i", "Kayan pencere hash'i\n(O(1) güncelle)", "Hash eşit → harf harf doğrula"), hi = setOf(2))),
    "ak_al11" to listOf(
        Viz.Layers("Karmaşıklık sınıfları (P ≠ NP varsayımıyla)", listOf("NP-zor", "NP", "NP-tam (NP ∩ NP-zor)", "P")),
        Viz.Flow("Yeni X probleminin NP-tam olduğunu göstermek", listOf("X ∈ NP\n(sertifika polinomda doğrulanır)", "Bilinen NP-tam\n(ör. SAT)", "≤p indirge → X"), hi = setOf(2))),

    // ============================================================ VERİ YAPILARI
    "ak_ds1" to listOf(
        Viz.Grid("Veri yapılarının sınıflandırılması", listOf(
            listOf("Doğrusal", "Doğrusal olmayan"),
            listOf("Dizi", "Ağaç"), listOf("Bağlı liste", "Graf"), listOf("Yığın / Kuyruk", "Heap, Trie"))),
        Viz.Flow("ADT → veri yapısı", listOf("ADT\nNE yapar?\npush, pop", "Veri yapısı\nNASIL yapar?\ndizi / liste", "Kod\nC, Java…"), hi = setOf(0))),
    "ak_ds2" to listOf(
        Viz.Grid("A[3][4] matrisi: A[1][2] nerede?", listOf(
            listOf("", "j=0", "j=1", "j=2", "j=3"),
            listOf("i=0", "0", "1", "2", "3"), listOf("i=1", "4", "5", "6", "7"), listOf("i=2", "8", "9", "10", "11")), hi = setOf(2 to 3)),
        Viz.Cells("Satır öncelikli bellekte: önünde 1·4 + 2 = 6 eleman ⇒ B + 6·w", (0..11).map { "$it" },
            idx = listOf("00", "01", "02", "03", "10", "11", "12", "13", "20", "21", "22", "23"), hi = setOf(6), ptr = mapOf(0 to "B"))),
    "ak_ds3" to listOf(
        Viz.Cells("Tek yönlü bağlı liste", listOf("10", "20", "30", "40"), linked = true, ptr = mapOf(0 to "head")),
        Viz.Cells("10'dan sonra 15 eklendi: önce 15→20, sonra 10→15", listOf("10", "15", "20", "30"), linked = true, hi = setOf(1), ptr = mapOf(0 to "p", 1 to "yeni"))),
    "ak_ds4" to listOf(
        Viz.Grid("Postfix değerlendirme: 5 3 2 * + 4 −", listOf(
            listOf("Okunan", "5", "3", "2", "*", "+", "4", "−"),
            listOf("Yığın", "5", "5 3", "5 3 2", "5 6", "11", "11 4", "7")), hi = setOf(1 to 7)),
        Viz.Cells("Yığın (LIFO): son giren ilk çıkar", listOf("5", "6"), vertical = true, hi = setOf(1), ptr = mapOf(1 to "top"))),
    "ak_ds5" to listOf(
        Viz.Cells("Dairesel kuyruk N = 8: front = 2, rear = 0 (başa sardı), 6 eleman", listOf("H", "", "", "C", "D", "E", "F", "G"),
            hi = setOf(0, 3, 4, 5, 6, 7), dim = setOf(1, 2), ptr = mapOf(2 to "front", 0 to "rear"), circular = true),
        Viz.Grid("Formüller", listOf(
            listOf("İşlem", "Formül"), listOf("İlerle", "(i + 1) mod N"), listOf("Boş", "front == rear"),
            listOf("Dolu", "(rear + 1) mod N == front"), listOf("Eleman sayısı", "(rear − front + N) mod N")))),
    "ak_ds13" to listOf(
        Viz.Tree("fib(4) çağrı ağacı: kırmızılar TEKRAR hesaplanan alt problemler", listOf("f4", "f3", "f2", "f2", "f1", "f1", "f0", "f1", "f0"),
            bad = setOf(2, 3)),
        Viz.Cells("fact(4) çağrı yığını: en üstteki önce biter", listOf("fact(4)", "fact(3)", "fact(2)", "fact(1)"), vertical = true, hi = setOf(3), ptr = mapOf(3 to "top"))),
    "ak_ds6" to listOf(
        Viz.Tree("Örnek ikili ağaç", listOf("A", "B", "C", "D", "E", "F", "G")),
        Viz.Grid("Dolaşmalar: kökün yeri adı verir", listOf(
            listOf("Ad", "Sıra", "Sonuç"),
            listOf("Preorder", "Kök-Sol-Sağ", "A B D E C F G"),
            listOf("Inorder", "Sol-Kök-Sağ", "D B E A F C G"),
            listOf("Postorder", "Sol-Sağ-Kök", "D E B F G C A")))),
    "ak_ds7" to listOf(
        Viz.Tree("BST (50, 30, 70, 20, 40, 60, 80): 40 araması → 50 → 30 → 40", listOf("50", "30", "70", "20", "40", "60", "80"), hi = setOf(0, 1, 4)),
        Viz.Side("50 silinir: yerine inorder ardılı (sağın en solu) 60 gelir",
            Viz.Tree("önce", listOf("50", "30", "70", "20", "40", "60", "80"), bad = setOf(0), hi = setOf(5)),
            Viz.Tree("sonra", listOf("60", "30", "70", "20", "40", null, "80"), hi = setOf(0)))),
    "ak_ds8" to listOf(
        Viz.Side("RR durumu (10, 20, 30): sola tek rotasyon",
            Viz.Tree("bf = −2", listOf("10", null, "20", null, null, null, "30"), bad = setOf(0), note = mapOf(0 to "−2")),
            Viz.Tree("dengeli", listOf("20", "10", "30"), hi = setOf(0))),
        Viz.Side("LR zikzak (50, 20, 30): çift rotasyon",
            Viz.Tree("bf = +2", listOf("50", "20", null, null, "30"), bad = setOf(0), note = mapOf(0 to "+2")),
            Viz.Tree("dengeli", listOf("30", "20", "50"), hi = setOf(0)))),
    "ak_ds9" to listOf(
        Viz.MultiTree("m = 3 B-ağacı (10…70 eklendi): tüm yapraklar aynı seviyede", listOf(listOf("40"), listOf("20", "60"), listOf("10", "30", "50", "70")),
            listOf(listOf(0, 1), listOf(0, 1), listOf(2, 3)), hi = setOf("40")),
        Viz.Flow("Taşma (split): ortanca yukarı çıkar", listOf("[50 60 70]\ntaştı", "60 ebeveyne", "[50]  [70]\niki düğüm"), hi = setOf(1))),
    "ak_ds10" to listOf(
        Viz.Tree("Max-heap: her ebeveyn çocuklarından büyük", listOf("16", "14", "10", "8", "7", "9", "3", "2", "4", "1"), hi = setOf(0)),
        Viz.Cells("Aynı heap dizide: i'nin çocukları 2i+1, 2i+2; ebeveyni ⌊(i−1)/2⌋", listOf("16", "14", "10", "8", "7", "9", "3", "2", "4", "1"),
            idx = (0..9).map { "$it" }, hi = setOf(1, 3, 4), ptr = mapOf(1 to "i", 3 to "2i+1", 4 to "2i+2"))),
    "ak_ds11" to listOf(
        Viz.Cells("Doğrusal sondalama (m = 11): 11, 24, 33 kaydı → birincil kümelenme", listOf("22", "1", "13", "11", "24", "33", "", "", "", "", ""),
            idx = (0..10).map { "$it" }, hi = setOf(3, 4, 5), dim = setOf(6, 7, 8, 9, 10)),
        Viz.Cells("Çift hash: aynı anahtarlar daha dağınık", listOf("22", "1", "13", "11", "33", "", "24", "", "", "", ""),
            idx = (0..10).map { "$it" }, hi = setOf(3, 4, 6), dim = setOf(5, 7, 8, 9, 10)),
        Viz.Grid("Ayrı zincirleme (h = k mod 5): çakışanlar aynı gözde listede", listOf(
            listOf("Göz", "Zincir"), listOf("0", "10 → 25"), listOf("2", "7 → 12 → 22"), listOf("3", "3")))),
    "ak_ds12" to listOf(
        Viz.Graph("Yönsüz graf (4 düğüm, 5 kenar): dereceler toplamı 10 = 2E", listOf(
            N("1", 0f, 0f), N("2", 1f, 0f), N("3", 0f, 1f), N("4", 1f, 1f)),
            listOf(E("1", "2"), E("1", "3"), E("2", "3"), E("2", "4"), E("3", "4")),
            tag = mapOf("1" to "d=2", "2" to "d=3", "3" to "d=3", "4" to "d=2")),
        Viz.Side("İki gösterim",
            Viz.Grid("Komşuluk matrisi (V²)", listOf(
                listOf("", "1", "2", "3", "4"), listOf("1", "0", "1", "1", "0"), listOf("2", "1", "0", "1", "1"),
                listOf("3", "1", "1", "0", "1"), listOf("4", "0", "1", "1", "0"))),
            Viz.Grid("Komşuluk listesi (V + 2E)", listOf(listOf("Düğüm", "Komşular"), listOf("1", "2, 3"), listOf("2", "1, 3, 4"), listOf("3", "1, 2, 4"), listOf("4", "2, 3"))), mid = "|")),
    "ak_ds14" to listOf(
        Viz.Graph("Union-Find: oklar ebeveyni gösterir; kök = küme temsilcisi", listOf(
            N("0", .15f, 0f), N("1", 0f, 1f), N("2", .3f, 1f), N("3", .3f, .5f), N("4", .8f, 0f), N("5", .8f, 1f)),
            listOf(E("1", "0"), E("3", "0"), E("2", "3"), E("5", "4")), directed = true, hiNodes = setOf("0", "4"),
            tag = mapOf("0" to "kök", "4" to "kök")),
        Viz.Grid("Seyrek matris üçlü gösterimi (ilk satır: boyut ve eleman sayısı)", listOf(
            listOf("Satır", "Sütun", "Değer"), listOf("6", "6", "3"), listOf("0", "2", "5"), listOf("3", "1", "8"), listOf("5", "4", "−2")), hi = setOf(1 to 0, 1 to 1, 1 to 2))),

    // ============================================================ VERİTABANI
    "ak_db1" to listOf(
        Viz.Layers("ANSI/SPARC üç seviyeli mimari", listOf("DIŞ seviye: kullanıcı görünümleri (view)", "↕ mantıksal veri bağımsızlığı",
            "KAVRAMSAL seviye: tüm şema (tablolar, ilişkiler)", "↕ fiziksel veri bağımsızlığı", "İÇ seviye: dosyalar, indeksler, bloklar"), nested = false)),
    "ak_db15" to listOf(
        Viz.Flow("Veritabanı tasarım aşamaları", listOf("Gereksinim analizi\n(ne lazım?)", "Kavramsal tasarım\n(ER diyagramı)",
            "Mantıksal tasarım\n(tablolar, normalizasyon)", "Fiziksel tasarım\n(indeks, depolama)"), hi = setOf(1)),
        Viz.Grid("Veri modelleri", listOf(listOf("Model", "Yapı", "İpucu"),
            listOf("Hiyerarşik", "Ağaç", "Tek ebeveyn"), listOf("Ağ", "Graf", "Çok ebeveyn"),
            listOf("İlişkisel", "Tablo", "SQL, anahtarlar"), listOf("Nesne", "Sınıf", "Kalıtım")))),
    "ak_db2" to listOf(
        Viz.Graph("ER: Öğrenci —(M) kayıt (N)— Ders; Not ilişkinin niteliği", listOf(
            N("Öğrenci", 0f, .6f), N("kayıt", .5f, .6f), N("Ders", 1f, .6f), N("Not", .5f, 0f)),
            listOf(E("Öğrenci", "kayıt", "M"), E("kayıt", "Ders", "N"), E("kayıt", "Not")), hiNodes = setOf("kayıt")),
        Viz.Grid("ER sembolleri", listOf(listOf("Sembol", "Anlamı"),
            listOf("▭ / ▭▭ (çift)", "Varlık / zayıf varlık"), listOf("◇ / ◇◇ (çift)", "İlişki / tanımlayıcı ilişki"),
            listOf("⬭ altı çizili", "Anahtar nitelik"), listOf("⬭ çift çizgi", "Çok değerli nitelik"), listOf("⬭ kesikli", "Türetilmiş nitelik")))),
    "ak_db3" to listOf(
        Viz.Grid("ER → tablolar (🔑 PK, → FK)", listOf(listOf("Tablo", "Sütunlar"),
            listOf("BÖLÜM", "BolNo🔑, Ad"), listOf("ÖĞRENCİ", "OgrNo🔑, Ad, BolNo→"), listOf("DERS", "DersKod🔑, Ad"),
            listOf("KAYIT (M:N)", "OgrNo🔑→, DersKod🔑→, Not")), hi = setOf(4 to 0, 4 to 1, 2 to 1)),
        Viz.Grid("Dönüşüm kuralları", listOf(listOf("ER öğesi", "İlişkisel karşılığı"),
            listOf("Varlık", "Tablo"), listOf("1:N", "N tarafına FK"), listOf("M:N", "Ara tablo (2 FK = PK)"),
            listOf("1:1", "Tam katılımlı tarafa FK"), listOf("Çok değerli nitelik", "Ayrı tablo")))),
    "ak_db4" to listOf(
        Viz.Grid("İlişki = tablo: derece 3 (sütun), kardinalite 3 (satır)", listOf(
            listOf("OgrNo 🔑", "Ad", "BolNo →"), listOf("1", "Ali", "10"), listOf("2", "Ayşe", "20"), listOf("3", "Can", "10")),
            hi = setOf(1 to 0, 2 to 0, 3 to 0)),
        Viz.Layers("Anahtar hiyerarşisi", listOf("Süper anahtar (benzersiz kılan her küme)", "Aday anahtar (minimal)", "Birincil anahtar (seçilen)"))),
    "ak_db5" to listOf(
        Viz.Grid("İlişkisel cebir işlemleri", listOf(listOf("Sembol", "Ad", "SQL karşılığı"),
            listOf("σ", "Seçme (satır)", "WHERE"), listOf("π", "İzdüşüm (sütun)", "SELECT DISTINCT"),
            listOf("× / ⋈", "Çarpım / Join", "CROSS JOIN / JOIN"), listOf("∪ ∩ −", "Küme işlemleri", "UNION, INTERSECT, EXCEPT"),
            listOf("÷", "Bölme", "'hepsini alan' (NOT EXISTS)"))),
        Viz.Side("σ yatay keser, π dikey keser",
            Viz.Grid("σ Bolum='BM'", listOf(listOf("No", "Ad", "Bolum"), listOf("1", "Ali", "BM"), listOf("2", "Ayşe", "EE"), listOf("3", "Can", "BM")),
                hi = setOf(1 to 0, 1 to 1, 1 to 2, 3 to 0, 3 to 1, 3 to 2)),
            Viz.Grid("π Bolum", listOf(listOf("No", "Ad", "Bolum"), listOf("1", "Ali", "BM"), listOf("2", "Ayşe", "EE"), listOf("3", "Can", "BM")),
                hi = setOf(1 to 2, 2 to 2, 3 to 2)), mid = "")),
    "ak_db6" to listOf(
        Viz.Flow("A⁺ hesabı: F = {A→BC, CD→E, B→D, E→A}", listOf("{A}", "A→BC ⇒ {A, B, C}", "B→D ⇒ {A, B, C, D}", "CD→E ⇒ {A, B, C, D, E}", "Değişmedi → dur (F yok ⇒ A anahtar değil)"), hi = setOf(4)),
        Viz.Grid("Armstrong aksiyomları", listOf(listOf("Kural", "İfade"),
            listOf("Yansıma", "Y ⊆ X ⇒ X → Y"), listOf("Artırma", "X → Y ⇒ XZ → YZ"), listOf("Geçişlilik", "X → Y, Y → Z ⇒ X → Z")))),
    "ak_db7" to listOf(
        Viz.Layers("Her normal form bir öncekini kapsar (iç içe)", listOf("1NF: atomik değerler", "2NF: kısmi bağımlılık yok", "3NF: geçişli bağımlılık yok", "BCNF: her FB solu süper anahtar", "4NF")),
        Viz.Side("2NF ayrıştırması",
            Viz.Grid("NOTLAR (1NF)", listOf(listOf("OgrNo", "DersKod", "OgrAd", "Not"), listOf("1", "BM1", "Ali", "80"), listOf("1", "BM2", "Ali", "70")),
                bad = setOf(1 to 2, 2 to 2)),
            Viz.Grid("ÖĞRENCİ + NOT", listOf(listOf("OgrNo", "OgrAd", "|", "Not"), listOf("1", "Ali", "|", "80"), listOf("", "", "|", "70")),
                hi = setOf(1 to 1)))),
    "ak_db8" to listOf(
        Viz.Flow("SQL mantıksal çalışma sırası (FWGHSO)", listOf("FROM / JOIN", "WHERE (satır süz)", "GROUP BY", "HAVING (grup süz)", "SELECT", "ORDER BY"), hi = setOf(1, 3)),
        Viz.Grid("SQL alt dilleri", listOf(listOf("Dil", "Komutlar"),
            listOf("DDL", "CREATE, ALTER, DROP, TRUNCATE"), listOf("DML", "SELECT, INSERT, UPDATE, DELETE"),
            listOf("DCL", "GRANT, REVOKE"), listOf("TCL", "COMMIT, ROLLBACK, SAVEPOINT")))),
    "ak_db13" to listOf(
        Viz.Flow("AFTER INSERT tetikleyicisi: stok 50 → 15", listOf("INSERT sipariş (5)\nstok 45", "INSERT sipariş (10)\nstok 35", "INSERT sipariş (20)\nstok 15"), hi = setOf(2)),
        Viz.Grid("Karşılaştırma", listOf(listOf("", "View", "Procedure", "Trigger"),
            listOf("Veri saklar?", "Hayır", "Hayır", "Hayır"), listOf("Nasıl çalışır?", "Sorguda", "CALL ile", "Olayla (otomatik)"),
            listOf("Parametre", "Yok", "Var", "Yok (NEW/OLD)")))),
    "ak_db9" to listOf(
        Viz.Grid("Çizelge S: zaman soldan sağa", listOf(listOf("", "t1", "t2", "t3", "t4", "t5"),
            listOf("T1", "r(X)", "", "", "r(Y)", "w(Y)"), listOf("T2", "", "r(Y)", "w(X)", "", "")),
            bad = setOf(1 to 1, 2 to 3, 2 to 2, 1 to 5)),
        Viz.Graph("Öncelik grafı: T1 → T2 (X) ve T2 → T1 (Y) ⇒ DÖNGÜ", listOf(N("T1", 0f, .5f), N("T2", 1f, .5f)),
            listOf(E("T1", "T2", "X"), E("T2", "T1", "Y")), directed = true),
        Viz.Grid("Kilit uyumluluğu", listOf(listOf("", "S (paylaşımlı)", "X (özel)"), listOf("S", "✔", "✘"), listOf("X", "✘", "✘")),
            hi = setOf(1 to 1), bad = setOf(1 to 2, 2 to 1, 2 to 2))),
    "ak_db10" to listOf(
        Viz.Grid("Log ve çöküş: kim REDO, kim UNDO?", listOf(listOf("Log kaydı", "Karar"),
            listOf("[start T1] [write T1 A] [commit T1]", "—"), listOf("[checkpoint]", "buradan sonrası işlenir"),
            listOf("[start T3] [write T2 B]", ""), listOf("[write T3 C] [commit T2]", ""), listOf("💥 ÇÖKÜŞ", ""),
            listOf("T2 (commit var)", "REDO: B = 15"), listOf("T3 (commit yok)", "UNDO: C = 7")), hi = setOf(6 to 1), bad = setOf(7 to 1, 5 to 0)),
        Viz.Flow("WAL kuralı", listOf("Log kaydı diske", "Sonra veri sayfası diske", "Commit'ten önce tüm log diske"), hi = setOf(0))),
    "ak_db11" to listOf(
        Viz.Flow("Blok erişimi hesabı (r = 30.000, R = 100, B = 1024)", listOf("bfr = ⌊1024/100⌋ = 10", "b = 30.000 / 10 = 3000 blok",
            "Tarama: 1500  |  İkili: ⌈log₂3000⌉ = 12", "İndeks: 45 blok ⇒ ⌈log₂45⌉ + 1 = 7"), hi = setOf(3), vertical = true),
        Viz.Side("Yoğun vs seyrek indeks",
            Viz.Grid("Yoğun: her kayıt", listOf(listOf("Anahtar"), listOf("10"), listOf("20"), listOf("30"), listOf("40"))),
            Viz.Grid("Seyrek: her blok", listOf(listOf("Anahtar"), listOf("10 (blok 1)"), listOf("30 (blok 2)"))), mid = "vs")),
    "ak_db12" to listOf(
        Viz.Flow("Sorgu ağacı (aşağıdan yukarı): σ aşağı itildi", listOf("π Ad, DersAd", "⋈ OgrNo", "σ Bolum='BM' (ÖĞRENCİ)  ⟵ önce süz", "ÖĞRENCİ  |  KAYIT"), hi = setOf(2), vertical = true),
        Viz.Grid("Join maliyetleri (bR = 100, bS = 500)", listOf(listOf("Yöntem", "Maliyet"),
            listOf("Blok iç içe (R dışta)", "100 + 100·500 = 50.100"), listOf("Blok iç içe (S dışta)", "500 + 500·100 = 50.500"),
            listOf("Sort-merge (sıralı)", "100 + 500 = 600"), listOf("Hash join", "≈ 3·(100 + 500) = 1.800")), hi = setOf(1 to 1, 3 to 1), bad = setOf(2 to 1))),
    "ak_db14" to listOf(
        Viz.Side("Parçalama",
            Viz.Grid("Yatay (σ): satırları böl", listOf(listOf("No", "Şehir"), listOf("1", "Ankara"), listOf("2", "İzmir"), listOf("3", "Ankara")),
                hi = setOf(1 to 0, 1 to 1, 3 to 0, 3 to 1)),
            Viz.Grid("Dikey (π): sütunları böl", listOf(listOf("No", "Ad", "Maaş"), listOf("1", "Ali", "…"), listOf("2", "Ayşe", "…")),
                hi = setOf(0 to 0, 1 to 0, 2 to 0, 0 to 2, 1 to 2, 2 to 2)), mid = "|"),
        Viz.Flow("İki aşamalı onay (2PC)", listOf("1. PREPARE\n(hazır mısın?)", "Katılımcılar\nOY verir", "2. Hepsi EVET → COMMIT\nbiri HAYIR → ABORT"), hi = setOf(2))),
)
