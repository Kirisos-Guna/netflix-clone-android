package com.netflix.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * One icon vocabulary for every chrome surface, drawn to match the Netflix app
 * screenshots: thin outlined strokes with round caps, solid only for the play
 * triangle, pause bars, dropdown caret and small dots.
 * Player-only controls (replay/forward/speed/quality/episodes) keep the filled set.
 */
object AppIcons {
    val Home: ImageVector = vec("Home") {
        line { moveTo(4f, 10.5f); lineTo(12f, 3.5f); lineTo(20f, 10.5f); lineTo(20f, 19f); quadTo(20f, 20.5f, 18.5f, 20.5f); lineTo(5.5f, 20.5f); quadTo(4f, 20.5f, 4f, 19f); close() }
        line { moveTo(9.5f, 16.5f); lineTo(14.5f, 16.5f) }
    }
    val Mic: ImageVector = vec("Mic") {
        line(1.9f) {
            moveTo(12f, 3.4f)
            curveTo(10.3f, 3.4f, 9.2f, 4.6f, 9.2f, 6.4f)
            lineTo(9.2f, 11.6f)
            curveTo(9.2f, 13.4f, 10.3f, 14.6f, 12f, 14.6f)
            curveTo(13.7f, 14.6f, 14.8f, 13.4f, 14.8f, 11.6f)
            lineTo(14.8f, 6.4f)
            curveTo(14.8f, 4.6f, 13.7f, 3.4f, 12f, 3.4f)
            close()
        }
        line(1.9f) { moveTo(5.8f, 11.4f); curveTo(5.8f, 15.2f, 8.4f, 17.6f, 12f, 17.6f); curveTo(15.6f, 17.6f, 18.2f, 15.2f, 18.2f, 11.4f) }
        line(1.9f) { moveTo(12f, 17.6f); lineTo(12f, 20.8f) }
    }
    val Search: ImageVector = vec("Search") {
        line(2f) { circle(11f, 11f, 6.5f) }
        line(2f) { moveTo(16f, 16f); lineTo(20.5f, 20.5f) }
    }
    /** Chromecast mark: rounded screen outline, wifi arcs in the bottom-left corner. */
    val Cast: ImageVector = vec("Cast") {
        line(1.9f) {
            moveTo(3.6f, 11.8f); lineTo(3.6f, 6.6f)
            quadTo(3.6f, 4.8f, 5.4f, 4.8f)
            lineTo(18.6f, 4.8f); quadTo(20.4f, 4.8f, 20.4f, 6.6f)
            lineTo(20.4f, 17.4f); quadTo(20.4f, 19.2f, 18.6f, 19.2f)
            lineTo(12.2f, 19.2f)
        }
        line(1.9f) { moveTo(3.6f, 13.6f); quadTo(9.2f, 13.6f, 9.2f, 19.2f) }
        line(1.9f) { moveTo(3.6f, 16.6f); quadTo(6.1f, 16.6f, 6.1f, 19.1f) }
        solid { circle(4.0f, 19.0f, 1.25f) }
    }
    /** Netflix download mark: downward arrow over a wide shallow curved tray. */
    val Download: ImageVector = vec("Download") {
        line(2.0f) { moveTo(12f, 4.2f); lineTo(12f, 13.6f) }
        line(2.0f) { moveTo(7.6f, 9.6f); lineTo(12f, 14f); lineTo(16.4f, 9.6f) }
        line(2.0f) { moveTo(2.6f, 17.2f); quadTo(12f, 22f, 21.4f, 17.2f) }
    }
    val DownloadSeason: ImageVector = Download
    /** Notification bell with top knob, flared skirt and a rounded clapper below. */
    val Bell: ImageVector = vec("Bell") {
        line(1.9f) { moveTo(12f, 3.2f); lineTo(12f, 5.2f) }
        line(1.9f) {
            moveTo(5.4f, 17.4f); lineTo(5.4f, 11.4f)
            curveTo(5.4f, 7.9f, 8.4f, 5.2f, 12f, 5.2f)
            curveTo(15.6f, 5.2f, 18.6f, 7.9f, 18.6f, 11.4f)
            lineTo(18.6f, 17.4f)
        }
        line(1.9f) { moveTo(3.6f, 17.6f); lineTo(20.4f, 17.6f) }
        line(1.9f) { moveTo(9.6f, 20.2f); quadTo(12f, 22f, 14.4f, 20.2f) }
    }
    val Add: ImageVector = vec("Add") {
        line(2f) { moveTo(12f, 4.5f); lineTo(12f, 19.5f) }
        line(2f) { moveTo(4.5f, 12f); lineTo(19.5f, 12f) }
    }
    val Check: ImageVector = vec("Check") {
        line(2.3f) { moveTo(4.5f, 12.5f); lineTo(9.5f, 17.5f); lineTo(19.5f, 7f) }
    }
    val ThumbUp: ImageVector = vec("ThumbUp") { thumb() }
    val ThumbDown: ImageVector = vec("ThumbDown") { group(rotate = 180f, pivotX = 12f, pivotY = 12f) { thumb() } }
    val Share: ImageVector = vec("Share") {
        solid { circle(18f, 5f, 2.9f); circle(6f, 12f, 2.9f); circle(18f, 19f, 2.9f) }
        line(1.8f) { moveTo(8.6f, 10.6f); lineTo(15.4f, 6.4f) }
        line(1.8f) { moveTo(8.6f, 13.4f); lineTo(15.4f, 17.6f) }
    }
    /** Hotstar detail action: arrow down onto a single line. */
    val HsDownload: ImageVector = vec("HsDownload") {
        line(2f) { moveTo(12f, 3.4f); lineTo(12f, 15f) }
        line(2f) { moveTo(6.8f, 9.8f); lineTo(12f, 15f); lineTo(17.2f, 9.8f) }
        line(2f) { moveTo(5.4f, 19.6f); lineTo(18.6f, 19.6f) }
    }
    /** Hotstar detail action: outlined share arrow curving up to the right. */
    val HsShare: ImageVector = vec("HsShare") {
        line(1.9f) {
            moveTo(4.4f, 19f)
            curveTo(4.7f, 13.2f, 8.3f, 10.3f, 14.2f, 10.1f)
            lineTo(14.2f, 5.6f)
            lineTo(20.6f, 11.8f)
            lineTo(14.2f, 18f)
            lineTo(14.2f, 13.4f)
            curveTo(9.6f, 13.5f, 6.5f, 15.3f, 4.4f, 19f)
            close()
        }
    }
    /** Circle arrow (clockwise, gap top-right) with a play mark: "Watch from Beginning". */
    val WatchStart: ImageVector = vec("WatchStart") {
        line(1.9f) {
            moveTo(19.52f, 9.26f)
            arcTo(8f, 8f, 0f, true, true, 16.0f, 5.07f)
        }
        line(1.9f) { moveTo(12.8f, 5.1f); lineTo(16.0f, 5.07f); lineTo(14.4f, 2.3f) }
        solid {
            moveTo(10.6f, 8.7f); lineTo(15.1f, 12f); lineTo(10.6f, 15.3f); close()
        }
    }

