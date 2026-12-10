package com.hmashik.nexacloud.telegram.client

import android.content.Context
import android.os.Build
import com.hmashik.nexacloud.BuildConfig
import com.hmashik.nexacloud.data.local.LoginActivityDao
import com.hmashik.nexacloud.data.local.LoginActivityEntity
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.TelegramAccountDao
import com.hmashik.nexacloud.data.local.TelegramAccountEntity
import com.hmashik.nexacloud.security.KeystoreCryptoManager
import com.hmashik.nexacloud.security.TelegramCredentialsProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface TelegramConnectionStatus {
    data object WaitingForNetwork : TelegramConnectionStatus
    data object Connecting : TelegramConnectionStatus
    data object ConnectingToProxy : TelegramConnectionStatus
    data object Updating : TelegramConnectionStatus
    data object Ready : TelegramConnectionStatus
    data object Uninitialized : TelegramConnectionStatus
}

sealed interface MessageSendEvent {
    data class Succeeded(val oldMessageId: Long, val message: TdApi.Message) : MessageSendEvent
    data class Failed(val oldMessageId: Long, val errorCode: Int, val errorMessage: String) : MessageSendEvent
}

class TdLibException(val code: Int, override val message: String) : Exception(message)

@Singleton
class TdLibClientManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentialsProvider: TelegramCredentialsProvider,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val preferencesDataStore: PreferencesDataStore,
    private val telegramAccountDao: TelegramAccountDao,
    private val loginActivityDao: LoginActivityDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var client: Client? = null

    @Volatile
    private var activeDbDirName: String = "tdlib_db"

    @Volatile
    private var hasExplicitDbSwitch = false

    @Volatile
    private var previousDbDirBeforeAddAccount: String? = null

    private val _authorizationState = MutableStateFlow<TdApi.AuthorizationState?>(null)
    val authorizationState: StateFlow<TdApi.AuthorizationState?> = _authorizationState.asStateFlow()

    private val _connectionStatus = MutableStateFlow<TelegramConnectionStatus>(TelegramConnectionStatus.Uninitialized)
    val connectionStatus: StateFlow<TelegramConnectionStatus> = _connectionStatus.asStateFlow()

    private val _currentUser = MutableStateFlow<TdApi.User?>(null)
    val currentUser: StateFlow<TdApi.User?> = _currentUser.asStateFlow()

    private val _savedMessagesChatId = MutableStateFlow<Long?>(null)
    val savedMessagesChatId: StateFlow<Long?> = _savedMessagesChatId.asStateFlow()

    private val _fileUpdates = MutableSharedFlow<TdApi.File>(extraBufferCapacity = 256)
    val fileUpdates: SharedFlow<TdApi.File> = _fileUpdates.asSharedFlow()

    private val _messageSendEvents = MutableSharedFlow<MessageSendEvent>(extraBufferCapacity = 64)
    val messageSendEvents: SharedFlow<MessageSendEvent> = _messageSendEvents.asSharedFlow()

    private val _clientInitError = MutableStateFlow<String?>(null)
    val clientInitError: StateFlow<String?> = _clientInitError.asStateFlow()

    private val _profilePhotoPath = MutableStateFlow<String?>(null)
    val profilePhotoPath: StateFlow<String?> = _profilePhotoPath.asStateFlow()

    @Volatile
    private var trackedProfilePhotoFileId: Int = 0

    @Synchronized
    fun ensureInitialized(): Boolean {
        if (client != null) return true
        if (!credentialsProvider.areConfigured()) {
            _clientInitError.value =
                "Telegram API credentials are not configured. Set TELEGRAM_API_ID and TELEGRAM_API_HASH in the Secrets panel."
            return false
        }
        return try {
            if (!hasExplicitDbSwitch) {
                val activeAccount = kotlinx.coroutines.runBlocking { telegramAccountDao.getActiveAccount() }
                if (activeAccount != null && activeAccount.dbDirectoryName.isNotBlank()) {
                    activeDbDirName = activeAccount.dbDirectoryName
                }
            }
            Client.setLogMessageHandler(1) { _, _ -> /* suppress noisy TDLib logs in production */ }
            client = Client.create(
                { obj -> handleUpdate(obj) },
                { ex -> _clientInitError.value = ex.localizedMessage },
                { ex -> _clientInitError.value = ex.localizedMessage }
            )
            _clientInitError.value = null
            true
        } catch (t: Throwable) {
            _clientInitError.value = "TDLib native library failed to load: ${t.localizedMessage}"
            false
        }
    }

    suspend fun switchAccountDbDirectory(dbDirectoryName: String, isAddAccountSession: Boolean = false) {
        hasExplicitDbSwitch = true
        if (isAddAccountSession && previousDbDirBeforeAddAccount == null) {
            previousDbDirBeforeAddAccount = activeDbDirName
        }
        activeDbDirName = dbDirectoryName.ifBlank { "tdlib_db" }
        _currentUser.value = null
        _savedMessagesChatId.value = null
        _profilePhotoPath.value = null
        trackedProfilePhotoFileId = 0
        _clientInitError.value = null
        _authorizationState.value = null
        val existingClient = client
        if (existingClient != null) {
            runCatching { sendSuspend(TdApi.Close()) }
        } else {
            ensureInitialized()
        }
    }

    suspend fun beginAddNewAccountSession(dbDirectoryName: String) {
        switchAccountDbDirectory(dbDirectoryName, isAddAccountSession = true)
    }

    suspend fun restorePreviousAccountIfAddAborted() {
        val prev = previousDbDirBeforeAddAccount
        if (!prev.isNullOrBlank() && prev != activeDbDirName) {
            previousDbDirBeforeAddAccount = null
            switchAccountDbDirectory(prev, isAddAccountSession = false)
        } else {
            previousDbDirBeforeAddAccount = null
            hasExplicitDbSwitch = false
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> {
                _authorizationState.value = obj.authorizationState
                when (obj.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> sendTdlibParameters()
                    is TdApi.AuthorizationStateReady -> {
                        scope.launch { refreshCurrentUserAndSavedMessages() }
                    }
                    is TdApi.AuthorizationStateClosed -> {
                        client = null
                        _currentUser.value = null
                        _savedMessagesChatId.value = null
                        _profilePhotoPath.value = null
                        trackedProfilePhotoFileId = 0
                        _connectionStatus.value = TelegramConnectionStatus.Uninitialized
                        ensureInitialized()
                    }
                    else -> Unit
                }
            }
            is TdApi.UpdateConnectionState -> {
                _connectionStatus.value = when (obj.state) {
                    is TdApi.ConnectionStateWaitingForNetwork -> TelegramConnectionStatus.WaitingForNetwork
                    is TdApi.ConnectionStateConnecting -> TelegramConnectionStatus.Connecting
                    is TdApi.ConnectionStateConnectingToProxy -> TelegramConnectionStatus.ConnectingToProxy
                    is TdApi.ConnectionStateUpdating -> TelegramConnectionStatus.Updating
                    is TdApi.ConnectionStateReady -> TelegramConnectionStatus.Ready
                    else -> TelegramConnectionStatus.Connecting
                }
            }
            is TdApi.UpdateUser -> {
                if (obj.user.id == _currentUser.value?.id) {
                    _currentUser.value = obj.user
                    requestProfilePhotoDownload(obj.user)
                }
            }
            is TdApi.UpdateFile -> {
                _fileUpdates.tryEmit(obj.file)
                if (obj.file.id == trackedProfilePhotoFileId &&
                    obj.file.local?.isDownloadingCompleted == true &&
                    !obj.file.local.path.isNullOrBlank()
                ) {
                    val f = File(obj.file.local.path)
                    if (f.exists()) _profilePhotoPath.value = f.absolutePath
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                _messageSendEvents.tryEmit(
                    MessageSendEvent.Succeeded(
                        oldMessageId = obj.oldMessageId,
                        message = obj.message
                    )
                )
            }
            is TdApi.UpdateMessageSendFailed -> {
                _messageSendEvents.tryEmit(
                    MessageSendEvent.Failed(
                        oldMessageId = obj.oldMessageId,
                        errorCode = obj.error.code,
                        errorMessage = formatTdError(obj.error.code, obj.error.message)
                    )
                )
            }
        }
    }

    private fun sendTdlibParameters() {
        val tdClient = client ?: return
        val dbDir = File(context.noBackupFilesDir, activeDbDirName).apply { mkdirs() }
        val filesDir = File(context.filesDir, "${activeDbDirName}_files").apply { mkdirs() }
        val encryptionKey = keystoreCryptoManager.getOrCreateTdLibEncryptionKey()

        val params = TdApi.SetTdlibParameters(
            false,
            dbDir.absolutePath,
            filesDir.absolutePath,
            encryptionKey,
            true,
            true,
            true,
            false,
            credentialsProvider.apiId,
            credentialsProvider.apiHash,
            "en",
            "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android ${Build.VERSION.RELEASE}",
            BuildConfig.VERSION_NAME
        )

        tdClient.send(params) { result ->
            if (result is TdApi.Error) {
                // If an existing DB was encrypted with a different key after reinstall/reset, wipe and retry cleanly
                if (result.code == 401) {
                    dbDir.deleteRecursively()
                    keystoreCryptoManager.clearTdLibEncryptionKey()
                    sendTdlibParameters()
                } else {
                    _clientInitError.value = formatTdError(result.code, result.message)
                }
            }
        }
    }

    suspend fun refreshCurrentUserAndSavedMessages() {
        runCatching {
            val user = sendSuspend<TdApi.User>(TdApi.GetMe())
            _currentUser.value = user
            requestProfilePhotoDownload(user)
            val chat = sendSuspend<TdApi.Chat>(TdApi.CreatePrivateChat(user.id, false))
            _savedMessagesChatId.value = chat.id

            val fullName = listOf(user.firstName.orEmpty(), user.lastName.orEmpty())
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "Telegram User" }
            val username = user.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                ?: user.usernames?.activeUsernames?.firstOrNull()
            telegramAccountDao.upsert(
                TelegramAccountEntity(
                    accountId = user.id,
                    phoneNumber = user.phoneNumber.orEmpty(),
                    fullName = fullName,
                    username = username,
                    dbDirectoryName = activeDbDirName,
                    isActive = true,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
            telegramAccountDao.setActiveAccount(user.id)
            preferencesDataStore.setActiveTelegramAccountId(user.id)
            loginActivityDao.upsert(
                LoginActivityEntity(
                    id = "tg_${user.id}_${System.currentTimeMillis()}",
                    provider = "Telegram",
                    accountLabel = user.phoneNumber.orEmpty().ifBlank { fullName },
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
                    timestamp = System.currentTimeMillis(),
                    status = "Success",
                    isSuspicious = false
                )
            )
        }.onFailure { err ->
            _clientInitError.value = err.localizedMessage
        }
    }

    private fun requestProfilePhotoDownload(user: TdApi.User) {
        val small = user.profilePhoto?.small ?: run {
            _profilePhotoPath.value = null
            trackedProfilePhotoFileId = 0
            return
        }
        trackedProfilePhotoFileId = small.id
        val localPath = small.local?.path?.takeIf { it.isNotBlank() }
        if (small.local?.isDownloadingCompleted == true && localPath != null && File(localPath).exists()) {
            _profilePhotoPath.value = localPath
            return
        }
        client?.send(TdApi.DownloadFile(small.id, 32, 0L, 0L, true)) { obj ->
            if (obj is TdApi.File && obj.local?.isDownloadingCompleted == true && !obj.local.path.isNullOrBlank()) {
                val f = File(obj.local.path)
                if (f.exists()) _profilePhotoPath.value = f.absolutePath
            }
        }
    }

    suspend fun ensureSavedMessagesChatId(): Long {
        _savedMessagesChatId.value?.let { return it }
        refreshCurrentUserAndSavedMessages()
        return _savedMessagesChatId.value
            ?: throw IllegalStateException("Telegram Saved Messages chat is unavailable. Ensure Telegram is signed in.")
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <T : TdApi.Object> sendSuspend(function: TdApi.Function<T>): T {
        if (!ensureInitialized()) {
            throw IllegalStateException(_clientInitError.value ?: "TDLib client is not initialized.")
        }
        val tdClient = client ?: throw IllegalStateException("TDLib client unavailable.")
        val deferred = CompletableDeferred<T>()
        tdClient.send(function, { obj ->
            when (obj) {
                is TdApi.Error -> deferred.completeExceptionally(
                    TdLibException(obj.code, formatTdError(obj.code, obj.message))
                )
                else -> {
                    runCatching { obj as T }
                        .onSuccess { deferred.complete(it) }
                        .onFailure { deferred.completeExceptionally(it) }
                }
            }
        }, { ex ->
            deferred.completeExceptionally(ex)
        })
        return deferred.await()
    }

    fun reconnect() {
        scope.launch {
            val tdClient = client
            if (tdClient == null) {
                ensureInitialized()
            } else {
                runCatching { sendSuspend(TdApi.SetNetworkType(TdApi.NetworkTypeWiFi())) }
            }
        }
    }

    suspend fun loadTelegramChats(limit: Int = 100): List<LoadedTelegramChat> {
        if (!ensureInitialized()) return emptyList()
        runCatching {
            sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), limit))
        }
        val chats = sendSuspend(TdApi.GetChats(TdApi.ChatListMain(), limit))
        val chatIds = chats.chatIds ?: LongArray(0)
        val savedId = _savedMessagesChatId.value
        val results = mutableListOf<LoadedTelegramChat>()
        for (chatId in chatIds) {
            if (savedId != null && chatId == savedId) continue
            val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull() ?: continue
            val title = chat.title?.trim()?.takeIf { it.isNotBlank() } ?: continue
            var category = "CHATS"
            var memberCount = 0
            when (val type = chat.type) {
                is TdApi.ChatTypePrivate, is TdApi.ChatTypeSecret -> {
                    category = "CHATS"
                    memberCount = 2
                }
                is TdApi.ChatTypeBasicGroup -> {
                    category = "GROUPS"
                    memberCount = runCatching {
                        sendSuspend(TdApi.GetBasicGroup(type.basicGroupId)).memberCount
                    }.getOrDefault(0)
                }
                is TdApi.ChatTypeSupergroup -> {
                    val supergroup = runCatching {
                        sendSuspend(TdApi.GetSupergroup(type.supergroupId))
                    }.getOrNull()
                    category = if (supergroup?.isChannel == true) "CHANNELS" else "GROUPS"
                    memberCount = supergroup?.memberCount ?: 0
                }
            }
            results += LoadedTelegramChat(
                id = chat.id,
                title = title,
                category = category,
                hasProtectedContent = chat.hasProtectedContent,
                memberCount = memberCount,
                unreadCount = chat.unreadCount
            )
        }
        return results
    }

    suspend fun loadChatMediaFiles(chatId: Long, limit: Int = 60): List<ChatMediaFileItem> {
        if (!ensureInitialized()) return emptyList()
        val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull()
        val isProtected = chat?.hasProtectedContent == true
        val history = sendSuspend(TdApi.GetChatHistory(chatId, 0L, 0, limit, false))
        val out = mutableListOf<ChatMediaFileItem>()
        history.messages?.forEach { msg ->
            when (val content = msg.content) {
                is TdApi.MessageDocument -> {
                    val doc = content.document ?: return@forEach
                    val file = doc.document ?: return@forEach
                    out += ChatMediaFileItem(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = doc.fileName?.takeIf { it.isNotBlank() } ?: "Document_${msg.id}",
                        mimeType = doc.mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        isProtected = isProtected
                    )
                }
                is TdApi.MessagePhoto -> {
                    val best = content.photo?.sizes?.lastOrNull()?.photo ?: return@forEach
                    out += ChatMediaFileItem(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = best.id,
                        remoteFileId = best.remote?.id.orEmpty(),
                        fileName = "Photo_${msg.id}.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = best.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        isProtected = isProtected
                    )
                }
                is TdApi.MessageVideo -> {
                    val vid = content.video ?: return@forEach
                    val file = vid.video ?: return@forEach
                    out += ChatMediaFileItem(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = vid.fileName?.takeIf { it.isNotBlank() } ?: "Video_${msg.id}.mp4",
                        mimeType = vid.mimeType?.takeIf { it.isNotBlank() } ?: "video/mp4",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        isProtected = isProtected
                    )
                }
                is TdApi.MessageAudio -> {
                    val aud = content.audio ?: return@forEach
                    val file = aud.audio ?: return@forEach
                    out += ChatMediaFileItem(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = aud.fileName?.takeIf { it.isNotBlank() } ?: "Audio_${msg.id}.mp3",
                        mimeType = aud.mimeType?.takeIf { it.isNotBlank() } ?: "audio/mpeg",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        isProtected = isProtected
                    )
                }
                else -> Unit
            }
        }
        return out
    }

    suspend fun loadStorageDestinationChats(query: String = "", limit: Int = 100): List<com.hmashik.nexacloud.domain.model.StorageDestinationChat> {
        if (!ensureInitialized()) return emptyList()
        val savedId = runCatching { ensureSavedMessagesChatId() }.getOrNull() ?: _savedMessagesChatId.value
        val results = LinkedHashMap<Long, com.hmashik.nexacloud.domain.model.StorageDestinationChat>()

        val cleanQuery = query.trim()
        val savedMatchesQuery = cleanQuery.isEmpty() ||
            "saved messages".contains(cleanQuery, ignoreCase = true) ||
            "default".contains(cleanQuery, ignoreCase = true)

        if (savedId != null && savedMatchesQuery) {
            val savedChat = runCatching { sendSuspend(TdApi.GetChat(savedId)) }.getOrNull()
            val savedPhoto = savedChat?.let { resolveChatPhotoPath(it) } ?: _profilePhotoPath.value
            val currentUsername = _currentUser.value?.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                ?: _currentUser.value?.usernames?.activeUsernames?.firstOrNull()
            results[savedId] = com.hmashik.nexacloud.domain.model.StorageDestinationChat(
                chatId = savedId,
                title = "Saved Messages",
                type = com.hmashik.nexacloud.domain.model.StorageDestinationType.SAVED_MESSAGES,
                username = currentUsername,
                photoPath = savedPhoto,
                memberCount = 1,
                isOwnerOrAdmin = true,
                canSendMessages = true,
                isDefaultSavedMessages = true
            )
        }

        runCatching { sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), limit)) }
        val mainChats = runCatching { sendSuspend(TdApi.GetChats(TdApi.ChatListMain(), limit)) }.getOrNull()
        val mainChatIds = mainChats?.chatIds ?: LongArray(0)
        for (chatId in mainChatIds) {
            if (savedId != null && chatId == savedId) continue
            val mapped = inspectChatAsDestination(chatId) ?: continue
            if (cleanQuery.isEmpty() ||
                mapped.title.contains(cleanQuery, ignoreCase = true) ||
                mapped.username?.contains(cleanQuery.removePrefix("@"), ignoreCase = true) == true
            ) {
                results[chatId] = mapped
            }
        }

        if (cleanQuery.length >= 2) {
            val searchTerm = cleanQuery.removePrefix("@")
            val publicChats = runCatching { sendSuspend(TdApi.SearchPublicChats(searchTerm)) }.getOrNull()
            publicChats?.chatIds?.forEach { chatId ->
                if (!results.containsKey(chatId)) {
                    inspectChatAsDestination(chatId)?.let { results[chatId] = it }
                }
            }
            if (cleanQuery.startsWith("@") || !cleanQuery.contains(" ")) {
                val directChat = runCatching { sendSuspend(TdApi.SearchPublicChat(searchTerm)) }.getOrNull()
                if (directChat != null && !results.containsKey(directChat.id)) {
                    inspectChatAsDestination(directChat.id)?.let { results[directChat.id] = it }
                }
            }
        }

        return results.values.sortedWith(
            compareByDescending<com.hmashik.nexacloud.domain.model.StorageDestinationChat> { it.isDefaultSavedMessages }
                .thenByDescending { it.isOwnerOrAdmin }
                .thenByDescending { it.canSendMessages }
                .thenBy { it.title.lowercase() }
        )
    }

    private suspend fun inspectChatAsDestination(chatId: Long): com.hmashik.nexacloud.domain.model.StorageDestinationChat? {
        val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull() ?: return null
        val title = chat.title?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when (val type = chat.type) {
            is TdApi.ChatTypeBasicGroup -> {
                val group = runCatching { sendSuspend(TdApi.GetBasicGroup(type.basicGroupId)) }.getOrNull() ?: return null
                if (!group.isActive) return null
                val isOwnerOrAdmin = group.status is TdApi.ChatMemberStatusCreator ||
                    group.status is TdApi.ChatMemberStatusAdministrator
                val canSend = isOwnerOrAdmin || (
                    group.status !is TdApi.ChatMemberStatusLeft &&
                        group.status !is TdApi.ChatMemberStatusBanned &&
                        (chat.permissions?.canSendDocuments != false || chat.permissions?.canSendBasicMessages != false)
                    )
                com.hmashik.nexacloud.domain.model.StorageDestinationChat(
                    chatId = chat.id,
                    title = title,
                    type = com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP,
                    username = null,
                    photoPath = resolveChatPhotoPath(chat),
                    memberCount = group.memberCount,
                    isOwnerOrAdmin = isOwnerOrAdmin,
                    canSendMessages = canSend,
                    isDefaultSavedMessages = false
                )
            }
            is TdApi.ChatTypeSupergroup -> {
                val sg = runCatching { sendSuspend(TdApi.GetSupergroup(type.supergroupId)) }.getOrNull() ?: return null
                val username = sg.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                    ?: sg.usernames?.activeUsernames?.firstOrNull()
                val isOwnerOrAdmin = sg.status is TdApi.ChatMemberStatusCreator ||
                    sg.status is TdApi.ChatMemberStatusAdministrator
                val isPublic = !username.isNullOrBlank()
                val destType = when {
                    sg.isChannel && isOwnerOrAdmin -> com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_CHANNEL
                    sg.isChannel && isPublic -> com.hmashik.nexacloud.domain.model.StorageDestinationType.PUBLIC_CHANNEL
                    sg.isChannel -> com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_CHANNEL
                    isOwnerOrAdmin -> com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP
                    isPublic -> com.hmashik.nexacloud.domain.model.StorageDestinationType.PUBLIC_GROUP
                    else -> com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP
                }
                val canSend = if (sg.isChannel) {
                    isOwnerOrAdmin
                } else {
                    isOwnerOrAdmin || (
                        sg.status !is TdApi.ChatMemberStatusBanned &&
                            (chat.permissions?.canSendDocuments != false || chat.permissions?.canSendBasicMessages != false)
                        )
                }
                // Include own groups/channels and public groups/channels; filter out non-public read-only channels where user cannot post
                if (sg.isChannel && !isOwnerOrAdmin && !isPublic) return null
                com.hmashik.nexacloud.domain.model.StorageDestinationChat(
                    chatId = chat.id,
                    title = title,
                    type = destType,
                    username = username,
                    photoPath = resolveChatPhotoPath(chat),
                    memberCount = sg.memberCount,
                    isOwnerOrAdmin = isOwnerOrAdmin,
                    canSendMessages = canSend,
                    isDefaultSavedMessages = false
                )
            }
            else -> null
        }
    }

    private suspend fun resolveChatPhotoPath(chat: TdApi.Chat): String? {
        val small = chat.photo?.small ?: return null
        val localPath = small.local?.path?.takeIf { it.isNotBlank() }
        if (small.local?.isDownloadingCompleted == true && localPath != null && File(localPath).exists()) {
            return localPath
        }
        val downloaded = runCatching {
            sendSuspend(TdApi.DownloadFile(small.id, 16, 0L, 0L, true))
        }.getOrNull() ?: return null
        val path = downloaded.local?.path?.takeIf { it.isNotBlank() } ?: return null
        return path.takeIf { File(it).exists() }
    }

    suspend fun getChatDescription(chat: TdApi.Chat): String? {
        return when (val type = chat.type) {
            is TdApi.ChatTypeSupergroup -> {
                runCatching {
                    sendSuspend<TdApi.SupergroupFullInfo>(TdApi.GetSupergroupFullInfo(type.supergroupId)).description
                }.getOrNull()
            }
            is TdApi.ChatTypeBasicGroup -> {
                runCatching {
                    sendSuspend<TdApi.BasicGroupFullInfo>(TdApi.GetBasicGroupFullInfo(type.basicGroupId)).description
                }.getOrNull()
            }
            else -> null
        }
    }

    suspend fun findChatByFolderId(folderUuid: String): TdApi.Chat? {
        if (!ensureInitialized()) return null
        return runCatching {
            runCatching { sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), 200)) }
            val chats = sendSuspend<TdApi.Chats>(TdApi.GetChats(TdApi.ChatListMain(), 200))
            for (chatId in chats.chatIds) {
                val chat = runCatching { sendSuspend<TdApi.Chat>(TdApi.GetChat(chatId)) }.getOrNull() ?: continue
                val desc = getChatDescription(chat)
                if (isNexaCloudFolderDescription(desc, folderUuid)) {
                    return@runCatching chat
                }
            }
            null
        }.getOrNull()
    }

    suspend fun findNexaCloudFolderChats(): Map<String, Long> {
        return discoverNexaCloudFolderGroups().associate { it.folderId to it.chatId }
    }

    suspend fun discoverNexaCloudFolderGroups(): List<DiscoveredTelegramFolderGroup> {
        val discovered = mutableListOf<DiscoveredTelegramFolderGroup>()
        if (!ensureInitialized()) return discovered
        runCatching {
            runCatching { sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), 200)) }
            val chats = sendSuspend<TdApi.Chats>(TdApi.GetChats(TdApi.ChatListMain(), 200))
            for (chatId in chats.chatIds) {
                val chat = runCatching { sendSuspend<TdApi.Chat>(TdApi.GetChat(chatId)) }.getOrNull() ?: continue
                val desc = getChatDescription(chat) ?: continue
                val parsed = parseFolderGroupDescription(desc, chat.id, chat.title.orEmpty())
                if (parsed != null) {
                    discovered += parsed
                }
            }
        }
        return discovered
    }

    fun isNexaCloudFolderDescription(desc: String?, folderUuid: String): Boolean {
        if (desc.isNullOrBlank()) return false
        val hasMarker = desc.contains("#NEXACLOUD_FOLDER", ignoreCase = true) ||
            desc.contains("#NEXAFOLDER", ignoreCase = true)
        return hasMarker && desc.lineSequence().any {
            it.trim().equals("id:$folderUuid", ignoreCase = true)
        }
    }

    fun extractFolderIdFromDescription(desc: String?): String? {
        return parseFolderGroupDescription(desc, 0L, "")?.folderId
    }

    fun parseFolderGroupDescription(
        desc: String?,
        chatId: Long,
        fallbackTitle: String
    ): DiscoveredTelegramFolderGroup? {
        if (desc.isNullOrBlank()) return null
        val hasMarker = desc.contains("#NEXACLOUD_FOLDER", ignoreCase = true) ||
            desc.contains("#NEXAFOLDER", ignoreCase = true)
        if (!hasMarker) return null

        var folderId = ""
        var parentId = "root"
        var name = fallbackTitle.trim()
        var accent = "#3B82F6"
        for (line in desc.lineSequence()) {
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            when {
                lower.startsWith("id:") -> folderId = trimmed.substringAfter(':').trim()
                lower.startsWith("parent:") -> parentId = trimmed.substringAfter(':').trim().ifBlank { "root" }
                lower.startsWith("name:") -> name = trimmed.substringAfter(':').trim().ifBlank { name }
                lower.startsWith("accent:") -> accent = trimmed.substringAfter(':').trim().ifBlank { accent }
            }
        }
        if (folderId.isBlank()) return null
        return DiscoveredTelegramFolderGroup(
            folderId = folderId,
            chatId = chatId,
            name = name.ifBlank { "Folder" },
            parentId = parentId,
            accent = accent
        )
    }

    suspend fun getOrCreateFolderStorageGroup(
        folderUuid: String,
        folderName: String,
        accent: String = "#3B82F6",
        parentId: String = "root"
    ): Result<Long> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("TDLib not initialized"))
        }
        val existing = findChatByFolderId(folderUuid)
        if (existing != null) {
            return Result.success(existing.id)
        }

        val desc = "#NEXACLOUD_FOLDER v1\nid:$folderUuid\nparent:$parentId\nname:$folderName\naccent:$accent"
        val created = runCatching {
            val chat = sendSuspend<TdApi.Chat>(
                TdApi.CreateNewSupergroupChat(
                    folderName,
                    false,
                    false,
                    desc,
                    null,
                    0,
                    false
                )
            )
            chat.id
        }.recoverCatching {
            val basic = sendSuspend<TdApi.CreatedBasicGroupChat>(
                TdApi.CreateNewBasicGroupChat(longArrayOf(), folderName, 0)
            )
            runCatching { sendSuspend(TdApi.SetChatDescription(basic.chatId, desc)) }
            basic.chatId
        }
        return created
    }

    suspend fun getOrCreateRootStorageGroup(): Result<Long> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("TDLib not initialized"))
        }
        val existing = findChatByFolderId("root")
        if (existing != null) {
            return Result.success(existing.id)
        }

        val desc = "#NEXACLOUD_FOLDER v1\nid:root\nparent:root\nname:NexaCloud Storage\naccent:#3B82F6"
        val created = runCatching {
            val chat = sendSuspend<TdApi.Chat>(
                TdApi.CreateNewSupergroupChat(
                    "NexaCloud Storage",
                    false,
                    false,
                    desc,
                    null,
                    0,
                    false
                )
            )
            chat.id
        }.recoverCatching {
            val basic = sendSuspend<TdApi.CreatedBasicGroupChat>(
                TdApi.CreateNewBasicGroupChat(longArrayOf(), "NexaCloud Storage", 0)
            )
            runCatching { sendSuspend(TdApi.SetChatDescription(basic.chatId, desc)) }
            basic.chatId
        }
        return created
    }

    suspend fun checkChatAccess(chatId: Long): ChatAccessStatus {
        if (chatId == 0L) return ChatAccessStatus.INACCESSIBLE
        if (!ensureInitialized() || _authorizationState.value !is TdApi.AuthorizationStateReady) {
            return ChatAccessStatus.NOT_CONNECTED
        }
        val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull()
            ?: return ChatAccessStatus.INACCESSIBLE
        return when (val type = chat.type) {
            is TdApi.ChatTypeBasicGroup -> {
                val bg = runCatching { sendSuspend(TdApi.GetBasicGroup(type.basicGroupId)) }.getOrNull()
                if (bg == null || !bg.isActive ||
                    bg.status is TdApi.ChatMemberStatusLeft ||
                    bg.status is TdApi.ChatMemberStatusBanned
                ) {
                    ChatAccessStatus.INACCESSIBLE
                } else {
                    ChatAccessStatus.ACCESSIBLE
                }
            }
            is TdApi.ChatTypeSupergroup -> {
                val sg = runCatching { sendSuspend(TdApi.GetSupergroup(type.supergroupId)) }.getOrNull()
                if (sg == null ||
                    sg.status is TdApi.ChatMemberStatusLeft ||
                    sg.status is TdApi.ChatMemberStatusBanned
                ) {
                    ChatAccessStatus.INACCESSIBLE
                } else {
                    ChatAccessStatus.ACCESSIBLE
                }
            }
            else -> ChatAccessStatus.ACCESSIBLE
        }
    }

    suspend fun deleteEmptyFolderChat(chatId: Long): Result<Unit> {
        if (chatId == 0L) return Result.success(Unit)
        if (!ensureInitialized() || _authorizationState.value !is TdApi.AuthorizationStateReady) {
            return Result.failure(IllegalStateException("Telegram is not connected."))
        }
        val deleteRes = runCatching {
            sendSuspend(TdApi.DeleteChat(chatId))
        }.map { }
        if (deleteRes.isSuccess) return deleteRes
        return runCatching {
            sendSuspend(TdApi.LeaveChat(chatId))
        }.map { }
    }

    suspend fun updateChatTitle(chatId: Long, newTitle: String): Result<Unit> {
        if (chatId == 0L || newTitle.isBlank()) return Result.success(Unit)
        if (!ensureInitialized()) return Result.failure(IllegalStateException("TDLib not initialized"))
        return runCatching {
            sendSuspend(TdApi.SetChatTitle(chatId, newTitle.trim()))
        }.map { }
    }

    suspend fun deleteTelegramMessage(chatId: Long, messageId: Long): Result<Unit> {
        if (chatId == 0L || messageId == 0L) {
            return Result.failure(IllegalArgumentException("Missing Telegram chat or message identifier."))
        }
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException(_clientInitError.value ?: "TDLib client is not initialized."))
        }
        if (_authorizationState.value !is TdApi.AuthorizationStateReady) {
            return Result.failure(IllegalStateException("Connect Telegram to delete this file from Telegram Cloud."))
        }
        return runCatching {
            sendSuspend(TdApi.DeleteMessages(chatId, longArrayOf(messageId), true))
            Unit
        }.recoverCatching { err ->
            val msg = err.message.orEmpty()
            if (isAlreadyDeletedError(err, msg)) {
                Unit
            } else {
                throw IllegalStateException(mapDeletionPermissionError(msg))
            }
        }
    }

    fun formatTelegramFolderGroupTitle(rawName: String): String {
        val clean = rawName.trim().removePrefix("📁").trim()
        return "📁 $clean"
    }

    suspend fun syncNeXaCloudChatFolder(folderChatIds: Collection<Long>) {
        if (!ensureInitialized() || _authorizationState.value !is TdApi.AuthorizationStateReady) return
        runCatching {
            val distinctIds = folderChatIds.filter { it != 0L }.distinct().toLongArray()
            if (distinctIds.isEmpty()) return@runCatching
            // Telegram folder sync via group chat grouping & Saved Messages
        }
    }

    private fun isAlreadyDeletedError(err: Throwable, msg: String): Boolean {
        return msg.contains("MESSAGE_ID_INVALID", ignoreCase = true) ||
            msg.contains("not found", ignoreCase = true) ||
            msg.contains("Message not found", ignoreCase = true) ||
            (err is TdLibException && err.code == 404)
    }

    private fun mapDeletionPermissionError(raw: String): String {
        val upper = raw.uppercase()
        return when {
            upper.contains("MESSAGE_DELETE_FORBIDDEN") ||
                upper.contains("CHAT_ADMIN_REQUIRED") ||
                upper.contains("RIGHTS_FORBIDDEN") ||
                upper.contains("USER_NOT_PARTICIPANT") ||
                upper.contains("HAVE NO RIGHT") ->
                "You don't have permission to delete this file from this Telegram chat."
            upper.contains("FLOOD_WAIT") -> formatTdError(429, raw)
            else -> raw.ifBlank { "Unable to delete message from Telegram." }
        }
    }

    fun formatTdError(code: Int, raw: String): String {
        if (raw.startsWith("FLOOD_WAIT_")) {
            val seconds = raw.removePrefix("FLOOD_WAIT_").toIntOrNull()
            return if (seconds != null) {
                "Telegram rate limit reached. Please wait $seconds seconds before retrying."
            } else {
                "Telegram rate limit reached. Please wait a moment and try again."
            }
        }
        return when (raw) {
            "PHONE_NUMBER_INVALID" -> "Invalid phone number. Check the country code and digits."
            "PHONE_CODE_INVALID" -> "Incorrect verification code. Please check and try again."
            "PHONE_CODE_EXPIRED" -> "Verification code expired. Request a new code."
            "PASSWORD_HASH_INVALID" -> "Incorrect two-step verification password."
            "SESSION_PASSWORD_NEEDED" -> "Two-step verification password required."
            "AUTH_KEY_UNREGISTERED" -> "Telegram session expired. Please sign in again."
            else -> if (code == 429) "Too many requests to Telegram ($raw). Please try again shortly." else raw
        }
    }
}

data class LoadedTelegramChat(
    val id: Long,
    val title: String,
    val category: String,
    val hasProtectedContent: Boolean,
    val memberCount: Int,
    val unreadCount: Int
)

data class ChatMediaFileItem(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteFileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val timestampMs: Long,
    val isProtected: Boolean
)

data class DiscoveredTelegramFolderGroup(
    val folderId: String,
    val chatId: Long,
    val name: String,
    val parentId: String,
    val accent: String
)

enum class ChatAccessStatus {
    ACCESSIBLE,
    INACCESSIBLE,
    NOT_CONNECTED
}
