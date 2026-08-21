package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.MeetingApi
import com.bitirmeprojesi.universitynet.data.network.dto.AttendanceRowDto
import com.bitirmeprojesi.universitynet.data.network.dto.JoinResponseDto
import com.bitirmeprojesi.universitynet.data.network.dto.KickRequest
import com.bitirmeprojesi.universitynet.data.network.dto.CallCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ElDto
import com.bitirmeprojesi.universitynet.data.network.dto.PulseCreateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.PulseDto
import com.bitirmeprojesi.universitynet.data.network.dto.PulseVoteRequest
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudyRoomJoinDto
import com.bitirmeprojesi.universitynet.data.network.dto.StudyRoomStatusDto
import com.bitirmeprojesi.universitynet.data.network.dto.MeetingStatsDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryContentDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryDto
import com.bitirmeprojesi.universitynet.data.network.dto.SummaryUpdateRequest
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * meeting-service ile ViewModel arası katman. Diğer repository'lerle aynı kalıp:
 * `call {}` içinde taze token (`AuthRepository.freshBearer()`) — token yenileme mantığı
 * tek yerde, burada tekrar edilmiyor.
 */
@Singleton
class MeetingRepository @Inject constructor(
    private val api: MeetingApi,
    private val authRepository: AuthRepository,
) {
    suspend fun createMeeting(courseId: String, title: String): Result<MeetingDto> =
        call { api.createMeeting(it, MeetingCreateRequest(courseId, title)) }

    suspend fun listMeetings(courseId: String): Result<List<MeetingDto>> =
        call { api.listMeetings(it, courseId) }

    /** DM/grup aramasını başlat (ya da sürene katıl — sunucu idempotent). */
    suspend fun createCall(roomId: String, video: Boolean): Result<MeetingDto> =
        call { api.createCall(it, CallCreateRequest(roomId, video)) }

    /** Gelen aramayı reddet. Sonuç yok sayılabilir — başarısız olsa bile ekran kapanır,
     *  arayan en kötü ihtimalle boş oda zaman aşımını bekler. */
    suspend fun rejectCall(meetingId: String): Result<Unit> =
        call { api.rejectCall(it, meetingId) }.map { }

    /**
     * Odada süren arama (yoksa null). 204/boş gövde HATA DEĞİL: sohbeti her açtığımızda
     * soruyoruz ve odaların çoğunda arama olmayacak — hata saysaydık ekran sürekli
     * kırmızı uyarı gösterirdi.
     */
    suspend fun activeCall(roomId: String): Result<MeetingDto?> =
        call { api.activeCall(it, roomId).takeIf { r -> r.isSuccessful }?.body() }

    suspend fun getMeeting(id: String): Result<MeetingDto> = call { api.getMeeting(it, id) }

    // ── Ders çalışma odası (Blok 8) ─────────────────────────────────────────
    /** Katılım token'ı (oda yoksa sunucu açar — idempotent, "ilk giren açar"). */
    suspend fun calismaOdasinaKatil(courseId: String): Result<StudyRoomJoinDto> =
        call { api.calismaOdasinaKatil(it, courseId) }

    /** "Şu an kim çalışıyor" — ders kartındaki rozet ve oda ekranındaki liste. */
    suspend fun calismaOdasiDurumu(courseId: String): Result<StudyRoomStatusDto> =
        call { api.calismaOdasiDurumu(it, courseId) }

    /** Katılım paketi: LiveKit adresi + token + ömür. Yetki her çağrıda yeniden bakılır. */
    suspend fun join(meetingId: String): Result<JoinResponseDto> = call { api.join(it, meetingId) }

    suspend fun endMeeting(meetingId: String): Result<MeetingDto> = call { api.endMeeting(it, meetingId) }

    suspend fun kick(meetingId: String, userId: String): Result<Unit> =
        call { api.kick(it, meetingId, KickRequest(userId)).unit() }

    suspend fun attendance(meetingId: String): Result<List<AttendanceRowDto>> =
        call { api.attendance(it, meetingId) }

    /**
     * Ders özeti. 404 HATA DEĞİL → `null`.
     *
     * Sunucu iki ayrı durumda 404 dönüyor: özet henüz üretilmedi, ya da üretildi ama
     * öğrenci için onaylanmadı. İkisi de kullanıcı açısından aynı şey ("henüz yok") ve
     * hiçbiri arıza değil. Hata olarak sarsaydık ekran her açılışta kırmızı uyarı
     * gösterirdi.
     */
    suspend fun summary(meetingId: String): Result<SummaryDto?> = call { bearer ->
        try {
            api.summary(bearer, meetingId)
        } catch (e: HttpException) {
            if (e.code() == 404) null else throw e
        }
    }

    suspend fun updateSummary(meetingId: String, content: SummaryContentDto): Result<SummaryDto> =
        call { api.updateSummary(it, meetingId, SummaryUpdateRequest(content)) }

    suspend fun approveSummary(meetingId: String): Result<SummaryDto> =
        call { api.approveSummary(it, meetingId) }

    /** Canlı ders altyapı sağlığı (yalnız admin) — webhook/transkript/özet DLQ'ları. */
    suspend fun adminStats(): Result<MeetingStatsDto> = call { api.adminStats(it) }

    // ── Ders içi etkileşim (Blok 6) ──────────────────────────────────────
    suspend fun elKaldir(meetingId: String): Result<Unit> = call { api.elKaldir(it, meetingId).unit() }
    suspend fun elIndir(meetingId: String, userId: String? = null): Result<Unit> =
        call { api.elIndir(it, meetingId, userId).unit() }
    suspend fun kalkikEller(meetingId: String): Result<List<ElDto>> = call { api.kalkikEller(it, meetingId) }

    suspend fun nabizAc(meetingId: String, soru: String, secenekler: List<String>): Result<PulseDto> =
        call { api.nabizAc(it, meetingId, PulseCreateRequest(soru, secenekler)) }
    suspend fun nabizlar(meetingId: String): Result<List<PulseDto>> = call { api.nabizlar(it, meetingId) }
    suspend fun nabizOy(pulseId: String, secenek: Int): Result<PulseDto> =
        call { api.nabizOy(it, pulseId, PulseVoteRequest(secenek)) }
    suspend fun nabizKapat(pulseId: String): Result<PulseDto> = call { api.nabizKapat(it, pulseId) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit = if (isSuccessful) Unit else throw HttpException(this)
}
