package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Minimal set of 24dp Material-style outlined icons used by Folium so the app
 * does not need to bundle the massive material-icons-extended artifact.
 */
object FoliumIcons {

    private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "Folium.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black), pathBuilder = block).build()

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit
    ): ImageVector =
        ImageVector.Builder(
            name = "Folium.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        ).build()

    val Add: ImageVector by lazy {
        strokeIcon("Add", strokeWidth = 2.1f) {
            moveTo(12f, 5f); verticalLineTo(19f)
            moveTo(5f, 12f); horizontalLineTo(19f)
        }
    }

    val Article: ImageVector by lazy {
        icon("Article") {
            moveTo(19f, 5f); verticalLineTo(19f); horizontalLineTo(5f); verticalLineTo(5f); close()
            moveTo(19f, 3f); horizontalLineTo(5f)
            curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f); verticalLineTo(19f)
            curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f); horizontalLineTo(19f)
            curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f); verticalLineTo(5f)
            curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f); close()
            moveTo(14f, 17f); horizontalLineTo(7f); verticalLineTo(15f); horizontalLineTo(14f); close()
            moveTo(17f, 13f); horizontalLineTo(7f); verticalLineTo(11f); horizontalLineTo(17f); close()
            moveTo(17f, 9f); horizontalLineTo(7f); verticalLineTo(7f); horizontalLineTo(17f); close()
        }
    }

    val AutoStories: ImageVector by lazy {
        strokeIcon("AutoStories") {
            moveTo(3f, 6.5f)
            quadTo(7.5f, 5f, 12f, 7.5f)
            verticalLineTo(19f)
            quadTo(7.5f, 16.5f, 3f, 18f)
            close()
            moveTo(21f, 6.5f)
            quadTo(16.5f, 5f, 12f, 7.5f)
            verticalLineTo(19f)
            quadTo(16.5f, 16.5f, 21f, 18f)
            close()
        }
    }

    val BookmarkBorder: ImageVector by lazy {
        icon("BookmarkBorder") {
            moveTo(17f, 3f); horizontalLineTo(7f)
            curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f); verticalLineTo(21f)
            lineTo(12f, 18f); lineTo(19f, 21f); verticalLineTo(5f)
            curveTo(19f, 3.9f, 18.1f, 3f, 17f, 3f); close()
            moveTo(17f, 18f); lineTo(12f, 15.82f); lineTo(7f, 18f)
            verticalLineTo(5f); horizontalLineTo(17f); close()
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close", strokeWidth = 2.1f) {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val ContentCopy: ImageVector by lazy {
        icon("ContentCopy") {
            moveTo(16f, 1f); horizontalLineTo(4f)
            curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f); verticalLineTo(17f); horizontalLineTo(4f); verticalLineTo(3f); horizontalLineTo(16f); close()
            moveTo(19f, 5f); horizontalLineTo(8f)
            curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f); verticalLineTo(21f)
            curveTo(6f, 22.1f, 6.9f, 23f, 8f, 23f); horizontalLineTo(19f)
            curveTo(20.1f, 23f, 21f, 22.1f, 21f, 21f); verticalLineTo(7f)
            curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f); close()
            moveTo(19f, 21f); horizontalLineTo(8f); verticalLineTo(7f); horizontalLineTo(19f); close()
        }
    }

    val Contrast: ImageVector by lazy {
        ImageVector.Builder(
            name = "Folium.Contrast",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 3.5f)
            curveTo(16.69f, 3.5f, 20.5f, 7.31f, 20.5f, 12f)
            curveTo(20.5f, 16.69f, 16.69f, 20.5f, 12f, 20.5f)
            curveTo(7.31f, 20.5f, 3.5f, 16.69f, 3.5f, 12f)
            curveTo(3.5f, 7.31f, 7.31f, 3.5f, 12f, 3.5f); close()
        }.path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 4f)
            curveTo(16.42f, 4f, 20f, 7.58f, 20f, 12f)
            curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f)
            close()
        }.build()
    }

    val CreateNewFolder: ImageVector by lazy {
        icon("CreateNewFolder") {
            moveTo(20f, 6f); horizontalLineTo(12f); lineTo(10f, 4f); horizontalLineTo(4f)
            curveTo(2.89f, 4f, 2.01f, 4.89f, 2.01f, 6f); lineTo(2f, 18f)
            curveTo(2f, 19.11f, 2.89f, 20f, 4f, 20f); horizontalLineTo(20f)
            curveTo(21.11f, 20f, 22f, 19.11f, 22f, 18f); verticalLineTo(8f)
            curveTo(22f, 6.89f, 21.11f, 6f, 20f, 6f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineTo(9.17f); lineTo(11.17f, 8f); horizontalLineTo(20f); close()
            moveTo(12f, 14f); horizontalLineTo(14f); verticalLineTo(16f); horizontalLineTo(16f); verticalLineTo(14f); horizontalLineTo(18f); verticalLineTo(12f); horizontalLineTo(16f); verticalLineTo(10f); horizontalLineTo(14f); verticalLineTo(12f); horizontalLineTo(12f); close()
        }
    }

    val DarkMode: ImageVector by lazy {
        strokeIcon("DarkMode") {
            moveTo(19.5f, 14.5f)
            curveTo(18.1f, 15.1f, 16.6f, 15.3f, 15f, 15.1f)
            curveTo(11.3f, 14.5f, 8.6f, 11.2f, 9f, 7.4f)
            curveTo(9.1f, 6f, 9.6f, 4.7f, 10.4f, 3.6f)
            curveTo(6.4f, 4.3f, 3.5f, 7.8f, 3.5f, 12f)
            curveTo(3.5f, 16.7f, 7.3f, 20.5f, 12f, 20.5f)
            curveTo(15.5f, 20.5f, 18.5f, 18.3f, 19.7f, 15.2f)
            close()
        }
    }

    val DeleteOutline: ImageVector by lazy {
        icon("DeleteOutline") {
            moveTo(6f, 19f); curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f); horizontalLineTo(16f)
            curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f); verticalLineTo(7f); horizontalLineTo(6f); close()
            moveTo(8f, 9f); horizontalLineTo(16f); verticalLineTo(19f); horizontalLineTo(8f); close()
            moveTo(15.5f, 4f); lineTo(14.5f, 3f); horizontalLineTo(9.5f); lineTo(8.5f, 4f); horizontalLineTo(5f); verticalLineTo(6f); horizontalLineTo(19f); verticalLineTo(4f); close()
        }
    }

    val DocumentScanner: ImageVector by lazy {
        strokeIcon("DocumentScanner", strokeWidth = 1.9f) {
            moveTo(4f, 8f); verticalLineTo(5.5f); curveTo(4f, 4.67f, 4.67f, 4f, 5.5f, 4f); horizontalLineTo(8f)
            moveTo(16f, 4f); horizontalLineTo(18.5f); curveTo(19.33f, 4f, 20f, 4.67f, 20f, 5.5f); verticalLineTo(8f)
            moveTo(20f, 16f); verticalLineTo(18.5f); curveTo(20f, 19.33f, 19.33f, 20f, 18.5f, 20f); horizontalLineTo(16f)
            moveTo(8f, 20f); horizontalLineTo(5.5f); curveTo(4.67f, 20f, 4f, 19.33f, 4f, 18.5f); verticalLineTo(16f)
            moveTo(8f, 9f); horizontalLineTo(16f)
            moveTo(8f, 12.5f); horizontalLineTo(16f)
            moveTo(8f, 16f); horizontalLineTo(13f)
        }
    }

    val Eco: ImageVector by lazy {
        strokeIcon("Eco") {
            moveTo(12f, 20f); verticalLineTo(13f)
            moveTo(12f, 13f); curveTo(12f, 9f, 15.5f, 5.5f, 20f, 5f)
            curveTo(19.5f, 9.5f, 16f, 13f, 12f, 13f)
            moveTo(12f, 14f); curveTo(12f, 10.5f, 8.8f, 7.5f, 4.5f, 7f)
            curveTo(5f, 11.2f, 8.2f, 14f, 12f, 14f)
        }
    }

    val EditNote: ImageVector by lazy {
        icon("EditNote") {
            moveTo(3f, 10f); horizontalLineTo(14f); verticalLineTo(12f); horizontalLineTo(3f); close()
            moveTo(3f, 6f); horizontalLineTo(14f); verticalLineTo(8f); horizontalLineTo(3f); close()
            moveTo(3f, 14f); horizontalLineTo(10f); verticalLineTo(16f); horizontalLineTo(3f); close()
            moveTo(20.71f, 13.04f); lineTo(19.71f, 12.04f)
            curveTo(19.32f, 11.65f, 18.69f, 11.65f, 18.3f, 12.04f)
            lineTo(17.59f, 12.75f); lineTo(20f, 15.16f); lineTo(20.71f, 14.45f)
            curveTo(21.1f, 14.06f, 21.1f, 13.43f, 20.71f, 13.04f); close()
            moveTo(12f, 18.34f); verticalLineTo(20.75f); horizontalLineTo(14.41f)
            lineTo(19.29f, 15.87f); lineTo(16.88f, 13.46f); close()
        }
    }

    val FolderOpen: ImageVector by lazy {
        icon("FolderOpen") {
            moveTo(20f, 6f); horizontalLineTo(12f); lineTo(10f, 4f); horizontalLineTo(4f)
            curveTo(2.9f, 4f, 2.01f, 4.9f, 2.01f, 6f); lineTo(2f, 18f)
            curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f); horizontalLineTo(20f)
            curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f); verticalLineTo(8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineTo(20f); close()
        }
    }

    val FormatListBulleted: ImageVector by lazy {
        strokeIcon("FormatListBulleted", strokeWidth = 2f) {
            moveTo(9f, 6f); horizontalLineTo(20f)
            moveTo(9f, 12f); horizontalLineTo(20f)
            moveTo(9f, 18f); horizontalLineTo(20f)
            moveTo(5f, 6f); horizontalLineTo(5.05f)
            moveTo(5f, 12f); horizontalLineTo(5.05f)
            moveTo(5f, 18f); horizontalLineTo(5.05f)
        }
    }

    val GridView: ImageVector by lazy {
        icon("GridView") {
            moveTo(3f, 3f); verticalLineTo(11f); horizontalLineTo(11f); verticalLineTo(3f); close()
            moveTo(9f, 9f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineTo(9f); close()
            moveTo(3f, 13f); verticalLineTo(21f); horizontalLineTo(11f); verticalLineTo(13f); close()
            moveTo(9f, 19f); horizontalLineTo(5f); verticalLineTo(15f); horizontalLineTo(9f); close()
            moveTo(13f, 3f); verticalLineTo(11f); horizontalLineTo(21f); verticalLineTo(3f); close()
            moveTo(19f, 9f); horizontalLineTo(15f); verticalLineTo(5f); horizontalLineTo(19f); close()
            moveTo(13f, 13f); verticalLineTo(21f); horizontalLineTo(21f); verticalLineTo(13f); close()
            moveTo(19f, 19f); horizontalLineTo(15f); verticalLineTo(15f); horizontalLineTo(19f); close()
        }
    }

    val Lens: ImageVector by lazy {
        strokeIcon("Lens", strokeWidth = 1.9f) {
            // Rounded camera viewfinder brackets
            moveTo(4f, 9f); verticalLineTo(6.5f); curveTo(4f, 5.1f, 5.1f, 4f, 6.5f, 4f); horizontalLineTo(9f)
            moveTo(15f, 4f); horizontalLineTo(17.5f); curveTo(18.9f, 4f, 20f, 5.1f, 20f, 6.5f); verticalLineTo(9f)
            moveTo(20f, 15f); verticalLineTo(17.5f); curveTo(20f, 18.9f, 18.9f, 20f, 17.5f, 20f); horizontalLineTo(15f)
            moveTo(9f, 20f); horizontalLineTo(6.5f); curveTo(5.1f, 20f, 4f, 18.9f, 4f, 17.5f); verticalLineTo(15f)
            // Center lens circle
            moveTo(15f, 12f)
            curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
            curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
            curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
            curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
            close()
            // Corner dot
            moveTo(17.2f, 17.2f); horizontalLineTo(17.25f)
        }
    }

    val LightMode: ImageVector by lazy {
        strokeIcon("LightMode") {
            moveTo(12f, 8f)
            curveTo(9.79f, 8f, 8f, 9.79f, 8f, 12f)
            curveTo(8f, 14.21f, 9.79f, 16f, 12f, 16f)
            curveTo(14.21f, 16f, 16f, 14.21f, 16f, 12f)
            curveTo(16f, 9.79f, 14.21f, 8f, 12f, 8f); close()
            moveTo(12f, 2f); verticalLineTo(4.2f)
            moveTo(12f, 19.8f); verticalLineTo(22f)
            moveTo(2f, 12f); horizontalLineTo(4.2f)
            moveTo(19.8f, 12f); horizontalLineTo(22f)
            moveTo(4.9f, 4.9f); lineTo(6.5f, 6.5f)
            moveTo(17.5f, 17.5f); lineTo(19.1f, 19.1f)
            moveTo(19.1f, 4.9f); lineTo(17.5f, 6.5f)
            moveTo(6.5f, 17.5f); lineTo(4.9f, 19.1f)
        }
    }

    val MenuBook: ImageVector by lazy {
        strokeIcon("MenuBook") {
            moveTo(2f, 6f); horizontalLineTo(7f); curveTo(9.5f, 6f, 11.2f, 7f, 12f, 8.5f); verticalLineTo(19f)
            curveTo(11f, 17.5f, 9.3f, 17f, 7f, 17f); horizontalLineTo(2f); close()
            moveTo(22f, 6f); horizontalLineTo(17f); curveTo(14.5f, 6f, 12.8f, 7f, 12f, 8.5f); verticalLineTo(19f)
            curveTo(13f, 17.5f, 14.7f, 17f, 17f, 17f); horizontalLineTo(22f); close()
        }
    }

    val OpenInBrowser: ImageVector by lazy {
        icon("OpenInBrowser") {
            moveTo(19f, 4f); horizontalLineTo(5f)
            curveTo(3.89f, 4f, 3f, 4.9f, 3f, 6f); verticalLineTo(18f)
            curveTo(3f, 19.1f, 3.89f, 20f, 5f, 20f); horizontalLineTo(9f); verticalLineTo(18f); horizontalLineTo(5f)
            verticalLineTo(8f); horizontalLineTo(19f); verticalLineTo(18f); horizontalLineTo(15f); verticalLineTo(20f); horizontalLineTo(19f)
            curveTo(20.1f, 20f, 21f, 19.1f, 21f, 18f); verticalLineTo(6f)
            curveTo(21f, 4.9f, 20.1f, 4f, 19f, 4f); close()
            moveTo(12f, 10f); lineTo(8f, 14f); horizontalLineTo(11f); verticalLineTo(20f); horizontalLineTo(13f); verticalLineTo(14f); horizontalLineTo(16f); close()
        }
    }

    val PictureAsPdf: ImageVector by lazy {
        strokeIcon("PictureAsPdf") {
            moveTo(6f, 3f); horizontalLineTo(14.5f); lineTo(19f, 7.5f); verticalLineTo(20f); curveTo(19f, 20.6f, 18.6f, 21f, 18f, 21f)
            horizontalLineTo(6f); curveTo(5.4f, 21f, 5f, 20.6f, 5f, 20f); verticalLineTo(4f); curveTo(5f, 3.4f, 5.4f, 3f, 6f, 3f); close()
            moveTo(14f, 3f); verticalLineTo(8f); horizontalLineTo(19f)
            moveTo(8.5f, 14f); horizontalLineTo(15.5f)
            moveTo(8.5f, 17f); horizontalLineTo(13f)
        }
    }

    val RadioButtonUnchecked: ImageVector by lazy {
        strokeIcon("RadioButtonUnchecked") {
            moveTo(12f, 3f)
            curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
            curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
            curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
            curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f); close()
        }
    }

    val Remove: ImageVector by lazy {
        strokeIcon("Remove", strokeWidth = 2.1f) {
            moveTo(5f, 12f); horizontalLineTo(19f)
        }
    }

    val Shop: ImageVector by lazy {
        icon("Shop") {
            moveTo(16f, 6f); verticalLineTo(4f); curveTo(16f, 2.89f, 15.11f, 2f, 14f, 2f); horizontalLineTo(10f)
            curveTo(8.89f, 2f, 8f, 2.89f, 8f, 4f); verticalLineTo(6f); horizontalLineTo(2f); verticalLineTo(19f)
            curveTo(2f, 20.11f, 2.89f, 21f, 4f, 21f); horizontalLineTo(20f)
            curveTo(21.11f, 21f, 22f, 20.11f, 22f, 19f); verticalLineTo(6f); close()
            moveTo(10f, 4f); horizontalLineTo(14f); verticalLineTo(6f); horizontalLineTo(10f); close()
            moveTo(20f, 19f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineTo(20f); close()
            moveTo(9f, 18f); lineTo(16.5f, 13f); lineTo(9f, 9f); close()
        }
    }

    val TextFields: ImageVector by lazy {
        icon("TextFields") {
            moveTo(2.5f, 4f); verticalLineTo(7f); horizontalLineTo(7.5f); verticalLineTo(19f); horizontalLineTo(10.5f); verticalLineTo(7f); horizontalLineTo(15.5f); verticalLineTo(4f); close()
            moveTo(21.5f, 9f); horizontalLineTo(12.5f); verticalLineTo(12f); horizontalLineTo(15.5f); verticalLineTo(19f); horizontalLineTo(18.5f); verticalLineTo(12f); horizontalLineTo(21.5f); close()
        }
    }

    val TouchApp: ImageVector by lazy {
        strokeIcon("TouchApp") {
            moveTo(9.5f, 12.5f); verticalLineTo(6.5f)
            curveTo(9.5f, 5.4f, 10.4f, 4.5f, 11.5f, 4.5f)
            curveTo(12.6f, 4.5f, 13.5f, 5.4f, 13.5f, 6.5f)
            verticalLineTo(11f)
            moveTo(13.5f, 11f); horizontalLineTo(16.5f)
            curveTo(18f, 11f, 19f, 12.2f, 19f, 13.7f)
            verticalLineTo(16f)
            curveTo(19f, 18.8f, 16.8f, 21f, 14f, 21f)
            horizontalLineTo(11.5f)
            curveTo(9.5f, 21f, 8f, 19.7f, 7f, 18f)
            lineTo(5.2f, 14.8f)
            curveTo(4.7f, 13.9f, 5.1f, 12.8f, 6f, 12.4f)
            curveTo(6.8f, 12f, 7.8f, 12.3f, 8.3f, 13.1f)
            lineTo(9.5f, 15f)
            moveTo(7f, 6.5f); curveTo(7f, 4f, 9f, 2f, 11.5f, 2f); curveTo(14f, 2f, 16f, 4f, 16f, 6.5f)
        }
    }

    val Translate: ImageVector by lazy {
        icon("Translate") {
            moveTo(12.87f, 15.07f); lineTo(10.33f, 12.56f); lineTo(10.36f, 12.53f)
            curveTo(12.1f, 10.59f, 13.34f, 8.36f, 14.07f, 6f); horizontalLineTo(17f); verticalLineTo(4f); horizontalLineTo(10f); verticalLineTo(2f); horizontalLineTo(8f); verticalLineTo(4f); horizontalLineTo(1f); verticalLineTo(6f); horizontalLineTo(12.17f)
            curveTo(11.5f, 7.92f, 10.44f, 9.75f, 9f, 11.35f)
            curveTo(8.07f, 10.32f, 7.3f, 9.19f, 6.69f, 8f); horizontalLineTo(4.69f)
            curveTo(5.42f, 9.63f, 6.42f, 11.17f, 7.67f, 12.56f); lineTo(2.58f, 17.58f); lineTo(4f, 19f); lineTo(9f, 14f); lineTo(12.11f, 17.11f); close()
            moveTo(18.5f, 10f); horizontalLineTo(16.5f); lineTo(12f, 22f); horizontalLineTo(14f); lineTo(15.12f, 19f); horizontalLineTo(19.87f); lineTo(21f, 22f); horizontalLineTo(23f); close()
            moveTo(15.88f, 17f); lineTo(17.5f, 12.67f); lineTo(19.12f, 17f); close()
        }
    }

    val Tune: ImageVector by lazy {
        strokeIcon("Tune", strokeWidth = 1.9f) {
            moveTo(4f, 6f); horizontalLineTo(10f); moveTo(14f, 6f); horizontalLineTo(20f)
            moveTo(10f, 4f); verticalLineTo(8f)
            moveTo(4f, 12f); horizontalLineTo(14f); moveTo(18f, 12f); horizontalLineTo(20f)
            moveTo(14f, 10f); verticalLineTo(14f)
            moveTo(4f, 18f); horizontalLineTo(7f); moveTo(11f, 18f); horizontalLineTo(20f)
            moveTo(7f, 16f); verticalLineTo(20f)
        }
    }

    val ViewAgenda: ImageVector by lazy {
        icon("ViewAgenda") {
            moveTo(19f, 5f); verticalLineTo(9f); horizontalLineTo(5f); verticalLineTo(5f); close()
            moveTo(19f, 15f); verticalLineTo(19f); horizontalLineTo(5f); verticalLineTo(15f); close()
            moveTo(20f, 3f); horizontalLineTo(4f); curveTo(3.45f, 3f, 3f, 3.45f, 3f, 4f); verticalLineTo(10f)
            curveTo(3f, 10.55f, 3.45f, 11f, 4f, 11f); horizontalLineTo(20f)
            curveTo(20.55f, 11f, 21f, 10.55f, 21f, 10f); verticalLineTo(4f); curveTo(21f, 3.45f, 20.55f, 3f, 20f, 3f); close()
            moveTo(20f, 13f); horizontalLineTo(4f); curveTo(3.45f, 13f, 3f, 13.45f, 3f, 14f); verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f); horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f); verticalLineTo(14f); curveTo(21f, 13.45f, 20.55f, 13f, 20f, 13f); close()
        }
    }
}
