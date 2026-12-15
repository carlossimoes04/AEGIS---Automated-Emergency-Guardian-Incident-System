package cmov.grupo16.aegis.feature_auth.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ProfileBg = Color(0xFF090D16)
private val ProfileSurface = Color(0xFF1E293B)
private val ProfileCyan = Color(0xFF00E5FF)
private val ProfileBorder = Color(0xFF38BDF8)
private val ProfileRed = Color(0xFFEF4444)
private val ProfileGreen = Color(0xFF10B981)
private val TacticalShape = CutCornerShape(8.dp)

@Composable
fun ProfileScreen(
    email: String,
    uid: String,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    impactAlertsEnabled: Boolean = true,
    onToggleImpact: (Boolean) -> Unit = {},
    proximityAlertsEnabled: Boolean = true,
    onToggleProximity: (Boolean) -> Unit = {},
    isVoiceEnabled: Boolean = true,
    onToggleVoice: (Boolean) -> Unit = {}
) {
    // Estados locais iniciais (podem ser ligados depois ao MapViewModel e JarvisViewModel)
    var impactAlertsEnabled by remember { mutableStateOf(true) }
    var proximityAlertsEnabled by remember { mutableStateOf(true) }
    var jarvisVoiceEnabled by remember { mutableStateOf(true) }

    val agentCode = uid.take(8).uppercase().ifBlank { "UNKNOWN" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ProfileBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Cabeçalho
        Text(
            text = "A.E.G.I.S. // AGENT PROFILE",
            color = ProfileCyan,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )

        // Cartão de Identidade do Agente
        Surface(
            color = ProfileSurface,
            shape = TacticalShape,
            border = BorderStroke(1.dp, ProfileBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(ProfileBg, CircleShape)
                        .border(2.dp, ProfileCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = ProfileCyan,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AGENT #$agentCode",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = email.ifBlank { "No email" },
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "STATUS: CLEARANCE ACTIVE",
                        color = ProfileGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Secção de Definições Táticas
        Text(
            text = "SYSTEM SETTINGS",
            color = ProfileCyan,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )

        Surface(
            color = ProfileSurface,
            shape = TacticalShape,
            border = BorderStroke(1.dp, ProfileBorder.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SettingToggleRow(
                    title = "Impact Detection",
                    subtitle = "Accelerometer 'Are you OK?' alert",
                    checked = impactAlertsEnabled,
                    onCheckedChange = onToggleImpact
                )
                HorizontalDivider(color = ProfileBorder.copy(alpha = 0.2f))
                SettingToggleRow(
                    title = "Proximity Check",
                    subtitle = "Ask status near active danger zones",
                    checked = proximityAlertsEnabled,
                    onCheckedChange = onToggleProximity
                )
                HorizontalDivider(color = ProfileBorder.copy(alpha = 0.2f))
                SettingToggleRow(
                    title = "AEGIS AI Voice (TTS)",
                    subtitle = "Read assistant responses aloud",
                    checked = isVoiceEnabled,
                    onCheckedChange = onToggleVoice
                )
            }
        }

        // Informação da App
        Surface(
            color = ProfileSurface.copy(alpha = 0.6f),
            shape = TacticalShape,
            border = BorderStroke(1.dp, ProfileBorder.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SYSTEM DIAGNOSTICS",
                    color = ProfileCyan,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    text = "BUILD: AEGIS v1.0 // FCUL CMOV G16",
                    color = Color(0xFF94A3B8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                Text(
                    text = "MODULES: MAPBOX • FIREBASE • NVIDIA NIM",
                    color = Color(0xFF94A3B8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Botão de Logout
        Button(
            onClick = onLogout,
            shape = TacticalShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = ProfileRed,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "LOGOUT AGENT",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ProfileBg,
                checkedTrackColor = ProfileCyan,
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = ProfileBg
            )
        )
    }
}