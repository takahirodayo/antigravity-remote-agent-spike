package com.example.taskspike

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ApiSmokeTestSupportTest {
    @Test fun requestPinsHydrogenAndPreservesExpectedFields() {
        val request = buildInteractionRequest("hello", 1234L)
        assertEquals(ANTIGRAVITY_AGENT, request.getString("agent"))
        assertEquals("hello", request.getString("input"))
        assertEquals("remote", request.getString("environment"))
        assertTrue(request.getBoolean("background"))
        assertTrue(request.getBoolean("store"))
        val config = request.getJSONObject("agent_config")
        assertEquals(ANTIGRAVITY_MODEL, config.getString("model"))
        assertEquals(1234L, config.getLong("max_total_tokens"))
        assertFalse(request.has("api_key"))
        assertFalse(config.has("api_key"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun requestRejectsNonPositiveBudget() {
        buildInteractionRequest("hello", 0L)
    }

    @Test fun reportUsesWhitelistAndExcludesSensitiveAndUnboundedFields() {
        val response = JSONObject()
            .put("id", "interaction-secret")
            .put("input", "private prompt with \"quoted\" text")
            .put("result", "private generated content")
            .put("signature", "top-secret")
            .put("status", "completed")
            .put("model", ANTIGRAVITY_MODEL)
            .put("agent_config", JSONObject().put("signature", "nested-secret"))
            .put("usage_metadata", JSONObject()
                .put("input_tokens", 12)
                .put("output_tokens", 3)
                .put("total_tokens", 15)
                .put("api_key", "api-secret"))
        val report = buildDiagnosticReport("2026-12-24T12:00:00Z", 200, response.toString())
        val json = JSONObject(report)
        assertEquals(200, json.getInt("http_status"))
        assertEquals("completed", json.getString("response_status"))
        assertEquals(ANTIGRAVITY_MODEL, json.getString("response_model"))
        assertEquals(12, json.getJSONObject("usage").getInt("input_tokens"))
        listOf("interaction-secret", "private prompt", "private generated content",
            "top-secret", "nested-secret", "api-secret", "quoted", "\"input\"", "\"result\"",
            "\"signature\"", "\"id\"").forEach { assertFalse(report.contains(it)) }
    }

    @Test fun reportIgnoresUnknownStatusAndMalformedModel() {
        val response = JSONObject()
            .put("status", "private prompt text")
            .put("model", "private prompt text")
        val report = buildDiagnosticReport("now", 200, response.toString())
        assertFalse(report.contains("response_status"))
        assertFalse(report.contains("response_model"))
    }

    @Test fun cancellationIsEnabledForAllDocumentedNonTerminalStatuses() {
        assertTrue(isInteractionCancelable("""{"status":"queued"}"""))
        assertTrue(isInteractionCancelable("""{"status":"in_progress"}"""))
        assertTrue(isInteractionCancelable("""{"status":"requires_action"}"""))
        listOf("completed", "incomplete", "cancelled", "failed", "unknown").forEach { status ->
            assertFalse(isInteractionCancelable(JSONObject().put("status", status).toString()))
        }
        assertFalse(isInteractionCancelable("not-json"))
    }

    @Test fun reportRecordsRequiresActionStatus() {
        val response = JSONObject().put("status", "requires_action")
        val report = JSONObject(buildDiagnosticReport("now", 200, response.toString()))
        assertEquals("requires_action", report.getString("response_status"))
    }

    @Test fun reportRecordsAWellFormedResponseModelIdentifier() {
        val response = JSONObject().put("model", "gemini-4-hydrogen-preview")
        val report = JSONObject(buildDiagnosticReport("now", 200, response.toString()))
        assertEquals("gemini-4-hydrogen-preview", report.getString("response_model"))
    }

    @Test fun reportHandlesMissingAndNullUsage() {
        val report = buildDiagnosticReport("now", 204, JSONObject().put("usage_metadata", JSONObject.NULL).toString())
        assertFalse(JSONObject(report).has("usage"))
        assertFalse(JSONObject(report).has("response_parse_error"))
    }

    @Test fun malformedResponseNeverFallsBackToRawBody() {
        val report = buildDiagnosticReport("now", 500, """{"input":"private prompt", broken""")
        assertTrue(JSONObject(report).getBoolean("response_parse_error"))
        assertFalse(report.contains("private prompt"))
        assertFalse(report.contains("broken"))
    }

    @Test fun usageAcceptsOnlyNumericWhitelistedCounters() {
        val response = JSONObject().put("usage", JSONObject()
            .put("total_tokens", 42)
            .put("input_tokens", "private prompt")
            .put("unknown", 999))
        val usage = JSONObject(buildDiagnosticReport("now", 200, response.toString()))
            .getJSONObject("usage")
        assertEquals(42, usage.getInt("total_tokens"))
        assertEquals(1, usage.length())
    }
}
