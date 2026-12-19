package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EthioHaptics
import com.example.model.EffectiveSubscriptionInfo
import com.example.model.PlanTier
import com.example.model.SubscriptionStatus
import com.example.model.UserProfile

data class LocalPartnerPerk(
    val id: String,
    val name: String,
    val offerSummary: String,
    val details: String,
    val discountBadge: String,
    val promoCode: String,
    val location: String,
    val icon: ImageVector,
    val accentIsGold: Boolean
)

private val ethioLocalPartners = listOf(
    LocalPartnerPerk(
        id = "bole_fitness",
        name = "Bole Fitness Club",
        offerSummary = "15% off monthly gym passes",
        details = "Show your EthioFitness active membership badge or promo code at the front desk to unlock 15% off monthly strength, cardio & group classes.",
        discountBadge = "15% OFF",
        promoCode = "ETHIOFIT15",
        location = "Bole Medhanialem, Addis Ababa",
        icon = Icons.Rounded.FitnessCenter,
        accentIsGold = true
    ),
    LocalPartnerPerk(
        id = "addis_gear",
        name = "Addis Sports Gear",
        offerSummary = "10% off dumbbells & mats",
        details = "Save 10% on adjustable dumbbells, resistance bands, jump ropes, yoga mats, and lifting accessories for your home gym.",
        discountBadge = "10% OFF",
        promoCode = "ETHIOGEAR10",
        location = "Kazanchis & Delivery across Addis",
        icon = Icons.Rounded.ShoppingBag,
        accentIsGold = false
    ),
    LocalPartnerPerk(
        id = "green_teff",
        name = "Green Teff Kitchen",
        offerSummary = "Healthy meal prep delivery",
        details = "Balanced high-protein Ethiopian meal prep boxes made with 100% teff injera, lean tibs, and low-oil shiro delivered fresh to your door.",
        discountBadge = "12% OFF",
        promoCode = "GREENTEFF12",
        location = "Addis Ababa • Daily Delivery",
        icon = Icons.Rounded.Restaurant,
        accentIsGold = false
    )
)

/**
 * Polished profile hero banner displaying the signed-in user's real identity & membership tier.
 */
@Composable
fun ProfileHeroCard(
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
            "PREMIUM • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.ACTIVE && subscriptionInfo.planTier == PlanTier.ECONOMY ->
            "ECONOMY • ${subscriptionInfo.daysRemaining}d"
        subscriptionInfo.status == SubscriptionStatus.PENDING_VERIFICATION -> "PENDING"
        subscriptionInfo.status == SubscriptionStatus.EXPIRED -> "EXPIRED"
        else -> "FREE PLAN"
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
                        text = profile.fullName.ifBlank { "EthioFitness Member" },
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

/**
 * Local Partnerships & Member Discount perks card requested for EthioFitness.
 */
@Composable
fun LocalPartnershipsCard(
    subscriptionInfo: EffectiveSubscriptionInfo,
    onOpenUpgrade: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    var selectedPartner by remember { mutableStateOf<LocalPartnerPerk?>(null) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalOffer,
                    contentDescription = "Local Partnerships",
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(
                        text = "Local Partnerships",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Exclusive member discounts for EthioFitness Premium members.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ethioLocalPartners.forEach { partner ->
                val accent = if (partner.accentIsGold) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            EthioHaptics.tap(view)
                            selectedPartner = partner
                        }
                        .testTag("partner_card_${partner.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = partner.icon,
                                    contentDescription = partner.name,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = partner.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = partner.discountBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = partner.offerSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = "View discount details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    selectedPartner?.let { partner ->
        val isPremium = subscriptionInfo.isPaidActive && subscriptionInfo.planTier == PlanTier.PREMIUM
        AlertDialog(
            onDismissRequest = { selectedPartner = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = partner.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(partner.name, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${partner.discountBadge} • ${partner.offerSummary}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = partner.details,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = partner.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isPremium) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Member Perk Code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(partner.promoCode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.secondary)
                                }
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(partner.promoCode))
                                        Toast.makeText(context, "Copied ${partner.promoCode}", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Activate Premium to unlock your partner discount code.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            },
            confirmButton = {
                if (isPremium) {
                    Button(onClick = { selectedPartner = null }) {
                        Text("Done")
                    }
                } else {
                    Button(
                        onClick = {
                            selectedPartner = null
                            onOpenUpgrade()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color(0xFF1F1300)
                        )
                    ) {
                        Text("Upgrade to Premium", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPartner = null }) {
                    Text("Close")
                }
            }
        )
    }
}
