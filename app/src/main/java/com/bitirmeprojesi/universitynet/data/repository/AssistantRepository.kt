package com.bitirmeprojesi.universitynet.data.repository

import com.bitirmeprojesi.universitynet.data.network.AssistantApi
import com.bitirmeprojesi.universitynet.data.network.dto.AssistantMessageDto
import com.bitirmeprojesi.universitynet.data.network.dto.ChatRequest
import com.bitirmeprojesi.universitynet.data.network.dto.ChatResponse
import com.bitirmeprojesi.universitynet.data.network.dto.ConversationDto
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/** assistant-service ile ViewModel arası katman. Taze token AuthRepository.freshBearer() ile. */
@Singleton
class AssistantRepository @Inject constructor(
    private val api: AssistantApi,
    private val authRepository: AuthRepository,
) {
    suspend fun chat(message: String, conversationId: String? = null): Result<ChatResponse> =
        call { api.chat(it, ChatRequest(conversationId = conversationId, message = message)) }

    suspend fun conversations(): Result<List<ConversationDto>> = call { api.conversations(it) }

    suspend fun messages(conversationId: String): Result<List<AssistantMessageDto>> =
        call { api.messages(it, conversationId) }

    suspend fun deleteConversation(id: String): Result<Unit> =
        call { api.deleteConversation(it, id).unit() }

    suspend fun deleteAll(): Result<Unit> = call { api.deleteAll(it).unit() }

    private suspend fun <T> call(block: suspend (bearer: String) -> T): Result<T> = runCatching {
        block(authRepository.freshBearer())
    }

    private fun Response<Unit>.unit(): Unit =
        if (isSuccessful) Unit else throw HttpException(this)
}
