package com.wallet.peoplesbank.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WalletTransaction>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<WalletTransaction>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreDuplicate(transaction: WalletTransaction): Long

    @Update
    suspend fun update(transaction: WalletTransaction)

    @Delete
    suspend fun delete(transaction: WalletTransaction)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
