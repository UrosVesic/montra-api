package com.urosvesic.montra.api.receipt.controller

import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ExistingReceiptItem
import com.urosvesic.montra.api.receipt.dto.NewReceiptItem
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.mapper.toResponseEntity
import com.urosvesic.montra.api.receipt.service.ReceiptService
import jakarta.validation.Valid
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RegisterReflectionForBinding(NewReceiptItem::class, ExistingReceiptItem::class)
@RestController
@RequestMapping("/receipts")
class ReceiptController(
    private val receiptService: ReceiptService,
) {
    /** 201 for a new receipt, 200 when the invoice was already saved. */
    @PostMapping
    fun create(
        @Valid @RequestBody request: ImportReceiptRequest,
    ): ResponseEntity<CreateReceiptResponse> = receiptService.createFromQr(request).toResponseEntity()

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: UUID,
    ): ReceiptResponse = receiptService.get(id)

    /** Replaces the editable fields and items; returns the updated receipt with its recomputed status. */
    @PutMapping("/{id}")
    fun update(
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateReceiptRequest,
    ): ReceiptResponse = receiptService.update(id, request)
}
