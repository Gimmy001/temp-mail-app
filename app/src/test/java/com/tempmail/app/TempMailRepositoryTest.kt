package com.tempmail.app

import com.tempmail.app.data.api.HydraCollection
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.ParticipantDto
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.model.TempAccount
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class TempMailRepositoryTest {

    @Test
    fun getOrCreateAccountCreatesAndPersistsWhenEmpty() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage()
        val repo = TempMailRepository(api, storage, OkHttpClient())

        val account = repo.getOrCreateAccount()

        assertTrue(account.address.endsWith("@example-mail.tm"))
        assertEquals("token-1", account.token)
        assertEquals(account, storage.getAccount())
    }

    @Test
    fun fetchMessagesRefreshesTokenOnceOn401() = runTest {
        val api = FakeMailTmApi()
        var attempts = 0
        api.messagesResponse = {
            attempts += 1
            if (attempts == 1) {
                throw HttpException(
                    Response.error<Any>(
                        401,
                        "Unauthorized".toResponseBody("text/plain".toMediaType()),
                    ),
                )
            }
            HydraCollection(
                members = listOf(
                    MessageSummaryDto(
                        id = "m1",
                        from = ParticipantDto(name = "Alice", address = "alice@test.com"),
                        subject = "Hello",
                        intro = "Preview",
                        seen = false,
                        isDeleted = false,
                    ),
                    MessageSummaryDto(
                        id = "m2",
                        isDeleted = true,
                    ),
                ),
                totalItems = 2,
            )
        }
        val storage = FakeAccountStorage(
            account = TempAccount(
                id = "acc-1",
                address = "saved@example-mail.tm",
                password = "secret-password",
                token = "expired-token",
            ),
        )
        val repo = TempMailRepository(api, storage, OkHttpClient())

        val messages = repo.fetchMessages()

        assertEquals(2, attempts)
        assertEquals(1, api.createTokenCallCount)
        assertEquals("token-1", storage.getAccount()?.token)
        assertEquals("Bearer token-1", api.lastAuthHeader)
        assertEquals(1, messages.size)
        assertEquals("m1", messages.single().id)
    }

    @Test
    fun fetchMessageDetailFallsBackToPlainTextDerivedFromHtml() = runTest {
        val api = FakeMailTmApi()
        api.detailResponse = { id ->
            MessageDetailDto(
                id = id,
                subject = "",
                text = null,
                html = listOf("<p>Hello <b>world</b></p>", "<p>Line 2</p>"),
            )
        }
        val storage = FakeAccountStorage(
            account = TempAccount("acc-1", "a@b.tm", "pw", "tok"),
        )
        val repo = TempMailRepository(api, storage, OkHttpClient())

        val detail = repo.fetchMessageDetail("m1")

        assertEquals("(No subject)", detail.subject)
        assertTrue(detail.hasHtml)
        assertTrue(detail.textBody.contains("Hello world"))
        assertTrue(detail.textBody.contains("Line 2"))
        assertFalse(detail.textBody.contains("<b>"))
    }
}
