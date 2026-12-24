package com.example.taskspike

import org.json.JSONObject

internal const val ANTIGRAVITY_MODEL = "gemini-4-hydrogen"
internal const val ANTIGRAVITY_AGENT = "antigravity-preview-09-2026"

internal fun buildInteractionRequest(prompt: String, maxTotalTokens: Long): JSONObject {
    require(maxTotalTokens > 0L) { "maxTotalTokens must be positive" }
    val agentConfig = JSONObject()
        .put("type", "antigravity")
        .put("model", ANTIGRAVITY_MODEL)
        .put("max_total_tokens", maxTotalTokens)
    return JSONObject()
        .put("agent", ANTIGRAVITY_AGENT)
        .put("input", prompt)
        .put("environment", "remote")
        .put("background", true)
        .put("store", true)
        .put("agent_config", agentConfig)
}

internal fun isInteractionCancelable(responseBody: String): Boolean {
    return try {
        // Google documents queued, in_progress, and requires_action as cancellable.
        JSONObject(responseBody).optString("status") in
            setOf("queued", "in_progress", "requires_action")
    } catch (_: Exception) {
        false
    }
}

/**
 * Builds a deliberately small diagnostic payload. Never copies raw response text:
 * only enumerated status/model values and numeric usage counters can cross the boundary.
 */
internal fun buildDiagnosticReport(
    capturedAt: String,
    httpStatus: Int,
    responseBody: String,
): String {
    val report = JSONObject()
        .put("captured_at", capturedAt)
        .put("http_status", httpStatus)
        .put("agent", ANTIGRAVITY_AGENT)
        .put("environment", "remote")
        .put("requested_model", ANTIGRAVITY_MODEL)

    try {
        val response = JSONObject(responseBody)
        val status = response.optString("status")
        if (status in setOf(
                "queued", "in_progress", "requires_action",
                "completed", "incomplete", "cancelled", "failed",
            )
        ) {
            report.put("response_status", status)
        }

        val responseModel = response.optString("model").ifBlank {
            response.optJSONObject("agent_config")?.optString("model").orEmpty()
        }
        if (responseModel.matches(Regex("[A-Za-z0-9._-]{1,100}"))) {
            report.put("response_model", responseModel)
        }

        val usage = response.optJSONObject("usage_metadata")
            ?: response.optJSONObject("usage")
        if (usage != null) {
            val safeUsage = JSONObject()
            val allowedCounters = setOf(
                "input_tokens", "output_tokens", "thought_tokens",
                "total_tokens", "cached_tokens", "tool_use_tokens",
            )
            for (key in allowedCounters) {
                if (usage.has(key) && !usage.isNull(key)) {
                    val value = usage.opt(key)
                    if (value is Number) safeUsage.put(key, value)
                }
            }
            if (safeUsage.length() > 0) report.put("usage", safeUsage)
        }
    } catch (_: Exception) {
        report.put("response_parse_error", true)
    }

    return report.toString(2)
}
