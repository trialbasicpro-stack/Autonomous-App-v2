package com.example.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.model.CallHistoryItem
import com.example.model.ContactEntry
import com.example.model.DevicePermissionSnapshot
import com.example.model.StorageItem
import com.example.model.StorageSummary
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Centralized Android A-to-Z Device Assistant capability controller:
 * - Permission & capability auditing
 * - Contacts lookup & Google-Play-compliant calling + assistant call history
 * - Storage metrics (StatFs), Storage Access Framework folder browsing & Photo Picker records
 * - System toggles (Flashlight torch, Media/Ringer volume, Settings panels, App launching)
 */
class DeviceCapabilityManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var isTorchOn: Boolean = false

    fun getPermissionSnapshot(isAccessibilityConnected: Boolean): DevicePermissionSnapshot {
        val notifListenerEnabled = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        }.getOrDefault(false)

        val callGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val contactsGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val cameraGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val storageUri = getGrantedStorageTreeUri()
        val storageGranted = !storageUri.isNullOrBlank() && hasPersistedTreePermission(storageUri)

        return DevicePermissionSnapshot(
            accessibilityEnabled = isAccessibilityConnected,
            notificationListenerEnabled = notifListenerEnabled,
            callPhoneGranted = callGranted,
            readContactsGranted = contactsGranted,
            recordAudioGranted = micGranted,
            cameraGranted = cameraGranted,
            postNotificationsGranted = postNotifGranted,
            storageFolderGranted = storageGranted
        )
    }

    fun getGrantedStorageTreeUri(): String? = prefs.getString(KEY_STORAGE_TREE_URI, null)

    fun saveGrantedStorageTreeUri(uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        prefs.edit().putString(KEY_STORAGE_TREE_URI, uri.toString()).apply()
    }

    private fun hasPersistedTreePermission(uriStr: String): Boolean {
        return context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == uriStr && it.isReadPermission
        }
    }

    fun addPickedMediaRecord(uri: Uri) {
        val label = resolveUriDisplayName(uri) ?: uri.lastPathSegment ?: "Picked media"
        val current = getPickedMediaLabels().toMutableList()
        current.remove(label)
        current.add(0, label)
        val trimmed = current.take(12)
        val array = JSONArray()
        trimmed.forEach { array.put(it) }
        prefs.edit().putString(KEY_PICKED_MEDIA, array.toString()).apply()
    }

    private fun getPickedMediaLabels(): List<String> {
        val raw = prefs.getString(KEY_PICKED_MEDIA, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun resolveUriDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun readStorageSummary(): StorageSummary {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val treeUriStr = getGrantedStorageTreeUri()
        val picked = getPickedMediaLabels()

        if (treeUriStr.isNullOrBlank()) {
            return StorageSummary(
                totalBytes = total,
                freeBytes = free,
                pickedMediaLabels = picked
            )
        }

        val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull()
        if (treeUri == null || !hasPersistedTreePermission(treeUriStr)) {
            return StorageSummary(
                totalBytes = total,
                freeBytes = free,
                pickedMediaLabels = picked
            )
        }

        val items = mutableListOf<StorageItem>()
        var folderLabel = treeUri.lastPathSegment?.substringAfterLast(":") ?: "Selected Folder"

        runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            folderLabel = docId.substringAfterLast(":").ifBlank { "Device Folder" }
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext() && items.size < 40) {
                    val childId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "Unnamed"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    items.add(
                        StorageItem(
                            name = name,
                            uriString = childUri.toString(),
                            isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                            sizeBytes = size,
                            mimeType = mime,
                            lastModifiedMs = modified
                        )
                    )
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Error reading SAF directory", e)
        }

        items.sortWith(compareByDescending<StorageItem> { it.isDirectory }.thenBy { it.name.lowercase() })

        return StorageSummary(
            totalBytes = total,
            freeBytes = free,
            grantedFolderLabel = folderLabel,
            grantedFolderUri = treeUriStr,
            items = items,
            pickedMediaLabels = picked
        )
    }

    fun queryContacts(query: String = "", limit: Int = 35): List<ContactEntry> {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return emptyList()

        val contacts = mutableListOf<ContactEntry>()
        val seenNumbers = HashSet<String>()
        val normalizedQuery = query.trim().lowercase()

        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && contacts.size < limit) {
                    val id = if (idCol >= 0) cursor.getString(idCol).orEmpty() else UUID.randomUUID().toString()
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty().trim() else ""
                    val num = if (numCol >= 0) cursor.getString(numCol).orEmpty().trim() else ""
                    if (name.isBlank() || num.isBlank()) continue
                    val compactDigits = num.filter { it.isDigit() || it == '+' }
                    if (!seenNumbers.add("$name:$compactDigits")) continue

                    if (normalizedQuery.isEmpty() ||
                        name.lowercase().contains(normalizedQuery) ||
                        compactDigits.contains(normalizedQuery)
                    ) {
                        contacts.add(ContactEntry(id = id, name = name, phoneNumber = num))
                    }
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Error querying contacts", e)
        }

        return contacts
    }

    fun resolveNumberForCall(input: String): Pair<String, String> {
        val trimmed = input.trim()
        val hasDigits = trimmed.any { it.isDigit() }
        if (hasDigits && trimmed.count { it.isLetter() } == 0) {
            return trimmed to trimmed
        }
        val matches = queryContacts(query = trimmed, limit = 5)
        val best = matches.firstOrNull()
        return if (best != null) {
            best.name to best.phoneNumber
        } else {
            trimmed to trimmed.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        }
    }

    fun placeCallOrDial(nameOrNumber: String): Pair<Boolean, String> {
        val (displayName, number) = resolveNumberForCall(nameOrNumber)
        val sanitized = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (sanitized.isBlank()) {
            return false to "No phone number found for \"$nameOrNumber\""
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = Intent(
            if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            Uri.parse("tel:$sanitized")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            recordCallHistory(
                contactName = displayName,
                phoneNumber = sanitized,
                directionLabel = if (hasCallPerm) "Direct Call" else "Dialer Opened"
            )
            true to if (hasCallPerm) {
                "Calling $displayName ($sanitized)"
            } else {
                "Opened Dialer for $displayName ($sanitized)"
            }
        }.getOrElse { err ->
            false to (err.localizedMessage ?: "Unable to launch Phone call")
        }
    }

    fun recordCallHistory(contactName: String, phoneNumber: String, directionLabel: String) {
        val current = getCallHistory().toMutableList()
        current.add(
            0,
            CallHistoryItem(
                id = UUID.randomUUID().toString(),
                contactName = contactName,
                phoneNumber = phoneNumber,
                timestampMs = System.currentTimeMillis(),
                directionLabel = directionLabel
            )
        )
        val array = JSONArray()
        current.take(25).forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("contactName", item.contactName)
                    put("phoneNumber", item.phoneNumber)
                    put("timestampMs", item.timestampMs)
                    put("directionLabel", item.directionLabel)
                }
            )
        }
        prefs.edit().putString(KEY_CALL_HISTORY, array.toString()).apply()
    }

    fun getCallHistory(): List<CallHistoryItem> {
        val raw = prefs.getString(KEY_CALL_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                CallHistoryItem(
                    id = obj.optString("id", idx.toString()),
                    contactName = obj.optString("contactName", "Unknown"),
                    phoneNumber = obj.optString("phoneNumber", ""),
                    timestampMs = obj.optLong("timestampMs", 0L),
                    directionLabel = obj.optString("directionLabel", "Call")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun openDeviceCallListScreen(): Boolean {
        val callLogIntent = Intent(Intent.ACTION_VIEW).apply {
            type = CallLog.Calls.CONTENT_TYPE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val dialFallback = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(callLogIntent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(dialFallback)
                true
            }.getOrDefault(false)
        }
    }

    fun setFlashlight(mode: String = "toggle"): Pair<Boolean, String> {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false to "Camera service unavailable"
        val torchCameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return false to "No flashlight hardware found on this device"

        val targetOn = when (mode.lowercase().trim()) {
            "on", "true", "enable" -> true
            "off", "false", "disable" -> false
            else -> !isTorchOn
        }
        return runCatching {
            cameraManager.setTorchMode(torchCameraId, targetOn)
            isTorchOn = targetOn
            true to if (targetOn) "Flashlight turned ON" else "Flashlight turned OFF"
        }.getOrElse { err ->
            false to (err.localizedMessage ?: "Could not toggle flashlight")
        }
    }

    fun isFlashlightActive(): Boolean = isTorchOn

    fun adjustVolume(command: String): Pair<Boolean, String> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false to "Audio service unavailable"
        val lower = command.lowercase()
        val stream = if (lower.contains("ring") || lower.contains("call")) {
            AudioManager.STREAM_RING
        } else {
            AudioManager.STREAM_MUSIC
        }
        val streamLabel = if (stream == AudioManager.STREAM_RING) "Ring" else "Media"

        return runCatching {
            val maxVol = am.getStreamMaxVolume(stream).coerceAtLeast(1)
            when {
                lower.contains("mute") && !lower.contains("unmute") -> {
                    am.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                }
                lower.contains("unmute") -> {
                    val mid = (maxVol * 0.5f).toInt().coerceAtLeast(1)
                    am.setStreamVolume(stream, mid, AudioManager.FLAG_SHOW_UI)
                }
                lower.contains("max") -> {
                    am.setStreamVolume(stream, maxVol, AudioManager.FLAG_SHOW_UI)
                }
                lower.contains("down") || lower.contains("lower") -> {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                }
                else -> {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                }
            }
            val nowVol = am.getStreamVolume(stream)
            val pct = ((nowVol.toFloat() / maxVol.toFloat()) * 100f).toInt()
            true to "$streamLabel volume is now $pct%"
        }.getOrElse { err ->
            false to (err.localizedMessage ?: "Unable to adjust volume")
        }
    }

    fun getMediaVolumePercent(): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur.toFloat() / max.toFloat()) * 100f).toInt()
    }

    fun openSystemSetting(target: String): Pair<Boolean, String> {
        val normalized = target.lowercase().trim()
        val intent = when {
            normalized.contains("wifi") || normalized.contains("internet") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            normalized.contains("bluetooth") -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            normalized.contains("volume") || normalized.contains("sound") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            normalized.contains("display") || normalized.contains("bright") -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            normalized.contains("battery") || normalized.contains("power") -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            normalized.contains("storage") -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
            normalized.contains("notif") -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            normalized.contains("access") -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            normalized.contains("call") || normalized.contains("dial") -> {
                return openDeviceCallListScreen() to "Opened Phone Recents & Dialer"
            }
            normalized.contains("app") -> Intent(Settings.ACTION_APPLICATION_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            true to "Opened $target settings"
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true to "Opened Android Settings"
            }.getOrDefault(false to "Unable to open system settings")
        }
    }

    fun openDocumentUri(uriStr: String, mimeType: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriStr)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "DeviceCapManager"
        private const val PREFS_NAME = "autonomous_device_capabilities"
        private const val KEY_STORAGE_TREE_URI = "storage_tree_uri"
        private const val KEY_PICKED_MEDIA = "picked_media_labels"
        private const val KEY_CALL_HISTORY = "assistant_call_history"
    }
}
