package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.AppTab
import com.example.data.LabAlert
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LabCard
import com.example.ui.theme.labColors
import com.example.util.ServiceNotePrinter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSheet(
    labName: String,
    alerts: List<LabAlert>,
    onNavigate: (AppTab) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Central de Alertas", style = MaterialTheme.typography.titleLarge)
                }
                if (alerts.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { ServiceNotePrinter.shareAlertsSummaryByEmail(context, labName, alerts) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("share_alerts_email_button"),
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("E-mail", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (alerts.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Tudo em dia!",
                    subtitle = "Nenhum pedido atrasado, entrega pendente ou conta vencendo nos próximos 3 dias.",
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    alerts.forEach { alert ->
                        val (icon, tint, bg) = when (alert.severity) {
                            AlertSeverity.CRITICAL -> Triple(Icons.Rounded.ErrorOutline, MaterialTheme.labColors.danger, MaterialTheme.labColors.dangerContainer)
                            AlertSeverity.WARNING -> Triple(Icons.Rounded.WarningAmber, MaterialTheme.labColors.warning, MaterialTheme.labColors.warningContainer)
                            AlertSeverity.INFO -> Triple(Icons.Rounded.Info, MaterialTheme.colorScheme.primary, MaterialTheme.labColors.infoContainer)
                        }
                        LabCard(
                            onClick = {
                                onDismiss()
                                onNavigate(alert.targetTab)
                            },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(shape = RoundedCornerShape(10.dp), color = bg) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.padding(8.dp).size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alert.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = alert.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    profile: UserProfile?,
    fallbackEmail: String,
    onSave: (displayName: String, labName: String, dailyGoalMinutes: Long, commissionPercent: Long) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(profile) { mutableStateOf(profile?.displayName.orEmpty()) }
    var labName by remember(profile) { mutableStateOf(profile?.labName?.ifBlank { "LabPrótese" } ?: "LabPrótese") }
    var goalHours by remember(profile) { mutableStateOf(((profile?.dailyGoalMinutes ?: 480L) / 60L).toString()) }
    var commission by remember(profile) { mutableStateOf((profile?.commissionPercent ?: 0L).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Perfil e Configurações", style = MaterialTheme.typography.titleLarge)
            Text(
                text = profile?.email?.ifBlank { fallbackEmail } ?: fallbackEmail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Seu nome") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("settings_display_name"),
            )
            OutlinedTextField(
                value = labName,
                onValueChange = { labName = it },
                label = { Text("Nome do laboratório (sai na Nota de Serviço)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("settings_lab_name"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = goalHours,
                    onValueChange = { goalHours = it.filter(Char::isDigit).take(2) },
                    label = { Text("Meta diária (h)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = commission,
                    onValueChange = { commission = it.filter(Char::isDigit).take(3) },
                    label = { Text("Comissão (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    val h = goalHours.toLongOrNull() ?: 8L
                    val c = commission.toLongOrNull() ?: 0L
                    when {
                        displayName.trim().isEmpty() -> errorMsg = "Informe seu nome."
                        labName.trim().isEmpty() -> errorMsg = "Informe o nome do laboratório."
                        h !in 1L..24L -> errorMsg = "Meta diária deve ser entre 1 e 24 horas."
                        c !in 0L..100L -> errorMsg = "Comissão deve ser entre 0% e 100%."
                        else -> {
                            errorMsg = null
                            onSave(displayName.trim(), labName.trim(), h * 60L, c)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_button"),
            ) {
                Text("Salvar Configurações", fontWeight = FontWeight.SemiBold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sair da conta Google")
            }
        }
    }
}
