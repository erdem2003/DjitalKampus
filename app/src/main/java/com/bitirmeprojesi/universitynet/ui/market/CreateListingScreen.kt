package com.bitirmeprojesi.universitynet.ui.market

// FEAT-B-MODERN — 2026-08-24: tasarım yönü "C — Alternatif" (koyu) → "B — Modern" (açık) değişti;
// bu ekran Figma "B · İlan Oluştur" (node 68:105) spesifikasyonuna göre BAŞTAN yazıldı. Eski
// TASARIM-C sürümü (koyu, `MarketScreen.kt`'nin paylaşılan `pazarAlanRenkleri()`/`PazarAlanEtiketi()`
// yardımcılarını kullanan) tamamen kaldırıldı — bu ekranda artık kendi "etiket + kenarlıklı kutu"
// bileşenleri var (aşağıda `FormLabel`/`FormTextField`/`FormSelector`), çünkü Figma B'de BAŞLIK
// alanı diğerlerinden FARKLI (kalın mor kenarlık) — paylaşılan tek renk seti bunu ifade edemezdi.
// State/mantık YİNE `MarketViewModel`'de; bu turda da yalnız görünüm değişti, VM'e DOKUNULMADI.
//
// NOT (backend sınırı — bilinçli sapma, C turunda da aynıydı): Figma'daki "DURUM" (Yeni gibi/
// İyi durumda/Kullanılmış) çip bölümü UYGULANMADI — `MarketDtos.kt`'de böyle bir alan yok, sahte
// state icat edilmedi.

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bitirmeprojesi.universitynet.data.network.dto.CategoryDto
import com.bitirmeprojesi.universitynet.data.network.dto.MyCourseDto

