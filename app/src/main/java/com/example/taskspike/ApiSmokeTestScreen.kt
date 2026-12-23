package com.example.taskspike

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

private enum class ApiProvider { ANTIGRAVITY, COPILOT }

private data class ApiResponse(val code: Int, val body: String)

private val apiExecutor = Executors.newSingleThreadExecutor()
private val mainHandler = Handler(Looper.getMainLooper())

private fun httpRequest(
    url: String,
    method: String,
    headers: Map<String, String>,
    body: String? = null,
): ApiResponse {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 90_000
        headers.forEach { (key, value) -> setRequestProperty(key, value) }
        if (body != null) {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
    }
    return try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
        } ?: ""
        ApiResponse(code, text)
    } finally {
        connection.disconnect()
    }
}

@Composable
fun ApiSmokeTestScreen() {
    var provider by remember { mutableStateOf(ApiProvider.ANTIGRAVITY) }
    var googleKey by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    var repository by remember { mutableStateOf("takahirodayo/antigravity-remote-agent-spike") }
    var prompt by remember { mutableStateOf("Return exactly: API connection successful.") }
    var taskId by remember { mutableStateOf("") }
    var taskProvider by remember { mutableStateOf<ApiProvider?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("未実行") }

    fun execute(poll: Boolean) {
        val selected = if (poll) taskProvider ?: provider else provider
        val credential = if (selected == ApiProvider.ANTIGRAVITY) googleKey.trim() else githubToken.trim()
        if (credential.isEmpty()) {
            result = "認証情報を入力してください。"
            return
        }
        if (selected == ApiProvider.COPILOT && !poll &&
            !repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))
        ) {
            result = "Repository は owner/name 形式で入力してください。"
            return
        }
        if (poll && taskId.isBlank()) {
            result = "先にタスクを開始してください。"
            return
        }

        busy = true
        result = if (poll) "状態を取得中…" else "API呼び出し中…"
        val currentPrompt = prompt
        val currentRepo = repository.trim()
        val currentId = taskId.trim()

        apiExecutor.execute {
            val response = try {
                when (selected) {
                    ApiProvider.ANTIGRAVITY -> {
                        val headers = mapOf(
                            "x-goog-api-key" to credential,
                            "Api-Revision" to "2026-05-20",
                        )
                        if (poll) {
                            httpRequest(
                                "https://generativelanguage.googleapis.com/v1beta/interactions/$currentId",
                                "GET",
                                headers,
                            )
                        } else {
                            val body = JSONObject()
                                .put("agent", "antigravity-preview-09-2026")
                                .put("input", currentPrompt)
                                .put("environment", "remote")
                                .put("background", true)
                                .toString()
                            httpRequest(
                                "https://generativelanguage.googleapis.com/v1beta/interactions",
                                "POST",
                                headers,
                                body,
                            )
                        }
                    }
                    ApiProvider.COPILOT -> {
                        val headers = mapOf(
                            "Accept" to "application/vnd.github+json",
                            "X-GitHub-Api-Version" to "2022-11-28",
                            "Authorization" to "Bearer $credential",
                        )
                        if (poll) {
                            httpRequest(
                                "https://api.github.com/agents/repos/$currentRepo/tasks/$currentId",
                                "GET",
                                headers,
                            )
                        } else {
                            val body = JSONObject()
                                .put("prompt", currentPrompt)
                                .put("create_pull_request", false)
                                .toString()
                            httpRequest(
                                "https://api.github.com/agents/repos/$currentRepo/tasks",
                                "POST",
                                headers,
                                body,
                            )
                        }
                    }
                }
            } catch (error: Exception) {
                ApiResponse(-1, error.javaClass.simpleName + ": " + (error.message ?: ""))
            }

            mainHandler.post {
                busy = false
                result = "HTTP ${response.code}\n${response.body}"
                if (!poll && response.code in 200..299) {
                    try {
                        val json = JSONObject(response.body)
                        val id = json.optString("id")
                        if (id.isNotBlank() && id != "null") {
                            taskId = id
                            taskProvider = selected
                        }
                    } catch (_: Exception) {
                        // Keep the raw response visible for inspection.
                    }
                }
            }
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Android API Smoke Test", style = MaterialTheme.typography.headlineSmall)
            Text("認証情報はこの画面のメモリ上だけで使用し、保存しません。")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { provider = ApiProvider.ANTIGRAVITY }) {
                    Text(if (provider == ApiProvider.ANTIGRAVITY) "● Antigravity" else "Antigravity")
                }
                Button(onClick = { provider = ApiProvider.COPILOT }) {
                    Text(if (provider == ApiProvider.COPILOT) "● Copilot" else "Copilot")
                }
            }

            if (provider == ApiProvider.ANTIGRAVITY) {
                OutlinedTextField(
                    value = googleKey,
                    onValueChange = { googleKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gemini API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            } else {
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("GitHub user token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = repository,
                    onValueChange = { repository = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Repository (owner/name)") },
                    singleLine = true,
                )
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Prompt") },
                minLines = 2,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { execute(false) }) {
                    Text("APIを呼び出す")
                }
                Button(enabled = !busy && taskId.isNotBlank(), onClick = { execute(true) }) {
                    Text("状態・結果を取得")
                }
            }
            if (busy) CircularProgressIndicator()
            if (taskId.isNotBlank()) Text("Task ID: $taskId")
            Text("結果", style = MaterialTheme.typography.titleMedium)
            Text(result)
        }
    }
}
