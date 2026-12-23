package com.example.taskspike

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storage = FileTaskStorage(File(filesDir, "tasks.json"))
        val controller = TaskController(storage)

        setContent {
            MaterialTheme {
                var uiState by remember { mutableStateOf(controller.currentState) }

                TaskScreen(
                    state = uiState,
                    onAddTask = { rawTitle ->
                        val added = controller.addTask(rawTitle)
                        uiState = controller.currentState
                        added
                    },
                    onToggleTask = { id ->
                        controller.toggleTask(id)
                        uiState = controller.currentState
                    },
                )
            }
        }
    }
}
