package io.ak1.paper.domain.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * Model tier, resolved to a concrete model by the backing service: FAST for
 * cheap instant transforms (summarize, title, action items), SMART for
 * ask-my-notes. Clients never name models — tiers survive model upgrades.
 */
enum class AiTier { FAST, SMART }

/** One chat turn; [role] is "user" or "assistant". */
data class AiMessage(val role: String, val content: String)

/** The daily allowance on the server-funded path ran out (BYO key is never quota'd). */
class AiQuotaExceededException(message: String) : Exception(message)

/** The server-funded path has no AI configured (proxy answered 503). */
class AiUnavailableException(message: String) : Exception(message)

/**
 * The AI seam. Like [io.ak1.paper.domain.sync.SyncBackend], the open-source
 * build binds [NoOpAiService] and all AI chrome stays hidden; local modules
 * contribute real implementations (server proxy / bring-your-own key).
 */
interface AiService {

    /**
     * Whether an AI path is currently usable — a signed-in account (server
     * proxy) or a stored API key (direct). UI shows AI affordances only
     * while this is true.
     */
    val available: Flow<Boolean>

    /** One-shot completion; returns the assistant's text. */
    suspend fun complete(
        tier: AiTier,
        system: String,
        messages: List<AiMessage>,
        maxTokens: Int = 1024,
    ): String

    /**
     * Streaming completion for conversational surfaces; emits text deltas.
     * Default adapts [complete] into a single emission, so non-streaming
     * backends stay correct.
     */
    fun stream(
        tier: AiTier,
        system: String,
        messages: List<AiMessage>,
        maxTokens: Int = 1024,
    ): Flow<String> = flow { emit(complete(tier, system, messages, maxTokens)) }
}

/** For builds without an AI backend: never available, never called. */
object NoOpAiService : AiService {
    override val available: Flow<Boolean> = flowOf(false)

    override suspend fun complete(
        tier: AiTier,
        system: String,
        messages: List<AiMessage>,
        maxTokens: Int,
    ): String = error("AI is not available in this build")
}
