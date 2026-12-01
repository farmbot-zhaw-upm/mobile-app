package com.example.farmbot.ui.vehicle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.farmbot.protocol.VehicleCommand
import com.example.farmbot.ui.common.CommandFeedback
import com.example.farmbot.ui.common.CommandPill
import com.example.farmbot.ui.theme.FarmBotTheme

// A direction button: filled when it is the active direction, soft when it is not
@Composable
fun DirectionButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(width = 96.dp, height = 72.dp),
        shape = RoundedCornerShape(16.dp),
        colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        contentPadding = PaddingValues(4.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

// Screen 7: one tap per direction, the vehicle keeps going until another direction or STOP
@Composable
fun VehicleScreen(
    activeDirection: VehicleCommand?,
    lastCommand: VehicleCommand?,
    feedback: CommandFeedback,
    directionsEnabled: Boolean,
    onDirection: (VehicleCommand) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Drive the base", style = MaterialTheme.typography.headlineSmall)
        Text(text = "Tap STOP at any time to halt the wheels.", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(8.dp))
        DirectionButton(
            text = "FORWARD",
            selected = activeDirection == VehicleCommand.FORWARD,
            enabled = directionsEnabled,
            onClick = { onDirection(VehicleCommand.FORWARD) },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DirectionButton(
                text = "TURN_LEFT",
                selected = activeDirection == VehicleCommand.TURN_LEFT,
                enabled = directionsEnabled,
                onClick = { onDirection(VehicleCommand.TURN_LEFT) },
            )
            Button(
                onClick = onStop,
                modifier = Modifier.size(96.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                contentPadding = PaddingValues(4.dp),
            ) {
                Text(text = "STOP", style = MaterialTheme.typography.titleMedium)
            }
            DirectionButton(
                text = "TURN_RIGHT",
                selected = activeDirection == VehicleCommand.TURN_RIGHT,
                enabled = directionsEnabled,
                onClick = { onDirection(VehicleCommand.TURN_RIGHT) },
            )
        }
        DirectionButton(
            text = "BACKWARD",
            selected = activeDirection == VehicleCommand.BACKWARD,
            enabled = directionsEnabled,
            onClick = { onDirection(VehicleCommand.BACKWARD) },
        )
        Spacer(modifier = Modifier.height(8.dp))
        CommandPill(commandName = lastCommand?.name, feedback = feedback)
    }
}

// ---------- Example data: phase 1 only, deleted in phase 3 ----------

@Composable
fun VehicleScreenDemo() {
    var activeDirection by remember { mutableStateOf<VehicleCommand?>(null) }
    var lastCommand by remember { mutableStateOf<VehicleCommand?>(null) }
    var feedback by remember { mutableStateOf(CommandFeedback.NONE) }

    VehicleScreen(
        activeDirection = activeDirection,
        lastCommand = lastCommand,
        feedback = feedback,
        directionsEnabled = true,
        onDirection = { direction ->
            activeDirection = direction
            lastCommand = direction
            feedback = CommandFeedback.CONFIRMED
        },
        onStop = {
            activeDirection = null
            lastCommand = VehicleCommand.STOP
            feedback = CommandFeedback.CONFIRMED
        },
    )
}

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun VehicleScreenPreview() {
    FarmBotTheme {
        VehicleScreen(
            activeDirection = VehicleCommand.FORWARD,
            lastCommand = VehicleCommand.FORWARD,
            feedback = CommandFeedback.CONFIRMED,
            directionsEnabled = true,
            onDirection = {},
            onStop = {},
        )
    }
}
