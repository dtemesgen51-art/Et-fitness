package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SecurityEncryptionHelper

private const val PROPOSAL_VAULT_KEY = "enc_confidential_business_proposal_v1"

private val DEFAULT_BUSINESS_PROPOSAL_TEXT = """
ETHIOFITNESS — CONFIDENTIAL BUSINESS PROPOSAL
Prepared for Strategic Partners & Investors | Addis Ababa, Ethiopia

1. EXECUTIVE SUMMARY
EthioFitness is a mobile-first health, nutrition, and guided training platform built specifically for Ethiopian households and fitness enthusiasts. It combines localized meal intelligence (Enjera, Shiro, Doro Wat, Beyaynetu, Firfir, Kitfo), verified 3D and quiet follow-along workout sessions, Telebirr-verified memberships, and paid local business sponsorships in English, Afaan Oromoo, and Amharic.

2. MARKET OPPORTUNITY
Urban Ethiopia is experiencing rapid smartphone adoption, rising wellness awareness, and widespread Telebirr digital payments. Existing global fitness apps ignore Ethiopian cuisine, local pricing, offline realities, and local languages. EthioFitness closes this gap with culturally accurate nutrition tracking, accessible ETB subscription tiers, and offline-capable logging.

3. PRODUCT OVERVIEW
- Multilingual Experience: Full interface support in English, Amharic (አማርኛ), and Afaan Oromoo.
- Localized Nutrition & Vision Scanning: Estimates calories, protein, carbohydrates, fats, and micronutrients for Ethiopian dishes with portion guidance and budget-aware daily meal plans.
- Medical & Goal Personalization: Adapts nutrition targets around user fitness goals (Weight Loss, Muscle Gain, Maintenance, Endurance, Posture) and recorded health notes.
- Verified 3D & Quiet Workout Library: 12 curated YouTube 3D anatomical and no-talking sessions behind a strict membership paywall (thumbnails and playback locked for unpaid users).
- Offline-First Architecture: Firestore offline persistence keeps daily logs and meal plans accessible without constant connectivity.

4. REVENUE MODEL (ETB)
- Economy Plan: 100 ETB / month | 1,000 ETB / year
- Premium Plan: 300 ETB / month | 3,200 ETB / year
- Paid Local Sponsorships: 1,500 ETB / month per verified business (gym, nutrition shop, sportswear, meal prep). Sponsors pay via Telebirr, upload their receipt screenshot, and link directly to their HTTPS website or contact details upon Admin approval.

5. PAYMENT & VERIFICATION WORKFLOW
- Users pay via Telebirr (0923242922 — Meseret Alem).
- Receipt screenshot upload is mandatory before a verification request can be submitted.
- Receipts are stored securely for inspection inside the restricted Super-Admin Dashboard (danitem077@gmail.com), with optional Telegram handoff to @Ethiofitnesset.
- Active members enjoy a clean, ad-minimal experience until entering the 10-day renewal reminder window.

6. SECURITY & PRIVACY ARCHITECTURE
- Encrypted Local Vault: Sensitive health metadata, reminders, and confidential documents use AES-256-GCM encryption via Android Keystore (with hardened app-private fallback).
- Role-Restricted Super-Admin Portal: Protected by verified Firebase Auth identity and salted SHA-256 passcode verification.
- Zero-Permission Photo Selection: Uses Android system document/photo pickers for payment receipts and meal photos.

7. GROWTH ROADMAP
- Phase 1 (Completed): Core Android app, trilingual UI, offline Firestore, Telebirr receipt verification, paid sponsor marketplace, Super-Admin revenue charts, verified 3D workout library.
- Phase 2 (Next 90 Days): Play Store production launch, partner onboarding across 20+ gyms in Addis Ababa, direct payment gateway webhook integration.
- Phase 3 (Months 4–12): Corporate wellness packages, certified trainer marketplace, expansion to Hawassa, Bahir Dar, Adama, and Mekelle.

8. ILLUSTRATIVE UNIT ECONOMICS (ASSUMPTIONS — NOT ACTUALS)
- At 500 Premium + 500 Economy monthly subscribers: ~200,000 ETB gross monthly recurring revenue.
- At 20 active verified sponsors (1,500 ETB/mo): ~30,000 ETB additional monthly revenue.
- Primary variable costs: cloud hosting/AI usage, community support, marketing partnerships.

9. CONFIDENTIALITY & CONTACT
This document is encrypted and protected inside the EthioFitness Vault. Do not distribute without owner permission.
Official Channel: @Ethiofitnesset
""".trimIndent()

