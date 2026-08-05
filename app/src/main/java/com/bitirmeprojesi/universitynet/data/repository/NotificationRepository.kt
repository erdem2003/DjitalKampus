package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.NotificationApi
import com.bitirmeprojesi.universitynet.data.network.dto.NotificationDto
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bildirim LİSTESİ ekranı için katman (freshBearer ile auth — diğer repo'larla aynı desen).
 * NOT: cihaz token kaydı/silme BURADA DEĞİL — o PushRegistrar'da (login/logout akışına bağlı,
 * AuthRepository↔PushRegistrar döngüsü olmasın diye ayrık).
 */
@Singleton
class NotificationRepository @Inject constructor(
    private val api: NotificationApi,
    private val auth: AuthRepository,
) {
    suspend fun list(limit: Int = 50): Result<List<NotificationDto>> = call { api.list(it, limit) }

    suspend fun unreadCount(): Result<Int> = call { api.unreadCount(it).unread }

    suspend fun readAll(): Result<Unit> = call { api.readAll(it).unit() }

    suspend fun readOne(id: String): Result<Unit> = call { api.readOne(it, id).unit() }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(auth.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit =
        if (isSuccessful) Unit else throw HttpException(this)
}
