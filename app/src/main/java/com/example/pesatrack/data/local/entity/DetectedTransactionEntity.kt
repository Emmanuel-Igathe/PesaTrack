package com.example.pesatrack.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "detected_transactions",
    indices = [Index(value = ["referenceCode"], unique = true)]
)
data class DetectedTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceCode: String?,
    val sender: String, // e.g. "MPESA", "Equity Bank", "WhatsApp", "Google Messages"
    val rawMessage: String,
    val amount: Double,
    val currency: String = "KES",
    val type: String, // "EXPENSE", "INCOME", "SAVINGS"
    val suggestedCategoryName: String,
    val counterparty: String, // Merchant / recipient / sender name
    val timestamp: Long,
    val status: String = STATUS_PENDING // "PENDING", "APPROVED", "DISMISSED"
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_APPROVED = "APPROVED"
        const val STATUS_DISMISSED = "DISMISSED"
    }
}
