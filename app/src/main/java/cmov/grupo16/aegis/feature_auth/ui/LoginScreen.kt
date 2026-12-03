
package cmov.grupo16.aegis.feature_auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import cmov.grupo16.aegis.R

private val HudBackground = Color(0xFF090D16)
private val HudCyan = Color(0xFF00E5FF)
private val HudText = Color(0xFFE2E8F0)
private val HudMuted = Color(0xFF94A3B8)
private val HudError = Color(0xFFFF5252)

@Composable
fun LoginScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: (String, String) -> Unit,
    onNavigateToRegister: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HudBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Image(
            painter = painterResource(id = R.drawable.logo_aegis),
            contentDescription = "A.E.G.I.S. Logo",
            modifier = Modifier.size(120.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "A.E.G.I.S.",
            color = HudCyan,
            fontSize = 32.sp,
            fontFamily = FontFamily.Monospace
        )

        Text(
            text = "Automated Emergency Guardian\n& Incident System",
            color = HudMuted,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center
        )

        //Spacer(modifier = Modifier.height(12.dp))
        Spacer(modifier = Modifier.height(36.dp))

        Text(
            text = "LOGIN TO YOUR ACCOUNT",
            color = HudText,
            fontSize = 18.sp,
            fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(36.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HudCyan,
                unfocusedBorderColor = HudMuted,
                focusedLabelColor = HudCyan,
                cursorColor = HudCyan,
                focusedTextColor = HudText,
                unfocusedTextColor = HudText
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HudCyan,
                unfocusedBorderColor = HudMuted,
                focusedLabelColor = HudCyan,
                cursorColor = HudCyan,
                focusedTextColor = HudText,
                unfocusedTextColor = HudText
            )
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = HudError,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        Button(
            onClick = {
                onLogin(email.trim(), password)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !isLoading &&
                    email.isNotBlank() &&
                    password.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = HudCyan,
                contentColor = HudBackground,
                disabledContainerColor = HudMuted.copy(alpha = 0.3f)
            )
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.height(22.dp),
                    color = HudBackground,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = "LOGIN NOW",
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Don't have an account?",
            color = HudMuted,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        androidx.compose.material3.TextButton(
            onClick = onNavigateToRegister,
            enabled = !isLoading
        ) {
            Text(
                text = "CREATE ACCOUNT",
                color = HudCyan,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
