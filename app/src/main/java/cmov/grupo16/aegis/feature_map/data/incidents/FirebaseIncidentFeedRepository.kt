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

    // O mesmo nó onde o Membro 3 grava os reportes
    private val reportsRef = firebaseDatabase.reference.child("reports")

    override fun observeIncidents(): Flow<List<MapIncident>> = callbackFlow {

        val listener = object : ValueEventListener {

            // Chamado logo ao início e depois sempre que algo muda
            override fun onDataChange(snapshot: DataSnapshot) {
                val incidents = mutableListOf<MapIncident>()

                // Percorrer todos os reportes guardados
                for (child in snapshot.children) {
                    val report = child.getValue(IncidentReport::class.java)

                    // Ignorar reportes sem coordenadas (não há onde os desenhar)
                    if (report == null || report.latitude == null || report.longitude == null) {
                        continue
                    }

                    // O estado é um campo extra que só o mapa usa.
                    // Reportes novos ainda não o têm -> contam como ACTIVE (vermelho).
                    val status = child.child("status").getValue(String::class.java)
                        ?: IncidentStatus.ACTIVE

                    incidents.add(
                        MapIncident(
                            id = child.key ?: "",
                            type = report.incidentType,
                            description = report.description,
                            latitude = report.latitude,
                            longitude = report.longitude,
                            timestamp = report.timestamp,
                            status = status
                        )
                    )
                }

                trySend(incidents)
            }

            // Erro (ex.: sem internet ou sem permissão de leitura)
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        reportsRef.addValueEventListener(listener)

        // Quando o mapa deixa de ouvir, removemos o listener
        awaitClose { reportsRef.removeEventListener(listener) }
    }

    /**
     * Grava o novo estado em reports/<id>/status.
     * Como o mapa está a ouvir o nó "reports", a cor muda logo para todos.
     */
    override fun updateStatus(incidentId: String, status: String, onFailure: (String) -> Unit) {
        reportsRef.child(incidentId).child("status").setValue(status)
            // Se o Firebase recusar (ex.: regras sem permissão de escrita), avisamos
            .addOnFailureListener { error ->
                onFailure(error.message ?: "Erro desconhecido")
            }
    }
}