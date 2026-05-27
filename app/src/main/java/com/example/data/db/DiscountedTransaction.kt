package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.model.ReceiptItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

@Entity(tableName = "discounted_transactions")
data class DiscountedTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: Long = System.currentTimeMillis(),
    val customerName: String,
    val idNo: String,
    val customerType: String, // "SENIOR" or "PWD"
    val totalGrossAmount: Double, // total original retail price (VAT-inclusive)
    val vatExemptSales: Double, // sales portion net of VAT (before 20% discount)
    val vatAmountStripped: Double, // 12% VAT amount subtracted from eligible items
    val discountAmount: Double, // 20% discount amount
    val nonDiscountableTotal: Double, // total of items that were not discountable
    val finalPayableAmount: Double, // final price paid by PWD/Senior
    val taxPeriod: String, // format "YYYY-MM" (e.g. "2026-05") for monthly summaries
    val itemsJson: String // Serialized List<ReceiptItem>
)

class Converters {
    private val moshi = Moshi.Builder().build()
    private val listType = Types.newParameterizedType(List::class.java, ReceiptItem::class.java)
    private val adapter = moshi.adapter<List<ReceiptItem>>(listType)

    @TypeConverter
    fun fromJson(json: String?): List<ReceiptItem> {
        if (json.isNullOrEmpty()) return emptyList()
        return adapter.fromJson(json) ?: emptyList()
    }

    @TypeConverter
    fun toJson(list: List<ReceiptItem>?): String {
        if (list == null) return "[]"
        return adapter.toJson(list)
    }
}
