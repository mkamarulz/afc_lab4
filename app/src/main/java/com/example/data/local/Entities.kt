package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "used_tickets")
data class UsedTicketEntity(
    @PrimaryKey val ticketId: String,
    val originCode: String,
    val destinationCode: String,
    val status: String, // "ENTERED" or "EXITED"
    val enteredAt: Long?,
    val enteredStation: String?,
    val exitedAt: Long?,
    val exitedStation: String?,
)

@Entity(tableName = "scan_logs")
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketId: String?,
    val scannedAt: Long,
    val stationCode: String,
    val direction: String, // "ENTRY" or "EXIT"
    val allowed: Boolean,
    val reasonCode: String,
    val reasonTitle: String,
    val reasonMessage: String,
    val originCode: String?,
    val destinationCode: String?,
    val fareSen: Int?,
)

@Entity(tableName = "issued_tickets")
data class IssuedTicketEntity(
    @PrimaryKey val ticketId: String,
    val originCode: String,
    val destinationCode: String,
    val fareSen: Int,
    val issuedAt: Long,
    val expiresAt: Long,
    val stops: Int,
    val algorithm: String,
    val curve: String,
    val qrContent: String,
)
