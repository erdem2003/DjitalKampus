package com.bitirmeprojesi.universitynet.ui.meeting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bitirmeprojesi.universitynet.R
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryContentDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryDto
// FEAT-B-MODERN — Figma "B · Özet" (91:2 / 112:2) marka tokenları: AI şeridi + boş durum
// artık jenerik ikon değil proje maskotu kullanıyor; renkler ui/theme/Color.kt'ten.
import com.bitirmeprojesi.universitynet.ui.theme.BrandContainer
import com.bitirmeprojesi.universitynet.ui.theme.BrandDeep
import com.bitirmeprojesi.universitynet.ui.theme.CoralContainer
import com.bitirmeprojesi.universitynet.ui.theme.OnCoralContainer

/**
 * Ders özeti ekranı — aynı ekran iki farklı role hizmet ediyor.
 *
 *   ÖĞRENCİ  : yalnız okur, ve yalnız ONAYLANMIŞ özeti görebilir. Taslak varsa sunucu
 *              404 döner, ekran "henüz hazır değil" der. Onaylanmamış bir metnin
 *              varlığını öğrenmesi bile öğretmene baskı olurdu.
 *   ÖĞRETMEN : taslağı görür, DÜZELTİR, sonra onaylar. Düzeltme kısmı süs değil:
 *              özet transkriptten üretiliyor ve transkript yanılıyor ("Whisper" →
 *              "WeSpray"). Model bunu bilerek düzeltmiyor (uydurmasın diye), yani
 *              düzeltmesi gereken taraf insan.
 *
 * "Yapay zekâ üretti" uyarısı SUNUCUDAN GELMEZ — bu ekran yazar. Sunucu arayüz metni
 * tutmaz (last_message_media_kind kararının aynısı); dil/ifade değişince backend
 * sürümlemek gerekmesin.
 */
@Composable
fun OzetEkrani(
    toplanti: MeetingDto,
    ozet: SummaryDto?,
    yukleniyor: Boolean,
    hata: String?,
    yonetici: Boolean,
    duzenliyor: Boolean,
    tampon: SummaryContentDto,
    isleniyor: Boolean,
    onKapat: () -> Unit,
    onDuzenle: () -> Unit,
    onIptal: () -> Unit,
    onKaydet: () -> Unit,
    onOnayla: () -> Unit,
    onOzetMetni: (String) -> Unit,
    onMaddeDegis: (MeetingViewModel.Bolum, Int, String) -> Unit,
    onMaddeEkle: (MeetingViewModel.Bolum) -> Unit,
    onMaddeSil: (MeetingViewModel.Bolum, Int) -> Unit,
) {
    // Düzenleme sırasında geri tuşu ekranı kapatmaz, önce düzenlemeyi iptal eder —
    // yanlışlıkla çıkıp yazdıklarını kaybetmesin.
    BackHandler { if (duzenliyor) onIptal() else onKapat() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (duzenliyor) onIptal() else onKapat() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (duzenliyor) "Özeti düzenle" else "Ders özeti",
                    fontWeight = FontWeight.Bold, fontSize = 18.sp,
                )
                Text(
                    toplanti.title,
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ozet != null && !duzenliyor) DurumRozeti(ozet.taslakMi)
        }

        when {
            yukleniyor -> Kutu { CircularProgressIndicator() }

            hata != null -> Kutu {
                Text(hata, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
            }

            ozet == null -> HenuzYok(yonetici)

            duzenliyor -> DuzenlemeGovdesi(
                tampon = tampon,
                isleniyor = isleniyor,
                onOzetMetni = onOzetMetni,
                onMaddeDegis = onMaddeDegis,
                onMaddeEkle = onMaddeEkle,
                onMaddeSil = onMaddeSil,
                onIptal = onIptal,
                onKaydet = onKaydet,
            )

            else -> OkumaGovdesi(
                ozet = ozet,
                yonetici = yonetici,
                isleniyor = isleniyor,
                onDuzenle = onDuzenle,
                onOnayla = onOnayla,
            )
        }
    }
}

// ── Okuma ────────────────────────────────────────────────────────────────────

