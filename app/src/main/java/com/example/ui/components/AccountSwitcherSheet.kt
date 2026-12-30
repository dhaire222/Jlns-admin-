package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavedAccountEntry
import com.example.localization.AppLanguage

/**
 * Compact quick-switch dialog for locally registered accounts.
 * Re-authenticates cleanly via Firebase Auth / Credential Manager — zero raw passwords stored.
 */
@Composable
fun AccountSwitcherDialog(
    language: AppLanguage,
    currentUserId: String,
    accounts: List<SavedAccountEntry>,
    onSwitchAccount: (SavedAccountEntry) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val title = remember(language) {
        when (language) {
            AppLanguage.AR -> "تبديل الحساب"
            AppLanguage.FR -> "Changer de compte"
            AppLanguage.EN -> "Switch account"
        }
    }
    val addAccountLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "إضافة حساب"
            AppLanguage.FR -> "Ajouter un compte"
            AppLanguage.EN -> "Add account"
        }
    }
    val activeBadge = remember(language) {
        when (language) {
            AppLanguage.AR -> "نشط"
            AppLanguage.FR -> "Actif"
            AppLanguage.EN -> "Active"
        }
    }
    val securityNote = remember(language) {
        when (language) {
            AppLanguage.AR -> "لا يتم حفظ كلمات المرور. يتم تفريغ الكاش وإعادة مزامنة الرصيد والباقة عند كل تبديل."
            AppLanguage.FR -> "Aucun mot de passe stocké. Le cache est vidé et le solde/forfait est resynchronisé."
            AppLanguage.EN -> "No passwords stored. Cache is cleared and balance/tier re-sync on every switch."
        }
    }
    val closeLabel = remember(language) {
        when (language) {
            AppLanguage.AR -> "إغلاق"
            AppLanguage.FR -> "Fermer"
            AppLanguage.EN -> "Close"
        }
    }
    val removeDesc = remember(language) {
        when (language) {
            AppLanguage.AR -> "إزالة من القائمة"
            AppLanguage.FR -> "Retirer de la liste"
            AppLanguage.EN -> "Remove from list"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF181B22),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = Color(0xFFFF6B2C))
                Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = securityNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB5BAC6)
                )
                if (accounts.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(accounts, key = { it.uid }) { entry ->
                            val isActive = entry.uid == currentUserId
                            Surface(
                                color = if (isActive) Color(0xFFFF6B2C).copy(alpha = 0.14f) else Color(0xFF0F1115),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isActive) Color(0xFFFF6B2C) else Color(0xFF262A34)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isActive) { onSwitchAccount(entry) }
                                    .testTag("switch_account_row_${entry.uid}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AthleteAvatar(
                                        name = entry.displayName.ifBlank { entry.email.ifBlank { "J" } },
                                        avatarPreset = entry.avatarPreset,
                                        size = 42.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.displayName.ifBlank { "JLSN Member" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (entry.handle.isNotBlank()) "@${entry.handle.removePrefix("@")}" else entry.email,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFF8A55),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.email.isNotBlank()) {
                                            Text(
                                                text = entry.email,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF9EA5B4),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isActive) {
                                        Surface(
                                            color = Color(0xFFFF6B2C).copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = activeBadge,
                                                    tint = Color(0xFFFF6B2C),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = activeBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFFF6B2C)
                                                )
                                            }
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onRemoveAccount(entry.uid) },
                                            modifier = Modifier.testTag("remove_saved_account_${entry.uid}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = removeDesc,
                                                tint = Color(0xFF9EA5B4),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color(0xFF262A34))
                Button(
                    onClick = onAddAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B2C), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("account_switcher_add_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(addAccountLabel, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(closeLabel, color = Color(0xFFB5BAC6))
            }
        }
    )
}

/**
 * Compact strip inside Settings for account management & quick switching.
 */
@Composable
fun MultiAccountSettingsCard(
    language: AppLanguage,
    savedAccountsCount: Int,
    onOpenSwitcher: () -> Unit,
    onAddAccount: () -> Unit
) {
    val sectionTitle = remember(language) {
        when (language) {
            AppLanguage.AR -> "الحسابات والتبديل"
            AppLanguage.FR -> "Comptes et bascule"
            AppLanguage.EN -> "Accounts & switching"
        }
    }
    val switchBtn = remember(language) {
        when (language) {
            AppLanguage.AR -> "تبديل الحساب"
            AppLanguage.FR -> "Changer"
            AppLanguage.EN -> "Switch account"
        }
    }
    val addBtn = remember(language) {
        when (language) {
            AppLanguage.AR -> "إضافة حساب"
            AppLanguage.FR -> "Ajouter"
            AppLanguage.EN -> "Add account"
        }
    }
    val hint = remember(language, savedAccountsCount) {
        when (language) {
            AppLanguage.AR -> "حسابات محفوظة محلياً (بدون كلمات مرور): $savedAccountsCount"
            AppLanguage.FR -> "Comptes enregistrés (sans mot de passe) : $savedAccountsCount"
            AppLanguage.EN -> "Saved accounts (no passwords): $savedAccountsCount"
        }
    }

    Surface(
        color = Color(0xFF181B22),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF262A34)),
        modifier = Modifier.fillMaxWidth().testTag("settings_multi_account_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(sectionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(hint, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9EA5B4))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onOpenSwitcher,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B2C), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("settings_switch_account_btn")
                ) {
                    Text(switchBtn, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAddAccount,
                    border = BorderStroke(1.dp, Color(0xFF262A34)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("settings_add_account_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFFFF6B2C), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(addBtn, color = Color.White, maxLines = 1)
                }
            }
        }
    }
}
