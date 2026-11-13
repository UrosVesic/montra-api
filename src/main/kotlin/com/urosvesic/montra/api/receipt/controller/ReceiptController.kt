package com.urosvesic.montra.api.receipt.controller

import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.mapper.toFiscalReceipt
import com.urosvesic.montra.api.receipt.mapper.toResponse
import com.urosvesic.montra.api.receipt.service.ReceiptService
import com.urosvesic.montra.api.security.CurrentUser
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import jakarta.validation.Valid
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/receipts")
class ReceiptController(private val receiptService: ReceiptService) {

    /** 201 for a new receipt, 200 when the invoice was already saved. */
    @PostMapping
    fun create(
        @AuthenticationPrincipal user: CurrentUser,
        @Valid @RequestBody request: ImportReceiptRequest,
    ): ResponseEntity<CreateReceiptResponse> {
        val result = receiptService.createFromQr(user.userId, request)
        return ResponseEntity.status(if (result.created) HttpStatus.CREATED else HttpStatus.OK).body(result)
    }

    @GetMapping("/{id}")
    fun get(@AuthenticationPrincipal user: CurrentUser, @PathVariable id: UUID): ReceiptResponse =
        receiptService.get(user.userId, id).toResponse()

    /** Replaces total and items; returns the updated receipt with its recomputed status. */
    @PutMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: CurrentUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateReceiptRequest,
    ): ReceiptResponse = receiptService.update(user.userId, id, request.totalAmount, request.items).toResponse()
}
