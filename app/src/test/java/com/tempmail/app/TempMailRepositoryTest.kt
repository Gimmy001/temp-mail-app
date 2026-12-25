package com.tempmail.app

import com.tempmail.app.data.api.FallbackMailClient
import com.tempmail.app.data.api.HydraCollection
import com.tempmail.app.data.api.MessageDetailDto
import com.tempmail.app.data.api.MessageSummaryDto
import com.tempmail.app.data.api.ParticipantDto
import com.tempmail.app.data.repository.TempMailRepository
import com.tempmail.app.model.EmailParticipant
import com.tempmail.app.model.MailDomain
import com.tempmail.app.model.MailProvider
import com.tempmail.app.model.MessageDetail
import com.tempmail.app.model.MessageSummary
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
import java.io.IOException

class TempMailRepositoryTest {

    @Test
    fun getOrCreateAccountCreatesAndPersistsWhenEmpty() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage()
        val repo = TempMailRepository(api, storage, OkHttpClient())

        val account = repo.getOrCreateAccount()

        assertTrue(account.address.endsWith("@example-mail.tm"))
        assertEquals("token-1", account.token)
        assertEquals(MailProvider.MAIL_TM, account.provider)
        assertEquals(account, storage.getAccount())
    }

    @Test
    fun createNewAccountFallsBackToGuerrillaMailWhenMailTmHasNoDomains() = runTest {
        val api = FakeMailTmApi().apply { domains = emptyList() }
        val storage = FakeAccountStorage()
        val guerrilla = FakeFallbackMailClient(MailProvider.GUERRILLA_MAIL, "sharklasers.com")
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            guerrillaMailClient = guerrilla,
            maildropClient = maildrop,
        )

        val account = repo.createNewAccount()

        assertEquals(MailProvider.GUERRILLA_MAIL, account.provider)
        assertTrue(account.address.endsWith("@sharklasers.com"))
        assertEquals(1, guerrilla.createAccountCalls)
        assertEquals(0, maildrop.createAccountCalls)
        assertEquals(account, storage.getAccount())
    }

    @Test
    fun createNewAccountFallsBackToMaildropWhenMailTmAndGuerrillaFail() = runTest {
        val api = FakeMailTmApi().apply { domains = emptyList() }
        val storage = FakeAccountStorage()
        val guerrilla = FakeFallbackMailClient(MailProvider.GUERRILLA_MAIL, "sharklasers.com").apply {
            failCreate = true
        }
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            guerrillaMailClient = guerrilla,
            maildropClient = maildrop,
        )

        val account = repo.createNewAccount()

        assertEquals(MailProvider.MAILDROP, account.provider)
        assertTrue(account.address.endsWith("@maildrop.cc"))
        assertEquals(1, guerrilla.createAccountCalls)
        assertEquals(1, maildrop.createAccountCalls)
    }

    @Test
    fun fetchMessagesRoutesToFallbackProvider() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage(
            account = TempAccount(
                id = "guerrilla:user@sharklasers.com",
                address = "user@sharklasers.com",
                password = "",
                token = "sid-123",
                provider = MailProvider.GUERRILLA_MAIL,
            ),
        )
        val guerrilla = FakeFallbackMailClient(MailProvider.GUERRILLA_MAIL, "sharklasers.com")
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            guerrillaMailClient = guerrilla,
            maildropClient = maildrop,
        )

        val messages = repo.fetchMessages()

        assertEquals(1, messages.size)
        assertEquals("fallback-msg-1", messages.single().id)
        assertEquals(1, guerrilla.fetchMessagesCalls)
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

private class FakeFallbackMailClient(
    override val provider: MailProvider,
    private val domain: String,
) : FallbackMailClient {

    var failCreate = false
    var createAccountCalls = 0
    var fetchMessagesCalls = 0

    override fun supportedDomains(): List<MailDomain> = listOf(
        MailDomain(
            id = "${provider.id}:$domain",
            domain = domain,
            isActive = true,
            isPrivate = false,
            provider = provider,
        ),
    )

    override suspend fun createAccount(customLocalPart: String?, selectedDomain: String?): TempAccount {
        createAccountCalls += 1
        if (failCreate) throw IOException("Simulated failure for ${provider.displayName}")
        val local = customLocalPart ?: "fallbackuser"
        val resolvedDomain = selectedDomain ?: domain
        return TempAccount(
            id = "${provider.id}:$local@$resolvedDomain",
            address = "$local@$resolvedDomain",
            password = "",
            token = "sid-$local",
            provider = provider,
        )
    }

    override suspend fun fetchMessages(account: TempAccount): List<MessageSummary> {
        fetchMessagesCalls += 1
        return listOf(
            MessageSummary(
                id = "fallback-msg-1",
                from = EmailParticipant(name = "Bot", address = "bot@test.com"),
                to = listOf(EmailParticipant(name = "", address = account.address)),
                subject = "Welcome",
                intro = "Fallback preview",
                seen = false,
                hasAttachments = false,
                sizeBytes = 128L,
                createdAt = "2026-12-25T00:00:00Z",
            ),
        )
    }

    override suspend fun fetchMessageDetail(account: TempAccount, messageId: String): MessageDetail {
        return MessageDetail(
            id = messageId,
            from = EmailParticipant(name = "Bot", address = "bot@test.com"),
            to = listOf(EmailParticipant(name = "", address = account.address)),
            cc = emptyList(),
            subject = "Welcome",
            textBody = "Fallback body",
            htmlBody = "",
            seen = true,
            hasAttachments = false,
            attachments = emptyList(),
            sizeBytes = 128L,
            createdAt = "2026-12-25T00:00:00Z",
        )
    }

    override suspend fun deleteMessage(account: TempAccount, messageId: String) = Unit
}
