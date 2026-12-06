package cmov.grupo16.aegis.feature_map.ui.components

import androidx.compose.ui.graphics.Color
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentStatus
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident

/**
 * Cores dos incidentes no mapa (cores semânticas do guia visual).
 *
 * A cor depende do ESTADO do incidente, que a comunidade vai atualizando
 * ao responder "O perigo ainda existe?":
 *   - vermelho: perigo e ninguém a ajudar (estado inicial de qualquer reporte)
 *   - amarelo:  está a ser resolvido
 *   - cinzento: já foi resolvido
 */

private val DangerRed = Color(0xFFEF4444)
private val WarningYellow = Color(0xFFF59E0B)
private val ResolvedGray = Color(0xFF64748B)

/** Cor do incidente (zona no mapa e painel de detalhe). */
fun incidentColor(incident: MapIncident): Color {
    return when (incident.status) {
        IncidentStatus.RESOLVED -> ResolvedGray
        IncidentStatus.IN_PROGRESS -> WarningYellow
        else -> DangerRed
    }
}

/** Etiqueta do incidente, para o painel de detalhe. */
fun incidentLabel(incident: MapIncident): String {
    return when (incident.status) {
        IncidentStatus.RESOLVED -> "RESOLVED"
        IncidentStatus.IN_PROGRESS -> "BEING HANDLED"
        else -> "ACTIVE THREAT - NO HELP YET"
    }
}