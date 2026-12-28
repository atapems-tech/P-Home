package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.UnitEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "BuildingAiViewModel"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String
)

data class AiTriageResult(
    val title: String,
    val serviceCategory: String,
    val urgency: String,
    val summary: String,
    val diagnosisSteps: List<String>,
    val safetyNote: String,
    val matchedOfferTip: String
)

sealed interface AiTriageUiState {
    data object Idle : AiTriageUiState
    data object Loading : AiTriageUiState
    data class Success(val result: AiTriageResult) : AiTriageUiState
    data class Error(val message: String) : AiTriageUiState
}

class BuildingAiViewModel : ViewModel() {

    private val sharedSystemInstruction by lazy {
        content {
            text(
                "تو دستیار هوشمند فارسی سامانه مدیریت ساختمان و خدمات آپارتمانی هستی. " +
                    "پاسخ‌ها را دقیق، کوتاه، محترمانه، کاربردی و به زبان فارسی روان بنویس. " +
                    "فقط بر اساس اطلاعات واقعی ساختمان، تیکت‌ها، سفارش‌ها و آگهی‌های تخفیف‌دار ارائه‌شده راهنمایی کن و از ساختن اعداد یا داده‌های تخیلی خودداری کن."
            )
        }
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val triageSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short Persian title for the repair order or issue"),
                "serviceCategory" to Schema.enumeration(
                    values = listOf("ELEVATOR", "PLUMBING", "ELECTRICAL", "HVAC", "PARKING_GATE", "GENERAL"),
                    description = "Best matching apartment service category"
                ),
                "urgency" to Schema.enumeration(
                    values = listOf("NORMAL", "URGENT", "EMERGENCY"),
                    description = "Urgency level for technician dispatch"
                ),
                "summary" to Schema.string(description = "Concise Persian technical summary and next action"),
                "diagnosisSteps" to Schema.array(
                    items = Schema.string(),
                    description = "Up to 4 practical checks or steps in Persian"
                ),
                "safetyNote" to Schema.string(description = "Safety precaution in Persian while waiting for technician"),
                "matchedOfferTip" to Schema.string(description = "Suggestion referencing active discount offers if applicable, or empty")
            ),
            optionalProperties = listOf("matchedOfferTip")
        )
    }

    private fun createTriageModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = triageSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTriageModel by lazy {
        createTriageModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackTriageModel by lazy {
        createTriageModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val _chatUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val chatUiState: StateFlow<AiUiState> = _chatUiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _triageUiState = MutableStateFlow<AiTriageUiState>(AiTriageUiState.Idle)
    val triageUiState: StateFlow<AiTriageUiState> = _triageUiState.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun sendChatMessage(userPrompt: String, contextSummary: String) {
        val cleaned = userPrompt.trim()
        if (cleaned.isBlank()) return

        _messages.value = _messages.value + AiChatMessage(isUser = true, text = cleaned)
        val contextualInput = buildString {
            if (contextSummary.isNotBlank()) {
                appendLine("اطلاعات زنده ساختمان:")
                appendLine(contextSummary)
                appendLine()
            }
            append("پرسش کاربر: ")
            append(cleaned)
        }

        viewModelScope.launch {
            _chatUiState.value = AiUiState.Loading
            try {
                val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    val chat = model.startChat(history = conversationHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(contextualInput).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _chatUiState.value = AiUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(contextualInput) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _messages.value = _messages.value + AiChatMessage(isUser = false, text = replyText)
                    _chatUiState.value = AiUiState.Success(replyText)
                } else {
                    _chatUiState.value = AiUiState.Error("پاسخ معتبری از هوش مصنوعی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out after fallback attempt", e)
                _chatUiState.value = AiUiState.Error("پاسخ‌گویی هوش مصنوعی بیش از حد طول کشید. لطفاً دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat generation failed", e)
                _chatUiState.value = AiUiState.Error(e.localizedMessage ?: "خطا در ارتباط با سرویس هوش مصنوعی.")
            }
        }
    }

    fun analyzeIssueTriage(issueDescription: String, contextSummary: String) {
        val cleaned = issueDescription.trim()
        if (cleaned.isBlank()) {
            _triageUiState.value = AiTriageUiState.Error("لطفاً شرح خرابی یا نیاز خدماتی را وارد کنید.")
            return
        }

        val prompt = buildString {
            if (contextSummary.isNotBlank()) {
                appendLine("وضعیت فعلی ساختمان و آگهی‌های تخفیف فعال:")
                appendLine(contextSummary)
                appendLine()
            }
            appendLine("گزارش خرابی یا درخواست بررسی:")
            append(cleaned)
        }

        viewModelScope.launch {
            _triageUiState.value = AiTriageUiState.Loading
            try {
                val jsonString = runWithFallback(primaryTriageModel, fallbackTriageModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
                if (jsonString.isBlank()) {
                    _triageUiState.value = AiTriageUiState.Error("خروجی ساختاریافته از مدل دریافت نشد.")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val stepsJson = json.optJSONArray("diagnosisSteps")
                val steps = buildList {
                    if (stepsJson != null) {
                        for (i in 0 until stepsJson.length()) {
                            stepsJson.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                val result = AiTriageResult(
                    title = json.optString("title", cleaned.take(48)),
                    serviceCategory = json.optString("serviceCategory", RepairServiceCategory.GENERAL),
                    urgency = json.optString("urgency", RepairUrgency.NORMAL),
                    summary = json.optString("summary", ""),
                    diagnosisSteps = steps,
                    safetyNote = json.optString("safetyNote", ""),
                    matchedOfferTip = json.optString("matchedOfferTip", "")
                )
                _triageUiState.value = AiTriageUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Structured triage timed out after fallback attempt", e)
                _triageUiState.value = AiTriageUiState.Error("تحلیل هوشمند با وقفه زمانی مواجه شد. دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Structured triage generation failed", e)
                _triageUiState.value = AiTriageUiState.Error(e.localizedMessage ?: "خطا در تحلیل هوشمند خرابی.")
            }
        }
    }

    private var activeSessionKey: String? = null

    fun resetSessionIfChanged(sessionKey: String) {
        if (activeSessionKey != null && activeSessionKey != sessionKey) {
            clearChat()
            resetTriage()
        }
        activeSessionKey = sessionKey
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _chatUiState.value = AiUiState.Idle
    }

    fun resetTriage() {
        _triageUiState.value = AiTriageUiState.Idle
    }

    companion object {
        fun buildBuildingContextSummary(
            role: UserRole,
            building: BuildingEntity?,
            currentUnit: UnitEntity?,
            units: List<UnitEntity>,
            summary: FinancialSummary,
            tickets: List<MaintenanceTicketEntity>,
            repairOrders: List<RepairOrderEntity>,
            serviceOffers: List<ServiceOfferEntity>,
            formatCurrency: (Long) -> String
        ): String = buildString {
            appendLine("نقش کاربر فعلی: ${role.name}")
            if (building != null) {
                appendLine("ساختمان: ${building.name} | نشانی: ${building.address} | واحدها: ${units.size}/${building.totalUnits} | طبقات: ${building.totalFloors}")
            } else {
                appendLine("ساختمان هنوز پیکربندی اولیه نشده است.")
            }
            currentUnit?.let {
                appendLine("واحد انتخاب‌شده: واحد ${it.unitNumber} (بدهی: ${formatCurrency(it.currentDebt)})")
            }
            if (role == UserRole.MANAGER) {
                appendLine(
                    "خلاصه مالی: مانده صندوق ${formatCurrency(summary.totalBalance)}، هزینه کل ${formatCurrency(summary.totalExpenses)}، بدهی کل واحدها ${formatCurrency(summary.totalOutstandingDebt)}"
                )
            }
            val openTickets = tickets.count { it.status !in setOf("RESOLVED", "REJECTED", "CLOSED") }
            val activeOrders = repairOrders.count { it.status !in setOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED) }
            appendLine("تیکت‌های باز: $openTickets | سفارش‌های تعمیر فعال: $activeOrders")
            val activeOffers = serviceOffers.filter { it.isAvailable() }.take(5)
            if (activeOffers.isNotEmpty()) {
                appendLine("تخفیف‌های فعال تابلو سرویس‌کاران:")
                activeOffers.forEach { offer ->
                    appendLine("- ${offer.title} (${offer.discountPercent}٪ تخفیف، مبلغ ${formatCurrency(offer.discountedPrice)}، رشته ${RepairServiceCategory.persianLabel(offer.serviceCategory)})")
                }
            }
        }.trim()
    }
}
