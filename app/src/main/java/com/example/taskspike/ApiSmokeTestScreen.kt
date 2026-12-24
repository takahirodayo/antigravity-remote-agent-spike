package com.example.taskspike

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

private data class ApiResponse(val code: Int, val body: String)

private val apiExecutor = Executors.newSingleThreadExecutor()
private val mainHandler = Handler(Looper.getMainLooper())

private fun httpRequest(
    url: String,
    method: String,
    apiKey: String,
    body: String? = null,
): ApiResponse {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 90_000
        setRequestProperty("x-goog-api-key", apiKey)
        setRequestProperty("Api-Revision", "2026-05-20")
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
    var apiKey by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("Return exactly: API connection successful.") }
    var maxTotalTokens by remember { mutableStateOf("10000") }
    var interactionId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("未実行") }
    var copyStatus by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    fun cancelInteraction() {
        val credential = apiKey.trim()
        val currentId = interactionId.trim()
        if (credential.isEmpty() || currentId.isEmpty()) {
            result = "APIキーとInteraction IDが必要です。"
            return
        }
        busy = true
        result = "キャンセル要求中…"
        apiExecutor.execute {
            val response = try {
                httpRequest(
                    "https://generativelanguage.googleapis.com/v1beta/interactions/$currentId/cancel",
                    "POST",
                    credential,
                )
            } catch (error: Exception) {
                ApiResponse(-1, error.javaClass.simpleName + ": " + (error.message ?: ""))
            }
            mainHandler.post {
                busy = false
                result = "Cancel HTTP ${response.code}\n${response.body}"
            }
        }
    }

    fun execute(poll: Boolean) {
        val credential = apiKey.trim()
        if (credential.isEmpty()) {
            result = "Gemini API keyを入力してください。"
            return
        }
        if (poll && interactionId.isBlank()) {
            result = "先にInteractionを開始してください。"
            return
        }
        val tokenBudget = if (poll) null else maxTotalTokens.trim().toLongOrNull()
        if (!poll && (tokenBudget == null || tokenBudget <= 0L)) {
            result = "最大トークン数には1以上の整数を入力してください。"
            return
        }

        busy = true
        if (!poll) interactionId = ""
        result = if (poll) "状態・結果を取得中…" else "Antigravity API呼び出し中…"
        val currentPrompt = prompt
        val currentId = interactionId.trim()

        apiExecutor.execute {
            val response = try {
                if (poll) {
                    httpRequest(
                        "https://generativelanguage.googleapis.com/v1beta/interactions/$currentId",
                        "GET",
                        credential,
                    )
                } else {
                    val agentConfig = JSONObject()
                        .put("type", "antigravity")
                        .put("max_total_tokens", tokenBudget)
                    val body = JSONObject()
                        .put("agent", "antigravity-preview-09-2026")
                        .put("input", currentPrompt)
                        .put("environment", "remote")
                        .put("background", true)
                        .put("store", true)
                        .put("agent_config", agentConfig)
                        .toString()
                    httpRequest(
                        "https://generativelanguage.googleapis.com/v1beta/interactions",
                        "POST",
                        credential,
                        body,
                    )
                }
            } catch (error: Exception) {
                ApiResponse(-1, error.javaClass.simpleName + ": " + (error.message ?: ""))
            }

            mainHandler.post {
                busy = false
                result = "HTTP ${response.code}\n${response.body}"
                if (!poll && response.code in 200..299) {
                    try {
                        val id = JSONObject(response.body).optString("id")
                        if (id.isNotBlank() && id != "null") interactionId = id
                    } catch (_: Exception) {
                        // Raw response remains visible if the response shape changes.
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
            Text("Antigravity API Smoke Test", style = MaterialTheme.typography.headlineSmall)
            Text("APIキーは画面のメモリ上だけで使用し、アプリには保存しません。")
            Text(
                "Background実行では入力と結果がGoogle側に保存されます（無料枠1日・有料枠55日）。無料枠では内容がGoogle製品の改善に使われる場合があります。機密情報は入力しないでください。",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Gemini API key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Prompt") },
                minLines = 2,
            )
            OutlinedTextField(
                value = maxTotalTokens,
                onValueChange = { maxTotalTokens = it.filter(Char::isDigit) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("最大トークン数（初期値 10000）") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
            Text(
                "上限到達時は incomplete で終了します。上限判定はモデルステップ間のため、実使用量が1ステップ分だけ超える場合があります。",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(enabled = !busy, onClick = { execute(false) }) {
                Text("Interactionを開始")
            }
            Button(enabled = !busy && interactionId.isNotBlank(), onClick = { execute(true) }) {
                Text("状態・結果を取得")
            }
            Button(enabled = !busy && interactionId.isNotBlank(), onClick = { cancelInteraction() }) {
                Text("実行中のInteractionをキャンセル")
            }
            if (interactionId.isNotBlank()) Text("Interaction ID: $interactionId")
            if (busy) CircularProgressIndicator()
            Text("結果", style = MaterialTheme.typography.titleMedium)
            Button(
                enabled = result != "未実行",
                onClick = {
                    val safeResult = result.replace(
                        Regex("\\\"signature\\\"\\s*:\\s*\\\"[^\\\"]*\\\""),
                        "\\\"signature\\\":\\\"[REDACTED]\\\"",
                    )
                    val report = buildString {
                        appendLine("Antigravity API Smoke Test")
                        appendLine("Captured at: ${java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US).format(java.util.Date())}")
                        appendLine("Interaction ID: ${interactionId.ifBlank { "(none)" }}")
                        appendLine()
                        appendLine(safeResult)
                    }
                    clipboard.setText(AnnotatedString(report))
                    copyStatus = "テスト結果をクリップボードにコピーしました（署名は除外済み）"
                },
            ) {
                Text("テスト結果をコピー")
            }
            if (copyStatus.isNotBlank()) {
                Text(copyStatus, style = MaterialTheme.typography.bodySmall)
            }
            Text(result)
        }
    }
}
