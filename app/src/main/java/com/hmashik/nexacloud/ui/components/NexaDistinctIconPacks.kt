package com.hmashik.nexacloud.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private val Ink = SolidColor(Color.Black)

private inline fun buildIcon24(
    name: String,
    block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply(block).build()

private fun ImageVector.Builder.strokePath(
    width: Float = 1.6f,
    cap: StrokeCap = StrokeCap.Round,
    join: StrokeJoin = StrokeJoin.Round,
    fill: SolidColor? = null,
    fillAlpha: Float = 1f,
    pathData: PathBuilder.() -> Unit
) {
    path(
        fill = fill,
        fillAlpha = fillAlpha,
        stroke = Ink,
        strokeLineWidth = width,
        strokeLineCap = cap,
        strokeLineJoin = join,
        pathFillType = PathFillType.NonZero,
        pathBuilder = pathData
    )
}

private fun ImageVector.Builder.fillPath(
    alpha: Float = 1f,
    pathFillType: PathFillType = PathFillType.NonZero,
    pathData: PathBuilder.() -> Unit
) {
    path(
        fill = Ink,
        fillAlpha = alpha,
        pathFillType = pathFillType,
        pathBuilder = pathData
    )
}

/**
 * 1. Ultra-fine 1.15f architectural hairline wireframe icons (OUTLINED_CRISP).
 * Visually ultra-light, spacious, and precision-drafted.
 */
object NexaHairlineIcons {
    private const val W = 1.15f

    val Home: ImageVector by lazy {
        buildIcon24("HairlineHome") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(3.0f, 10.5f); lineTo(12.0f, 3.2f); lineTo(21.0f, 10.5f)
                moveTo(5.5f, 8.6f); lineTo(5.5f, 20.5f); lineTo(18.5f, 20.5f); lineTo(18.5f, 8.6f)
                moveTo(10.0f, 20.5f); lineTo(10.0f, 14.5f); lineTo(14.0f, 14.5f); lineTo(14.0f, 20.5f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("HairlineFolder") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(2.5f, 5.5f); lineTo(9.0f, 5.5f); lineTo(11.0f, 7.5f); lineTo(21.5f, 7.5f)
                lineTo(21.5f, 19.0f); lineTo(2.5f, 19.0f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("HairlineSearch") {
            strokePath(W, StrokeCap.Round, StrokeJoin.Round) {
                moveTo(10.5f, 4.0f)
                arcTo(6.5f, 6.5f, 0f, true, true, 10.49f, 4.0f)
                moveTo(15.3f, 15.3f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("HairlineTools") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(3.5f, 3.5f); lineTo(10.0f, 3.5f); lineTo(10.0f, 10.0f); lineTo(3.5f, 10.0f); close()
                moveTo(14.0f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.0f); lineTo(14.0f, 10.0f); close()
                moveTo(3.5f, 14.0f); lineTo(10.0f, 14.0f); lineTo(10.0f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(17.25f, 14.0f); lineTo(17.25f, 20.5f)
                moveTo(14.0f, 17.25f); lineTo(20.5f, 17.25f)
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("HairlineCloud") {
            strokePath(W) {
                moveTo(6.5f, 18.5f); lineTo(18.0f, 18.5f)
                curveTo(20.4f, 18.5f, 21.8f, 16.5f, 21.4f, 14.2f)
                curveTo(21.0f, 12.2f, 19.2f, 11.2f, 17.5f, 11.3f)
                curveTo(17.0f, 7.6f, 14.0f, 5.5f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.5f, 13.2f, 2.5f, 15.2f)
                curveTo(2.5f, 17.2f, 4.2f, 18.5f, 6.5f, 18.5f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("HairlineUpload") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(7.5f, 8.5f); lineTo(12.0f, 4.0f); lineTo(16.5f, 8.5f)
                moveTo(12.0f, 4.2f); lineTo(12.0f, 16.0f)
                moveTo(4.0f, 15.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 15.5f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("HairlineDownload") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(7.5f, 11.5f); lineTo(12.0f, 16.0f); lineTo(16.5f, 11.5f)
                moveTo(12.0f, 4.0f); lineTo(12.0f, 15.8f)
                moveTo(4.0f, 15.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 15.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        buildIcon24("HairlineSettings") {
            strokePath(W) {
                moveTo(12.0f, 8.5f); arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 8.5f)
                moveTo(12.0f, 3.0f); lineTo(12.0f, 5.2f)
                moveTo(12.0f, 18.8f); lineTo(12.0f, 21.0f)
                moveTo(3.0f, 12.0f); lineTo(5.2f, 12.0f)
                moveTo(18.8f, 12.0f); lineTo(21.0f, 12.0f)
                moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Star: ImageVector by lazy {
        buildIcon24("HairlineStar") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(12.0f, 3.0f); lineTo(14.7f, 8.7f); lineTo(21.0f, 9.5f)
                lineTo(16.4f, 13.8f); lineTo(17.6f, 20.0f); lineTo(12.0f, 17.0f)
                lineTo(6.4f, 20.0f); lineTo(7.6f, 13.8f); lineTo(3.0f, 9.5f)
                lineTo(9.3f, 8.7f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("HairlineLock") {
            strokePath(W) {
                moveTo(8.0f, 10.5f); lineTo(8.0f, 7.5f)
                curveTo(8.0f, 5.0f, 16.0f, 5.0f, 16.0f, 7.5f); lineTo(16.0f, 10.5f)
                moveTo(5.0f, 10.5f); lineTo(19.0f, 10.5f); lineTo(19.0f, 20.5f); lineTo(5.0f, 20.5f); close()
                moveTo(12.0f, 14.0f); lineTo(12.0f, 17.0f)
            }
        }
    }
}

/**
 * 2. Translucent layered two-tone glass icons (TWO_TONE_GLASS).
 * Distinct frosted tinted base + sharp outline stroke.
 */
object NexaTwoToneGlassIcons {
    private const val GLASS_ALPHA = 0.28f
    private const val SW = 1.65f

    val Home: ImageVector by lazy {
        buildIcon24("GlassHome") {
            fillPath(GLASS_ALPHA) {
                moveTo(4.0f, 10.5f); lineTo(12.0f, 3.5f); lineTo(20.0f, 10.5f)
                lineTo(20.0f, 20.5f); lineTo(4.0f, 20.5f); close()
            }
            strokePath(SW) {
                moveTo(3.0f, 10.8f); lineTo(12.0f, 3.2f); lineTo(21.0f, 10.8f)
                moveTo(5.0f, 9.2f); lineTo(5.0f, 20.5f); lineTo(19.0f, 20.5f); lineTo(19.0f, 9.2f)
                moveTo(9.5f, 20.5f); lineTo(9.5f, 14.0f); lineTo(14.5f, 14.0f); lineTo(14.5f, 20.5f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("GlassFolder") {
            fillPath(GLASS_ALPHA) {
                moveTo(2.5f, 5.5f); lineTo(9.5f, 5.5f); lineTo(11.5f, 7.8f)
                lineTo(21.5f, 7.8f); lineTo(21.5f, 19.2f); lineTo(2.5f, 19.2f); close()
            }
            strokePath(SW) {
                moveTo(2.5f, 5.5f); lineTo(9.5f, 5.5f); lineTo(11.5f, 7.8f)
                lineTo(21.5f, 7.8f); lineTo(21.5f, 19.2f); lineTo(2.5f, 19.2f); close()
                moveTo(2.5f, 10.5f); lineTo(21.5f, 10.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("GlassSearch") {
            fillPath(GLASS_ALPHA) {
                moveTo(10.5f, 4.0f); arcTo(6.5f, 6.5f, 0f, true, true, 10.49f, 4.0f); close()
            }
            strokePath(SW) {
                moveTo(10.5f, 4.0f); arcTo(6.5f, 6.5f, 0f, true, true, 10.49f, 4.0f)
                moveTo(15.4f, 15.4f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("GlassTools") {
            fillPath(GLASS_ALPHA) {
                moveTo(3.5f, 3.5f); lineTo(10.2f, 3.5f); lineTo(10.2f, 10.2f); lineTo(3.5f, 10.2f); close()
                moveTo(13.8f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.2f); lineTo(13.8f, 10.2f); close()
                moveTo(3.5f, 13.8f); lineTo(10.2f, 13.8f); lineTo(10.2f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(13.8f, 13.8f); lineTo(20.5f, 13.8f); lineTo(20.5f, 20.5f); lineTo(13.8f, 20.5f); close()
            }
            strokePath(SW) {
                moveTo(3.5f, 3.5f); lineTo(10.2f, 3.5f); lineTo(10.2f, 10.2f); lineTo(3.5f, 10.2f); close()
                moveTo(13.8f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.2f); lineTo(13.8f, 10.2f); close()
                moveTo(3.5f, 13.8f); lineTo(10.2f, 13.8f); lineTo(10.2f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(13.8f, 13.8f); lineTo(20.5f, 13.8f); lineTo(20.5f, 20.5f); lineTo(13.8f, 20.5f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("GlassCloud") {
            fillPath(GLASS_ALPHA) {
                moveTo(6.5f, 18.8f); lineTo(18.0f, 18.8f)
                curveTo(20.5f, 18.8f, 21.8f, 16.8f, 21.5f, 14.3f)
                curveTo(21.1f, 12.2f, 19.2f, 11.2f, 17.5f, 11.3f)
                curveTo(17.0f, 7.6f, 14.0f, 5.5f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.5f, 13.2f, 2.5f, 15.2f)
                curveTo(2.5f, 17.3f, 4.2f, 18.8f, 6.5f, 18.8f); close()
            }
            strokePath(SW) {
                moveTo(6.5f, 18.8f); lineTo(18.0f, 18.8f)
                curveTo(20.5f, 18.8f, 21.8f, 16.8f, 21.5f, 14.3f)
                curveTo(21.1f, 12.2f, 19.2f, 11.2f, 17.5f, 11.3f)
                curveTo(17.0f, 7.6f, 14.0f, 5.5f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.5f, 13.2f, 2.5f, 15.2f)
                curveTo(2.5f, 17.3f, 4.2f, 18.8f, 6.5f, 18.8f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("GlassUpload") {
            fillPath(GLASS_ALPHA) {
                moveTo(4.0f, 14.0f); lineTo(20.0f, 14.0f); lineTo(20.0f, 20.0f); lineTo(4.0f, 20.0f); close()
            }
            strokePath(SW) {
                moveTo(7.5f, 8.5f); lineTo(12.0f, 3.8f); lineTo(16.5f, 8.5f)
                moveTo(12.0f, 4.0f); lineTo(12.0f, 16.0f)
                moveTo(4.0f, 14.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 14.5f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("GlassDownload") {
            fillPath(GLASS_ALPHA) {
                moveTo(4.0f, 14.0f); lineTo(20.0f, 14.0f); lineTo(20.0f, 20.0f); lineTo(4.0f, 20.0f); close()
            }
            strokePath(SW) {
                moveTo(7.5f, 11.5f); lineTo(12.0f, 16.0f); lineTo(16.5f, 11.5f)
                moveTo(12.0f, 4.0f); lineTo(12.0f, 15.8f)
                moveTo(4.0f, 14.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 14.5f)
            }
        }
    }

    val Star: ImageVector by lazy {
        buildIcon24("GlassStar") {
            fillPath(GLASS_ALPHA) {
                moveTo(12.0f, 3.0f); lineTo(14.8f, 8.7f); lineTo(21.0f, 9.6f)
                lineTo(16.5f, 14.0f); lineTo(17.6f, 20.2f); lineTo(12.0f, 17.2f)
                lineTo(6.4f, 20.2f); lineTo(7.5f, 14.0f); lineTo(3.0f, 9.6f)
                lineTo(9.2f, 8.7f); close()
            }
            strokePath(SW) {
                moveTo(12.0f, 3.0f); lineTo(14.8f, 8.7f); lineTo(21.0f, 9.6f)
                lineTo(16.5f, 14.0f); lineTo(17.6f, 20.2f); lineTo(12.0f, 17.2f)
                lineTo(6.4f, 20.2f); lineTo(7.5f, 14.0f); lineTo(3.0f, 9.6f)
                lineTo(9.2f, 8.7f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("GlassLock") {
            fillPath(GLASS_ALPHA) {
                moveTo(5.0f, 10.5f); lineTo(19.0f, 10.5f); lineTo(19.0f, 20.5f); lineTo(5.0f, 20.5f); close()
            }
            strokePath(SW) {
                moveTo(8.0f, 10.5f); lineTo(8.0f, 7.5f)
                curveTo(8.0f, 5.0f, 16.0f, 5.0f, 16.0f, 7.5f); lineTo(16.0f, 10.5f)
                moveTo(5.0f, 10.5f); lineTo(19.0f, 10.5f); lineTo(19.0f, 20.5f); lineTo(5.0f, 20.5f); close()
                moveTo(12.0f, 14.0f); lineTo(12.0f, 17.0f)
            }
        }
    }
}

/**
 * 3. Scandinavian / Nothing-inspired broken-line + signature accent dot icons (MINIMAL_LINE).
 */
object NexaMinimalDotIcons {
    private const val SW = 1.6f

    private fun PathBuilder.dot(cx: Float, cy: Float, r: Float = 1.45f) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
    }

    val Home: ImageVector by lazy {
        buildIcon24("DotHome") {
            strokePath(SW) {
                moveTo(3.2f, 10.2f); lineTo(12.0f, 3.2f); lineTo(20.8f, 10.2f)
                moveTo(5.2f, 12.2f); lineTo(5.2f, 20.2f); lineTo(18.8f, 20.2f); lineTo(18.8f, 12.2f)
            }
            fillPath { dot(12.0f, 15.2f, 1.8f) }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("DotFolder") {
            strokePath(SW) {
                moveTo(3.0f, 6.0f); lineTo(9.2f, 6.0f); lineTo(11.2f, 8.2f); lineTo(21.0f, 8.2f)
                lineTo(21.0f, 18.8f); lineTo(3.0f, 18.8f); lineTo(3.0f, 10.2f)
            }
            fillPath { dot(16.8f, 14.2f, 1.6f) }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("DotSearch") {
            strokePath(SW) {
                moveTo(10.5f, 4.0f)
                arcTo(6.5f, 6.5f, 0f, true, true, 4.4f, 12.7f)
                moveTo(15.3f, 15.3f); lineTo(20.5f, 20.5f)
            }
            fillPath { dot(10.5f, 10.5f, 1.55f) }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("DotTools") {
            strokePath(SW) {
                moveTo(4.0f, 4.0f); lineTo(9.8f, 4.0f); lineTo(9.8f, 9.8f); lineTo(4.0f, 9.8f); close()
                moveTo(14.2f, 4.0f); lineTo(20.0f, 4.0f); lineTo(20.0f, 9.8f)
                moveTo(4.0f, 14.2f); lineTo(4.0f, 20.0f); lineTo(9.8f, 20.0f)
                moveTo(14.2f, 14.2f); lineTo(20.0f, 14.2f); lineTo(20.0f, 20.0f); lineTo(14.2f, 20.0f); close()
            }
            fillPath {
                dot(17.1f, 6.9f, 1.45f)
                dot(6.9f, 17.1f, 1.45f)
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("DotCloud") {
            strokePath(SW) {
                moveTo(8.5f, 18.2f); lineTo(17.8f, 18.2f)
                curveTo(20.4f, 18.2f, 21.8f, 16.0f, 21.2f, 13.7f)
                curveTo(20.7f, 11.7f, 18.8f, 10.8f, 17.1f, 10.9f)
                curveTo(16.6f, 7.2f, 13.6f, 5.2f, 10.3f, 5.8f)
                curveTo(7.4f, 6.3f, 5.8f, 8.6f, 5.8f, 11.0f)
                curveTo(3.6f, 11.4f, 2.4f, 13.2f, 2.6f, 15.2f)
            }
            fillPath { dot(4.8f, 18.0f, 1.5f) }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("DotUpload") {
            strokePath(SW) {
                moveTo(7.5f, 8.8f); lineTo(12.0f, 4.0f); lineTo(16.5f, 8.8f)
                moveTo(12.0f, 4.5f); lineTo(12.0f, 14.5f)
                moveTo(4.0f, 16.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 16.5f)
            }
            fillPath { dot(12.0f, 17.2f, 1.45f) }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("DotDownload") {
            strokePath(SW) {
                moveTo(7.5f, 11.2f); lineTo(12.0f, 16.0f); lineTo(16.5f, 11.2f)
                moveTo(12.0f, 6.0f); lineTo(12.0f, 15.5f)
                moveTo(4.0f, 16.5f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 16.5f)
            }
            fillPath { dot(12.0f, 3.6f, 1.45f) }
        }
    }

    val Settings: ImageVector by lazy {
        buildIcon24("DotSettings") {
            strokePath(SW) {
                moveTo(12.0f, 4.5f)
                arcTo(7.5f, 7.5f, 0f, true, true, 5.2f, 15.1f)
            }
            fillPath {
                dot(12.0f, 12.0f, 2.2f)
                dot(5.2f, 18.2f, 1.45f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("DotLock") {
            strokePath(SW) {
                moveTo(8.0f, 10.5f); lineTo(8.0f, 7.5f)
                curveTo(8.0f, 4.8f, 16.0f, 4.8f, 16.0f, 7.5f); lineTo(16.0f, 10.5f)
                moveTo(5.0f, 13.5f); lineTo(5.0f, 20.2f); lineTo(19.0f, 20.2f); lineTo(19.0f, 10.5f); lineTo(8.5f, 10.5f)
            }
            fillPath { dot(12.0f, 15.5f, 1.65f) }
        }
    }

    val Star: ImageVector by lazy {
        buildIcon24("DotStar") {
            strokePath(SW) {
                moveTo(12.0f, 3.2f); lineTo(14.8f, 8.8f); lineTo(21.0f, 9.7f)
                lineTo(16.5f, 14.0f); lineTo(17.5f, 20.0f); lineTo(12.0f, 17.2f)
                lineTo(6.5f, 20.0f); lineTo(7.5f, 14.0f); lineTo(3.5f, 10.2f)
            }
            fillPath { dot(6.2f, 7.4f, 1.45f) }
        }
    }

    val Transfer: ImageVector by lazy {
        buildIcon24("DotTransfer") {
            strokePath(SW) {
                moveTo(8.0f, 5.0f); lineTo(8.0f, 16.5f)
                moveTo(4.8f, 8.2f); lineTo(8.0f, 5.0f); lineTo(11.2f, 8.2f)
                moveTo(16.0f, 19.0f); lineTo(16.0f, 7.5f)
                moveTo(12.8f, 15.8f); lineTo(16.0f, 19.0f); lineTo(19.2f, 15.8f)
            }
            fillPath {
                dot(8.0f, 19.2f, 1.3f)
                dot(16.0f, 4.8f, 1.3f)
            }
        }
    }
}

/**
 * 4. Cupertino Squircle-Framed icons (IOS_MODERN).
 * Every icon lives inside or echoes an Apple-inspired soft continuous squircle badge.
 */
object NexaCupertinoSquircleIcons {
    private const val SW = 1.9f

    private fun ImageVector.Builder.squircleFrame() {
        strokePath(1.5f) {
            moveTo(7.5f, 2.5f); lineTo(16.5f, 2.5f)
            curveTo(20.0f, 2.5f, 21.5f, 4.0f, 21.5f, 7.5f); lineTo(21.5f, 16.5f)
            curveTo(21.5f, 20.0f, 20.0f, 21.5f, 16.5f, 21.5f); lineTo(7.5f, 21.5f)
            curveTo(4.0f, 21.5f, 2.5f, 20.0f, 2.5f, 16.5f); lineTo(2.5f, 7.5f)
            curveTo(2.5f, 4.0f, 4.0f, 2.5f, 7.5f, 2.5f); close()
        }
    }

    val Home: ImageVector by lazy {
        buildIcon24("CupertinoHome") {
            squircleFrame()
            strokePath(SW) {
                moveTo(6.8f, 11.4f); lineTo(12.0f, 7.0f); lineTo(17.2f, 11.4f)
                moveTo(8.3f, 10.6f); lineTo(8.3f, 17.0f); lineTo(15.7f, 17.0f); lineTo(15.7f, 10.6f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("CupertinoFolder") {
            squircleFrame()
            strokePath(SW) {
                moveTo(6.2f, 8.2f); lineTo(10.2f, 8.2f); lineTo(11.6f, 9.8f); lineTo(17.8f, 9.8f)
                lineTo(17.8f, 16.2f); lineTo(6.2f, 16.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("CupertinoSearch") {
            squircleFrame()
            strokePath(SW) {
                moveTo(11.0f, 7.0f); arcTo(4.0f, 4.0f, 0f, true, true, 10.99f, 7.0f)
                moveTo(13.9f, 13.9f); lineTo(17.2f, 17.2f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("CupertinoTools") {
            squircleFrame()
            fillPath {
                moveTo(7.2f, 7.2f); lineTo(11.0f, 7.2f); lineTo(11.0f, 11.0f); lineTo(7.2f, 11.0f); close()
                moveTo(13.0f, 7.2f); lineTo(16.8f, 7.2f); lineTo(16.8f, 11.0f); lineTo(13.0f, 11.0f); close()
                moveTo(7.2f, 13.0f); lineTo(11.0f, 13.0f); lineTo(11.0f, 16.8f); lineTo(7.2f, 16.8f); close()
                moveTo(13.0f, 13.0f); lineTo(16.8f, 13.0f); lineTo(16.8f, 16.8f); lineTo(13.0f, 16.8f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("CupertinoCloud") {
            squircleFrame()
            strokePath(SW) {
                moveTo(8.2f, 15.8f); lineTo(15.8f, 15.8f)
                curveTo(17.4f, 15.8f, 18.2f, 14.5f, 17.9f, 13.0f)
                curveTo(17.6f, 11.6f, 16.3f, 11.1f, 15.2f, 11.2f)
                curveTo(14.8f, 8.9f, 12.8f, 7.6f, 10.8f, 8.0f)
                curveTo(9.1f, 8.4f, 8.1f, 9.8f, 8.0f, 11.4f)
                curveTo(6.6f, 11.7f, 5.8f, 12.8f, 6.0f, 14.0f)
                curveTo(6.1f, 15.1f, 7.0f, 15.8f, 8.2f, 15.8f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("CupertinoUpload") {
            squircleFrame()
            strokePath(SW) {
                moveTo(8.5f, 10.2f); lineTo(12.0f, 6.7f); lineTo(15.5f, 10.2f)
                moveTo(12.0f, 7.0f); lineTo(12.0f, 14.5f)
                moveTo(7.5f, 16.8f); lineTo(16.5f, 16.8f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("CupertinoDownload") {
            squircleFrame()
            strokePath(SW) {
                moveTo(8.5f, 12.0f); lineTo(12.0f, 15.5f); lineTo(15.5f, 12.0f)
                moveTo(12.0f, 6.8f); lineTo(12.0f, 15.0f)
                moveTo(7.5f, 17.2f); lineTo(16.5f, 17.2f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        buildIcon24("CupertinoSettings") {
            squircleFrame()
            strokePath(SW) {
                moveTo(12.0f, 9.2f); arcTo(2.8f, 2.8f, 0f, true, true, 11.99f, 9.2f)
                moveTo(12.0f, 6.0f); lineTo(12.0f, 7.4f)
                moveTo(12.0f, 16.6f); lineTo(12.0f, 18.0f)
                moveTo(6.0f, 12.0f); lineTo(7.4f, 12.0f)
                moveTo(16.6f, 12.0f); lineTo(18.0f, 12.0f)
            }
        }
    }

    val Star: ImageVector by lazy {
        buildIcon24("CupertinoStar") {
            squircleFrame()
            strokePath(SW) {
                moveTo(12.0f, 6.3f); lineTo(13.7f, 9.8f); lineTo(17.5f, 10.4f)
                lineTo(14.7f, 13.0f); lineTo(15.4f, 16.8f); lineTo(12.0f, 15.0f)
                lineTo(8.6f, 16.8f); lineTo(9.3f, 13.0f); lineTo(6.5f, 10.4f)
                lineTo(10.3f, 9.8f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("CupertinoLock") {
            squircleFrame()
            strokePath(SW) {
                moveTo(9.2f, 11.0f); lineTo(9.2f, 9.0f)
                curveTo(9.2f, 7.0f, 14.8f, 7.0f, 14.8f, 9.0f); lineTo(14.8f, 11.0f)
                moveTo(7.5f, 11.0f); lineTo(16.5f, 11.0f); lineTo(16.5f, 16.8f); lineTo(7.5f, 16.8f); close()
            }
        }
    }

    val Transfer: ImageVector by lazy {
        buildIcon24("CupertinoTransfer") {
            squircleFrame()
            strokePath(SW) {
                moveTo(9.2f, 7.2f); lineTo(9.2f, 15.8f)
                moveTo(7.0f, 9.5f); lineTo(9.2f, 7.2f); lineTo(11.4f, 9.5f)
                moveTo(14.8f, 16.8f); lineTo(14.8f, 8.2f)
                moveTo(12.6f, 14.5f); lineTo(14.8f, 16.8f); lineTo(17.0f, 14.5f)
            }
        }
    }
}

/**
 * 5. Offset Duo-Block icons (DUO_ACCENT).
 * Bold solid offset accent shadow block paired with crisp foreground geometry.
 */
object NexaDuoBlockIcons {
    private const val SW = 1.75f
    private const val ACCENT_ALPHA = 0.34f

    val Home: ImageVector by lazy {
        buildIcon24("DuoHome") {
            fillPath(ACCENT_ALPHA) {
                moveTo(7.0f, 10.5f); lineTo(19.5f, 10.5f); lineTo(19.5f, 20.5f); lineTo(7.0f, 20.5f); close()
            }
            strokePath(SW) {
                moveTo(3.0f, 10.6f); lineTo(11.5f, 3.5f); lineTo(20.0f, 10.6f)
                moveTo(4.8f, 9.2f); lineTo(4.8f, 20.2f); lineTo(18.2f, 20.2f); lineTo(18.2f, 9.2f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("DuoFolder") {
            fillPath(ACCENT_ALPHA) {
                moveTo(5.0f, 9.0f); lineTo(21.5f, 9.0f); lineTo(21.5f, 19.8f); lineTo(5.0f, 19.8f); close()
            }
            strokePath(SW) {
                moveTo(2.5f, 5.2f); lineTo(9.2f, 5.2f); lineTo(11.2f, 7.5f)
                lineTo(20.0f, 7.5f); lineTo(20.0f, 18.2f); lineTo(2.5f, 18.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("DuoSearch") {
            fillPath(ACCENT_ALPHA) {
                moveTo(12.2f, 5.2f); arcTo(6.0f, 6.0f, 0f, true, true, 12.19f, 5.2f); close()
            }
            strokePath(SW) {
                moveTo(9.8f, 4.0f); arcTo(5.8f, 5.8f, 0f, true, true, 9.79f, 4.0f)
                moveTo(14.2f, 14.2f); lineTo(19.8f, 19.8f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("DuoTools") {
            fillPath(ACCENT_ALPHA) {
                moveTo(5.2f, 5.2f); lineTo(11.0f, 5.2f); lineTo(11.0f, 11.0f); lineTo(5.2f, 11.0f); close()
                moveTo(14.8f, 14.8f); lineTo(20.8f, 14.8f); lineTo(20.8f, 20.8f); lineTo(14.8f, 20.8f); close()
            }
            strokePath(SW) {
                moveTo(3.5f, 3.5f); lineTo(9.8f, 3.5f); lineTo(9.8f, 9.8f); lineTo(3.5f, 9.8f); close()
                moveTo(13.5f, 3.5f); lineTo(19.8f, 3.5f); lineTo(19.8f, 9.8f); lineTo(13.5f, 9.8f); close()
                moveTo(3.5f, 13.5f); lineTo(9.8f, 13.5f); lineTo(9.8f, 19.8f); lineTo(3.5f, 19.8f); close()
                moveTo(13.5f, 13.5f); lineTo(19.8f, 13.5f); lineTo(19.8f, 19.8f); lineTo(13.5f, 19.8f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("DuoCloud") {
            fillPath(ACCENT_ALPHA) {
                moveTo(7.5f, 19.8f); lineTo(19.2f, 19.8f)
                curveTo(21.4f, 19.8f, 22.5f, 18.0f, 22.2f, 15.8f)
                curveTo(21.8f, 13.8f, 20.0f, 12.8f, 18.5f, 12.9f)
                curveTo(18.0f, 9.4f, 15.0f, 7.6f, 12.0f, 8.0f)
                curveTo(9.4f, 8.4f, 7.8f, 10.6f, 7.6f, 13.0f)
                curveTo(5.6f, 13.3f, 4.4f, 14.9f, 4.4f, 16.8f)
                curveTo(4.4f, 18.6f, 5.8f, 19.8f, 7.5f, 19.8f); close()
            }
            strokePath(SW) {
                moveTo(6.0f, 17.8f); lineTo(17.2f, 17.8f)
                curveTo(19.5f, 17.8f, 20.8f, 15.9f, 20.4f, 13.6f)
                curveTo(20.0f, 11.6f, 18.2f, 10.6f, 16.6f, 10.7f)
                curveTo(16.1f, 7.2f, 13.2f, 5.4f, 10.2f, 5.8f)
                curveTo(7.5f, 6.2f, 6.0f, 8.4f, 5.8f, 10.8f)
                curveTo(3.8f, 11.1f, 2.5f, 12.7f, 2.5f, 14.6f)
                curveTo(2.5f, 16.5f, 4.0f, 17.8f, 6.0f, 17.8f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("DuoUpload") {
            fillPath(ACCENT_ALPHA) {
                moveTo(5.5f, 14.5f); lineTo(20.5f, 14.5f); lineTo(20.5f, 21.0f); lineTo(5.5f, 21.0f); close()
            }
            strokePath(SW) {
                moveTo(7.2f, 8.2f); lineTo(11.5f, 3.5f); lineTo(15.8f, 8.2f)
                moveTo(11.5f, 3.8f); lineTo(11.5f, 15.5f)
                moveTo(3.5f, 14.0f); lineTo(3.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 14.0f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("DuoDownload") {
            fillPath(ACCENT_ALPHA) {
                moveTo(5.5f, 14.5f); lineTo(20.5f, 14.5f); lineTo(20.5f, 21.0f); lineTo(5.5f, 21.0f); close()
            }
            strokePath(SW) {
                moveTo(7.2f, 10.8f); lineTo(11.5f, 15.5f); lineTo(15.8f, 10.8f)
                moveTo(11.5f, 3.5f); lineTo(11.5f, 15.2f)
                moveTo(3.5f, 14.0f); lineTo(3.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 14.0f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        buildIcon24("DuoSettings") {
            fillPath(ACCENT_ALPHA) {
                moveTo(13.5f, 6.0f); arcTo(7.0f, 7.0f, 0f, true, true, 13.49f, 6.0f); close()
            }
            strokePath(SW) {
                moveTo(11.2f, 4.2f); arcTo(7.2f, 7.2f, 0f, true, true, 11.19f, 4.2f)
                moveTo(11.2f, 8.8f); arcTo(2.6f, 2.6f, 0f, true, true, 11.19f, 8.8f)
            }
        }
    }

    val Star: ImageVector by lazy {
        buildIcon24("DuoStar") {
            fillPath(ACCENT_ALPHA) {
                moveTo(13.5f, 4.5f); lineTo(16.2f, 10.0f); lineTo(22.2f, 10.8f)
                lineTo(17.8f, 15.0f); lineTo(18.9f, 21.0f); lineTo(13.5f, 18.2f)
                lineTo(8.1f, 21.0f); lineTo(9.2f, 15.0f); lineTo(4.8f, 10.8f)
                lineTo(10.8f, 10.0f); close()
            }
            strokePath(SW) {
                moveTo(11.2f, 3.0f); lineTo(13.9f, 8.5f); lineTo(19.9f, 9.3f)
                lineTo(15.5f, 13.5f); lineTo(16.6f, 19.5f); lineTo(11.2f, 16.7f)
                lineTo(5.8f, 19.5f); lineTo(6.9f, 13.5f); lineTo(2.5f, 9.3f)
                lineTo(8.5f, 8.5f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("DuoLock") {
            fillPath(ACCENT_ALPHA) {
                moveTo(7.0f, 11.5f); lineTo(20.5f, 11.5f); lineTo(20.5f, 21.2f); lineTo(7.0f, 21.2f); close()
            }
            strokePath(SW) {
                moveTo(8.0f, 10.0f); lineTo(8.0f, 7.2f)
                curveTo(8.0f, 4.5f, 15.0f, 4.5f, 15.0f, 7.2f); lineTo(15.0f, 10.0f)
                moveTo(4.5f, 10.0f); lineTo(18.5f, 10.0f); lineTo(18.5f, 19.8f); lineTo(4.5f, 19.8f); close()
            }
        }
    }
}

/**
 * 11. Neon Glow: Dual concentric strokes with luminous inner highlight trace (NEON_GLOW).
 */
object NexaNeonGlowIcons {
    private const val OUTER = 2.0f
    private const val INNER = 0.9f

    val Home: ImageVector by lazy {
        buildIcon24("NeonHome") {
            strokePath(OUTER) {
                moveTo(2.8f, 10.8f); lineTo(12.0f, 3.0f); lineTo(21.2f, 10.8f)
                moveTo(5.2f, 9.0f); lineTo(5.2f, 20.5f); lineTo(18.8f, 20.5f); lineTo(18.8f, 9.0f)
            }
            strokePath(INNER) {
                moveTo(7.4f, 10.4f); lineTo(12.0f, 6.4f); lineTo(16.6f, 10.4f)
                moveTo(9.8f, 20.5f); lineTo(9.8f, 14.4f); lineTo(14.2f, 14.4f); lineTo(14.2f, 20.5f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("NeonFolder") {
            strokePath(OUTER) {
                moveTo(2.6f, 5.4f); lineTo(9.4f, 5.4f); lineTo(11.4f, 7.6f)
                lineTo(21.4f, 7.6f); lineTo(21.4f, 19.4f); lineTo(2.6f, 19.4f); close()
            }
            strokePath(INNER) {
                moveTo(5.2f, 10.6f); lineTo(18.8f, 10.6f); lineTo(18.8f, 16.8f); lineTo(5.2f, 16.8f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("NeonSearch") {
            strokePath(OUTER) {
                moveTo(10.5f, 3.5f); arcTo(7.0f, 7.0f, 0f, true, true, 10.49f, 3.5f)
                moveTo(15.6f, 15.6f); lineTo(20.8f, 20.8f)
            }
            strokePath(INNER) {
                moveTo(10.5f, 6.2f); arcTo(4.3f, 4.3f, 0f, true, true, 10.49f, 6.2f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("NeonTools") {
            strokePath(OUTER) {
                moveTo(3.2f, 3.2f); lineTo(10.2f, 3.2f); lineTo(10.2f, 10.2f); lineTo(3.2f, 10.2f); close()
                moveTo(13.8f, 3.2f); lineTo(20.8f, 3.2f); lineTo(20.8f, 10.2f); lineTo(13.8f, 10.2f); close()
                moveTo(3.2f, 13.8f); lineTo(10.2f, 13.8f); lineTo(10.2f, 20.8f); lineTo(3.2f, 20.8f); close()
                moveTo(13.8f, 13.8f); lineTo(20.8f, 13.8f); lineTo(20.8f, 20.8f); lineTo(13.8f, 20.8f); close()
            }
            fillPath(0.28f) {
                moveTo(5.2f, 5.2f); lineTo(8.2f, 5.2f); lineTo(8.2f, 8.2f); lineTo(5.2f, 8.2f); close()
                moveTo(15.8f, 15.8f); lineTo(18.8f, 15.8f); lineTo(18.8f, 18.8f); lineTo(15.8f, 18.8f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("NeonCloud") {
            strokePath(OUTER) {
                moveTo(6.2f, 18.6f); lineTo(17.8f, 18.6f)
                curveTo(20.4f, 18.6f, 21.8f, 16.5f, 21.4f, 14.1f)
                curveTo(21.0f, 12.1f, 19.2f, 11.1f, 17.5f, 11.2f)
                curveTo(16.9f, 7.5f, 14.0f, 5.5f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.5f, 13.2f, 2.5f, 15.2f)
                curveTo(2.5f, 17.2f, 4.0f, 18.6f, 6.2f, 18.6f); close()
            }
            strokePath(INNER) {
                moveTo(7.4f, 16.2f); lineTo(16.6f, 16.2f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("NeonUpload") {
            strokePath(OUTER) {
                moveTo(7.0f, 9.2f); lineTo(12.0f, 4.0f); lineTo(17.0f, 9.2f)
                moveTo(12.0f, 4.2f); lineTo(12.0f, 16.0f)
                moveTo(3.5f, 15.2f); lineTo(3.5f, 20.2f); lineTo(20.5f, 20.2f); lineTo(20.5f, 15.2f)
            }
            strokePath(INNER) {
                moveTo(6.2f, 17.8f); lineTo(17.8f, 17.8f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("NeonDownload") {
            strokePath(OUTER) {
                moveTo(7.0f, 10.8f); lineTo(12.0f, 16.0f); lineTo(17.0f, 10.8f)
                moveTo(12.0f, 3.8f); lineTo(12.0f, 15.8f)
                moveTo(3.5f, 15.2f); lineTo(3.5f, 20.2f); lineTo(20.5f, 20.2f); lineTo(20.5f, 15.2f)
            }
            strokePath(INNER) {
                moveTo(6.2f, 17.8f); lineTo(17.8f, 17.8f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("NeonLock") {
            strokePath(OUTER) {
                moveTo(7.8f, 10.0f); lineTo(7.8f, 7.0f)
                curveTo(7.8f, 4.2f, 16.2f, 4.2f, 16.2f, 7.0f); lineTo(16.2f, 10.0f)
                moveTo(4.8f, 10.0f); lineTo(19.2f, 10.0f); lineTo(19.2f, 20.4f); lineTo(4.8f, 20.4f); close()
            }
            strokePath(INNER) {
                moveTo(12.0f, 13.0f); arcTo(2.0f, 2.0f, 0f, true, true, 11.99f, 13.0f)
            }
        }
    }
}

/**
 * 12. Pixel Retro: Crisp 8-bit stepped arcade pixel blocks (PIXEL_RETRO).
 */
object NexaPixelRetroIcons {
    private const val W = 1.75f

    val Home: ImageVector by lazy {
        buildIcon24("PixelHome") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(3.0f, 11.0f); lineTo(6.0f, 11.0f); lineTo(6.0f, 8.0f); lineTo(9.0f, 8.0f)
                lineTo(9.0f, 5.0f); lineTo(15.0f, 5.0f); lineTo(15.0f, 8.0f); lineTo(18.0f, 8.0f)
                lineTo(18.0f, 11.0f); lineTo(21.0f, 11.0f)
                moveTo(5.0f, 11.0f); lineTo(5.0f, 20.0f); lineTo(10.0f, 20.0f); lineTo(10.0f, 14.0f)
                lineTo(14.0f, 14.0f); lineTo(14.0f, 20.0f); lineTo(19.0f, 20.0f); lineTo(19.0f, 11.0f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("PixelFolder") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(3.0f, 5.0f); lineTo(9.5f, 5.0f); lineTo(9.5f, 7.5f); lineTo(21.0f, 7.5f)
                lineTo(21.0f, 19.0f); lineTo(3.0f, 19.0f); close()
                moveTo(6.0f, 11.0f); lineTo(18.0f, 11.0f)
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("PixelSearch") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(6.0f, 4.0f); lineTo(14.0f, 4.0f); lineTo(14.0f, 6.0f); lineTo(16.0f, 6.0f)
                lineTo(16.0f, 14.0f); lineTo(14.0f, 14.0f); lineTo(14.0f, 16.0f); lineTo(6.0f, 16.0f)
                lineTo(6.0f, 14.0f); lineTo(4.0f, 14.0f); lineTo(4.0f, 6.0f); lineTo(6.0f, 6.0f); close()
                moveTo(15.5f, 15.5f); lineTo(18.0f, 15.5f); lineTo(18.0f, 18.0f); lineTo(20.5f, 18.0f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("PixelTools") {
            fillPath {
                moveTo(3.5f, 3.5f); lineTo(10.0f, 3.5f); lineTo(10.0f, 10.0f); lineTo(3.5f, 10.0f); close()
                moveTo(14.0f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.0f); lineTo(14.0f, 10.0f); close()
                moveTo(3.5f, 14.0f); lineTo(10.0f, 14.0f); lineTo(10.0f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(14.0f, 14.0f); lineTo(20.5f, 14.0f); lineTo(20.5f, 20.5f); lineTo(14.0f, 20.5f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("PixelCloud") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(4.0f, 18.0f); lineTo(20.0f, 18.0f); lineTo(20.0f, 12.0f)
                lineTo(17.0f, 12.0f); lineTo(17.0f, 8.0f); lineTo(14.0f, 8.0f)
                lineTo(14.0f, 6.0f); lineTo(9.0f, 6.0f); lineTo(9.0f, 9.0f)
                lineTo(6.0f, 9.0f); lineTo(6.0f, 12.0f); lineTo(4.0f, 12.0f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("PixelUpload") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(12.0f, 4.0f); lineTo(12.0f, 16.0f)
                moveTo(7.0f, 9.0f); lineTo(9.5f, 9.0f); lineTo(9.5f, 6.5f); lineTo(14.5f, 6.5f)
                lineTo(14.5f, 9.0f); lineTo(17.0f, 9.0f)
                moveTo(4.0f, 16.0f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 16.0f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("PixelDownload") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(12.0f, 4.0f); lineTo(12.0f, 15.5f)
                moveTo(7.0f, 11.0f); lineTo(9.5f, 11.0f); lineTo(9.5f, 13.5f); lineTo(14.5f, 13.5f)
                lineTo(14.5f, 11.0f); lineTo(17.0f, 11.0f)
                moveTo(4.0f, 16.0f); lineTo(4.0f, 20.0f); lineTo(20.0f, 20.0f); lineTo(20.0f, 16.0f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        buildIcon24("PixelLock") {
            strokePath(W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(8.0f, 10.0f); lineTo(8.0f, 5.5f); lineTo(16.0f, 5.5f); lineTo(16.0f, 10.0f)
                moveTo(5.0f, 10.0f); lineTo(19.0f, 10.0f); lineTo(19.0f, 20.0f); lineTo(5.0f, 20.0f); close()
                moveTo(12.0f, 13.5f); lineTo(12.0f, 16.5f)
            }
        }
    }
}

/**
 * 13. Capsule Pill: Stadium pill-framed icons (CAPSULE_PILL).
 */
object NexaCapsulePillIcons {
    private const val FRAME = 1.4f
    private const val GLYPH = 1.6f

    private fun ImageVector.Builder.capsuleFrame() {
        strokePath(FRAME) {
            moveTo(7.5f, 3.2f); lineTo(16.5f, 3.2f)
            curveTo(20.0f, 3.2f, 21.8f, 6.2f, 21.8f, 12.0f)
            curveTo(21.8f, 17.8f, 20.0f, 20.8f, 16.5f, 20.8f)
            lineTo(7.5f, 20.8f)
            curveTo(4.0f, 20.8f, 2.2f, 17.8f, 2.2f, 12.0f)
            curveTo(2.2f, 6.2f, 4.0f, 3.2f, 7.5f, 3.2f); close()
        }
    }

    val Home: ImageVector by lazy {
        buildIcon24("PillHome") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(7.2f, 11.5f); lineTo(12.0f, 7.2f); lineTo(16.8f, 11.5f)
                moveTo(8.6f, 10.4f); lineTo(8.6f, 16.6f); lineTo(15.4f, 16.6f); lineTo(15.4f, 10.4f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("PillFolder") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(6.8f, 8.2f); lineTo(10.5f, 8.2f); lineTo(11.8f, 9.6f); lineTo(17.2f, 9.6f)
                lineTo(17.2f, 16.0f); lineTo(6.8f, 16.0f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("PillSearch") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(11.0f, 7.5f); arcTo(3.5f, 3.5f, 0f, true, true, 10.99f, 7.5f)
                moveTo(13.6f, 13.6f); lineTo(16.8f, 16.8f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("PillTools") {
            capsuleFrame()
            fillPath {
                moveTo(7.5f, 7.5f); lineTo(11.0f, 7.5f); lineTo(11.0f, 11.0f); lineTo(7.5f, 11.0f); close()
                moveTo(13.0f, 7.5f); lineTo(16.5f, 7.5f); lineTo(16.5f, 11.0f); lineTo(13.0f, 11.0f); close()
                moveTo(7.5f, 13.0f); lineTo(11.0f, 13.0f); lineTo(11.0f, 16.5f); lineTo(7.5f, 16.5f); close()
                moveTo(13.0f, 13.0f); lineTo(16.5f, 13.0f); lineTo(16.5f, 16.5f); lineTo(13.0f, 16.5f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("PillCloud") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(8.2f, 15.4f); lineTo(15.6f, 15.4f)
                curveTo(17.1f, 15.4f, 17.8f, 14.0f, 17.5f, 12.8f)
                curveTo(17.1f, 11.4f, 15.8f, 11.1f, 14.9f, 11.1f)
                curveTo(14.5f, 8.9f, 12.7f, 7.8f, 10.8f, 8.2f)
                curveTo(9.1f, 8.6f, 8.3f, 10.0f, 8.1f, 11.5f)
                curveTo(6.7f, 11.7f, 6.2f, 12.8f, 6.2f, 13.8f)
                curveTo(6.2f, 14.8f, 7.0f, 15.4f, 8.2f, 15.4f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        buildIcon24("PillUpload") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(9.0f, 10.6f); lineTo(12.0f, 7.4f); lineTo(15.0f, 10.6f)
                moveTo(12.0f, 7.6f); lineTo(12.0f, 15.8f)
                moveTo(7.5f, 16.8f); lineTo(16.5f, 16.8f)
            }
        }
    }

    val Download: ImageVector by lazy {
        buildIcon24("PillDownload") {
            capsuleFrame()
            strokePath(GLYPH) {
                moveTo(9.0f, 12.2f); lineTo(12.0f, 15.4f); lineTo(15.0f, 12.2f)
                moveTo(12.0f, 7.2f); lineTo(12.0f, 15.2f)
                moveTo(7.5f, 16.8f); lineTo(16.5f, 16.8f)
            }
        }
    }
}

/**
 * 14. Soft Bevel Neumorphic: Sculpted thick double-stroke rounded forms (NEUMORPHIC_SOFT).
 */
object NexaNeumorphicIcons {
    private const val SOFT_ALPHA = 0.20f
    private const val SW = 1.95f

    val Home: ImageVector by lazy {
        buildIcon24("NeuHome") {
            fillPath(SOFT_ALPHA) {
                moveTo(4.0f, 10.8f); lineTo(12.0f, 3.8f); lineTo(20.0f, 10.8f)
                lineTo(20.0f, 20.2f); lineTo(4.0f, 20.2f); close()
            }
            strokePath(SW) {
                moveTo(3.2f, 10.6f); lineTo(12.0f, 3.4f); lineTo(20.8f, 10.6f)
                moveTo(5.6f, 9.0f); lineTo(5.6f, 20.2f); lineTo(18.4f, 20.2f); lineTo(18.4f, 9.0f)
                moveTo(10.0f, 15.2f); lineTo(14.0f, 15.2f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("NeuFolder") {
            fillPath(SOFT_ALPHA) {
                moveTo(3.0f, 6.2f); lineTo(9.6f, 6.2f); lineTo(11.6f, 8.4f)
                lineTo(21.0f, 8.4f); lineTo(21.0f, 19.4f); lineTo(3.0f, 19.4f); close()
            }
            strokePath(SW) {
                moveTo(3.0f, 6.2f); lineTo(9.6f, 6.2f); lineTo(11.6f, 8.4f)
                lineTo(21.0f, 8.4f); lineTo(21.0f, 19.4f); lineTo(3.0f, 19.4f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("NeuSearch") {
            fillPath(SOFT_ALPHA) {
                moveTo(10.8f, 4.2f); arcTo(6.6f, 6.6f, 0f, true, true, 10.79f, 4.2f); close()
            }
            strokePath(SW) {
                moveTo(10.8f, 4.2f); arcTo(6.6f, 6.6f, 0f, true, true, 10.79f, 4.2f)
                moveTo(15.8f, 15.8f); lineTo(20.4f, 20.4f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("NeuTools") {
            strokePath(SW, fill = Ink, fillAlpha = SOFT_ALPHA) {
                moveTo(4.0f, 4.0f); lineTo(10.4f, 4.0f); lineTo(10.4f, 10.4f); lineTo(4.0f, 10.4f); close()
                moveTo(13.6f, 4.0f); lineTo(20.0f, 4.0f); lineTo(20.0f, 10.4f); lineTo(13.6f, 10.4f); close()
                moveTo(4.0f, 13.6f); lineTo(10.4f, 13.6f); lineTo(10.4f, 20.0f); lineTo(4.0f, 20.0f); close()
                moveTo(13.6f, 13.6f); lineTo(20.0f, 13.6f); lineTo(20.0f, 20.0f); lineTo(13.6f, 20.0f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("NeuCloud") {
            strokePath(SW, fill = Ink, fillAlpha = SOFT_ALPHA) {
                moveTo(6.2f, 18.4f); lineTo(17.8f, 18.4f)
                curveTo(20.4f, 18.4f, 21.8f, 16.4f, 21.4f, 14.0f)
                curveTo(21.0f, 12.0f, 19.2f, 11.0f, 17.5f, 11.1f)
                curveTo(16.9f, 7.5f, 14.0f, 5.6f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.6f, 13.2f, 2.6f, 15.1f)
                curveTo(2.6f, 17.0f, 4.1f, 18.4f, 6.2f, 18.4f); close()
            }
        }
    }
}

/**
 * 15. Flutter Crisp: Clean Flutter-style rounded geometry with flat indicator accent (FLUTTER_CUPS).
 */
object NexaFlutterCrispIcons {
    private const val W = 1.8f

    val Home: ImageVector by lazy {
        buildIcon24("FlutterHome") {
            strokePath(W) {
                moveTo(3.5f, 10.5f); lineTo(12.0f, 3.6f); lineTo(20.5f, 10.5f)
                moveTo(5.8f, 9.2f); lineTo(5.8f, 20.0f); lineTo(18.2f, 20.0f); lineTo(18.2f, 9.2f)
            }
            fillPath {
                moveTo(10.0f, 15.0f); lineTo(14.0f, 15.0f); lineTo(14.0f, 20.0f); lineTo(10.0f, 20.0f); close()
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("FlutterFolder") {
            strokePath(W) {
                moveTo(3.2f, 5.8f); lineTo(9.5f, 5.8f); lineTo(11.4f, 7.8f)
                lineTo(20.8f, 7.8f); lineTo(20.8f, 18.8f); lineTo(3.2f, 18.8f); close()
            }
            fillPath {
                moveTo(6.0f, 14.5f); lineTo(18.0f, 14.5f); lineTo(18.0f, 16.5f); lineTo(6.0f, 16.5f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("FlutterSearch") {
            strokePath(W) {
                moveTo(10.5f, 4.0f); arcTo(6.5f, 6.5f, 0f, true, true, 10.49f, 4.0f)
                moveTo(15.4f, 15.4f); lineTo(20.4f, 20.4f)
            }
            fillPath {
                moveTo(9.2f, 9.2f); arcTo(1.5f, 1.5f, 0f, true, true, 9.19f, 9.2f); close()
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("FlutterTools") {
            strokePath(W) {
                moveTo(3.8f, 3.8f); lineTo(10.0f, 3.8f); lineTo(10.0f, 10.0f); lineTo(3.8f, 10.0f); close()
                moveTo(14.0f, 3.8f); lineTo(20.2f, 3.8f); lineTo(20.2f, 10.0f); lineTo(14.0f, 10.0f); close()
                moveTo(3.8f, 14.0f); lineTo(10.0f, 14.0f); lineTo(10.0f, 20.2f); lineTo(3.8f, 20.2f); close()
            }
            fillPath {
                moveTo(14.0f, 14.0f); lineTo(20.2f, 14.0f); lineTo(20.2f, 20.2f); lineTo(14.0f, 20.2f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("FlutterCloud") {
            strokePath(W) {
                moveTo(6.4f, 18.2f); lineTo(17.8f, 18.2f)
                curveTo(20.3f, 18.2f, 21.6f, 16.2f, 21.2f, 13.8f)
                curveTo(20.8f, 11.8f, 19.0f, 10.8f, 17.3f, 10.9f)
                curveTo(16.7f, 7.3f, 13.9f, 5.4f, 10.8f, 5.8f)
                curveTo(8.0f, 6.2f, 6.4f, 8.4f, 6.2f, 11.0f)
                curveTo(4.0f, 11.3f, 2.6f, 13.0f, 2.6f, 14.9f)
                curveTo(2.6f, 16.8f, 4.2f, 18.2f, 6.4f, 18.2f); close()
            }
            fillPath {
                moveTo(9.0f, 13.2f); lineTo(15.0f, 13.2f); lineTo(15.0f, 15.2f); lineTo(9.0f, 15.2f); close()
            }
        }
    }
}

/**
 * 16. Brutal Monolith: Bold 2.4f heavy slab geometric frames (BRUTAL_STAMP).
 */
object NexaMonolithBoldIcons {
    private const val W = 2.45f

    val Home: ImageVector by lazy {
        buildIcon24("BrutalHome") {
            strokePath(W, StrokeCap.Square, StrokeJoin.Miter) {
                moveTo(3.2f, 10.4f); lineTo(12.0f, 3.2f); lineTo(20.8f, 10.4f)
                moveTo(5.6f, 9.2f); lineTo(5.6f, 20.4f); lineTo(18.4f, 20.4f); lineTo(18.4f, 9.2f)
                moveTo(12.0f, 20.4f); lineTo(12.0f, 14.0f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("BrutalFolder") {
            strokePath(W, StrokeCap.Square, StrokeJoin.Miter) {
                moveTo(2.8f, 5.4f); lineTo(9.6f, 5.4f); lineTo(11.6f, 7.6f)
                lineTo(21.2f, 7.6f); lineTo(21.2f, 19.2f); lineTo(2.8f, 19.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("BrutalSearch") {
            strokePath(W, StrokeCap.Square, StrokeJoin.Miter) {
                moveTo(10.5f, 3.8f); arcTo(6.7f, 6.7f, 0f, true, true, 10.49f, 3.8f)
                moveTo(15.5f, 15.5f); lineTo(20.6f, 20.6f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("BrutalTools") {
            strokePath(W, StrokeCap.Square, StrokeJoin.Miter) {
                moveTo(3.5f, 3.5f); lineTo(10.0f, 3.5f); lineTo(10.0f, 10.0f); lineTo(3.5f, 10.0f); close()
                moveTo(14.0f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.0f); lineTo(14.0f, 10.0f); close()
                moveTo(3.5f, 14.0f); lineTo(10.0f, 14.0f); lineTo(10.0f, 20.5f); lineTo(3.5f, 20.5f); close()
                moveTo(14.0f, 14.0f); lineTo(20.5f, 14.0f); lineTo(20.5f, 20.5f); lineTo(14.0f, 20.5f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("BrutalCloud") {
            strokePath(W, StrokeCap.Square, StrokeJoin.Miter) {
                moveTo(5.6f, 18.6f); lineTo(18.6f, 18.6f); lineTo(21.2f, 14.4f)
                lineTo(18.2f, 10.8f); lineTo(14.4f, 6.2f); lineTo(9.2f, 6.8f)
                lineTo(6.2f, 11.2f); lineTo(2.8f, 14.2f); close()
            }
        }
    }
}

/**
 * 17. Hex Cyber: Hexagonal futuristic HUD border enclosing inner icon (HEX_CYBER).
 */
object NexaHexCyberIcons {
    private const val HEX_W = 1.35f
    private const val INNER_W = 1.6f

    private fun ImageVector.Builder.hexFrame() {
        strokePath(HEX_W, StrokeCap.Butt, StrokeJoin.Miter) {
            moveTo(12.0f, 2.2f); lineTo(20.6f, 7.0f); lineTo(20.6f, 17.0f)
            lineTo(12.0f, 21.8f); lineTo(3.4f, 17.0f); lineTo(3.4f, 7.0f); close()
        }
    }

    val Home: ImageVector by lazy {
        buildIcon24("HexHome") {
            hexFrame()
            strokePath(INNER_W) {
                moveTo(7.5f, 11.6f); lineTo(12.0f, 7.6f); lineTo(16.5f, 11.6f)
                moveTo(8.8f, 10.6f); lineTo(8.8f, 16.6f); lineTo(15.2f, 16.6f); lineTo(15.2f, 10.6f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("HexFolder") {
            hexFrame()
            strokePath(INNER_W) {
                moveTo(7.2f, 8.6f); lineTo(10.6f, 8.6f); lineTo(11.8f, 10.0f); lineTo(16.8f, 10.0f)
                lineTo(16.8f, 16.0f); lineTo(7.2f, 16.0f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("HexSearch") {
            hexFrame()
            strokePath(INNER_W) {
                moveTo(11.0f, 7.6f); arcTo(3.4f, 3.4f, 0f, true, true, 10.99f, 7.6f)
                moveTo(13.6f, 13.6f); lineTo(16.6f, 16.6f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("HexTools") {
            hexFrame()
            fillPath {
                moveTo(8.0f, 8.0f); lineTo(11.0f, 8.0f); lineTo(11.0f, 11.0f); lineTo(8.0f, 11.0f); close()
                moveTo(13.0f, 8.0f); lineTo(16.0f, 8.0f); lineTo(16.0f, 11.0f); lineTo(13.0f, 11.0f); close()
                moveTo(8.0f, 13.0f); lineTo(11.0f, 13.0f); lineTo(11.0f, 16.0f); lineTo(8.0f, 16.0f); close()
                moveTo(13.0f, 13.0f); lineTo(16.0f, 13.0f); lineTo(16.0f, 16.0f); lineTo(13.0f, 16.0f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("HexCloud") {
            hexFrame()
            strokePath(INNER_W) {
                moveTo(8.4f, 15.2f); lineTo(15.6f, 15.2f)
                curveTo(17.0f, 15.2f, 17.6f, 14.0f, 17.2f, 12.8f)
                curveTo(16.8f, 11.6f, 15.6f, 11.2f, 14.6f, 11.3f)
                curveTo(14.2f, 9.2f, 12.6f, 8.2f, 10.8f, 8.5f)
                curveTo(9.2f, 8.8f, 8.4f, 10.1f, 8.2f, 11.5f)
                curveTo(7.0f, 11.7f, 6.4f, 12.7f, 6.4f, 13.7f)
                curveTo(6.4f, 14.6f, 7.2f, 15.2f, 8.4f, 15.2f); close()
            }
        }
    }
}

/**
 * 18. Mono Ink: Architectural dual-weight ink strokes (MONO_INK).
 */
object NexaMonoInkIcons {
    private const val HEAVY = 2.2f
    private const val FINE = 0.95f

    val Home: ImageVector by lazy {
        buildIcon24("MonoHome") {
            strokePath(HEAVY) {
                moveTo(3.0f, 10.6f); lineTo(12.0f, 3.2f); lineTo(21.0f, 10.6f)
            }
            strokePath(FINE) {
                moveTo(5.6f, 9.2f); lineTo(5.6f, 20.4f); lineTo(18.4f, 20.4f); lineTo(18.4f, 9.2f)
                moveTo(10.0f, 20.4f); lineTo(10.0f, 14.2f); lineTo(14.0f, 14.2f); lineTo(14.0f, 20.4f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("MonoFolder") {
            strokePath(HEAVY) {
                moveTo(2.8f, 5.8f); lineTo(9.6f, 5.8f); lineTo(11.6f, 8.0f); lineTo(21.2f, 8.0f)
            }
            strokePath(FINE) {
                moveTo(2.8f, 5.8f); lineTo(2.8f, 19.0f); lineTo(21.2f, 19.0f); lineTo(21.2f, 8.0f)
                moveTo(6.2f, 12.4f); lineTo(17.8f, 12.4f)
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("MonoSearch") {
            strokePath(HEAVY) {
                moveTo(10.6f, 3.8f); arcTo(6.8f, 6.8f, 0f, true, true, 10.59f, 3.8f)
            }
            strokePath(FINE) {
                moveTo(15.6f, 15.6f); lineTo(20.8f, 20.8f)
                moveTo(8.2f, 8.0f); lineTo(12.6f, 8.0f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("MonoTools") {
            strokePath(HEAVY) {
                moveTo(3.5f, 3.5f); lineTo(10.2f, 3.5f); lineTo(10.2f, 10.2f); lineTo(3.5f, 10.2f); close()
                moveTo(13.8f, 13.8f); lineTo(20.5f, 13.8f); lineTo(20.5f, 20.5f); lineTo(13.8f, 20.5f); close()
            }
            strokePath(FINE) {
                moveTo(13.8f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.2f); lineTo(13.8f, 10.2f); close()
                moveTo(3.5f, 13.8f); lineTo(10.2f, 13.8f); lineTo(10.2f, 20.5f); lineTo(3.5f, 20.5f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("MonoCloud") {
            strokePath(HEAVY) {
                moveTo(6.2f, 18.2f); lineTo(17.8f, 18.2f)
                curveTo(20.4f, 18.2f, 21.8f, 16.2f, 21.4f, 13.8f)
            }
            strokePath(FINE) {
                moveTo(21.4f, 13.8f)
                curveTo(21.0f, 11.8f, 19.2f, 10.8f, 17.5f, 10.9f)
                curveTo(16.9f, 7.3f, 14.0f, 5.4f, 10.8f, 5.8f)
                curveTo(8.0f, 6.2f, 6.4f, 8.4f, 6.2f, 11.0f)
                curveTo(4.0f, 11.3f, 2.5f, 13.0f, 2.5f, 15.0f)
                curveTo(2.5f, 16.9f, 4.1f, 18.2f, 6.2f, 18.2f)
            }
        }
    }
}

/**
 * 19. Pastel Duo: Soft pastel tinted interior fills paired with rounded 1.85f outer contours (PASTEL_DUO).
 */
object NexaPastelDuoIcons {
    private const val FILL_ALPHA = 0.24f
    private const val SW = 1.85f

    val Home: ImageVector by lazy {
        buildIcon24("PastelHome") {
            fillPath(FILL_ALPHA) {
                moveTo(5.2f, 9.6f); lineTo(12.0f, 3.8f); lineTo(18.8f, 9.6f)
                lineTo(18.8f, 20.2f); lineTo(5.2f, 20.2f); close()
            }
            strokePath(SW) {
                moveTo(3.4f, 10.6f); lineTo(12.0f, 3.4f); lineTo(20.6f, 10.6f)
                moveTo(5.4f, 9.0f); lineTo(5.4f, 20.2f); lineTo(18.6f, 20.2f); lineTo(18.6f, 9.0f)
                moveTo(12.0f, 15.2f); arcTo(1.8f, 1.8f, 0f, true, true, 11.99f, 15.2f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("PastelFolder") {
            strokePath(SW, fill = Ink, fillAlpha = FILL_ALPHA) {
                moveTo(3.0f, 5.8f); lineTo(9.4f, 5.8f); lineTo(11.4f, 8.0f)
                lineTo(21.0f, 8.0f); lineTo(21.0f, 19.2f); lineTo(3.0f, 19.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("PastelSearch") {
            strokePath(SW, fill = Ink, fillAlpha = FILL_ALPHA) {
                moveTo(10.6f, 3.8f); arcTo(6.8f, 6.8f, 0f, true, true, 10.59f, 3.8f); close()
            }
            strokePath(SW) {
                moveTo(15.6f, 15.6f); lineTo(20.6f, 20.6f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("PastelTools") {
            strokePath(SW, fill = Ink, fillAlpha = FILL_ALPHA) {
                moveTo(3.8f, 3.8f); lineTo(10.2f, 3.8f); lineTo(10.2f, 10.2f); lineTo(3.8f, 10.2f); close()
                moveTo(13.8f, 3.8f); lineTo(20.2f, 3.8f); lineTo(20.2f, 10.2f); lineTo(13.8f, 10.2f); close()
                moveTo(3.8f, 13.8f); lineTo(10.2f, 13.8f); lineTo(10.2f, 20.2f); lineTo(3.8f, 20.2f); close()
                moveTo(17.0f, 13.8f); arcTo(3.2f, 3.2f, 0f, true, true, 16.99f, 13.8f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("PastelCloud") {
            strokePath(SW, fill = Ink, fillAlpha = FILL_ALPHA) {
                moveTo(6.2f, 18.4f); lineTo(17.8f, 18.4f)
                curveTo(20.4f, 18.4f, 21.8f, 16.4f, 21.4f, 14.0f)
                curveTo(21.0f, 12.0f, 19.2f, 11.0f, 17.5f, 11.1f)
                curveTo(16.9f, 7.5f, 14.0f, 5.6f, 10.8f, 6.0f)
                curveTo(8.0f, 6.4f, 6.4f, 8.6f, 6.2f, 11.2f)
                curveTo(4.0f, 11.5f, 2.5f, 13.2f, 2.5f, 15.1f)
                curveTo(2.5f, 17.0f, 4.1f, 18.4f, 6.2f, 18.4f); close()
            }
        }
    }
}

/**
 * 20. Wireframe CAD: Engineering corner-bracket blueprint glyphs (WIRE_CAD).
 */
object NexaWireCadIcons {
    private const val BRACKET_W = 1.25f
    private const val INNER_W = 1.55f

    private fun ImageVector.Builder.cornerBrackets() {
        strokePath(BRACKET_W, StrokeCap.Butt, StrokeJoin.Miter) {
            moveTo(2.6f, 6.8f); lineTo(2.6f, 2.6f); lineTo(6.8f, 2.6f)
            moveTo(17.2f, 2.6f); lineTo(21.4f, 2.6f); lineTo(21.4f, 6.8f)
            moveTo(2.6f, 17.2f); lineTo(2.6f, 21.4f); lineTo(6.8f, 21.4f)
            moveTo(17.2f, 21.4f); lineTo(21.4f, 21.4f); lineTo(21.4f, 17.2f)
        }
    }

    val Home: ImageVector by lazy {
        buildIcon24("CadHome") {
            cornerBrackets()
            strokePath(INNER_W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(6.4f, 11.2f); lineTo(12.0f, 6.4f); lineTo(17.6f, 11.2f)
                moveTo(7.8f, 10.0f); lineTo(7.8f, 17.6f); lineTo(16.2f, 17.6f); lineTo(16.2f, 10.0f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        buildIcon24("CadFolder") {
            cornerBrackets()
            strokePath(INNER_W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(6.0f, 7.6f); lineTo(10.2f, 7.6f); lineTo(11.8f, 9.4f); lineTo(18.0f, 9.4f)
                lineTo(18.0f, 16.8f); lineTo(6.0f, 16.8f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        buildIcon24("CadSearch") {
            cornerBrackets()
            strokePath(INNER_W) {
                moveTo(10.8f, 6.8f); arcTo(4.0f, 4.0f, 0f, true, true, 10.79f, 6.8f)
                moveTo(13.8f, 13.8f); lineTo(17.6f, 17.6f)
            }
        }
    }

    val Tools: ImageVector by lazy {
        buildIcon24("CadTools") {
            cornerBrackets()
            strokePath(INNER_W, StrokeCap.Butt, StrokeJoin.Miter) {
                moveTo(6.6f, 6.6f); lineTo(10.6f, 6.6f); lineTo(10.6f, 10.6f); lineTo(6.6f, 10.6f); close()
                moveTo(13.4f, 6.6f); lineTo(17.4f, 6.6f); lineTo(17.4f, 10.6f); lineTo(13.4f, 10.6f); close()
                moveTo(6.6f, 13.4f); lineTo(10.6f, 13.4f); lineTo(10.6f, 17.4f); lineTo(6.6f, 17.4f); close()
                moveTo(13.4f, 13.4f); lineTo(17.4f, 13.4f); lineTo(17.4f, 17.4f); lineTo(13.4f, 17.4f); close()
            }
        }
    }

    val Cloud: ImageVector by lazy {
        buildIcon24("CadCloud") {
            cornerBrackets()
            strokePath(INNER_W) {
                moveTo(8.0f, 15.8f); lineTo(16.0f, 15.8f)
                curveTo(17.6f, 15.8f, 18.4f, 14.4f, 18.0f, 13.0f)
                curveTo(17.6f, 11.6f, 16.2f, 11.1f, 15.1f, 11.2f)
                curveTo(14.6f, 8.8f, 12.6f, 7.6f, 10.6f, 8.0f)
                curveTo(8.8f, 8.4f, 7.8f, 9.8f, 7.6f, 11.6f)
                curveTo(6.2f, 11.8f, 5.6f, 13.0f, 5.6f, 14.2f)
                curveTo(5.6f, 15.2f, 6.6f, 15.8f, 8.0f, 15.8f); close()
            }
        }
    }
}

