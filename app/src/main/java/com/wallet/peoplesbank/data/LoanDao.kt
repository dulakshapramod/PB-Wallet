package com.wallet.peoplesbank.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LoanRecord>>

    @Query("SELECT * FROM loans ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<LoanRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(loan: LoanRecord): Long

    @Update
    suspend fun update(loan: LoanRecord)

    @Delete
    suspend fun delete(loan: LoanRecord)

    @Query("DELETE FROM loans")
    suspend fun deleteAll()
}
