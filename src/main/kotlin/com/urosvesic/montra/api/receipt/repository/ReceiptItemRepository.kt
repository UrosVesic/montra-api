package com.urosvesic.montra.api.receipt.repository

import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRowUpdate
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.util.UUID

/** montra.receipt_items read and written as [ReceiptItemRow]; callers check receipt ownership first. */
@Repository
class ReceiptItemRepository(
    private val jdbc: JdbcClient,
) {
    fun findItemsByReceiptId(receiptId: UUID): List<ReceiptItemRow> =
        jdbc
            .sql(
                """
                select id, receipt_id, line_no, name, gtin, quantity, unit_price, total,
                       tax_label, tax_rate, tax_base_amount, vat_amount
                from montra.receipt_items
                where receipt_id = :id
                order by line_no
                """.trimIndent(),
            ).param("id", receiptId)
            .query { rs, _ -> rs.toReceiptItemRow() }
            .list()

    /** Items grouped by receipt id, each list ordered by line number. */
    fun findItemsByReceiptIds(receiptIds: List<UUID>): Map<UUID, List<ReceiptItemRow>> {
        if (receiptIds.isEmpty()) return emptyMap()
        return jdbc
            .sql(
                """
                select id, receipt_id, line_no, name, gtin, quantity, unit_price, total,
                       tax_label, tax_rate, tax_base_amount, vat_amount
                from montra.receipt_items
                where receipt_id in (:ids)
                order by receipt_id, line_no
                """.trimIndent(),
            ).param("ids", receiptIds)
            .query { rs, _ -> rs.toReceiptItemRow() }
            .list()
            .groupBy { it.receiptId }
    }

    fun insertItem(item: ReceiptItemRow): ReceiptItemRow =
        jdbc
            .sql(
                """
                insert into montra.receipt_items (
                    receipt_id, line_no, name, gtin, quantity, unit_price, total,
                    tax_label, tax_rate, tax_base_amount, vat_amount)
                values (
                    :receiptId, :lineNo, :name, :gtin, :quantity, :unitPrice, :total,
                    :taxLabel, :taxRate, :taxBaseAmount, :vatAmount)
                returning id, receipt_id, line_no, name, gtin, quantity, unit_price, total,
                          tax_label, tax_rate, tax_base_amount, vat_amount
                """.trimIndent(),
            ).param("receiptId", item.receiptId)
            .param("lineNo", item.lineNo)
            .param("name", item.name)
            .param("gtin", item.gtin)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .param("taxBaseAmount", item.taxBaseAmount)
            .param("vatAmount", item.vatAmount)
            .query { rs, _ -> rs.toReceiptItemRow() }
            .single()

    /** Only the user-editable fields; gtin and tax amounts from the fiscal data are kept. */
    fun updateItem(
        id: UUID,
        item: ReceiptItemRowUpdate,
    ): ReceiptItemRow =
        jdbc
            .sql(
                """
                update montra.receipt_items
                set name = :name, quantity = :quantity, unit_price = :unitPrice, total = :total,
                    tax_label = :taxLabel, tax_rate = :taxRate
                where id = :id
                returning id, receipt_id, line_no, name, gtin, quantity, unit_price, total,
                          tax_label, tax_rate, tax_base_amount, vat_amount
                """.trimIndent(),
            ).param("id", id)
            .param("name", item.name)
            .param("quantity", item.quantity)
            .param("unitPrice", item.unitPrice)
            .param("total", item.total)
            .param("taxLabel", item.taxLabel)
            .param("taxRate", item.taxRate)
            .query { rs, _ -> rs.toReceiptItemRow() }
            .single()

    fun deleteItems(
        receiptId: UUID,
        itemIds: Collection<UUID>,
    ) {
        if (itemIds.isEmpty()) return
        jdbc
            .sql("delete from montra.receipt_items where receipt_id = :receiptId and id in (:ids)")
            .param("receiptId", receiptId)
            .param("ids", itemIds)
            .update()
    }

    private fun ResultSet.toReceiptItemRow() =
        ReceiptItemRow(
            id = getObject("id", UUID::class.java),
            receiptId = getObject("receipt_id", UUID::class.java),
            lineNo = getInt("line_no"),
            name = getString("name"),
            gtin = getString("gtin"),
            quantity = getBigDecimal("quantity"),
            unitPrice = getBigDecimal("unit_price"),
            total = getBigDecimal("total"),
            taxLabel = getString("tax_label"),
            taxRate = getBigDecimal("tax_rate"),
            taxBaseAmount = getBigDecimal("tax_base_amount"),
            vatAmount = getBigDecimal("vat_amount"),
        )
}
