package com.hmashik.nexacloud.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.ui.theme.FolderColorPalette
import com.hmashik.nexacloud.ui.theme.parseFolderColor

enum class FolderIconPreset(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    DEFAULT("default", "Default", NexaChiselIcons.Folder),
    WORK("work", "Work", Icons.Outlined.Work),
    PHOTOS("photos", "Photos", Icons.Outlined.PhotoLibrary),
    VIDEOS("videos", "Videos", Icons.Outlined.VideoLibrary),
    MUSIC("music", "Music", Icons.Outlined.MusicNote),
    DOCS("docs", "Docs", NexaChiselIcons.File),
    PRIVATE("private", "Private", NexaChiselIcons.Lock),
    STARRED("starred", "Starred", NexaChiselIcons.Star),
    ARCHIVE("archive", "Archive", Icons.Outlined.Inventory2),
    TRAVEL("travel", "Travel", Icons.Outlined.FlightTakeoff),
    STUDY("study", "Study", Icons.Outlined.School),
    FINANCE("finance", "Finance", Icons.Outlined.AccountBalanceWallet);

    companion object {
        fun fromId(id: String?): FolderIconPreset {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
        }
    }
}

private val customAwesomeIconMap: List<Pair<List<String>, ImageVector>> = listOf(
    listOf("heart", "love", "favorite", "fav") to Icons.Outlined.FavoriteBorder,
    listOf("star", "starred", "highlight") to NexaChiselIcons.Star,
    listOf("game", "gamepad", "gaming", "esports", "play") to Icons.Outlined.SportsEsports,
    listOf("code", "dev", "developer", "programming", "script") to Icons.Outlined.Code,
    listOf("terminal", "shell", "cli", "console") to Icons.Outlined.Terminal,
    listOf("laptop", "computer", "pc", "desktop") to Icons.Outlined.Laptop,
    listOf("camera", "photo", "selfie", "portrait") to Icons.Outlined.CameraAlt,
    listOf("film", "movie", "cinema", "video") to Icons.Outlined.Movie,
    listOf("headphone", "headphones", "podcast", "audio") to Icons.Outlined.Headphones,
    listOf("music", "song", "melody", "beat") to Icons.Outlined.MusicNote,
    listOf("book", "books", "reading", "library", "novel") to Icons.Outlined.MenuBook,
    listOf("cloud", "sky", "backup") to Icons.Outlined.Cloud,
    listOf("lock", "vault", "secret", "private") to Icons.Outlined.Lock,
    listOf("key", "password", "token") to Icons.Outlined.Key,
    listOf("shield", "security", "safe", "guard") to Icons.Outlined.Shield,
    listOf("rocket", "launch", "space", "startup") to Icons.Outlined.RocketLaunch,
    listOf("fire", "flame", "hot", "trending") to Icons.Outlined.LocalFireDepartment,
    listOf("bolt", "flash", "zap", "fast", "lightning") to Icons.Outlined.Bolt,
    listOf("gift", "present", "birthday") to Icons.Outlined.CardGiftcard,
    listOf("home", "house", "family") to Icons.Outlined.Home,
    listOf("work", "briefcase", "office", "job", "business") to Icons.Outlined.Work,
    listOf("wallet", "money", "bank", "cash", "finance") to Icons.Outlined.AccountBalanceWallet,
    listOf("shop", "shopping", "cart", "store") to Icons.Outlined.ShoppingCart,
    listOf("plane", "flight", "travel", "trip") to Icons.Outlined.FlightTakeoff,
    listOf("globe", "world", "earth", "web") to Icons.Outlined.Public,
    listOf("car", "auto", "drive", "vehicle") to Icons.Outlined.DirectionsCar,
    listOf("coffee", "cafe", "tea", "food") to Icons.Outlined.LocalCafe,
    listOf("gym", "fitness", "health", "sport") to Icons.Outlined.FitnessCenter,
    listOf("leaf", "eco", "nature", "plant", "green") to Icons.Outlined.Eco,
    listOf("sun", "day", "summer") to Icons.Outlined.WbSunny,
    listOf("moon", "night", "dark") to Icons.Outlined.NightlightRound,
    listOf("school", "study", "graduation", "college", "edu") to Icons.Outlined.School,
    listOf("android", "apk", "app", "mobile") to Icons.Outlined.Android,
    listOf("archive", "zip", "box", "package") to Icons.Outlined.Inventory2,
    listOf("doc", "docs", "file", "pdf", "note", "notes") to Icons.Outlined.Description,
    listOf("user", "users", "people", "group", "friends") to Icons.Outlined.Groups,
    listOf("pet", "pets", "cat", "dog", "paw") to Icons.Outlined.Pets,
    listOf("art", "brush", "design", "palette", "paint") to Icons.Outlined.Palette,
    listOf("crown", "trophy", "award", "vip", "gem", "diamond") to Icons.Outlined.EmojiEvents,
    listOf("download", "inbox", "saved") to Icons.Outlined.Download,
    listOf("bookmark", "tag", "pin") to Icons.Outlined.Bookmark,
    listOf("tools", "wrench", "build", "gear", "cog", "settings") to Icons.Outlined.Build
)

