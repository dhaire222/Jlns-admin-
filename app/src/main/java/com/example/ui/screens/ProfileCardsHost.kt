package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AthleteProfile
import com.example.data.ProfileCardCatalogItem
import com.example.data.ProfileCardsRepository
import com.example.data.UserOwnedCard
import com.example.localization.AppLanguage
import com.example.localization.profileCardsStringsFor
import com.example.ui.screens.admin.AdminCardsControlSheet
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Lightweight Firestore state bundle for Profile-Linked Sports Cards.
 * Extracted outside `JlsnAuthenticatedShell` to keep `MainActivity.kt` compact and avoid
 * JVM 64KB `MethodTooLargeException`.
 */
class ProfileCardsBundle(
    val repo: ProfileCardsRepository,
    val publishedCatalog: List<ProfileCardCatalogItem>,
    val adminCatalog: List<ProfileCardCatalogItem>,
    val myOwnedCards: List<UserOwnedCard>,
    val myPinnedCard: UserOwnedCard?,
    val allOwnedCardsForAdmin: List<UserOwnedCard>
)

@Composable
fun rememberProfileCardsBundle(
    db: FirebaseFirestore,
    currentUid: String,
    isVerifiedAdmin: Boolean
): ProfileCardsBundle {
    val repo = remember(db) { ProfileCardsRepository(db) }
    val publishedCatalog by remember(repo, currentUid) {
        repo.observePublishedCatalog()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val adminCatalog by remember(repo, isVerifiedAdmin) {
        if (isVerifiedAdmin) repo.observeAllCatalogForAdmin() else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myOwnedCards by remember(repo, currentUid) {
        repo.observeMyOwnedCards(currentUid)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myPinnedCard by remember(repo, currentUid) {
        repo.observePinnedCardForUser(currentUid)
    }.collectAsStateWithLifecycle(initialValue = null)
    val allOwnedCardsForAdmin by remember(repo, isVerifiedAdmin) {
        if (isVerifiedAdmin) repo.observeAllOwnedCardsForAdmin() else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    return ProfileCardsBundle(
        repo = repo,
        publishedCatalog = publishedCatalog,
        adminCatalog = adminCatalog,
        myOwnedCards = myOwnedCards,
        myPinnedCard = myPinnedCard,
        allOwnedCardsForAdmin = allOwnedCardsForAdmin
    )
}

@Composable
fun AdminCardsManagerHost(
    visible: Boolean,
    selectedLanguage: AppLanguage,
    isVerifiedAdmin: Boolean,
    adminUid: String,
    athletes: List<AthleteProfile>,
    bundle: ProfileCardsBundle,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible || !isVerifiedAdmin) return
    val scope = rememberCoroutineScope()
    val s = remember(selectedLanguage) { profileCardsStringsFor(selectedLanguage) }

    AdminCardsControlSheet(
        selectedLanguage = selectedLanguage,
        isVerifiedAdmin = isVerifiedAdmin,
        catalogItems = bundle.adminCatalog,
        ownedCards = bundle.allOwnedCardsForAdmin,
        athletes = athletes,
        onUpsertCard = { item, reason ->
            scope.launch {
                bundle.repo.adminUpsertCatalogCard(adminUid, item, reason)
                    .onSuccess { onShowMessage(s.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: s.adminReasonRequired) }
            }
        },
        onDeleteCard = { item, reason ->
            scope.launch {
                bundle.repo.adminDeleteCatalogCard(adminUid, item, reason)
                    .onSuccess { onShowMessage(s.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: s.adminReasonRequired) }
            }
        },
        onGrantCard = { targetUid, item, reason ->
            scope.launch {
                bundle.repo.adminGrantCard(adminUid, targetUid, item, reason)
                    .onSuccess { onShowMessage(s.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: s.alreadyOwnedMsg) }
            }
        },
        onUpdateOwnershipStatus = { owned, status, reason ->
            scope.launch {
                bundle.repo.adminUpdateOwnershipStatus(adminUid, owned, status, reason)
                    .onSuccess { onShowMessage(s.adminSavedMsg) }
                    .onFailure { err -> onShowMessage(err.localizedMessage ?: s.adminReasonRequired) }
            }
        },
        onDismiss = onDismiss
    )
}
