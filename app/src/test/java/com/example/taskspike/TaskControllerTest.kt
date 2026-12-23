package com.example.taskspike

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TaskControllerTest {

    private class FakeTaskStorage(
        var loadBehavior: () -> TaskLoadResult = { TaskLoadResult.Success(emptyList()) },
        var shouldFailSave: Boolean = false,
    ) : TaskStorage {
        var persisted: List<Task> = emptyList()
        var saveCallCount: Int = 0

        override fun load(): TaskLoadResult = loadBehavior()

        override fun save(tasks: List<Task>) {
            saveCallCount += 1
            if (shouldFailSave) {
                throw IOException("Simulated save failure")
            }
            persisted = tasks.toList()
        }
    }

    private fun sequentialIds(): () -> String {
        var next = 1
        return { "task-${next++}" }
    }

    @Test
    fun addTask_trimsTitleAndPersistsIncompleteTask() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())

        val added = controller.addTask("  牛乳を買う  ")

        assertTrue(added)
        assertEquals(
            listOf(Task(id = "task-1", title = "牛乳を買う", isCompleted = false)),
            controller.currentState.tasks,
        )
        assertEquals(controller.currentState.tasks, storage.persisted)
        assertNull(controller.currentState.error)
        assertFalse(controller.currentState.isLoadFailed)
        assertEquals(1, storage.saveCallCount)
    }

    @Test
    fun addTask_rejectsBlankTitleWithoutSaving() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())

        assertFalse(controller.addTask(""))
        assertFalse(controller.addTask("   \t\n  "))
        assertTrue(controller.currentState.tasks.isEmpty())
        assertEquals(0, storage.saveCallCount)
    }

    @Test
    fun toggleTask_switchesCompletionBothWays() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())
        assertTrue(controller.addTask("テストを書く"))

        assertTrue(controller.toggleTask("task-1"))
        assertTrue(controller.currentState.tasks.single().isCompleted)
        assertTrue(storage.persisted.single().isCompleted)

        assertTrue(controller.toggleTask("task-1"))
        assertFalse(controller.currentState.tasks.single().isCompleted)
        assertFalse(storage.persisted.single().isCompleted)
        assertEquals(3, storage.saveCallCount)
    }

    @Test
    fun toggleTask_unknownIdReturnsFalseWithoutSaving() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())
        assertTrue(controller.addTask("既存タスク"))
        val savesBefore = storage.saveCallCount

        val result = controller.toggleTask("missing-id")

        assertFalse(result)
        assertEquals(savesBefore, storage.saveCallCount)
        assertEquals(listOf(Task(id = "task-1", title = "既存タスク", isCompleted = false)), controller.currentState.tasks)
        assertNull(controller.currentState.error)
    }

    @Test
    fun restart_restoresPersistedTasks() {
        val storage = FakeTaskStorage()
        val firstSession = TaskController(storage, sequentialIds())
        assertTrue(firstSession.addTask("タスクA"))
        assertTrue(firstSession.addTask("タスクB"))
        assertTrue(firstSession.toggleTask("task-1"))

        storage.loadBehavior = { TaskLoadResult.Success(storage.persisted) }
        val restartedSession = TaskController(storage, sequentialIds())

        assertEquals(
            listOf(
                Task(id = "task-1", title = "タスクA", isCompleted = true),
                Task(id = "task-2", title = "タスクB", isCompleted = false),
            ),
            restartedSession.currentState.tasks,
        )
        assertNull(restartedSession.currentState.error)
    }

    @Test
    fun saveFailureOnAdd_keepsInMemoryStateAndReportsErrorThenClearsOnSuccess() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())
        assertTrue(controller.addTask("最初のタスク"))

        storage.shouldFailSave = true
        val failedAdd = controller.addTask("失敗するタスク")

        assertFalse(failedAdd)
        assertEquals(
            listOf(Task(id = "task-1", title = "最初のタスク", isCompleted = false)),
            controller.currentState.tasks,
        )
        assertEquals(storage.persisted, controller.currentState.tasks)
        assertEquals(TaskError.SAVE_FAILED, controller.currentState.error)

        storage.shouldFailSave = false
        val recoveredAdd = controller.addTask("再試行タスク")

        assertTrue(recoveredAdd)
        assertEquals(2, controller.currentState.tasks.size)
        assertEquals(storage.persisted, controller.currentState.tasks)
        assertNull(controller.currentState.error)
    }

    @Test
    fun saveFailureOnToggle_keepsInMemoryStateAndReportsError() {
        val storage = FakeTaskStorage()
        val controller = TaskController(storage, sequentialIds())
        assertTrue(controller.addTask("変更前タスク"))

        storage.shouldFailSave = true
        val failedToggle = controller.toggleTask("task-1")

        assertFalse(failedToggle)
        assertFalse(controller.currentState.tasks.single().isCompleted)
        assertFalse(storage.persisted.single().isCompleted)
        assertEquals(TaskError.SAVE_FAILED, controller.currentState.error)
    }

    @Test
    fun corruptedDataOnLoad_fallsBackToEmptyWithErrorAndAllowsRecovery() {
        val storage = FakeTaskStorage(loadBehavior = { TaskLoadResult.Corrupted })
        val controller = TaskController(storage, sequentialIds())

        assertTrue(controller.currentState.tasks.isEmpty())
        assertEquals(TaskError.DATA_CORRUPTED, controller.currentState.error)
        assertFalse(controller.currentState.isLoadFailed)

        assertTrue(controller.addTask("復旧後のタスク"))
        assertEquals(1, controller.currentState.tasks.size)
        assertNull(controller.currentState.error)
    }

    @Test
    fun ioFailureOnLoad_setsLoadFailedAndBlocksOverwritingSaves() {
        val storage = FakeTaskStorage(loadBehavior = { throw IOException("Disk read failed") })
        val controller = TaskController(storage, sequentialIds())

        assertTrue(controller.currentState.tasks.isEmpty())
        assertEquals(TaskError.LOAD_IO_FAILED, controller.currentState.error)
        assertTrue(controller.currentState.isLoadFailed)

        assertFalse(controller.addTask("新規タスク"))
        assertFalse(controller.toggleTask("any-id"))
        assertEquals(0, storage.saveCallCount)
        assertEquals(TaskError.LOAD_IO_FAILED, controller.currentState.error)
    }
}