    /** Speaker with an X: the muted-trailer mark on the title page. */
    val Mute: ImageVector = vec("Mute") {
        line(1.8f) {
            moveTo(4f, 9.4f); lineTo(7.4f, 9.4f); lineTo(11.8f, 5.6f); lineTo(11.8f, 18.4f)
            lineTo(7.4f, 14.6f); lineTo(4f, 14.6f); close()
        }
        line(1.9f) { moveTo(15.4f, 9f); lineTo(20.4f, 14.4f) }
        line(1.9f) { moveTo(20.4f, 9f); lineTo(15.4f, 14.4f) }
    }
    val Info: ImageVector = vec("Info") {
        line(1.9f) { circle(12f, 12f, 9.3f) }
        line(2.2f) { moveTo(12f, 11f); lineTo(12f, 17f) }
        solid { circle(12f, 7.8f, 1.35f) }
    }
    val More: ImageVector = vec("More") {
        solid { circle(12f, 5.5f, 1.8f); circle(12f, 12f, 1.8f); circle(12f, 18.5f, 1.8f) }
    }
    val Delete: ImageVector = vec("Delete") {
        line { moveTo(4f, 7f); lineTo(20f, 7f) }
        line { moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f) }
        line { moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f) }
    }
    /**
     * Netflix profile pencil: outlined diagonal pencil pointing bottom-left — rounded
     * eraser cap, ferrule band, two shaft grooves either side of a centre spine, solid
     * tapered tip. Traced from the native 66 px (@3x) render, 6 px wall / 32 px wide /
     * 81 px long, redrawn in 24 u and rotated 45° around the icon centre.
     */
    val Edit: ImageVector = vec("Edit") {
        group(rotate = 45f, pivotX = 12f, pivotY = 12f) {
            // outline wall (6 px = 1.5 u): rounded top corners, straight sides, 45° chamfer to the tip
            line(1.5f) {
                moveTo(10.0f, 2.625f)
                lineTo(14.0f, 2.625f)
                curveTo(14.69f, 2.625f, 15.25f, 3.185f, 15.25f, 3.875f)
                lineTo(15.25f, 18.19f)
                lineTo(12.0f, 21.44f)
                lineTo(8.75f, 18.19f)
                lineTo(8.75f, 3.875f)
                curveTo(8.75f, 3.185f, 9.31f, 2.625f, 10.0f, 2.625f)
                close()
            }
            // ferrule band across the full width (rows 13..18 px)
            solid {
                moveTo(8.0f, 5.125f); lineTo(16.0f, 5.125f)
                lineTo(16.0f, 6.625f); lineTo(8.0f, 6.625f); close()
            }
            // centre spine splitting the shaft cavity into two grooves (rows 19..62 px)
            solid {
                moveTo(11.25f, 6.625f); lineTo(12.75f, 6.625f)
                lineTo(12.75f, 17.625f); lineTo(11.25f, 17.625f); close()
            }
            // lead cone inside the tip (rounded apex at row 69, merges into the walls)
            solid { circle(12.0f, 19.7f, 0.75f) }
        }
    }
    val Close: ImageVector = vec("Close") {
        line(2f) { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    }
    val Back: ImageVector = vec("Back") {
        line(2.2f) { moveTo(20f, 12f); lineTo(5f, 12f) }
        line(2.2f) { moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) }
    }
    /**
     * Detail-page back arrow traced 1:1 from the real Netflix phone frame
     * (1080 px @ 3 px/dp): 48 x 48 px ink = 16 dp, 6 px = 2 dp stroke, round-capped
     * head whose tips sit half the ink width from the tip, flat butt-ended shaft.
     * At 24 dp the ink spans 16 dp (4..20 in the 24 unit box).
     */
    val NfBack: ImageVector = vec("NfBack") {
        lineButt(2f) { moveTo(20f, 12f); lineTo(5f, 12f) }
        line(2f) { moveTo(12f, 5f); lineTo(5f, 12f); lineTo(12f, 19f) }
    }
    val ChevronRight: ImageVector = vec("ChevronRight") {
        line(2f) { moveTo(9f, 5.5f); lineTo(16f, 12f); lineTo(9f, 18.5f) }
    }
    val ChevronDown: ImageVector = vec("ChevronDown") {
        solid { moveTo(6.5f, 9.5f); lineTo(17.5f, 9.5f); lineTo(12f, 15.5f); close() }
    }
    val Settings: ImageVector = vec("Settings") { gear() }
    val Account: ImageVector = vec("Account") {
        line { circle(12f, 8f, 4f) }
        line { moveTo(4.5f, 21f); curveTo(4.5f, 16.5f, 8f, 14.5f, 12f, 14.5f); curveTo(16f, 14.5f, 19.5f, 16.5f, 19.5f, 21f); close() }
    }
    val Help: ImageVector = vec("Help") {
        line { circle(12f, 12f, 9f) }
        line { moveTo(9.3f, 9.3f); curveTo(9.3f, 7.4f, 10.5f, 6.5f, 12f, 6.5f); curveTo(13.6f, 6.5f, 14.8f, 7.5f, 14.8f, 9f); curveTo(14.8f, 10.6f, 12f, 11f, 12f, 13.5f) }
        solid { circle(12f, 16.8f, 1.15f) }
    }
    val Logout: ImageVector = vec("Logout") {
        line { moveTo(10f, 4f); lineTo(4f, 4f); lineTo(4f, 20f); lineTo(10f, 20f) }
        line { moveTo(14.5f, 8f); lineTo(19f, 12f); lineTo(14.5f, 16f) }
        line { moveTo(19f, 12f); lineTo(9f, 12f) }
    }
    val Lock: ImageVector = vec("Lock") { lock(open = false) }
    val LockOpen: ImageVector = vec("LockOpen") { lock(open = true) }
    val Shield: ImageVector = vec("Shield") {
        line { moveTo(12f, 2.8f); lineTo(20f, 7.2f); lineTo(20f, 16.8f); lineTo(12f, 21.2f); lineTo(4f, 16.8f); lineTo(4f, 7.2f); close() }
        line(2f) { moveTo(12f, 7.5f); lineTo(12f, 13f) }
        solid { circle(12f, 16.2f, 1.2f) }
    }
    val Translate: ImageVector = vec("Translate") {
        line(1.8f) { moveTo(14f, 5f); lineTo(21f, 5f); moveTo(17.5f, 3.5f); lineTo(17.5f, 5f) }
        line(1.8f) { moveTo(15.5f, 5f); curveTo(15.5f, 9f, 14.5f, 11.5f, 13f, 13f) }
        line(1.8f) { moveTo(19.5f, 5f); curveTo(19.5f, 9f, 20.5f, 11f, 21f, 12f) }
        line(1.8f) { moveTo(3f, 20f); lineTo(8.5f, 7f); lineTo(14f, 20f); moveTo(5.2f, 15.5f); lineTo(11.8f, 15.5f) }
    }
    val Subtitles: ImageVector = vec("Subtitles") {
        line(1.8f) { moveTo(3f, 4.5f); lineTo(21f, 4.5f); lineTo(21f, 17f); lineTo(13f, 17f); lineTo(9f, 21f); lineTo(9f, 17f); lineTo(3f, 17f); close() }
        line(1.8f) { moveTo(7f, 9f); lineTo(17f, 9f); moveTo(7f, 12.5f); lineTo(13f, 12.5f) }
    }
    val TextFields: ImageVector = vec("TextFields") {
        line(1.8f) { moveTo(3f, 4.5f); lineTo(21f, 4.5f); lineTo(21f, 17f); lineTo(13f, 17f); lineTo(9f, 21f); lineTo(9f, 17f); lineTo(3f, 17f); close() }
        line(1.8f) { moveTo(5.5f, 13.5f); lineTo(7.8f, 7.5f); lineTo(10.1f, 13.5f); moveTo(6.4f, 11.5f); lineTo(9.2f, 11.5f) }
        line(1.8f) { moveTo(13f, 13.5f); lineTo(15.3f, 7.5f); lineTo(17.6f, 13.5f); moveTo(13.9f, 11.5f); lineTo(16.7f, 11.5f) }
    }
    val SkipNext: ImageVector = vec("SkipNext") {
        line(1.8f) { moveTo(3f, 5.5f); lineTo(21f, 5.5f); lineTo(21f, 18.5f); lineTo(3f, 18.5f); close() }
        solid { moveTo(9.5f, 9f); lineTo(15.5f, 12f); lineTo(9.5f, 15f); close() }
    }
    val Autorenew: ImageVector = vec("Autorenew") {
        line(1.8f) { moveTo(19f, 12f); curveTo(19f, 16f, 16f, 19f, 12f, 19f); curveTo(8f, 19f, 5f, 16f, 5f, 12f); curveTo(5f, 8f, 8f, 5f, 12f, 5f); curveTo(14f, 5f, 15.5f, 5.8f, 16.5f, 7f) }
        line(1.8f) { moveTo(17.5f, 4.5f); lineTo(16.5f, 7.6f); lineTo(13.4f, 6.6f) }
        solid { moveTo(10.2f, 9.3f); lineTo(14.8f, 12f); lineTo(10.2f, 14.7f); close() }
    }
    val Refresh: ImageVector = vec("Refresh") {
        line(2f) { moveTo(20f, 12f); curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f); curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f); curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f); curveTo(14.5f, 4f, 16.7f, 5.2f, 18.1f, 7f) }
        line(2f) { moveTo(18.5f, 2.8f); lineTo(18.5f, 7.5f); lineTo(13.8f, 7.5f) }
    }
    val OpenInBrowser: ImageVector = vec("OpenInBrowser") {
        line(1.9f) { moveTo(13f, 4f); lineTo(20f, 4f); lineTo(20f, 11f) }
        line(1.9f) { moveTo(20f, 4f); lineTo(10f, 14f) }
        line(1.9f) { moveTo(18f, 13.5f); lineTo(18f, 20f); lineTo(4f, 20f); lineTo(4f, 6f); lineTo(11f, 6f) }
    }

    /** Exact cast mark: rounded screen + corner-cut wifi arcs, traced from the real Netflix phone frame. */
    val NfCast: ImageVector = vec("NfCast") {
        traced {
            moveTo(3.50f, 4.08f); lineTo(2.71f, 4.50f); lineTo(2.39f, 4.83f); lineTo(2.07f, 5.50f);
            lineTo(2.00f, 6.83f); lineTo(2.17f, 7.00f); lineTo(3.17f, 7.01f); lineTo(3.83f, 7.12f);
            lineTo(4.00f, 6.83f); lineTo(4.00f, 6.17f); lineTo(4.17f, 6.00f); lineTo(19.83f, 6.00f);
            lineTo(20.00f, 6.17f); lineTo(20.00f, 17.83f); lineTo(19.83f, 18.00f); lineTo(15.17f, 18.00f);
            lineTo(14.89f, 18.17f); lineTo(15.00f, 19.83f); lineTo(15.17f, 20.00f); lineTo(20.17f, 19.98f);
            lineTo(20.50f, 19.92f); lineTo(21.17f, 19.60f); lineTo(21.59f, 19.17f); lineTo(21.93f, 18.50f);
            lineTo(22.00f, 17.83f); lineTo(22.00f, 6.17f); lineTo(21.93f, 5.50f); lineTo(21.61f, 4.83f);
            lineTo(21.17f, 4.39f); lineTo(20.50f, 4.08f); lineTo(19.83f, 4.00f); lineTo(4.17f, 4.00f); close();
            moveTo(2.17f, 9.01f); lineTo(2.01f, 9.17f); lineTo(2.00f, 10.83f); lineTo(2.17f, 11.01f);
            lineTo(3.50f, 11.12f); lineTo(4.50f, 11.38f); lineTo(5.50f, 11.73f); lineTo(7.17f, 12.66f);
            lineTo(8.50f, 13.83f); lineTo(9.58f, 15.17f); lineTo(9.71f, 15.50f); lineTo(9.95f, 15.83f);
            lineTo(10.07f, 16.17f); lineTo(10.30f, 16.50f); lineTo(10.90f, 18.50f); lineTo(10.99f, 19.83f);
            lineTo(11.17f, 20.00f); lineTo(12.83f, 19.99f); lineTo(12.99f, 19.83f); lineTo(12.89f, 18.83f);
            lineTo(12.61f, 17.17f); lineTo(12.46f, 16.83f); lineTo(12.29f, 16.17f); lineTo(11.31f, 14.17f);
            lineTo(10.28f, 12.83f); lineTo(9.67f, 12.17f); lineTo(8.50f, 11.05f); lineTo(6.17f, 9.79f);
            lineTo(5.17f, 9.54f); lineTo(4.83f, 9.40f); lineTo(3.17f, 9.11f); close();
            moveTo(2.17f, 13.01f); lineTo(2.01f, 13.17f); lineTo(2.00f, 14.83f); lineTo(2.17f, 15.01f);
            lineTo(3.17f, 15.12f); lineTo(4.17f, 15.46f); lineTo(5.50f, 16.45f); lineTo(6.32f, 17.50f);
            lineTo(6.64f, 18.17f); lineTo(6.94f, 19.17f); lineTo(6.99f, 19.83f); lineTo(7.17f, 20.00f);
            lineTo(8.83f, 19.99f); lineTo(8.99f, 19.83f); lineTo(8.94f, 18.83f); lineTo(8.61f, 17.50f);
            lineTo(7.91f, 16.17f); lineTo(7.07f, 15.17f); lineTo(5.83f, 14.13f); lineTo(4.50f, 13.42f);
            lineTo(3.17f, 13.12f); close();
            moveTo(2.17f, 17.02f); lineTo(2.02f, 17.17f); lineTo(2.00f, 19.83f); lineTo(2.17f, 20.00f);
            lineTo(4.83f, 19.99f); lineTo(4.99f, 19.83f); lineTo(4.91f, 19.17f); lineTo(4.53f, 18.50f);
            lineTo(4.17f, 18.00f); lineTo(3.83f, 17.70f); lineTo(3.17f, 17.30f); close();
        }
    }
    /** Exact download mark: arrow over the wide curved tray, traced from the real Netflix phone frame. */
    val NfDownload: ImageVector = vec("NfDownload") {
        traced {
            moveTo(11.17f, 3.67f); lineTo(11.00f, 3.83f); lineTo(11.00f, 13.83f); lineTo(10.83f, 14.07f);
            lineTo(8.83f, 12.10f); lineTo(8.50f, 12.21f); lineTo(7.44f, 13.17f); lineTo(7.44f, 13.50f);
            lineTo(11.17f, 17.24f); lineTo(11.83f, 17.67f); lineTo(12.17f, 17.67f); lineTo(12.83f, 17.24f);
            lineTo(16.56f, 13.50f); lineTo(16.55f, 13.17f); lineTo(15.50f, 12.22f); lineTo(15.17f, 12.10f);
            lineTo(13.17f, 14.06f); lineTo(13.00f, 13.83f); lineTo(13.00f, 3.83f); lineTo(12.83f, 3.67f);
            close();
            moveTo(6.50f, 19.82f); lineTo(3.17f, 20.03f); lineTo(1.17f, 20.31f); lineTo(0.93f, 20.50f);
            lineTo(1.07f, 22.17f); lineTo(1.17f, 22.26f); lineTo(1.50f, 22.31f); lineTo(3.50f, 22.08f);
            lineTo(6.83f, 21.82f); lineTo(11.83f, 21.67f); lineTo(16.17f, 21.72f); lineTo(18.50f, 21.92f);
            lineTo(20.50f, 22.02f); lineTo(22.50f, 22.31f); lineTo(22.83f, 22.25f); lineTo(22.92f, 22.17f);
            lineTo(23.07f, 20.50f); lineTo(22.83f, 20.32f); lineTo(20.17f, 20.04f); lineTo(17.17f, 19.81f);
            lineTo(15.50f, 19.74f); lineTo(11.83f, 19.67f); close();
        }
    }
    /** Exact notification bell with top stem and bowl clapper, traced from the real Netflix phone frame. */
    val NfBell: ImageVector = vec("NfBell") {
        traced {
            moveTo(11.17f, 2.67f); lineTo(11.00f, 2.83f); lineTo(11.00f, 4.50f); lineTo(10.83f, 4.75f);
            lineTo(9.50f, 5.09f); lineTo(9.17f, 5.29f); lineTo(8.83f, 5.38f); lineTo(7.83f, 6.03f);
            lineTo(6.65f, 7.17f); lineTo(6.15f, 7.83f); lineTo(5.76f, 8.50f); lineTo(5.64f, 8.83f);
            lineTo(5.42f, 9.17f); lineTo(5.07f, 10.50f); lineTo(5.00f, 11.50f); lineTo(4.96f, 15.83f);
            lineTo(4.83f, 15.96f); lineTo(2.13f, 16.17f); lineTo(1.96f, 16.50f); lineTo(2.04f, 17.83f);
            lineTo(2.17f, 18.06f); lineTo(2.50f, 18.12f); lineTo(7.83f, 17.79f); lineTo(11.83f, 17.67f);
            lineTo(16.17f, 17.79f); lineTo(21.50f, 18.12f); lineTo(21.83f, 18.05f); lineTo(21.95f, 17.83f);
            lineTo(22.04f, 16.50f); lineTo(21.87f, 16.17f); lineTo(19.17f, 15.96f); lineTo(19.04f, 15.83f);
            lineTo(19.00f, 11.83f); lineTo(18.92f, 10.50f); lineTo(18.57f, 9.17f); lineTo(17.62f, 7.50f);
            lineTo(16.50f, 6.31f); lineTo(15.17f, 5.38f); lineTo(14.83f, 5.29f); lineTo(14.50f, 5.09f);
            lineTo(13.17f, 4.75f); lineTo(13.00f, 4.50f); lineTo(13.00f, 2.83f); lineTo(12.83f, 2.67f);
            close();
            moveTo(10.83f, 6.77f); lineTo(9.83f, 7.13f); lineTo(9.26f, 7.50f); lineTo(8.50f, 8.12f);
            lineTo(7.68f, 9.17f); lineTo(7.35f, 9.83f); lineTo(7.06f, 10.83f); lineTo(7.01f, 11.50f);
            lineTo(7.00f, 15.50f); lineTo(7.17f, 15.82f); lineTo(12.17f, 15.67f); lineTo(16.83f, 15.82f);
            lineTo(17.00f, 15.50f); lineTo(16.97f, 11.17f); lineTo(16.94f, 10.83f); lineTo(16.65f, 9.83f);
            lineTo(16.33f, 9.17f); lineTo(15.50f, 8.13f); lineTo(14.50f, 7.34f); lineTo(13.83f, 6.99f);
            lineTo(12.83f, 6.71f); lineTo(11.83f, 6.67f); close();
            moveTo(8.83f, 19.70f); lineTo(8.70f, 19.83f); lineTo(8.66f, 20.17f); lineTo(8.71f, 20.50f);
            lineTo(9.06f, 21.17f); lineTo(9.50f, 21.64f); lineTo(9.83f, 21.93f); lineTo(10.50f, 22.32f);
            lineTo(11.17f, 22.58f); lineTo(11.83f, 22.66f); lineTo(12.83f, 22.56f); lineTo(13.50f, 22.31f);
            lineTo(14.17f, 21.90f); lineTo(14.93f, 21.17f); lineTo(15.28f, 20.50f); lineTo(15.34f, 20.17f);
            lineTo(15.30f, 19.83f); lineTo(15.17f, 19.70f); lineTo(14.83f, 19.67f); close();
        }
    }
    /** Bottom-bar Home mark: rounded house + dash, traced from the real Netflix phone frame. */
    val NavHome: ImageVector = vec("NavHome") {
        traced {
            moveTo(10.83f, 2.06f); lineTo(9.83f, 2.38f); lineTo(9.17f, 2.71f); lineTo(8.50f, 3.22f);
            lineTo(8.17f, 3.40f); lineTo(7.50f, 3.94f); lineTo(5.83f, 5.05f); lineTo(5.17f, 5.59f);
            lineTo(4.83f, 5.77f); lineTo(2.91f, 7.17f); lineTo(2.50f, 7.53f); lineTo(1.69f, 8.50f);
            lineTo(1.36f, 9.17f); lineTo(1.13f, 9.83f); lineTo(1.00f, 10.83f); lineTo(1.01f, 17.50f);
            lineTo(1.07f, 18.17f); lineTo(1.37f, 19.17f); lineTo(1.60f, 19.50f); lineTo(1.72f, 19.83f);
            lineTo(2.83f, 20.97f); lineTo(3.83f, 21.56f); lineTo(4.83f, 21.94f); lineTo(5.83f, 22.00f);
            lineTo(18.17f, 22.00f); lineTo(19.17f, 21.94f); lineTo(19.50f, 21.77f); lineTo(20.17f, 21.56f);
            lineTo(21.17f, 20.96f); lineTo(21.67f, 20.50f); lineTo(22.26f, 19.83f); lineTo(22.39f, 19.50f);
            lineTo(22.62f, 19.17f); lineTo(22.93f, 18.17f); lineTo(23.00f, 17.17f); lineTo(22.99f, 10.83f);
            lineTo(22.93f, 10.17f); lineTo(22.63f, 9.17f); lineTo(22.30f, 8.50f); lineTo(21.50f, 7.55f);
            lineTo(21.09f, 7.17f); lineTo(14.83f, 2.71f); lineTo(14.17f, 2.38f); lineTo(13.17f, 2.06f);
            lineTo(11.83f, 1.96f); close();
            moveTo(11.17f, 4.03f); lineTo(10.17f, 4.49f); lineTo(9.17f, 5.23f); lineTo(8.83f, 5.41f);
            lineTo(8.17f, 5.95f); lineTo(7.50f, 6.36f); lineTo(5.83f, 7.60f); lineTo(4.17f, 8.74f);
            lineTo(3.45f, 9.50f); lineTo(3.13f, 10.17f); lineTo(3.04f, 10.50f); lineTo(3.00f, 11.17f);
            lineTo(3.01f, 17.50f); lineTo(3.05f, 17.83f); lineTo(3.32f, 18.50f); lineTo(3.82f, 19.17f);
            lineTo(4.26f, 19.50f); lineTo(5.17f, 19.93f); lineTo(5.50f, 19.98f); lineTo(18.17f, 20.00f);
            lineTo(18.83f, 19.93f); lineTo(19.50f, 19.65f); lineTo(20.17f, 19.17f); lineTo(20.50f, 18.76f);
            lineTo(20.83f, 18.16f); lineTo(20.98f, 17.50f); lineTo(20.98f, 10.83f); lineTo(20.86f, 10.17f);
            lineTo(20.54f, 9.50f); lineTo(19.83f, 8.75f); lineTo(13.83f, 4.50f); lineTo(12.83f, 4.03f);
            lineTo(12.50f, 3.96f); lineTo(11.83f, 3.95f); close();
            moveTo(8.83f, 15.02f); lineTo(8.51f, 15.17f); lineTo(8.17f, 15.53f); lineTo(8.02f, 15.83f);
            lineTo(8.02f, 16.17f); lineTo(8.14f, 16.50f); lineTo(8.52f, 16.83f); lineTo(8.83f, 16.99f);
            lineTo(15.17f, 16.98f); lineTo(15.48f, 16.83f); lineTo(15.83f, 16.52f); lineTo(15.98f, 16.17f);
            lineTo(15.98f, 15.83f); lineTo(15.83f, 15.54f); lineTo(15.48f, 15.17f); lineTo(15.17f, 15.02f);
            close();
        }
    }
    /** Bottom-bar Clips mark: stacked cards with play triangle, traced from the real Netflix phone frame. */
    val NavClips: ImageVector = vec("NavClips") {
        traced {
            moveTo(6.17f, 0.07f); lineTo(5.17f, 0.46f); lineTo(4.20f, 1.17f); lineTo(3.64f, 1.83f);
            lineTo(3.44f, 2.17f); lineTo(3.07f, 3.17f); lineTo(3.00f, 4.17f); lineTo(3.00f, 15.83f);
            lineTo(3.08f, 16.83f); lineTo(3.44f, 17.83f); lineTo(3.83f, 18.42f); lineTo(4.17f, 18.80f);
            lineTo(4.83f, 19.34f); lineTo(5.17f, 19.54f); lineTo(6.17f, 19.93f); lineTo(6.83f, 19.99f);
            lineTo(7.01f, 20.17f); lineTo(7.08f, 20.83f); lineTo(7.44f, 21.83f); lineTo(7.83f, 22.42f);
            lineTo(8.20f, 22.83f); lineTo(8.83f, 23.34f); lineTo(9.17f, 23.54f); lineTo(10.17f, 23.93f);
            lineTo(11.17f, 24.00f); lineTo(17.17f, 23.99f); lineTo(17.83f, 23.92f); lineTo(18.83f, 23.53f);
            lineTo(19.17f, 23.34f); lineTo(19.79f, 22.83f); lineTo(20.35f, 22.17f); lineTo(20.68f, 21.50f);
            lineTo(20.92f, 20.83f); lineTo(20.97f, 20.50f); lineTo(21.00f, 8.17f); lineTo(20.91f, 7.17f);
            lineTo(20.54f, 6.17f); lineTo(20.35f, 5.83f); lineTo(19.83f, 5.21f); lineTo(19.17f, 4.66f);
            lineTo(18.83f, 4.47f); lineTo(17.83f, 4.08f); lineTo(17.17f, 4.01f); lineTo(16.99f, 3.83f);
            lineTo(16.91f, 3.17f); lineTo(16.54f, 2.17f); lineTo(16.35f, 1.83f); lineTo(15.79f, 1.17f);
            lineTo(15.17f, 0.66f); lineTo(14.83f, 0.47f); lineTo(13.83f, 0.08f); lineTo(13.17f, 0.01f);
            lineTo(7.17f, 0.00f); close();
            moveTo(6.50f, 2.03f); lineTo(5.83f, 2.37f); lineTo(5.38f, 2.83f); lineTo(5.04f, 3.50f);
            lineTo(5.00f, 3.83f); lineTo(5.04f, 16.50f); lineTo(5.38f, 17.17f); lineTo(5.68f, 17.50f);
            lineTo(6.50f, 17.97f); lineTo(13.50f, 17.97f); lineTo(14.17f, 17.63f); lineTo(14.62f, 17.17f);
            lineTo(14.96f, 16.50f); lineTo(14.99f, 16.17f); lineTo(15.00f, 4.17f); lineTo(14.95f, 3.50f);
            lineTo(14.62f, 2.83f); lineTo(14.31f, 2.50f); lineTo(13.50f, 2.03f); close();
            moveTo(17.17f, 6.00f); lineTo(17.00f, 6.17f); lineTo(16.99f, 16.17f); lineTo(16.92f, 16.83f);
            lineTo(16.55f, 17.83f); lineTo(16.17f, 18.41f); lineTo(15.40f, 19.17f); lineTo(14.83f, 19.53f);
            lineTo(13.83f, 19.92f); lineTo(12.83f, 20.00f); lineTo(9.17f, 20.01f); lineTo(9.01f, 20.17f);
            lineTo(9.04f, 20.50f); lineTo(9.38f, 21.17f); lineTo(9.83f, 21.63f); lineTo(10.50f, 21.97f);
            lineTo(17.50f, 21.97f); lineTo(18.31f, 21.50f); lineTo(18.62f, 21.17f); lineTo(18.96f, 20.50f);
            lineTo(19.00f, 19.83f); lineTo(18.99f, 7.83f); lineTo(18.95f, 7.50f); lineTo(18.62f, 6.83f);
            lineTo(18.31f, 6.50f); lineTo(17.50f, 6.03f); close();
            moveTo(7.83f, 7.36f); lineTo(7.68f, 7.50f); lineTo(7.50f, 8.17f); lineTo(7.50f, 11.83f);
            lineTo(7.68f, 12.50f); lineTo(7.83f, 12.64f); lineTo(8.17f, 12.72f); lineTo(8.50f, 12.69f);
            lineTo(8.83f, 12.57f); lineTo(12.50f, 10.65f); lineTo(12.66f, 10.50f); lineTo(12.84f, 10.17f);
            lineTo(12.84f, 9.83f); lineTo(12.66f, 9.50f); lineTo(12.50f, 9.35f); lineTo(8.83f, 7.43f);
            lineTo(8.50f, 7.31f); lineTo(8.17f, 7.28f); close();
        }
    }
    /** Bottom-bar Search mark, traced from the real Netflix phone frame. */
    val NavSearch: ImageVector = vec("NavSearch") {
        traced {
            moveTo(8.83f, 1.74f); lineTo(7.50f, 2.15f); lineTo(6.17f, 2.82f); lineTo(5.83f, 3.01f);
            lineTo(4.50f, 4.08f); lineTo(3.78f, 4.83f); lineTo(3.04f, 5.83f); lineTo(2.44f, 6.83f);
            lineTo(2.02f, 7.83f); lineTo(1.72f, 8.83f); lineTo(1.52f, 10.50f); lineTo(1.52f, 11.50f);
            lineTo(1.67f, 12.83f); lineTo(2.02f, 14.17f); lineTo(2.43f, 15.17f); lineTo(3.02f, 16.17f);
            lineTo(3.77f, 17.17f); lineTo(4.83f, 18.22f); lineTo(5.83f, 18.96f); lineTo(7.83f, 19.95f);
            lineTo(8.50f, 20.08f); lineTo(9.17f, 20.32f); lineTo(10.17f, 20.48f); lineTo(10.83f, 20.50f);
            lineTo(12.83f, 20.35f); lineTo(14.17f, 19.99f); lineTo(15.17f, 19.56f); lineTo(15.83f, 19.21f);
            lineTo(16.83f, 18.51f); lineTo(17.17f, 18.63f); lineTo(20.83f, 22.20f); lineTo(21.50f, 22.50f);
            lineTo(22.17f, 22.29f); lineTo(22.29f, 22.17f); lineTo(22.50f, 21.50f); lineTo(22.21f, 20.83f);
            lineTo(18.57f, 17.17f); lineTo(18.50f, 16.83f); lineTo(19.34f, 15.50f); lineTo(19.95f, 14.17f);
            lineTo(20.32f, 12.83f); lineTo(20.47f, 11.17f); lineTo(20.45f, 10.50f); lineTo(20.25f, 8.83f);
            lineTo(19.96f, 7.83f); lineTo(19.53f, 6.83f); lineTo(18.95f, 5.83f); lineTo(17.89f, 4.50f);
            lineTo(17.17f, 3.82f); lineTo(16.17f, 3.05f); lineTo(15.17f, 2.43f); lineTo(14.17f, 2.03f);
            lineTo(13.17f, 1.71f); lineTo(11.17f, 1.53f); close();
            moveTo(8.83f, 3.83f); lineTo(8.17f, 4.04f); lineTo(6.83f, 4.72f); lineTo(5.89f, 5.50f);
            lineTo(4.73f, 6.83f); lineTo(4.02f, 8.17f); lineTo(3.68f, 9.17f); lineTo(3.50f, 10.83f);
            lineTo(3.70f, 12.83f); lineTo(4.04f, 13.83f); lineTo(4.72f, 15.17f); lineTo(5.50f, 16.09f);
            lineTo(5.90f, 16.50f); lineTo(6.83f, 17.28f); lineTo(7.83f, 17.88f); lineTo(9.17f, 18.31f);
            lineTo(10.17f, 18.49f); lineTo(11.83f, 18.48f); lineTo(12.83f, 18.31f); lineTo(13.50f, 18.06f);
            lineTo(13.83f, 18.00f); lineTo(15.17f, 17.27f); lineTo(16.17f, 16.43f); lineTo(17.24f, 15.17f);
            lineTo(17.94f, 13.83f); lineTo(18.28f, 12.83f); lineTo(18.48f, 11.17f); lineTo(18.29f, 9.17f);
            lineTo(17.97f, 8.17f); lineTo(17.26f, 6.83f); lineTo(16.09f, 5.50f); lineTo(15.17f, 4.74f);
            lineTo(13.83f, 4.05f); lineTo(12.83f, 3.72f); lineTo(11.50f, 3.50f); lineTo(10.17f, 3.53f);
            close();
        }
    }
    /** White eyes + crooked smile of the Netflix profile avatar, traced in the 24dp avatar box. */
    val NavAvatarFace: ImageVector = vec("NavAvatarFace") {
        traced {
            moveTo(4.17f, 6.67f); lineTo(3.37f, 7.50f); lineTo(3.33f, 8.17f); lineTo(3.46f, 8.50f);
            lineTo(3.67f, 8.83f); lineTo(4.17f, 9.29f); lineTo(4.50f, 9.34f); lineTo(5.17f, 9.34f);
            lineTo(5.92f, 8.83f); lineTo(6.18f, 7.83f); lineTo(6.01f, 7.50f); lineTo(5.99f, 7.17f);
            lineTo(5.50f, 6.70f); lineTo(4.83f, 6.61f); close();
            moveTo(18.50f, 6.75f); lineTo(18.04f, 7.17f); lineTo(17.97f, 7.83f); lineTo(17.99f, 8.50f);
            lineTo(18.19f, 8.83f); lineTo(18.83f, 9.34f); lineTo(19.83f, 9.31f); lineTo(20.62f, 8.50f);
            lineTo(20.66f, 7.50f); lineTo(20.17f, 6.95f); lineTo(19.83f, 6.67f); lineTo(19.17f, 6.61f);
            close();
            moveTo(19.83f, 12.73f); lineTo(19.50f, 13.00f); lineTo(18.83f, 13.33f); lineTo(18.50f, 13.36f);
            lineTo(18.17f, 13.67f); lineTo(17.50f, 13.69f); lineTo(16.83f, 13.99f); lineTo(13.83f, 14.00f);
            lineTo(13.50f, 13.94f); lineTo(12.83f, 13.68f); lineTo(12.17f, 13.67f); lineTo(11.83f, 13.37f);
            lineTo(11.17f, 13.30f); lineTo(10.83f, 13.00f); lineTo(10.17f, 13.00f); lineTo(10.00f, 13.17f);
            lineTo(9.96f, 13.50f); lineTo(10.04f, 13.83f); lineTo(10.17f, 13.96f); lineTo(10.50f, 14.01f);
            lineTo(10.83f, 14.26f); lineTo(11.50f, 14.41f); lineTo(11.83f, 14.64f); lineTo(12.50f, 14.67f);
            lineTo(12.83f, 14.88f); lineTo(13.17f, 14.99f); lineTo(17.17f, 14.99f); lineTo(17.50f, 14.93f);
            lineTo(17.83f, 14.68f); lineTo(18.50f, 14.63f); lineTo(18.83f, 14.38f); lineTo(19.17f, 14.33f);
            lineTo(19.50f, 14.08f); lineTo(19.83f, 14.00f); lineTo(20.17f, 13.73f); lineTo(20.50f, 13.64f);
            lineTo(20.64f, 13.50f); lineTo(20.66f, 13.17f); lineTo(20.50f, 12.86f); lineTo(20.17f, 12.67f);
            close();
        }
    }
    /** Categories chip dropdown caret: solid 11.3 x 5.7 dp triangle. */
    val ChipCaret: ImageVector = ImageVector.Builder("ChipCaret", 11.3.dp, 5.7.dp, 11.3f, 5.7f).apply {
        solid { moveTo(0f, 0f); lineTo(11.3f, 0f); lineTo(5.65f, 5.7f); close() }
    }.build()

    // Filled only where state is the signal.
    val Play: ImageVector = vec("Play") { solid { moveTo(7f, 4.5f); lineTo(20f, 12f); lineTo(7f, 19.5f); close() } }
    val Pause: ImageVector = vec("Pause") {
        solid {
            moveTo(6f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6f, 19f); close()
            moveTo(14f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(14f, 19f); close()
        }
    }
    val Episodes: ImageVector = Icons.Filled.VideoLibrary
    val Replay10: ImageVector = Icons.Filled.Replay10
    val Forward10: ImageVector = Icons.Filled.Forward10
    val Speed: ImageVector = Icons.Filled.Speed
    val HighQuality: ImageVector = Icons.Filled.HighQuality
}

