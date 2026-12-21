package com.aura.phone.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.ThemeMode
import com.aura.phone.core.designsystem.theme.accentStyle
import com.aura.phone.core.settings.AppIconShape
import com.aura.phone.ui.launchIcon

@Composable
internal fun LauncherPreview(
    theme: ThemeMode,
    shape: AppIconShape,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val context = LocalContext.current
    // Use the same drawable as the launcher entry, including transparency.
    val image = remember(context, theme, shape) {
        requireNotNull(context.getDrawable(theme.launchIcon(shape))).toBitmap(256, 256).asImageBitmap()
    }
    Image(image, description, modifier)
}

@Composable
internal fun IconShapeDialog(
    theme: ThemeMode,
    selected: AppIconShape,
    dismiss: () -> Unit,
    apply: (AppIconShape) -> Unit
) {
    val palette = LocalAuraPalette.current
    var pending by rememberSaveable(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = dismiss,
        containerColor = palette.bottomSheet,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LauncherPreview(theme, pending, Modifier.size(72.dp), "Preview of ${pending.label}")
                Column {
                    Text("App icon shape", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText))
                    Text(theme.label, color = palette.secondaryText, fontSize = 13.sp)
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Column(Modifier.selectableGroup()) {
                    AppIconShape.entries.forEach { shape ->
                        val active = pending == shape
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.interactiveSurface else Color.Transparent)
                                .selectable(active, role = Role.RadioButton) { pending = shape }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LauncherPreview(theme, shape, Modifier.size(38.dp))
                            Text(shape.label, Modifier.weight(1f), style = accentStyle(palette.primaryText, active))
                            RadioButton(active, onClick = null)
                        }
                    }
                }
                Text(
                    "Your launcher controls the outer edge and may take a moment to refresh.",
                    Modifier.padding(top = 10.dp), color = palette.secondaryText, fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { apply(pending) }, enabled = pending != selected) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }
    )
}
