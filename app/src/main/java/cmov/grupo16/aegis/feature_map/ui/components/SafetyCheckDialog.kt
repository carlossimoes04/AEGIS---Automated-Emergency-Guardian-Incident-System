package cmov.grupo16.aegis.feature_map.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * SafetyCheckDialog (alerta do acelerómetro)
 *
 * Ecrã inteiro que aparece quando o telemóvel deteta um movimento brusco.
 * Pergunta "Are you OK?" e tem uma CONTAGEM DECRESCENTE:
 *   - "I'M OK"       -> fecha o alerta
 *   - "I NEED HELP"  -> envia já o alerta de emergência
 *   - sem resposta   -> quando a contagem chega a 0, envia o alerta
 *                       automaticamente (ex.: a pessoa caiu e não consegue responder)
 *
 * @param onSafe     chamado quando o utilizador diz que está bem
 * @param onNeedHelp chamado quando pede ajuda ou o tempo acaba
 */
@Composable
fun SafetyCheckDialog(
    onSafe: () -> Unit,
    onNeedHelp: () -> Unit
) {
    // Segundos que faltam (começa em 15)
    var secondsLeft by remember { mutableIntStateOf(COUNTDOWN_SECONDS) }

    // Contagem decrescente: tira 1 a cada segundo; no 0 pede ajuda
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
        onNeedHelp()
    }

    Dialog(
        onDismissRequest = {}, // não fecha ao tocar fora: tem de escolher uma opção
        properties = DialogProperties(
            usePlatformDefaultWidth = false, // ocupar o ecrã todo
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF20F172A)) // fundo escuro quase opaco
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "AEGIS // IMPACT DETECTED",
                color = Color(0xFFEF4444),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Text(
                text = "Are you OK?",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp)
            )

            Text(
                text = "A sudden movement was detected. If you don't answer, an emergency alert " +
                        "will be sent with your location.",
                color = Color(0xFFCBD5E1),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )

            // Número grande da contagem
            Text(
                text = "$secondsLeft",
                color = Color(0xFFEF4444),
                fontFamily = FontFamily.Monospace,
                fontSize = 72.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 24.dp)
            )

            // Botão principal: estou bem
            Button(
                onClick = onSafe,
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00E5FF),
                    contentColor = Color(0xFF0F172A)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text("I'M OK", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            // Botão secundário: preciso de ajuda (envia já)
            OutlinedButton(
                onClick = onNeedHelp,
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444)),
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text("I NEED HELP", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

private const val COUNTDOWN_SECONDS = 15