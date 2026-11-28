package com.example.pesatrack.data.local.dao

import androidx.room.*
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DetectedTransactionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: DetectedTransactionEntity): Long

    @Update
    suspend fun update(transaction: DetectedTransactionEntity)

    @Delete
    suspend fun delete(transaction: DetectedTransactionEntity)

    @Query("SELECT * FROM detected_transactions WHERE status = 'PENDING' ORDER BY timestamp DESC")
    fun getPendingTransactions(): Flow<List<DetectedTransactionEntity>>

    @Query("SELECT COUNT(*) FROM detected_transactions WHERE status = 'PENDING'")
    fun getPendingCount(): Flow<Int>

    @Query("SELECT * FROM detected_transactions ORDER BY timestamp DESC")
    fun getAllDetectedTransactions(): Flow<List<DetectedTransactionEntity>>

    @Query("SELECT * FROM detected_transactions WHERE referenceCode = :code LIMIT 1")
    suspend fun getByReferenceCode(code: String): DetectedTransactionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM detected_transactions WHERE referenceCode = :code)")
    suspend fun existsByReference(code: String): Boolean

    @Query("UPDATE detected_transactions SET status = 'APPROVED' WHERE id = :id")
    suspend fun markAsApproved(id: Long)

    @Query("UPDATE detected_transactions SET status = 'DISMISSED' WHERE id = :id")
    suspend fun markAsDismissed(id: Long)

    @Query("DELETE FROM detected_transactions WHERE status = 'DISMISSED'")
    suspend fun clearDismissed()
}
