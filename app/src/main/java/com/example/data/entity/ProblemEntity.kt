package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "problems")
data class ProblemEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val userPhone: String,
    val userAddress: String,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val isPhysical: Boolean,
    val latitude: Double,
    val longitude: Double,
    val minBudget: Double,
    val maxBudget: Double,
    val urgency: String, // "সাধারণ", "জরুরি", "খুব জরুরি"
    val status: String = "OPEN", // "OPEN", "IN_PROGRESS", "COMPLETED", "CANCELLED"
    val bidsCount: Int = 0,
    val acceptedBidId: String? = null,
    val acceptedSolverId: String? = null,
    val acceptedSolverName: String? = null,
    val acceptedAmount: Double? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
