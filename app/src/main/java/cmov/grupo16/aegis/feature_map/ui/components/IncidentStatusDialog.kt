package cmov.grupo16.aegis.feature_map.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentStatus
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident

/**
 * IncidentStatusDialog ("O perigo ainda existe?")
 *
 * Aparece quando o utilizador está PERTO de uma zona de perigo que ainda
 * não foi resolvida. A resposta atualiza a cor da zona para todos:
 *   - "Resolved"              -> cinzento
 *   - "Being handled"         -> amarelo
 *   - "Danger, no help yet"   -> continua vermelho
 *
 * @param incident  o incidente sobre o qual perguntamos
 * @param onAnswer  chamado com o estado escolhido (IncidentStatus.*)
 * @param onDismiss chamado se o utilizador fechar sem responder
 */
@Composable
fun IncidentStatusDialog(
    incident: MapIncident,
    onAnswer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        title = {
            Text(
                text = "AEGIS // DANGER ZONE NEARBY",
                color = Color(0xFF00E5FF),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "You are close to: ${incident.type}.\nIs the danger still there?",
                color = Color.White
            )
        },
        // Os 3 botões de resposta, um por baixo do outro
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnswerButton(
                    text = "RESOLVED",
                    color = Color(0xFF64748B),   // cinzento
                    onClick = { onAnswer(IncidentStatus.RESOLVED) }
                )
                AnswerButton(
                    text = "BEING HANDLED",
                    color = Color(0xFFF59E0B),   // amarelo
                    onClick = { onAnswer(IncidentStatus.IN_PROGRESS) }
                )
                AnswerButton(
                    text = "DANGER, NO HELP YET",
                    color = Color(0xFFEF4444),   // vermelho
                    onClick = { onAnswer(IncidentStatus.ACTIVE) }
                )
                // "Não sei": fecha sem mudar nada (fica por baixo dos outros botões)
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("I DON'T KNOW", color = Color(0xFF94A3B8))
                }
            }
        }
    )
}

/** Um botão de resposta, com a cor do estado que representa. */
@Composable
private fun AnswerButton(text: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = CutCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}