package com.hmashik.nexacloud.telegram.client

import android.content.Context
import android.os.Build
import com.hmashik.nexacloud.BuildConfig
import com.hmashik.nexacloud.data.local.LoginActivityDao
import com.hmashik.nexacloud.data.local.LoginActivityEntity
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.TelegramAccountDao
import com.hmashik.nexacloud.data.local.TelegramAccountEntity
import com.hmashik.nexacloud.data.repository.AccountSessionIsolationManager
import com.hmashik.nexacloud.security.KeystoreCryptoManager
import com.hmashik.nexacloud.security.TelegramCredentialsProvider
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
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
    data class Failed(
        val oldMessageId: Long,
        val errorCode: Int,
        val errorMessage: String,
        val rawErrorMessage: String = errorMessage
    ) : MessageSendEvent
}

class TdLibException(
    val code: Int,
    override val message: String,
    val rawMessage: String = message
) : Exception(message)

@Singleton
class TdLibClientManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val credentialsProvider: TelegramCredentialsProvider,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val preferencesDataStore: PreferencesDataStore,
    private val telegramAccountDao: TelegramAccountDao,
    private val loginActivityDao: LoginActivityDao,
    private val accountSessionIsolationManager: AccountSessionIsolationManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val clientCounter = AtomicLong(1L)

    @Volatile
    private var activeClientId: Long = 0L

    @Volatile
    private var client: Client? = null

    @Volatile
    private var activeDbDirName: String = "tdlib_db"

    @Volatile
    private var hasExplicitDbSwitch = false

    // Dedicated Add-Account Staging Client (Never closes active account session!)
    @Volatile
    private var addAccountClient: Client? = null

    @Volatile
    private var addAccountClientId: Long = 0L

    @Volatile
    private var addAccountDbDirName: String = ""

    val isAddAccountInProgress = MutableStateFlow(false)
    val addAccountAuthState = MutableStateFlow<TdApi.AuthorizationState?>(null)
    val addAccountUser = MutableStateFlow<TdApi.User?>(null)

    private val _authorizationState = MutableStateFlow<TdApi.AuthorizationState?>(null)
    val authorizationState: StateFlow<TdApi.AuthorizationState?> = _authorizationState.asStateFlow()

    val effectiveAuthorizationState: StateFlow<TdApi.AuthorizationState?> = combine(
        isAddAccountInProgress,
        addAccountAuthState,
        _authorizationState
    ) { inAddAccount, addState, activeState ->
        if (inAddAccount) addState else activeState
    }.stateIn(scope, SharingStarted.Eagerly, null)

    private val _connectionStatus = MutableStateFlow<TelegramConnectionStatus>(TelegramConnectionStatus.Uninitialized)
    val connectionStatus: StateFlow<TelegramConnectionStatus> = _connectionStatus.asStateFlow()

    private val _currentUser = MutableStateFlow<TdApi.User?>(null)
    val currentUser: StateFlow<TdApi.User?> = _currentUser.asStateFlow()

    val effectiveCurrentUser: StateFlow<TdApi.User?> = combine(
        isAddAccountInProgress,
        addAccountUser,
        _currentUser
    ) { inAddAccount, addUser, activeUser ->
        if (inAddAccount) addUser else activeUser
    }.stateIn(scope, SharingStarted.Eagerly, null)

    private val _savedMessagesChatId = MutableStateFlow<Long?>(null)
    val savedMessagesChatId: StateFlow<Long?> = _savedMessagesChatId.asStateFlow()

    private val _fileUpdates = MutableSharedFlow<TdApi.File>(
        extraBufferCapacity = 2048,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val fileUpdates: SharedFlow<TdApi.File> = _fileUpdates.asSharedFlow()

    private val fileUpdateChannels = ConcurrentHashMap<Int, java.util.concurrent.CopyOnWriteArrayList<Channel<TdApi.File>>>()
    private val recentTdLibLogLock = Any()
    private val recentTdLibErrorLogs = ArrayDeque<String>(200)

    private val _accountActivatedEvents = MutableSharedFlow<Long>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val accountActivatedEvents: SharedFlow<Long> = _accountActivatedEvents.asSharedFlow()

    private val _messageSendEvents = MutableSharedFlow<MessageSendEvent>(extraBufferCapacity = 256)
    val messageSendEvents: SharedFlow<MessageSendEvent> = _messageSendEvents.asSharedFlow()

    private val _clientInitError = MutableStateFlow<String?>(null)
    val clientInitError: StateFlow<String?> = _clientInitError.asStateFlow()

    private val _profilePhotoPath = MutableStateFlow<String?>(null)
    val profilePhotoPath: StateFlow<String?> = _profilePhotoPath.asStateFlow()

    @Volatile
    private var trackedProfilePhotoFileId: Int = 0

    private val rootGroupMutex = Mutex()
    private val folderGroupMutex = Mutex()
    private val folderChatCache = ConcurrentHashMap<String, Long>()
    private val _chatFolders = MutableStateFlow<List<TdApi.ChatFolderInfo>>(emptyList())

    fun registerFileChannel(fileId: Int): Channel<TdApi.File> {
        val ch = Channel<TdApi.File>(Channel.CONFLATED)
        val list = fileUpdateChannels.computeIfAbsent(fileId) {
            java.util.concurrent.CopyOnWriteArrayList()
        }
        list.add(ch)
        return ch
    }

    fun unregisterFileChannel(fileId: Int, channel: Channel<TdApi.File>? = null) {
        if (channel == null) {
            val removed = fileUpdateChannels.remove(fileId)
            removed?.forEach { it.close() }
        } else {
            fileUpdateChannels[fileId]?.let { list ->
                list.remove(channel)
                if (list.isEmpty()) {
                    fileUpdateChannels.remove(fileId, list)
                }
            }
            channel.close()
        }
    }

    fun getRecentTdLibDiagnosticLogs(): List<String> = synchronized(recentTdLibLogLock) {
        recentTdLibErrorLogs.toList()
    }

    private fun installTdLibLogHandler() {
        runCatching {
            Client.setLogMessageHandler(2) { verbosity, message ->
                if (!message.isNullOrBlank() && (verbosity <= 1 ||
                        message.contains("upload", ignoreCase = true) ||
                        message.contains("error", ignoreCase = true) ||
                        message.contains("fail", ignoreCase = true) ||
                        message.contains("flood", ignoreCase = true) ||
                        message.contains("timeout", ignoreCase = true) ||
                        message.contains("network", ignoreCase = true) ||
                        message.contains("file", ignoreCase = true))
                ) {
                    val timeFmt = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }.format(java.util.Date())
                    synchronized(recentTdLibLogLock) {
                        if (recentTdLibErrorLogs.size >= 200) {
                            recentTdLibErrorLogs.removeFirst()
                        }
                        recentTdLibErrorLogs.addLast("[$timeFmt UTC][v$verbosity] ${message.trim().take(320)}")
                    }
                }
            }
        }
    }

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
            installTdLibLogHandler()
            val newClientId = clientCounter.incrementAndGet()
            activeClientId = newClientId
            client = Client.create(
                { obj -> handleActiveUpdate(newClientId, obj) },
                { ex -> if (activeClientId == newClientId) _clientInitError.value = ex.localizedMessage },
                { ex -> if (activeClientId == newClientId) _clientInitError.value = ex.localizedMessage }
            )
            _clientInitError.value = null
            true
        } catch (t: Throwable) {
            _clientInitError.value = "TDLib native library failed to load: ${t.localizedMessage}"
            false
        }
    }

    suspend fun switchAccountDbDirectory(dbDirectoryName: String, isAddAccountSession: Boolean = false) {
        if (isAddAccountSession) {
            beginAddNewAccountSession(dbDirectoryName)
            return
        }
        hasExplicitDbSwitch = true
        activeDbDirName = dbDirectoryName.ifBlank { "tdlib_db" }
        _currentUser.value = null
        _savedMessagesChatId.value = null
        _profilePhotoPath.value = null
        trackedProfilePhotoFileId = 0
        folderChatCache.clear()
        _chatFolders.value = emptyList()
        fileUpdateChannels.values.forEach { list -> list.forEach { it.close() } }
        fileUpdateChannels.clear()
        _connectionStatus.value = TelegramConnectionStatus.Uninitialized
        _clientInitError.value = null
        _authorizationState.value = null

        val oldClient = client
        client = null
        val newClientId = clientCounter.incrementAndGet()
        activeClientId = newClientId

        if (oldClient != null) {
            runCatching { oldClient.send(TdApi.Close()) { } }
            kotlinx.coroutines.delay(100L)
        }

        try {
            installTdLibLogHandler()
            client = Client.create(
                { obj -> handleActiveUpdate(newClientId, obj) },
                { ex -> if (activeClientId == newClientId) _clientInitError.value = ex.localizedMessage },
                { ex -> if (activeClientId == newClientId) _clientInitError.value = ex.localizedMessage }
            )
        } catch (t: Throwable) {
            _clientInitError.value = t.localizedMessage
        }
    }

    suspend fun beginAddNewAccountSession(dbDirectoryName: String) {
        val oldAuth = addAccountClient
        if (oldAuth != null) {
            runCatching { oldAuth.send(TdApi.Close()) { } }
        }
        val newAuthId = clientCounter.incrementAndGet()
        addAccountClientId = newAuthId
        addAccountDbDirName = dbDirectoryName.ifBlank { "tdlib_db_acct_${System.currentTimeMillis()}" }
        addAccountAuthState.value = null
        addAccountUser.value = null
        isAddAccountInProgress.value = true

        try {
            installTdLibLogHandler()
            addAccountClient = Client.create(
                { obj -> handleAddAccountUpdate(newAuthId, obj) },
                { ex -> if (addAccountClientId == newAuthId) _clientInitError.value = ex.localizedMessage },
                { ex -> if (addAccountClientId == newAuthId) _clientInitError.value = ex.localizedMessage }
            )
        } catch (t: Throwable) {
            _clientInitError.value = t.localizedMessage
        }
    }

    suspend fun restorePreviousAccountIfAddAborted() {
        cancelAddAccountSession()
    }

    fun cancelAddAccountSession() {
        val authCl = addAccountClient
        if (authCl != null) {
            runCatching { authCl.send(TdApi.Close()) { } }
        }
        addAccountClient = null
        addAccountAuthState.value = null
        addAccountUser.value = null
        isAddAccountInProgress.value = false
    }

    fun deleteAccountFiles(dirName: String) {
        if (dirName.isNotBlank() && dirName != "tdlib_db") {
            runCatching {
                File(context.noBackupFilesDir, dirName).deleteRecursively()
                File(context.filesDir, "${dirName}_files").deleteRecursively()
            }
        }
    }

    private fun handleActiveUpdate(clientId: Long, obj: TdApi.Object) {
        if (clientId != activeClientId) {
            // Drop updates from outdated or closing clients!
            return
        }
        when (obj) {
            is TdApi.UpdateAuthorizationState -> {
                _authorizationState.value = obj.authorizationState
                when (obj.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> sendTdlibParameters(client, activeDbDirName)
                    is TdApi.AuthorizationStateReady -> {
                        scope.launch { refreshCurrentUserAndSavedMessages() }
                    }
                    is TdApi.AuthorizationStateClosed -> {
                        if (clientId == activeClientId) {
                            client = null
                            _currentUser.value = null
                            _savedMessagesChatId.value = null
                            _profilePhotoPath.value = null
                            trackedProfilePhotoFileId = 0
                            folderChatCache.clear()
                            _connectionStatus.value = TelegramConnectionStatus.Uninitialized
                            if (!hasExplicitDbSwitch) {
                                ensureInitialized()
                            }
                        }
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
                fileUpdateChannels[obj.file.id]?.forEach { it.trySend(obj.file) }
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
            is TdApi.UpdateChatFolders -> {
                _chatFolders.value = obj.chatFolders?.toList().orEmpty()
            }
            is TdApi.UpdateMessageSendFailed -> {
                val rawErr = obj.error?.message.orEmpty()
                val errCode = obj.error?.code ?: 0
                _messageSendEvents.tryEmit(
                    MessageSendEvent.Failed(
                        oldMessageId = obj.oldMessageId,
                        errorCode = errCode,
                        errorMessage = formatTdError(errCode, rawErr),
                        rawErrorMessage = rawErr
                    )
                )
            }
        }
    }

    private fun handleAddAccountUpdate(authClientId: Long, obj: TdApi.Object) {
        if (authClientId != addAccountClientId) return
        when (obj) {
            is TdApi.UpdateAuthorizationState -> {
                addAccountAuthState.value = obj.authorizationState
                when (obj.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> {
                        sendTdlibParameters(addAccountClient, addAccountDbDirName)
                    }
                    is TdApi.AuthorizationStateReady -> {
                        scope.launch { onAddAccountCompletedSuccessfully() }
                    }
                    is TdApi.AuthorizationStateClosed -> {
                        if (authClientId == addAccountClientId) {
                            addAccountClient = null
                            addAccountAuthState.value = null
                            addAccountUser.value = null
                        }
                    }
                    else -> Unit
                }
            }
            is TdApi.UpdateUser -> {
                if (obj.user.id == addAccountUser.value?.id) {
                    addAccountUser.value = obj.user
                }
            }
        }
    }

    private suspend fun onAddAccountCompletedSuccessfully() {
        val authCl = addAccountClient ?: return
        runCatching {
            val user = sendAddAccountSuspend<TdApi.User>(TdApi.GetMe())
            addAccountUser.value = user
            val fullName = listOf(user.firstName.orEmpty(), user.lastName.orEmpty())
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "Telegram User" }
            val username = user.usernames?.editableUsername?.takeIf { it.isNotBlank() }
                ?: user.usernames?.activeUsernames?.firstOrNull()

            val accountEntity = TelegramAccountEntity(
                accountId = user.id,
                phoneNumber = user.phoneNumber.orEmpty(),
                fullName = fullName,
                username = username,
                dbDirectoryName = addAccountDbDirName,
                isActive = true,
                lastUsedAt = System.currentTimeMillis()
            )
            val previousAccountId = _currentUser.value?.id ?: 0L
            accountSessionIsolationManager.switchToAccountCatalog(
                targetAccountId = user.id,
                previousAccountIdHint = previousAccountId
            )

            telegramAccountDao.upsert(accountEntity)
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

            // Close old active client cleanly
            val oldActiveClient = client
            if (oldActiveClient != null) {
                runCatching { oldActiveClient.send(TdApi.Close()) { } }
            }

            folderChatCache.clear()
            _chatFolders.value = emptyList()
            fileUpdateChannels.values.forEach { list -> list.forEach { it.close() } }
            fileUpdateChannels.clear()

            // Promote addAccountClient to activeClient!
            activeDbDirName = addAccountDbDirName
            activeClientId = addAccountClientId
            client = authCl
            _currentUser.value = user
            _authorizationState.value = TdApi.AuthorizationStateReady()
            addAccountClient = null
            isAddAccountInProgress.value = false

            requestProfilePhotoDownload(user)
            val chat = sendSuspend<TdApi.Chat>(TdApi.CreatePrivateChat(user.id, false))
            _savedMessagesChatId.value = chat.id
            _accountActivatedEvents.tryEmit(user.id)
        }.onFailure { err ->
            _clientInitError.value = err.localizedMessage
        }
    }

    private fun sendTdlibParameters(targetClient: Client?, dirName: String) {
        val tdClient = targetClient ?: return
        val dbDir = File(context.noBackupFilesDir, dirName).apply { mkdirs() }
        val filesDir = File(context.filesDir, "${dirName}_files").apply { mkdirs() }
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
                _clientInitError.value = formatTdError(result.code, result.message)
            }
        }
    }

    suspend fun refreshCurrentUserAndSavedMessages() {
        runCatching {
            val user = sendSuspend<TdApi.User>(TdApi.GetMe())
            accountSessionIsolationManager.switchToAccountCatalog(targetAccountId = user.id)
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
            _accountActivatedEvents.tryEmit(user.id)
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

    suspend fun isCurrentUserPremium(): Boolean {
        _currentUser.value?.let { return it.isPremium }
        if (!ensureInitialized()) return false
        val me = runCatching { sendSuspend(TdApi.GetMe()) }.getOrNull() ?: return false
        _currentUser.value = me
        return me.isPremium
    }

    suspend fun findUploadedFileMessageInChat(chatId: Long, fileUuid: String): TdApi.Message? {
        if (chatId == 0L || fileUuid.isBlank() || !ensureInitialized()) return null
        val messages = runCatching {
            sendSuspend(TdApi.GetChatHistory(chatId, 0L, 0, 30, false)).messages
        }.getOrNull() ?: return null
        val needle = "id:$fileUuid"
        return messages.firstOrNull { msg ->
            msg.sendingState == null && msg.id != 0L && extractCaptionText(msg).contains(needle, ignoreCase = true)
        }
    }

    private fun extractCaptionText(message: TdApi.Message): String {
        return when (val content = message.content) {
            is TdApi.MessageDocument -> content.caption?.text.orEmpty()
            is TdApi.MessageVideo -> content.caption?.text.orEmpty()
            is TdApi.MessageAudio -> content.caption?.text.orEmpty()
            is TdApi.MessagePhoto -> content.caption?.text.orEmpty()
            is TdApi.MessageText -> content.text?.text.orEmpty()
            else -> ""
        }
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
                is TdApi.Error -> {
                    val rawMsg = obj.message.orEmpty()
                    deferred.completeExceptionally(
                        TdLibException(obj.code, formatTdError(obj.code, rawMsg), rawMsg)
                    )
                }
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

    @Suppress("UNCHECKED_CAST")
    suspend fun <T : TdApi.Object> sendAuthSuspend(function: TdApi.Function<T>): T {
        val tdClient = if (isAddAccountInProgress.value) addAccountClient else client
        if (tdClient == null) {
            ensureInitialized()
        }
        val targetClient = (if (isAddAccountInProgress.value) addAccountClient else client)
            ?: throw IllegalStateException("Telegram authentication client unavailable.")
        val deferred = CompletableDeferred<T>()
        targetClient.send(function, { obj ->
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

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : TdApi.Object> sendAddAccountSuspend(function: TdApi.Function<T>): T {
        val tdClient = addAccountClient ?: throw IllegalStateException("Add account client unavailable.")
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

    suspend fun loadAllMainChatIds(maxChats: Int = 500, includeNexaSearch: Boolean = true): List<Long> {
        if (!ensureInitialized()) return emptyList()
        val cap = maxChats.coerceAtLeast(100)
        var lastCount = -1
        repeat(12) {
            val loadRes = runCatching { sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), 100)) }
            if (loadRes.isFailure) return@repeat
            val countNow = runCatching {
                sendSuspend(TdApi.GetChats(TdApi.ChatListMain(), cap)).chatIds?.size ?: 0
            }.getOrDefault(0)
            if (countNow >= cap || countNow == lastCount) return@repeat
            lastCount = countNow
        }
        val mainIds = runCatching {
            sendSuspend(TdApi.GetChats(TdApi.ChatListMain(), cap)).chatIds?.toList().orEmpty()
        }.getOrDefault(emptyList())
        if (!includeNexaSearch) return mainIds.distinct()
        val nexaSearchIds = runCatching {
            sendSuspend<TdApi.Chats>(TdApi.SearchChats("Nexa", 100)).chatIds?.toList().orEmpty()
        }.getOrDefault(emptyList())
        return (mainIds + nexaSearchIds).distinct()
    }

    suspend fun loadTelegramChats(limit: Int = 300): List<LoadedTelegramChat> {
        if (!ensureInitialized()) return emptyList()
        val chatIds = loadAllMainChatIds(maxChats = limit.coerceAtLeast(100), includeNexaSearch = false)
        val savedId = _savedMessagesChatId.value
        val semaphore = Semaphore(10)
        return coroutineScope {
            chatIds.filter { savedId == null || it != savedId }
                .map { chatId ->
                    async {
                        semaphore.withPermit {
                            val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull() ?: return@withPermit null
                            val title = chat.title?.trim()?.takeIf { it.isNotBlank() } ?: return@withPermit null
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
                            LoadedTelegramChat(
                                id = chat.id,
                                title = title,
                                category = category,
                                hasProtectedContent = chat.hasProtectedContent,
                                memberCount = memberCount,
                                unreadCount = chat.unreadCount
                            )
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
    }

    suspend fun loadChatMediaFiles(chatId: Long, limit: Int = 0): List<ChatMediaFileItem> {
        if (!ensureInitialized()) return emptyList()
        val chat = runCatching { sendSuspend(TdApi.GetChat(chatId)) }.getOrNull()
        val isProtected = chat?.hasProtectedContent == true
        val rawMessages = TelegramDownloadService.paginateChatHistory(
            maxMessages = limit,
            fetchPage = { fromMessageId, pageSize ->
                try {
                    sendSuspend(TdApi.GetChatHistory(chatId, fromMessageId, 0, pageSize, false))
                } catch (e: TdLibException) {
                    if (e.code == 429 || e.message.contains("FLOOD_WAIT", ignoreCase = true) || e.message.contains("rate limit", ignoreCase = true)) {
                        throw e
                    }
                    null
                }
            }
        )
        val out = mutableListOf<ChatMediaFileItem>()
        rawMessages.forEach { msg ->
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
        val semaphore = Semaphore(10)
        val mainMapped = coroutineScope {
            mainChatIds.filter { savedId == null || it != savedId }
                .map { chatId ->
                    async {
                        semaphore.withPermit {
                            val mapped = inspectChatAsDestination(chatId) ?: return@withPermit null
                            if (cleanQuery.isEmpty() ||
                                mapped.title.contains(cleanQuery, ignoreCase = true) ||
                                mapped.username?.contains(cleanQuery.removePrefix("@"), ignoreCase = true) == true
                            ) {
                                chatId to mapped
                            } else {
                                null
                            }
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
        }
        mainMapped.forEach { (id, mapped) -> results[id] = mapped }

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
        folderChatCache[folderUuid]?.let { cachedId ->
            val chat = runCatching { sendSuspend(TdApi.GetChat(cachedId)) }.getOrNull()
            if (chat != null) return chat else folderChatCache.remove(folderUuid)
        }
        return runCatching {
            val chatIdsList = loadAllMainChatIds(maxChats = 500, includeNexaSearch = true)
            val semaphore = Semaphore(15)
            val matched = coroutineScope {
                chatIdsList.map { chatId ->
                    async {
                        semaphore.withPermit {
                            val chat = runCatching { sendSuspend<TdApi.Chat>(TdApi.GetChat(chatId)) }.getOrNull() ?: return@withPermit null
                            if (chat.type !is TdApi.ChatTypeSupergroup && chat.type !is TdApi.ChatTypeBasicGroup) {
                                return@withPermit null
                            }
                            val desc = getChatDescription(chat)
                            if (isNexaCloudFolderDescription(desc, folderUuid)) chat else null
                        }
                    }
                }.awaitAll().firstOrNull { it != null }
            }
            if (matched != null) {
                folderChatCache[folderUuid] = matched.id
            }
            matched
        }.getOrNull()
    }

    suspend fun findNexaCloudFolderChats(): Map<String, Long> {
        return discoverNexaCloudFolderGroups().associate { it.folderId to it.chatId }
    }

    suspend fun discoverNexaCloudFolderGroups(): List<DiscoveredTelegramFolderGroup> {
        if (!ensureInitialized()) return emptyList()
        return runCatching {
            val chatIdsList = loadAllMainChatIds(maxChats = 500, includeNexaSearch = true)
            val semaphore = Semaphore(15)
            val discovered = coroutineScope {
                chatIdsList.map { chatId ->
                    async {
                        semaphore.withPermit {
                            val chat = runCatching { sendSuspend<TdApi.Chat>(TdApi.GetChat(chatId)) }.getOrNull() ?: return@withPermit null
                            if (chat.type !is TdApi.ChatTypeSupergroup && chat.type !is TdApi.ChatTypeBasicGroup) {
                                return@withPermit null
                            }
                            val desc = getChatDescription(chat) ?: return@withPermit null
                            parseFolderGroupDescription(desc, chat.id, chat.title.orEmpty())
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            discovered.forEach { folderChatCache[it.folderId] = it.chatId }
            discovered.distinctBy { it.folderId }
        }.getOrDefault(emptyList())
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
        var name = cleanFolderDisplayName(fallbackTitle)
        var accent = "#3B82F6"
        for (line in desc.lineSequence()) {
            val trimmed = line.trim()
            val lower = trimmed.lowercase()
            when {
                lower.startsWith("id:") -> folderId = trimmed.substringAfter(':').trim()
                lower.startsWith("parent:") -> parentId = trimmed.substringAfter(':').trim().ifBlank { "root" }
                lower.startsWith("name:") -> {
                    val candidate = cleanFolderDisplayName(trimmed.substringAfter(':').trim())
                    if (candidate.isNotBlank()) name = candidate
                }
                lower.startsWith("accent:") -> accent = trimmed.substringAfter(':').trim().ifBlank { accent }
            }
        }
        if (folderId.isBlank()) return null
        return DiscoveredTelegramFolderGroup(
            folderId = folderId,
            chatId = chatId,
            name = cleanFolderDisplayName(name).ifBlank { "Folder" },
            parentId = parentId,
            accent = accent
        )
    }

    suspend fun getOrCreateFolderStorageGroup(
        folderUuid: String,
        folderName: String,
        accent: String = "#3B82F6",
        parentId: String = "root",
        customPhotoPath: String? = null
    ): Result<Long> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("TDLib not initialized"))
        }
        folderChatCache[folderUuid]?.takeIf { it != 0L }?.let { cachedId ->
            if (checkChatAccess(cachedId) != ChatAccessStatus.INACCESSIBLE) {
                if (!customPhotoPath.isNullOrBlank()) {
                    runCatching { applyGroupPhoto(cachedId, customPhotoPath) }
                }
                return Result.success(cachedId)
            } else {
                folderChatCache.remove(folderUuid)
            }
        }

        return folderGroupMutex.withLock {
            folderChatCache[folderUuid]?.takeIf { it != 0L }?.let { cachedId ->
                if (checkChatAccess(cachedId) != ChatAccessStatus.INACCESSIBLE) {
                    if (!customPhotoPath.isNullOrBlank()) {
                        runCatching { applyGroupPhoto(cachedId, customPhotoPath) }
                    }
                    return@withLock Result.success(cachedId)
                } else {
                    folderChatCache.remove(folderUuid)
                }
            }

            val existing = findChatByFolderId(folderUuid)
            if (existing != null) {
                folderChatCache[folderUuid] = existing.id
                if (!customPhotoPath.isNullOrBlank()) {
                    runCatching { applyGroupPhoto(existing.id, customPhotoPath) }
                }
                return@withLock Result.success(existing.id)
            }

            val cleanName = cleanFolderDisplayName(folderName).ifBlank { "Folder" }
            val telegramTitle = formatTelegramFolderGroupTitle(cleanName)
            val desc = "#NEXACLOUD_FOLDER v1\nid:$folderUuid\nparent:$parentId\nname:$cleanName\naccent:$accent"
            val created = runCatching {
                val chat = sendSuspend<TdApi.Chat>(
                    TdApi.CreateNewSupergroupChat(
                        telegramTitle,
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
                    TdApi.CreateNewBasicGroupChat(longArrayOf(), telegramTitle, 0)
                )
                runCatching { sendSuspend(TdApi.SetChatDescription(basic.chatId, desc)) }
                basic.chatId
            }
            created.onSuccess { chatId ->
                folderChatCache[folderUuid] = chatId
                runCatching { applyGroupPhoto(chatId, customPhotoPath) }
            }
            created
        }
    }

    suspend fun getOrCreateRootStorageGroup(): Result<Long> {
        if (!ensureInitialized()) {
            return Result.failure(IllegalStateException("TDLib not initialized"))
        }
        folderChatCache["root"]?.takeIf { it != 0L }?.let { cachedId ->
            if (checkChatAccess(cachedId) != ChatAccessStatus.INACCESSIBLE) {
                return Result.success(cachedId)
            } else {
                folderChatCache.remove("root")
            }
        }

        return rootGroupMutex.withLock {
            folderChatCache["root"]?.takeIf { it != 0L }?.let { cachedId ->
                if (checkChatAccess(cachedId) != ChatAccessStatus.INACCESSIBLE) {
                    return@withLock Result.success(cachedId)
                } else {
                    folderChatCache.remove("root")
                }
            }

            val existing = findChatByFolderId("root")
            if (existing != null) {
                folderChatCache["root"] = existing.id
                return@withLock Result.success(existing.id)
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
            created.onSuccess { chatId ->
                folderChatCache["root"] = chatId
                runCatching { applyDefaultGroupPhoto(chatId) }
            }
            created
        }
    }

    private suspend fun applyGroupPhoto(chatId: Long, customPhotoPath: String? = null) {
        if (chatId == 0L) return
        val customFile = customPhotoPath
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
        val photoFile = customFile ?: ensureDefaultGroupPhotoFile() ?: return
        val applied = runCatching {
            sendSuspend(
                TdApi.SetChatPhoto(
                    chatId,
                    TdApi.InputChatPhotoStatic(TdApi.InputFileLocal(photoFile.absolutePath))
                )
            )
        }
        if (applied.isFailure && customFile != null) {
            val fallback = ensureDefaultGroupPhotoFile() ?: return
            runCatching {
                sendSuspend(
                    TdApi.SetChatPhoto(
                        chatId,
                        TdApi.InputChatPhotoStatic(TdApi.InputFileLocal(fallback.absolutePath))
                    )
                )
            }
        }
    }

    private suspend fun applyDefaultGroupPhoto(chatId: Long) {
        applyGroupPhoto(chatId, null)
    }

    private fun ensureDefaultGroupPhotoFile(): File? {
        val target = File(context.cacheDir, "nexacloud_default_group_photo.png")
        if (target.exists() && target.length() > 1024L) {
            return target
        }
        val fromAsset = runCatching {
            context.assets.open("default_group_photo.png").use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            target.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
        if (fromAsset != null) return fromAsset

        return runCatching {
            URL(DEFAULT_GROUP_PHOTO_URL).openStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            target.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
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
            if (!isAlreadyDeletedError(err, msg)) {
                throw IllegalStateException(mapDeletionPermissionError(msg))
            }
        }
    }

    fun cleanFolderDisplayName(rawName: String): String {
        val stripped = rawName
            .trim()
            .replace(Regex("^[\\uD83D\\uDCC1\\uD83D\\uDCC2\\uD83D\\uDDC2\\uD83D\\uDDC3\\uFE0F\\u200D\\s]+"), "")
            .trim()
        return stripped.ifBlank { rawName.trim() }
    }

    fun formatTelegramFolderGroupTitle(rawName: String): String {
        val clean = cleanFolderDisplayName(rawName).ifBlank { "Folder" }
        return "📁 $clean"
    }

    suspend fun syncNeXaCloudChatFolder(folderChatIds: Collection<Long>) {
        if (!ensureInitialized() || _authorizationState.value !is TdApi.AuthorizationStateReady) return
        runCatching {
            val distinctIds = folderChatIds.filter { it != 0L }.distinct()
            if (distinctIds.isEmpty()) return@runCatching

            val existingInfo = _chatFolders.value.firstOrNull { info ->
                val title = info.name?.text?.text?.trim().orEmpty()
                title.equals("Nexa Cloud", ignoreCase = true) ||
                    title.equals("NexaCloud", ignoreCase = true)
            }

            if (existingInfo != null) {
                val existingFolder = runCatching {
                    sendSuspend(TdApi.GetChatFolder(existingInfo.id))
                }.getOrNull()
                val mergedIds = ((existingFolder?.includedChatIds?.toList().orEmpty()) + distinctIds)
                    .filter { it != 0L }
                    .distinct()
                    .toLongArray()
                val updatedFolder = TdApi.ChatFolder(
                    existingFolder?.name ?: TdApi.ChatFolderName(TdApi.FormattedText("Nexa Cloud", emptyArray()), false),
                    existingFolder?.icon ?: TdApi.ChatFolderIcon("Folder"),
                    existingFolder?.colorId ?: -1,
                    existingFolder?.isShareable ?: false,
                    existingFolder?.pinnedChatIds ?: LongArray(0),
                    mergedIds,
                    existingFolder?.excludedChatIds ?: LongArray(0),
                    existingFolder?.excludeMuted ?: false,
                    existingFolder?.excludeRead ?: false,
                    existingFolder?.excludeArchived ?: false,
                    existingFolder?.includeContacts ?: false,
                    existingFolder?.includeNonContacts ?: false,
                    existingFolder?.includeBots ?: false,
                    existingFolder?.includeGroups ?: false,
                    existingFolder?.includeChannels ?: false
                )
                sendSuspend(TdApi.EditChatFolder(existingInfo.id, updatedFolder))
            } else {
                val newFolder = TdApi.ChatFolder(
                    TdApi.ChatFolderName(TdApi.FormattedText("Nexa Cloud", emptyArray()), false),
                    TdApi.ChatFolderIcon("Folder"),
                    -1,
                    false,
                    LongArray(0),
                    distinctIds.toLongArray(),
                    LongArray(0),
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false,
                    false
                )
                sendSuspend(TdApi.CreateChatFolder(newFolder))
            }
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

    companion object {
        const val DEFAULT_GROUP_PHOTO_URL =
            "https://i.postimg.cc/pX9XbJ2B/file-00000000c63081faabe2ee2ad932d9c4-709b130d.png"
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
