package com.example.taskspike

data class Task(
    val id: String,
    val title: String,
    val isCompleted: Boolean = false,
)