@Composable
fun CreateListingScreen(vm: MarketViewModel) {
    // FEAT-B-MODERN — kimlikler İngilizce (proje kuralı); ekrandaki metinler Türkçe kalıyor.
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Int?>(null) }
    var courseId by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let { vm.fotoEkle(it) } }

    val isValid = title.trim().length >= 3 && categoryId != null

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Üst bar — Figma: düz BEYAZ zemin, ortada "İlan Ver" (15sp Bold koyu), solda geri ok.
        Box(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 6.dp),
        ) {
            IconButton(
                onClick = vm::olusturmayiKapat,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri",
                     tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                "İlan Ver",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))

            // ── Fotoğraf seçici — 3+ kare, 84×84, radius 14 (Figma) ──
            FormLabel("FOTOĞRAFLAR (EN FAZLA 5)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(vm.bekleyenFotolar) { uri ->
                    PhotoSlot(uri = uri, onRemove = { vm.fotoCikar(uri) })
                }
                if (vm.bekleyenFotolar.size < 5) {
                    item { AddPhotoSlot(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) }
                }
            }

            Spacer(Modifier.height(20.dp))
            FormTextField(
                label = "BAŞLIK",
                value = title,
                onValueChange = { title = it },
                placeholder = "Ne satıyorsun?",
                emphasized = true, // Figma: kalın mor kenarlık — tek "odaklanmış/dolu" alan.
            )

            Spacer(Modifier.height(14.dp))
            FormTextField(
                label = "AÇIKLAMA",
                value = description,
                onValueChange = { description = it },
                placeholder = "Ürün hakkında ayrıntı ver",
                minLines = 3,
                minHeight = 70.dp,
            )

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FormTextField(
                    label = "FİYAT (₺)",
                    value = price,
                    onValueChange = { price = it },
                    placeholder = "Boş bırakırsan ücretsiz",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                CategorySelector(
                    categories = vm.kategoriler,
                    selectedId = categoryId,
                    onSelect = { categoryId = it },
                    modifier = Modifier.weight(1f),
                )
            }

            // Ders bağlantısı İSTEĞE BAĞLI: kalem/silgi gibi ilanlarda "Yok" seçili kalır.
            if (vm.derslerim.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                CourseSelector(
                    courses = vm.derslerim,
                    selectedId = courseId,
                    onSelect = { courseId = it },
                )
            }

            vm.hata?.let {
                Spacer(Modifier.height(14.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    categoryId?.let { vm.ilanOlustur(it, title, description, price, courseId) {} }
                },
                enabled = isValid && !vm.gonderiliyor,
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (vm.gonderiliyor) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp), strokeWidth = 2.dp,
                    )
                } else {
                    Text("İlanı Yayımla", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ── Fotoğraf kareleri ───────────────────────────────────────────────────────

/** Dolu foto karesi — gerçek görsel + sağ üstte kaldır rozeti (yarı saydam siyah daire). */
@Composable
private fun PhotoSlot(uri: android.net.Uri, onRemove: () -> Unit) {
    Box(Modifier.size(84.dp)) {
        AsyncImage(
            model = uri, contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, "Kaldır", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

/** Boş "ekle" karesi — Figma: ince-kesikli kenarlık + ekle ikonu. */
@Composable
private fun AddPhotoSlot(onClick: () -> Unit) {
    Box(
        Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .dashedBorder(MaterialTheme.colorScheme.outline, 14.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.AddPhotoAlternate, "Fotoğraf ekle",
             tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
    }
}

/**
 * FEAT-B-MODERN — Compose'ta hazır bir "dashed border" bileşeni yok; boş foto slotunun
 * ince-kesikli kenarlığı `drawBehind` + `dashPathEffect` ile elle çiziliyor.
 */
private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, width: Dp = 1.4.dp) = this.drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        style = Stroke(
            width = width.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
        ),
    )
}

// ── Form alanları ────────────────────────────────────────────────────────────

/** Küçük caps etiket — "üstte etiket + altında kutu" form deseni (Figma: 11sp Bold, letterSpacing 0.8). */
@Composable
private fun FormLabel(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/**
 * Etiket + kenarlıklı metin kutusu. `OutlinedTextField` yerine `BasicTextField` + elle çizilen
 * kenarlık kullanıldı çünkü M3'ün outlined varyantında kenarlık KALINLIĞI özelleştirilemiyor —
 * bu da tam olarak BAŞLIK alanının (`emphasized=true`) diğerlerinden ayrışan tek özelliği
 * (Figma: 1.6dp mor kenarlık — "odaklanmış/dolu görünüm"); diğer alanlar ince gri (`outline`,
 * `#D9D9E6`) kenarlıkla kalıyor (`QuizScreen.kt`'deki seçili-şık kenarlığıyla aynı teknik).
 */
@Composable
private fun FormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    minLines: Int = 1,
    minHeight: Dp = 52.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    Column(modifier) {
        FormLabel(label)
        val borderColor = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        val borderWidth = if (emphasized) 1.6.dp else 1.dp
        Box(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = if (minLines > 1) 12.dp else 0.dp),
            contentAlignment = if (minLines > 1) Alignment.TopStart else Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = minLines == 1,
                minLines = minLines,
                textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = keyboardOptions,
                modifier = Modifier.fillMaxWidth(),
            ) { innerField ->
                if (value.isEmpty()) {
                    Text(
                        placeholder, fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                }
                innerField()
            }
        }
    }
}

/** Etiket + kenarlıklı "seçici" satırı (Figma: kategori/ders) — dokununca `DropdownMenu` açılır. */
@Composable
private fun FormSelector(label: String, valueText: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        FormLabel(label)
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    valueText, fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.KeyboardArrowDown, null,
                     tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** "KATEGORİ" seçici — zorunlu, tek seçim. */
@Composable
private fun CategorySelector(
    categories: List<CategoryDto>,
    selectedId: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = categories.firstOrNull { it.id == selectedId }?.name ?: "Seç"
    Box(modifier) {
        FormSelector("KATEGORİ", label, onClick = { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            categories.forEach { c ->
                DropdownMenuItem(text = { Text(c.name) }, onClick = { onSelect(c.id); expanded = false })
            }
        }
    }
}

/** "DERS (OPSİYONEL)" seçici — "Yok" dahil, boş bırakılabilir. */
@Composable
private fun CourseSelector(
    courses: List<MyCourseDto>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = courses.firstOrNull { it.id == selectedId }?.code ?: "Yok"
    Box(modifier) {
        FormSelector("DERS (OPSİYONEL)", label, onClick = { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Yok") }, onClick = { onSelect(null); expanded = false })
            courses.forEach { d ->
                DropdownMenuItem(
                    text = { Text("${d.code} — ${d.name}") },
                    onClick = { onSelect(d.id); expanded = false },
                )
            }
        }
    }
}
