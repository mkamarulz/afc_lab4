package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TicketDao {
    // Used ticket tracking
    @Query("SELECT * FROM used_tickets WHERE ticketId = :ticketId LIMIT 1")
    suspend fun getUsedTicket(ticketId: String): UsedTicketEntity?

    @Query("SELECT * FROM used_tickets ORDER BY COALESCE(exitedAt, enteredAt) DESC")
    fun observeUsedTickets(): Flow<List<UsedTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsedTicket(ticket: UsedTicketEntity)

    @Query("DELETE FROM used_tickets")
    suspend fun clearUsedTickets()

    // Scan log history
    @Query("SELECT * FROM scan_logs ORDER BY scannedAt DESC, id DESC")
    fun observeScanLogs(): Flow<List<ScanLogEntity>>

    @Insert
    suspend fun insertScanLog(log: ScanLogEntity)

    @Query("DELETE FROM scan_logs")
    suspend fun clearScanLogs()

    // Issued ticket convenience wallet (signed tickets returned by Flask server)
    @Query("SELECT * FROM issued_tickets ORDER BY issuedAt DESC LIMIT 20")
    fun observeIssuedTickets(): Flow<List<IssuedTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIssuedTicket(ticket: IssuedTicketEntity)

    @Query("DELETE FROM issued_tickets WHERE ticketId = :ticketId")
    suspend fun deleteIssuedTicket(ticketId: String)
}
