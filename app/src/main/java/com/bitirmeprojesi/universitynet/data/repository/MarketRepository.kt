package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.MarketApi
import com.bitirmeprojesi.universitynet.data.network.dto.CategoryDto
import com.bitirmeprojesi.universitynet.data.network.dto.CreateListingRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ListingDto
import com.bitirmeprojesi.universitynet.data.network.dto.ListingPageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReportDto
import com.bitirmeprojesi.universitynet.data.network.dto.ReportRequest
import com.bitirmeprojesi.universitynet.data.network.dto.StatusUpdateRequest
import com.bitirmeprojesi.universitynet.data.network.dto.UpdateListingRequest
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** market-service ile ViewModel arası katman. Taze token AuthRepository.freshBearer() ile. */
@Singleton
class MarketRepository @Inject constructor(
    private val api: MarketApi,
    private val authRepository: AuthRepository,
) {
    suspend fun categories(): Result<List<CategoryDto>> = call { api.categories(it) }

    suspend fun listings(
        cursor: String? = null,
        categoryId: Int? = null,
        courseId: String? = null,
        courseIds: List<String>? = null,
        q: String? = null,
        minPrice: Long? = null,
        maxPrice: Long? = null,
        favorites: Boolean = false,
    ): Result<ListingPageDto> = call {
        api.listings(it, cursor = cursor, categoryId = categoryId, courseId = courseId,
                     courseIds = courseIds?.takeIf { l -> l.isNotEmpty() },
                     q = q?.takeIf { s -> s.isNotBlank() },
                     minPrice = minPrice, maxPrice = maxPrice,
                     favorites = favorites.takeIf { f -> f })
    }

    suspend fun myListings(status: String = "active", cursor: String? = null): Result<ListingPageDto> =
        call { api.myListings(it, status = status, cursor = cursor) }

    suspend fun listing(id: String): Result<ListingDto> = call { api.listing(it, id) }

    suspend fun create(body: CreateListingRequest): Result<ListingDto> = call { api.create(it, body) }

    suspend fun update(id: String, body: UpdateListingRequest): Result<ListingDto> =
        call { api.update(it, id, body) }

    suspend fun setStatus(id: String, status: String): Result<Unit> =
        call { api.setStatus(it, id, StatusUpdateRequest(status)).unit() }

    suspend fun republish(id: String): Result<Unit> = call { api.republish(it, id).unit() }

    suspend fun setFavorite(id: String, favori: Boolean): Result<Unit> = call {
        (if (favori) api.addFavorite(it, id) else api.removeFavorite(it, id)).unit()
    }

    suspend fun report(id: String, reason: String): Result<Unit> =
        call { api.report(it, id, ReportRequest(reason)).unit() }

    suspend fun reports(): Result<List<ReportDto>> = call { api.reports(it) }

    suspend fun adminRemove(id: String): Result<Unit> = call { api.adminRemove(it, id).unit() }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit =
        if (isSuccessful) Unit else throw HttpException(this)
}
