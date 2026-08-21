package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.FeedApi
import com.bitirmeprojesi.universitynet.data.network.dto.CreateFeedItemRequest
import com.bitirmeprojesi.universitynet.data.network.dto.FeedItemDto
import com.bitirmeprojesi.universitynet.data.network.dto.VoteRequest
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** feed-service ile ViewModel arası katman. Taze token AuthRepository.freshBearer() ile (tek yer). */
@Singleton
class FeedRepository @Inject constructor(
    private val api: FeedApi,
    private val authRepository: AuthRepository,
) {
    suspend fun list(classYear: Int? = null, departmentId: String? = null, facultyId: String? = null): Result<List<FeedItemDto>> =
        call { api.list(it, classYear, departmentId, facultyId) }

    suspend fun create(body: CreateFeedItemRequest): Result<FeedItemDto> = call { api.create(it, body) }

    suspend fun vote(itemId: String, optionId: String): Result<FeedItemDto> =
        call { api.vote(it, itemId, VoteRequest(optionId)) }

    suspend fun delete(itemId: String): Result<Unit> = call { api.delete(it, itemId).unit() }

    /** Süresi geçmiş içerikler (yalnız admin) — akıştan düşmüş ama silinmemiş öğeler. */
    suspend fun listExpired(): Result<List<FeedItemDto>> = call { api.listExpired(it) }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit =
        if (isSuccessful) Unit else throw HttpException(this)
}
