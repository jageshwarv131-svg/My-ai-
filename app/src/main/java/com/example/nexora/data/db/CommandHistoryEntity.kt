package com.example.nexora.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawCommand: String,
    val normalizedCommand: String,
    val intentType: String,
    val responseMessage: String,
    val isSuccess: Boolean,
    val languageTag: String,
    val timestamp: Long = System.currentTimeMillis()
)
