package com.example.farmbot.ui.presets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.farmbot.R
import com.example.farmbot.data.DEFAULT_PRESETS
import com.example.farmbot.data.Preset
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.MAX_PRESET_STEPS
import com.example.farmbot.ui.AppViewModelProvider
import com.example.farmbot.ui.common.HintText
import com.example.farmbot.ui.common.StatusTile
import com.example.farmbot.ui.theme.FarmBotTheme

// One preset as a big button: tap runs it, long-press opens the options
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetTile(
    preset: Preset,
    isRunning: Boolean,
    enabled: Boolean,
    onRun: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        color = if (isRunning) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(shape)
            .combinedClickable(enabled = enabled, onClick = onRun, onLongClick = onLongPress),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = preset.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = preset.steps.joinToString(" · ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// Screen 5: saved presets as big buttons
@Composable
fun PresetsScreen(
    presets: List<Preset>,
    armPose: String,
    gripper: String,
    runningPresetId: String?,
    lastPresetRun: String?,
    buttonsEnabled: Boolean,
    onRun: (Preset) -> Unit,
    onLongPress: (Preset) -> Unit,
    onNewPreset: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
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
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(presets) { preset ->
                PresetTile(
                    preset = preset,
                    isRunning = preset.id == runningPresetId,
                    enabled = buttonsEnabled,
                    onRun = { onRun(preset) },
                    onLongPress = { onLongPress(preset) },
                )
            }
            item {
                OutlinedButton(
                    onClick = onNewPreset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("+ New preset")
                }
            }
        }
        Text(
            text = "Long-press a preset to edit or delete it",
            style = MaterialTheme.typography.bodySmall,
        )
        HintText(text = hint)
        OutlinedButton(
            onClick = onReset,
            enabled = buttonsEnabled,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text("RESET (back to rest)")
        }
        Text(
            text = "Last preset run: ${lastPresetRun ?: "none"}",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// Screen 5b: pop-up with Edit and Delete
@Composable
fun PresetOptionsDialog(
    preset: Preset,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preset.name) },
        text = { Text(preset.steps.joinToString(" · ") { it.name }) },
        confirmButton = {
            TextButton(onClick = onEdit) {
                Text("Edit")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Delete")
            }
        },
    )
}

// One step of the editor: number, command, arrows to move it and × to remove it
@Composable
private fun StepRow(
    number: Int,
    command: ArmCommand,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$number",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.width(28.dp),
            )
            Text(text = command.name, modifier = Modifier.weight(1f))
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(painter = painterResource(R.drawable.ic_arrow_up), contentDescription = "Move up")
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(painter = painterResource(R.drawable.ic_arrow_down), contentDescription = "Move down")
            }
            IconButton(onClick = onRemove) {
                Icon(painter = painterResource(R.drawable.ic_close), contentDescription = "Remove step")
            }
        }
    }
}

// Screen 6: build or change a preset
@Composable
fun PresetEditorScreen(
    title: String,
    name: String,
    steps: List<ArmCommand>,
    canAddStep: Boolean,
    canSave: Boolean,
    onNameChange: (String) -> Unit,
    onAddStep: (ArmCommand) -> Unit,
    onRemoveStep: (index: Int) -> Unit,
    onMoveStep: (from: Int, to: Int) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painter = painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Steps (${steps.size}/$MAX_PRESET_STEPS)",
            style = MaterialTheme.typography.titleSmall,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(steps) { index, command ->
                StepRow(
                    number = index + 1,
                    command = command,
                    canMoveUp = index > 0,
                    canMoveDown = index < steps.lastIndex,
                    onMoveUp = { onMoveStep(index, index - 1) },
                    onMoveDown = { onMoveStep(index, index + 1) },
                    onRemove = { onRemoveStep(index) },
                )
            }
        }
        Text(text = "Add a step", style = MaterialTheme.typography.titleSmall)
        ArmCommand.entries.chunked(3).forEach { rowCommands ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowCommands.forEach { command ->
                    AssistChip(
                        onClick = { onAddStep(command) },
                        label = { Text("+ ${command.name}") },
                        enabled = canAddStep,
                    )
                }
            }
        }
        Button(
            onClick = onSave,
            enabled = canSave,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Save preset")
        }
    }
}

// Screen 5 with its ViewModel; the options pop-up (5b) shows while a preset is selected
@Composable
fun PresetsRoute(
    onEditPreset: (Preset) -> Unit,
    onNewPreset: () -> Unit,
    viewModel: PresetsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Id of the long-pressed preset; kept when the phone turns
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

    PresetsScreen(
        presets = state.presets,
        armPose = state.position.pose.name,
        gripper = state.position.gripper.name,
        runningPresetId = state.runningPresetId,
        lastPresetRun = state.lastPresetRun,
        buttonsEnabled = state.buttonsEnabled,
        onRun = viewModel::run,
        onLongPress = { preset -> selectedId = preset.id },
        onNewPreset = onNewPreset,
        onReset = viewModel::reset,
        hint = state.hint,
    )

    state.presets.firstOrNull { it.id == selectedId }?.let { preset ->
        PresetOptionsDialog(
            preset = preset,
            onEdit = {
                selectedId = null
                onEditPreset(preset)
            },
            onDelete = {
                selectedId = null
                viewModel.delete(preset)
            },
            onDismiss = { selectedId = null },
        )
    }
}

// Screen 6 with its ViewModel
@Composable
fun PresetEditorRoute(
    onBack: () -> Unit,
    viewModel: PresetEditorViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PresetEditorScreen(
        title = if (state.isNew) "New preset" else "Edit preset",
        name = state.name,
        steps = state.steps,
        canAddStep = state.canAddStep,
        canSave = state.canSave,
        onNameChange = viewModel::changeName,
        onAddStep = viewModel::addStep,
        onRemoveStep = viewModel::removeStep,
        onMoveStep = viewModel::moveStep,
        onSave = {
            if (viewModel.save()) {
                onBack()
            }
        },
        onBack = onBack,
    )
}

// Example presets for the previews
private val previewPresets = DEFAULT_PRESETS

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun PresetsScreenPreview() {
    FarmBotTheme {
        PresetsScreen(
            presets = previewPresets,
            armPose = "UP",
            gripper = "CLOSED",
            runningPresetId = previewPresets[0].id,
            lastPresetRun = "Pick_Up",
            buttonsEnabled = true,
            onRun = {},
            onLongPress = {},
            onNewPreset = {},
            onReset = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PresetEditorScreenPreview() {
    FarmBotTheme {
        PresetEditorScreen(
            title = "Edit preset",
            name = "Pick_Up",
            steps = previewPresets[0].steps,
            canAddStep = true,
            canSave = true,
            onNameChange = {},
            onAddStep = {},
            onRemoveStep = {},
            onMoveStep = { _, _ -> },
            onSave = {},
            onBack = {},
        )
    }
}
