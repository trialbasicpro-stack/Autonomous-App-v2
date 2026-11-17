package com.example.ui

import android.text.format.Formatter
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CallHistoryItem
import com.example.model.ContactEntry
import com.example.model.DeviceNotificationItem
import com.example.model.DevicePermissionSnapshot
import com.example.model.StorageSummary
import com.example.model.VoiceLockState
import com.example.model.VoiceRecordingMode
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VoiceAssistantBanner(
    voiceLockState: VoiceLockState,
    assistantReply: String?,
    onVoiceSpeakClick: () -> Unit,
    onStopVoiceClick: () -> Unit,
    onUnlockOnlyClick: () -> Unit,
    onLockNowClick: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onDismissReply: () -> Unit
) {
    val isRecording = voiceLockState.recordingMode != VoiceRecordingMode.NONE
    val isLocked = voiceLockState.isEnabled && !voiceLockState.isUnlockedThisSession
    val accentColor by animateColorAsState(
        targetValue = when {
            isRecording -> CyberCoral
            isLocked -> CyberAmber
            voiceLockState.isEnabled -> CyberEmerald
            else -> CyberCyan
        },
        label = "voiceBannerAccent"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.2.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isRecording -> Icons.Default.GraphicEq
                                    isLocked -> Icons.Default.Lock
                                    voiceLockState.isEnabled -> Icons.Default.LockOpen
                                    else -> Icons.Default.RecordVoiceOver
                                },
                                contentDescription = "Voice Lock Status",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isRecording -> "Listening to Your Voice…"
                                    isLocked -> "Voice Lock Armed (Locked)"
                                    voiceLockState.isEnabled -> "Voice Lock Verified (Owner)"
                                    else -> "Voice Assistant Ready"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = voiceLockState.lastVerificationMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (voiceLockState.isEnabled && voiceLockState.isUnlockedThisSession && !isRecording) {
                        OutlinedButton(
                            onClick = onLockNowClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lock_voice_session_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lock")
                        }
                    } else if (!voiceLockState.isEnrolled) {
                        TextButton(
                            onClick = onOpenVoiceSetup,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("setup_voice_lock_link")
                        ) {
                            Text("Enroll Voice", color = CyberCyan)
                        }
                    }
                }

                if (isRecording) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { voiceLockState.liveRmsLevel.coerceIn(0.08f, 1f) },
                        color = CyberCoral,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val primaryAccent = MaterialTheme.colorScheme.primary
                    Button(
                        onClick = if (isRecording) onStopVoiceClick else onVoiceSpeakClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) CyberCoral else primaryAccent,
                            contentColor = if (isRecording) Color.White else MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("voice_command_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Speak Command",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) "Done Speaking" else "Speak Command",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isLocked && !isRecording) {
                        FilledTonalButton(
                            onClick = onUnlockOnlyClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("voice_unlock_only_button")
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = "Unlock Voice", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Verify Voice")
                        }
                    }
                }
            }
        }

        if (!assistantReply.isNullOrBlank()) {
            Surface(
                color = CyberCyan.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "Assistant Reply",
                        tint = CyberCyan,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Autonomous 2.0 Answer",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberCyan
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = assistantReply,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismissReply,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss answer")
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceHubTab(
    permissions: DevicePermissionSnapshot,
    voiceLockState: VoiceLockState,
    notifications: List<DeviceNotificationItem>,
    contacts: List<ContactEntry>,
    callHistory: List<CallHistoryItem>,
    storageSummary: StorageSummary,
    isTorchOn: Boolean,
    mediaVolumePercent: Int,
    onRefreshAll: () -> Unit,
    onEnrollVoiceSample: () -> Unit,
    onStopVoiceRecording: () -> Unit,
    onResetVoiceEnrollment: () -> Unit,
    onToggleVoiceLockEnabled: (Boolean) -> Unit,
    onToggleRequireVoiceForText: (Boolean) -> Unit,
    onToggleSpeakAloud: (Boolean) -> Unit,
    onChangeVoiceThreshold: (Float) -> Unit,
    onVerifyVoiceNow: () -> Unit,
    onLockVoiceNow: () -> Unit,
    onToggleTorch: () -> Unit,
    onAdjustVolume: (String) -> Unit,
    onOpenSystemSetting: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestCallPermission: () -> Unit,
    onRequestPostNotifPermission: () -> Unit,
    onPickStorageFolder: () -> Unit,
    onPickPhotoOrVideo: () -> Unit,
    onOpenStorageDocument: (String, String) -> Unit,
    onReplyNotification: (String, String) -> Unit,
    onDismissNotification: (String) -> Unit,
    onDismissAllNotifications: () -> Unit,
    onCallTarget: (String) -> Unit,
    onOpenDeviceCallList: () -> Unit
) {
    val context = LocalContext.current
    var contactSearch by remember { mutableStateOf("") }
    var replyTargetNotif by remember { mutableStateOf<DeviceNotificationItem?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    val filteredContacts = remember(contacts, contactSearch) {
        val q = contactSearch.trim().lowercase()
        if (q.isEmpty()) contacts.take(10)
        else contacts.filter {
            it.name.lowercase().contains(q) || it.phoneNumber.contains(q)
        }.take(15)
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Voice Lock Security & Biometric Enrollment Card
        item {
            VoiceLockManagementCard(
                state = voiceLockState,
                micGranted = permissions.recordAudioGranted,
                onRequestMic = onRequestMicPermission,
                onRecordSample = onEnrollVoiceSample,
                onStopRecording = onStopVoiceRecording,
                onResetEnrollment = onResetVoiceEnrollment,
                onToggleEnabled = onToggleVoiceLockEnabled,
                onToggleRequireForText = onToggleRequireVoiceForText,
                onToggleSpeakAloud = onToggleSpeakAloud,
                onThresholdChange = onChangeVoiceThreshold,
                onTestVerify = onVerifyVoiceNow,
                onLockNow = onLockVoiceNow
            )
        }

        // 2. A-to-Z Hardware & Quick Control Deck
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "A-to-Z Device Controls",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Media Vol ${mediaVolumePercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeviceQuickChip(
                            icon = if (isTorchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            label = if (isTorchOn) "Torch ON" else "Torch OFF",
                            accent = if (isTorchOn) CyberAmber else CyberCyan,
                            onClick = onToggleTorch,
                            testTag = "hub_torch_button"
                        )
                        DeviceQuickChip(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Vol +",
                            accent = CyberCyan,
                            onClick = { onAdjustVolume("up") },
                            testTag = "hub_vol_up"
                        )
                        DeviceQuickChip(
                            icon = Icons.AutoMirrored.Filled.VolumeDown,
                            label = "Vol -",
                            accent = CyberCyan,
                            onClick = { onAdjustVolume("down") },
                            testTag = "hub_vol_down"
                        )
                        DeviceQuickChip(
                            icon = Icons.AutoMirrored.Filled.VolumeOff,
                            label = "Mute",
                            accent = CyberCoral,
                            onClick = { onAdjustVolume("mute") },
                            testTag = "hub_vol_mute"
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeviceQuickChip(Icons.Default.Wifi, "Wi-Fi", CyberEmerald, { onOpenSystemSetting("wifi") }, "hub_wifi")
                        DeviceQuickChip(Icons.Default.Bluetooth, "Bluetooth", CyberCyan, { onOpenSystemSetting("bluetooth") }, "hub_bt")
                        DeviceQuickChip(Icons.Default.Brightness6, "Display", CyberAmber, { onOpenSystemSetting("display") }, "hub_display")
                        DeviceQuickChip(Icons.Default.BatteryChargingFull, "Battery", CyberEmerald, { onOpenSystemSetting("battery") }, "hub_battery")
                        DeviceQuickChip(Icons.Default.Settings, "All Settings", CyberCyan, { onOpenSystemSetting("settings") }, "hub_settings")
                    }
                }
            }
        }

        // 3. Unified Permissions Center (A-to-Z Access)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Full Agent Permissions (${permissions.grantedCount}/${permissions.totalCount})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Enable all capabilities for full A-to-Z control.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefreshAll,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh status", tint = CyberCyan)
                        }
                    }

                    HubPermissionRow("Accessibility Control", "Screen read, taps, scrolling & overlays", permissions.accessibilityEnabled, "Enable", onOpenAccessibilitySettings, "perm_a11y")
                    HubPermissionRow("Notification Listener", "Read, reply & dismiss live notifications", permissions.notificationListenerEnabled, "Enable", onOpenNotificationListenerSettings, "perm_notif_listener")
                    HubPermissionRow("Microphone (Voice Lock)", "Remember owner voice & voice commands", permissions.recordAudioGranted, "Grant", onRequestMicPermission, "perm_mic")
                    HubPermissionRow("Camera Vision", "Capture photos & live objects for AI vision", permissions.cameraGranted, "Grant", onRequestCameraPermission, "perm_camera")
                    HubPermissionRow("Contacts Access", "Lookup contact names for calls", permissions.readContactsGranted, "Grant", onRequestContactsPermission, "perm_contacts")
                    HubPermissionRow("Direct Calling", "Place calls directly without Dialer prompt", permissions.callPhoneGranted, "Grant", onRequestCallPermission, "perm_call")
                    HubPermissionRow("Storage Folder (SAF)", "Browse & open user-selected folder", permissions.storageFolderGranted, "Choose Folder", onPickStorageFolder, "perm_storage")
                    HubPermissionRow("Agent Alerts", "Post assistant status notifications", permissions.postNotificationsGranted, "Allow", onRequestPostNotifPermission, "perm_post_notif")
                }
            }
        }

        // 4. Live Notifications Feed
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberCoral.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = CyberCoral)
                            Text(
                                text = "Live Notifications (${notifications.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (!permissions.notificationListenerEnabled) {
                            FilledTonalButton(
                                onClick = onOpenNotificationListenerSettings,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Enable Access")
                            }
                        } else if (notifications.isNotEmpty()) {
                            TextButton(
                                onClick = onDismissAllNotifications,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = "Clear all", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear All")
                            }
                        }
                    }

                    if (notifications.isEmpty()) {
                        Text(
                            text = if (permissions.notificationListenerEnabled) {
                                "No active notifications right now. Incoming alerts appear here live."
                            } else {
                                "Grant Notification Access so Autonomous 2.0 can read, summarize, and reply to incoming messages."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        notifications.take(8).forEach { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.appName} • ${item.title}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CyberCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = timeFmt.format(Date(item.timestampMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (item.canReply) {
                                            FilledTonalButton(
                                                onClick = {
                                                    replyTargetNotif = item
                                                    replyDraft = ""
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reply")
                                            }
                                        }
                                        if (!item.isOngoing) {
                                            OutlinedButton(
                                                onClick = { onDismissNotification(item.key) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Storage & Media Explorer (Play-Policy Compliant SAF + Photo Picker)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberAmber.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = "Storage", tint = CyberAmber)
                        Text(text = "Storage & Media", style = MaterialTheme.typography.titleMedium)
                    }

                    val usedFraction = if (storageSummary.totalBytes > 0L) {
                        (storageSummary.usedBytes.toFloat() / storageSummary.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val freeLabel = Formatter.formatShortFileSize(context, storageSummary.freeBytes)
                    val totalLabel = Formatter.formatShortFileSize(context, storageSummary.totalBytes)

                    LinearProgressIndicator(
                        progress = { usedFraction },
                        color = CyberAmber,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "$freeLabel free of $totalLabel internal storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onPickStorageFolder,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_storage_folder_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Folder", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (storageSummary.grantedFolderLabel.isBlank()) "Grant Folder" else "Change Folder")
                        }

                        OutlinedButton(
                            onClick = onPickPhotoOrVideo,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("photo_picker_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Media", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo Picker")
                        }
                    }

                    if (storageSummary.grantedFolderLabel.isNotBlank()) {
                        Text(
                            text = "Connected Folder: ${storageSummary.grantedFolderLabel} (${storageSummary.items.size} items)",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberEmerald
                        )
                        storageSummary.items.take(8).forEach { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenStorageDocument(file.uriString, file.mimeType) }
                                    .padding(vertical = 6.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (file.isDirectory) Icons.Default.Folder else Icons.Default.Description,
                                    contentDescription = file.name,
                                    tint = if (file.isDirectory) CyberAmber else CyberCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!file.isDirectory && file.sizeBytes > 0L) {
                                    Text(
                                        text = Formatter.formatShortFileSize(context, file.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (storageSummary.pickedMediaLabels.isNotEmpty()) {
                        Text(
                            text = "Recent Photo Picker Items: ${storageSummary.pickedMediaLabels.take(4).joinToString()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 6. Contacts & Call List Panel
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberEmerald.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Contacts, contentDescription = "Calls & Contacts", tint = CyberEmerald)
                            Text(text = "Calls, Contacts & Call List", style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(
                            onClick = onOpenDeviceCallList,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_call_list_button")
                        ) {
                            Icon(Icons.Default.History, contentDescription = "Call List", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call List")
                        }
                    }

                    if (!permissions.readContactsGranted) {
                        OutlinedButton(
                            onClick = onRequestContactsPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Allow Contacts Access to Search & Call by Name")
                        }
                    } else {
                        OutlinedTextField(
                            value = contactSearch,
                            onValueChange = { contactSearch = it },
                            placeholder = { Text("Search contacts or enter number…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        filteredContacts.forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, style = MaterialTheme.typography.labelLarge)
                                    Text(contact.phoneNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FilledTonalButton(
                                    onClick = { onCallTarget(contact.phoneNumber) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Call ${contact.name}", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            }
                        }
                    }

                    if (callHistory.isNotEmpty()) {
                        Text(
                            text = "Recent Assistant Call Log",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberEmerald
                        )
                        callHistory.take(5).forEach { call ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${call.contactName} (${call.phoneNumber})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onCallTarget(call.phoneNumber) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Redial")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyTargetNotif?.let { target ->
        AlertDialog(
            onDismissRequest = { replyTargetNotif = null },
            title = { Text("Reply to ${target.appName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.title}: ${target.text}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        placeholder = { Text("Type quick reply…") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReplyNotification(target.key, replyDraft)
                        replyTargetNotif = null
                    },
                    enabled = replyDraft.isNotBlank()
                ) {
                    Text("Send Reply")
                }
            },
            dismissButton = {
                TextButton(onClick = { replyTargetNotif = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VoiceLockManagementCard(
    state: VoiceLockState,
    micGranted: Boolean,
    onRequestMic: () -> Unit,
    onRecordSample: () -> Unit,
    onStopRecording: () -> Unit,
    onResetEnrollment: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRequireForText: (Boolean) -> Unit,
    onToggleSpeakAloud: (Boolean) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onTestVerify: () -> Unit,
    onLockNow: () -> Unit
) {
    val isRecording = state.recordingMode != VoiceRecordingMode.NONE
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, CyberCyan.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = "Voice Lock", tint = CyberCyan)
                    Column {
                        Text(text = "Voice Lock Biometric Shield", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Remembers your voice • Answers only to you",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = state.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    enabled = state.isEnrolled,
                    modifier = Modifier.testTag("voice_lock_enable_switch")
                )
            }

            // Sample Enrollment Progress
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..state.requiredSampleCount).forEach { idx ->
                    val done = idx <= state.enrolledSampleCount
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (done) CyberEmerald else MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
                Text(
                    text = "${state.enrolledSampleCount}/${state.requiredSampleCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isEnrolled) CyberEmerald else CyberAmber
                )
            }

            if (isRecording) {
                LinearProgressIndicator(
                    progress = { state.liveRmsLevel.coerceIn(0.08f, 1f) },
                    color = CyberCoral,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Text(
                text = state.lastVerificationMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!micGranted) {
                    Button(
                        onClick = onRequestMic,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("enroll_grant_mic_button")
                    ) {
                        Text("Allow Mic to Enroll")
                    }
                } else {
                    Button(
                        onClick = if (isRecording) onStopRecording else onRecordSample,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) CyberCoral else MaterialTheme.colorScheme.primary,
                            contentColor = if (isRecording) Color.White else MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("record_voice_sample_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Record Voice Sample",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                isRecording -> "Stop"
                                state.isEnrolled -> "Add / Update Voice"
                                else -> "Record Sample (${state.enrolledSampleCount + 1}/3)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (state.isEnrolled) {
                    OutlinedButton(
                        onClick = onTestVerify,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("test_voice_verify_button")
                    ) {
                        Text("Test Voice")
                    }
                }
            }

            if (state.isEnrolled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Require Voice Lock even for typed prompts",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.requireVoiceForText,
                        onCheckedChange = onToggleRequireForText
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Speak answers aloud (Verified Owner)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.speakRepliesAloud,
                        onCheckedChange = onToggleSpeakAloud
                    )
                }

                Column {
                    Text(
                        text = "Voice Match Strictness: ${(state.similarityThreshold * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan
                    )
                    Slider(
                        value = state.similarityThreshold,
                        onValueChange = onThresholdChange,
                        valueRange = 0.65f..0.92f
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isEnabled && state.isUnlockedThisSession) {
                        OutlinedButton(
                            onClick = onLockNow,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Lock Now")
                        }
                    }
                    TextButton(
                        onClick = onResetEnrollment,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reset Voiceprint", color = CyberCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceQuickChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = accent)
        }
    }
}

@Composable
private fun HubPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (granted) CyberEmerald.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = title,
            tint = if (granted) CyberEmerald else CyberAmber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(
            onClick = onAction,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Text(if (granted) "Ready" else actionLabel)
        }
    }
}