/** Even-odd filled path for traces pulled off the real Netflix app frame. */
private fun ImageVector.Builder.traced(p: PathBuilder.() -> Unit) {
    path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.EvenOdd,
        pathBuilder = p,
    )
}

private fun vec(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

/** Outlined stroke path: round caps and joins, tint supplies the colour. */
private fun ImageVector.Builder.line(w: Float = 1.9f, p: PathBuilder.() -> Unit) {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = w,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = p,
    )
}

/** Outlined stroke path with flat ends (the real back arrow's shaft is cut square). */
private fun ImageVector.Builder.lineButt(w: Float = 1.9f, p: PathBuilder.() -> Unit) {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = w,
        strokeLineCap = StrokeCap.Butt,
        strokeLineJoin = StrokeJoin.Miter,
        pathBuilder = p,
    )
}

/** Solid filled path. */
private fun ImageVector.Builder.solid(p: PathBuilder.() -> Unit) {
    path(fill = SolidColor(Color.Black), pathBuilder = p)
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    val k = 0.5523f * r
    moveTo(cx, cy - r)
    curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
    curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
    curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
    curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
    close()
}

private fun ImageVector.Builder.thumb() {
    line(1.8f) {
        moveTo(8f, 10f); lineTo(11.5f, 3f); quadTo(13f, 2.4f, 13.5f, 4.5f); lineTo(13f, 9f); lineTo(18.5f, 9f)
        quadTo(20.8f, 9f, 20.4f, 11.2f); lineTo(19f, 19.5f); quadTo(18.6f, 21f, 17f, 21f); lineTo(8f, 21f); close()
    }
    line(1.8f) { moveTo(3f, 10f); lineTo(8f, 10f); lineTo(8f, 21f); lineTo(3f, 21f); close() }
}

private fun ImageVector.Builder.lock(open: Boolean) {
    line { moveTo(5f, 11f); lineTo(19f, 11f); lineTo(19f, 21f); lineTo(5f, 21f); close() }
    line {
        moveTo(8f, 11f); lineTo(8f, 7.5f)
        curveTo(8f, 5.2f, 9.8f, 3.5f, 12f, 3.5f)
        curveTo(14.2f, 3.5f, 16f, 5.2f, 16f, 7.5f)
        if (!open) lineTo(16f, 11f)
    }
    solid { circle(12f, 15.5f, 1.4f) }
}

private fun ImageVector.Builder.gear() {
    line { circle(12f, 12f, 6.8f) }
    line { circle(12f, 12f, 2.6f) }
    line(2.8f) {
        for (i in 0 until 8) {
            val a = (i * PI / 4).toFloat()
            moveTo(12f + 8.2f * cos(a), 12f + 8.2f * sin(a))
            lineTo(12f + 10.4f * cos(a), 12f + 10.4f * sin(a))
        }
    }
}
