package com.example.nexora.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey val ruleKey: String,
    val title: String,
    val description: String,
    val isEnabled: Boolean,
    val requiresConfirmation: Boolean
)