private val suggestedAwesomeIconTags = listOf(
    "fa-heart", "fa-rocket", "fa-gamepad", "fa-code",
    "fa-camera", "fa-book", "fa-crown", "fa-leaf"
)

fun normalizeCustomIconToken(raw: String): String {
    return raw.trim()
        .lowercase()
        .removePrefix("custom:")
        .replace(Regex("^(fa-solid|fa-regular|fa-light|fa-brands|fas|far|fal|fab)\\s+"), "")
        .removePrefix("fa-")
        .trim()
}

fun resolveFolderGlyph(iconName: String?): ImageVector? {
    val raw = iconName?.trim().orEmpty()
    if (raw.isEmpty() || raw.equals("default", ignoreCase = true)) return null
    val presetMatch = FolderIconPreset.entries.firstOrNull {
        it.id.equals(raw, ignoreCase = true)
    }
    if (presetMatch != null && presetMatch != FolderIconPreset.DEFAULT) {
        return presetMatch.icon
    }
    val token = normalizeCustomIconToken(raw)
    if (token.isEmpty()) return null
    customAwesomeIconMap.firstOrNull { (keys, _) ->
        keys.any { key -> token == key || token.contains(key) }
    }?.let { return it.second }
    return Icons.Outlined.StarOutline
}

fun isCustomFolderIconName(iconName: String?): Boolean {
    val raw = iconName?.trim().orEmpty()
    if (raw.isEmpty() || raw.equals("default", ignoreCase = true)) return false
    return FolderIconPreset.entries.none { it.id.equals(raw, ignoreCase = true) }
}

/**
 * Crisp 3D folder icon rendered with generous optical bounds, layered back tab, inner sheet,
 * beveled front body gradient, specular rim highlight, and optional preset or custom icon glyph.
 */
