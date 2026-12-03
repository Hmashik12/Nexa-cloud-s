package com.hmashik.nexacloud.ui.screens.telegram

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.LinkedChatDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.LinkedChatInfo
import com.hmashik.nexacloud.telegram.client.ChatMediaFileItem
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class LinkedChatBrowserViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val linkedChatDao: LinkedChatDao,
    private val tdLibClientManager: TdLibClientManager,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    val linkedChats: StateFlow<List<LinkedChatInfo>> = linkedChatDao.observeLinkedChats()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedChatId = MutableStateFlow<Long?>(null)
    val selectedChatId: StateFlow<Long?> = _selectedChatId.asStateFlow()

    private val _mediaItems = MutableStateFlow<List<ChatMediaFileItem>>(emptyList())
    val mediaItems: StateFlow<List<ChatMediaFileItem>> = _mediaItems.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun selectChat(chatId: Long) {
        _selectedChatId.value = chatId
        loadChatMedia(chatId)
    }

    fun refreshSelectedChat() {
        val id = _selectedChatId.value ?: linkedChats.value.firstOrNull()?.chatId ?: return
        _selectedChatId.value = id
        loadChatMedia(id)
    }

    private fun loadChatMedia(chatId: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching {
                tdLibClientManager.loadChatMediaFiles(chatId, limit = 60)
            }.onSuccess { items ->
                _mediaItems.value = items
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Failed to load chat files.")
            }
            _isLoading.value = false
        }
    }

    fun unlinkChat(chat: LinkedChatInfo) {
        viewModelScope.launch {
            linkedChatDao.deleteByChatId(chat.chatId)
            if (_selectedChatId.value == chat.chatId) {
                _selectedChatId.value = null
                _mediaItems.value = emptyList()
            }
            feedbackController.showInfoToast("Unlinked \"${chat.title}\"")
        }
    }

    fun saveChatFileToNexaCloud(item: ChatMediaFileItem, chatTitle: String) {
        if (item.isProtected) {
            feedbackController.showErrorToast("This conversation has protected content and cannot be copied.")
            return
        }
        viewModelScope.launch {
            val targetFolder = fileRepository.findOrCreateSubfolder(
                name = chatTitle,
                parentId = CloudFile.ROOT_FOLDER_ID,
                colorHex = "#2AABEE"
            )
            val deviceId = preferencesDataStore.getOrCreateDeviceId()
            val cloudFile = CloudFile(
                uuid = UUID.randomUUID().toString(),
                originalName = item.fileName,
                displayName = item.fileName,
                mimeType = item.mimeType,
                sizeBytes = item.sizeBytes,
                sha256 = "",
                folderId = targetFolder.id,
                telegramChatId = item.chatId,
                telegramMessageId = item.messageId,
                telegramFileId = item.fileId,
                telegramRemoteFileId = item.remoteFileId,
                uploadedAt = item.timestampMs,
                modifiedAt = item.timestampMs,
                uploadedDeviceId = deviceId,
                revision = 1L,
                syncPending = true
            )
            fileRepository.registerUploadedFile(cloudFile)
            feedbackController.showSuccessToast("Imported \"${item.fileName}\" to folder $chatTitle")
        }
    }

    fun downloadChatFileToPhone(item: ChatMediaFileItem, chatTitle: String) {
        if (item.isProtected) {
            feedbackController.showErrorToast("Protected conversation media cannot be downloaded.")
            return
        }
        viewModelScope.launch {
            val targetFolder = fileRepository.findOrCreateSubfolder(
                name = chatTitle,
                parentId = CloudFile.ROOT_FOLDER_ID,
                colorHex = "#2AABEE"
            )
            val deviceId = preferencesDataStore.getOrCreateDeviceId()
            val cloudFile = CloudFile(
                uuid = UUID.randomUUID().toString(),
                originalName = item.fileName,
                displayName = item.fileName,
                mimeType = item.mimeType,
                sizeBytes = item.sizeBytes,
                sha256 = "",
                folderId = targetFolder.id,
                telegramChatId = item.chatId,
                telegramMessageId = item.messageId,
                telegramFileId = item.fileId,
                telegramRemoteFileId = item.remoteFileId,
                uploadedAt = item.timestampMs,
                modifiedAt = item.timestampMs,
                uploadedDeviceId = deviceId
            )
            fileRepository.registerUploadedFile(cloudFile)
            transferRepository.enqueueDownload(cloudFile)
            feedbackController.showDownloadingToast("Downloading ${item.fileName}…", 0)
        }
    }
}

@Composable
fun LinkedChatBrowserScreen(
    initialChatId: Long = 0L,
    onBack: () -> Unit,
    viewModel: LinkedChatBrowserViewModel = hiltViewModel()
) {
    val linkedChats by viewModel.linkedChats.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val mediaItems by viewModel.mediaItems.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    LaunchedEffect(linkedChats, initialChatId) {
        if (selectedChatId == null && linkedChats.isNotEmpty()) {
            val preferred = if (initialChatId != 0L) {
                linkedChats.firstOrNull { it.chatId == initialChatId }?.chatId
            } else null
            viewModel.selectChat(preferred ?: linkedChats.first().chatId)
        }
    }

    val activeChat = linkedChats.firstOrNull { it.chatId == selectedChatId }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                        .testTag("linked_chat_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Linked Conversations",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeChat?.let { "Read-only media • ${it.title}" } ?: "${linkedChats.size} linked chat(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { viewModel.refreshSelectedChat() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh chat media")
                }
            }

            if (linkedChats.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    linkedChats.forEach { chat ->
                        val selected = chat.chatId == selectedChatId
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.selectChat(chat.chatId) }
                                .testTag("linked_chat_chip_${chat.chatId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = chat.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Unlink ${chat.title}",
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { viewModel.unlinkChat(chat) }
                                )
                            }
                        }
                    }
                }
            }

            when {
                linkedChats.isEmpty() -> {
                    NexaEmptyState(
                        icon = Icons.Outlined.Forum,
                        title = "No Linked Conversations",
                        subtitle = "Link a public Telegram group, channel, or chat from Cloud -> More -> Link a conversation to browse its shared files here."
                    )
                }

                activeChat?.isProtected == true -> {
                    NexaEmptyState(
                        icon = Icons.Outlined.Lock,
                        title = "Protected Conversation",
                        subtitle = "\"${activeChat.title}\" restricts content forwarding or saving."
                    )
                }

                isLoading && mediaItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                mediaItems.isEmpty() -> {
                    NexaEmptyState(
                        icon = Icons.Outlined.Forum,
                        title = "No Media Found",
                        subtitle = "No recent photos, videos, audio, or documents were found in ${activeChat?.title ?: "this chat"}."
                    )
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(mediaItems, key = { "${it.chatId}_${it.messageId}" }) { item ->
                            NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FileTypeBadge(
                                        mimeType = item.mimeType,
                                        fileName = item.fileName,
                                        size = 46.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${FileUtils.formatBytes(item.sizeBytes)} • ${FileUtils.formatRelativeTime(item.timestampMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (item.isProtected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Protected",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        val chatTitle = activeChat?.title ?: "Linked Chat"
                                        IconButton(
                                            onClick = { viewModel.saveChatFileToNexaCloud(item, chatTitle) },
                                            modifier = Modifier.testTag("linked_import_${item.messageId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudUpload,
                                                contentDescription = "Import to NexaCloud folder",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.downloadChatFileToPhone(item, chatTitle) },
                                            modifier = Modifier.testTag("linked_download_${item.messageId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Download,
                                                contentDescription = "Download offline",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
