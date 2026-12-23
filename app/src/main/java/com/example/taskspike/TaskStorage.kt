package com.example.taskspike

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

sealed interface TaskLoadResult {
    data class Success(val tasks: List<Task>) : TaskLoadResult
    data object Corrupted : TaskLoadResult
}

interface TaskStorage {
    /**
     * Loads persisted tasks.
     *
     * Returns [TaskLoadResult.Success] with an empty list when no store file exists yet.
     * Returns [TaskLoadResult.Corrupted] when the file is readable but contains invalid JSON/schema.
     * Throws [IOException] on ordinary I/O failures so callers never mistake them for an empty list.
     */
    @Throws(IOException::class)
    fun load(): TaskLoadResult

    /**
     * Persists [tasks]. Throws [IOException] on any failure.
     */
    @Throws(IOException::class)
    fun save(tasks: List<Task>)
}

/**
 * JSON file-backed [TaskStorage] compatible with minSdk 24 (no java.nio.file API 26 dependency).
 *
 * Writes to a temporary file in the same directory as [file], calls `fd.sync()`, and replaces
 * [file] via [File.renameTo]. On Android internal storage (POSIX same-directory rename), this is
 * expected to replace atomically, though [File.renameTo] itself does not guarantee strict
 * atomicity across all platforms and filesystems. If replacement fails, [IOException] is thrown
 * without deleting the existing [file].
 */
class FileTaskStorage(private val file: File) : TaskStorage {

    override fun load(): TaskLoadResult {
        if (!file.exists()) {
            return TaskLoadResult.Success(emptyList())
        }
        if (file.isDirectory) {
            throw IOException("Task store path is a directory")
        }

        val raw = file.readText(Charsets.UTF_8)
        return parseTasks(raw)
    }

    override fun save(tasks: List<Task>) {
        val bytes = serializeTasks(tasks).toByteArray(Charsets.UTF_8)
        val parentDir = file.absoluteFile.parentFile
            ?: throw IOException("Task store file has no parent directory")

        if (!parentDir.exists() && !parentDir.mkdirs() && !parentDir.isDirectory) {
            throw IOException("Failed to create task store directory")
        }
        if (file.isDirectory) {
            throw IOException("Task store path is a directory")
        }

        val tempFile = File.createTempFile("tasks", ".tmp", parentDir)
        var replaced = false
        try {
            FileOutputStream(tempFile).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            if (!tempFile.renameTo(file)) {
                throw IOException("Failed to replace task store file")
            }
            replaced = true
        } finally {
            if (!replaced && tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun parseTasks(raw: String): TaskLoadResult {
        return try {
            val array = JSONArray(raw)
            val parsed = ArrayList<Task>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.opt("id")
                val title = obj.opt("title")
                val isCompleted = obj.opt("isCompleted")
                if (id !is String || id.isBlank() ||
                    title !is String || title.isBlank() ||
                    isCompleted !is Boolean
                ) {
                    return TaskLoadResult.Corrupted
                }
                parsed.add(Task(id = id, title = title, isCompleted = isCompleted))
            }
            TaskLoadResult.Success(parsed)
        } catch (_: JSONException) {
            TaskLoadResult.Corrupted
        }
    }

    private fun serializeTasks(tasks: List<Task>): String {
        val array = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("title", task.title)
            obj.put("isCompleted", task.isCompleted)
            array.put(obj)
        }
        return array.toString()
    }
}