@Composable
fun Nexa3DFolderIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    iconName: String = "default"
) {
    val darkerBack = lerp(color, Color.Black, 0.24f)
    val lighterTop = lerp(color, Color.White, 0.28f)
    val bottomBody = lerp(color, Color.Black, 0.12f)
    val resolvedGlyph = remember(iconName) { resolveFolderGlyph(iconName) }
    val glyphTint = if (color.luminance() > 0.62f) Color(0xFF1F2937).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.92f)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height

            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(w * 0.05f, h * 0.84f),
                size = Size(w * 0.90f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )

            val tabPath = Path().apply {
                val left = w * 0.025f
                val right = w * 0.975f
                val top = h * 0.08f
                val tabEnd = w * 0.46f
                val shoulderY = h * 0.22f
                val bottom = h * 0.86f
                moveTo(left + w * 0.08f, top)
                lineTo(tabEnd - w * 0.04f, top)
                lineTo(tabEnd + w * 0.06f, shoulderY)
                lineTo(right - w * 0.08f, shoulderY)
                quadraticTo(right, shoulderY, right, shoulderY + h * 0.08f)
                lineTo(right, bottom)
                lineTo(left, bottom)
                lineTo(left, top + h * 0.08f)
                quadraticTo(left, top, left + w * 0.08f, top)
                close()
            }
            drawPath(path = tabPath, color = darkerBack)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.94f),
                topLeft = Offset(w * 0.10f, h * 0.24f),
                size = Size(w * 0.80f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )

            val bodyTop = h * 0.30f
            val bodyHeight = h * 0.59f
            val radius = w * 0.13f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(lighterTop, color, bottomBody),
                    startY = bodyTop,
                    endY = bodyTop + bodyHeight
                ),
                topLeft = Offset(w * 0.015f, bodyTop),
                size = Size(w * 0.97f, bodyHeight),
                cornerRadius = CornerRadius(radius, radius)
            )

            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(w * 0.06f, bodyTop + h * 0.015f),
                size = Size(w * 0.88f, h * 0.038f),
                cornerRadius = CornerRadius(h * 0.02f, h * 0.02f)
            )

            if (resolvedGlyph == null) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.26f),
                    topLeft = Offset(w * 0.13f, bodyTop + bodyHeight * 0.38f),
                    size = Size(w * 0.30f, h * 0.05f),
                    cornerRadius = CornerRadius(h * 0.025f, h * 0.025f)
                )
            }
        }

        if (resolvedGlyph != null) {
            Icon(
                imageVector = resolvedGlyph,
                contentDescription = null,
                tint = glyphTint,
                modifier = Modifier
                    .offset(y = size * 0.10f)
                    .size((size * 0.40f).coerceAtLeast(16.dp))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderIconPickerSection(
    selectedIconName: String,
    tintColor: Color,
    onSelectIcon: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomInput by remember(selectedIconName) {
        mutableStateOf(isCustomFolderIconName(selectedIconName))
    }
    var customIconQuery by remember(selectedIconName) {
        mutableStateOf(
            if (isCustomFolderIconName(selectedIconName)) {
                selectedIconName.removePrefix("custom:")
            } else {
                ""
            }
        )
    }
    val customPreviewIcon = remember(customIconQuery) {
        resolveFolderGlyph(customIconQuery) ?: Icons.Outlined.StarOutline
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Folder Icon",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = CircleShape,
                color = if (showCustomInput || isCustomFolderIconName(selectedIconName)) {
                    tintColor.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (showCustomInput || isCustomFolderIconName(selectedIconName)) tintColor
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { showCustomInput = !showCustomInput }
                    .testTag("toggle_custom_folder_icon")
            ) {
                Text(
                    text = if (showCustomInput) "Hide Custom" else "Custom Icon",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (showCustomInput || isCustomFolderIconName(selectedIconName)) tintColor
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(FolderIconPreset.entries, key = { it.id }) { preset ->
                val selected = selectedIconName.equals(preset.id, ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        tintColor.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    },
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) tintColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showCustomInput = false
                            onSelectIcon(preset.id)
                        }
                        .testTag("folder_icon_${preset.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = preset.label,
                            tint = if (selected) tintColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) tintColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showCustomInput) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Custom Awesome Icon Name",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tintColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tintColor.copy(alpha = 0.5f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = customPreviewIcon,
                                        contentDescription = "Custom icon live preview",
                                        tint = tintColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = customIconQuery,
                                onValueChange = { raw ->
                                    customIconQuery = raw
                                    val clean = normalizeCustomIconToken(raw)
                                    if (clean.isNotEmpty()) {
                                        onSelectIcon("custom:$clean")
                                    }
                                },
                                placeholder = { Text("fa-heart, rocket, game, code") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_folder_icon_input")
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestedAwesomeIconTags.forEach { tag ->
                                val token = normalizeCustomIconToken(tag)
                                val active = normalizeCustomIconToken(selectedIconName) == token
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) tintColor else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            customIconQuery = tag
                                            onSelectIcon("custom:$token")
                                        }
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderColorPickerSection(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomSliders by remember { mutableStateOf(false) }
    val currentColor = parseFolderColor(selectedHex)
    val initialHsv = remember(selectedHex) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(currentColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.25f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.45f)) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Colour",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = CircleShape,
                color = if (showCustomSliders) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { showCustomSliders = !showCustomSliders }
                    .testTag("toggle_custom_folder_color")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ColorLens,
                        contentDescription = "Custom colour picker",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (showCustomSliders) "Presets" else "Custom",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FolderColorPalette.forEach { hex ->
                val swatch = parseFolderColor(hex)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                val checkTint = if (swatch.luminance() > 0.55f) Color(0xFF111111) else Color.White
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .then(
                            if (isSelected) {
                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            onSelectHex(hex)
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(swatch.toArgb(), hsv)
                            hue = hsv[0]
                            saturation = hsv[1]
                            value = hsv[2]
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected color",
                            tint = checkTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        if (showCustomSliders) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    fun emitHsv() {
                        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
                        val hex = String.format("#%06X", 0xFFFFFF and argb)
                        onSelectHex(hex)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom shade", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(currentColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(selectedHex.uppercase(), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Text("Hue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = hue,
                        onValueChange = { hue = it; emitHsv() },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentColor,
                            activeTrackColor = currentColor
                        )
                    )

                    Text("Vibrance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = saturation,
                        onValueChange = { saturation = it; emitHsv() },
                        valueRange = 0.15f..1f
                    )

                    Text("Brightness", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = value,
                        onValueChange = { value = it; emitHsv() },
                        valueRange = 0.25f..1f
                    )
                }
            }
        }
    }
}
