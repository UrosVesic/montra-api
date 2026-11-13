package com.urosvesic.montra.api.attachment.service

import com.urosvesic.montra.api.attachment.client.S3AttachmentClient
import com.urosvesic.montra.api.attachment.config.AttachmentProperties
import com.urosvesic.montra.api.attachment.model.StoredAttachment
import com.urosvesic.montra.api.attachment.repository.AttachmentRepository
import com.urosvesic.montra.api.receipt.service.ReceiptService
import com.urosvesic.montra.api.signInAs
import com.urosvesic.montra.api.signOut
import com.urosvesic.montra.api.web.NotFoundException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.net.URI
import java.util.UUID

class AttachmentServiceTest {
    private val receipts = mockk<ReceiptService>()
    private val repository = mockk<AttachmentRepository>()
    private val s3 = mockk<S3AttachmentClient>()
    private val service = AttachmentService(receipts, repository, s3, AttachmentProperties(bucket = "b"))

    private val receiptId = UUID.randomUUID()
    private val prefix = "attachments/u/$receiptId/"

    init {
        every { receipts.requireOwned(receiptId) } just runs
    }

    @BeforeEach
    fun signIn() = signInAs("u")

    @AfterEach
    fun signOut() =
        com.urosvesic.montra.api
            .signOut()

    @Test
    fun `upload key is scoped to the user and receipt`() {
        val key = slot<String>()
        every { s3.presignPut(capture(key), "image/jpeg") } returns URI("https://s3/put").toURL()
        every { repository.insertPendingPhoto(receiptId, "u", "b", any(), "image/jpeg") } just runs

        service.createUpload(receiptId, "image/jpeg")

        assertTrue(key.captured.startsWith(prefix) && key.captured.endsWith(".jpg"))
    }

    @Test
    fun `unsupported content type is rejected`() {
        assertThrows<IllegalArgumentException> { service.createUpload(receiptId, "image/gif") }
    }

    @Test
    fun `upload is recorded as a pending photo under the same key`() {
        val key = slot<String>()
        every { s3.presignPut(capture(key), "image/png") } returns URI("https://s3/put").toURL()
        every { repository.insertPendingPhoto(receiptId, "u", "b", any(), "image/png") } just runs

        service.createUpload(receiptId, "image/png")

        verify { repository.insertPendingPhoto(receiptId, "u", "b", key.captured, "image/png") }
    }

    @Test
    fun `photo is the receipt's newest file, signed in its own bucket`() {
        every { repository.findLatest("u", receiptId) } returns StoredAttachment("scans-bucket", "receipts/u/f1", null)
        every { s3.presignGet("scans-bucket", "receipts/u/f1") } returns URI("https://s3/get").toURL()

        val photo = service.photo(receiptId)

        assertEquals("https://s3/get", photo.url)
    }

    @Test
    fun `receipt without any file has no photo`() {
        every { repository.findLatest("u", receiptId) } returns null

        assertThrows<NotFoundException> { service.photo(receiptId) }
    }
}
