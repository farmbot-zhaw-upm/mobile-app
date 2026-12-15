package com.example.farmbot.ui.arm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.Joint
import com.example.farmbot.ui.AppViewModelProvider
import com.example.farmbot.ui.common.CommandFeedback
import com.example.farmbot.ui.common.CommandPill
import com.example.farmbot.ui.common.HintText
import com.example.farmbot.ui.common.StatusTile
import com.example.farmbot.ui.theme.FarmBotTheme

// One big arm button; avoids writing the same Button four times
@Composable
private fun ArmButton(
    command: ArmCommand,
    enabled: Boolean,
    onCommand: (ArmCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = { onCommand(command) },
        enabled = enabled,
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Text(command.name)
    }
}

// Screen 4: arm buttons, status boxes and the command pill
@Composable
fun ArmScreen(
    armPose: String,
    gripper: String,
    lastCommand: String?,
    feedback: CommandFeedback,
    buttonsEnabled: Boolean,
    onCommand: (ArmCommand) -> Unit,
    modifier: Modifier = Modifier,
    feedbackDetail: String? = null,
    hint: String? = null,
    jointAngles: Map<Joint, Int>? = null,
    jointsEnabled: Boolean = false,
    jointHint: String? = null,
    onJoint: (Joint, Int) -> Unit = { _, _ -> },
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()) // the motor panel makes the screen longer
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusTile(label = "Arm", value = armPose, modifier = Modifier.weight(1f))
            StatusTile(label = "Gripper", value = gripper, modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArmButton(ArmCommand.OPEN, buttonsEnabled, onCommand, Modifier.weight(1f))
            ArmButton(ArmCommand.CLOSE, buttonsEnabled, onCommand, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArmButton(ArmCommand.PRESS_DOWN, buttonsEnabled, onCommand, Modifier.weight(1f))
            ArmButton(ArmCommand.MOVE_UP, buttonsEnabled, onCommand, Modifier.weight(1f))
        }
        OutlinedButton(
            onClick = { onCommand(ArmCommand.RESET) },
            enabled = buttonsEnabled,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text("RESET (back to rest)")
        }
        HintText(text = hint)
        CommandPill(commandName = lastCommand, feedback = feedback, detail = feedbackDetail)
        JointPanel(angles = jointAngles, enabled = jointsEnabled, hint = jointHint, onSend = onJoint)
    }
}

// Screen 4 with its ViewModel
@Composable
fun ArmRoute(viewModel: ArmViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ArmScreen(
        armPose = state.position.pose.name,
        gripper = state.position.gripper.name,
        lastCommand = state.sent.command,
        feedback = state.sent.feedback,
        buttonsEnabled = state.buttonsEnabled,
        onCommand = viewModel::send,
        feedbackDetail = state.sent.detail,
        hint = state.hint,
        jointAngles = state.jointAngles,
        jointsEnabled = state.jointsEnabled,
        jointHint = state.jointHint,
        onJoint = viewModel::sendJoint,
    )
}

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun ArmScreenConfirmedPreview() {
    FarmBotTheme {
        ArmScreen(
            armPose = "UP",
            gripper = "CLOSED",
            lastCommand = "OPEN",
            feedback = CommandFeedback.CONFIRMED,
            buttonsEnabled = true,
            onCommand = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ArmScreenRejectedPreview() {
    FarmBotTheme {
        ArmScreen(
            armPose = "DOWN",
            gripper = "OPEN",
            lastCommand = "CLOSE",
            feedback = CommandFeedback.REJECTED,
            buttonsEnabled = true,
            onCommand = {},
        )
    }
}
