package com.example.taskspike

import java.io.IOException
import java.util.UUID

enum class TaskError {
    LOAD_IO_FAILED,
    DATA_CORRUPTED,
    SAVE_FAILED,
}

data class TaskState(
    val tasks: List<Task> = emptyList(),
    val error: TaskError? = null,
    val isLoadFailed: Boolean = false,
)

/**
 * Plain Kotlin controller with no Compose or Android dependencies.
 *
 * Uses write-before-commit: in-memory state is updated only after [TaskStorage.save] succeeds.
 * Each state change replaces [currentState] with a new immutable [TaskState] and [List].
 */
class TaskController(
    private val storage: TaskStorage,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private var _state: TaskState = loadInitialState()

    val currentState: TaskState
        get() = _state

    private fun loadInitialState(): TaskState {
        return try {
            when (val result = storage.load()) {
                is TaskLoadResult.Success -> TaskState(
                    tasks = result.tasks.toList(),
                    error = null,
                    isLoadFailed = false,
                )
                TaskLoadResult.Corrupted -> TaskState(
                    tasks = emptyList(),
                    error = TaskError.DATA_CORRUPTED,
                    isLoadFailed = false,
                )
            }
        } catch (_: IOException) {
            TaskState(
                tasks = emptyList(),
                error = TaskError.LOAD_IO_FAILED,
                isLoadFailed = true,
            )
        }
    }

    fun addTask(rawTitle: String): Boolean {
        if (_state.isLoadFailed) {
            return false
        }
        val title = rawTitle.trim()
        if (title.isEmpty()) {
            return false
        }
        val nextTasks = _state.tasks + Task(
            id = idGenerator(),
            title = title,
            isCompleted = false,
        )
        return commit(nextTasks)
    }

    fun toggleTask(id: String): Boolean {
        if (_state.isLoadFailed) {
            return false
        }
        if (_state.tasks.none { it.id == id }) {
            return false
        }
        val nextTasks = _state.tasks.map { task ->
            if (task.id == id) task.copy(isCompleted = !task.isCompleted) else task
        }
        return commit(nextTasks)
    }

    private fun commit(nextTasks: List<Task>): Boolean {
        return try {
            storage.save(nextTasks)
            _state = TaskState(
                tasks = nextTasks.toList(),
                error = null,
                isLoadFailed = false,
            )
            true
        } catch (_: IOException) {
            _state = _state.copy(error = TaskError.SAVE_FAILED)
            false
        }
    }
}