@Composable
private fun OkumaGovdesi(
    ozet: SummaryDto,
    yonetici: Boolean,
    isleniyor: Boolean,
    onDuzenle: () -> Unit,
    onOnayla: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { YapayZekaUyarisi(ozet) }

        if (ozet.content.ozet.isNotBlank()) {
            item {
                // FEAT-B-MODERN — Figma "B · Özet" özet kartı: beyaz zemin + radius 14 +
                // yumuşak gölge (NotificationsScreen'deki kart gölgesiyle AYNI ambient/spot
                // tonu — rgba(41,33,89,0.08), marka rengi değil → renk sabiti ihlali sayılmaz).
                Box(
                    Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = Color(0x14292159),
                            spotColor = Color(0x14292159),
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Text(
                        ozet.content.ozet,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp, lineHeight = 22.sp,
                    )
                }
            }
        }

        // Sıra ÖNEM sırası: derse katılamayan öğrenci en üstteki iki bölüm için
        // geliyor. Konu başlıkları en altta çünkü onları ders programından da öğrenir.
        maddeBolumu("Yapılacaklar ve duyurular", ozet.content.gorevler)
        maddeBolumu("Sorulan sorular", ozet.content.sorular)
        maddeBolumu("Önemli noktalar", ozet.content.onemliNoktalar)
        maddeBolumu("İşlenen konular", ozet.content.konular)

        if (ozet.content.bosMu) {
            item {
                Text(
                    "Bu derste özetlenecek bir konuşma bulunamadı.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Öğretmenin eylemleri EN ALTTA: önce metni okusun, sonra karar versin.
        if (yonetici && ozet.taslakMi) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Bu özeti yalnız sen görüyorsun. Onayladığında dersteki " +
                            "öğrencilere bildirim gider ve özeti görebilirler.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // FEAT-B-MODERN — "Düzelt": outlined, kenarlık marka moru (Brand),
                        // dolgu yok — ikincil eylem. Figma spec: 1.5dp kenarlık, radius 14.
                        OutlinedButton(
                            onClick = onDuzenle,
                            enabled = !isleniyor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Düzelt")
                        }
                        Button(
                            onClick = onOnayla,
                            enabled = !isleniyor,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isleniyor) {
                                CircularProgressIndicator(
                                    Modifier.size(18.dp), strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Onayla ve yayınla")
                            }
                        }
                    }
                }
            }
        }

        item { Column(Modifier.padding(bottom = 24.dp)) {} }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.maddeBolumu(
    baslik: String,
    maddeler: List<String>,
) {
    if (maddeler.isEmpty()) return
    item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(baslik, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            maddeler.forEach { m ->
                Row(Modifier.fillMaxWidth()) {
                    Text("•  ", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                    Text(m, fontSize = 14.5.sp, lineHeight = 21.sp)
                }
            }
        }
    }
}

/**
 * Metnin nereden geldiğini söyleyen şerit. Öğretmen HANGİ MODELİN ürettiğini görmeden
 * onaylamamalı; öğrenci de okuduğu şeyin insan eliyle yazılmadığını bilmeli.
 *
 * FEAT-B-MODERN — Figma "B · Özet" (91:2): jenerik AutoAwesome ikonu YERİNE proje maskotu.
 * Zemin mora çevrildi (BrandContainer, eskiden teal secondaryContainer'dı — bu şerit özetin
 * KENDİSİ değil kaynağı hakkında bilgi verdiği için marka rengiyle (Brand/mor) eşleşiyor,
 * teal proje genelinde anket/onay rengi olarak ayrılmış durumda).
 */
@Composable
private fun YapayZekaUyarisi(ozet: SummaryDto) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BrandContainer)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // "Not Al" maskotu — jenerik AI ikonu yerine proje figürü, beyaz zeminli
            // 64dp yuvarlak avatar içinde (MaterialQnaScreen'deki QnaTopBar avatar deseni).
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mascot_not_al),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    "Bu özet ders kaydından yapay zekâ ile çıkarıldı.",
                    fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    color = BrandDeep,
                )
                Text(
                    "${ozet.model} · ${ozet.sourceSegments} konuşma parçası" +
                        if (ozet.taslakMi) "" else " · öğretmen onayladı",
                    fontSize = 11.5.sp,
                    color = BrandDeep.copy(alpha = 0.75f),
                )
            }
        }
    }
}

// ── Düzenleme ────────────────────────────────────────────────────────────────

