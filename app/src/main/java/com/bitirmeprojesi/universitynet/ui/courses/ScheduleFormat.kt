package com.bitirmeprojesi.universitynet.ui.courses

/**
 * Ders programı gösterim yardımcıları (ders kartı · ders detayı · haftalık program ortak kullanır).
 * Backend gün numarasını 0=Pazartesi ... 6=Pazar olarak verir, saati "09:00:00" biçiminde.
 */

val GUN_ADLARI = arrayOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
val GUN_KISA = arrayOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

fun gunAdi(dayOfWeek: Int): String = GUN_ADLARI.getOrNull(dayOfWeek) ?: "?"
fun gunKisa(dayOfWeek: Int): String = GUN_KISA.getOrNull(dayOfWeek) ?: "?"

/** "09:00:00" → "09:00" (saniye gösterilmez). */
fun saat(time: String): String = if (time.length >= 5) time.take(5) else time

/** "Pzt 09:00–11:00" (derslik varsa " · A-101" eklenir). */
fun oturumMetni(dayOfWeek: Int, startTime: String, endTime: String, classroom: String?): String {
    val temel = "${gunKisa(dayOfWeek)} ${saat(startTime)}–${saat(endTime)}"
    return if (classroom.isNullOrBlank()) temel else "$temel · $classroom"
}
