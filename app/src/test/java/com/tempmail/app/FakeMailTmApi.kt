package com.tempmail.app

import com.tempmail.app.data.api.AccountCredentialsRequest
import com.tempmail.app.data.api.AccountDto
import com.tempmail.app.data.api.DomainDto
import com.tempmail.app.data.api.HydraCollection
import com.tempmail.app.data.api.MailTmApi
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.TokenResponse
import okhttp3.RequestBody
import retrofit2.Response

class FakeMailTmApi : MailTmApi {

    var domains: List<DomainDto> = listOf(
        DomainDto(id = "d1", domain = "example-mail.tm", isActive = true, isPrivate = false),
    )
    var createdAccountId = "acc-1"
    var tokenSequence = ArrayDeque(listOf("token-1", "token-2", "token-3"))
    var messagesResponse: () -> HydraCollection<MessageSummaryDto> = {
        HydraCollection(members = emptyList(), totalItems = 0)
    }
    var detailResponse: (String) -> MessageDetailDto = { id ->
        MessageDetailDto(id = id, subject = "Test")
    }
    var seenUpdateCalls = mutableListOf<Pair<String, String>>()
    var deletedMessageIds = mutableListOf<String>()
    var lastAuthHeader: String? = null
    var createTokenCallCount = 0

    override suspend fun getDomains(page: Int): HydraCollection<DomainDto> {
        return HydraCollection(members = domains, totalItems = domains.size)
    }

    override suspend fun createAccount(request: AccountCredentialsRequest): AccountDto {
        return AccountDto(
            id = createdAccountId,
            address = request.address,
            createdAt = "2026-12-25T00:00:00+00:00",
        )
    }

    override suspend fun createToken(request: AccountCredentialsRequest): TokenResponse {
        createTokenCallCount += 1
        val nextToken = tokenSequence.removeFirstOrNull() ?: "token-fallback"
        return TokenResponse(id = createdAccountId, token = nextToken)
    }

    override suspend fun deleteAccount(authorization: String, accountId: String): Response<Unit> {
        return Response.success(Unit)
    }

    override suspend fun getMessages(authorization: String, page: Int): HydraCollection<MessageSummaryDto> {
        lastAuthHeader = authorization
        return messagesResponse()
    }

    override suspend fun getMessageDetail(authorization: String, messageId: String): MessageDetailDto {
        lastAuthHeader = authorization
        return detailResponse(messageId)
    }

    override suspend fun updateMessageSeen(
        authorization: String,
        messageId: String,
        body: RequestBody,
    ): Response<Unit> {
        lastAuthHeader = authorization
        seenUpdateCalls += messageId to authorization
        return Response.success(Unit)
    }

    override suspend fun deleteMessage(authorization: String, messageId: String): Response<Unit> {
        lastAuthHeader = authorization
        deletedMessageIds += messageId
        return Response.success(Unit)
    }
}
