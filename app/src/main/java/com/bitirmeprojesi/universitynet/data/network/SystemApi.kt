package com.bitirmeprojesi.universitynet.data.network

import com.bitirmeprojesi.universitynet.data.network.dto.OpsDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReadyDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

/**
 * Servis sağlığı + olay akışı (Blok 3+ "Sistem" panosu).
 *
 * TEK arayüz, ONBİR servis: yol segmenti `@Path("service")` ile veriliyor
 * (`identity/health`, `academic/health`, ...). Her servise ayrı metot yazmak on bir kopya
 * demekti; gateway zaten `^/{servis}/(?<path>.*)$` ile hepsini aynı biçimde geçiriyor.
 *
 * `/health` ve `/ready` **auth istemez** — bir servis DB'sine ulaşamıyorken "kim bu
 * kullanıcı" sorusunu cevaplayamaz; sağlık ucu token'a bağlı olsaydı tam da arıza anında
 * sessizleşirdi. `/admin/ops` ise iş verisi saydığı için admin token'ı ister.
 */
interface SystemApi {

    /** Ayakta mı? Gövdesi önemsiz — 200 dönmesi yeterli (o yüzden Response<Unit>). */
    @GET("{service}/health")
    suspend fun health(@Path("service") service: String): Response<Unit>

    /** DB/Redis bağlı mı? Hazır değilse sunucu 503 döner → Retrofit istisna atar. */
    @GET("{service}/ready")
    suspend fun ready(@Path("service") service: String): ReadyDto

    /** Outbox bekleyen/en eski bekleyen + işlenmiş olay sayısı (yalnız admin). */
    @GET("{service}/admin/ops")
    suspend fun ops(
        @Header("Authorization") bearer: String,
        @Path("service") service: String,
    ): OpsDto
}
