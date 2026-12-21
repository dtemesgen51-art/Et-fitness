package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class RbacRole(
    val wireValue: String,
    val label: String,
    val canApprovePayments: Boolean,
    val canManageTeam: Boolean,
    val canExportData: Boolean,
    val canConfigureSync: Boolean,
    val canViewAuditLogs: Boolean
) {
    OWNER("owner", "Owner", true, true, true, true, true),
    ADMIN("admin", "Admin", true, false, true, true, true),
    COACH("coach", "Coach", false, false, true, false, false),
    ANALYST("analyst", "Analyst", false, false, true, false, true),
    VIEWER("viewer", "Viewer", false, false, false, false, false);

    companion object {
        fun fromWire(raw: String?): RbacRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OWNER
    }
}

data class TeamMember(
    val id: String,
    val name: String,
    val email: String,
    val role: RbacRole,
    val active: Boolean = true,
    val addedAtMillis: Long = System.currentTimeMillis()
)

enum class AuditCategory(val wireValue: String, val label: String) {
    SECURITY("security", "Security"),
    SYNC("sync", "Sync & Backup"),
    EXPORT("export", "Exports"),
    ADMIN("admin", "Admin & RBAC"),
    DATA("data", "Fitness Data"),
    WATCH("watch", "Smartwatch");

    companion object {
        fun fromWire(raw: String?): AuditCategory =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: SECURITY
    }
}

enum class AuditOutcome(val wireValue: String, val label: String) {
    SUCCESS("success", "OK"),
    WARNING("warning", "Warn"),
    ERROR("error", "Error");

    companion object {
        fun fromWire(raw: String?): AuditOutcome =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: SUCCESS
    }
}

data class AuditLogEntry(
    val id: String,
    val timestampMillis: Long,
    val actor: String,
    val role: RbacRole,
    val category: AuditCategory,
    val action: String,
    val details: String,
    val outcome: AuditOutcome = AuditOutcome.SUCCESS
)

/**
 * Persistent encrypted Audit Log & RBAC Team Collaboration manager.
 * All writes are stored in the AES-256-GCM encrypted vault.
 */
object AuditLogAndRbacManager {
    private const val KEY_AUDIT_LOGS = "enc_audit_logs_json"
    private const val KEY_TEAM_MEMBERS = "enc_team_members_json"
    private const val KEY_ACTIVE_ROLE = "enc_active_rbac_role"
    private const val MAX_LOG_ENTRIES = 300

    fun loadAuditLogs(context: Context): List<AuditLogEntry> {
        return try {
            val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_AUDIT_LOGS)
                ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AuditLogEntry(
                    id = o.optString("id", "log_$i"),
                    timestampMillis = o.optLong("ts", System.currentTimeMillis()),
                    actor = o.optString("actor", "Owner"),
                    role = RbacRole.fromWire(o.optString("role")),
                    category = AuditCategory.fromWire(o.optString("cat")),
                    action = o.optString("action", "Event"),
                    details = o.optString("details", ""),
                    outcome = AuditOutcome.fromWire(o.optString("outcome"))
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun appendLog(
        context: Context,
        currentLogs: List<AuditLogEntry>,
        actor: String,
        role: RbacRole,
        category: AuditCategory,
        action: String,
        details: String,
        outcome: AuditOutcome = AuditOutcome.SUCCESS
    ): List<AuditLogEntry> {
        val entry = AuditLogEntry(
            id = "aud_${System.currentTimeMillis()}_${(100..999).random()}",
            timestampMillis = System.currentTimeMillis(),
            actor = actor.ifBlank { "Owner" },
            role = role,
            category = category,
            action = action,
            details = details.take(240),
            outcome = outcome
        )
        val next = (listOf(entry) + currentLogs).take(MAX_LOG_ENTRIES)
        saveAuditLogs(context, next)
        return next
    }

    private fun saveAuditLogs(context: Context, logs: List<AuditLogEntry>) {
        try {
            val arr = JSONArray()
            logs.take(MAX_LOG_ENTRIES).forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("ts", e.timestampMillis)
                        put("actor", e.actor)
                        put("role", e.role.wireValue)
                        put("cat", e.category.wireValue)
                        put("action", e.action)
                        put("details", e.details)
                        put("outcome", e.outcome.wireValue)
                    }
                )
            }
            SecurityEncryptionHelper.saveEncryptedString(context, KEY_AUDIT_LOGS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    fun loadActiveRole(context: Context): RbacRole {
        val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_ACTIVE_ROLE)
        return RbacRole.fromWire(raw)
    }

    fun saveActiveRole(context: Context, role: RbacRole) {
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_ACTIVE_ROLE, role.wireValue)
    }

    fun loadTeamMembers(context: Context): List<TeamMember> {
        return try {
            val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_TEAM_MEMBERS)
                ?: return defaultTeam()
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TeamMember(
                    id = o.optString("id", "tm_$i"),
                    name = o.optString("name", "Member"),
                    email = o.optString("email", ""),
                    role = RbacRole.fromWire(o.optString("role")),
                    active = o.optBoolean("active", true),
                    addedAtMillis = o.optLong("addedMs", System.currentTimeMillis())
                )
            }
            if (list.isEmpty()) defaultTeam() else list
        } catch (_: Throwable) {
            defaultTeam()
        }
    }

    fun saveTeamMembers(context: Context, members: List<TeamMember>) {
        try {
            val arr = JSONArray()
            members.take(50).forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name)
                        put("email", m.email)
                        put("role", m.role.wireValue)
                        put("active", m.active)
                        put("addedMs", m.addedAtMillis)
                    }
                )
            }
            SecurityEncryptionHelper.saveEncryptedString(context, KEY_TEAM_MEMBERS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    private fun defaultTeam(): List<TeamMember> = listOf(
        TeamMember(
            id = "tm_owner",
            name = "Primary Owner",
            email = EthioFitnessRules.SUPER_ADMIN_EMAIL,
            role = RbacRole.OWNER,
            active = true
        )
    )
}
