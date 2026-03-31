package com.example.miauto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun PinLockScreen(
    securityManager: SecurityManager,
    onUnlocked: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var attempts by remember { mutableIntStateOf(0) }
    var blockTimeRemaining by remember { mutableIntStateOf(0) }
    val isHasPin = remember { securityManager.hasPin() }
    
    // Estado para el diálogo de bienvenida
    var showWelcomeDialog by remember { mutableStateOf(!isHasPin) }

    // Lógica del temporizador de bloqueo
    LaunchedEffect(blockTimeRemaining) {
        if (blockTimeRemaining > 0) {
            delay(1000)
            blockTimeRemaining -= 1
        }
    }

    // DIÁLOGO DE BIENVENIDA (Punto 1)
    if (showWelcomeDialog) {
        AlertDialog(
            onDismissRequest = { /* No permitimos cerrar fuera para obligar a configurar */ },
            title = { Text("¡Bienvenido a MiAuto!") },
            text = { Text("Para mantener tus documentos seguros, por favor configura un PIN de 4 dígitos que usarás cada vez que abras la app.") },
            confirmButton = {
                Button(onClick = { 
                    showWelcomeDialog = false 
                    enteredPin = "" // Limpieza de seguridad
                }) {
                    Text("Configurar PIN ahora")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (!isHasPin) "Crea tu PIN de seguridad" else "Introduce tu PIN",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Indicadores de PIN (4 puntos)
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(4) { index ->
                val isFilled = index < enteredPin.length
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(
                            color = if (isFilled) MaterialTheme.colorScheme.primary else Color.LightGray,
                            shape = CircleShape
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        if (blockTimeRemaining > 0) {
            Text(
                text = "Demasiados intentos. Espera $blockTimeRemaining segundos.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        // Teclado Numérico
        val buttons = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "DEL")
        
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (i in 0 until 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (j in 0 until 3) {
                        val label = buttons[i * 3 + j]
                        KeypadButton(
                            label = label,
                            enabled = blockTimeRemaining == 0,
                            onClick = {
                                when (label) {
                                    "C" -> enteredPin = ""
                                    "DEL" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                    else -> {
                                        if (enteredPin.length < 4) {
                                            enteredPin += label
                                        }
                                    }
                                }

                                if (enteredPin.length == 4) {
                                    if (!isHasPin) {
                                        securityManager.savePin(enteredPin)
                                        onUnlocked()
                                    } else {
                                        if (securityManager.verifyPin(enteredPin)) {
                                            onUnlocked()
                                        } else {
                                            attempts++
                                            enteredPin = ""
                                            if (attempts >= 5) {
                                                blockTimeRemaining = 30
                                                attempts = 0
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KeypadButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(80.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (label == "C" || label == "DEL") MaterialTheme.colorScheme.secondaryContainer 
                            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Text(text = label, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}