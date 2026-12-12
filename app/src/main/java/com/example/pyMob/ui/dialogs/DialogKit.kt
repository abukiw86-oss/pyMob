package com.example.pyMob.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.pyMob.ui.theme.Amber
import com.example.pyMob.ui.theme.BlueprintBackground
import com.example.pyMob.ui.theme.BlueprintLine
import com.example.pyMob.ui.theme.BlueprintSurfaceRaised
import com.example.pyMob.ui.theme.Coral
import com.example.pyMob.ui.theme.CoralDim
import com.example.pyMob.ui.theme.Ink
import com.example.pyMob.ui.theme.InkMuted
import com.example.pyMob.ui.theme.InkSecondary
import com.example.pyMob.ui.theme.PlexMono
import com.example.pyMob.ui.theme.PlexSans
import kotlinx.coroutines.delay

@Composable
fun PyMobDialogCard(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 520.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp),
        ) {
            Surface(
                modifier = modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = maxWidth),
                shape = RoundedCornerShape(18.dp),
                color = BlueprintSurfaceRaised,
                contentColor = Ink,
                border = BorderStroke(1.dp, BlueprintLine),
                tonalElevation = 0.dp,
            ) {
                Column(Modifier.padding(20.dp), content = content)
            }
        }
    }
}

@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
    helper: String? = null,
) {
    var value by remember { mutableStateOf(initialValue) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(180)
        focusRequester.requestFocus()
    }
    val submit = {
        val cleaned = value.trim()
        if (cleaned.isNotEmpty()) onConfirm(cleaned)
    }

    PyMobDialogCard(onDismissRequest = onDismissRequest) {
        Text(
            text = title,
            color = Ink,
            fontFamily = PlexSans,
            fontSize = 19.sp,
        )
        if (helper != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = helper,
                color = InkMuted,
                fontFamily = PlexSans,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            colors = promptFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel", color = InkSecondary)
            }
            Spacer(Modifier.padding(horizontal = 3.dp))
            Button(
                onClick = submit,
                enabled = value.isNotBlank(),
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amber,
                    contentColor = BlueprintBackground,
                ),
            ) {
                Text(confirmLabel, fontFamily = PlexSans)
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    PyMobDialogCard(onDismissRequest = onDismissRequest) {
        Text(
            text = title,
            color = Ink,
            fontFamily = PlexSans,
            fontSize = 19.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            color = InkSecondary,
            fontFamily = PlexSans,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel", color = InkSecondary)
            }
            Spacer(Modifier.padding(horizontal = 3.dp))
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) CoralDim else Amber,
                    contentColor = if (destructive) Coral else BlueprintBackground,
                ),
            ) {
                Text(confirmLabel, fontFamily = PlexSans)
            }
        }
    }
}

@Composable
fun DialogSectionLabel(text: String) {
    Text(
        text = text,
        color = InkSecondary,
        fontFamily = PlexMono,
        fontSize = 9.sp,
        letterSpacing = 1.1.sp,
    )
}

@Composable
fun promptFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    focusedBorderColor = Amber,
    unfocusedBorderColor = BlueprintLine,
    focusedLabelColor = Amber,
    unfocusedLabelColor = InkMuted,
    cursorColor = Amber,
    focusedContainerColor = BlueprintBackground,
    unfocusedContainerColor = BlueprintBackground,
)
