package cmov.grupo16.aegis.feature_map.data.incidents

import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentFeedRepository
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentStatus
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident
import cmov.grupo16.aegis.feature_report.data.model.IncidentReport
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * FirebaseIncidentFeedRepository (camada DATA)
 *
 * Lê, EM TEMPO REAL, os reportes que o ecrã de reporte (Membro 3) grava
 * no nó "reports" do Firebase, e converte-os em MapIncident.
 * Também grava o ESTADO de cada incidente (campo "status"), quando
 * alguém responde à pergunta "O perigo ainda existe?".
 *
 * É o MESMO padrão do LocationClientImpl (GPS):
 *  1. o Firebase chama o nosso "listener" sempre que os dados mudam
 *  2. nós mandamos a lista nova para o Flow com trySend(...)
 *  3. awaitClose remove o listener quando o mapa deixa de ouvir
 */
class FirebaseIncidentFeedRepository(
    private val firebaseDatabase: FirebaseDatabase
) : IncidentFeedRepository {

    private val reportsRef = firebaseDatabase.reference.child("reports")

    override fun observeIncidents(): Flow<List<MapIncident>> = callbackFlow {

        val listener = object : ValueEventListener {

            override fun onDataChange(snapshot: DataSnapshot) {
                val incidents = mutableListOf<MapIncident>()
                val now = System.currentTimeMillis()

                for (child in snapshot.children) {
                    val report = child.getValue(IncidentReport::class.java)

                    if (report == null || report.latitude == null || report.longitude == null) {
                        continue
                    }

                    val status = child.child("status").getValue(String::class.java)
                        ?: IncidentStatus.ACTIVE

                    // Se ainda não houve mudanças de estado, usa o timestamp original
                    val lastUpdated = child.child("lastUpdated").getValue(Long::class.java)
                        ?: report.timestamp

                    // Se expirou -> apaga do Firebase e não mostra no mapa
                    if (isExpired(status, lastUpdated, now)) {
                        child.ref.removeValue()
                        continue
                    }

                    incidents.add(
                        MapIncident(
                            id = child.key ?: "",
                            type = report.incidentType,
                            description = report.description,
                            latitude = report.latitude,
                            longitude = report.longitude,
                            timestamp = report.timestamp,
                            status = status,
                            imageUrl = report.imageUrl,
                            lastUpdated = lastUpdated
                        )
                    )
                }

                trySend(incidents)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        reportsRef.addValueEventListener(listener)
        awaitClose { reportsRef.removeEventListener(listener) }
    }

    /**
     * Grava o novo estado E atualiza lastUpdated numa só operação atómica.
     * Responder "DANGER, NO HELP YET" renova os 60 min;
     * passar para IN_PROGRESS ou RESOLVED começa a contar os 30 min / 5 min a partir de agora.
     */
    override fun updateStatus(incidentId: String, status: String, onFailure: (String) -> Unit) {
        val updates = mapOf<String, Any>(
            "status" to status,
            "lastUpdated" to System.currentTimeMillis()
        )
        reportsRef.child(incidentId).updateChildren(updates)
            .addOnFailureListener { error ->
                onFailure(error.message ?: "Erro desconhecido")
            }
    }

    override fun deleteIncident(incidentId: String) {
        reportsRef.child(incidentId).removeValue()
    }

    companion object {
        const val ACTIVE_TTL_MS = 60 * 60 * 1_000L       // 60 minutos
        const val IN_PROGRESS_TTL_MS = 30 * 60 * 1_000L  // 30 minutos
        const val RESOLVED_TTL_MS = 5 * 60 * 1_000L      // 5 minutos

        fun ttlForStatus(status: String): Long = when (status) {
            IncidentStatus.RESOLVED -> RESOLVED_TTL_MS
            IncidentStatus.IN_PROGRESS -> IN_PROGRESS_TTL_MS
            else -> ACTIVE_TTL_MS
        }

        fun isExpired(
            status: String,
            lastUpdated: Long,
            now: Long = System.currentTimeMillis()
        ): Boolean = now - lastUpdated > ttlForStatus(status)
    }
}