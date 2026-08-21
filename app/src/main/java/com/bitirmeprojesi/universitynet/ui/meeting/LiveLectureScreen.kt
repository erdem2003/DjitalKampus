package com.bitirmeprojesi.universitynet.ui.meeting

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto

/**
 * NEDEN VAR: dersin canlı oturum sayfası. Ders detayındaki "Canlı ders" kartından açılır.
 * Öğretmen buradan dersi başlatır/bitirir ve yoklamayı görür; öğrenci devam eden derse
 * katılır ve geçmiş oturumları görür.
 *
 * NE YAPIYOR:
 *   • açık oturum varsa büyük "Katıl" kartı, yoksa öğretmene "Dersi başlat"
 *   • geçmiş oturumların listesi (öğretmene yoklama düğmesiyle)
 *   • çağrı başlayınca ekranı uygulamanın kökündeki `AramaKatmani` kaplar
 *
 * İZİNLER BURADA İSTENİYOR, çağrı ekranında değil. Sebep: mikrofon izni reddedilirse
 * kullanıcının bunu ÇAĞRIYA GİRMEDEN öğrenmesi gerekir — yarı açılmış bir çağrı ekranında
 * "izin yok" demek hem kafa karıştırır hem de ön plan servisi yanlış türle başlatılır.
 */
@Composable
fun LiveLectureScreen(
    course: MyCourseDto,
    onBack: () -> Unit,
    // Kök çağrı katmanıyla AYNI örnek (Activity kapsamlı) — ders başlatınca çağrı bu
    // örnekte kurulur, ekranı çizen katman aynı örneğe bakmalı.
    viewModel: MeetingViewModel = aramaViewModel(),
) {
    LaunchedEffect(course.id) { viewModel.load(course.id) }

    // Ders açıldığında el/anket durumunu çek ve canlı olayları dinle; ders kapanınca bırak.
    // `DisposableEffect` yerine `LaunchedEffect(acikId)`: aynı VM Activity kapsamlı, ekran
    // yeniden çizilince ikinci bir dinleyici açılmamalı (VM içinde eski Job iptal ediliyor).
    val acikId = viewModel.acikToplanti?.id
    LaunchedEffect(acikId) {
        if (acikId != null) viewModel.dersIciBasla(acikId) else viewModel.dersIciBitir()
    }

    // ÇAĞRI EKRANI ARTIK BURADA DEĞİL: uygulamanın kökündeki `AramaKatmani` çiziyor.
    // Böylece ders çağrısı da küçültülüp altta uygulama kullanılabiliyor ve aynı ekran
    // iki yerde yeniden çizilmiyor.

    // Özet de öyle: diyalog DEĞİL tam ekran, çünkü öğretmen burada uzun metin
    // düzenliyor — dar bir diyalogda klavye açılınca alan kalmazdı.
    viewModel.ozetToplantisi?.let { m ->
        OzetEkrani(
            toplanti = m,
            ozet = viewModel.ozet,
            yukleniyor = viewModel.ozetYukleniyor,
            hata = viewModel.ozetHatasi,
            yonetici = viewModel.canManage,
            duzenliyor = viewModel.duzenliyor,
            tampon = viewModel.tampon,
            isleniyor = viewModel.ozetIsleniyor,
            onKapat = viewModel::ozetiKapat,
            onDuzenle = viewModel::duzenlemeyeGec,
            onIptal = viewModel::duzenlemeyiIptal,
            onKaydet = viewModel::ozetiKaydet,
            onOnayla = viewModel::ozetiOnayla,
            onOzetMetni = viewModel::ozetMetniDegis,
            onMaddeDegis = viewModel::maddeDegis,
            onMaddeEkle = viewModel::maddeEkle,
            onMaddeSil = viewModel::maddeSil,
        )
        return
    }

    BackHandler { onBack() }

    var baslik by remember { mutableStateOf("") }
    var yoklamaToplantisi by remember { mutableStateOf<MeetingDto?>(null) }
    // İzin verildikten SONRA yapılacak iş (başlat mı katıl mı) burada bekletilir.
    var izinSonrasi by remember { mutableStateOf<(() -> Unit)?>(null) }

    val izinIsteyici = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { sonuc ->
        // Mikrofon ZORUNLU (sessiz katılmanın anlamı yok). Kamera opsiyonel:
        // reddedilse de derse girilir, yalnız görüntü yayınlanamaz.
        if (sonuc[Manifest.permission.RECORD_AUDIO] == true) izinSonrasi?.invoke()
        izinSonrasi = null
    }

    fun izinliCalistir(is_: () -> Unit) {
        izinSonrasi = is_
        val istenecek = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (viewModel.canManage) istenecek += Manifest.permission.CAMERA
        izinIsteyici.launch(istenecek.toTypedArray())
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ── Üst bar ──────────────────────────────────────────────────────────
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "${course.code} · ${course.name}",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text("Canlı ders", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        viewModel.error?.let { msg ->
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        msg, color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::hatayiTemizle) { Text("Kapat") }
                }
            }
        }

        val acik = viewModel.acikToplanti
        val gecmis = viewModel.meetings.filterNot { it.acikMi }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Devam eden ders ──────────────────────────────────────────────
            item {
                if (acik != null) {
                    CanliKart(
                        toplanti = acik,
                        yonetici = viewModel.canManage,
                        onKatil = { izinliCalistir { viewModel.katil(acik) } },
                        onBitir = { viewModel.bitir(acik.id, course.id) },
                    )
                } else if (viewModel.canManage) {
                    BaslatKarti(
                        baslik = baslik,
                        onBaslikChange = { baslik = it },
                        yukleniyor = viewModel.loading,
                        onBaslat = { izinliCalistir { viewModel.baslatVeKatil(course.id, baslik) } },
                    )
                } else {
                    BosDurum()
                }
            }

            // ── Ders içi etkileşim (Blok 6) ─────────────────────────────────
            // Yalnız ders AÇIKKEN anlamlı: el kaldırmak "şu an söz istiyorum" demek.
            if (acik != null) {
                item {
                    DersIciPanel(viewModel = viewModel, meetingId = acik.id)
                }
            }

            if (gecmis.isNotEmpty()) {
                item {
                    Text(
                        "Geçmiş oturumlar",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(gecmis, key = { it.id }) { m ->
                    GecmisSatiri(
                        toplanti = m,
                        yonetici = viewModel.canManage,
                        onYoklama = { yoklamaToplantisi = m; viewModel.yoklamaYukle(m.id) },
                        onOzet = { viewModel.ozetiAc(m) },
                    )
                }
            }
        }
    }

    yoklamaToplantisi?.let { m ->
        YoklamaDiyalogu(
            toplanti = m,
            satirlar = viewModel.attendance,
            // Ad çözümü ViewModel'de (rehberden). Burada map değil FONKSİYON geçiliyor:
            // rehber ağdan sonradan gelirse Compose yeniden çizince güncel adı okur.
            adCoz = viewModel::ad,
            onKapat = { yoklamaToplantisi = null },
        )
    }
}

