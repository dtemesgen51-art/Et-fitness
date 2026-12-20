package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EthioFitnessRules
import com.example.core.EthioHaptics
import com.example.core.LocalizedStrings
import com.example.model.Sponsorship
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class SponsorReceiptPayload(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val previewBase64: String?,
    val previewBitmap: Bitmap?
)

private fun openSponsorWebsiteSafely(context: Context, rawUrl: String): Boolean {
    val safeUrl = EthioFitnessRules.normalizeHttpsWebsiteUrl(rawUrl) ?: return false
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun decodeSponsorReceipt(context: Context, uri: Uri): SponsorReceiptPayload? {
    return try {
        val resolver = context.contentResolver
        var fileName = "sponsor_receipt.jpg"
        var sizeBytes = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        var sampleSize = 1
        val maxDim = 480
        while ((boundsOpts.outWidth / sampleSize) > maxDim * 2 || (boundsOpts.outHeight / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }
        val sampled = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            )
        } ?: return null

        val largest = max(sampled.width, sampled.height)
        val scaled = if (largest > maxDim) {
            val ratio = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                sampled,
                (sampled.width * ratio).toInt().coerceAtLeast(1),
                (sampled.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            sampled
        }
        var quality = 70
        var encoded: String? = null
        while (quality >= 30) {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val candidate = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (candidate.length <= 320_000 || quality == 30) {
                encoded = candidate.take(320_000)
                break
            }
            quality -= 15
        }
        SponsorReceiptPayload(
            fileName = fileName,
            mimeType = mime,
            sizeBytes = if (sizeBytes > 0L) sizeBytes else (encoded?.length?.toLong() ?: 0L),
            previewBase64 = encoded,
            previewBitmap = scaled
        )
    } catch (_: Exception) {
        null
    }
}

private fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

/**
 * Compact horizontal Home strip displaying ONLY verified/approved paid sponsors (1,500 ETB/mo).
 * Clicking a sponsor with a valid HTTPS website opens that website directly.
 */
@Composable
fun HomeSponsoredStrip(
    strings: LocalizedStrings,
    sponsors: List<Sponsorship>,
    onOpenAdvertiseModal: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var detailSponsor by remember { mutableStateOf<Sponsorship?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = strings.sponsorsHomeTitle,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.sponsorsHomeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = {
                    EthioHaptics.tap(view)
                    onOpenAdvertiseModal()
                },
                modifier = Modifier.testTag("home_advertise_sponsor_cta")
            ) {
                Text(
                    text = strings.sponsorAdvertiseCta,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        if (sponsors.isEmpty()) {
            Surface(
                onClick = {
                    EthioHaptics.tap(view)
                    onOpenAdvertiseModal()
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = strings.sponsorEmptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sponsors, key = { it.id.ifBlank { it.businessName } }) { sponsor ->
                    val hasWebsite = EthioFitnessRules.normalizeHttpsWebsiteUrl(sponsor.websiteUrl) != null
                    Surface(
                        onClick = {
                            EthioHaptics.tap(view)
                            if (hasWebsite) {
                                openSponsorWebsiteSafely(context, sponsor.websiteUrl)
                            } else {
                                detailSponsor = sponsor
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .width(230.dp)
                            .testTag("home_sponsor_${sponsor.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = strings.sponsorBadgeAd,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (hasWebsite) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = strings.sponsorVisitWebsiteBtn,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = sponsor.businessName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sponsor.headline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (sponsor.address.isNotBlank()) {
                                Text(
                                    text = sponsor.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailSponsor?.let { sp ->
        SponsorDetailsDialog(
            strings = strings,
            sponsor = sp,
            onDismiss = { detailSponsor = null }
        )
    }
}

/**
 * Full Paid Sponsors & Ads marketplace section for Profile (replaces hardcoded free mock partners).
 */
@Composable
fun PaidSponsorsMarketplaceSection(
    strings: LocalizedStrings,
    sponsors: List<Sponsorship>,
    onOpenAdvertiseModal: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var detailSponsor by remember { mutableStateOf<Sponsorship?>(null) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = strings.sponsorsSectionTitle,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.sponsorsSectionTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.sponsorsSectionSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (sponsors.isEmpty()) {
                Text(
                    text = strings.sponsorEmptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                sponsors.forEach { sponsor ->
                    val hasWebsite = EthioFitnessRules.normalizeHttpsWebsiteUrl(sponsor.websiteUrl) != null
                    Surface(
                        onClick = {
                            EthioHaptics.tap(view)
                            if (hasWebsite) {
                                openSponsorWebsiteSafely(context, sponsor.websiteUrl)
                            } else {
                                detailSponsor = sponsor
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_sponsor_card_${sponsor.id}")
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
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Campaign,
                                        contentDescription = sponsor.businessName,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = sponsor.businessName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = strings.sponsorBadgeAd,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = sponsor.headline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (sponsor.address.isNotBlank()) {
                                    Text(
                                        text = sponsor.address,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (hasWebsite) Icons.AutoMirrored.Rounded.OpenInNew else Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                contentDescription = if (hasWebsite) strings.sponsorVisitWebsiteBtn else strings.sponsorDetailsTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    EthioHaptics.tap(view)
                    onOpenAdvertiseModal()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = Color(0xFF1F1300)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_sponsor_submission_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.sponsorAdvertiseCta, fontWeight = FontWeight.Bold)
            }
        }
    }

    detailSponsor?.let { sp ->
        SponsorDetailsDialog(
            strings = strings,
            sponsor = sp,
            onDismiss = { detailSponsor = null }
        )
    }
}

@Composable
private fun SponsorDetailsDialog(
    strings: LocalizedStrings,
    sponsor: Sponsorship,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val safeWebsite = EthioFitnessRules.normalizeHttpsWebsiteUrl(sponsor.websiteUrl)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(sponsor.businessName, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = sponsor.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                if (sponsor.description.isNotBlank()) {
                    Text(sponsor.description, style = MaterialTheme.typography.bodyMedium)
                }
                if (sponsor.address.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(sponsor.address, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (sponsor.contactPhone.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(sponsor.contactPhone, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (safeWebsite != null) {
                Button(onClick = {
                    openSponsorWebsiteSafely(context, safeWebsite)
                    onDismiss()
                }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.sponsorVisitWebsiteBtn)
                }
            } else {
                Button(onClick = onDismiss) {
                    Text(strings.doneBtn)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

/**
 * Paid Sponsorship Submission Modal (1,500 ETB/mo via Telebirr + receipt upload).
 */
@Composable
fun SponsorSubmissionModal(
    strings: LocalizedStrings,
    isSubmitting: Boolean,
    onSubmit: (
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        receiptFileName: String?,
        receiptMimeType: String?,
        receiptSizeBytes: Long?,
        receiptPreviewBase64: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var businessName by remember { mutableStateOf("") }
    var headline by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var websiteUrl by remember { mutableStateOf("") }
    var receipt by remember { mutableStateOf<SponsorReceiptPayload?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submittedSuccess by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val loaded = decodeSponsorReceipt(context, uri)
            if (loaded != null) {
                receipt = loaded
                errorMsg = null
            } else {
                errorMsg = strings.receiptTooLargeError
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.sponsorModalTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = strings.sponsorPriceBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, enabled = !isSubmitting) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                if (submittedSuccess) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = strings.sponsorPendingNote,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = {
                                    try {
                                        val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse(EthioFitnessRules.TELEGRAM_VERIFY_URL))
                                        context.startActivity(tgIntent)
                                    } catch (_: Exception) {
                                    }
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(strings.continueToTelegram, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Text(
                        text = strings.sponsorModalSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Telebirr payment info box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(strings.telebirrPhoneLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${EthioFitnessRules.TELEBIRR_PHONE_NUMBER} (${EthioFitnessRules.TELEBIRR_ACCOUNT_NAME})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                if (cb != null) {
                                    cb.setPrimaryClip(ClipData.newPlainText("Telebirr", EthioFitnessRules.TELEBIRR_PHONE_NUMBER))
                                    Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyNumber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.copyNumber)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text(strings.sponsorBusinessNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sponsor_business_name_input")
                    )
                    OutlinedTextField(
                        value = headline,
                        onValueChange = { headline = it },
                        label = { Text(strings.sponsorHeadlineLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sponsor_headline_input")
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(strings.sponsorDescLabel) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(strings.sponsorAddressLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text(strings.sponsorPhoneLabel) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = websiteUrl,
                        onValueChange = { websiteUrl = it },
                        label = { Text(strings.sponsorWebsiteLabel) },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Receipt Screenshot Upload
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("sponsor_upload_receipt_button")
                    ) {
                        Icon(
                            imageVector = if (receipt != null) Icons.Rounded.CheckCircle else Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = if (receipt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (receipt != null) {
                                "${strings.receiptSelectedLabel}: ${receipt?.fileName.orEmpty()}"
                            } else {
                                strings.uploadReceiptTitle
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    receipt?.previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = strings.receiptSelectedLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        )
                    }

                    errorMsg?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    if (receipt == null && errorMsg == null) {
                        Text(
                            text = "Required: upload your Telebirr payment screenshot (1,500 ETB/mo) to submit for Admin verification.",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            val cleanWeb = websiteUrl.trim()
                            val normalizedWeb = if (cleanWeb.isEmpty()) "" else EthioFitnessRules.normalizeHttpsWebsiteUrl(cleanWeb)
                            when {
                                businessName.trim().length < 2 -> errorMsg = "Enter a business name."
                                headline.trim().length < 2 -> errorMsg = "Enter an offer or headline."
                                cleanWeb.isNotEmpty() && normalizedWeb == null -> errorMsg = strings.sponsorUrlInvalidError
                                receipt == null -> errorMsg = strings.uploadReceiptTitle
                                else -> {
                                    errorMsg = null
                                    onSubmit(
                                        businessName.trim(),
                                        headline.trim(),
                                        description.trim(),
                                        address.trim(),
                                        contactPhone.trim(),
                                        normalizedWeb.orEmpty(),
                                        receipt?.fileName,
                                        receipt?.mimeType,
                                        receipt?.sizeBytes,
                                        receipt?.previewBase64
                                    ) {
                                        submittedSuccess = true
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting && receipt != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color(0xFF1F1300)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sponsor_submit_request_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(strings.sponsorSubmitBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Admin Sponsorship management card (inspect receipt, approve, reject, delete, open website).
 */
@Composable
fun AdminSponsorshipCard(
    strings: LocalizedStrings,
    sponsor: Sponsorship,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val receiptBmp = remember(sponsor.receiptPreviewBase64) { decodeBase64Bitmap(sponsor.receiptPreviewBase64) }
    val statusColor = when (sponsor.status) {
        "approved" -> MaterialTheme.colorScheme.primary
        "rejected" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }
    val statusLabel = when (sponsor.status) {
        "approved" -> strings.adminStatusApproved
        "rejected" -> strings.adminStatusRejected
        else -> strings.adminStatusPending
    }
    val safeUrl = EthioFitnessRules.normalizeHttpsWebsiteUrl(sponsor.websiteUrl)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sponsor.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(sponsor.headline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$statusLabel • ${sponsor.amountEtb} ETB",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (sponsor.description.isNotBlank()) {
                Text(sponsor.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val metaParts = listOfNotNull(
                sponsor.address.takeIf { it.isNotBlank() },
                sponsor.contactPhone.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (metaParts.isNotBlank()) {
                Text(metaParts, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (safeUrl != null) {
                Text(
                    text = safeUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { openSponsorWebsiteSafely(context, safeUrl) }
                )
            }
            receiptBmp?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = sponsor.businessName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (sponsor.status != "approved") {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(strings.adminApproveBtn, maxLines = 1)
                    }
                }
                if (sponsor.status == "pending") {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(strings.adminRejectBtn, maxLines = 1)
                    }
                }
                IconButton(onClick = onDelete, enabled = !isBusy) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.adminDeleteBtn,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Admin dialog to add a pre-verified paid sponsorship directly (goes live immediately + counts in Income).
 */
@Composable
fun AdminAddSponsorDialog(
    strings: LocalizedStrings,
    isBusy: Boolean,
    onAdd: (
        businessName: String,
        headline: String,
        description: String,
        address: String,
        contactPhone: String,
        websiteUrl: String,
        amountEtb: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var businessName by remember { mutableStateOf("") }
    var headline by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var websiteUrl by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf(EthioFitnessRules.SPONSORSHIP_PRICE_ETB.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(strings.adminAddSponsorBtn, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = { Text(strings.sponsorBusinessNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headline,
                    onValueChange = { headline = it },
                    label = { Text(strings.sponsorHeadlineLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.sponsorDescLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.sponsorAddressLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text(strings.sponsorPhoneLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = websiteUrl,
                    onValueChange = { websiteUrl = it },
                    label = { Text(strings.sponsorWebsiteLabel) },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Amount (ETB)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanWeb = websiteUrl.trim()
                    val normalizedWeb = if (cleanWeb.isEmpty()) "" else EthioFitnessRules.normalizeHttpsWebsiteUrl(cleanWeb)
                    val amt = amountText.toIntOrNull() ?: EthioFitnessRules.SPONSORSHIP_PRICE_ETB
                    when {
                        businessName.trim().length < 2 -> errorMsg = "Enter a business name."
                        headline.trim().length < 2 -> errorMsg = "Enter a headline."
                        cleanWeb.isNotEmpty() && normalizedWeb == null -> errorMsg = strings.sponsorUrlInvalidError
                        else -> onAdd(
                            businessName.trim(),
                            headline.trim(),
                            description.trim(),
                            address.trim(),
                            contactPhone.trim(),
                            normalizedWeb.orEmpty(),
                            amt.coerceIn(0, 1_000_000)
                        )
                    }
                },
                enabled = !isBusy
            ) {
                Text(strings.adminApproveBtn, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text(strings.cancelBtn) }
        }
    )
}
