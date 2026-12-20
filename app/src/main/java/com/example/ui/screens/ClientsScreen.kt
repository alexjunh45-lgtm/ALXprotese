package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LabClient
import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LabCard
import com.example.ui.theme.labColors

@Composable
fun ClientsScreen(
    clients: List<LabClient>,
    orders: List<LabOrder>,
    onSaveClient: (LabClient) -> Unit,
    onDeleteClient: (String) -> Unit,
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var editingClient by remember { mutableStateOf<LabClient?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deletingClient by remember { mutableStateOf<LabClient?>(null) }

    val statsByClientName = remember(orders) {
        orders.groupBy { it.clientName.trim().lowercase() }
            .mapValues { (_, list) -> list.size to list.sumOf { it.valueCents } }
    }

    val filtered = remember(clients, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) clients
        else clients.filter {
            it.name.lowercase().contains(q) ||
                it.contactName.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Clientes", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "${filtered.size} ${if (filtered.size == 1) "consultório cadastrado" else "consultórios cadastrados"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = {
                    editingClient = null
                    showForm = true
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp).testTag("clients_new_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Novo", fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Buscar cliente, dentista, telefone...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpar pesquisa")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Outlined.PeopleOutline,
                    title = "Nenhum cliente cadastrado",
                    subtitle = "Cadastre os consultórios e dentistas que você atende para preencher pedidos com 1 toque.",
                    actionLabel = if (clients.isEmpty()) "Cadastrar Cliente" else null,
                    onAction = if (clients.isEmpty()) {
                        {
                            editingClient = null
                            showForm = true
                        }
                    } else null,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { client ->
                    val stats = statsByClientName[client.name.trim().lowercase()] ?: (0 to 0L)
                    LabCard(
                        onClick = {
                            editingClient = client
                            showForm = true
                        },
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = client.name.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = client.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (client.contactName.isNotBlank()) {
                                        Text(
                                            text = client.contactName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "${stats.first} pedidos · ${LabFormatters.formatCurrency(stats.second)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.labColors.success,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (client.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${client.phone}"))
                                            runCatching { context.startActivity(intent) }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Ligar para ${client.name}", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (client.email.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${client.email}"))
                                            runCatching { context.startActivity(intent) }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Email, contentDescription = "Enviar e-mail para ${client.name}", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingClient = client
                                        showForm = true
                                    },
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar ${client.name}")
                                }
                                IconButton(onClick = { deletingClient = client }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Excluir ${client.name}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showForm) {
        ClientFormSheet(
            existing = editingClient,
            onSave = { client ->
                onSaveClient(client)
                showForm = false
            },
            onDismiss = { showForm = false },
        )
    }

    deletingClient?.let { client ->
        ConfirmDeleteDialog(
            title = "Excluir cliente?",
            message = "Deseja remover \"${client.name}\" da sua lista de clientes?",
            onConfirm = {
                onDeleteClient(client.id)
                deletingClient = null
            },
            onDismiss = { deletingClient = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientFormSheet(
    existing: LabClient?,
    onSave: (LabClient) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var contactName by remember { mutableStateOf(existing?.contactName.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existing?.email.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (existing == null) "Novo Cliente" else "Editar Cliente",
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(120) },
                label = { Text("Consultório ou Dentista") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("client_name_input"),
            )
            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it.take(100) },
                label = { Text("Responsável / Contato (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(40) },
                label = { Text("Telefone / WhatsApp (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it.take(160) },
                label = { Text("E-mail (opcional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it.take(200) },
                label = { Text("Endereço (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("Observações / Preferências") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        errorMsg = "Informe o nome do cliente ou consultório."
                    } else {
                        errorMsg = null
                        onSave(
                            LabClient(
                                id = existing?.id.orEmpty(),
                                name = name.trim(),
                                contactName = contactName.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                notes = notes.trim(),
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("client_save_button"),
            ) {
                Text("Salvar Cliente", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
