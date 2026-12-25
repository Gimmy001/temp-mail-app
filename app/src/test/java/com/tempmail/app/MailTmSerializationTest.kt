package com.tempmail.app

import com.tempmail.app.data.api.DomainDto
import com.tempmail.app.data.api.HydraCollection
import com.tempmail.app.data.api.MessageDetailDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MailTmSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun parsesHydraDomainsResponse() {
        val raw = """
            {
              "@context": "/contexts/Domain",
              "@id": "/domains",
              "@type": "hydra:Collection",
              "hydra:totalItems": 2,
              "hydra:member": [
                {
                  "@id": "/domains/1",
                  "id": "1",
                  "domain": "active-example.com",
                  "isActive": true,
                  "isPrivate": false,
                  "createdAt": "2026-10-30T00:00:00+00:00"
                },
                {
                  "id": "2",
                  "domain": "private-example.com",
                  "isActive": true,
                  "isPrivate": true
                }
              ]
            }
        """.trimIndent()

        val result = json.decodeFromString<HydraCollection<DomainDto>>(raw)
        assertEquals(2, result.totalItems)
        assertEquals(2, result.members.size)
        assertEquals("active-example.com", result.members[0].domain)
        assertTrue(result.members[1].isPrivate)
    }

    @Test
    fun parsesMessageDetailWithHtmlArrayAndUnknownFields() {
        val raw = """
            {
              "@context": "/contexts/Message",
              "id": "msg-42",
              "from": { "name": "Verification Bot", "address": "noreply@service.test" },
              "to": [{ "name": "", "address": "user@active-example.com" }],
              "cc": [],
              "subject": "Your code is 482910",
              "seen": false,
              "verifications": { "tls": { "name": "TLSv1.3" } },
              "text": "Your code is 482910",
              "html": ["<p>Your code is ", "<strong>482910</strong></p>"],
              "hasAttachments": true,
              "attachments": [
                {
                  "id": "att-1",
                  "filename": "receipt.pdf",
                  "contentType": "application/pdf",
                  "size": 2048,
                  "downloadUrl": "/messages/msg-42/attachment/att-1"
                }
              ],
              "size": 4096,
              "createdAt": "2026-12-25T03:00:00+00:00"
            }
        """.trimIndent()

        val detail = json.decodeFromString<MessageDetailDto>(raw)
        assertEquals("msg-42", detail.id)
        assertEquals("noreply@service.test", detail.from.address)
        assertEquals(2, detail.html.size)
        assertEquals("receipt.pdf", detail.attachments.single().filename)
    }

    @Test
    fun parsesPlainMemberDomainsResponse() {
        val raw = """
            {
              "member": [
                {
                  "id": "1",
                  "domain": "plain-member.tm",
                  "isActive": true,
                  "isPrivate": false
                }
              ],
              "totalItems": 1
            }
        """.trimIndent()

        val result = json.decodeFromString<HydraCollection<DomainDto>>(raw)
        assertEquals(1, result.totalItems)
        assertEquals("plain-member.tm", result.members.single().domain)
    }

    @Test
    fun parsesTopLevelArrayDomainsResponseWithOmittedIsActive() {
        val raw = """
            [
              { "id": "1", "domain": "array-domain.tm" },
              { "id": "2", "domain": "disabled-domain.tm", "isActive": false }
            ]
        """.trimIndent()

        val result = json.decodeFromString<HydraCollection<DomainDto>>(raw)
        assertEquals(2, result.totalItems)
        assertEquals(true, result.members[0].isActive)
        assertEquals(false, result.members[1].isActive)
    }
}
