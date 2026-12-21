package com.aura.phone.ui.voicemail

import com.aura.phone.core.designsystem.theme.accentStyle
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.R
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.SheetGroupedSurface
import com.aura.phone.core.designsystem.components.SheetHairlineDivider
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.ManropeDisplayFamily
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.vicePageBackground
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.formatCallDuration
import com.aura.phone.core.voicemail.VoicemailItem
import com.aura.phone.core.voicemail.VoicemailLoadState
import com.aura.phone.core.voicemail.VoicemailRepository
import com.aura.phone.ui.recents.formatReferenceRecentTime
import kotlinx.coroutines.launch

@Composable
fun VoicemailScreen(
    customVoicemailNumber: String,
    isDefaultDialer: Boolean,
    contactsByKey: Map<String, ContactItem>,
    onCallVoicemail: () -> Unit,
    onCallNumber: (String) -> Unit,
    onSaveVoicemailNumber: (String) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadState by remember { mutableStateOf<VoicemailLoadState>(VoicemailLoadState.Loading) }
    var playingId by remember { mutableStateOf<Long?>(null) }
    var showNumberDialog by remember { mutableStateOf(false) }

    val mediaPlayer = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isDefaultDialer) {
        loadState = if (isDefaultDialer) {
            VoicemailRepository.loadVoicemails(context)
        } else {
            VoicemailLoadState.Unavailable
        }
    }

    fun togglePlayback(item: VoicemailItem) {
        if (!item.hasContent) return
        if (playingId == item.id) {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.reset()
            }
            playingId = null
        } else {
            runCatching {
                mediaPlayer.reset()
                mediaPlayer.setDataSource(context, item.contentUri)
                mediaPlayer.setOnCompletionListener { playingId = null }
                mediaPlayer.prepare()
                mediaPlayer.start()
                playingId = item.id
                if (!item.isRead) {
                    scope.launch { VoicemailRepository.markRead(context, item.id) }
                }
            }.onFailure {
                playingId = null
            }
        }
    }

    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .vicePageBackground()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VicePillButton(
                label = "Number",
                onClick = { showNumberDialog = true }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = navBottomPad + 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "vm_title") {
                Text(
                    text = "Voicemail",
                    fontFamily = ManropeDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    style = accentStyle(palette.primaryText)
                )
            }

            item(key = "vm_call_card") {
                SheetGroupedSurface {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClick = onCallVoicemail)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(palette.callGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_voicemail,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Call Voicemail",
                                fontFamily = NeutralSansFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                style = accentStyle(palette.primaryText)
                            )
                            Text(
                                text = customVoicemailNumber.ifBlank { "Carrier default access number" },
                                fontFamily = NeutralSansFamily,
                                fontSize = 13.sp,
                                color = palette.secondaryText
                            )
                        }
                        LineIcon(
                            iconRes = R.drawable.ic_line_call,
                            contentDescription = null,
                            tint = palette.characterPink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when (val state = loadState) {
                VoicemailLoadState.Loading -> {
                    item(key = "vm_loading") {
                        Text(
                            text = "Checking carrier visual voicemail…",
                            fontFamily = NeutralSansFamily,
                            fontSize = 14.sp,
                            color = palette.secondaryText,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                    }
                }
                VoicemailLoadState.Unavailable -> {
                    item(key = "vm_unavailable") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.primarySurface)
                                .border(0.5.dp, palette.subtleOutline, RoundedCornerShape(18.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_voicemail,
                                contentDescription = null,
                                tint = palette.tertiaryText,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (isDefaultDialer) "Carrier Visual Voicemail Unavailable" else "Default Phone Role Required",
                                fontFamily = NeutralSansFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                style = accentStyle(palette.primaryText),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isDefaultDialer) {
                                    "Your carrier has not provisioned Android Visual Voicemail on this SIM. Tap Call Voicemail above to listen via carrier voice menu."
                                } else {
                                    "Set Line as your default phone app to read carrier visual voicemails."
                                },
                                fontFamily = NeutralSansFamily,
                                fontSize = 13.sp,
                                color = palette.secondaryText,
                                textAlign = TextAlign.Center
                            )
                            if (!isDefaultDialer) {
                                Spacer(modifier = Modifier.height(14.dp))
                                VicePillButton(
                                    label = "Set as Default",
                                    emphasized = true,
                                    onClick = onRequestDefaultDialer
                                )
                            }
                        }
                    }
                }
                is VoicemailLoadState.Loaded -> {
                    if (state.items.isEmpty()) {
                        item(key = "vm_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.primarySurface)
                                    .padding(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No voicemails",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 15.sp,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    } else {
                        itemsIndexed(state.items, key = { _, vm -> "vm_${vm.id}" }) { idx, vm ->
                            val digits = vm.number.filter { it.isDigit() }
                            val contact = when {
                                digits.length >= 10 -> contactsByKey[digits.takeLast(10)]
                                digits.isNotEmpty() -> contactsByKey[digits]
                                else -> null
                            }
                            val title = contact?.displayName ?: vm.number.ifBlank { "Unknown Caller" }
                            val isPlaying = playingId == vm.id
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) {
                                            if (vm.hasContent) togglePlayback(vm)
                                            else if (vm.number.isNotBlank()) onCallNumber(vm.number)
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (!vm.isRead) palette.characterPink else Color.Transparent)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            fontFamily = NeutralSansFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            style = accentStyle(palette.primaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(formatReferenceRecentTime(vm.dateMillis))
                                                if (vm.durationSeconds > 0L) {
                                                    append(" · ")
                                                    append(formatCallDuration(vm.durationSeconds))
                                                }
                                            },
                                            fontFamily = NeutralSansFamily,
                                            fontSize = 13.sp,
                                            color = palette.secondaryText
                                        )
                                        vm.transcription?.let { tr ->
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = tr,
                                                fontFamily = NeutralSansFamily,
                                                fontSize = 13.sp,
                                                color = palette.tertiaryText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (vm.hasContent) {
                                        VicePillButton(
                                            label = if (isPlaying) "Stop" else "Play",
                                            onClick = { togglePlayback(vm) }
                                        )
                                    } else if (vm.number.isNotBlank()) {
                                        VicePillButton(
                                            label = "Call",
                                            onClick = { onCallNumber(vm.number) }
                                        )
                                    }
                                }
                                if (idx < state.items.lastIndex) {
                                    SheetHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNumberDialog) {
        var input by remember(customVoicemailNumber) { mutableStateOf(customVoicemailNumber) }
        AlertDialog(
            onDismissRequest = { showNumberDialog = false },
            containerColor = palette.bottomSheet,
            title = { Text("Voicemail number", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText)) },
            text = {
                Column {
                    Text(
                        text = "Enter your carrier voicemail access number (dialed on Call Voicemail and long-press 1).",
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.sp,
                        color = palette.secondaryText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Carrier default", color = palette.tertiaryText) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText,
                            focusedBorderColor = palette.characterPink,
                            unfocusedBorderColor = palette.subtleOutline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveVoicemailNumber(input)
                    showNumberDialog = false
                }) {
                    Text("Save", color = palette.characterPink, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNumberDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}
