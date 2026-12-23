package com.example.taskspike

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class FileTaskStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun load_missingFileReturnsSuccessEmptyList() {
        val file = File(tempFolder.root, "tasks.json")
        val storage = FileTaskStorage(file)

        val result = storage.load()

        assertEquals(TaskLoadResult.Success(emptyList()), result)
    }

    @Test
    fun saveAndLoad_roundTripsUnicodeQuotesAndNewlines() {
        val file = File(tempFolder.root, "tasks.json")
        val storage = FileTaskStorage(file)
        val expected = listOf(
            Task(id = "1", title = "買い物リスト: \"りんご\" \\ ミルク", isCompleted = false),
            Task(id = "2", title = "改行を含む\nタスク", isCompleted = true),
        )

        storage.save(expected)
        val result = storage.load()

        assertEquals(TaskLoadResult.Success(expected), result)
        assertNoTempFiles(tempFolder.root)
    }

    @Test
    fun save_overwritesExistingFileWithoutLeavingTempFiles() {
        val file = File(tempFolder.root, "tasks.json")
        val storage = FileTaskStorage(file)

        storage.save(listOf(Task(id = "1", title = "古いタスク", isCompleted = false)))
        val updated = listOf(
            Task(id = "1", title = "古いタスク", isCompleted = true),
            Task(id = "2", title = "新しいタスク", isCompleted = false),
        )
        storage.save(updated)

        assertEquals(TaskLoadResult.Success(updated), storage.load())
        assertNoTempFiles(tempFolder.root)
    }

    @Test
    fun load_corruptedJsonReturnsCorrupted() {
        val cases = listOf(
            "",
            "{not-json",
            "{}",
            """[{"id":"1","title":"missing completed"}]""",
            """[{"id":123,"title":"wrong id type","isCompleted":false}]""",
            """[{"id":"1","title":"wrong flag type","isCompleted":"false"}]""",
            """[{"id":"   ","title":"blank id","isCompleted":false}]""",
        )

        for ((index, raw) in cases.withIndex()) {
            val file = File(tempFolder.root, "corrupt-$index.json")
            file.writeText(raw, Charsets.UTF_8)
            val result = FileTaskStorage(file).load()
            assertEquals("Case $index failed for input: $raw", TaskLoadResult.Corrupted, result)
        }
    }

    @Test
    fun load_directoryThrowsIoExceptionInsteadOfEmptyOrCorrupted() {
        val dir = tempFolder.newFolder("tasks_dir")
        val storage = FileTaskStorage(dir)

        try {
            storage.load()
            fail("Expected IOException when task store path is a directory")
        } catch (_: IOException) {
            // Expected
        }
    }

    @Test
    fun save_directoryTargetThrowsIoExceptionWithoutLeavingTempFiles() {
        val dir = tempFolder.newFolder("target_dir")
        val storage = FileTaskStorage(dir)

        try {
            storage.save(listOf(Task(id = "1", title = "保存できない", isCompleted = false)))
            fail("Expected IOException when saving to a directory path")
        } catch (_: IOException) {
            // Expected
        }
        assertNoTempFiles(tempFolder.root)
    }

    @Test
    fun save_parentIsRegularFileThrowsIoException() {
        val parentAsFile = tempFolder.newFile("not_a_dir")
        val target = File(parentAsFile, "tasks.json")
        val storage = FileTaskStorage(target)

        try {
            storage.save(listOf(Task(id = "1", title = "保存できない", isCompleted = false)))
            fail("Expected IOException when parent path is not a directory")
        } catch (_: IOException) {
            // Expected
        }
    }

    private fun assertNoTempFiles(dir: File) {
        val leftovers = dir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Unexpected temporary files left behind: $leftovers", leftovers.isEmpty())
    }
}
