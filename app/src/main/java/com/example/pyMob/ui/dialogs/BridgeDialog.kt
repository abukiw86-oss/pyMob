package com.example.pyMob.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pyMob.model.BridgeDialogRequest
import com.example.pyMob.model.BridgeDialogResult
import com.example.pyMob.ui.scene.DataUrlImages
import com.example.pyMob.ui.theme.Amber
import com.example.pyMob.ui.theme.BlueprintBackground
import com.example.pyMob.ui.theme.BlueprintLine
import com.example.pyMob.ui.theme.BlueprintSurfaceRaised
import com.example.pyMob.ui.theme.BlueprintVoid
import com.example.pyMob.ui.theme.Ink
import com.example.pyMob.ui.theme.InkFaint
import com.example.pyMob.ui.theme.InkMuted
import com.example.pyMob.ui.theme.InkSecondary
import com.example.pyMob.ui.theme.PlexMono
import com.example.pyMob.ui.theme.PlexSans
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BridgeDialog(
    request: BridgeDialogRequest,
    onResult: (BridgeDialogResult) -> Unit,
) {
    val spec = request.spec
    var text by remember(request.id) { mutableStateOf(spec.default) }
    var selected by remember(request.id) {
        mutableStateOf(
            if (!spec.multiple && spec.choices.isNotEmpty()) listOf(spec.choices.first()) else emptyList()
        )
    }
    val focusRequester = remember { FocusRequester() }
    val isInput = spec.kind == "input"
    val isChoice = spec.kind == "choice"
    val primaryLabel = spec.buttons.firstOrNull() ?: "OK"

    fun submit(label: String) {
        if (label.lowercase() in CANCEL_LABELS) {
            onResult(BridgeDialogResult.Cancelled)
            return
        }
        val result = when {
            isInput -> BridgeDialogResult.Choice(label, value = text)
            isChoice && spec.multiple -> BridgeDialogResult.Choice(
                label,
                values = spec.choices.filter { it in selected },
            )
            isChoice -> BridgeDialogResult.Choice(
                label,
                value = selected.firstOrNull() ?: spec.choices.firstOrNull(),
            )
            else -> BridgeDialogResult.Choice(label)
        }
        onResult(result)
    }

    val confirmEnabled = when {
        !isChoice -> true
        spec.multiple -> true
        else -> selected.isNotEmpty()
    }

    if (isInput) {
        LaunchedEffect(request.id) {
            delay(200)
            focusRequester.requestFocus()
        }
    }

    PyMobDialogCard(
        onDismissRequest = { onResult(BridgeDialogResult.Cancelled) },
        maxWidth = 540.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = spec.title.ifBlank { "PyMob" },
                    color = Ink,
                    fontFamily = PlexSans,
                    fontSize = 19.sp,
                )
                Text(
                    text = when {
                        isInput -> "PROGRAM INPUT"
                        isChoice -> "CHOOSE AN OPTION"
                        spec.kind == "image" -> "PICTURE"
                        else -> "MESSAGE"
                    },
                    color = Amber,
                    fontFamily = PlexMono,
                    fontSize = 8.sp,
                    letterSpacing = 1.1.sp,
                )
            }
            IconButton(
                onClick = { onResult(BridgeDialogResult.Cancelled) },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close dialog",
                    tint = InkMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        if (spec.message.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 250.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        text = spec.message,
                        color = InkSecondary,
                        fontFamily = if (spec.kind == "message" && spec.message.contains('\n')) {
                            PlexMono
                        } else {
                            PlexSans
                        },
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        }

        val image = remember(spec.image) {
            spec.image?.let { DataUrlImages.decode(it) }
        }
        if (image != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 270.dp)
                    .background(BlueprintVoid, RoundedCornerShape(10.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = image,
                    contentDescription = spec.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (isInput) {
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Type a value", color = InkFaint) },
                singleLine = true,
                visualTransformation = if (spec.password) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (confirmEnabled) submit(primaryLabel) },
                ),
                colors = promptFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }

        if (isChoice && spec.choices.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (spec.multiple) "Select any that apply" else "Select one",
                color = InkMuted,
                fontFamily = PlexSans,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .background(BlueprintBackground, RoundedCornerShape(10.dp))
                    .padding(vertical = 4.dp),
            ) {
                items(spec.choices) { choice ->
                    val checked = choice in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (spec.multiple) {
                                    if (checked) selected - choice else selected + choice
                                } else {
                                    listOf(choice)
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (spec.multiple) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Amber,
                                    uncheckedColor = InkFaint,
                                    checkmarkColor = BlueprintBackground,
                                ),
                            )
                        } else {
                            RadioButton(
                                selected = checked,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Amber,
                                    unselectedColor = InkFaint,
                                ),
                            )
                        }
                        Text(
                            text = choice,
                            color = if (checked) Ink else InkSecondary,
                            fontFamily = PlexMono,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Android convention: the primary action is the rightmost button.
            spec.buttons.asReversed().forEach { label ->
                val isCancel = label.lowercase() in CANCEL_LABELS
                val isPrimary = label == primaryLabel
                when {
                    isCancel -> TextButton(onClick = { submit(label) }) {
                        Text(label, color = InkSecondary, fontFamily = PlexSans)
                    }

                    isPrimary -> Button(
                        onClick = { submit(label) },
                        enabled = confirmEnabled,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Amber,
                            contentColor = BlueprintBackground,
                        ),
                    ) {
                        Text(label, fontFamily = PlexSans)
                    }

                    else -> OutlinedButton(
                        onClick = { submit(label) },
                        border = BorderStroke(1.dp, BlueprintLine),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
                        shape = RoundedCornerShape(9.dp),
                    ) {
                        Text(label, fontFamily = PlexSans)
                    }
                }
            }
        }
    }
}

private val CANCEL_LABELS = setOf("cancel", "abort")
