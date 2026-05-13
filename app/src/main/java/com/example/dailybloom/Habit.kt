package com.example.dailybloom

data class Habit(
    val id: Int,
    val userId: Int,
    val name: String,
    val description: String?,
    val schedule: List<Int>,
    val createdAt: String,
    val deletedAt: String?
)