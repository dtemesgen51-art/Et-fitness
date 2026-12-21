package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AuditCategory
import com.example.core.AuditLogEntry
import com.example.core.AuditOutcome
import com.example.core.RbacRole
import com.example.core.SyncConfig
import com.example.core.SystemHealthSnapshot
import com.example.core.TeamMember
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminSystemHealthPanel(
    health: SystemHealthSnapshot,
    syncConfig: SyncConfig,
    onRefreshHealth: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenSecurityCenter: () -> Unit
) {
    val ramRatio = if (health.ramMaxMb > 0L) (health.ramUsedMb.toFloat() / health.ramMaxMb.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Real-Time Health & Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onRefreshHealth, modifier = Modifier.testTag("admin_refresh_health_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh health telemetry")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HealthMetricMiniCard("Network", health.transportLabel, if (health.isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                HealthMetricMiniCard("Vault", if (health.vaultEncryptionActive) "AES-256" else "Fallback", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                HealthMetricMiniCard("Records", "${health.recordCount}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                HealthMetricMiniCard("Storage", "${health.localStorageKb} KB", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("JVM Heap Memory", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${health.ramUsedMb} / ${health.ramMaxMb} MB", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { ramRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                )
            }

            // Real-time Sync Latency Bar Chart
            Text(
                text = "Sync Status: ${syncConfig.lastStatus.label}  •  OK: ${syncConfig.totalSyncSuccessCount}  •  Err: ${syncConfig.totalSyncErrorCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (syncConfig.history.isNotEmpty()) {
                val okColor = MaterialTheme.colorScheme.primary
                val errColor = MaterialTheme.colorScheme.error
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    val pts = syncConfig.history.takeLast(12)
                    val maxLat = (pts.maxOfOrNull { it.latencyMs } ?: 500L).coerceAtLeast(100L)
                    val slotW = size.width / pts.size.coerceAtLeast(1)
                    pts.forEachIndexed { idx, p ->
                        val h = ((p.latencyMs.toFloat() / maxLat.toFloat()) * size.height).coerceAtLeast(6.dp.toPx())
                        drawRoundRect(
                            color = if (p.success) okColor else errColor,
                            topLeft = Offset(idx * slotW + 4f, size.height - h),
                            size = Size((slotW - 8f).coerceAtLeast(4f), h),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Now", maxLines = 1)
                }
                Button(
                    onClick = onOpenSecurityCenter,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Vault & Export", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HealthMetricMiniCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = valueColor, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminRbacTeamPanel(
    activeRole: RbacRole,
    teamMembers: List<TeamMember>,
    onSelectActiveRole: (RbacRole) -> Unit,
    onAddMember: (name: String, email: String, role: RbacRole) -> Unit,
    onUpdateRole: (memberId: String, newRole: RbacRole) -> Unit,
    onRemoveMember: (memberId: String) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var roleChoice by remember { mutableStateOf(RbacRole.COACH) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("RBAC Role-Based Access Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Active Role Preview: ${activeRole.label}  •  Approve: ${if (activeRole.canApprovePayments) "Yes" else "No"}  •  Export: ${if (activeRole.canExportData) "Yes" else "No"}  •  Audit: ${if (activeRole.canViewAuditLogs) "Yes" else "No"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RbacRole.entries.forEach { role ->
                    FilterChip(
                        selected = activeRole == role,
                        onClick = { onSelectActiveRole(role) },
                        label = { Text(role.label) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            if (activeRole.canManageTeam) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Team Member Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Member Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RbacRole.entries.filter { it != RbacRole.OWNER }.forEach { r ->
                        FilterChip(
                            selected = roleChoice == r,
                            onClick = { roleChoice = r },
                            label = { Text(r.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        onAddMember(nameInput, emailInput, roleChoice)
                        nameInput = ""
                        emailInput = ""
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Team Member")
                }
            }

            teamMembers.forEach { m ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.name, fontWeight = FontWeight.Bold)
                            Text("${m.email} • ${m.role.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (activeRole.canManageTeam && m.role != RbacRole.OWNER) {
                            IconButton(onClick = {
                                val nextRole = when (m.role) {
                                    RbacRole.ADMIN -> RbacRole.COACH
                                    RbacRole.COACH -> RbacRole.ANALYST
                                    RbacRole.ANALYST -> RbacRole.VIEWER
                                    else -> RbacRole.ADMIN
                                }
                                onUpdateRole(m.id, nextRole)
                            }) {
                                Icon(Icons.Rounded.Security, contentDescription = "Cycle role")
                            }
                            IconButton(onClick = { onRemoveMember(m.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAuditLogPanel(
    logs: List<AuditLogEntry>,
    searchQuery: String,
    canView: Boolean,
    onExportAuditCsv: () -> Unit
) {
    var categoryFilter by remember { mutableStateOf<AuditCategory?>(null) }
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Security & Activity Audit Logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (canView) {
                    OutlinedButton(onClick = onExportAuditCsv, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                }
            }

            if (!canView) {
                Text(
                    "Your active RBAC role does not have permission to view audit logs. Switch to Owner, Admin, or Analyst.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text("All") },
                        modifier = Modifier.height(48.dp)
                    )
                    AuditCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                val q = searchQuery.trim().lowercase()
                val filtered = logs.filter { entry ->
                    (categoryFilter == null || entry.category == categoryFilter) &&
                        (q.isEmpty() ||
                            entry.action.lowercase().contains(q) ||
                            entry.details.lowercase().contains(q) ||
                            entry.actor.lowercase().contains(q))
                }

                if (filtered.isEmpty()) {
                    Text(
                        "No audit entries match the current filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filtered.take(30).forEach { entry ->
                        val outcomeColor = when (entry.outcome) {
                            AuditOutcome.SUCCESS -> MaterialTheme.colorScheme.primary
                            AuditOutcome.WARNING -> MaterialTheme.colorScheme.secondary
                            AuditOutcome.ERROR -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${entry.action} • ${entry.category.label}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text(fmt.format(Date(entry.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = outcomeColor)
                                }
                                Text("${entry.actor} (${entry.role.label}) — ${entry.details}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
