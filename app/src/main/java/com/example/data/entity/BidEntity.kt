package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bids")
data class BidEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val solverId: String,
    val solverName: String,
    val solverPhone: String,
    val solverRating: Double = 5.0,
    val amount: Double,
    val message: String,
    val estimatedTime: String,
    val status: String = "PENDING", // "PENDING", "ACCEPTED", "REJECTED", "CANCELLED"
    val createdAt: Long = System.currentTimeMillis()
)
