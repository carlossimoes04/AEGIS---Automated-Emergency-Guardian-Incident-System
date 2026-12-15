package cmov.grupo16.aegis.feature_jarvis.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import cmov.grupo16.aegis.feature_jarvis.ui.JarvisPhase
import cmov.grupo16.aegis.feature_jarvis.ui.JarvisUiState

private val HudSurface = Color(0xE60F172A)
private val HudCyan = Color(0xFF00E5FF)
private val HudBorder = Color(0xFF38BDF8)
private val HudAlertRed = Color(0xFFEF4444)

@Composable
fun JarvisHudOverlay(
    uiState: JarvisUiState,
    onActivateVoice: () -> Unit,
    onStopListening: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onActivateVoice()
    }

    fun handleMicClick() {
        when (uiState.phase) {
            JarvisPhase.LISTENING -> onStopListening()
            JarvisPhase.PROCESSING, JarvisPhase.SPEAKING -> onDismiss()
            JarvisPhase.IDLE, JarvisPhase.ERROR -> {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (hasPermission) {
                    onActivateVoice()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    val isActive = uiState.phase != JarvisPhase.IDLE
    val infiniteTransition = rememberInfiniteTransition(label = "aegis_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (uiState.phase == JarvisPhase.LISTENING) 1.12f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Painel HUD holográfico flutuante (só aparece quando ativo)
        AnimatedVisibility(
            visible = isActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 84.dp)
        ) {
            val borderColor = if (uiState.phase == JarvisPhase.ERROR) HudAlertRed else HudCyan

            Surface(
                color = HudSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val headerText = when (uiState.phase) {
                            JarvisPhase.LISTENING -> "A.E.G.I.S. // LISTENING..."
                            JarvisPhase.PROCESSING -> "A.E.G.I.S. // ANALYSING..."
                            JarvisPhase.SPEAKING -> "A.E.G.I.S. // ONLINE"
                            JarvisPhase.ERROR -> "A.E.G.I.S. // SIGNAL ERROR"
                            JarvisPhase.IDLE -> ""
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(borderColor, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = headerText,
                                color = borderColor,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.phase == JarvisPhase.PROCESSING) {
                                CircularProgressIndicator(
                                    color = HudCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (uiState.phase == JarvisPhase.LISTENING ||
                                uiState.phase == JarvisPhase.SPEAKING
                            ) {
                                AegisVoiceWave(
                                    voiceLevel = if (uiState.phase == JarvisPhase.LISTENING) {
                                        uiState.voiceLevel
                                    } else {
                                        0.55f
                                    }
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss A.E.G.I.S.",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (uiState.spokenText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "\"${uiState.spokenText}\"",
                            color = Color(0xFF94A3B8),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }

                    if (uiState.aegisReply.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.aegisReply,
                            color = Color.White,
                            fontSize = 14.sp,
                            lineHeight = 19.sp
                        )
                    }

                    uiState.errorMessage?.let { error ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = error,
                            color = HudAlertRed,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Botão holográfico A.E.G.I.S. AI no canto inferior esquerdo
        AegisAiOrbButton(
            phase = uiState.phase,
            pulseScale = pulseScale,
            onClick = { handleMicClick() },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 16.dp)
        )
    }
}

@Composable
private fun AegisVoiceWave(voiceLevel: Float) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val phaseShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_shift"
    )

    val multipliers = listOf(0.45f, 0.85f, 0.6f, 1.0f, 0.7f, 0.9f, 0.5f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(end = 6.dp)
    ) {
        multipliers.forEachIndexed { index, factor ->
            val dynamicBoost = if (index % 2 == 0) phaseShift else (1f - phaseShift)
            val barHeight = (6f + (18f * factor * (0.35f + 0.65f * voiceLevel) * (0.6f + 0.4f * dynamicBoost)))
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .background(HudCyan, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun AegisAiOrbButton(
    phase: JarvisPhase,
    pulseScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = when (phase) {
        JarvisPhase.LISTENING -> HudAlertRed
        JarvisPhase.ERROR -> HudAlertRed
        else -> HudCyan
    }

    val rotationTransition = rememberInfiniteTransition(label = "aegis_orb_spin")
    val ringRotation by rotationTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (phase == JarvisPhase.PROCESSING) 1800 else 7000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )

    Box(
        modifier = modifier
            .scale(pulseScale)
            .size(62.dp),
        contentAlignment = Alignment.Center
    ) {
        // Núcleo holográfico clicável com brilho radial + anéis HUD rotativos
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.28f),
                            HudSurface
                        )
                    )
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeOuter = 2.dp.toPx()
                val strokeInner = 1.2.dp.toPx()
                val pad = 3.dp.toPx()

                // Anel fino de base
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f),
                    radius = (size.minDimension / 2f) - pad,
                    style = Stroke(width = strokeInner)
                )

                // 3 arcos tecnológicos a rodar (estilo HUD / Arc Reactor)
                rotate(degrees = ringRotation) {
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    val topLeft = Offset(pad, pad)
                    for (start in listOf(0f, 120f, 240f)) {
                        drawArc(
                            color = accentColor,
                            startAngle = start,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Ícone central (AutoAwesome = IA em espera; Stop/GraphicEq quando ativo)
            val centerIcon = when (phase) {
                JarvisPhase.LISTENING -> Icons.Default.Stop
                JarvisPhase.SPEAKING -> Icons.Default.GraphicEq
                else -> Icons.Default.AutoAwesome
            }
            Icon(
                imageVector = centerIcon,
                contentDescription = "Activate A.E.G.I.S. AI",
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
        }

        // Pequena etiqueta "AI" no fundo do círculo para identificação imediata
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(Color(0xFF090D16), RoundedCornerShape(6.dp))
                .border(1.dp, accentColor, RoundedCornerShape(6.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "AI",
                color = accentColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                lineHeight = 9.sp
            )
        }
    }
}