@Composable
fun BusinessProposalVaultModal(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var passcode by remember { mutableStateOf("") }
    var showPasscode by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isUnlocked by remember { mutableStateOf(false) }
    var decryptedProposal by remember { mutableStateOf<String?>(null) }
    var isEncryptedStored by remember { mutableStateOf(false) }

    // Ensure proposal is encrypted at rest in AES-256-GCM vault on first open
    LaunchedEffect(Unit) {
        val existing = SecurityEncryptionHelper.readEncryptedString(context, PROPOSAL_VAULT_KEY)
        if (existing.isNullOrBlank()) {
            SecurityEncryptionHelper.saveEncryptedString(
                context,
                PROPOSAL_VAULT_KEY,
                DEFAULT_BUSINESS_PROPOSAL_TEXT
            )
            isEncryptedStored = SecurityEncryptionHelper.readEncryptedString(context, PROPOSAL_VAULT_KEY) != null
        } else {
            isEncryptedStored = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = "Encrypted Business Proposal Vault",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Business Proposal Vault",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEncryptedStored) "AES-256-GCM Encrypted • Locked" else "Passcode Protected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close vault")
                    }
                }

                if (!isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Enter your owner Admin passcode to decrypt and view the confidential EthioFitness business proposal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = passcode,
                        onValueChange = {
                            passcode = it
                            errorMsg = null
                        },
                        label = { Text("Owner Passcode") },
                        singleLine = true,
                        visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPasscode = !showPasscode }) {
                                Icon(
                                    imageVector = if (showPasscode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPasscode) "Hide passcode" else "Show passcode"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proposal_vault_passcode_input")
                    )

                    errorMsg?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            if (SecurityEncryptionHelper.verifyAdminPasscode(passcode)) {
                                val loaded = SecurityEncryptionHelper.readEncryptedString(context, PROPOSAL_VAULT_KEY)
                                    ?.takeIf { it.isNotBlank() }
                                    ?: DEFAULT_BUSINESS_PROPOSAL_TEXT
                                decryptedProposal = loaded
                                isUnlocked = true
                                passcode = ""
                                errorMsg = null
                            } else {
                                errorMsg = "Incorrect passcode. Please try again."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color(0xFF1F1300)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("proposal_vault_unlock_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Decrypt & Unlock Proposal", fontWeight = FontWeight.Bold)
                    }
                } else {
                    val contentText = decryptedProposal ?: DEFAULT_BUSINESS_PROPOSAL_TEXT
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 400.dp)
                    ) {
                        Text(
                            text = contentText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cb?.setPrimaryClip(ClipData.newPlainText("EthioFitness Business Proposal", contentText))
                                Toast.makeText(
                                    context,
                                    "Copied! Paste directly into Google Docs.",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("proposal_copy_google_docs_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy for Docs", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "EthioFitness Business Proposal (Confidential)")
                                        putExtra(Intent.EXTRA_TEXT, contentText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Export to Google Docs / Share"))
                                }.onFailure {
                                    Toast.makeText(context, "Unable to open share sheet.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("proposal_share_export_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export / Share", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            isUnlocked = false
                            decryptedProposal = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock Vault")
                    }
                }
            }
        }
    }
}
