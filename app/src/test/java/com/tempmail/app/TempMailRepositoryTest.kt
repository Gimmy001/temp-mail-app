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
    fun getOrCreateAccountUsesMaildropPrimaryWhenEmpty() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage()
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc")
        val tempMailIo = FakeFallbackMailClient(MailProvider.TEMP_MAIL_IO, "tanpony.com")
        val tempMailPlus = FakeFallbackMailClient(MailProvider.TEMPMAIL_PLUS, "mailto.plus")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            maildropClient = maildrop,
            tempMailIoClient = tempMailIo,
            tempMailPlusClient = tempMailPlus,
        )

        val account = repo.getOrCreateAccount()

        assertTrue(account.address.endsWith("@maildrop.cc"))
        assertEquals(MailProvider.MAILDROP, account.provider)
        assertEquals(1, maildrop.createAccountCalls)
        assertEquals(0, tempMailIo.createAccountCalls)
        assertEquals(account, storage.getAccount())
    }

    @Test
    fun createNewAccountFallsBackToTempMailIoWhenMaildropFails() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage()
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc").apply {
            failCreate = true
        }
        val tempMailIo = FakeFallbackMailClient(MailProvider.TEMP_MAIL_IO, "tanpony.com")
        val tempMailPlus = FakeFallbackMailClient(MailProvider.TEMPMAIL_PLUS, "mailto.plus")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            maildropClient = maildrop,
            tempMailIoClient = tempMailIo,
            tempMailPlusClient = tempMailPlus,
        )

        val account = repo.createNewAccount()

        assertEquals(MailProvider.TEMP_MAIL_IO, account.provider)
        assertTrue(account.address.endsWith("@tanpony.com"))
        assertEquals(1, maildrop.createAccountCalls)
        assertEquals(1, tempMailIo.createAccountCalls)
        assertEquals(0, tempMailPlus.createAccountCalls)
    }

    @Test
    fun createNewAccountFallsBackToTempMailPlusWhenMaildropAndTempMailIoFail() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage()
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc").apply {
            failCreate = true
        }
        val tempMailIo = FakeFallbackMailClient(MailProvider.TEMP_MAIL_IO, "tanpony.com").apply {
            failCreate = true
        }
        val tempMailPlus = FakeFallbackMailClient(MailProvider.TEMPMAIL_PLUS, "mailto.plus")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            maildropClient = maildrop,
            tempMailIoClient = tempMailIo,
            tempMailPlusClient = tempMailPlus,
        )

        val account = repo.createNewAccount()

        assertEquals(MailProvider.TEMPMAIL_PLUS, account.provider)
        assertTrue(account.address.endsWith("@mailto.plus"))
        assertEquals(1, maildrop.createAccountCalls)
        assertEquals(1, tempMailIo.createAccountCalls)
        assertEquals(1, tempMailPlus.createAccountCalls)
    }

    @Test
    fun fetchMessagesRoutesToActiveProvider() = runTest {
        val api = FakeMailTmApi()
        val storage = FakeAccountStorage(
            account = TempAccount(
                id = "tempmailio:user@tanpony.com",
                address = "user@tanpony.com",
                password = "",
                token = "tok-123",
                provider = MailProvider.TEMP_MAIL_IO,
            ),
        )
        val maildrop = FakeFallbackMailClient(MailProvider.MAILDROP, "maildrop.cc")
        val tempMailIo = FakeFallbackMailClient(MailProvider.TEMP_MAIL_IO, "tanpony.com")
        val tempMailPlus = FakeFallbackMailClient(MailProvider.TEMPMAIL_PLUS, "mailto.plus")
        val repo = TempMailRepository(
            api = api,
            storage = storage,
            okHttpClient = OkHttpClient(),
            maildropClient = maildrop,
            tempMailIoClient = tempMailIo,
            tempMailPlusClient = tempMailPlus,
        )

        val messages = repo.fetchMessages()

        assertEquals(1, messages.size)
        assertEquals("fallback-msg-1", messages.single().id)
        assertEquals(1, tempMailIo.fetchMessagesCalls)
    }

    @Test
    fun fetchMessagesRefreshesTokenOnceOn401ForMailTm() = runTest {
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
                provider = MailProvider.MAIL_TM,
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
            account = TempAccount("acc-1", "a@b.tm", "pw", "tok", provider = MailProvider.MAIL_TM),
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
