package cmov.grupo16.aegis.feature_map.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident
import cmov.grupo16.aegis.feature_map.ui.UserLocation
import cmov.grupo16.aegis.feature_map.ui.distanceInMeters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * IncidentDetailBottomSheet (Ecrã 5 - detalhe da ocorrência)
 *
 * Painel que sobe do fundo do ecrã quando se toca numa zona de perigo.
 * Mostra: estado (cor), tipo, descrição, hora e distância até ao utilizador.
 *
 * @OptIn: o ModalBottomSheet do Material 3 ainda está marcado como
 * "experimental", por isso temos de dizer que o queremos usar na mesma.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentDetailBottomSheet(
    incident: MapIncident,
    userLocation: UserLocation?,
    onDismiss: () -> Unit
) {
    val color = incidentColor(incident)

    ModalBottomSheet(
        onDismissRequest = onDismiss,     // fechar ao arrastar para baixo ou tocar fora
        containerColor = Color(0xFF0F172A),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 40.dp)
        ) {
            // Estado (ex.: "AEGIS // ACTIVE THREAT"), na cor do incidente
            Text(
                text = "AEGIS // ${incidentLabel(incident)}",
                color = color,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )

            // Tipo de incidente (título)
            Text(
                text = incident.type,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )

            // Descrição
            Text(
                text = incident.description,
                fontSize = 15.sp,
                color = Color(0xFFCBD5E1),
                modifier = Modifier.padding(top = 8.dp)
            )

            // Hora (estilo militar) e distância
            Text(
                text = "TIME: " + formatTime(incident.timestamp),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFF00E5FF),
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                text = "DISTANCE: " + formatDistance(incident, userLocation),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFF00E5FF)
            )
            Text(
                text = "DANGER RADIUS: ${DANGER_ZONE_RADIUS_METERS.toInt()} m",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFF00E5FF)
            )
        }
    }
}

/** Data/hora estilo militar, como pede o guia visual: 2026-12-06 14:25 */
private fun formatTime(timestamp: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return format.format(Date(timestamp))
}

/** Distância entre o utilizador e o incidente, ex.: "320 m" ou "2.4 km". */
private fun formatDistance(incident: MapIncident, user: UserLocation?): String {
    if (user == null) return "GPS unavailable"

    val meters = distanceInMeters(user, incident) // função do MapViewModel.kt

    return if (meters < 1000) {
        "${meters.toInt()} m"
    } else {
        String.format(Locale.US, "%.1f km", meters / 1000)
    }
}