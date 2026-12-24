package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.monetization.MonetizationConfig

@Composable
fun AppVerificationAndWebsiteCard(
    isBengali: Boolean,
    websiteUrl: String,
    onSaveWebsiteUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var urlDraft by rememberSaveable(websiteUrl) { mutableStateOf(websiteUrl) }
    val isValidUrl = MonetizationConfig.isValidWebUrl(urlDraft)

    val title = if (isBengali) "APK ভেরিফিকেশন ও ওয়েবসাইট লিংক" else "APK Verification & Website Link"
    val subtitle = if (isBengali) {
        "আপনার দেওয়া SHA-256 হ্যাশ সংরক্ষিত আছে। নিচে আপনার ওয়েবসাইটের লিংক যুক্ত করে রাখলে সরাসরি ওপেন করা যাবে।"
    } else {
        "Your provided SHA-256 hash is saved here. Add your website URL below to open it anytime."
    }
    val copiedMsg = if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard"
    val savedMsg = if (isBengali) "ওয়েবসাইট লিংক সংরক্ষিত হয়েছে" else "Website link saved"
    val noBrowserMsg = if (isBengali) "কোনো ব্রাউজার পাওয়া যায়নি" else "No browser app found"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HashCopyRow(
                label = if (isBengali) "Package ID" else "Package ID",
                value = MonetizationConfig.APP_PACKAGE_ID,
                onCopy = {
                    clipboard.setText(AnnotatedString(MonetizationConfig.APP_PACKAGE_ID))
                    onShowMessage(copiedMsg)
                }
            )

            HashCopyRow(
                label = if (isBengali) "সংরক্ষিত SHA-256" else "Saved SHA-256",
                value = MonetizationConfig.EXTERNAL_APK_SHA256,
                onCopy = {
                    clipboard.setText(AnnotatedString(MonetizationConfig.EXTERNAL_APK_SHA256))
                    onShowMessage(copiedMsg)
                }
            )

            HashCopyRow(
                label = if (isBengali) "Firebase SHA-256 ফরম্যাট" else "Firebase SHA-256 Format",
                value = MonetizationConfig.EXTERNAL_APK_SHA256_COLON,
                onCopy = {
                    clipboard.setText(AnnotatedString(MonetizationConfig.EXTERNAL_APK_SHA256_COLON))
                    onShowMessage(copiedMsg)
                }
            )

            OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                label = {
                    Text(if (isBengali) "ওয়েবসাইট / APK ডাউনলোড লিংক (https://...)" else "Website / APK URL (https://...)")
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Language, contentDescription = null)
                },
                singleLine = true,
                isError = urlDraft.isNotBlank() && !isValidUrl,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("website_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveWebsiteUrl(urlDraft.trim())
                        onShowMessage(savedMsg)
                    },
                    enabled = urlDraft.isBlank() || isValidUrl,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_website_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "লিংক সেভ" else "Save Link")
                }

                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(urlDraft.trim()))
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            onShowMessage(noBrowserMsg)
                        }
                    },
                    enabled = isValidUrl,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_website_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "ওপেন করুন" else "Open")
                }
            }
        }
    }
}

@Composable
private fun HashCopyRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
