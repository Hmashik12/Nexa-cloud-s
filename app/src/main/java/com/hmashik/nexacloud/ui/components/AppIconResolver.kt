package com.hmashik.nexacloud.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.sharp.ArrowBack
import androidx.compose.material.icons.automirrored.sharp.FormatListBulleted
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.automirrored.twotone.FormatListBulleted
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.sharp.Apps
import androidx.compose.material.icons.sharp.Build
import androidx.compose.material.icons.sharp.CloudUpload
import androidx.compose.material.icons.sharp.CreateNewFolder
import androidx.compose.material.icons.sharp.Dashboard
import androidx.compose.material.icons.sharp.Delete
import androidx.compose.material.icons.sharp.Download
import androidx.compose.material.icons.sharp.Folder
import androidx.compose.material.icons.sharp.GridView
import androidx.compose.material.icons.sharp.Home
import androidx.compose.material.icons.sharp.Lock
import androidx.compose.material.icons.sharp.MoreHoriz
import androidx.compose.material.icons.sharp.Palette
import androidx.compose.material.icons.sharp.PhotoLibrary
import androidx.compose.material.icons.sharp.Search
import androidx.compose.material.icons.sharp.Settings
import androidx.compose.material.icons.sharp.Star
import androidx.compose.material.icons.sharp.SwapVert
import androidx.compose.material.icons.sharp.Sync
import androidx.compose.material.icons.sharp.Upload
import androidx.compose.material.icons.twotone.Apps
import androidx.compose.material.icons.twotone.CloudUpload
import androidx.compose.material.icons.twotone.CreateNewFolder
import androidx.compose.material.icons.twotone.Dashboard
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.Download
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.twotone.GridView
import androidx.compose.material.icons.twotone.Home
import androidx.compose.material.icons.twotone.Lock
import androidx.compose.material.icons.twotone.MoreHoriz
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.PhotoLibrary
import androidx.compose.material.icons.twotone.Search
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.material.icons.twotone.Star
import androidx.compose.material.icons.twotone.SwapVert
import androidx.compose.material.icons.twotone.Sync
import androidx.compose.material.icons.twotone.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.hmashik.nexacloud.domain.model.AppIconPack

val LocalAppIconPack = compositionLocalOf { AppIconPack.CHISEL_PRO }

enum class AppIconSlot {
    HOME,
    FILES,
    SEARCH,
    TOOLS,
    CLOUD,
    SETTINGS,
    UPLOAD,
    DOWNLOAD,
    TRANSFER,
    SYNC,
    VAULT,
    GALLERY,
    STAR,
    TRASH,
    CREATE_FOLDER,
    BACK,
    MORE,
    GRID_VIEW,
    LIST_VIEW,
    PALETTE
}

@Composable
fun appIcon(slot: AppIconSlot, selected: Boolean = false): ImageVector {
    return resolveAppIcon(LocalAppIconPack.current, slot, selected)
}

