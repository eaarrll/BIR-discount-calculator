package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM discounted_transactions ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<DiscountedTransaction>>

    @Query("SELECT * FROM discounted_transactions WHERE taxPeriod = :period ORDER BY date DESC")
    fun getTransactionsByPeriod(period: String): Flow<List<DiscountedTransaction>>

    @Query("SELECT DISTINCT taxPeriod FROM discounted_transactions ORDER BY taxPeriod DESC")
    fun getAllTaxPeriods(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: DiscountedTransaction): Long

    @Query("DELETE FROM discounted_transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Int)
}
