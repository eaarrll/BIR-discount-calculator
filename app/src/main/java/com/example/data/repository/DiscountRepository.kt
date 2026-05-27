package com.example.data.repository

import com.example.data.db.DiscountedTransaction
import com.example.data.db.TransactionDao
import kotlinx.coroutines.flow.Flow

class DiscountRepository(private val transactionDao: TransactionDao) {
    val allTransactions: Flow<List<DiscountedTransaction>> = transactionDao.getAllTransactions()
    
    val allTaxPeriods: Flow<List<String>> = transactionDao.getAllTaxPeriods()

    fun getTransactionsByPeriod(period: String): Flow<List<DiscountedTransaction>> {
        return transactionDao.getTransactionsByPeriod(period)
    }

    suspend fun insertTransaction(transaction: DiscountedTransaction): Long {
        return transactionDao.insertTransaction(transaction)
    }

    suspend fun deleteTransactionById(id: Int) {
        transactionDao.deleteTransactionById(id)
    }
}
