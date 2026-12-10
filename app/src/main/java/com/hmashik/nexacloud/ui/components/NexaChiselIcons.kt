package com.hmashik.nexacloud.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom architectural "Chisel Regular" inspired geometric vector icons
 * designed with crisp regular-weight strokes, beveled corners, and clean
 * 24x24 optical proportions to complement Material 3 Outlined icons.
 */
object NexaChiselIcons {

    private val StrokeBrush = SolidColor(Color.Black)

    /**
     * Chiseled regular House icon modeled after `<i class="fa-chisel fa-regular fa-house">`.
     */
    val House: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselHouse",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Crisp pitched roof with chiseled overhangs
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(2.5f, 10.6f)
                lineTo(12f, 3.0f)
                lineTo(21.5f, 10.6f)
            }
            // Architectural house walls & base
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(5.0f, 9.2f)
                lineTo(5.0f, 20.5f)
                lineTo(19.0f, 20.5f)
                lineTo(19.0f, 9.2f)
            }
            // Rectangular architectural doorway
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(9.5f, 20.5f)
                lineTo(9.5f, 13.6f)
                lineTo(14.5f, 13.6f)
                lineTo(14.5f, 20.5f)
            }
        }.build()
    }

    /**
     * Chiseled regular Folder outline icon.
     */
    val Folder: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselFolder",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(2.75f, 5.25f)
                lineTo(9.4f, 5.25f)
                lineTo(11.4f, 7.6f)
                lineTo(21.25f, 7.6f)
                lineTo(21.25f, 19.0f)
                lineTo(2.75f, 19.0f)
                close()
            }
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(2.75f, 10.25f)
                lineTo(21.25f, 10.25f)
            }
        }.build()
    }

    /**
     * Chiseled regular Search icon with octagonal architectural lens.
     */
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselSearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(7.8f, 3.5f)
                lineTo(13.2f, 3.5f)
                lineTo(17.0f, 7.3f)
                lineTo(17.0f, 12.7f)
                lineTo(13.2f, 16.5f)
                lineTo(7.8f, 16.5f)
                lineTo(4.0f, 12.7f)
                lineTo(4.0f, 7.3f)
                close()
            }
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(15.7f, 15.2f)
                lineTo(20.5f, 20.0f)
            }
        }.build()
    }

    /**
     * Chiseled regular 4-module Tools grid icon.
     */
    val GridTools: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselGridTools",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top-left box
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(3.5f, 3.5f)
                lineTo(10.25f, 3.5f)
                lineTo(10.25f, 10.25f)
                lineTo(3.5f, 10.25f)
                close()
            }
            // Top-right chiseled diamond/square
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(13.75f, 3.5f)
                lineTo(18.5f, 3.5f)
                lineTo(20.5f, 5.5f)
                lineTo(20.5f, 10.25f)
                lineTo(13.75f, 10.25f)
                close()
            }
            // Bottom-left box
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(3.5f, 13.75f)
                lineTo(10.25f, 13.75f)
                lineTo(10.25f, 20.5f)
                lineTo(3.5f, 20.5f)
                close()
            }
            // Bottom-right box
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(13.75f, 13.75f)
                lineTo(20.5f, 13.75f)
                lineTo(20.5f, 20.5f)
                lineTo(13.75f, 20.5f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Bookmark icon for Saved Messages.
     */
    val Bookmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselBookmark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(5.5f, 3.5f)
                lineTo(18.5f, 3.5f)
                lineTo(18.5f, 20.5f)
                lineTo(12f, 16.0f)
                lineTo(5.5f, 20.5f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Settings gear / hex icon.
     */
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselSettings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Outer octagonal nut
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(8.5f, 3.25f)
                lineTo(15.5f, 3.25f)
                lineTo(20.75f, 8.5f)
                lineTo(20.75f, 15.5f)
                lineTo(15.5f, 20.75f)
                lineTo(8.5f, 20.75f)
                lineTo(3.25f, 15.5f)
                lineTo(3.25f, 8.5f)
                close()
            }
            // Inner geometric hexagon
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(10.0f, 8.5f)
                lineTo(14.0f, 8.5f)
                lineTo(15.5f, 12.0f)
                lineTo(14.0f, 15.5f)
                lineTo(10.0f, 15.5f)
                lineTo(8.5f, 12.0f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Cloud icon.
     */
    val Cloud: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselCloud",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(6.5f, 19.5f)
                lineTo(18.0f, 19.5f)
                lineTo(21.5f, 16.0f)
                lineTo(21.5f, 14.0f)
                lineTo(19.0f, 11.5f)
                lineTo(19.0f, 9.5f)
                lineTo(16.5f, 6.0f)
                lineTo(12.0f, 4.5f)
                lineTo(7.5f, 6.5f)
                lineTo(5.5f, 9.5f)
                lineTo(2.5f, 12.0f)
                lineTo(2.5f, 16.0f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Upload icon.
     */
    val Upload: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselUpload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Ascending arrowhead
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(6.5f, 8.5f)
                lineTo(12.0f, 3.0f)
                lineTo(17.5f, 8.5f)
            }
            // Vertical arrow stem
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(12.0f, 3.5f)
                lineTo(12.0f, 16.0f)
            }
            // Chiseled tray base
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(3.5f, 14.5f)
                lineTo(3.5f, 20.5f)
                lineTo(20.5f, 20.5f)
                lineTo(20.5f, 14.5f)
            }
        }.build()
    }

    /**
     * Chiseled regular Download icon.
     */
    val Download: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselDownload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Descending arrowhead
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(6.5f, 10.5f)
                lineTo(12.0f, 16.0f)
                lineTo(17.5f, 10.5f)
            }
            // Vertical arrow stem
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(12.0f, 3.0f)
                lineTo(12.0f, 15.5f)
            }
            // Chiseled tray base
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(3.5f, 14.5f)
                lineTo(3.5f, 20.5f)
                lineTo(20.5f, 20.5f)
                lineTo(20.5f, 14.5f)
            }
        }.build()
    }

    /**
     * Chiseled regular Trash / Delete icon.
     */
    val Trash: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselTrash",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top lid with handle
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(9.0f, 5.0f)
                lineTo(15.0f, 5.0f)
                moveTo(3.5f, 5.0f)
                lineTo(20.5f, 5.0f)
            }
            // Chiseled bin body
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(5.5f, 5.0f)
                lineTo(6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                lineTo(18.5f, 5.0f)
            }
            // Vertical internal ribs
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(10.0f, 8.5f)
                lineTo(10.0f, 16.5f)
                moveTo(14.0f, 8.5f)
                lineTo(14.0f, 16.5f)
            }
        }.build()
    }

    /**
     * Chiseled regular File document icon.
     */
    val File: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselFile",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Dog-eared perimeter
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4.5f, 3.0f)
                lineTo(14.0f, 3.0f)
                lineTo(19.5f, 8.5f)
                lineTo(19.5f, 21.0f)
                lineTo(4.5f, 21.0f)
                close()
            }
            // Fold flap
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(14.0f, 3.0f)
                lineTo(14.0f, 8.5f)
                lineTo(19.5f, 8.5f)
            }
            // Document text lines
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(8.0f, 12.5f)
                lineTo(16.0f, 12.5f)
                moveTo(8.0f, 16.0f)
                lineTo(14.0f, 16.0f)
            }
        }.build()
    }

    /**
     * Chiseled regular Lock icon.
     */
    val Lock: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselLock",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Shackle
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(7.5f, 10.0f)
                lineTo(7.5f, 6.5f)
                lineTo(10.0f, 3.5f)
                lineTo(14.0f, 3.5f)
                lineTo(16.5f, 6.5f)
                lineTo(16.5f, 10.0f)
            }
            // Body
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4.5f, 10.0f)
                lineTo(19.5f, 10.0f)
                lineTo(19.5f, 21.0f)
                lineTo(4.5f, 21.0f)
                close()
            }
            // Keyhole
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(12.0f, 13.5f)
                lineTo(12.0f, 17.0f)
            }
        }.build()
    }

    /**
     * Chiseled regular Shield icon.
     */
    val Shield: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselShield",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(12.0f, 3.0f)
                lineTo(20.0f, 5.5f)
                lineTo(20.0f, 12.0f)
                lineTo(12.0f, 21.0f)
                lineTo(4.0f, 12.0f)
                lineTo(4.0f, 5.5f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Star icon.
     */
    val Star: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselStar",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(12.0f, 2.5f)
                lineTo(15.0f, 8.5f)
                lineTo(21.5f, 9.5f)
                lineTo(16.8f, 14.0f)
                lineTo(18.0f, 20.5f)
                lineTo(12.0f, 17.5f)
                lineTo(6.0f, 20.5f)
                lineTo(7.2f, 14.0f)
                lineTo(2.5f, 9.5f)
                lineTo(9.0f, 8.5f)
                close()
            }
        }.build()
    }

    /**
     * Chiseled regular Check icon.
     */
    val Check: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselCheck",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4.5f, 12.5f)
                lineTo(9.5f, 17.5f)
                lineTo(19.5f, 6.5f)
            }
        }.build()
    }

    /**
     * Chiseled regular ArrowBack icon.
     */
    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselArrowBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(11.0f, 5.0f)
                lineTo(4.0f, 12.0f)
                lineTo(11.0f, 19.0f)
                moveTo(4.5f, 12.0f)
                lineTo(20.0f, 12.0f)
            }
        }.build()
    }

    /**
     * Chiseled regular User profile icon.
     */
    val User: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselUser",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Hexagonal head
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(9.5f, 4.0f)
                lineTo(14.5f, 4.0f)
                lineTo(17.0f, 7.5f)
                lineTo(14.5f, 11.0f)
                lineTo(9.5f, 11.0f)
                lineTo(7.0f, 7.5f)
                close()
            }
            // Chiseled shoulders
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4.0f, 20.0f)
                lineTo(5.5f, 15.5f)
                lineTo(9.5f, 13.5f)
                lineTo(14.5f, 13.5f)
                lineTo(18.5f, 15.5f)
                lineTo(20.0f, 20.0f)
            }
        }.build()
    }

    val HouseFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselHouseFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = StrokeBrush,
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(12f, 2.6f)
                lineTo(22f, 10.6f)
                lineTo(19.5f, 10.6f)
                lineTo(19.5f, 20.8f)
                lineTo(14.6f, 20.8f)
                lineTo(14.6f, 13.8f)
                lineTo(9.4f, 13.8f)
                lineTo(9.4f, 20.8f)
                lineTo(4.5f, 20.8f)
                lineTo(4.5f, 10.6f)
                lineTo(2f, 10.6f)
                close()
            }
        }.build()
    }

    val FolderFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselFolderFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = StrokeBrush) {
                moveTo(2.5f, 5.0f)
                lineTo(9.4f, 5.0f)
                lineTo(11.4f, 7.4f)
                lineTo(21.5f, 7.4f)
                lineTo(21.5f, 19.2f)
                lineTo(2.5f, 19.2f)
                close()
            }
        }.build()
    }

    val SearchFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselSearchFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = StrokeBrush) {
                moveTo(7.6f, 3.0f)
                lineTo(13.4f, 3.0f)
                lineTo(17.5f, 7.1f)
                lineTo(17.5f, 12.9f)
                lineTo(13.4f, 17.0f)
                lineTo(7.6f, 17.0f)
                lineTo(3.5f, 12.9f)
                lineTo(3.5f, 7.1f)
                close()
            }
            path(
                stroke = StrokeBrush,
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(15.5f, 15.0f)
                lineTo(20.8f, 20.3f)
            }
        }.build()
    }

    val GridToolsFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChiselGridToolsFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = StrokeBrush) {
                moveTo(3.25f, 3.25f)
                lineTo(10.5f, 3.25f)
                lineTo(10.5f, 10.5f)
                lineTo(3.25f, 10.5f)
                close()
            }
            path(fill = StrokeBrush) {
                moveTo(13.5f, 3.25f)
                lineTo(18.6f, 3.25f)
                lineTo(20.75f, 5.4f)
                lineTo(20.75f, 10.5f)
                lineTo(13.5f, 10.5f)
                close()
            }
            path(fill = StrokeBrush) {
                moveTo(3.25f, 13.5f)
                lineTo(10.5f, 13.5f)
                lineTo(10.5f, 20.75f)
                lineTo(3.25f, 20.75f)
                close()
            }
            path(fill = StrokeBrush) {
                moveTo(13.5f, 13.5f)
                lineTo(20.75f, 13.5f)
                lineTo(20.75f, 20.75f)
                lineTo(13.5f, 20.75f)
                close()
            }
        }.build()
    }
}
