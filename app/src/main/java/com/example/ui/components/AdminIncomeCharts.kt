package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.LocalizedStrings
import com.example.model.BillingCycle
import com.example.model.PlanTier
import com.example.model.Sponsorship
import com.example.model.VerificationRequest
import java.text.NumberFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthlyRevenueBucket(
    val monthIndex: Int, // 0..11
    val label: String,
    val subscriptionsEtb: Int,
    val sponsorsEtb: Int
) {
    val totalEtb: Int get() = subscriptionsEtb + sponsorsEtb
}

data class AdminRevenueSummary(
    val currentMonthEtb: Int,
    val annualTotalEtb: Int,
    val subscriptionsTotalEtb: Int,
    val sponsorsTotalEtb: Int,
    val currentYear: Int,
    val monthlyBuckets: List<MonthlyRevenueBucket>
)

private val MONTH_LABELS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

fun computeAdminRevenueSummary(
    requests: List<VerificationRequest>,
    sponsorships: List<Sponsorship>
): AdminRevenueSummary {
    val nowCal = Calendar.getInstance()
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    val subByMonth = IntArray(12)
    val sponsorByMonth = IntArray(12)

    val scratchCal = Calendar.getInstance()

    requests.filter { it.status == "approved" }.forEach { req ->
        val ts = req.updatedAt ?: req.createdAt
        val tier = PlanTier.fromRaw(req.requestedPlanTier).let {
            if (it == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
        }
        val cycle = BillingCycle.fromRaw(req.requestedBillingCycle)
        val amount = (req.amountEtb ?: EthioFitnessRules.priceEtbFor(tier, cycle)).coerceAtLeast(0)
        if (ts != null) {
            scratchCal.time = Date(ts.seconds * 1000L)
            if (scratchCal.get(Calendar.YEAR) == currentYear) {
                val m = scratchCal.get(Calendar.MONTH).coerceIn(0, 11)
                subByMonth[m] += amount
            }
        } else {
            subByMonth[currentMonth] += amount
        }
    }

    sponsorships.filter { it.status == "approved" }.forEach { sp ->
        val ts = sp.updatedAt ?: sp.createdAt
        val amount = sp.amountEtb.coerceAtLeast(0)
        if (ts != null) {
            scratchCal.time = Date(ts.seconds * 1000L)
            if (scratchCal.get(Calendar.YEAR) == currentYear) {
                val m = scratchCal.get(Calendar.MONTH).coerceIn(0, 11)
                sponsorByMonth[m] += amount
            }
        } else {
            sponsorByMonth[currentMonth] += amount
        }
    }

    val buckets = (0..11).map { idx ->
        MonthlyRevenueBucket(
            monthIndex = idx,
            label = MONTH_LABELS[idx],
            subscriptionsEtb = subByMonth[idx],
            sponsorsEtb = sponsorByMonth[idx]
        )
    }

    val subsTotal = subByMonth.sum()
    val sponsorsTotal = sponsorByMonth.sum()
    return AdminRevenueSummary(
        currentMonthEtb = subByMonth[currentMonth] + sponsorByMonth[currentMonth],
        annualTotalEtb = subsTotal + sponsorsTotal,
        subscriptionsTotalEtb = subsTotal,
        sponsorsTotalEtb = sponsorsTotal,
        currentYear = currentYear,
        monthlyBuckets = buckets
    )
}

private fun formatCompactEtb(amount: Int): String {
    val nf = NumberFormat.getIntegerInstance(Locale.US)
    return "${nf.format(amount)} ETB"
}

/**
 * Super-Admin Monthly & Annual Income Tracking KPIs and 12-Month Stacked Bar Chart.
 * Strictly computed from real Firestore-approved subscription payments & paid sponsorships.
 */
@Composable
fun AdminIncomeAnalyticsSection(
    strings: LocalizedStrings,
    requests: List<VerificationRequest>,
    sponsorships: List<Sponsorship>
) {
    val summary = remember(requests, sponsorships) {
        computeAdminRevenueSummary(requests, sponsorships)
    }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val maxBucket = remember(summary) {
        maxOf(summary.monthlyBuckets.maxOfOrNull { it.totalEtb } ?: 0, 1500).toFloat()
    }
    val currentMonthIndex = remember { Calendar.getInstance().get(Calendar.MONTH) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = strings.adminIncomeTitle,
                            tint = primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.adminIncomeTitle} (${summary.currentYear})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.adminIncomeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor
                    )
                }
            }

            // 2x2 Income KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IncomeMetricTile(
                    label = strings.adminMonthlyIncome,
                    value = formatCompactEtb(summary.currentMonthEtb),
                    icon = Icons.Rounded.CalendarMonth,
                    accent = primary,
                    modifier = Modifier.weight(1f)
                )
                IncomeMetricTile(
                    label = strings.adminAnnualIncome,
                    value = formatCompactEtb(summary.annualTotalEtb),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accent = secondary,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IncomeMetricTile(
                    label = strings.adminSubsRevenue,
                    value = formatCompactEtb(summary.subscriptionsTotalEtb),
                    icon = Icons.Rounded.WorkspacePremium,
                    accent = primary,
                    modifier = Modifier.weight(1f)
                )
                IncomeMetricTile(
                    label = strings.adminSponsorsRevenue,
                    value = formatCompactEtb(summary.sponsorsTotalEtb),
                    icon = Icons.Rounded.Campaign,
                    accent = secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            // 12-Month Stacked Bar Chart
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.adminChart12Months,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IncomeLegendDot(color = primary, label = strings.adminSubsRevenue)
                        IncomeLegendDot(color = secondary, label = strings.adminSponsorsRevenue)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val count = summary.monthlyBuckets.size
                        val slotW = size.width / count
                        val barW = (slotW * 0.56f).coerceAtMost(26.dp.toPx())
                        val topPad = 10.dp.toPx()
                        val bottomPad = 4.dp.toPx()
                        val chartH = size.height - topPad - bottomPad

                        summary.monthlyBuckets.forEachIndexed { idx, bucket ->
                            val left = idx * slotW + (slotW - barW) / 2f
                            val isCurrent = idx == currentMonthIndex

                            // Subtle track bar
                            drawRoundRect(
                                color = trackColor.copy(alpha = if (isCurrent) 0.75f else 0.35f),
                                topLeft = Offset(left, topPad),
                                size = Size(barW, chartH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )

                            val subFrac = (bucket.subscriptionsEtb.toFloat() / maxBucket).coerceIn(0f, 1f)
                            val spFrac = (bucket.sponsorsEtb.toFloat() / maxBucket).coerceIn(0f, 1f)
                            val subH = if (bucket.subscriptionsEtb > 0) (chartH * subFrac).coerceAtLeast(6.dp.toPx()) else 0f
                            val spH = if (bucket.sponsorsEtb > 0) (chartH * spFrac).coerceAtLeast(6.dp.toPx()) else 0f

                            var curBottom = topPad + chartH
                            if (subH > 0f) {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(primary, primary.copy(alpha = 0.65f))),
                                    topLeft = Offset(left, (curBottom - subH).coerceAtLeast(topPad)),
                                    size = Size(barW, subH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                                curBottom -= subH
                            }
                            if (spH > 0f) {
                                val top = (curBottom - spH).coerceAtLeast(topPad)
                                val actualH = (curBottom - top).coerceAtLeast(4.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(secondary, secondary.copy(alpha = 0.7f))),
                                    topLeft = Offset(left, top),
                                    size = Size(barW, actualH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    summary.monthlyBuckets.forEachIndexed { idx, bucket ->
                        Text(
                            text = bucket.label.take(1),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == currentMonthIndex) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (idx == currentMonthIndex) primary else labelColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IncomeLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
