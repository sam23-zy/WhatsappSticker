package com.monosticker.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.monosticker.app.data.PackType
import com.monosticker.app.repository
import com.monosticker.app.ui.theme.LocalMono

@Composable
fun HomeScreen(onOpenPack: (String) -> Unit) {
    val repo = LocalContext.current.repository
    val packs by repo.packs.collectAsState()
    var creating by rememberSaveable { mutableStateOf(false) }

    HomeContent(
        packs = packs,
        imageModel = { pack, name -> repo.file(pack.id, name) },
        onOpenPack = onOpenPack,
        onCreatePack = { creating = true },
    )
    if (creating) {
        CreatePackDialog(
            onDismiss = { creating = false },
            onCreate = { name, publisher, type ->
                creating = false
                onOpenPack(repo.createPack(name, publisher, type).id)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePackDialog(onDismiss: () -> Unit, onCreate: (String, String, PackType) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(PackType.ANIMATED) }
    val valid = name.isNotBlank() && publisher.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paket baru") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(128) }, label = { Text("Nama paket") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = publisher, onValueChange = { publisher = it.take(128) }, label = { Text("Nama pembuat") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Text("Isi paket", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val options = listOf(PackType.ANIMATED to "Video + suara", PackType.STATIC to "Foto")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { i, (value, label) ->
                        SegmentedButton(
                            selected = type == value,
                            onClick = { type = value },
                            shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.onSurface,
                                activeContentColor = MaterialTheme.colorScheme.surface,
                            ),
                            icon = {},
                        ) { Text(label) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "WhatsApp tidak menggabungkan stiker foto dan video dalam satu paket.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMono.current.muted,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, publisher, type) }, enabled = valid) { Text("Buat paket") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
