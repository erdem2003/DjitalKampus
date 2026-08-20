package com.bitirmeprojesi.universitynet.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Mikrofon kaydı — tek yerde.
 *
 * NEDEN AYRI SINIF: aynı kod `MessagesViewModel`e (sesli mesaj) gömülüydü ve sesli asistan
 * ikinci bir kopyasını isteyecekti. İki kopya demek, bir gün birinin biçimi değişince
 * diğerinin sessizce farklı bir dosya üretmesi demek — sunucu tarafı da ona göre iki ayrı
 * davranış gösterirdi.
 *
 * BİÇİM MPEG-4 / AAC 44.1 kHz: mevcut sesli mesajın biçimi, değiştirilmedi. Whisper bunu
 * sorunsuz çözüyor (assistant-service imajında ffmpeg var). Faz 2'ye (LiveKit, gerçek
 * zamanlı akış) geçilirken `MediaRecorder` yetmeyecek, 16 kHz PCM için `AudioRecord`
 * gerekecek — o gün değişecek tek yer BURASI.
 *
 * `MediaRecorder.stop()` çok kısa kayıtta istisna fırlatır; `durdur()` bunu yutuyor ve
 * dosyayı yine de veriyor — çağıran süreye bakıp atmaya karar veriyor.
 */
class SesKaydedici(private val context: Context, private val altKlasor: String = "audio") {

    private var recorder: MediaRecorder? = null
    private var dosya: File? = null

    val kayitYapiyor: Boolean get() = recorder != null

    /** Kaydı başlatır. Dönen dosya `durdur()` çağrılana kadar yazılıyor. null = başlatılamadı. */
    fun baslat(onek: String = "rec"): File? {
        if (recorder != null) return null
        val klasor = File(context.cacheDir, altKlasor).apply { mkdirs() }
        val f = File(klasor, "${onek}_${System.currentTimeMillis()}.m4a")
        return try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
                    else MediaRecorder()
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(f.absolutePath)
                prepare()
                start()
            }
            recorder = r
            dosya = f
            f
        } catch (e: Exception) {
            runCatching { f.delete() }
            null
        }
    }

    /** Kaydı durdurur ve dosyayı döndürür (silmez). Kayıt yoksa null. */
    fun durdur(): File? {
        val f = dosya
        runCatching { recorder?.stop() }      // çok kısa kayıtta fırlatır → yut
        runCatching { recorder?.release() }
        recorder = null
        dosya = null
        return f
    }

    /** Kaydı iptal eder ve dosyayı siler. */
    fun iptal() {
        val f = durdur()
        runCatching { f?.delete() }
    }
}
