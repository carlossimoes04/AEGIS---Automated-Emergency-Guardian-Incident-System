package cmov.grupo16.aegis.feature_jarvis.domain.model

/**
 * All ecosystem actions that the A.E.G.I.S. voice assistant can trigger.
 */
enum class JarvisAction {
    OPEN_SCANNER,
    OPEN_MAP,
    OPEN_REPORT,
    OPEN_PROFILE,
    NEAREST_THREAT,
    EMERGENCY_REPORT,
    MARK_RESOLVED,
    CHAT_ONLY;

    companion object {
        fun fromString(raw: String?): JarvisAction {
            return entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: CHAT_ONLY
        }
    }
}

/**
 * Structured result returned by A.E.G.I.S. AI for a voice command.
 */
data class JarvisCommand(
    val action: JarvisAction,
    val reply: String,
    val reportType: String? = null,
    val reportDescription: String? = null
)