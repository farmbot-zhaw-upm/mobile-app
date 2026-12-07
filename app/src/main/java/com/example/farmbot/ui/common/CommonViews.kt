package com.example.farmbot.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// Small box with a label on top and a value below, e.g. "Arm" / "UP"
@Composable
fun StatusTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(text = value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

// Pill at the bottom of Arm and Vehicle: last command and whether the ESP32 confirmed it.
// detail says why a command failed.
@Composable
fun CommandPill(
    commandName: String?,
    feedback: CommandFeedback,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val text = when (feedback) {
        CommandFeedback.NONE -> "No command sent yet"
        CommandFeedback.SENDING -> "Sending: $commandName…"
        CommandFeedback.CONFIRMED -> "Last command sent: $commandName"
        CommandFeedback.REJECTED -> "Rejected: $commandName"
        CommandFeedback.NO_RESPONSE -> "No response: $commandName"
    } + if (detail != null) " · $detail" else ""
    val background = when (feedback) {
        CommandFeedback.CONFIRMED -> Color(0xFFDDF3DD)
        CommandFeedback.REJECTED, CommandFeedback.NO_RESPONSE -> MaterialTheme.colorScheme.errorContainer
        CommandFeedback.NONE, CommandFeedback.SENDING -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when (feedback) {
        CommandFeedback.CONFIRMED -> Color(0xFF1B5E20)
        CommandFeedback.REJECTED, CommandFeedback.NO_RESPONSE -> MaterialTheme.colorScheme.onErrorContainer
        CommandFeedback.NONE, CommandFeedback.SENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = background,
        contentColor = textColor,
        shape = RoundedCornerShape(20.dp), // round ends; still tidy when the text takes two lines
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

// One line under the buttons that says why they are off, e.g. "Stop the vehicle to use the arm"
@Composable
fun HintText(text: String?, modifier: Modifier = Modifier) {
    if (text != null) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = modifier,
        )
    }
}