@Composable
private fun DuzenlemeGovdesi(
    tampon: SummaryContentDto,
    isleniyor: Boolean,
    onOzetMetni: (String) -> Unit,
    onMaddeDegis: (MeetingViewModel.Bolum, Int, String) -> Unit,
    onMaddeEkle: (MeetingViewModel.Bolum) -> Unit,
    onMaddeSil: (MeetingViewModel.Bolum, Int) -> Unit,
    onIptal: () -> Unit,
    onKaydet: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            OutlinedTextField(
                value = tampon.ozet,
                onValueChange = onOzetMetni,
                label = { Text("Genel özet") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                enabled = !isleniyor,
            )
        }

        duzenlenebilirBolum(
            "Yapılacaklar ve duyurular", MeetingViewModel.Bolum.GOREVLER, tampon.gorevler,
            isleniyor, onMaddeDegis, onMaddeEkle, onMaddeSil,
        )
        duzenlenebilirBolum(
            "Sorulan sorular", MeetingViewModel.Bolum.SORULAR, tampon.sorular,
            isleniyor, onMaddeDegis, onMaddeEkle, onMaddeSil,
        )
        duzenlenebilirBolum(
            "Önemli noktalar", MeetingViewModel.Bolum.NOKTALAR, tampon.onemliNoktalar,
            isleniyor, onMaddeDegis, onMaddeEkle, onMaddeSil,
        )
        duzenlenebilirBolum(
            "İşlenen konular", MeetingViewModel.Bolum.KONULAR, tampon.konular,
            isleniyor, onMaddeDegis, onMaddeEkle, onMaddeSil,
        )

        item {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(onClick = onIptal, enabled = !isleniyor) { Text("Vazgeç") }
                Button(onClick = onKaydet, enabled = !isleniyor, modifier = Modifier.weight(1f)) {
                    if (isleniyor) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp), strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Değişiklikleri kaydet")
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.duzenlenebilirBolum(
    baslik: String,
    bolum: MeetingViewModel.Bolum,
    maddeler: List<String>,
    isleniyor: Boolean,
    onDegis: (MeetingViewModel.Bolum, Int, String) -> Unit,
    onEkle: (MeetingViewModel.Bolum) -> Unit,
    onSil: (MeetingViewModel.Bolum, Int) -> Unit,
) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(baslik, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            maddeler.forEachIndexed { i, m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = m,
                        onValueChange = { onDegis(bolum, i, it) },
                        modifier = Modifier.weight(1f),
                        singleLine = false,
                        enabled = !isleniyor,
                    )
                    IconButton(onClick = { onSil(bolum, i) }, enabled = !isleniyor) {
                        Icon(
                            Icons.Filled.Close, contentDescription = "Maddeyi sil",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            TextButton(onClick = { onEkle(bolum) }, enabled = !isleniyor) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Madde ekle")
            }
        }
    }
}

// ── Yardımcı parçalar ────────────────────────────────────────────────────────

@Composable
private fun DurumRozeti(taslak: Boolean) {
    // FEAT-B-MODERN — Figma "B · Özet" (91:2): TASLAK rozeti artık Coral tonunda
    // (CoralContainer/OnCoralContainer, ui/theme/Color.kt tokenı — tertiaryContainer ile
    // aynı değeri taşısa da spec'in kastettiği anlam "dikkat/uyarı" rengi, ders kartlarındaki
    // etkinlik aksanıyla aynı aile). YAYINDA rozeti primaryContainer olarak KALDI (spec gereği).
    val zemin = if (taslak) CoralContainer else MaterialTheme.colorScheme.primaryContainer
    val yazi = if (taslak) OnCoralContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        Modifier
            .background(zemin, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            if (taslak) "TASLAK" else "YAYINDA",
            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = yazi,
        )
    }
}

/**
 * Özet henüz yok. Öğrenci ile öğretmene FARKLI şey yazıyor ve bu bilinçli: öğrenci için
 * "yok" tek bir durum, öğretmen içinse iki farklı durum olabilir (hiç üretilmedi / kendi
 * onaylamadı). Öğretmene ne yapması gerektiğini söylemek gerekiyor.
 *
 * FEAT-B-MODERN — Figma "B · Özet (boş)" (112:2): jenerik HourglassEmpty ikonu YERİNE
 * "Boş" maskotu (uykuda/zzz figürü) — 140×119dp BrandContainer zeminli rounded kutu içinde.
 * Tam ekran beyaz zemin (colorScheme.surface), ortalı içerik.
 */
@Composable
private fun HenuzYok(yonetici: Boolean) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(width = 140.dp, height = 119.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BrandContainer),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mascot_bos),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                "Özet henüz hazır değil",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                if (yonetici) {
                    "Ders kaydı metne çevrildikten sonra özet otomatik üretilir " +
                        "ve burada onayına sunulur."
                } else {
                    "Öğretmen özeti onayladığında burada görünecek."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp),
            )
        }
    }
}

@Composable
private fun Kutu(icerik: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { icerik() }
}
