/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object PulseIcons {
    private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    val WaveLogo: ImageVector by lazy {
        vec("WaveLogo") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round) {
                moveTo(3f, 8.5f); curveTo(8f, 11.5f, 16f, 11.5f, 21f, 8.5f)
                moveTo(3f, 12.5f); curveTo(8f, 15.5f, 16f, 15.5f, 21f, 12.5f)
                moveTo(4.5f, 16.5f); curveTo(8.5f, 19f, 15.5f, 19f, 19.5f, 16.5f)
            }
        }
    }

    val Home: ImageVector by lazy {
        vec("Home") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3f); lineTo(3f, 10.5f); horizontalLineTo(6f); verticalLineTo(20f)
                horizontalLineTo(10f); verticalLineTo(14f); horizontalLineTo(14f); verticalLineTo(20f)
                horizontalLineTo(18f); verticalLineTo(10.5f); horizontalLineTo(21f); close()
            }
        }
    }

    val Explore: ImageVector by lazy {
        vec("Explore") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineJoin = StrokeJoin.Round) {
                moveTo(21f, 12f); arcToRelative(9f, 9f, 0f, true, true, -18f, 0f); arcToRelative(9f, 9f, 0f, true, true, 18f, 0f); close()
                moveTo(16f, 8f); lineTo(13.8f, 13.8f); lineTo(8f, 16f); lineTo(10.2f, 10.2f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        vec("Search") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(15.5f, 15.5f); lineTo(20f, 20f)
                moveTo(17f, 10.5f); arcToRelative(6.5f, 6.5f, 0f, true, true, -13f, 0f); arcToRelative(6.5f, 6.5f, 0f, true, true, 13f, 0f); close()
            }
        }
    }

    val Library: ImageVector by lazy {
        vec("Library") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(5f, 5f); verticalLineTo(19f)
                moveTo(9.5f, 5f); verticalLineTo(19f)
                moveTo(14f, 6f); lineTo(19f, 18.5f)
            }
        }
    }

    val History: ImageVector by lazy {
        vec("History") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 12f); arcToRelative(8.5f, 8.5f, 0f, true, false, 2.5f, -6f)
                moveTo(3.5f, 4f); verticalLineTo(8.5f); horizontalLineTo(8f)
                moveTo(12f, 7.5f); verticalLineTo(12.2f); lineTo(15.5f, 14.2f)
            }
        }
    }

    val Download: ImageVector by lazy {
        vec("Download") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); verticalLineTo(15f)
                moveTo(7.5f, 10.8f); lineTo(12f, 15.2f); lineTo(16.5f, 10.8f)
                moveTo(5f, 19f); horizontalLineTo(19f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        vec("Folder") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 7f); verticalLineTo(18f); horizontalLineTo(21f); verticalLineTo(9f); horizontalLineTo(12f); lineTo(10f, 6f); horizontalLineTo(3f); close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        vec("Settings") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 15f); arcToRelative(3f, 3f, 0f, true, false, 0f, -6f); arcToRelative(3f, 3f, 0f, true, false, 0f, 6f); close()
                moveTo(19.4f, 15f); lineTo(21f, 16f); lineTo(19f, 19.5f); lineTo(17.1f, 18.7f)
                lineTo(15.5f, 19.6f); lineTo(15.1f, 21.5f); lineTo(11f, 21.5f)
                lineTo(10.6f, 19.6f); lineTo(9f, 18.7f); lineTo(7.1f, 19.5f)
                lineTo(5f, 16f); lineTo(6.6f, 15f); lineTo(6.6f, 13f)
                lineTo(5f, 12f); lineTo(7f, 8.5f); lineTo(8.9f, 9.3f)
                lineTo(10.5f, 8.4f); lineTo(10.9f, 6.5f); lineTo(15f, 6.5f)
                lineTo(15.4f, 8.4f); lineTo(17f, 9.3f); lineTo(18.9f, 8.5f)
                lineTo(21f, 12f); lineTo(19.4f, 13f); close()
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        vec("ArrowBack") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); horizontalLineTo(5f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        vec("ChevronLeft") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        vec("ChevronRight") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        vec("ChevronDown") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2.1f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vec("Close") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Play: ImageVector by lazy {
        vec("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 4.5f); lineTo(19.5f, 12f); lineTo(7f, 19.5f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        vec("Pause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 5f); horizontalLineTo(10.5f); verticalLineTo(19f); horizontalLineTo(6.5f); close()
                moveTo(13.5f, 5f); horizontalLineTo(17.5f); verticalLineTo(19f); horizontalLineTo(13.5f); close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        vec("SkipNext") {
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 5.5f); lineTo(14.5f, 12f); lineTo(5f, 18.5f); close()
                moveTo(16f, 5.5f); horizontalLineTo(19f); verticalLineTo(18.5f); horizontalLineTo(16f); close()
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        vec("SkipPrevious") {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 5.5f); lineTo(9.5f, 12f); lineTo(19f, 18.5f); close()
                moveTo(5f, 5.5f); horizontalLineTo(8f); verticalLineTo(18.5f); horizontalLineTo(5f); close()
            }
        }
    }

    val Shuffle: ImageVector by lazy {
        vec("Shuffle") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 17f); lineTo(8f, 17f); lineTo(15f, 7f); lineTo(20f, 7f)
                moveTo(17.5f, 4.5f); lineTo(20f, 7f); lineTo(17.5f, 9.5f)
                moveTo(4f, 7f); lineTo(8f, 7f); lineTo(10.5f, 10.5f)
                moveTo(13f, 14f); lineTo(15f, 17f); lineTo(20f, 17f)
                moveTo(17.5f, 14.5f); lineTo(20f, 17f); lineTo(17.5f, 19.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        vec("Repeat") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(17f, 3.5f); lineTo(20f, 6.5f); lineTo(17f, 9.5f)
                moveTo(4f, 11f); verticalLineTo(9f); quadTo(4f, 6.5f, 7f, 6.5f); lineTo(20f, 6.5f)
                moveTo(7f, 20.5f); lineTo(4f, 17.5f); lineTo(7f, 14.5f)
                moveTo(20f, 13f); verticalLineTo(15f); quadTo(20f, 17.5f, 17f, 17.5f); lineTo(4f, 17.5f)
            }
        }
    }

    val Heart: ImageVector by lazy {
        vec("Heart") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 20f)
                curveTo(12f, 20f, 4f, 14.8f, 4f, 9.2f)
                curveTo(4f, 6.5f, 6.2f, 4.5f, 8.7f, 4.5f)
                curveTo(10.3f, 4.5f, 11.4f, 5.4f, 12f, 6.5f)
                curveTo(12.6f, 5.4f, 13.7f, 4.5f, 15.3f, 4.5f)
                curveTo(17.8f, 4.5f, 20f, 6.5f, 20f, 9.2f)
                curveTo(20f, 14.8f, 12f, 20f, 12f, 20f); close()
            }
        }
    }

    val HeartFilled: ImageVector by lazy {
        vec("HeartFilled") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 20f)
                curveTo(12f, 20f, 4f, 14.8f, 4f, 9.2f)
                curveTo(4f, 6.5f, 6.2f, 4.5f, 8.7f, 4.5f)
                curveTo(10.3f, 4.5f, 11.4f, 5.4f, 12f, 6.5f)
                curveTo(12.6f, 5.4f, 13.7f, 4.5f, 15.3f, 4.5f)
                curveTo(17.8f, 4.5f, 20f, 6.5f, 20f, 9.2f)
                curveTo(20f, 14.8f, 12f, 20f, 12f, 20f); close()
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        vec("MusicNote") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 18f); verticalLineTo(6f); lineTo(19f, 4f); verticalLineTo(16f)
                moveTo(9f, 18f); arcToRelative(2.5f, 2.5f, 0f, true, true, -5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, 5f, 0f)
                moveTo(19f, 16f); arcToRelative(2.5f, 2.5f, 0f, true, true, -5f, 0f); arcToRelative(2.5f, 2.5f, 0f, true, true, 5f, 0f)
            }
        }
    }

    val Lyrics: ImageVector by lazy {
        vec("Lyrics") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6f); horizontalLineTo(20f); verticalLineTo(16f); horizontalLineTo(10f); lineTo(6f, 20f); verticalLineTo(16f); horizontalLineTo(4f); close()
                moveTo(8f, 10f); horizontalLineTo(16f)
                moveTo(8f, 13f); horizontalLineTo(13f)
            }
        }
    }

    val Queue: ImageVector by lazy {
        vec("Queue") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 6.5f); horizontalLineTo(20f)
                moveTo(4f, 11.5f); horizontalLineTo(20f)
                moveTo(4f, 16.5f); horizontalLineTo(14f)
                moveTo(17.5f, 14f); verticalLineTo(19f)
                moveTo(15f, 16.5f); horizontalLineTo(20f)
            }
        }
    }

    val Headphones: ImageVector by lazy {
        vec("Headphones") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 14f); verticalLineTo(12f); arcToRelative(8f, 8f, 0f, false, true, 16f, 0f); verticalLineTo(14f)
                moveTo(4f, 14f); horizontalLineTo(7f); verticalLineTo(19f); horizontalLineTo(4f); close()
                moveTo(17f, 14f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(17f); close()
            }
        }
    }

    val Volume: ImageVector by lazy {
        vec("Volume") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 9.5f); horizontalLineTo(8f); lineTo(13f, 5.5f); verticalLineTo(18.5f); lineTo(8f, 14.5f); horizontalLineTo(4f); close()
                moveTo(16.5f, 9f); quadTo(18.5f, 12f, 16.5f, 15f)
                moveTo(19f, 6.5f); quadTo(22f, 12f, 19f, 17.5f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        vec("Copy") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 9f); horizontalLineTo(19f); verticalLineTo(20f); horizontalLineTo(9f); close()
                moveTo(5f, 15f); verticalLineTo(4f); horizontalLineTo(15f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        vec("Refresh") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 12f); arcToRelative(8f, 8f, 0f, true, true, -2.3f, -5.6f)
                moveTo(20f, 4f); verticalLineTo(9f); horizontalLineTo(15f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        vec("Plus") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        vec("Trash") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(9f, 7f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(7f)
                moveTo(7f, 7f); lineTo(8f, 20f); horizontalLineTo(16f); lineTo(17f, 7f)
            }
        }
    }

    val Timer: ImageVector by lazy {
        vec("Timer") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 21f); arcToRelative(8f, 8f, 0f, true, true, 0f, -16f); arcToRelative(8f, 8f, 0f, true, true, 0f, 16f); close()
                moveTo(12f, 9f); verticalLineTo(13f); lineTo(14.5f, 14.5f)
                moveTo(9.5f, 2.5f); horizontalLineTo(14.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        vec("Check") {
            path(fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        vec("MoreVert") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 5.5f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, 3f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, -3f)
                moveTo(12f, 10.5f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, 3f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, -3f)
                moveTo(12f, 15.5f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, 3f); arcToRelative(1.5f, 1.5f, 0f, true, true, 0f, -3f)
            }
        }
    }
}
