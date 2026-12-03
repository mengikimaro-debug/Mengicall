package com.example.core

import android.util.Base64
import com.example.data.BlockedNumberItem
import com.example.data.ContactItem
import com.example.data.MengiPreferences
import com.example.data.PrivateMessageItem
import com.example.data.SimSelectionMode
import com.example.data.TopUpShortcutItem
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class VaultBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val contacts: List<ContactItem>,
    val blockedNumbers: List<BlockedNumberItem>,
    val privateMessages: List<PrivateMessageItem>,
    val topUpShortcuts: List<TopUpShortcutItem>,
    val preferences: MengiPreferences
)

data class BackupRestoreSummary(
    val contactsRestored: Int,
    val blockedRestored: Int,
    val messagesRestored: Int,
    val shortcutsRestored: Int
)

/**
 * Portable backup serializer for MengiCall Cloud, Local File (.mengibak), Share, and Recovery Code backups
 * without requiring any PIN code or password.
 */
object BackupCryptoEngine {

    const val BACKUP_PREFIX = "MENGICALL_BK2:"

    fun encodeBackup(payload: VaultBackupPayload): String {
        val jsonText = serializePayload(payload).toString()
        val encoded = Base64.encodeToString(jsonText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        return BACKUP_PREFIX + encoded
    }

    fun decodeBackup(encodedBundle: String): VaultBackupPayload {
        val cleaned = encodedBundle.trim()
        val jsonText = when {
            cleaned.startsWith(BACKUP_PREFIX) -> {
                val raw = Base64.decode(cleaned.removePrefix(BACKUP_PREFIX), Base64.NO_WRAP)
                String(raw, StandardCharsets.UTF_8)
            }
            cleaned.startsWith("{") -> cleaned
            else -> throw IllegalArgumentException("Invalid MengiCall backup format")
        }
        val json = JSONObject(jsonText)
        return deserializePayload(json)
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun serializePayload(payload: VaultBackupPayload): JSONObject {
        val root = JSONObject()
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAt", payload.exportedAt)

        val contactsArr = JSONArray()
        payload.contacts.forEach { c ->
            val obj = JSONObject()
            obj.put("name", c.name)
            obj.put("phoneNumber", c.phoneNumber)
            val extras = JSONArray()
            c.extraPhoneNumbers.forEach { extras.put(it) }
            obj.put("extraPhoneNumbers", extras)
            obj.put("note", c.note)
            obj.put("isFavorite", c.isFavorite)
            obj.put("isEmergency", c.isEmergency)
            contactsArr.put(obj)
        }
        root.put("contacts", contactsArr)

        val blockedArr = JSONArray()
        payload.blockedNumbers.forEach { b ->
            val obj = JSONObject()
            obj.put("phoneNumber", b.phoneNumber)
            obj.put("reason", b.reason)
            obj.put("blockedAt", b.blockedAt)
            if (b.expiresAt != null) obj.put("expiresAt", b.expiresAt)
            obj.put("isAutoBlock", b.isAutoBlock)
            blockedArr.put(obj)
        }
        root.put("blockedNumbers", blockedArr)

        val msgArr = JSONArray()
        payload.privateMessages.forEach { m ->
            val obj = JSONObject()
            obj.put("phoneNumber", m.phoneNumber)
            obj.put("contactName", m.contactName)
            obj.put("body", m.body)
            obj.put("isOutgoing", m.isOutgoing)
            obj.put("timestamp", m.timestamp)
            msgArr.put(obj)
        }
        root.put("privateMessages", msgArr)

        val shortcutsArr = JSONArray()
        payload.topUpShortcuts.forEach { s ->
            val obj = JSONObject()
            obj.put("label", s.label)
            obj.put("code", s.code)
            shortcutsArr.put(obj)
        }
        root.put("topUpShortcuts", shortcutsArr)

        val prefsObj = JSONObject()
        prefsObj.put("isDarkMode", payload.preferences.isDarkMode)
        prefsObj.put("themeMode", payload.preferences.themeMode.name)
        prefsObj.put("useDynamicSystemColors", payload.preferences.useDynamicSystemColors)
        prefsObj.put("autoBlockUnknown", payload.preferences.autoBlockUnknown)
        prefsObj.put("autoBlockFiveCallsEnabled", payload.preferences.autoBlockFiveCallsEnabled)
        prefsObj.put("vibrationEnabled", payload.preferences.vibrationEnabled)
        prefsObj.put("popupStaysPopup", payload.preferences.popupStaysPopup)
        prefsObj.put("highQualityRecording", payload.preferences.highQualityRecording)
        prefsObj.put("screenShieldEnabled", payload.preferences.screenShieldEnabled)
        prefsObj.put("instantIncomingScreenEnabled", payload.preferences.instantIncomingScreenEnabled)
        prefsObj.put("simSelectionMode", payload.preferences.simSelectionMode.name)
        prefsObj.put("hideSavedCallerNumberInCalls", payload.preferences.hideSavedCallerNumberInCalls)
        prefsObj.put("autoCallerIdLookupEnabled", payload.preferences.autoCallerIdLookupEnabled)
        root.put("preferences", prefsObj)

        return root
    }

    private fun deserializePayload(root: JSONObject): VaultBackupPayload {
        val contacts = mutableListOf<ContactItem>()
        val contactsArr = root.optJSONArray("contacts") ?: JSONArray()
        for (i in 0 until contactsArr.length()) {
            val obj = contactsArr.optJSONObject(i) ?: continue
            val extrasArr = obj.optJSONArray("extraPhoneNumbers") ?: JSONArray()
            val extras = mutableListOf<String>()
            for (j in 0 until extrasArr.length()) {
                val e = extrasArr.optString(j).trim()
                if (e.isNotBlank()) extras.add(e)
            }
            contacts.add(
                ContactItem(
                    id = 0L,
                    name = obj.optString("name"),
                    phoneNumber = obj.optString("phoneNumber"),
                    extraPhoneNumbers = extras,
                    note = obj.optString("note"),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    isEmergency = obj.optBoolean("isEmergency", false)
                )
            )
        }

        val blocked = mutableListOf<BlockedNumberItem>()
        val blockedArr = root.optJSONArray("blockedNumbers") ?: JSONArray()
        for (i in 0 until blockedArr.length()) {
            val obj = blockedArr.optJSONObject(i) ?: continue
            val phone = obj.optString("phoneNumber")
            if (phone.isBlank()) continue
            val exp = if (obj.has("expiresAt") && !obj.isNull("expiresAt")) obj.optLong("expiresAt") else null
            blocked.add(
                BlockedNumberItem(
                    phoneHash = CryptoManager.hashPhoneNumber(phone),
                    phoneNumber = phone,
                    reason = obj.optString("reason", "Restored block"),
                    blockedAt = obj.optLong("blockedAt", System.currentTimeMillis()),
                    expiresAt = exp,
                    isAutoBlock = obj.optBoolean("isAutoBlock", false)
                )
            )
        }

        val messages = mutableListOf<PrivateMessageItem>()
        val msgArr = root.optJSONArray("privateMessages") ?: JSONArray()
        for (i in 0 until msgArr.length()) {
            val obj = msgArr.optJSONObject(i) ?: continue
            messages.add(
                PrivateMessageItem(
                    id = 0L,
                    phoneNumber = obj.optString("phoneNumber"),
                    contactName = obj.optString("contactName"),
                    body = obj.optString("body"),
                    isOutgoing = obj.optBoolean("isOutgoing", true),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            )
        }

        val shortcuts = mutableListOf<TopUpShortcutItem>()
        val shortcutsArr = root.optJSONArray("topUpShortcuts") ?: JSONArray()
        for (i in 0 until shortcutsArr.length()) {
            val obj = shortcutsArr.optJSONObject(i) ?: continue
            shortcuts.add(
                TopUpShortcutItem(
                    id = 0L,
                    label = obj.optString("label"),
                    code = obj.optString("code"),
                    createdAt = System.currentTimeMillis()
                )
            )
        }

        val prefsObj = root.optJSONObject("preferences")
        val simMode = runCatching {
            SimSelectionMode.valueOf(prefsObj?.optString("simSelectionMode", SimSelectionMode.ASK_EVERY_TIME.name) ?: SimSelectionMode.ASK_EVERY_TIME.name)
        }.getOrDefault(SimSelectionMode.ASK_EVERY_TIME)

        val themeMode = runCatching {
            com.example.data.AppThemeMode.valueOf(
                prefsObj?.optString("themeMode", com.example.data.AppThemeMode.SYSTEM.name)
                    ?: com.example.data.AppThemeMode.SYSTEM.name
            )
        }.getOrDefault(com.example.data.AppThemeMode.SYSTEM)

        val prefs = MengiPreferences(
            isDarkMode = prefsObj?.optBoolean("isDarkMode", true) ?: true,
            themeMode = themeMode,
            useDynamicSystemColors = prefsObj?.optBoolean("useDynamicSystemColors", true) ?: true,
            autoBlockUnknown = prefsObj?.optBoolean("autoBlockUnknown", true) ?: true,
            autoBlockFiveCallsEnabled = prefsObj?.optBoolean("autoBlockFiveCallsEnabled", true) ?: true,
            vibrationEnabled = prefsObj?.optBoolean("vibrationEnabled", true) ?: true,
            popupStaysPopup = prefsObj?.optBoolean("popupStaysPopup", true) ?: true,
            highQualityRecording = prefsObj?.optBoolean("highQualityRecording", true) ?: true,
            screenShieldEnabled = prefsObj?.optBoolean("screenShieldEnabled", false) ?: false,
            instantIncomingScreenEnabled = prefsObj?.optBoolean("instantIncomingScreenEnabled", true) ?: true,
            simSelectionMode = simMode,
            hideSavedCallerNumberInCalls = prefsObj?.optBoolean("hideSavedCallerNumberInCalls", false) ?: false,
            autoCallerIdLookupEnabled = prefsObj?.optBoolean("autoCallerIdLookupEnabled", true) ?: true
        )

        return VaultBackupPayload(
            schemaVersion = root.optInt("schemaVersion", 1),
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            contacts = contacts,
            blockedNumbers = blocked,
            privateMessages = messages,
            topUpShortcuts = shortcuts,
            preferences = prefs
        )
    }
}
