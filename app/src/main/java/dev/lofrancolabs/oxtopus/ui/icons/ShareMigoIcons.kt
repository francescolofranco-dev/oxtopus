package dev.lofrancolabs.oxtopus.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import dev.lofrancolabs.oxtopus.model.IconKey

/**
 * Stroke-based 24x24 icons built directly from the ShareMigo HTML template's SVG symbols.
 */
object ShareMigoIcons {

    private fun buildStrokeIcon(
        name: String,
        vararg paths: String,
        strokeWidth: Float = 1.8f
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        val strokeBrush = SolidColor(Color.Black)
        for (pathData in paths) {
            val nodes = PathParser().parsePathString(pathData).toNodes()
            builder.addPath(
                pathData = nodes,
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }

    val Handshake: ImageVector by lazy {
        buildStrokeIcon(
            "Handshake",
            "m11 17 2 2a1 1 0 0 0 1.4 0l5.6-5.6a2 2 0 0 0 0-2.8l-4.6-4.6a3 3 0 0 0-4.2 0L7 10a1.5 1.5 0 0 0 2.1 2.1l2.4-2.4 5.5 5.5",
            "M4 7l-3 5 6 6a1 1 0 0 0 1.4 0L10 16",
            "m5 7 2-2 4 1",
            "M17 5l2-1 4 7-3 2",
            "M9 15l3 3",
            "m14 13 3 3"
        )
    }

    val Home: ImageVector by lazy {
        buildStrokeIcon(
            "Home",
            "m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"
        )
    }

    val Users: ImageVector by lazy {
        buildStrokeIcon(
            "Users",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M22 21v-2a4 4 0 0 0-3-3.9",
            "M16 3.1a4 4 0 0 1 0 7.8",
            "M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z"
        )
    }

    val Activity: ImageVector by lazy {
        buildStrokeIcon(
            "Activity",
            "M3 12h4l3-8 4 16 3-8h4"
        )
    }

    val Person: ImageVector by lazy {
        buildStrokeIcon(
            "Person",
            "M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
            "M4 21v-2a5 5 0 0 1 5-5h6a5 5 0 0 1 5 5v2"
        )
    }

    val Plus: ImageVector by lazy {
        buildStrokeIcon(
            "Plus",
            "M12 5v14",
            "M5 12h14"
        )
    }

    val Transfer: ImageVector by lazy {
        buildStrokeIcon(
            "Transfer",
            "M3 7h17l-4-4",
            "M21 17H4l4 4",
            "M20 7l-4 4",
            "M4 17l4-4"
        )
    }

    val Plane: ImageVector by lazy {
        buildStrokeIcon(
            "Plane",
            "M21 16v-2l-8-5V3.5a1.5 1.5 0 0 0-3 0V9l-8 5v2l8-2.5V19l-2 1.5V22l3.5-1l3.5 1v-1.5L13 19v-5.5l8 2.5Z",
            strokeWidth = 1.7f
        )
    }

    val Coffee: ImageVector by lazy {
        buildStrokeIcon(
            "Coffee",
            "M3 8h14v7a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4z",
            "M17 9h2a3 3 0 0 1 0 6h-2",
            "M3 22h17",
            "M7 2v3",
            "M12 2v3"
        )
    }

    val Receipt: ImageVector by lazy {
        buildStrokeIcon(
            "Receipt",
            "M5 3l3 2 4-2 4 2 3-2v18l-3-2-4 2-4-2-3 2z",
            "M9 9h6",
            "M9 14h6"
        )
    }

    val Check: ImageVector by lazy {
        buildStrokeIcon(
            "Check",
            "m5 12 4 4L19 6"
        )
    }

    val ArrowLeft: ImageVector by lazy {
        buildStrokeIcon(
            "ArrowLeft",
            "M19 12H5",
            "m12 19-7-7 7-7"
        )
    }

    val ArrowRight: ImageVector by lazy {
        buildStrokeIcon(
            "ArrowRight",
            "M5 12h14",
            "m12 5 7 7-7 7"
        )
    }

    val BookOpen: ImageVector by lazy {
        buildStrokeIcon(
            "BookOpen",
            "M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z",
            "M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z"
        )
    }

    val Edit: ImageVector by lazy {
        buildStrokeIcon(
            "Edit",
            "M12 20h9",
            "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"
        )
    }

    val Trash: ImageVector by lazy {
        buildStrokeIcon(
            "Trash",
            "M3 6h18",
            "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"
        )
    }

    val Search: ImageVector by lazy {
        buildStrokeIcon(
            "Search",
            "M19 11a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z",
            "m21 21-4.3-4.3"
        )
    }

    val UserPlus: ImageVector by lazy {
        buildStrokeIcon(
            "UserPlus",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
            "M19 8v6",
            "M16 11h6"
        )
    }

    val Share: ImageVector by lazy {
        buildStrokeIcon(
            "Share",
            "M9 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z",
            "M21 5a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z",
            "M21 19a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z",
            "M8.59 10.49L15.41 6.51",
            "M8.59 13.51L15.41 17.49"
        )
    }

    val Link: ImageVector by lazy {
        buildStrokeIcon(
            "Link",
            "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71",
            "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"
        )
    }

    val ChevronDown: ImageVector by lazy {
        buildStrokeIcon(
            "ChevronDown",
            "m6 9 6 6 6-6"
        )
    }

    val ChevronUp: ImageVector by lazy {
        buildStrokeIcon(
            "ChevronUp",
            "m18 15-6-6-6 6"
        )
    }

    val Sun: ImageVector by lazy {
        buildStrokeIcon(
            "Sun",
            "M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
            "M12 2v2",
            "M12 20v2",
            "m4.93 4.93 1.41 1.41",
            "m17.66 17.66 1.41 1.41",
            "M2 12h2",
            "M20 12h2",
            "m6.34 17.66-1.41 1.41",
            "m19.07 4.93-1.41 1.41"
        )
    }

    val Mountain: ImageVector by lazy {
        buildStrokeIcon(
            "Mountain",
            "m8 3 4 8 5-5 5 15H2L8 3z"
        )
    }

    val Car: ImageVector by lazy {
        buildStrokeIcon(
            "Car",
            "M19 17h2c.6 0 1-.4 1-1v-3c0-.9-.7-1.7-1.5-1.9C18.7 10.6 16 10 16 10s-1.3-1.4-2.2-2.3c-.5-.4-1.1-.7-1.8-.7H5c-.6 0-1.1.4-1.4.9l-1.4 2.9A3.7 3.7 0 0 0 2 12v4c0 .6.4 1 1 1h2",
            "M9 17a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z",
            "M9 17h6",
            "M19 17a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z"
        )
    }

    val Utensils: ImageVector by lazy {
        buildStrokeIcon(
            "Utensils",
            "M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2",
            "M7 2v20",
            "M21 15V2v0a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3Zm0 0v7"
        )
    }

    val Settings: ImageVector by lazy {
        buildStrokeIcon(
            "Settings",
            "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
            "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z"
        )
    }

    val Camera: ImageVector by lazy {
        buildStrokeIcon(
            "Camera",
            "M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3z",
            "M15 13a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z"
        )
    }

    val RotateLeft: ImageVector by lazy {
        buildStrokeIcon(
            "RotateLeft",
            "M3 12a9 9 0 1 0 3-6.7L3 8",
            "M3 3v5h5"
        )
    }

    val RotateRight: ImageVector by lazy {
        buildStrokeIcon(
            "RotateRight",
            "M21 12a9 9 0 1 1-3-6.7L21 8",
            "M21 3v5h-5"
        )
    }

    val Eye: ImageVector by lazy {
        buildStrokeIcon(
            "Eye",
            "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z",
            "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z"
        )
    }

    val Calendar: ImageVector by lazy {
        buildStrokeIcon(
            "Calendar",
            "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z",
            "M16 2v4",
            "M8 2v4",
            "M3 10h18"
        )
    }

    val SimplifyDebts: ImageVector by lazy {
        buildStrokeIcon(
            "SimplifyDebts",
            "M8.5 6a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0Z",
            "M20.5 6a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0Z",
            "M14.5 18a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0Z",
            "M8.5 6h7",
            "M7.2 8.2L10.8 15.8",
            "M16.8 8.2L13.2 15.8"
        )
    }

    val LogOut: ImageVector by lazy {
        buildStrokeIcon(
            "LogOut",
            "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
            "M16 17l5-5-5-5",
            "M21 12H9"
        )
    }

    val Equals: ImageVector by lazy {
        buildStrokeIcon(
            "Equals",
            "M5 9h14",
            "M5 15h14"
        )
    }

    val Close: ImageVector by lazy {
        buildStrokeIcon(
            "Close",
            "M18 6 6 18",
            "M6 6l12 12"
        )
    }

    val Appearance: ImageVector by lazy {
        val builder = ImageVector.Builder(
            name = "Appearance",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        val strokeBrush = SolidColor(Color.Black)
        builder.addPath(
            pathData = PathParser().parsePathString("M22 12A10 10 0 1 1 2 12a10 10 0 0 1 20 0Z").toNodes(),
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        builder.addPath(
            pathData = PathParser().parsePathString("M12 6a6 6 0 0 1 0 12Z").toNodes(),
            fill = strokeBrush
        )
        builder.build()
    }

    val PieChart: ImageVector by lazy {
        buildStrokeIcon(
            "PieChart",
            "M21.21 15.89A10 10 0 1 1 8 2.83",
            "M22 12A10 10 0 0 0 12 2v10z"
        )
    }

    val Bell: ImageVector by lazy {
        buildStrokeIcon(
            "Bell",
            "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9",
            "M10.3 21a1.94 1.94 0 0 0 3.4 0"
        )
    }

    val Mail: ImageVector by lazy {
        buildStrokeIcon(
            "Mail",
            "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z",
            "m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7"
        )
    }

    val Sliders: ImageVector by lazy {
        buildStrokeIcon(
            "Sliders",
            "M21 4h-7",
            "M10 4H3",
            "M21 12h-9",
            "M8 12H3",
            "M21 20h-5",
            "M12 20H3",
            "M14 2v4",
            "M8 10v4",
            "M16 18v4"
        )
    }

    val Star: ImageVector by lazy {
        buildStrokeIcon(
            "Star",
            "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"
        )
    }

    val Shield: ImageVector by lazy {
        buildStrokeIcon(
            "Shield",
            "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"
        )
    }

    val Octopus: ImageVector by lazy {
        val builder = ImageVector.Builder(
            name = "Octopus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 108f,
            viewportHeight = 108f
        )
        val tintBrush = SolidColor(Color.Black)
        builder.addPath(
            pathData = PathParser().parsePathString(
                "M35,48.5A19,19 0 0,1 73,48.5C73,57 66.5,62 54,62C41.5,62 35,57 35,48.5Z" +
                    "M47.1,43.5A2.3,2.3 0 0,1 49.4,45.8V49.4A2.3,2.3 0 0,1 47.1,51.7A2.3,2.3 0 0,1 44.8,49.4V45.8A2.3,2.3 0 0,1 47.1,43.5Z" +
                    "M60.9,43.5A2.3,2.3 0 0,1 63.2,45.8V49.4A2.3,2.3 0 0,1 60.9,51.7A2.3,2.3 0 0,1 58.6,49.4V45.8A2.3,2.3 0 0,1 60.9,43.5Z"
            ).toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = tintBrush
        )
        val tentacles = listOf(
            "M40,57.5C32,59.5 27,65.5 29.5,72C31,75.8 36,75.5 37.5,72",
            "M48.5,60.5C47.5,68 46.5,74.5 44.5,78.5",
            "M59.5,60.5C60.5,68 61.5,74.5 63.5,78.5",
            "M68,57.5C76,59.5 81,65.5 78.5,72C77,75.8 72,75.5 70.5,72"
        )
        for (pathData in tentacles) {
            builder.addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                fill = null,
                stroke = tintBrush,
                strokeLineWidth = 6.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        builder.build()
    }

    fun forKey(key: IconKey): ImageVector = when (key) {
        IconKey.HANDSHAKE -> Handshake
        IconKey.HOME -> Home
        IconKey.USERS -> Users
        IconKey.ACTIVITY -> Activity
        IconKey.PERSON -> Person
        IconKey.PLUS -> Plus
        IconKey.TRANSFER -> Transfer
        IconKey.PLANE -> Plane
        IconKey.COFFEE -> Coffee
        IconKey.RECEIPT -> Receipt
        IconKey.CHECK -> Check
        IconKey.SUN -> Sun
        IconKey.MOUNTAIN -> Mountain
        IconKey.CAR -> Car
        IconKey.UTENSILS -> Utensils
        IconKey.SETTINGS -> Settings
        IconKey.CAMERA -> Camera
    }
}
