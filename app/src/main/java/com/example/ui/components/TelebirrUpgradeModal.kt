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
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.EthioFitnessRules
import com.example.core.LocalizedStrings
import com.example.model.BillingCycle
import com.example.model.PlanTier
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class ReceiptAttachmentInfo(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val previewBase64: String?,
    val previewBitmap: Bitmap?,
    val shareUri: Uri? = null
)

@Composable
fun TelebirrUpgradeModal(
    strings: LocalizedStrings,
    userEmail: String,
    userPhone: String,
    userUsername: String = "",
    initialSelectedTier: PlanTier = PlanTier.PREMIUM,
    isSubmitting: Boolean,
    isPendingVerification: Boolean,
    onDismiss: () -> Unit,
    onConfirmPaidAndVerify: (
        tier: PlanTier,
        cycle: BillingCycle,
        receipt: ReceiptAttachmentInfo?,
        onSaved: () -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedTier by remember(initialSelectedTier) {
        mutableStateOf(
            if (initialSelectedTier == PlanTier.ECONOMY) PlanTier.ECONOMY else PlanTier.PREMIUM
        )
    }
    var selectedCycle by remember { mutableStateOf(BillingCycle.MONTHLY) }
    var copiedJustNow by remember { mutableStateOf(false) }
    var showReceiptUploadStep by remember { mutableStateOf(false) }
    var showTelegramHandoffStep by remember { mutableStateOf(false) }
    var attachedReceipt by remember { mutableStateOf<ReceiptAttachmentInfo?>(null) }
    var attachmentError by remember { mutableStateOf<String?>(null) }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachmentError = null
            val parsed = readReceiptAttachment(context, uri)
            if (parsed == null) {
                attachmentError = "Unable to read file. Try a PNG, JPG, WEBP, or PDF screenshot."
            } else if (parsed.sizeBytes > EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES) {
                attachmentError = strings.receiptTooLargeError
            } else {
                attachedReceipt = parsed
            }
        }
    }

    val selectedPriceEtb = EthioFitnessRules.priceEtbFor(selectedTier, selectedCycle)
    val selectedSavingsEtb = EthioFitnessRules.savingsEtbFor(selectedTier, selectedCycle)

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Surface(
                color = if (showTelegramHandoffStep) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = if (showTelegramHandoffStep) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.WorkspacePremium
                    },
                    contentDescription = strings.comparePlansTitle,
                    tint = if (showTelegramHandoffStep) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.padding(12.dp)
                )
            }
        },
        title = {
            Text(
                text = when {
                    showTelegramHandoffStep -> "Receipt Saved for Review"
                    showReceiptUploadStep -> strings.uploadReceiptTitle
                    else -> strings.comparePlansTitle
                },
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showTelegramHandoffStep) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Receipt Uploaded to Admin Dashboard",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${selectedTier.label} (${selectedCycle.label}) • $selectedPriceEtb ETB",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Your payment screenshot is now queued inside the Admin Dashboard for verification. Optionally share it to @Ethiofitnesset on Telegram for faster confirmation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Button(
                        onClick = {
                            shareReceiptToTelegram(
                                context = context,
                                receipt = attachedReceipt,
                                tier = selectedTier,
                                cycle = selectedCycle,
                                userEmail = userEmail,
                                userPhone = userPhone,
                                userUsername = userUsername
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("handoff_share_screenshot_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Screenshot to Telegram", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val note = buildTelegramVerificationNote(
                                tier = selectedTier,
                                cycle = selectedCycle,
                                userEmail = userEmail,
                                userPhone = userPhone,
                                userUsername = userUsername
                            )
                            openTelegramVerificationLink(context, note)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("handoff_open_channel_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open @Ethiofitnesset Chat", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            val note = buildTelegramVerificationNote(
                                tier = selectedTier,
                                cycle = selectedCycle,
                                userEmail = userEmail,
                                userPhone = userPhone,
                                userUsername = userUsername
                            )
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            if (cb != null) {
                                cb.setPrimaryClip(ClipData.newPlainText("EthioFitness Verification Details", note))
                                Toast.makeText(context, "Verification details copied!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("handoff_copy_details_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Copy Details")
                    }
                } else if (!showReceiptUploadStep) {
                    // Billing Cycle Switcher (Monthly vs Annual with Savings)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCycle == BillingCycle.MONTHLY,
                            onClick = { selectedCycle = BillingCycle.MONTHLY },
                            label = { Text(strings.monthly30Days) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_monthly_chip")
                        )
                        FilterChip(
                            selected = selectedCycle == BillingCycle.ANNUAL,
                            onClick = { selectedCycle = BillingCycle.ANNUAL },
                            label = { Text(strings.annual365Days) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_annual_chip")
                        )
                    }

                    // Economy Tier Card (100 ETB/mo or 1,000 ETB/yr Save 200 ETB)
                    val ecoPrice = EthioFitnessRules.priceEtbFor(PlanTier.ECONOMY, selectedCycle)
                    val ecoSave = EthioFitnessRules.savingsEtbFor(PlanTier.ECONOMY, selectedCycle)
                    PlanSelectionCard(
                        title = strings.economyTierTitle,
                        priceLabel = "$ecoPrice ETB",
                        savingsBadge = if (ecoSave > 0) "Save $ecoSave ETB!" else null,
                        selected = selectedTier == PlanTier.ECONOMY,
                        accentColor = MaterialTheme.colorScheme.primary,
                        bullets = listOf(
                            true to "AI Food Camera Scanner (5 scans/day)",
                            true to "2.1 Full Minerals, Sugar, Sodium & Vitamins by Gram",
                            true to "Limited Gemini 'Trainer' Chatbot (5 msgs/day)",
                            false to "No Gym Workouts or Video Courses"
                        ),
                        onClick = { selectedTier = PlanTier.ECONOMY },
                        modifier = Modifier.testTag("select_economy_tier_card")
                    )

                    // Premium Tier Card (300 ETB/mo or 3,200 ETB/yr Save 400 ETB)
                    val proPrice = EthioFitnessRules.priceEtbFor(PlanTier.PREMIUM, selectedCycle)
                    val proSave = EthioFitnessRules.savingsEtbFor(PlanTier.PREMIUM, selectedCycle)
                    PlanSelectionCard(
                        title = strings.premiumTierTitle,
                        priceLabel = "$proPrice ETB",
                        savingsBadge = if (proSave > 0) "Save $proSave ETB!" else null,
                        selected = selectedTier == PlanTier.PREMIUM,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        bullets = listOf(
                            true to "Unlimited AI Food Camera + Full 2.1 Minerals by Gram",
                            true to "Daily Meal Plan & Gram Prep (Ethiopian Budget & Medical)",
                            true to "Guided Workout Video Training + Targeted Muscle Plans",
                            true to "Unlimited 24/7 Gemini 'Trainer' AI & 7-Day Analytics"
                        ),
                        onClick = { selectedTier = PlanTier.PREMIUM },
                        modifier = Modifier.testTag("select_premium_tier_card")
                    )

                    // Official Telebirr Payment Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.telebirrTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Text(
                                text = "${selectedTier.label} • ${selectedCycle.label} • $selectedPriceEtb ETB" +
                                    if (selectedSavingsEtb > 0) " (Save $selectedSavingsEtb ETB)" else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.accountNameLabel}: ${EthioFitnessRules.TELEBIRR_ACCOUNT_NAME}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = strings.telebirrPhoneLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = EthioFitnessRules.TELEBIRR_PHONE_NUMBER,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        if (clipboard != null) {
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText(
                                                    "Telebirr Phone Number",
                                                    EthioFitnessRules.TELEBIRR_PHONE_NUMBER
                                                )
                                            )
                                            copiedJustNow = true
                                            Toast.makeText(
                                                context,
                                                "${strings.copiedToast} ${EthioFitnessRules.TELEBIRR_PHONE_NUMBER}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("copy_telebirr_number_button")
                                ) {
                                    Icon(
                                        imageVector = if (copiedJustNow) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = strings.copyNumber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedJustNow) strings.copiedToast else strings.copyNumber)
                                }
                            }
                        }
                    }

                    if (isPendingVerification) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.pendingBannerDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                } else {
                    // Step 2: Large Payment Screenshot Upload Box + Continuation to @Ethiofitnesset
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${selectedTier.label} (${selectedCycle.label}) — $selectedPriceEtb ETB",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val usernameLine = if (userUsername.isNotBlank()) "Username: @$userUsername\n" else ""
                            Text(
                                text = "${usernameLine}Email: $userEmail\nPhone: $userPhone",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            receiptPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (attachedReceipt != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .testTag("upload_receipt_box")
                    ) {
                        val receipt = attachedReceipt
                        if (receipt == null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = strings.uploadReceiptTitle,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = strings.uploadReceiptHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                if (receipt.previewBitmap != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Image(
                                            bitmap = receipt.previewBitmap.asImageBitmap(),
                                            contentDescription = receipt.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(110.dp, 145.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = strings.receiptSelectedLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(receipt.fileName, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "${(receipt.sizeBytes / 1024L).coerceAtLeast(1)} KB • Tap to change",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = "${strings.receiptSelectedLabel}: ${receipt.fileName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (attachedReceipt == null && attachmentError == null) {
                        Text(
                            text = "Required: upload your Telebirr payment screenshot to enable submission. It is saved directly to the Admin Dashboard for review.",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (attachmentError != null) {
                        Text(
                            text = attachmentError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                showTelegramHandoffStep -> {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("handoff_done_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
                !showReceiptUploadStep -> {
                    Button(
                        onClick = { showReceiptUploadStep = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("i_have_paid_verify_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.iHavePaidVerify)
                    }
                }
                else -> {
                    Button(
                        onClick = {
                            onConfirmPaidAndVerify(selectedTier, selectedCycle, attachedReceipt) {
                                showTelegramHandoffStep = true
                                shareReceiptToTelegram(
                                    context = context,
                                    receipt = attachedReceipt,
                                    tier = selectedTier,
                                    cycle = selectedCycle,
                                    userEmail = userEmail,
                                    userPhone = userPhone,
                                    userUsername = userUsername
                                )
                            }
                        },
                        enabled = !isSubmitting && attachedReceipt != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color(0xFF1F1300)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("continue_to_telegram_button")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF1F1300),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.submitting)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.continueToTelegram, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        dismissButton = {
            when {
                showTelegramHandoffStep -> {
                    TextButton(
                        onClick = {
                            showTelegramHandoffStep = false
                            showReceiptUploadStep = true
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                }
                showReceiptUploadStep -> {
                    TextButton(
                        onClick = { showReceiptUploadStep = false },
                        enabled = !isSubmitting
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                }
                else -> {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("dismiss_upgrade_modal_button")
                    ) {
                        Text(strings.close)
                    }
                }
            }
        }
    )
}

@Composable
private fun PlanSelectionCard(
    title: String,
    priceLabel: String,
    savingsBadge: String?,
    selected: Boolean,
    accentColor: Color,
    bullets: List<Pair<Boolean, String>>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accentColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = priceLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (savingsBadge != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = savingsBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF1F1300),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = accentColor
                    )
                }
            }
            bullets.forEach { (included, text) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (included) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = if (included) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (included) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun readReceiptAttachment(context: Context, uri: Uri): ReceiptAttachmentInfo? {
    return try {
        val resolver = context.contentResolver
        var fileName = "telebirr_receipt"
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

        // Always enforce real byte size up to 10 MB + 1 even if DocumentProvider reports 0
        if (sizeBytes <= 0L) {
            resolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES) {
                        sizeBytes = total
                        break
                    }
                }
                if (sizeBytes <= 0L) sizeBytes = total
            }
        }

        if (sizeBytes > EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES) {
            return ReceiptAttachmentInfo(
                uri = uri,
                fileName = fileName,
                mimeType = mime,
                sizeBytes = sizeBytes,
                previewBase64 = null,
                previewBitmap = null
            )
        }

        var previewBitmap: Bitmap? = null
        var previewB64: String? = null
        if (mime.startsWith("image/")) {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            val maxDim = 480
            while ((boundsOpts.outWidth / sampleSize) > maxDim * 2 || (boundsOpts.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            if (sampled != null) {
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
                previewBitmap = scaled
                var quality = 72
                var encoded: String? = null
                while (quality >= 30) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val candidate = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (candidate.length <= 330_000 || quality == 30) {
                        encoded = candidate.take(330_000)
                        break
                    }
                    quality -= 15
                }
                previewB64 = encoded
            }
        }
        val shareableUri = copyReceiptToSharedCache(context, uri, fileName, mime)
        ReceiptAttachmentInfo(
            uri = uri,
            fileName = fileName,
            mimeType = mime,
            sizeBytes = sizeBytes,
            previewBase64 = previewB64,
            previewBitmap = previewBitmap,
            shareUri = shareableUri
        )
    } catch (_: Exception) {
        null
    }
}

private fun copyReceiptToSharedCache(
    context: Context,
    sourceUri: Uri,
    originalName: String,
    mimeType: String
): Uri? {
    return try {
        val sharedDir = File(context.cacheDir, "shared_receipts")
        if (!sharedDir.exists()) sharedDir.mkdirs()

        // Clean stale cached receipts older than 24 hours
        val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        sharedDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoffMs) file.delete()
        }

        val sanitizedBase = originalName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(64)
            .ifBlank { "telebirr_receipt" }
        val ext = when {
            sanitizedBase.contains('.') -> ""
            mimeType.contains("png", ignoreCase = true) -> ".png"
            mimeType.contains("webp", ignoreCase = true) -> ".webp"
            mimeType.contains("pdf", ignoreCase = true) -> ".pdf"
            else -> ".jpg"
        }
        val destFile = File(sharedDir, "receipt_${System.currentTimeMillis()}_$sanitizedBase$ext")
        val canonicalDir = sharedDir.canonicalPath + File.separator
        if (!destFile.canonicalPath.startsWith(canonicalDir)) {
            return null
        }

        var copiedBytes = 0L
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    copiedBytes += read
                    if (copiedBytes > EthioFitnessRules.MAX_RECEIPT_SIZE_BYTES) {
                        destFile.delete()
                        return null
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: return null

        if (copiedBytes <= 0L) {
            destFile.delete()
            return null
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
    } catch (_: Exception) {
        null
    }
}

private fun buildTelegramVerificationNote(
    tier: PlanTier,
    cycle: BillingCycle,
    userEmail: String,
    userPhone: String,
    userUsername: String
): String {
    val priceEtb = EthioFitnessRules.priceEtbFor(tier, cycle)
    val userLine = if (userUsername.isNotBlank()) "Username: @$userUsername\n" else ""
    return "EthioFitness Subscription Verification\n" +
        "Plan: ${tier.label} (${cycle.label}) - $priceEtb ETB\n" +
        userLine +
        "Email: $userEmail\n" +
        "Phone: $userPhone\n" +
        "Channel: ${EthioFitnessRules.TELEGRAM_VERIFY_HANDLE}"
}

private val TELEGRAM_PACKAGE_CANDIDATES = listOf(
    "org.telegram.messenger",
    "org.thunderdog.challegram",
    "org.telegram.plus",
    "org.telegram.messenger.web",
    "uz.unnarsx.cherrygram"
)

fun shareReceiptToTelegram(
    context: Context,
    receipt: ReceiptAttachmentInfo?,
    tier: PlanTier,
    cycle: BillingCycle,
    userEmail: String,
    userPhone: String,
    userUsername: String = ""
) {
    val verificationNote = buildTelegramVerificationNote(
        tier = tier,
        cycle = cycle,
        userEmail = userEmail,
        userPhone = userPhone,
        userUsername = userUsername
    )

    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("EthioFitness Verification Details", verificationNote))

    val targetUri = receipt?.shareUri ?: receipt?.uri
    if (receipt != null && targetUri != null) {
        val shareMime = receipt.mimeType.ifBlank { "image/*" }
        val shareClip = ClipData.newRawUri("Telebirr Receipt", targetUri)
        val pm = context.packageManager

        val matchingTelegramPkg = TELEGRAM_PACKAGE_CANDIDATES.firstOrNull { pkg ->
            val probe = Intent(Intent.ACTION_SEND).apply {
                type = shareMime
                setPackage(pkg)
            }
            pm.resolveActivity(probe, 0) != null
        }

        if (matchingTelegramPkg != null) {
            val telegramIntent = Intent(Intent.ACTION_SEND).apply {
                type = shareMime
                putExtra(Intent.EXTRA_STREAM, targetUri)
                putExtra(Intent.EXTRA_TEXT, verificationNote)
                clipData = shareClip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(matchingTelegramPkg)
            }
            try {
                context.startActivity(telegramIntent)
                Toast.makeText(
                    context,
                    "Select @Ethiofitnesset in Telegram to send your receipt.",
                    Toast.LENGTH_LONG
                ).show()
                return
            } catch (_: Exception) {
                // Fall through to generic share sheet
            }
        }

        val genericShare = Intent(Intent.ACTION_SEND).apply {
            type = shareMime
            putExtra(Intent.EXTRA_STREAM, targetUri)
            putExtra(Intent.EXTRA_TEXT, verificationNote)
            clipData = shareClip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            val chooser = Intent.createChooser(genericShare, "Send Receipt to @Ethiofitnesset").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            return
        } catch (_: Exception) {
            // Fall through to Telegram chat deep link
        }
    }

    openTelegramVerificationLink(context, verificationNote)
}

fun openTelegramVerificationLink(context: Context, prefillMessage: String? = null) {
    val handle = EthioFitnessRules.TELEGRAM_VERIFY_HANDLE.removePrefix("@")
    val encodedText = if (!prefillMessage.isNullOrBlank()) Uri.encode(prefillMessage) else null
    val tgDeepLink = if (encodedText != null) {
        "tg://resolve?domain=$handle&text=$encodedText"
    } else {
        "tg://resolve?domain=$handle"
    }
    val webUrl = if (encodedText != null) {
        "${EthioFitnessRules.TELEGRAM_VERIFY_URL}?text=$encodedText"
    } else {
        EthioFitnessRules.TELEGRAM_VERIFY_URL
    }

    try {
        val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse(tgDeepLink)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(tgIntent)
        return
    } catch (_: Exception) {
        // Fallback to https://t.me/Ethiofitnesset link
    }

    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(webIntent)
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "Please open Telegram and message @Ethiofitnesset with your payment screenshot.",
            Toast.LENGTH_LONG
        ).show()
    }
}