fun resolveAppIcon(
    pack: AppIconPack,
    slot: AppIconSlot,
    selected: Boolean = false
): ImageVector {
    return when (pack) {
        AppIconPack.CHISEL_PRO -> when (slot) {
            AppIconSlot.HOME -> if (selected) NexaChiselIcons.HouseFilled else NexaChiselIcons.House
            AppIconSlot.FILES -> if (selected) NexaChiselIcons.FolderFilled else NexaChiselIcons.Folder
            AppIconSlot.SEARCH -> if (selected) NexaChiselIcons.SearchFilled else NexaChiselIcons.Search
            AppIconSlot.TOOLS -> if (selected) NexaChiselIcons.GridToolsFilled else NexaChiselIcons.GridTools
            AppIconSlot.CLOUD -> NexaChiselIcons.Cloud
            AppIconSlot.SETTINGS -> NexaChiselIcons.Settings
            AppIconSlot.UPLOAD -> NexaChiselIcons.Upload
            AppIconSlot.DOWNLOAD -> NexaChiselIcons.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> NexaChiselIcons.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> NexaChiselIcons.Star
            AppIconSlot.TRASH -> NexaChiselIcons.Trash
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> NexaChiselIcons.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
        }

        AppIconPack.OUTLINED_CRISP, AppIconPack.MINIMAL_LINE -> when (slot) {
            AppIconSlot.HOME -> Icons.Outlined.Home
            AppIconSlot.FILES -> Icons.Outlined.Folder
            AppIconSlot.SEARCH -> Icons.Outlined.Search
            AppIconSlot.TOOLS -> if (pack == AppIconPack.MINIMAL_LINE) Icons.Outlined.Dashboard else Icons.Outlined.Apps
            AppIconSlot.CLOUD -> Icons.Outlined.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Outlined.Settings
            AppIconSlot.UPLOAD -> Icons.Outlined.Upload
            AppIconSlot.DOWNLOAD -> Icons.Outlined.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> Icons.Outlined.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> Icons.Outlined.StarOutline
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
        }

        AppIconPack.FILLED_BOLD -> when (slot) {
            AppIconSlot.HOME -> Icons.Filled.Home
            AppIconSlot.FILES -> Icons.Filled.Folder
            AppIconSlot.SEARCH -> Icons.Filled.Search
            AppIconSlot.TOOLS -> Icons.Filled.Dashboard
            AppIconSlot.CLOUD -> Icons.Filled.Cloud
            AppIconSlot.SETTINGS -> Icons.Filled.Settings
            AppIconSlot.UPLOAD -> Icons.Filled.Upload
            AppIconSlot.DOWNLOAD -> Icons.Filled.Download
            AppIconSlot.TRANSFER -> Icons.Filled.SwapVert
            AppIconSlot.SYNC -> Icons.Filled.Sync
            AppIconSlot.VAULT -> Icons.Filled.Lock
            AppIconSlot.GALLERY -> Icons.Filled.PhotoLibrary
            AppIconSlot.STAR -> Icons.Filled.Star
            AppIconSlot.TRASH -> Icons.Filled.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Filled.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Filled.ArrowBack
            AppIconSlot.MORE -> Icons.Filled.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Filled.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Filled.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Filled.Palette
        }

        AppIconPack.ROUNDED_SOFT, AppIconPack.IOS_MODERN -> when (slot) {
            AppIconSlot.HOME -> Icons.Rounded.Home
            AppIconSlot.FILES -> Icons.Rounded.Folder
            AppIconSlot.SEARCH -> Icons.Rounded.Search
            AppIconSlot.TOOLS -> if (pack == AppIconPack.IOS_MODERN) Icons.Rounded.Dashboard else Icons.Rounded.Apps
            AppIconSlot.CLOUD -> Icons.Rounded.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Rounded.Settings
            AppIconSlot.UPLOAD -> Icons.Rounded.Upload
            AppIconSlot.DOWNLOAD -> Icons.Rounded.Download
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> Icons.Rounded.Lock
            AppIconSlot.GALLERY -> Icons.Rounded.PhotoLibrary
            AppIconSlot.STAR -> Icons.Rounded.Star
            AppIconSlot.TRASH -> Icons.Rounded.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
        }

        AppIconPack.SHARP_STUDIO -> when (slot) {
            AppIconSlot.HOME -> Icons.Sharp.Home
            AppIconSlot.FILES -> Icons.Sharp.Folder
            AppIconSlot.SEARCH -> Icons.Sharp.Search
            AppIconSlot.TOOLS -> if (selected) Icons.Sharp.Build else Icons.Sharp.Apps
            AppIconSlot.CLOUD -> Icons.Sharp.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Sharp.Settings
            AppIconSlot.UPLOAD -> Icons.Sharp.Upload
            AppIconSlot.DOWNLOAD -> Icons.Sharp.Download
            AppIconSlot.TRANSFER -> Icons.Sharp.SwapVert
            AppIconSlot.SYNC -> Icons.Sharp.Sync
            AppIconSlot.VAULT -> Icons.Sharp.Lock
            AppIconSlot.GALLERY -> Icons.Sharp.PhotoLibrary
            AppIconSlot.STAR -> Icons.Sharp.Star
            AppIconSlot.TRASH -> Icons.Sharp.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Sharp.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Sharp.ArrowBack
            AppIconSlot.MORE -> Icons.Sharp.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Sharp.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Sharp.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Sharp.Palette
        }

        AppIconPack.TWO_TONE_GLASS -> when (slot) {
            AppIconSlot.HOME -> Icons.TwoTone.Home
            AppIconSlot.FILES -> Icons.TwoTone.Folder
            AppIconSlot.SEARCH -> Icons.TwoTone.Search
            AppIconSlot.TOOLS -> Icons.TwoTone.Apps
            AppIconSlot.CLOUD -> Icons.TwoTone.CloudUpload
            AppIconSlot.SETTINGS -> Icons.TwoTone.Settings
            AppIconSlot.UPLOAD -> Icons.TwoTone.Upload
            AppIconSlot.DOWNLOAD -> Icons.TwoTone.Download
            AppIconSlot.TRANSFER -> Icons.TwoTone.SwapVert
            AppIconSlot.SYNC -> Icons.TwoTone.Sync
            AppIconSlot.VAULT -> Icons.TwoTone.Lock
            AppIconSlot.GALLERY -> Icons.TwoTone.PhotoLibrary
            AppIconSlot.STAR -> Icons.TwoTone.Star
            AppIconSlot.TRASH -> Icons.TwoTone.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.TwoTone.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.TwoTone.ArrowBack
            AppIconSlot.MORE -> Icons.TwoTone.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.TwoTone.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.TwoTone.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.TwoTone.Palette
        }

        AppIconPack.DUO_ACCENT -> when (slot) {
            AppIconSlot.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
            AppIconSlot.FILES -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
            AppIconSlot.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
            AppIconSlot.TOOLS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Dashboard
            AppIconSlot.CLOUD -> Icons.Rounded.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Rounded.Settings
            AppIconSlot.UPLOAD -> Icons.Rounded.CloudUpload
            AppIconSlot.DOWNLOAD -> Icons.Rounded.Download
            AppIconSlot.TRANSFER -> Icons.Rounded.SwapVert
            AppIconSlot.SYNC -> Icons.Rounded.Sync
            AppIconSlot.VAULT -> Icons.Rounded.Lock
            AppIconSlot.GALLERY -> Icons.Rounded.PhotoLibrary
            AppIconSlot.STAR -> Icons.Rounded.Star
            AppIconSlot.TRASH -> Icons.Rounded.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Rounded.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
            AppIconSlot.MORE -> Icons.Rounded.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Rounded.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Rounded.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Rounded.Palette
        }

        AppIconPack.CLASSIC_MATERIAL -> when (slot) {
            AppIconSlot.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
            AppIconSlot.FILES -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
            AppIconSlot.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
            AppIconSlot.TOOLS -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
            AppIconSlot.CLOUD -> Icons.Outlined.CloudUpload
            AppIconSlot.SETTINGS -> Icons.Outlined.Settings
            AppIconSlot.UPLOAD -> Icons.Outlined.Upload
            AppIconSlot.DOWNLOAD -> Icons.Outlined.Download
            AppIconSlot.TRANSFER -> Icons.Outlined.SwapVert
            AppIconSlot.SYNC -> Icons.Outlined.Sync
            AppIconSlot.VAULT -> Icons.Outlined.Lock
            AppIconSlot.GALLERY -> Icons.Outlined.PhotoLibrary
            AppIconSlot.STAR -> Icons.Outlined.StarOutline
            AppIconSlot.TRASH -> Icons.Outlined.Delete
            AppIconSlot.CREATE_FOLDER -> Icons.Outlined.CreateNewFolder
            AppIconSlot.BACK -> Icons.AutoMirrored.Outlined.ArrowBack
            AppIconSlot.MORE -> Icons.Outlined.MoreHoriz
            AppIconSlot.GRID_VIEW -> Icons.Outlined.GridView
            AppIconSlot.LIST_VIEW -> Icons.AutoMirrored.Outlined.FormatListBulleted
            AppIconSlot.PALETTE -> Icons.Outlined.Palette
        }
    }
}
