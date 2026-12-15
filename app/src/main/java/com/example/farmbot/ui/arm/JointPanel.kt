package com.example.farmbot.ui.arm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.farmbot.protocol.JOINT_MAX_DEG
import com.example.farmbot.protocol.JOINT_MIN_DEG
import com.example.farmbot.protocol.Joint
import com.example.farmbot.ui.common.HintText
import com.example.farmbot.ui.theme.FarmBotTheme
import kotlin.math.roundToInt

// The angle the user typed, or null if it is not a whole number from 0 to 180
fun parseDegrees(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in JOINT_MIN_DEG..JOINT_MAX_DEG }

// "Move one motor": pick one of the six motors, give it an angle from 0 to 180 and send it.
// angles are the current angles (null while unknown); they show under each motor name.
@Composable
fun JointPanel(
    angles: Map<Joint, Int>?,
    enabled: Boolean,
    hint: String?,
    onSend: (Joint, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kept when the phone turns
    var selected by rememberSaveable { mutableStateOf(Joint.GRIPPER) }
    var text by rememberSaveable { mutableStateOf("") }
    val degrees = parseDegrees(text)

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "Move one motor", style = MaterialTheme.typography.titleMedium)

            // The six motors, in three rows of two ("Shoulder 170°" needs the width)
            for (row in Joint.entries.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (joint in row) {
                        FilterChip(
                            selected = joint == selected,
                            onClick = {
                                selected = joint
                                // Start from the angle the motor has now
                                angles?.get(joint)?.let { text = it.toString() }
                            },
                            label = { Text("${joint.label} ${angles?.get(joint)?.let { "$it°" } ?: "–"}") },
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // The angle: typed, or moved with the slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter { it.isDigit() }.take(3) },
                    label = { Text("Degrees") },
                    singleLine = true,
                    isError = text.isNotEmpty() && degrees == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = enabled,
                    modifier = Modifier.width(110.dp),
                )
                Slider(
                    value = (degrees ?: 0).toFloat(),
                    onValueChange = { text = it.roundToInt().toString() },
                    valueRange = JOINT_MIN_DEG.toFloat()..JOINT_MAX_DEG.toFloat(),
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = if (text.isNotEmpty() && degrees == null) "Use a whole number from 0 to 180" else "From 0 to 180°",
                style = MaterialTheme.typography.bodySmall,
                color = if (text.isNotEmpty() && degrees == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = { degrees?.let { onSend(selected, it) } },
                enabled = enabled && degrees != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (degrees != null) "Send ${selected.label} to $degrees°" else "Send")
            }
            HintText(text = hint, modifier = Modifier.fillMaxWidth())
        }
    }
}

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun JointPanelPreview() {
    FarmBotTheme {
        JointPanel(
            angles = mapOf(
                Joint.GRIPPER to 160, Joint.ROTATION to 69, Joint.WRIST to 150,
                Joint.ELBOW to 179, Joint.SHOULDER to 170, Joint.BASE to 60,
            ),
            enabled = true,
            hint = null,
            onSend = { _, _ -> },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun JointPanelLockedPreview() {
    FarmBotTheme {
        JointPanel(angles = null, enabled = false, hint = "Press RESET first: the app needs the six angles", onSend = { _, _ -> })
    }
}
