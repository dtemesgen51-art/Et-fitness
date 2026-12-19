package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EthioStrings
import com.example.core.LocalizedStrings
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile

/**
 * Polished profile hero banner displaying the signed-in user's real identity & localized membership tier.
 * Free hardcoded mock partnerships have been removed in favor of real paid Firestore sponsorships
 * (see PaidSponsorshipComponents.kt).
 */
@Composable
fun ProfileHeroCard(
    strings: LocalizedStrings,
    profile: UserProfile,
    subscriptionInfo: EffectiveSubscriptionInfo
) {
    val initials = remember(profile.fullName) {
        profile.fullName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "EF" }
    }
    val tierAccent = when {
        subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM -> MaterialTheme.colorScheme.secondary
        subscriptionInfo.isPaidActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tierLabel = when {
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.PREMIUM ->
            "${EthioStrings.planTierLabel(PlanTier.PREMIUM, strings)} • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            "${EthioStrings.planTierLabel(PlanTier.ECONOMY, strings)} • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> strings.badgePending
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> strings.badgeExpired
        else -> strings.freeTierTitle
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF07140E)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = profile.fullName.ifBlank { strings.appName },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val contactLine = listOf(
                        profile.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                        profile.phoneNumber.takeIf { it.isNotBlank() }
                    ).filterNotNull().joinToString(" • ").ifBlank { profile.email }
                    Text(
                        text = contactLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tierAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tierAccent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = tierAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = tierLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = tierAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
