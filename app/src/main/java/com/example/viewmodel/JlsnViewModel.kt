package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AthleteGender
import com.example.data.AthleteProfile
import com.example.data.ClubEvent
import com.example.data.CoachAnnouncement
import com.example.data.CoachPrivateVerification
import com.example.data.CoachVerification
import com.example.data.Comment
import com.example.data.Conversation
import com.example.data.DirectMessage
import com.example.data.JlsnRepository
import com.example.data.JlnsPlusWatchAlert
import com.example.data.JoinRequest
import com.example.data.MAX_PINNED_POSTS
import com.example.data.Post
import com.example.data.SavedFolder
import com.example.data.Story
import com.example.data.StoryViewerEntry
import com.example.data.TeamChatMessage
import com.example.data.TrackDiscipline
import com.example.data.TrainingPlan
import com.example.data.UiState
import com.example.data.VerificationRequest
import com.example.localization.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class JlsnViewModel(
    private val repository: JlsnRepository,
    val currentUserId: String,
    initialLanguage: AppLanguage
) : ViewModel() {

    private val _selectedLanguage = MutableStateFlow(initialLanguage)
    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val postsState: StateFlow<UiState<List<Post>>> = repository.observePosts()
        .asUiState("posts")

    val storiesState: StateFlow<UiState<List<Story>>> = repository.observeStories()
        .asUiState("stories")

    val athletesState: StateFlow<UiState<List<AthleteProfile>>> = repository.observeAthletes()
        .asUiState("users")

    val eventsState: StateFlow<UiState<List<ClubEvent>>> = repository.observeEvents()
        .asUiState("events")

    val likedPostIds: StateFlow<Set<String>> = repository.observeLikedPostIds(currentUserId)
        .safeSetState()

    val savedPostIds: StateFlow<Set<String>> = repository.observeSavedPostIds(currentUserId)
        .safeSetState()

    val savedFoldersState: StateFlow<List<SavedFolder>> = repository.observeSavedFolders(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing saved folders", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val savedFolderMap: StateFlow<Map<String, String>> = repository.observeSavedFolderMap(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing saved folder map", firestoreError ?: error)
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyMap()
        )

    val followingIds: StateFlow<Set<String>> = repository.observeFollowingIds(currentUserId)
        .safeSetState()

    val coachesState: StateFlow<UiState<List<CoachVerification>>> = repository.observeCoaches()
        .asUiState("coaches")

    val announcementsState: StateFlow<UiState<List<CoachAnnouncement>>> = repository.observeAnnouncements()
        .asUiState("announcements")

    val trainingPlansState: StateFlow<UiState<List<TrainingPlan>>> = repository.observeTrainingPlans()
        .asUiState("training_plans")

    val teamChatState: StateFlow<UiState<List<TeamChatMessage>>> = repository.observeTeamChat()
        .asUiState("team_chat")

    val myJoinRequest: StateFlow<JoinRequest?> = repository.observeMyJoinRequest(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing my join request", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val myVerificationRequest: StateFlow<VerificationRequest?> = repository.observeMyVerificationRequest(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing my verification request", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val joinRequestsState: StateFlow<List<JoinRequest>> = coachesState
        .flatMapLatest { _ ->
            // SECURITY: Only verified Super Admin can list all team join requests in firestore.rules
            val isSuperAdmin = repository.isEligibleCoachEmail()
            if (!isSuperAdmin) {
                flowOf(emptyList())
            } else {
                repository.observeJoinRequests()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing join requests", firestoreError ?: error)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .asUiState("conversations")

    private val _activeChatPeerUid = MutableStateFlow<String?>(null)
    val activeChatPeerUid: StateFlow<String?> = _activeChatPeerUid.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeChatPeerUid
        .flatMapLatest { peerUid ->
            if (peerUid.isNullOrBlank()) {
                flowOf<UiState<List<DirectMessage>>>(UiState.Success(emptyList()))
            } else {
                val convId = JlsnRepository.conversationIdFor(currentUserId, peerUid)
                repository.observeMessages(convId, currentUserId)
                    .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    val isEligibleCoachEmail: Boolean
        get() = repository.isEligibleCoachEmail()

    val myCoachPrivateVerification: StateFlow<CoachPrivateVerification?> =
        if (repository.isEligibleCoachEmail()) {
            repository.observeMyCoachPrivateVerification(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing private coach verification", firestoreError ?: error)
                    emit(null)
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = null
                )
        } else {
            MutableStateFlow<CoachPrivateVerification?>(null).asStateFlow()
        }

    val activeCommentsState: StateFlow<UiState<List<Comment>>> = _activeCommentPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) {
                flowOf<UiState<List<Comment>>>(UiState.Success(emptyList()))
            } else {
                repository.observeComments(postId)
                    .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing comments", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load comments"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    init {
        viewModelScope.launch {
            repository.ensureAthleteProfile(initialLanguage)
        }
    }

    fun currentAthleteProfile(): AthleteProfile {
        val list = (athletesState.value as? UiState.Success)?.data.orEmpty()
        return list.firstOrNull { it.userId == currentUserId || it.id == currentUserId }
            ?: AthleteProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = "",
                handle = "",
                bio = "",
                specialty = ""
            )
    }

    fun ensureProfileWithMeta(language: AppLanguage, meta: com.example.data.PendingSignupMeta) {
        viewModelScope.launch {
            repository.ensureAthleteProfile(language, meta)
                .onFailure { err ->
                    _toastMessage.value = err.message ?: err.localizedMessage ?: "Profile save failed"
                }
        }
    }

    fun onLanguageSynced(language: AppLanguage) {
        _selectedLanguage.value = language
        viewModelScope.launch {
            repository.syncLanguagePreference(language)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun openComments(postId: String) {
        _activeCommentPostId.value = postId
    }

    fun closeComments() {
        _activeCommentPostId.value = null
    }

    fun toggleLike(post: Post) {
        val currentlyLiked = likedPostIds.value.contains(post.id)
        viewModelScope.launch {
            repository.toggleLike(post, currentlyLiked)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun toggleSave(postId: String, savedMsg: String, removedMsg: String) {
        val currentlySaved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            repository.toggleSave(postId, currentlySaved)
                .onSuccess { _toastMessage.value = if (currentlySaved) removedMsg else savedMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun toggleFollow(targetUid: String) {
        if (targetUid == currentUserId) return
        val currentlyFollowing = followingIds.value.contains(targetUid)
        viewModelScope.launch {
            repository.toggleFollow(targetUid, currentlyFollowing)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun addComment(postId: String, text: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addComment(postId, currentAthleteProfile(), text)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteComment(post: Post, comment: Comment) {
        viewModelScope.launch {
            repository.deleteComment(post, comment)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun createPost(
        caption: String,
        discipline: TrackDiscipline,
        location: String,
        statLabel: String,
        mediaPreset: String,
        photoBase64: String?,
        successMsg: String,
        profileOnly: Boolean = false,
        onDone: () -> Unit
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createPost(
                author = currentAthleteProfile(),
                caption = caption,
                discipline = discipline,
                location = location,
                statLabel = statLabel,
                mediaPreset = mediaPreset,
                photoBase64 = photoBase64,
                profileOnly = profileOnly
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun togglePinPost(
        post: Post,
        currentPinnedCount: Int,
        maxPinnedMsg: String,
        okMsg: String
    ) {
        val nextPinned = !post.pinned
        if (nextPinned && currentPinnedCount >= MAX_PINNED_POSTS) {
            _toastMessage.value = maxPinnedMsg
            return
        }
        viewModelScope.launch {
            repository.togglePinPost(post.id, nextPinned)
                .onSuccess { _toastMessage.value = okMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deletePost(post: Post, deletedMsg: String) {
        val count = currentAthleteProfile().postsCount
        viewModelScope.launch {
            repository.deletePost(post, count)
                .onSuccess { _toastMessage.value = deletedMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun createStory(
        caption: String,
        discipline: TrackDiscipline,
        mediaPreset: String,
        photoBase64: String?,
        successMsg: String,
        durationHours: Int = 24,
        priorityBoost: Boolean = false,
        highlightsOnly: Boolean = false,
        audienceUids: List<String> = emptyList(),
        fontStyle: String = "DEFAULT",
        watchAlertUid: String? = null,
        onDone: () -> Unit
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createStory(
                author = currentAthleteProfile(),
                caption = caption,
                discipline = discipline,
                mediaPreset = mediaPreset,
                photoBase64 = photoBase64,
                durationHours = durationHours,
                priorityBoost = priorityBoost,
                highlightsOnly = highlightsOnly,
                audienceUids = audienceUids,
                fontStyle = fontStyle,
                watchAlertUid = watchAlertUid
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun likeStory(storyId: String) {
        viewModelScope.launch {
            repository.likeStory(storyId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun superLikeStory(story: Story, increment: Boolean, isGhostMode: Boolean) {
        viewModelScope.launch {
            repository.superLikeStory(story.id, increment)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
            if (increment && !isGhostMode) {
                repository.recordStoryView(story.id, currentAthleteProfile(), false, superLiked = true)
            }
        }
    }

    fun recordStoryView(story: Story, isGhostMode: Boolean, onWatchAlert: ((JlnsPlusWatchAlert) -> Unit)? = null) {
        val me = currentAthleteProfile()
        if (story.authorUid == currentUserId) return
        viewModelScope.launch {
            repository.recordStoryView(story.id, me, isGhostMode)
        }
    }

    fun observeStoryViewers(storyId: String): Flow<List<StoryViewerEntry>> =
        repository.observeStoryViewers(storyId)

    fun deleteStory(storyId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun createEvent(
        title: String,
        discipline: TrackDiscipline,
        location: String,
        dateLabel: String,
        notes: String,
        successMsg: String,
        onDone: () -> Unit
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createEvent(
                creator = currentAthleteProfile(),
                title = title,
                discipline = discipline,
                location = location,
                dateLabel = dateLabel,
                notes = notes
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(eventId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        specialty: String,
        avatarPreset: String,
        avatarBase64: String?,
        best100m: String,
        best200m: String,
        best400m: String,
        bestLongJump: String,
        gender: AthleteGender? = null,
        birthDate: String? = null,
        successMsg: String,
        usernameTakenMsg: String = "Username is already taken",
        usernameInvalidMsg: String = "Invalid username format",
        onDone: () -> Unit
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.updateProfile(
                displayName = displayName,
                handle = handle,
                bio = bio,
                specialty = specialty,
                avatarPreset = avatarPreset,
                avatarBase64 = avatarBase64,
                best100m = best100m,
                best200m = best200m,
                best400m = best400m,
                bestLongJump = bestLongJump,
                gender = gender,
                birthDate = birthDate
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { err ->
                    _toastMessage.value = when (err.message) {
                        com.example.data.USERNAME_ERROR_TAKEN -> usernameTakenMsg
                        com.example.data.USERNAME_ERROR_INVALID -> usernameInvalidMsg
                        else -> err.localizedMessage ?: "Error"
                    }
                }
        }
    }

    fun confirmIdentity(
        gender: AthleteGender,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.confirmIdentity(gender)
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun seedStarterHighlights(successMsg: String) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.seedStarterMoments(
                author = currentAthleteProfile(),
                language = _selectedLanguage.value
            )
            _isBusy.value = false
            result
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun updateAvatar(avatarBase64: String, successMsg: String) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.updateAvatar(avatarBase64)
            _isBusy.value = false
            result
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun openChat(peerUid: String) {
        _activeChatPeerUid.value = peerUid
    }

    fun closeChat() {
        _activeChatPeerUid.value = null
    }

    fun sendDirectMessage(
        otherUid: String,
        otherName: String,
        text: String,
        fontStyle: String? = null,
        replyTo: com.example.data.MessageReplyRef? = null,
        onDone: () -> Unit = {}
    ) {
        val convId = JlsnRepository.conversationIdFor(currentUserId, otherUid)
        val knownToExist = (conversationsState.value as? UiState.Success)
            ?.data
            ?.any { it.id == convId } == true
        viewModelScope.launch {
            repository.sendDirectMessage(
                otherUid = otherUid,
                otherName = otherName,
                myProfile = currentAthleteProfile(),
                text = text,
                conversationKnownToExist = knownToExist,
                fontStyle = fontStyle,
                replyTo = replyTo
            )
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteDirectMessage(
        conversationId: String,
        messageId: String,
        audioUrl: String? = null,
        imageUrl: String? = null,
        storagePath: String? = null
    ) {
        com.example.ui.components.ChatAudioPlayerManager.stopIfPlaying(messageId)
        viewModelScope.launch {
            repository.deleteDirectMessage(
                conversationId = conversationId,
                messageId = messageId,
                audioUrl = audioUrl,
                imageUrl = imageUrl,
                storagePath = storagePath
            ).onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun sendMediaDirectMessage(
        otherUid: String,
        otherName: String,
        messageType: String,
        previewLabel: String,
        audioUrl: String? = null,
        durationSec: Int = 0,
        imageUrl: String? = null,
        storagePath: String? = null,
        viewLimit: String = "forever",
        replyTo: com.example.data.MessageReplyRef? = null,
        onDone: () -> Unit = {},
        onResult: ((kotlin.Result<Unit>) -> Unit)? = null
    ) {
        val convId = JlsnRepository.conversationIdFor(currentUserId, otherUid)
        val knownToExist = (conversationsState.value as? UiState.Success)
            ?.data
            ?.any { it.id == convId } == true
        viewModelScope.launch {
            val result = repository.sendMediaDirectMessage(
                otherUid = otherUid,
                otherName = otherName,
                myProfile = currentAthleteProfile(),
                messageType = messageType,
                previewLabel = previewLabel,
                conversationKnownToExist = knownToExist,
                audioUrl = audioUrl,
                durationSec = durationSec,
                imageUrl = imageUrl,
                storagePath = storagePath,
                viewLimit = viewLimit,
                replyTo = replyTo
            )
            result
                .onSuccess { onDone() }
                .onFailure {
                    if (onResult == null) {
                        _toastMessage.value = it.localizedMessage ?: "Error"
                    }
                }
            onResult?.invoke(result)
        }
    }

    fun recordCameraImageView(
        conversationId: String,
        messageId: String,
        onResult: (Boolean) -> Unit
    ) {
        if (currentUserId.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            repository.recordCameraImageView(conversationId, messageId, currentUserId)
                .onSuccess { onResult(it) }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Error"
                    onResult(false)
                }
        }
    }

    fun sendReelDirectMessage(
        otherUid: String,
        otherName: String,
        reel: com.example.data.ReelItem,
        previewLabel: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val convId = JlsnRepository.conversationIdFor(currentUserId, otherUid)
        val knownToExist = (conversationsState.value as? UiState.Success)
            ?.data
            ?.any { it.id == convId } == true
        viewModelScope.launch {
            repository.sendReelDirectMessage(
                otherUid = otherUid,
                otherName = otherName,
                myProfile = currentAthleteProfile(),
                reel = reel,
                previewLabel = previewLabel,
                conversationKnownToExist = knownToExist
            )
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun markMessagesSeen(conversationId: String, messageIds: List<String>) {
        if (currentUserId.isBlank() || messageIds.isEmpty()) return
        viewModelScope.launch {
            repository.markDirectMessagesSeen(conversationId, messageIds, currentUserId)
        }
    }

    fun verifyAsCoach(
        coachTitle: String,
        licenseId: String,
        coachPhotoBase64: String,
        nationalIdPhotoBase64: String,
        successMsg: String,
        notAuthorizedMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (!isEligibleCoachEmail) {
            _toastMessage.value = notAuthorizedMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.verifyAsCoach(
                coachTitle = coachTitle,
                licenseId = licenseId,
                coachPhotoBase64 = coachPhotoBase64,
                nationalIdPhotoBase64 = nationalIdPhotoBase64
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: notAuthorizedMsg }
        }
    }

    fun saveCoachPrivateVerification(
        coachPhotoBase64: String,
        nationalIdPhotoBase64: String,
        successMsg: String,
        errorMsg: String,
        onDone: () -> Unit = {}
    ) {
        if (!isEligibleCoachEmail) {
            _toastMessage.value = errorMsg
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.saveCoachPrivateVerification(
                coachPhotoBase64 = coachPhotoBase64,
                nationalIdPhotoBase64 = nationalIdPhotoBase64
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: errorMsg }
        }
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    fun createAnnouncement(
        title: String,
        body: String,
        priority: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createAnnouncement(
                coach = currentAthleteProfile(),
                title = title,
                body = body,
                priority = priority
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(announcementId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun toggleAnnouncementPin(announcementId: String, currentlyPinned: Boolean) {
        viewModelScope.launch {
            repository.toggleAnnouncementPin(announcementId, !currentlyPinned)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun createSavedFolder(name: String, successMsg: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createSavedFolder(name)
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteSavedFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteSavedFolder(folderId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun assignSavedPostFolder(postId: String, folderId: String, successMsg: String) {
        viewModelScope.launch {
            repository.assignSavedPostFolder(postId, folderId)
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun sendTeamChatMessage(
        text: String,
        replyTo: com.example.data.MessageReplyRef? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendTeamChatMessage(currentAthleteProfile(), text, replyTo = replyTo)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteTeamChatMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteTeamChatMessage(messageId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun submitJoinRequest(
        specialty: TrackDiscipline,
        note: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.submitJoinRequest(currentAthleteProfile(), specialty, note)
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun submitProfileVerificationRequest(
        note: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.submitProfileVerificationRequest(currentAthleteProfile(), note)
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun reviewJoinRequest(requestUid: String, status: String, successMsg: String) {
        viewModelScope.launch {
            repository.reviewJoinRequest(requestUid, status)
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteJoinRequest(requestUid: String) {
        viewModelScope.launch {
            repository.deleteJoinRequest(requestUid)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun createTrainingPlan(
        title: String,
        discipline: TrackDiscipline,
        targetLabel: String,
        workoutDetails: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createTrainingPlan(
                coach = currentAthleteProfile(),
                title = title,
                discipline = discipline,
                targetLabel = targetLabel,
                workoutDetails = workoutDetails
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun deleteTrainingPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteTrainingPlan(planId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    fun coachUpdateAthletePb(
        targetUid: String,
        best100m: String,
        best200m: String,
        best400m: String,
        bestLongJump: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.coachUpdateAthletePb(
                targetUid = targetUid,
                best100m = best100m,
                best200m = best200m,
                best400m = best400m,
                bestLongJump = bestLongJump
            )
            _isBusy.value = false
            result
                .onSuccess {
                    _toastMessage.value = successMsg
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Error" }
        }
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun Flow<Set<String>>.safeSetState(): StateFlow<Set<String>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing ID set", firestoreError ?: error)
            emit(emptySet())
        }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptySet()
            )

    private companion object {
        const val TAG = "JlsnViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