// ── Kartlar ──────────────────────────────────────────────────────────────────

@Composable
private fun CanliKart(
    toplanti: MeetingDto,
    yonetici: Boolean,
    onKatil: () -> Unit,
    onBitir: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B7A4B)),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF7CFFB2)))
                Text(
                    "  ŞU AN CANLI", color = Color(0xFF7CFFB2),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                )
            }
            Text(
                toplanti.title,
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Başlangıç: " + saatMetni(toplanti.startedAt),
                color = Color(0xFFCFEFDC), fontSize = 13.sp,
            )
            Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Button(
                    onClick = onKatil,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White, contentColor = Color(0xFF1B7A4B),
                    ),
                ) {
                    Icon(Icons.Filled.VideoCall, contentDescription = null)
                    Text("  Derse katıl", fontWeight = FontWeight.Bold)
                }
                if (yonetici) {
                    OutlinedButton(
                        onClick = onBitir,
                        modifier = Modifier.padding(start = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("Bitir") }
                }
            }
        }
    }
}

@Composable
private fun BaslatKarti(
    baslik: String,
    onBaslikChange: (String) -> Unit,
    yukleniyor: Boolean,
    onBaslat: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("Canlı ders başlat", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Dersi başlattığında derse kayıtlı öğrencilere bildirim gider; " +
                    "uygulaması açık olanlar anında görür.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            OutlinedTextField(
                value = baslik,
                onValueChange = onBaslikChange,
                label = { Text("Konu (isteğe bağlı)") },
                placeholder = { Text("Hafta 5 — Normalizasyon") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onBaslat,
                enabled = !yukleniyor,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ) {
                if (yukleniyor) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Filled.VideoCall, contentDescription = null)
                    Text("  Dersi başlat", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BosDurum() {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.VideoCall, contentDescription = null,
                modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Şu anda canlı ders yok",
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                "Öğretmen dersi başlattığında bildirim alacaksın.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GecmisSatiri(
    toplanti: MeetingDto,
    yonetici: Boolean,
    onYoklama: () -> Unit,
    onOzet: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(toplanti.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    tarihMetni(toplanti.startedAt) + " · " + sureMetni(toplanti),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Özet düğmesi HERKESTE görünür — öğrenci de basar. Özet hazır değilse ya da
            // onaylanmamışsa ekran "henüz hazır değil" der. Düğmeyi gizleseydik öğrenci
            // özetin geleceğini hiç öğrenemezdi; ayrıca gizlemek yetki DEĞİLDİR, gerçek
            // kontrol sunucuda (öğrenciye taslak asla dönmez).
            IconButton(onClick = onOzet) {
                Icon(
                    Icons.Filled.AutoAwesome, contentDescription = "Ders özeti",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (yonetici) {
                OutlinedButton(onClick = onYoklama) {
                    Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Yoklama")
                }
            }
        }
    }
}

@Composable
private fun YoklamaDiyalogu(
    toplanti: MeetingDto,
    satirlar: List<AttendanceRowDto>,
    adCoz: (String) -> String,
    onKapat: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKapat,
        confirmButton = { TextButton(onClick = onKapat) { Text("Kapat") } },
        title = { Text("Yoklama · ${toplanti.title}") },
        text = {
            if (satirlar.isEmpty()) {
                Text("Bu oturuma kimse katılmamış.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(satirlar, key = { it.userId }) { s ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                // Ad meeting-service'ten GELMEZ (o servis kullanıcı adı tutmaz —
                                // servis sınırı). Rehberden istemcide çözülüyor; bulunamazsa
                                // kısa kimliğe düşer.
                                Text(adCoz(s.userId), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "${s.sessionCount} oturum" + if (s.halaBagli) " · hâlâ derste" else "",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(sureBicimle(s.totalSeconds), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    )
}

// ── Biçimlendirme (ekstra bağımlılık yok; ISO metni doğrudan kesiliyor) ───────

private fun saatMetni(iso: String): String =
    iso.substringAfter('T', "").take(5).ifBlank { "—" }

private fun tarihMetni(iso: String): String {
    val g = iso.substringBefore('T')
    val parca = g.split("-")
    if (parca.size != 3) return g
    val aylar = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    val ay = parca[1].toIntOrNull()?.minus(1)?.takeIf { it in aylar.indices }?.let { aylar[it] } ?: parca[1]
    return "${parca[2]} $ay ${saatMetni(iso)}"
}

/** Toplantı süresi: bitmişse başlangıç-bitiş farkı, bitmemişse "—". */
private fun sureMetni(m: MeetingDto): String {
    val bas = m.startedAt.substringAfter('T', "").take(5)
    val bit = m.endedAt?.substringAfter('T', "")?.take(5) ?: return "sürüyor"
    if (bas.length < 5 || bit.length < 5) return "—"
    val d1 = bas.take(2).toIntOrNull()?.times(60)?.plus(bas.takeLast(2).toIntOrNull() ?: 0) ?: return "—"
    val d2 = bit.take(2).toIntOrNull()?.times(60)?.plus(bit.takeLast(2).toIntOrNull() ?: 0) ?: return "—"
    val fark = if (d2 >= d1) d2 - d1 else (24 * 60 - d1) + d2   // gece yarısını aşan ders
    return "$fark dk"
}

private fun sureBicimle(saniye: Int): String {
    val dk = saniye / 60
    return if (dk >= 60) "${dk / 60} sa ${dk % 60} dk" else "$dk dk"
}


// ── Ders içi etkileşim paneli (Blok 6) ───────────────────────────────────────
/**
 * El kaldırma + nabız anketi. Öğrencide "Söz istiyorum" düğmesi ve açık ankete oy;
 * öğretmende kalkık el listesi (ilk kaldıran önce) ve anket açma/kapatma.
 *
 * Anket sonucunda KİMİN ne oy verdiği YOK — sunucu da göndermiyor: sınıfın önünde
 * sorulan bir soruda kişi bazlı sonuç, öğrencinin cevabını ifşa ederdi.
 */
@Composable
private fun DersIciPanel(viewModel: MeetingViewModel, meetingId: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
    ) {
        Text("Ders içi", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))

        // ── El kaldırma ──────────────────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { viewModel.eliDegistir(meetingId) },
                shape = RoundedCornerShape(12.dp),
                colors = if (viewModel.elimKalkik)
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
            ) {
                Icon(Icons.Filled.PanTool, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (viewModel.elimKalkik) "Elimi indir" else "Söz istiyorum")
            }
            Spacer(Modifier.weight(1f))
            if (viewModel.kalkikEller.isNotEmpty()) {
                Text("${viewModel.kalkikEller.size} el kalkık",
                     style = MaterialTheme.typography.labelMedium,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Öğretmen: sıradaki isimler. Sıra adalet meselesi — ilk kaldıran üstte.
        if (viewModel.canManage && viewModel.kalkikEller.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            viewModel.kalkikEller.forEachIndexed { sira, el ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${sira + 1}. ${viewModel.elAdi(el.userId)}",
                         modifier = Modifier.weight(1f),
                         color = MaterialTheme.colorScheme.onSurface)
                    TextButton(onClick = { viewModel.eliIndir(meetingId, el.userId) }) {
                        Text("Söz verdim")
                    }
                }
            }
        }

        // ── Nabız anketi ─────────────────────────────────────────────────────
        val nabiz = viewModel.aktifNabiz
        Spacer(Modifier.height(12.dp))
        if (nabiz == null) {
            if (viewModel.canManage) {
                OutlinedButton(onClick = viewModel::nabizPaneliniAc, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Poll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Nabız anketi aç")
                }
            } else {
                Text("Öğretmen anket açtığında burada görünecek.",
                     style = MaterialTheme.typography.bodySmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(nabiz.question, fontWeight = FontWeight.SemiBold,
                 color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            nabiz.options.forEachIndexed { i, secenek ->
                // Sunucu sayımları JSON nesnesi olarak yolluyor → anahtarlar String.
                val oy = nabiz.sayimlar[i.toString()] ?: 0
                val oran = if (nabiz.toplam > 0) oy.toFloat() / nabiz.toplam else 0f
                val benimki = nabiz.benimOyum == i
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = nabiz.status == "open") { viewModel.nabizOyVer(i) }
                        .background(
                            if (benimki) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row {
                        Text(secenek, modifier = Modifier.weight(1f),
                             fontWeight = if (benimki) FontWeight.SemiBold else FontWeight.Normal,
                             color = MaterialTheme.colorScheme.onSurface)
                        // Öğretmen sayıyı görür; öğrenci yalnız kendi oyunu ve oranı.
                        Text(if (viewModel.canManage) "$oy" else "",
                             style = MaterialTheme.typography.labelMedium,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { oran },
                                            modifier = Modifier.fillMaxWidth().height(3.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${nabiz.toplam} oy", style = MaterialTheme.typography.labelSmall,
                     color = MaterialTheme.colorScheme.onSurfaceVariant,
                     modifier = Modifier.weight(1f))
                if (viewModel.canManage) {
                    TextButton(onClick = viewModel::nabizKapat) { Text("Anketi kapat") }
                }
            }
        }
    }

    if (viewModel.nabizAcikPanel) {
        NabizAcDialog(
            onKapat = viewModel::nabizPaneliniKapat,
            onAc = { soru, secenekler -> viewModel.nabizAc(meetingId, soru, secenekler) },
        )
    }
}

@Composable
private fun NabizAcDialog(onKapat: () -> Unit, onAc: (String, List<String>) -> Unit) {
    var soru by remember { mutableStateOf("") }
    // İki seçenekle başlıyor: nabız anketi hız için var, form doldurmak için değil.
    var secenekler by remember { mutableStateOf(listOf("Evet", "Hayır")) }

    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("Nabız anketi") },
        text = {
            Column {
                OutlinedTextField(
                    value = soru, onValueChange = { soru = it },
                    label = { Text("Soru") }, placeholder = { Text("Anlaşıldı mı?") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                secenekler.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = s,
                            onValueChange = { yeni ->
                                secenekler = secenekler.toMutableList().also { it[i] = yeni }
                            },
                            label = { Text("Seçenek ${i + 1}") },
                            singleLine = true, modifier = Modifier.weight(1f),
                        )
                        if (secenekler.size > 2) {
                            TextButton(onClick = {
                                secenekler = secenekler.filterIndexed { j, _ -> j != i }
                            }) { Text("Sil") }
                        }
                    }
                }
                if (secenekler.size < 6) {
                    TextButton(onClick = { secenekler = secenekler + "" }) { Text("Seçenek ekle") }
                }
            }
        },
        confirmButton = {
            val gecerli = soru.isNotBlank() && secenekler.count { it.isNotBlank() } >= 2
            TextButton(enabled = gecerli,
                       onClick = { onAc(soru, secenekler.filter { it.isNotBlank() }) }) {
                Text("Aç")
            }
        },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
