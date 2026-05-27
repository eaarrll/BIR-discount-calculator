package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ReceiptItem(
    val name: String,
    val price: Double,
    val quantity: Int = 1,
    val isVatable: Boolean = true,
    val isDiscountable: Boolean = true
)
