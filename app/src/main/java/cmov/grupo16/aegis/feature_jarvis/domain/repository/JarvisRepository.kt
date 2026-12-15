package cmov.grupo16.aegis.feature_jarvis.domain.repository

import cmov.grupo16.aegis.core.network.NetworkResult
import cmov.grupo16.aegis.feature_jarvis.domain.model.JarvisCommand

interface JarvisRepository {

    /**
     * Sends the transcribed speech plus a live snapshot of app context
     * (GPS, nearby incidents, current screen) to NVIDIA NIM and returns
     * the tactical action + spoken reply.
     */
    suspend fun processVoiceCommand(
        userText: String,
        appContextSummary: String
    ): NetworkResult<JarvisCommand>
}