package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.ContactItem
import com.example.ui.components.NextGenGradientPillButton
import com.example.ui.components.NextGenSheetHeader
import com.example.ui.components.mengiSolidOutlinedButtonColors
import com.example.ui.components.mengiSolidTextFieldColors
import com.example.ui.theme.LocalMengiColors

@Composable
fun ContactEditorDialog(
    initialContact: ContactItem? = null,
    prefilledPhone: String = "",
    defaultEmergency: Boolean = false,
    defaultFavorite: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        phone: String,
        extraPhones: List<String>,
        note: String,
        isFav: Boolean,
        isEm: Boolean
    ) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    var name by remember { mutableStateOf(initialContact?.name ?: "") }
    var phone by remember { mutableStateOf(initialContact?.phoneNumber ?: prefilledPhone) }
    val extraPhones = remember {
        mutableStateListOf<String>().apply {
            addAll(initialContact?.extraPhoneNumbers.orEmpty())
        }
    }
    var note by remember { mutableStateOf(initialContact?.note ?: "") }
    var isFavorite by remember { mutableStateOf(initialContact?.isFavorite ?: defaultFavorite) }
    var isEmergency by remember { mutableStateOf(initialContact?.isEmergency ?: defaultEmergency) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 22.dp,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(listOf(extendedColors.glassSpecular, extendedColors.cardBorder))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = if (initialContact != null) stringResource(R.string.edit_contact) else stringResource(R.string.save_number),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.contact_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = mengiSolidTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.contact_phone_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                    colors = mengiSolidTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_phone_input")
                )

                // Additional / Other Phone Numbers
                extraPhones.forEachIndexed { idx, extraNumber ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = extraNumber,
                            onValueChange = { extraPhones[idx] = it },
                            label = { Text("${stringResource(R.string.contact_extra_phone_label)} ${idx + 2}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(16.dp),
                            colors = mengiSolidTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { extraPhones.removeAt(idx) }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove additional number",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = { extraPhones.add("") },
                    modifier = Modifier.testTag("add_another_number_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_another_number))
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.contact_note_label)) },
                    maxLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    colors = mengiSolidTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = extendedColors.glassSubtle,
                    border = BorderStroke(1.dp, extendedColors.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = extendedColors.favorite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.mark_favorite), style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Emergency, contentDescription = null, tint = extendedColors.emergency, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.mark_emergency), style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(checked = isEmergency, onCheckedChange = { isEmergency = it })
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel_button))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    NextGenGradientPillButton(
                        text = stringResource(R.string.save_button),
                        enabled = name.isNotBlank() && phone.isNotBlank(),
                        height = 46.dp,
                        onClick = {
                            if (name.isNotBlank() && phone.isNotBlank()) {
                                onSave(
                                    initialContact?.id?.takeIf { it > 0L } ?: 0L,
                                    name,
                                    phone,
                                    extraPhones.toList(),
                                    note,
                                    isFavorite,
                                    isEmergency
                                )
                                onDismiss()
                            }
                        },
                        modifier = Modifier.testTag("save_contact_button")
                    )
                }
            }
        }
    }
}
