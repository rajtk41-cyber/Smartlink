package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiAutomationService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedWorkflowDraft(
    val name: String,
    val mode: TestingMode,
    val steps: List<String>,
    val refreshIntervalSec: Int,
    val scrollIntervalSec: Int,
    val sessionDurationSec: Int,
    val summary: String
)

class AiAutomationService {
    private val systemPrompt = content {
        text(
            "You are the SmartLink Pro QA Automation Architect. " +
                "Design strictly legitimate browser compatibility, scroll/readability, popup-detection, " +
                "page-load performance, and error-logging QA workflows for Android WebView testing. " +
                "NEVER propose clicking advertisements, clicking affiliate links, generating artificial ad traffic, " +
                "rotating IP addresses to disguise traffic, or bypassing anti-fraud systems."
        )
    }

    private val workflowSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short QA workflow name (max 60 chars)"),
            "mode" to Schema.enumeration(
                values = TestingMode.entries.map { it.name },
                description = "Best matching safe QA testing mode"
            ),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "4 to 8 ordered, safe QA testing steps (never ad clicking)"
            ),
            "refreshIntervalSec" to Schema.integer(description = "Refresh interval between 15 and 180 seconds"),
            "scrollIntervalSec" to Schema.integer(description = "Scroll interval between 5 and 60 seconds"),
            "sessionDurationSec" to Schema.integer(description = "Total session duration between 30 and 600 seconds"),
            "summary" to Schema.string(description = "Concise one-sentence explanation of the QA test goal")
        )
    )

    private fun workflowConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = workflowSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryWorkflowModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = workflowConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackWorkflowModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = workflowConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryDiagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackDiagModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateWorkflow(goal: String, targetUrl: String, deviceName: String): Result<GeneratedWorkflowDraft> {
        return try {
            val prompt = """
                Create a safe Android WebView QA workflow.
                Goal: ${goal.trim().ifBlank { "Test page layout responsiveness, scroll stability, popup blocking, and load errors" }}
                Target URL: ${targetUrl.trim().ifBlank { "https://example.com" }}
                Device preview profile: $deviceName
            """.trimIndent()

            val jsonString = runWithFallback(primaryWorkflowModel, fallbackWorkflowModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty workflow response."))
            }

            val obj = JSONObject(jsonString)
            val stepsArr = obj.optJSONArray("steps")
            val steps = buildList {
                if (stepsArr != null) {
                    for (i in 0 until stepsArr.length()) {
                        val s = stepsArr.optString(i).trim()
                        if (s.isNotBlank()) add(s.take(250))
                    }
                }
            }.ifEmpty { listOf("Open target URL", "Verify viewport meta tag", "Scroll content & capture errors") }

            val draft = GeneratedWorkflowDraft(
                name = obj.optString("name", "AI QA Workflow").take(100),
                mode = TestingMode.fromRaw(obj.optString("mode", TestingMode.SCROLL_REFRESH.name)),
                steps = steps,
                refreshIntervalSec = obj.optInt("refreshIntervalSec", 30).coerceIn(15, 180),
                scrollIntervalSec = obj.optInt("scrollIntervalSec", 10).coerceIn(5, 60),
                sessionDurationSec = obj.optInt("sessionDurationSec", 60).coerceIn(30, 600),
                summary = obj.optString("summary", "Automated responsive QA verification plan.")
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI workflow generation timed out", e)
            Result.failure(Exception("AI request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI workflow generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeLogs(logs: List<ActivityLog>): Result<String> {
        return try {
            val summaryInput = logs.take(25).joinToString("\n") { log ->
                "[${log.category}] ${log.tabLabel} ${log.url} status=${log.httpStatus} loadMs=${log.loadTimeMs} popup=${log.popupDetected} broken=${log.brokenPage}: ${log.message}"
            }.ifBlank { "No QA activity logs recorded yet." }

            val prompt = """
                Analyze these SmartLink Pro Android WebView QA logs and provide:
                1. Key reliability or popup findings
                2. Likely causes (HTTP, JS, layout, or network)
                3. 3 concrete engineering fixes (strictly compliant, no ad-click automation).

                Logs:
                $summaryInput
            """.trimIndent()

            val text = runWithFallback(primaryDiagModel, fallbackDiagModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty diagnostics report."))
            } else {
                Result.success(text.trim())
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI log diagnostics timed out", e)
            Result.failure(Exception("AI diagnostics timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI log diagnostics failed", e)
            Result.failure(e)
        }
    }
}
