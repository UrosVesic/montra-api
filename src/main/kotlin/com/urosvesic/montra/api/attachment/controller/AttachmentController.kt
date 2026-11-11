package com.urosvesic.montra.api.attachment.controller

import com.urosvesic.montra.api.attachment.dto.PhotoResponse
import com.urosvesic.montra.api.attachment.dto.AttachmentUploadResponse
import com.urosvesic.montra.api.attachment.dto.ConfirmAttachmentRequest
import com.urosvesic.montra.api.attachment.dto.CreateAttachmentRequest
import com.urosvesic.montra.api.attachment.service.AttachmentService
import com.urosvesic.montra.api.security.CurrentUser
import jakarta.validation.Valid
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/receipts/{receiptId}")
class AttachmentController(private val attachments: AttachmentService) {

    @PostMapping("/attachment")
    fun createUpload(
        @AuthenticationPrincipal user: CurrentUser,
        @PathVariable receiptId: UUID,
        @Valid @RequestBody request: CreateAttachmentRequest,
    ): AttachmentUploadResponse = attachments.createUpload(user.userId, receiptId, request.contentType)

    @PostMapping("/attachment/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    fun confirm(
        @AuthenticationPrincipal user: CurrentUser,
        @PathVariable receiptId: UUID,
        @Valid @RequestBody request: ConfirmAttachmentRequest,
    ) = attachments.confirm(user.userId, receiptId, request.key)

    /** The receipt's photo (attached photo, else the scanned original) as a presigned URL. */
    @GetMapping("/photo")
    fun photo(@AuthenticationPrincipal user: CurrentUser, @PathVariable receiptId: UUID): PhotoResponse =
        attachments.photo(user.userId, receiptId)
}
