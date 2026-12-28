package io.github.shoalapps.shoal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.shoal.Graph
import io.github.shoalapps.shoal.data.PrivateApps
import io.github.shoalapps.shoal.data.ShoalApp
import kotlinx.coroutines.launch

/** Adds an app that isn't public, from its code and passphrase. */
@Composable
internal fun PrivateAppDialog(onDone: (ShoalApp?) -> Unit) {
    // Not kept when the screen is recreated, as that would write the passphrase down.
    var code by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDone(null) },
        title = { Text("Add a private app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paste the code you were given and type its passphrase. The app must be signed by Cuttle Apps.")
                OutlinedTextField(code, { code = it; problem = null }, Modifier.fillMaxWidth().testTag("private-code"), enabled = !busy, label = { Text("Code") }, maxLines = 3)
                OutlinedTextField(
                    passphrase, { passphrase = it; problem = null }, Modifier.fillMaxWidth().testTag("private-passphrase"), enabled = !busy, label = { Text("Passphrase") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && code.isNotBlank() && passphrase.isNotEmpty(), onClick = {
                busy = true
                scope.launch {
                    try {
                        val app = PrivateApps.add(code, passphrase)
                        Graph.scope.launch { Graph.check() }
                        onDone(app)
                    } catch (e: PrivateApps.Refused) {
                        problem = e.problem.message
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { onDone(null) }) { Text("Cancel") } },
    )
}
