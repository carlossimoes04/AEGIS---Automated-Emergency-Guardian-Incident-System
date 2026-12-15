package cmov.grupo16.aegis.feature_map.domain.incidents

import kotlinx.coroutines.flow.Flow

/**
 * Um incidente tal como o MAPA o mostra.
 * (Ao contrário do IncidentReport do Membro 3, aqui a latitude e a
 *  longitude nunca são null: só entram incidentes com localização.)
 */
data class MapIncident(
    val id: String, // chave do reporte no Firebase
    val type: String, // tipo de incidente escrito no reporte
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long, // quando foi reportado (milissegundos)
    val status: String, // estado atual: ver IncidentStatus
    val imageUrl: String? = null,
    val lastUpdated: Long = timestamp // momento da última atualização de estado
)

/**
 * Os 3 estados possíveis de um incidente (confirmados pela comunidade).
 * São guardados como texto no Firebase, no campo "status" de cada reporte.
 */
object IncidentStatus {
    const val ACTIVE = "ACTIVE"            // perigo e ninguém a ajudar -> VERMELHO
    const val IN_PROGRESS = "IN_PROGRESS"  // está a ser resolvido      -> AMARELO
    const val RESOLVED = "RESOLVED"        // já foi resolvido          -> CINZENTO
}

/**
 * Contrato (igual à ideia do LocationClient). Quem implementa:
 * feature_map/data/incidents/FirebaseIncidentFeedRepository.kt
 */
interface IncidentFeedRepository {

    /** Dá-me os incidentes e avisa-me sempre que mudarem. */
    fun observeIncidents(): Flow<List<MapIncident>>

    /**
     * Muda o estado de um incidente (ex.: IncidentStatus.RESOLVED).
     * Se a gravação falhar, chama onFailure com a mensagem de erro.
     */
    fun updateStatus(incidentId: String, status: String, onFailure: (String) -> Unit)

    fun deleteIncident(incidentId: String)
}