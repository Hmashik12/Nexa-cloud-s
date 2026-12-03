package com.hmashik.nexacloud.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.domain.model.StorageDestinationChat
import com.hmashik.nexacloud.domain.model.StorageDestinationType
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.ui.theme.NexaWarning
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class DestinationFilter(val label: String) {
    ALL("All"),
    DEFAULT("Default"),
    MY_GROUPS("My Groups"),
    MY_CHANNELS("My Channels"),
    PUBLIC("Public")
}

data class StorageDestinationUiState(
    val selectedChatId: Long = 0L,
    val selectedTitle: String = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
    val selectedType: StorageDestinationType = StorageDestinationType.SAVED_MESSAGES,
    val selectedUsername: String? = null,
    val chats: List<StorageDestinationChat> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val selectedFilter: DestinationFilter = DestinationFilter.ALL,
    val isTelegramConnected: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class StorageDestinationViewModel @Inject constructor(
    private val preferencesDataStore: PreferencesDataStore,
    private val tdLibClientManager: TdLibClientManager,
    private val telegramAuthManager: TelegramAuthManager,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val chatsFlow = MutableStateFlow<List<StorageDestinationChat>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(false)
    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(DestinationFilter.ALL)
    private val errorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StorageDestinationUiState> = combine(
        preferencesDataStore.preferencesFlow,
        telegramAuthManager.authStep,
        chatsFlow,
        isLoadingFlow,
        queryFlow,
        filterFlow,
        errorFlow
    ) { arr ->
        val prefs = arr[0] as UserPreferences
        val authStep = arr[1] as TelegramAuthStep
        @Suppress("UNCHECKED_CAST")
        val chats = arr[2] as List<StorageDestinationChat>
        val loading = arr[3] as Boolean
        val query = arr[4] as String
        val filter = arr[5] as DestinationFilter
        val error = arr[6] as String?

        StorageDestinationUiState(
            selectedChatId = prefs.storageDestinationChatId,
            selectedTitle = prefs.storageDestinationTitle,
            selectedType = StorageDestinationType.fromStored(prefs.storageDestinationType),
            selectedUsername = prefs.storageDestinationUsername,
            chats = chats,
            isLoading = loading,
            searchQuery = query,
            selectedFilter = filter,
            isTelegramConnected = authStep is TelegramAuthStep.Ready,
            errorMessage = error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageDestinationUiState())

    init {
        loadChats("")
    }

    fun setFilter(filter: DestinationFilter) {
        filterFlow.value = filter
    }

    fun loadChats(query: String = queryFlow.value) {
        queryFlow.value = query
        val ready = telegramAuthManager.authStep.value is TelegramAuthStep.Ready
        if (!ready) {
            errorFlow.value = "Connect your Telegram account to browse groups and channels."
            chatsFlow.value = listOf(
                StorageDestinationChat(
                    chatId = 0L,
                    title = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
                    type = StorageDestinationType.SAVED_MESSAGES,
                    isOwnerOrAdmin = true,
                    canSendMessages = true,
                    isDefaultSavedMessages = true
                )
            )
            return
        }
        viewModelScope.launch {
            isLoadingFlow.value = true
            errorFlow.value = null
            runCatching {
                tdLibClientManager.loadStorageDestinationChats(query = query, limit = 120)
            }.onSuccess { loaded ->
                chatsFlow.value = loaded
            }.onFailure { err ->
                errorFlow.value = err.localizedMessage ?: "Unable to load Telegram chats."
            }
            isLoadingFlow.value = false
        }
    }

    fun selectDestination(chat: StorageDestinationChat) {
        if (!chat.canSendMessages) {
            feedbackController.showWarningToast(
                "You do not have permission to send files to \"${chat.title}\"."
            )
            return
        }
        viewModelScope.launch {
            preferencesDataStore.setStorageDestination(
                chatId = if (chat.isDefaultSavedMessages) 0L else chat.chatId,
                title = chat.title,
                type = chat.type.name,
                username = chat.username
            )
            feedbackController.showSuccessToast(
                if (chat.isDefaultSavedMessages) {
                    "Uploads set to Saved Messages (Default)"
                } else {
                    "New uploads will save to ${chat.title}"
                }
            )
        }
    }

    fun resetToDefault() {
        viewModelScope.launch {
            preferencesDataStore.resetStorageDestinationToDefault()
            feedbackController.showRestoreToast("Reset upload destination to Saved Messages")
        }
    }
}

@Composable
fun TelegramStorageDestinationScreen(
    onBack: () -> Unit,
    viewModel: StorageDestinationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var localQuery by remember { mutableStateOf(state.searchQuery) }

    LaunchedEffect(localQuery) {
        delay(260L)
        if (localQuery != state.searchQuery) {
            viewModel.loadChats(localQuery)
        }
    }

    val filteredChats = remember(state.chats, state.selectedFilter) {
        when (state.selectedFilter) {
            DestinationFilter.ALL -> state.chats
            DestinationFilter.DEFAULT -> state.chats.filter { it.isDefaultSavedMessages }
            DestinationFilter.MY_GROUPS -> state.chats.filter { it.type == StorageDestinationType.OWN_GROUP }
            DestinationFilter.MY_CHANNELS -> state.chats.filter { it.type == StorageDestinationType.OWN_CHANNEL }
            DestinationFilter.PUBLIC -> state.chats.filter {
                it.type == StorageDestinationType.PUBLIC_GROUP || it.type == StorageDestinationType.PUBLIC_CHANNEL
            }
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("storage_destination_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Telegram Storage Destination",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Choose where new cloud uploads are saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { viewModel.loadChats(localQuery) },
                        modifier = Modifier.testTag("storage_destination_refresh")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh chats"
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Active destination overview banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NexaTelegramBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (state.selectedType) {
                                    StorageDestinationType.SAVED_MESSAGES -> NexaChiselIcons.Bookmark
                                    StorageDestinationType.OWN_GROUP -> Icons.Outlined.Group
                                    StorageDestinationType.OWN_CHANNEL -> Icons.Outlined.Campaign
                                    StorageDestinationType.PUBLIC_GROUP, StorageDestinationType.PUBLIC_CHANNEL -> Icons.Outlined.Public
                                },
                                contentDescription = null,
                                tint = NexaTelegramBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Current upload destination",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = state.selectedTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = buildString {
                                append(state.selectedType.label)
                                state.selectedUsername?.takeIf { it.isNotBlank() }?.let { append(" • @$it") }
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (state.selectedChatId == 0L) {
                            Surface(
                                shape = CircleShape,
                                color = NexaTelegramBlue.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NexaTelegramBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "New uploads save to this chat. Previously uploaded files remain linked to their original Telegram chats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.selectedChatId != 0L) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.resetToDefault() },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("destination_reset_default")
                        ) {
                            Icon(
                                imageVector = NexaChiselIcons.Bookmark,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset to Saved Messages (Default)")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = localQuery,
                onValueChange = { localQuery = it },
                placeholder = { Text("Search chats, @username, groups or channels…") },
                leadingIcon = {
                    Icon(
                        imageVector = NexaChiselIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (localQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                localQuery = ""
                                viewModel.loadChats("")
                            }
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("destination_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(DestinationFilter.entries, key = { it.name }) { filter ->
                    val selected = state.selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(filter.label) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading && filteredChats.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    filteredChats.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching Telegram chats found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredChats, key = { "${it.type.name}_${it.chatId}" }) { chat ->
                                val isSelected = if (chat.isDefaultSavedMessages) {
                                    state.selectedChatId == 0L
                                } else {
                                    chat.chatId == state.selectedChatId
                                }
                                StorageDestinationChatItem(
                                    chat = chat,
                                    isSelected = isSelected,
                                    onClick = { viewModel.selectDestination(chat) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageDestinationChatItem(
    chat: StorageDestinationChat,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val photoFile = remember(chat.photoPath) {
        chat.photoPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val typeAccent = when (chat.type) {
        StorageDestinationType.SAVED_MESSAGES -> NexaTelegramBlue
        StorageDestinationType.OWN_GROUP -> MaterialTheme.colorScheme.primary
        StorageDestinationType.OWN_CHANNEL -> NexaSuccess
        StorageDestinationType.PUBLIC_GROUP, StorageDestinationType.PUBLIC_CHANNEL -> NexaWarning
    }
    val typeIcon = when (chat.type) {
        StorageDestinationType.SAVED_MESSAGES -> NexaChiselIcons.Bookmark
        StorageDestinationType.OWN_GROUP -> Icons.Outlined.Group
        StorageDestinationType.OWN_CHANNEL -> Icons.Outlined.Campaign
        StorageDestinationType.PUBLIC_GROUP, StorageDestinationType.PUBLIC_CHANNEL -> Icons.Outlined.Public
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("destination_chat_${chat.chatId}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(typeAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (photoFile != null) {
                    Image(
                        painter = rememberAsyncImagePainter(model = photoFile),
                        contentDescription = chat.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = typeAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.isDefaultSavedMessages) {
                        Surface(
                            shape = CircleShape,
                            color = NexaTelegramBlue.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaTelegramBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = typeAccent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = chat.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = typeAccent,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    chat.username?.takeIf { it.isNotBlank() }?.let { uname ->
                        Text(
                            text = "@$uname",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!chat.canSendMessages) {
                        Text(
                            text = "• Read-only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Selected destination",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
