package com.netflix.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Netflix control icon set traced pixel-for-pixel from the real app frames
 * captured off the phone (detail page 1080x2340 @3x and landscape player
 * 2340x1080 @3x). Each vector keeps the original ink bounds inside a 24-unit
 * viewport; the comment on each icon names the dp box to render it at so the
 * ink lands at the measured dp size.
 */
object NfIcons {
    /** Detail Play/Resume triangle — 15x16 dp ink, render at 20 dp. */
    val NfPlaySmall: ImageVector = nfVec("NfPlaySmall") {
        nfTraced {
            moveTo(3.20f, 2.50f); lineTo(3.10f, 2.60f); lineTo(3.02f, 3.00f); lineTo(3.02f, 21.00f);
            lineTo(3.10f, 21.40f); lineTo(3.20f, 21.50f); lineTo(3.60f, 21.22f); lineTo(4.00f, 21.07f);
            lineTo(8.00f, 18.92f); lineTo(9.20f, 18.34f); lineTo(9.60f, 18.07f); lineTo(10.80f, 17.52f);
            lineTo(11.20f, 17.24f); lineTo(11.60f, 17.10f); lineTo(12.00f, 16.82f); lineTo(12.40f, 16.67f);
            lineTo(16.40f, 14.52f); lineTo(17.60f, 13.94f); lineTo(18.00f, 13.67f); lineTo(18.40f, 13.53f);
            lineTo(18.80f, 13.26f); lineTo(19.20f, 13.12f); lineTo(19.60f, 12.84f); lineTo(20.00f, 12.70f);
            lineTo(20.40f, 12.43f); lineTo(20.91f, 12.20f); lineTo(20.89f, 11.80f); lineTo(20.80f, 11.73f);
            lineTo(20.40f, 11.58f); lineTo(20.00f, 11.30f); lineTo(19.60f, 11.16f); lineTo(19.20f, 10.88f);
            lineTo(18.80f, 10.74f); lineTo(18.40f, 10.47f); lineTo(18.00f, 10.33f); lineTo(17.60f, 10.06f);
            lineTo(16.40f, 9.48f); lineTo(14.00f, 8.17f); lineTo(12.00f, 7.18f); lineTo(11.60f, 6.90f);
            lineTo(11.20f, 6.76f); lineTo(10.80f, 6.48f); lineTo(9.60f, 5.93f); lineTo(9.20f, 5.66f);
            lineTo(4.40f, 3.19f); lineTo(4.00f, 2.91f); lineTo(3.60f, 2.77f); close();
        }
    }
    /** Detail download mark: arrow down onto a flat line — 16x20 dp ink, render at 24 dp. */
    val NfDownloadLine: ImageVector = nfVec("NfDownloadLine") {
        nfTraced {
            moveTo(11.17f, 2.00f); lineTo(11.00f, 2.17f); lineTo(11.00f, 14.50f); lineTo(10.83f, 14.85f);
            lineTo(8.50f, 13.07f); lineTo(7.83f, 12.66f); lineTo(7.07f, 13.50f); lineTo(6.68f, 14.17f);
            lineTo(7.17f, 14.62f); lineTo(7.83f, 15.06f); lineTo(11.50f, 17.90f); lineTo(11.83f, 18.10f);
            lineTo(12.17f, 18.09f); lineTo(12.50f, 17.90f); lineTo(16.17f, 15.06f); lineTo(16.83f, 14.62f);
            lineTo(17.32f, 14.17f); lineTo(16.93f, 13.50f); lineTo(16.17f, 12.66f); lineTo(15.50f, 13.08f);
            lineTo(13.50f, 14.63f); lineTo(13.14f, 14.83f); lineTo(13.00f, 14.50f); lineTo(13.00f, 2.17f);
            lineTo(12.83f, 2.00f); close();
            moveTo(4.17f, 20.00f); lineTo(4.00f, 20.17f); lineTo(4.00f, 21.83f); lineTo(4.17f, 22.00f);
            lineTo(19.83f, 22.00f); lineTo(20.00f, 21.83f); lineTo(20.00f, 20.17f); lineTo(19.83f, 20.00f);
            close();
        }
    }
    /** Detail My List plus (idle) — 18x18 dp ink, render at 24 dp. */
    /**
     * Series "Download Season N" action-row mark: short arrow onto TWO flat
     * bars. Measured off the phone action row: 16x23.3 dp ink in the 24 dp box
     * (arrow 12.7 dp wide, 14 dp tall; bars 16 dp wide, 2.33 dp thick with a
     * 2.33 dp gap).
     */
    val NfDownloadSeason: ImageVector = nfVec("NfDownloadSeason") {
        nfTraced {
            moveTo(10.97f, 0.33f); lineTo(10.76f, 0.48f); lineTo(10.76f, 11.20f); lineTo(10.55f, 11.51f);
            lineTo(7.67f, 9.96f); lineTo(6.85f, 9.60f); lineTo(5.91f, 10.33f); lineTo(5.42f, 10.92f);
            lineTo(6.03f, 11.31f); lineTo(6.85f, 11.69f); lineTo(11.38f, 14.16f); lineTo(11.79f, 14.33f);
            lineTo(12.21f, 14.32f); lineTo(12.62f, 14.16f); lineTo(17.15f, 11.69f); lineTo(17.97f, 11.31f);
            lineTo(18.58f, 10.92f); lineTo(18.09f, 10.33f); lineTo(17.15f, 9.60f); lineTo(16.33f, 9.97f);
            lineTo(13.85f, 11.32f); lineTo(13.41f, 11.49f); lineTo(13.24f, 11.20f); lineTo(13.24f, 0.48f);
            lineTo(13.03f, 0.33f); close();
            moveTo(4.00f, 16.67f); lineTo(20.00f, 16.67f); lineTo(20.00f, 19.00f); lineTo(4.00f, 19.00f); close();
            moveTo(4.00f, 21.33f); lineTo(20.00f, 21.33f); lineTo(20.00f, 23.67f); lineTo(4.00f, 23.67f); close();
        }
    }
    val NfActionPlus: ImageVector = nfVec("NfActionPlus") {
        nfTraced {
            moveTo(11.17f, 3.00f); lineTo(11.00f, 3.17f); lineTo(11.00f, 10.83f); lineTo(10.83f, 11.00f);
            lineTo(3.17f, 11.00f); lineTo(3.00f, 11.17f); lineTo(3.01f, 12.83f); lineTo(3.17f, 12.99f);
            lineTo(10.83f, 12.99f); lineTo(11.01f, 13.17f); lineTo(11.02f, 20.83f); lineTo(11.17f, 20.98f);
            lineTo(12.83f, 20.98f); lineTo(12.98f, 20.83f); lineTo(12.99f, 13.17f); lineTo(13.17f, 12.99f);
            lineTo(20.83f, 12.99f); lineTo(20.99f, 12.83f); lineTo(21.00f, 11.17f); lineTo(20.83f, 11.00f);
            lineTo(13.17f, 11.00f); lineTo(13.00f, 10.83f); lineTo(13.00f, 3.17f); lineTo(12.83f, 3.00f);
            close();
        }
    }
    /** Detail Rate thumb-up outline — 18.3x20 dp ink, render at 24 dp. */
    val NfActionRate: ImageVector = nfVec("NfActionRate") {
        nfTraced {
            moveTo(9.67f, 2.13f); lineTo(9.20f, 2.50f); lineTo(8.87f, 3.17f); lineTo(8.80f, 7.83f);
            lineTo(8.54f, 8.17f); lineTo(7.13f, 10.50f); lineTo(6.67f, 11.04f); lineTo(6.33f, 11.27f);
            lineTo(4.67f, 11.71f); lineTo(3.67f, 12.12f); lineTo(3.31f, 12.50f); lineTo(2.91f, 13.17f);
            lineTo(2.85f, 13.83f); lineTo(2.85f, 18.17f); lineTo(2.92f, 19.17f); lineTo(3.28f, 19.83f);
            lineTo(4.00f, 20.34f); lineTo(4.33f, 20.44f); lineTo(6.00f, 20.57f); lineTo(7.00f, 20.73f);
            lineTo(9.67f, 21.61f); lineTo(11.33f, 21.89f); lineTo(12.33f, 21.97f); lineTo(17.00f, 21.96f);
            lineTo(18.00f, 21.55f); lineTo(18.33f, 21.32f); lineTo(18.67f, 21.05f); lineTo(19.15f, 20.50f);
            lineTo(19.39f, 20.17f); lineTo(19.88f, 18.83f); lineTo(20.39f, 18.17f); lineTo(20.76f, 17.17f);
            lineTo(20.86f, 16.17f); lineTo(21.06f, 15.83f); lineTo(21.16f, 15.50f); lineTo(21.29f, 14.50f);
            lineTo(21.17f, 13.50f); lineTo(21.08f, 13.17f); lineTo(20.87f, 12.83f); lineTo(20.76f, 11.83f);
            lineTo(20.51f, 11.17f); lineTo(20.37f, 10.83f); lineTo(20.00f, 10.30f); lineTo(19.57f, 9.83f);
            lineTo(19.00f, 9.40f); lineTo(18.00f, 9.06f); lineTo(16.00f, 9.00f); lineTo(15.80f, 8.83f);
            lineTo(15.80f, 7.17f); lineTo(15.40f, 4.83f); lineTo(15.14f, 4.17f); lineTo(14.76f, 3.50f);
            lineTo(14.00f, 2.73f); lineTo(13.33f, 2.35f); lineTo(12.67f, 2.11f); lineTo(12.33f, 2.06f);
            lineTo(10.33f, 2.00f); close();
            moveTo(11.00f, 4.00f); lineTo(10.83f, 4.17f); lineTo(10.80f, 8.17f); lineTo(10.48f, 8.83f);
            lineTo(9.06f, 11.17f); lineTo(8.40f, 12.17f); lineTo(8.00f, 12.60f); lineTo(7.66f, 12.83f);
            lineTo(6.67f, 13.24f); lineTo(5.00f, 13.67f); lineTo(4.84f, 13.83f); lineTo(4.81f, 18.17f);
            lineTo(5.00f, 18.54f); lineTo(5.67f, 18.55f); lineTo(7.00f, 18.77f); lineTo(8.33f, 19.07f);
            lineTo(9.67f, 19.56f); lineTo(11.33f, 19.93f); lineTo(12.33f, 20.02f); lineTo(16.33f, 20.02f);
            lineTo(17.00f, 19.90f); lineTo(17.49f, 19.50f); lineTo(17.69f, 19.17f); lineTo(17.82f, 18.83f);
            lineTo(17.85f, 18.17f); lineTo(18.00f, 17.91f); lineTo(18.47f, 17.50f); lineTo(18.82f, 16.83f);
            lineTo(18.80f, 15.83f); lineTo(18.93f, 15.50f); lineTo(19.18f, 15.17f); lineTo(19.33f, 14.50f);
            lineTo(19.17f, 13.83f); lineTo(18.92f, 13.50f); lineTo(18.79f, 13.17f); lineTo(18.84f, 12.50f);
            lineTo(18.80f, 12.17f); lineTo(18.47f, 11.50f); lineTo(18.00f, 11.12f); lineTo(17.67f, 11.02f);
            lineTo(13.67f, 10.99f); lineTo(13.30f, 10.83f); lineTo(13.43f, 10.50f); lineTo(13.74f, 9.17f);
            lineTo(13.83f, 8.17f); lineTo(13.76f, 6.83f); lineTo(13.39f, 5.17f); lineTo(13.00f, 4.57f);
            lineTo(12.33f, 4.08f); lineTo(11.67f, 4.00f); close();
        }
    }
    /** Detail Share mark — 18x20 dp ink, render at 24 dp. */
    val NfActionShare: ImageVector = nfVec("NfActionShare") {
        nfTraced {
            moveTo(17.17f, 2.13f); lineTo(16.50f, 2.38f); lineTo(15.83f, 2.97f); lineTo(15.37f, 3.50f);
            lineTo(15.09f, 4.17f); lineTo(15.02f, 4.50f); lineTo(15.03f, 5.50f); lineTo(14.81f, 5.83f);
            lineTo(10.50f, 8.37f); lineTo(10.17f, 8.62f); lineTo(9.83f, 8.75f); lineTo(8.50f, 9.59f);
            lineTo(8.17f, 9.74f); lineTo(7.83f, 9.68f); lineTo(7.50f, 9.44f); lineTo(6.82f, 9.17f);
            lineTo(6.17f, 9.02f); lineTo(5.50f, 9.05f); lineTo(4.50f, 9.38f); lineTo(3.98f, 9.83f);
            lineTo(3.38f, 10.50f); lineTo(3.10f, 11.17f); lineTo(3.03f, 11.50f); lineTo(3.02f, 12.17f);
            lineTo(3.13f, 12.83f); lineTo(3.40f, 13.50f); lineTo(3.99f, 14.17f); lineTo(4.50f, 14.61f);
            lineTo(5.50f, 14.94f); lineTo(6.17f, 14.97f); lineTo(6.78f, 14.83f); lineTo(7.50f, 14.55f);
            lineTo(7.83f, 14.31f); lineTo(8.17f, 14.25f); lineTo(8.50f, 14.39f); lineTo(12.17f, 16.59f);
            lineTo(12.50f, 16.72f); lineTo(14.50f, 17.95f); lineTo(14.83f, 18.09f); lineTo(15.14f, 18.50f);
            lineTo(15.09f, 18.83f); lineTo(15.15f, 19.50f); lineTo(15.35f, 20.17f); lineTo(15.72f, 20.83f);
            lineTo(16.17f, 21.26f); lineTo(16.83f, 21.63f); lineTo(17.83f, 21.89f); lineTo(18.17f, 21.88f);
            lineTo(19.17f, 21.62f); lineTo(19.83f, 21.24f); lineTo(20.26f, 20.83f); lineTo(20.65f, 20.17f);
            lineTo(20.84f, 19.50f); lineTo(20.89f, 18.83f); lineTo(20.64f, 17.83f); lineTo(20.17f, 17.06f);
            lineTo(19.83f, 16.75f); lineTo(19.17f, 16.37f); lineTo(18.17f, 16.10f); lineTo(17.83f, 16.10f);
            lineTo(16.83f, 16.37f); lineTo(16.17f, 16.73f); lineTo(15.83f, 16.72f); lineTo(14.50f, 15.99f);
            lineTo(14.17f, 15.73f); lineTo(13.83f, 15.60f); lineTo(12.50f, 14.76f); lineTo(12.17f, 14.62f);
            lineTo(10.83f, 13.79f); lineTo(10.50f, 13.64f); lineTo(10.17f, 13.39f); lineTo(9.83f, 13.25f);
            lineTo(9.18f, 12.83f); lineTo(8.95f, 12.50f); lineTo(8.95f, 11.50f); lineTo(9.17f, 11.17f);
            lineTo(13.50f, 8.63f); lineTo(13.83f, 8.38f); lineTo(14.17f, 8.25f); lineTo(15.50f, 7.41f);
            lineTo(15.83f, 7.27f); lineTo(16.17f, 7.33f); lineTo(16.50f, 7.57f); lineTo(17.50f, 7.95f);
            lineTo(18.50f, 7.95f); lineTo(19.50f, 7.60f); lineTo(20.01f, 7.17f); lineTo(20.61f, 6.50f);
            lineTo(20.88f, 5.83f); lineTo(20.99f, 5.17f); lineTo(20.96f, 4.50f); lineTo(20.60f, 3.50f);
            lineTo(20.17f, 2.99f); lineTo(19.50f, 2.38f); lineTo(18.50f, 2.04f); lineTo(17.83f, 2.01f);
            close();
        }
    }
    /** Rating / player top 'Not for me' thumb down — render at 24 dp. */
    val NfThumbDown: ImageVector = nfVec("NfThumbDown") {
        nfTraced {
            moveTo(7.00f, 2.07f); lineTo(6.00f, 2.42f); lineTo(5.40f, 2.83f); lineTo(5.00f, 3.21f);
            lineTo(4.56f, 3.83f); lineTo(4.09f, 5.17f); lineTo(3.58f, 5.83f); lineTo(3.33f, 6.51f);
            lineTo(3.22f, 6.83f); lineTo(3.11f, 7.83f); lineTo(2.89f, 8.17f); lineTo(2.81f, 8.50f);
            lineTo(2.68f, 9.50f); lineTo(2.90f, 10.83f); lineTo(3.11f, 11.17f); lineTo(3.29f, 12.50f);
            lineTo(3.55f, 13.17f); lineTo(4.00f, 13.76f); lineTo(4.40f, 14.17f); lineTo(5.00f, 14.61f);
            lineTo(6.00f, 14.96f); lineTo(8.00f, 15.00f); lineTo(8.20f, 15.17f); lineTo(8.17f, 16.17f);
            lineTo(8.23f, 17.17f); lineTo(8.59f, 19.17f); lineTo(8.83f, 19.83f); lineTo(9.23f, 20.50f);
            lineTo(10.00f, 21.28f); lineTo(10.67f, 21.66f); lineTo(11.33f, 21.93f); lineTo(11.67f, 21.99f);
            lineTo(14.00f, 21.99f); lineTo(14.33f, 21.87f); lineTo(14.80f, 21.50f); lineTo(15.14f, 20.83f);
            lineTo(15.20f, 16.17f); lineTo(16.08f, 14.83f); lineTo(16.23f, 14.50f); lineTo(16.87f, 13.50f);
            lineTo(17.33f, 12.97f); lineTo(17.67f, 12.74f); lineTo(19.33f, 12.30f); lineTo(20.00f, 12.00f);
            lineTo(20.67f, 11.49f); lineTo(21.10f, 10.83f); lineTo(21.17f, 10.17f); lineTo(21.17f, 5.50f);
            lineTo(21.06f, 4.83f); lineTo(20.63f, 4.17f); lineTo(20.25f, 3.83f); lineTo(19.67f, 3.55f);
            lineTo(17.33f, 3.31f); lineTo(16.00f, 2.94f); lineTo(15.67f, 2.78f); lineTo(14.33f, 2.36f);
            lineTo(13.67f, 2.27f); lineTo(13.00f, 2.08f); lineTo(12.33f, 2.00f); lineTo(7.67f, 2.00f); close();
            moveTo(7.00f, 4.12f); lineTo(6.67f, 4.36f); lineTo(6.32f, 4.83f); lineTo(6.18f, 5.17f);
            lineTo(6.17f, 5.83f); lineTo(6.00f, 6.12f); lineTo(5.55f, 6.50f); lineTo(5.31f, 6.83f);
            lineTo(5.19f, 7.17f); lineTo(5.22f, 8.17f); lineTo(5.09f, 8.50f); lineTo(4.84f, 8.83f);
            lineTo(4.69f, 9.50f); lineTo(4.84f, 10.17f); lineTo(5.09f, 10.50f); lineTo(5.22f, 10.83f);
            lineTo(5.20f, 11.83f); lineTo(5.33f, 12.14f); lineTo(5.67f, 12.60f); lineTo(6.33f, 12.96f);
            lineTo(10.33f, 13.00f); lineTo(10.71f, 13.17f); lineTo(10.57f, 13.50f); lineTo(10.26f, 14.83f);
            lineTo(10.17f, 15.83f); lineTo(10.23f, 17.17f); lineTo(10.61f, 18.83f); lineTo(11.00f, 19.38f);
            lineTo(11.67f, 19.91f); lineTo(12.33f, 20.00f); lineTo(13.00f, 20.00f); lineTo(13.17f, 19.83f);
            lineTo(13.21f, 15.83f); lineTo(13.51f, 15.17f); lineTo(14.78f, 13.17f); lineTo(14.93f, 12.83f);
            lineTo(15.58f, 11.83f); lineTo(16.00f, 11.43f); lineTo(16.39f, 11.17f); lineTo(16.67f, 10.99f);
            lineTo(17.33f, 10.75f); lineTo(19.00f, 10.31f); lineTo(19.15f, 10.17f); lineTo(19.17f, 5.83f);
            lineTo(19.00f, 5.50f); lineTo(18.33f, 5.49f); lineTo(16.67f, 5.27f); lineTo(13.00f, 4.07f);
            lineTo(11.67f, 4.00f); lineTo(7.67f, 4.00f); lineTo(7.33f, 4.01f); close();
        }
    }
    /** Rating / player top 'I like this' thumb up — render at 24 dp. */
    val NfThumbUp: ImageVector = nfVec("NfThumbUp") {
        nfTraced {
            moveTo(9.67f, 2.13f); lineTo(9.20f, 2.50f); lineTo(8.85f, 3.17f); lineTo(8.80f, 7.83f);
            lineTo(8.54f, 8.17f); lineTo(7.12f, 10.50f); lineTo(6.67f, 11.03f); lineTo(6.33f, 11.26f);
            lineTo(4.67f, 11.70f); lineTo(3.67f, 12.11f); lineTo(3.30f, 12.50f); lineTo(2.92f, 13.17f);
            lineTo(2.83f, 13.83f); lineTo(2.83f, 18.50f); lineTo(2.90f, 19.17f); lineTo(3.24f, 19.83f);
            lineTo(4.00f, 20.37f); lineTo(4.33f, 20.48f); lineTo(6.67f, 20.69f); lineTo(8.00f, 21.06f);
            lineTo(8.33f, 21.22f); lineTo(9.67f, 21.64f); lineTo(11.00f, 21.89f); lineTo(12.33f, 22.00f);
            lineTo(16.67f, 22.00f); lineTo(17.33f, 21.93f); lineTo(18.00f, 21.60f); lineTo(18.58f, 21.17f);
            lineTo(19.42f, 20.17f); lineTo(19.90f, 18.83f); lineTo(20.41f, 18.17f); lineTo(20.78f, 17.17f);
            lineTo(20.88f, 16.17f); lineTo(21.09f, 15.83f); lineTo(21.31f, 14.50f); lineTo(21.10f, 13.17f);
            lineTo(20.88f, 12.83f); lineTo(20.79f, 11.83f); lineTo(20.43f, 10.83f); lineTo(19.92f, 10.17f);
            lineTo(19.00f, 9.41f); lineTo(18.00f, 9.06f); lineTo(16.00f, 9.00f); lineTo(15.80f, 8.83f);
            lineTo(15.80f, 7.17f); lineTo(15.40f, 4.83f); lineTo(15.14f, 4.17f); lineTo(14.76f, 3.50f);
            lineTo(14.00f, 2.73f); lineTo(13.33f, 2.35f); lineTo(12.67f, 2.11f); lineTo(12.33f, 2.06f);
            lineTo(11.67f, 2.00f); lineTo(10.00f, 2.01f); close();
            moveTo(11.00f, 4.00f); lineTo(10.83f, 4.17f); lineTo(10.80f, 8.17f); lineTo(10.49f, 8.83f);
            lineTo(9.22f, 10.83f); lineTo(9.07f, 11.17f); lineTo(8.41f, 12.17f); lineTo(8.00f, 12.61f);
            lineTo(7.67f, 12.85f); lineTo(6.67f, 13.25f); lineTo(5.00f, 13.68f); lineTo(4.85f, 13.83f);
            lineTo(4.83f, 18.17f); lineTo(5.00f, 18.50f); lineTo(5.67f, 18.51f); lineTo(7.00f, 18.74f);
            lineTo(7.67f, 18.94f); lineTo(8.33f, 19.04f); lineTo(10.00f, 19.62f); lineTo(11.33f, 19.89f);
            lineTo(12.33f, 19.99f); lineTo(16.67f, 19.99f); lineTo(17.00f, 19.87f); lineTo(17.46f, 19.50f);
            lineTo(17.81f, 18.83f); lineTo(17.83f, 18.17f); lineTo(18.00f, 17.88f); lineTo(18.45f, 17.50f);
            lineTo(18.80f, 16.83f); lineTo(18.78f, 15.83f); lineTo(18.91f, 15.50f); lineTo(19.16f, 15.17f);
            lineTo(19.31f, 14.50f); lineTo(19.16f, 13.83f); lineTo(18.91f, 13.50f); lineTo(18.78f, 13.17f);
            lineTo(18.80f, 12.17f); lineTo(18.47f, 11.50f); lineTo(18.33f, 11.37f); lineTo(17.67f, 11.04f);
            lineTo(13.67f, 11.00f); lineTo(13.29f, 10.83f); lineTo(13.42f, 10.50f); lineTo(13.73f, 9.17f);
            lineTo(13.83f, 7.83f); lineTo(13.76f, 6.83f); lineTo(13.39f, 5.17f); lineTo(13.00f, 4.57f);
            lineTo(12.33f, 4.08f); lineTo(11.67f, 4.00f); close();
        }
    }
    /** Rating / player top 'Love this' double thumb — 24x24 dp ink, render at 28 dp. */
    val NfDoubleThumb: ImageVector = nfVec("NfDoubleThumb") {
        nfTraced {
            moveTo(12.43f, 1.76f); lineTo(11.93f, 2.14f); lineTo(11.72f, 2.43f); lineTo(11.58f, 3.00f);
            lineTo(11.58f, 5.29f); lineTo(12.21f, 6.43f); lineTo(12.58f, 7.86f); lineTo(12.71f, 8.08f);
            lineTo(13.05f, 7.57f); lineTo(13.27f, 6.71f); lineTo(13.29f, 3.57f); lineTo(13.57f, 3.43f);
            lineTo(14.43f, 3.47f); lineTo(15.00f, 3.75f); lineTo(15.35f, 4.14f); lineTo(15.69f, 5.29f);
            lineTo(15.84f, 7.00f); lineTo(15.70f, 8.14f); lineTo(15.41f, 9.29f); lineTo(15.57f, 9.43f);
            lineTo(18.71f, 9.43f); lineTo(19.29f, 9.47f); lineTo(19.78f, 9.86f); lineTo(19.99f, 10.14f);
            lineTo(20.12f, 10.71f); lineTo(20.05f, 11.29f); lineTo(20.43f, 11.88f); lineTo(20.54f, 12.14f);
            lineTo(20.57f, 12.43f); lineTo(20.54f, 12.71f); lineTo(20.43f, 12.97f); lineTo(20.05f, 13.57f);
            lineTo(20.13f, 14.14f); lineTo(20.01f, 14.71f); lineTo(19.45f, 15.29f); lineTo(19.29f, 15.57f);
            lineTo(19.27f, 15.86f); lineTo(19.14f, 16.43f); lineTo(18.92f, 16.71f); lineTo(18.43f, 17.10f);
            lineTo(17.57f, 17.14f); lineTo(17.38f, 17.29f); lineTo(17.15f, 17.86f); lineTo(17.09f, 18.43f);
            lineTo(17.00f, 18.71f); lineTo(17.29f, 18.86f); lineTo(18.43f, 18.86f); lineTo(18.71f, 18.83f);
            lineTo(19.00f, 18.73f); lineTo(19.86f, 18.24f); lineTo(20.23f, 17.86f); lineTo(20.78f, 17.00f);
            lineTo(20.91f, 16.43f); lineTo(21.34f, 15.86f); lineTo(21.63f, 15.29f); lineTo(21.85f, 14.14f);
            lineTo(22.23f, 13.00f); lineTo(22.29f, 12.43f); lineTo(22.18f, 11.57f); lineTo(21.85f, 10.71f);
            lineTo(21.63f, 9.57f); lineTo(21.35f, 9.00f); lineTo(21.11f, 8.71f); lineTo(20.71f, 8.33f);
            lineTo(20.14f, 7.99f); lineTo(19.29f, 7.72f); lineTo(17.86f, 7.71f); lineTo(17.57f, 7.64f);
            lineTo(17.50f, 7.57f); lineTo(17.55f, 6.71f); lineTo(17.42f, 5.29f); lineTo(17.33f, 4.71f);
            lineTo(17.10f, 3.86f); lineTo(16.83f, 3.29f); lineTo(16.43f, 2.78f); lineTo(16.06f, 2.43f);
            lineTo(15.57f, 2.06f); lineTo(14.71f, 1.78f); lineTo(13.86f, 1.71f); close();
            moveTo(5.86f, 5.25f); lineTo(5.46f, 5.57f); lineTo(5.18f, 6.14f); lineTo(5.12f, 10.14f);
            lineTo(3.67f, 13.00f); lineTo(3.57f, 13.10f); lineTo(2.71f, 13.53f); lineTo(2.43f, 13.73f);
            lineTo(2.02f, 14.14f); lineTo(1.75f, 14.71f); lineTo(1.71f, 19.57f); lineTo(1.78f, 20.14f);
            lineTo(2.14f, 20.64f); lineTo(2.43f, 20.84f); lineTo(4.14f, 21.21f); lineTo(5.29f, 21.68f);
            lineTo(5.57f, 21.74f); lineTo(6.14f, 21.97f); lineTo(7.00f, 22.18f); lineTo(8.43f, 22.29f);
            lineTo(11.86f, 22.29f); lineTo(12.43f, 22.22f); lineTo(13.00f, 21.94f); lineTo(13.50f, 21.57f);
            lineTo(14.22f, 20.71f); lineTo(14.63f, 19.57f); lineTo(15.07f, 19.00f); lineTo(15.39f, 18.14f);
            lineTo(15.47f, 17.29f); lineTo(15.64f, 17.00f); lineTo(15.83f, 15.86f); lineTo(15.72f, 15.00f);
            lineTo(15.65f, 14.71f); lineTo(15.47f, 14.43f); lineTo(15.39f, 13.57f); lineTo(15.08f, 12.71f);
            lineTo(14.71f, 12.21f); lineTo(13.86f, 11.49f); lineTo(13.00f, 11.19f); lineTo(11.29f, 11.14f);
            lineTo(11.11f, 11.00f); lineTo(11.14f, 10.43f); lineTo(11.09f, 9.29f); lineTo(10.77f, 7.57f);
            lineTo(10.55f, 7.00f); lineTo(10.23f, 6.43f); lineTo(9.57f, 5.76f); lineTo(9.00f, 5.44f);
            lineTo(8.43f, 5.23f); lineTo(8.14f, 5.19f); lineTo(6.43f, 5.14f); close();
            moveTo(7.00f, 6.86f); lineTo(6.86f, 7.00f); lineTo(6.85f, 10.14f); lineTo(6.82f, 10.43f);
            lineTo(6.72f, 10.71f); lineTo(6.48f, 11.29f); lineTo(5.13f, 13.86f); lineTo(4.43f, 14.55f);
            lineTo(3.58f, 15.00f); lineTo(3.43f, 15.29f); lineTo(3.43f, 19.00f); lineTo(3.53f, 19.29f);
            lineTo(4.43f, 19.48f); lineTo(5.57f, 19.97f); lineTo(7.29f, 20.51f); lineTo(7.57f, 20.55f);
            lineTo(11.57f, 20.57f); lineTo(12.14f, 20.46f); lineTo(12.53f, 20.14f); lineTo(12.82f, 19.57f);
            lineTo(12.86f, 19.00f); lineTo(13.00f, 18.75f); lineTo(13.38f, 18.43f); lineTo(13.58f, 18.14f);
            lineTo(13.69f, 17.86f); lineTo(13.67f, 17.00f); lineTo(13.78f, 16.71f); lineTo(13.99f, 16.43f);
            lineTo(14.12f, 15.86f); lineTo(13.99f, 15.29f); lineTo(13.78f, 15.00f); lineTo(13.67f, 14.71f);
            lineTo(13.70f, 13.86f); lineTo(13.40f, 13.29f); lineTo(13.29f, 13.18f); lineTo(12.71f, 12.89f);
            lineTo(9.29f, 12.86f); lineTo(8.96f, 12.71f); lineTo(9.07f, 12.43f); lineTo(9.34f, 11.29f);
            lineTo(9.42f, 10.43f); lineTo(9.35f, 9.29f); lineTo(9.05f, 7.86f); lineTo(8.71f, 7.33f);
            lineTo(8.14f, 6.93f); close();
        }
    }
    /** Player top-left back arrow — 18x15.3 dp ink, render at 24 dp. */
    val NfPlayerBack: ImageVector = nfVec("NfPlayerBack") {
        nfTraced {
            moveTo(10.17f, 4.44f); lineTo(3.44f, 11.17f); lineTo(3.02f, 11.83f); lineTo(3.02f, 12.17f);
            lineTo(3.14f, 12.50f); lineTo(3.44f, 12.83f); lineTo(10.17f, 19.56f); lineTo(10.50f, 19.45f);
            lineTo(11.55f, 18.50f); lineTo(11.56f, 18.17f); lineTo(6.60f, 13.17f); lineTo(6.83f, 13.00f);
            lineTo(20.83f, 13.00f); lineTo(21.00f, 12.83f); lineTo(21.00f, 11.17f); lineTo(20.83f, 11.00f);
            lineTo(7.17f, 11.00f); lineTo(6.83f, 11.00f); lineTo(6.60f, 10.83f); lineTo(11.56f, 5.83f);
            lineTo(11.55f, 5.50f); lineTo(10.50f, 4.55f); close();
        }
    }
    /** Player top-right cast — 24x18 dp ink, render at 28 dp. */
    val NfPlayerCast: ImageVector = nfVec("NfPlayerCast") {
        nfTraced {
            moveTo(3.00f, 4.31f); lineTo(2.30f, 4.71f); lineTo(2.04f, 5.00f); lineTo(1.75f, 5.57f);
            lineTo(1.71f, 8.43f); lineTo(1.86f, 8.57f); lineTo(2.71f, 8.58f); lineTo(3.29f, 8.68f);
            lineTo(3.43f, 8.43f); lineTo(3.43f, 6.14f); lineTo(3.57f, 6.00f); lineTo(20.43f, 6.00f);
            lineTo(20.57f, 6.14f); lineTo(20.57f, 17.86f); lineTo(20.43f, 18.00f); lineTo(13.00f, 18.00f);
            lineTo(12.76f, 18.14f); lineTo(12.86f, 19.57f); lineTo(13.00f, 19.71f); lineTo(20.71f, 19.71f);
            lineTo(21.00f, 19.69f); lineTo(21.57f, 19.40f); lineTo(21.96f, 19.00f); lineTo(22.24f, 18.43f);
            lineTo(22.29f, 17.86f); lineTo(22.29f, 6.14f); lineTo(22.24f, 5.57f); lineTo(21.96f, 5.00f);
            lineTo(21.57f, 4.60f); lineTo(21.00f, 4.31f); lineTo(20.71f, 4.29f); close();
            moveTo(1.86f, 10.29f); lineTo(1.72f, 10.43f); lineTo(1.71f, 10.71f); lineTo(1.71f, 11.86f);
            lineTo(1.86f, 12.01f); lineTo(3.00f, 12.11f); lineTo(4.71f, 12.59f); lineTo(5.57f, 13.09f);
            lineTo(5.86f, 13.19f); lineTo(6.71f, 13.82f); lineTo(7.31f, 14.43f); lineTo(8.23f, 15.57f);
            lineTo(8.33f, 15.86f); lineTo(8.82f, 16.71f); lineTo(9.12f, 17.57f); lineTo(9.31f, 18.43f);
            lineTo(9.42f, 19.57f); lineTo(9.57f, 19.71f); lineTo(11.00f, 19.71f); lineTo(11.14f, 19.57f);
            lineTo(11.10f, 18.71f); lineTo(10.82f, 17.29f); lineTo(10.54f, 16.43f); lineTo(10.17f, 15.57f);
            lineTo(9.69f, 14.71f); lineTo(9.08f, 13.86f); lineTo(8.43f, 13.14f); lineTo(7.57f, 12.33f);
            lineTo(6.91f, 11.86f); lineTo(5.29f, 10.99f); lineTo(4.14f, 10.62f); lineTo(2.71f, 10.34f);
            close();
            moveTo(1.86f, 13.72f); lineTo(1.72f, 13.86f); lineTo(1.71f, 15.29f); lineTo(1.86f, 15.43f);
            lineTo(2.43f, 15.47f); lineTo(3.29f, 15.74f); lineTo(4.05f, 16.14f); lineTo(4.71f, 16.68f);
            lineTo(5.41f, 17.57f); lineTo(5.70f, 18.14f); lineTo(5.94f, 19.00f); lineTo(5.99f, 19.57f);
            lineTo(6.14f, 19.71f); lineTo(7.57f, 19.70f); lineTo(7.70f, 19.57f); lineTo(7.63f, 18.71f);
            lineTo(7.30f, 17.57f); lineTo(6.71f, 16.47f); lineTo(6.01f, 15.57f); lineTo(5.00f, 14.69f);
            lineTo(3.86f, 14.08f); lineTo(2.71f, 13.82f); close();
            moveTo(1.86f, 17.14f); lineTo(1.71f, 17.29f); lineTo(1.71f, 19.57f); lineTo(1.86f, 19.71f);
            lineTo(4.14f, 19.71f); lineTo(4.28f, 19.57f); lineTo(4.19f, 19.00f); lineTo(3.96f, 18.43f);
            lineTo(3.57f, 17.95f); lineTo(3.00f, 17.47f); lineTo(2.14f, 17.15f); close();
        }
    }
    /** Player top-right playback lock — 18x21 dp ink, render at 24 dp. */
    val NfPlayerLock: ImageVector = nfVec("NfPlayerLock") {
        nfTraced {
            moveTo(10.83f, 1.63f); lineTo(10.17f, 1.86f); lineTo(9.26f, 2.33f); lineTo(8.45f, 3.00f);
            lineTo(7.69f, 4.00f); lineTo(7.35f, 4.67f); lineTo(7.06f, 5.67f); lineTo(7.00f, 8.33f);
            lineTo(6.83f, 8.50f); lineTo(4.50f, 8.53f); lineTo(3.68f, 9.00f); lineTo(3.38f, 9.33f);
            lineTo(3.04f, 10.00f); lineTo(3.00f, 20.00f); lineTo(3.05f, 20.67f); lineTo(3.39f, 21.33f);
            lineTo(3.83f, 21.74f); lineTo(4.50f, 22.05f); lineTo(5.17f, 22.16f); lineTo(6.17f, 22.18f);
            lineTo(7.50f, 22.33f); lineTo(8.50f, 22.33f); lineTo(10.50f, 22.49f); lineTo(13.17f, 22.50f);
            lineTo(15.50f, 22.44f); lineTo(17.17f, 22.24f); lineTo(18.83f, 22.16f); lineTo(19.50f, 22.05f);
            lineTo(20.17f, 21.74f); lineTo(20.60f, 21.33f); lineTo(20.94f, 20.67f); lineTo(20.99f, 20.33f);
            lineTo(21.00f, 10.67f); lineTo(20.95f, 10.00f); lineTo(20.62f, 9.33f); lineTo(20.31f, 9.00f);
            lineTo(19.50f, 8.53f); lineTo(9.17f, 8.50f); lineTo(9.00f, 8.33f); lineTo(9.00f, 6.33f);
            lineTo(9.12f, 5.67f); lineTo(9.40f, 5.00f); lineTo(9.83f, 4.48f); lineTo(10.50f, 3.89f);
            lineTo(11.50f, 3.55f); lineTo(12.50f, 3.55f); lineTo(13.50f, 3.90f); lineTo(13.83f, 4.16f);
            lineTo(14.60f, 5.00f); lineTo(14.96f, 6.00f); lineTo(14.99f, 6.33f); lineTo(15.17f, 6.50f);
            lineTo(16.83f, 6.49f); lineTo(16.99f, 6.33f); lineTo(16.93f, 5.67f); lineTo(16.65f, 4.67f);
            lineTo(16.31f, 4.00f); lineTo(15.54f, 3.00f); lineTo(14.73f, 2.33f); lineTo(13.83f, 1.87f);
            lineTo(12.83f, 1.55f); lineTo(11.83f, 1.51f); lineTo(11.17f, 1.55f); close();
            moveTo(5.17f, 10.50f); lineTo(5.00f, 10.67f); lineTo(5.00f, 20.00f); lineTo(5.17f, 20.18f);
            lineTo(6.17f, 20.23f); lineTo(7.50f, 20.43f); lineTo(8.50f, 20.50f); lineTo(15.50f, 20.50f);
            lineTo(16.50f, 20.42f); lineTo(17.83f, 20.22f); lineTo(18.83f, 20.18f); lineTo(19.00f, 20.00f);
            lineTo(19.00f, 10.67f); lineTo(18.83f, 10.50f); close();
            moveTo(10.17f, 14.50f); lineTo(10.00f, 14.67f); lineTo(10.00f, 16.33f); lineTo(10.17f, 16.50f);
            lineTo(13.83f, 16.50f); lineTo(14.00f, 16.33f); lineTo(14.00f, 14.67f); lineTo(13.83f, 14.50f);
            close();
        }
    }
    /** Player brightness sun — 20x20 dp ink, render at 24 dp. */
    val NfSun: ImageVector = nfVec("NfSun") {
        nfTraced {
            moveTo(11.17f, 2.00f); lineTo(11.00f, 2.17f); lineTo(11.00f, 5.83f); lineTo(11.17f, 6.00f);
            lineTo(12.83f, 6.00f); lineTo(13.00f, 5.83f); lineTo(13.00f, 2.17f); lineTo(12.83f, 2.00f);
            close();
            moveTo(5.50f, 4.37f); lineTo(4.37f, 5.50f); lineTo(4.37f, 5.83f); lineTo(6.83f, 8.30f);
            lineTo(7.17f, 8.36f); lineTo(8.35f, 7.17f); lineTo(8.24f, 6.83f); lineTo(5.83f, 4.43f); close();
            moveTo(18.17f, 4.42f); lineTo(15.76f, 6.83f); lineTo(15.65f, 7.17f); lineTo(16.83f, 8.37f);
            lineTo(17.17f, 8.30f); lineTo(19.63f, 5.83f); lineTo(19.63f, 5.50f); lineTo(18.50f, 4.37f);
            close();
            moveTo(11.17f, 8.07f); lineTo(10.17f, 8.44f); lineTo(9.59f, 8.83f); lineTo(9.17f, 9.19f);
            lineTo(8.41f, 10.17f); lineTo(8.05f, 11.17f); lineTo(8.01f, 12.17f); lineTo(8.06f, 12.83f);
            lineTo(8.42f, 13.83f); lineTo(8.64f, 14.17f); lineTo(9.18f, 14.83f); lineTo(9.83f, 15.35f);
            lineTo(10.17f, 15.57f); lineTo(11.17f, 15.94f); lineTo(12.17f, 15.99f); lineTo(12.83f, 15.93f);
            lineTo(13.83f, 15.55f); lineTo(14.17f, 15.34f); lineTo(14.83f, 14.78f); lineTo(15.57f, 13.83f);
            lineTo(15.93f, 12.83f); lineTo(15.99f, 11.83f); lineTo(15.91f, 11.17f); lineTo(15.55f, 10.17f);
            lineTo(15.34f, 9.83f); lineTo(14.78f, 9.17f); lineTo(14.17f, 8.65f); lineTo(13.83f, 8.45f);
            lineTo(12.83f, 8.07f); lineTo(12.17f, 8.01f); close();
            moveTo(11.50f, 10.03f); lineTo(10.83f, 10.36f); lineTo(10.37f, 10.83f); lineTo(10.03f, 11.50f);
            lineTo(10.04f, 12.50f); lineTo(10.37f, 13.17f); lineTo(10.83f, 13.64f); lineTo(11.50f, 13.98f);
            lineTo(12.50f, 13.97f); lineTo(13.17f, 13.63f); lineTo(13.61f, 13.17f); lineTo(13.95f, 12.50f);
            lineTo(13.99f, 12.17f); lineTo(13.94f, 11.50f); lineTo(13.61f, 10.83f); lineTo(13.17f, 10.37f);
            lineTo(12.50f, 10.03f); close();
            moveTo(2.17f, 11.00f); lineTo(2.00f, 11.17f); lineTo(2.00f, 12.83f); lineTo(2.17f, 13.00f);
            lineTo(5.83f, 13.00f); lineTo(6.00f, 12.83f); lineTo(6.00f, 11.17f); lineTo(5.83f, 11.00f);
            close();
            moveTo(18.17f, 11.00f); lineTo(18.00f, 11.17f); lineTo(18.00f, 12.83f); lineTo(18.17f, 13.00f);
            lineTo(21.83f, 13.00f); lineTo(22.00f, 12.83f); lineTo(22.00f, 11.17f); lineTo(21.83f, 11.00f);
            close();
            moveTo(6.83f, 15.70f); lineTo(4.37f, 18.17f); lineTo(4.37f, 18.50f); lineTo(5.50f, 19.64f);
            lineTo(5.83f, 19.57f); lineTo(8.24f, 17.17f); lineTo(8.35f, 16.83f); lineTo(8.17f, 16.64f);
            lineTo(7.17f, 15.64f); close();
            moveTo(16.83f, 15.64f); lineTo(15.65f, 16.83f); lineTo(15.76f, 17.17f); lineTo(18.17f, 19.58f);
            lineTo(18.50f, 19.63f); lineTo(19.63f, 18.50f); lineTo(19.63f, 18.17f); lineTo(17.17f, 15.70f);
            close();
            moveTo(11.17f, 18.00f); lineTo(11.00f, 18.17f); lineTo(11.00f, 21.83f); lineTo(11.17f, 22.00f);
            lineTo(12.83f, 22.00f); lineTo(13.00f, 21.83f); lineTo(13.00f, 18.17f); lineTo(12.83f, 18.00f);
            close();
        }
    }
    /** Player centre rewind-10 ring with digits — 36x36 dp ink, render at 40 dp. */
    val NfRewind10: ImageVector = nfVec("NfRewind10") {
        nfTraced {
            moveTo(4.30f, 1.20f); lineTo(4.20f, 1.30f); lineTo(4.21f, 4.90f); lineTo(4.28f, 5.10f);
            lineTo(4.51f, 5.30f); lineTo(4.70f, 5.39f); lineTo(8.30f, 5.40f); lineTo(8.40f, 5.30f);
            lineTo(8.40f, 4.30f); lineTo(8.30f, 4.20f); lineTo(6.70f, 4.19f); lineTo(6.57f, 4.10f);
            lineTo(7.70f, 3.40f); lineTo(8.50f, 3.03f); lineTo(9.70f, 2.66f); lineTo(10.70f, 2.48f);
            lineTo(11.70f, 2.41f); lineTo(12.70f, 2.40f); lineTo(14.30f, 2.65f); lineTo(14.50f, 2.76f);
            lineTo(14.90f, 2.86f); lineTo(15.10f, 2.96f); lineTo(15.90f, 3.22f); lineTo(17.44f, 4.10f);
            lineTo(17.90f, 4.44f); lineTo(18.85f, 5.30f); lineTo(19.58f, 6.10f); lineTo(20.14f, 6.90f);
            lineTo(20.78f, 8.10f); lineTo(21.16f, 9.10f); lineTo(21.37f, 9.90f); lineTo(21.57f, 11.30f);
            lineTo(21.60f, 12.10f); lineTo(21.57f, 12.90f); lineTo(21.37f, 14.10f); lineTo(21.16f, 14.90f);
            lineTo(21.05f, 15.10f); lineTo(20.94f, 15.50f); lineTo(20.83f, 15.70f); lineTo(20.77f, 15.90f);
            lineTo(20.38f, 16.70f); lineTo(20.23f, 16.90f); lineTo(20.15f, 17.10f); lineTo(19.56f, 17.90f);
            lineTo(18.84f, 18.70f); lineTo(17.70f, 19.75f); lineTo(16.70f, 20.37f); lineTo(16.50f, 20.44f);
            lineTo(16.30f, 20.58f); lineTo(15.90f, 20.77f); lineTo(14.90f, 21.15f); lineTo(14.10f, 21.37f);
            lineTo(12.90f, 21.56f); lineTo(11.90f, 21.60f); lineTo(10.70f, 21.57f); lineTo(9.70f, 21.36f);
            lineTo(9.50f, 21.27f); lineTo(8.90f, 21.12f); lineTo(8.10f, 20.79f); lineTo(7.30f, 20.40f);
            lineTo(6.30f, 19.76f); lineTo(5.74f, 19.30f); lineTo(5.10f, 18.69f); lineTo(4.24f, 17.70f);
            lineTo(3.83f, 17.10f); lineTo(3.76f, 16.90f); lineTo(3.40f, 16.30f); lineTo(3.16f, 15.70f);
            lineTo(3.05f, 15.50f); lineTo(2.94f, 15.10f); lineTo(2.84f, 14.90f); lineTo(2.63f, 14.10f);
            lineTo(2.43f, 12.90f); lineTo(2.40f, 12.10f); lineTo(2.30f, 12.00f); lineTo(1.30f, 12.00f);
            lineTo(1.20f, 12.10f); lineTo(1.24f, 13.10f); lineTo(1.44f, 14.30f); lineTo(1.57f, 14.70f);
            lineTo(1.64f, 15.10f); lineTo(1.74f, 15.30f); lineTo(1.84f, 15.70f); lineTo(2.00f, 16.10f);
            lineTo(2.45f, 17.10f); lineTo(3.22f, 18.30f); lineTo(3.85f, 19.10f); lineTo(4.30f, 19.58f);
            lineTo(4.90f, 20.14f); lineTo(5.90f, 20.92f); lineTo(6.90f, 21.53f); lineTo(8.30f, 22.16f);
            lineTo(8.90f, 22.36f); lineTo(9.30f, 22.42f); lineTo(9.70f, 22.55f); lineTo(10.70f, 22.73f);
            lineTo(11.70f, 22.80f); lineTo(13.10f, 22.76f); lineTo(14.30f, 22.58f); lineTo(15.70f, 22.17f);
            lineTo(17.10f, 21.53f); lineTo(17.50f, 21.32f); lineTo(18.10f, 20.94f); lineTo(19.30f, 19.97f);
            lineTo(20.14f, 19.10f); lineTo(20.78f, 18.30f); lineTo(21.39f, 17.30f); lineTo(21.99f, 16.10f);
            lineTo(22.16f, 15.70f); lineTo(22.56f, 14.30f); lineTo(22.77f, 12.90f); lineTo(22.80f, 12.10f);
            lineTo(22.77f, 11.10f); lineTo(22.55f, 9.70f); lineTo(22.34f, 8.90f); lineTo(21.98f, 7.90f);
            lineTo(21.40f, 6.70f); lineTo(20.78f, 5.70f); lineTo(20.14f, 4.90f); lineTo(19.50f, 4.21f);
            lineTo(18.90f, 3.66f); lineTo(18.10f, 3.07f); lineTo(17.10f, 2.44f); lineTo(15.10f, 1.61f);
            lineTo(14.30f, 1.41f); lineTo(13.70f, 1.34f); lineTo(13.30f, 1.25f); lineTo(12.70f, 1.20f);
            lineTo(10.90f, 1.24f); lineTo(9.70f, 1.43f); lineTo(8.90f, 1.64f); lineTo(7.70f, 2.06f);
            lineTo(6.90f, 2.46f); lineTo(6.30f, 2.82f); lineTo(5.50f, 3.39f); lineTo(5.42f, 3.30f);
            lineTo(5.40f, 3.10f); lineTo(5.40f, 1.30f); lineTo(5.30f, 1.20f); close();
            moveTo(1.90f, 3.60f); lineTo(1.80f, 3.70f); lineTo(1.80f, 7.10f); lineTo(1.81f, 7.30f);
            lineTo(1.88f, 7.50f); lineTo(2.11f, 7.70f); lineTo(2.30f, 7.79f); lineTo(5.90f, 7.80f);
            lineTo(6.00f, 7.70f); lineTo(6.00f, 6.70f); lineTo(5.90f, 6.60f); lineTo(3.10f, 6.60f);
            lineTo(3.00f, 6.50f); lineTo(3.00f, 3.70f); lineTo(2.90f, 3.60f); close();
            moveTo(14.10f, 9.09f); lineTo(13.50f, 9.29f); lineTo(13.30f, 9.41f); lineTo(12.96f, 9.70f);
            lineTo(12.62f, 10.10f); lineTo(12.25f, 10.90f); lineTo(12.14f, 11.70f); lineTo(12.11f, 12.10f);
            lineTo(12.14f, 12.50f); lineTo(12.25f, 13.30f); lineTo(12.41f, 13.70f); lineTo(12.62f, 14.10f);
            lineTo(12.96f, 14.50f); lineTo(13.30f, 14.79f); lineTo(13.70f, 14.99f); lineTo(14.30f, 15.15f);
            lineTo(14.90f, 15.15f); lineTo(15.50f, 14.99f); lineTo(15.90f, 14.79f); lineTo(16.30f, 14.44f);
            lineTo(16.58f, 14.10f); lineTo(16.70f, 13.89f); lineTo(16.95f, 13.30f); lineTo(17.06f, 12.50f);
            lineTo(17.08f, 11.90f); lineTo(16.99f, 11.10f); lineTo(16.95f, 10.90f); lineTo(16.79f, 10.50f);
            lineTo(16.58f, 10.10f); lineTo(16.24f, 9.70f); lineTo(15.90f, 9.41f); lineTo(15.50f, 9.21f);
            lineTo(14.90f, 9.05f); lineTo(14.50f, 9.04f); close();
            moveTo(9.70f, 9.25f); lineTo(9.30f, 9.38f); lineTo(8.90f, 9.44f); lineTo(8.50f, 9.57f);
            lineTo(7.90f, 9.69f); lineTo(7.70f, 9.83f); lineTo(7.65f, 9.90f); lineTo(7.65f, 10.90f);
            lineTo(7.70f, 10.99f); lineTo(7.90f, 11.04f); lineTo(8.90f, 10.82f); lineTo(8.98f, 10.90f);
            lineTo(8.98f, 14.90f); lineTo(9.10f, 15.00f); lineTo(10.50f, 14.98f); lineTo(10.58f, 14.90f);
            lineTo(10.58f, 9.30f); lineTo(10.50f, 9.10f); close();
            moveTo(14.50f, 10.46f); lineTo(14.30f, 10.55f); lineTo(14.09f, 10.70f); lineTo(13.87f, 11.10f);
            lineTo(13.79f, 11.50f); lineTo(13.77f, 12.50f); lineTo(13.81f, 12.90f); lineTo(13.87f, 13.10f);
            lineTo(14.09f, 13.50f); lineTo(14.50f, 13.74f); lineTo(14.70f, 13.75f); lineTo(15.11f, 13.50f);
            lineTo(15.33f, 13.10f); lineTo(15.41f, 12.70f); lineTo(15.43f, 11.70f); lineTo(15.39f, 11.30f);
            lineTo(15.33f, 11.10f); lineTo(15.11f, 10.70f); lineTo(14.90f, 10.55f); lineTo(14.70f, 10.46f);
            close();
        }
    }
    /** Player centre forward-10 ring with digits — 36x36 dp ink, render at 40 dp. */
    val NfForward10: ImageVector = nfVec("NfForward10") {
        nfTraced {
            moveTo(10.50f, 1.29f); lineTo(9.70f, 1.41f); lineTo(9.30f, 1.53f); lineTo(8.90f, 1.61f);
            lineTo(6.90f, 2.43f); lineTo(5.90f, 3.05f); lineTo(5.10f, 3.64f); lineTo(4.30f, 4.40f);
            lineTo(3.85f, 4.90f); lineTo(3.22f, 5.70f); lineTo(2.82f, 6.30f); lineTo(2.28f, 7.30f);
            lineTo(1.96f, 8.10f); lineTo(1.84f, 8.30f); lineTo(1.74f, 8.70f); lineTo(1.64f, 8.90f);
            lineTo(1.43f, 9.70f); lineTo(1.23f, 10.90f); lineTo(1.20f, 12.10f); lineTo(1.25f, 13.10f);
            lineTo(1.44f, 14.30f); lineTo(1.64f, 15.10f); lineTo(1.73f, 15.30f); lineTo(1.83f, 15.70f);
            lineTo(2.26f, 16.70f); lineTo(2.82f, 17.70f); lineTo(3.30f, 18.42f); lineTo(4.03f, 19.30f);
            lineTo(4.90f, 20.16f); lineTo(5.70f, 20.80f); lineTo(6.50f, 21.33f); lineTo(7.30f, 21.74f);
            lineTo(8.30f, 22.17f); lineTo(8.70f, 22.27f); lineTo(8.90f, 22.36f); lineTo(9.30f, 22.44f);
            lineTo(9.70f, 22.58f); lineTo(10.90f, 22.76f); lineTo(12.30f, 22.80f); lineTo(13.10f, 22.75f);
            lineTo(14.30f, 22.54f); lineTo(14.70f, 22.42f); lineTo(15.10f, 22.35f); lineTo(15.70f, 22.15f);
            lineTo(17.10f, 21.52f); lineTo(18.30f, 20.77f); lineTo(19.10f, 20.13f); lineTo(19.78f, 19.50f);
            lineTo(20.76f, 18.30f); lineTo(21.17f, 17.70f); lineTo(21.26f, 17.50f); lineTo(21.53f, 17.10f);
            lineTo(21.99f, 16.10f); lineTo(22.14f, 15.70f); lineTo(22.25f, 15.30f); lineTo(22.35f, 15.10f);
            lineTo(22.42f, 14.70f); lineTo(22.55f, 14.30f); lineTo(22.76f, 13.10f); lineTo(22.80f, 12.10f);
            lineTo(22.70f, 12.00f); lineTo(22.50f, 12.00f); lineTo(21.70f, 12.00f); lineTo(21.60f, 12.10f);
            lineTo(21.54f, 13.10f); lineTo(21.37f, 14.10f); lineTo(21.15f, 14.90f); lineTo(21.05f, 15.10f);
            lineTo(20.94f, 15.50f); lineTo(20.82f, 15.70f); lineTo(20.59f, 16.30f); lineTo(20.37f, 16.70f);
            lineTo(20.22f, 16.90f); lineTo(20.14f, 17.10f); lineTo(19.59f, 17.90f); lineTo(18.89f, 18.70f);
            lineTo(18.26f, 19.30f); lineTo(17.70f, 19.76f); lineTo(16.70f, 20.40f); lineTo(15.50f, 20.96f);
            lineTo(14.30f, 21.35f); lineTo(13.70f, 21.46f); lineTo(13.30f, 21.57f); lineTo(11.90f, 21.60f);
            lineTo(11.10f, 21.56f); lineTo(9.90f, 21.37f); lineTo(9.10f, 21.16f); lineTo(8.50f, 20.95f);
            lineTo(8.30f, 20.83f); lineTo(8.10f, 20.78f); lineTo(7.70f, 20.58f); lineTo(6.90f, 20.14f);
            lineTo(6.30f, 19.75f); lineTo(5.78f, 19.30f); lineTo(5.10f, 18.65f); lineTo(4.43f, 17.90f);
            lineTo(3.83f, 17.10f); lineTo(3.75f, 16.90f); lineTo(3.40f, 16.30f); lineTo(3.16f, 15.70f);
            lineTo(3.04f, 15.50f); lineTo(2.94f, 15.10f); lineTo(2.83f, 14.90f); lineTo(2.62f, 14.10f);
            lineTo(2.42f, 12.70f); lineTo(2.40f, 11.90f); lineTo(2.45f, 10.90f); lineTo(2.66f, 9.70f);
            lineTo(3.04f, 8.50f); lineTo(3.41f, 7.70f); lineTo(3.62f, 7.30f); lineTo(3.77f, 7.10f);
            lineTo(3.86f, 6.90f); lineTo(4.42f, 6.10f); lineTo(5.10f, 5.33f); lineTo(6.30f, 4.25f);
            lineTo(7.30f, 3.63f); lineTo(8.10f, 3.21f); lineTo(8.90f, 2.96f); lineTo(9.10f, 2.85f);
            lineTo(9.50f, 2.75f); lineTo(9.70f, 2.65f); lineTo(11.30f, 2.40f); lineTo(13.10f, 2.46f);
            lineTo(14.30f, 2.66f); lineTo(14.50f, 2.75f); lineTo(14.90f, 2.83f); lineTo(15.90f, 3.21f);
            lineTo(16.70f, 3.63f); lineTo(17.30f, 4.01f); lineTo(17.42f, 4.10f); lineTo(17.30f, 4.19f);
            lineTo(15.70f, 4.20f); lineTo(15.60f, 4.30f); lineTo(15.60f, 5.30f); lineTo(15.70f, 5.40f);
            lineTo(19.30f, 5.39f); lineTo(19.49f, 5.30f); lineTo(19.70f, 5.11f); lineTo(19.79f, 4.90f);
            lineTo(19.80f, 1.30f); lineTo(19.70f, 1.20f); lineTo(18.70f, 1.20f); lineTo(18.60f, 1.30f);
            lineTo(18.60f, 3.10f); lineTo(18.58f, 3.30f); lineTo(18.50f, 3.39f); lineTo(17.70f, 2.83f);
            lineTo(17.10f, 2.47f); lineTo(16.30f, 2.07f); lineTo(15.10f, 1.64f); lineTo(14.30f, 1.43f);
            lineTo(13.10f, 1.24f); lineTo(12.50f, 1.21f); lineTo(11.30f, 1.20f); close();
            moveTo(21.10f, 3.60f); lineTo(21.00f, 3.70f); lineTo(21.00f, 6.50f); lineTo(20.90f, 6.60f);
            lineTo(18.10f, 6.60f); lineTo(18.00f, 6.70f); lineTo(18.00f, 7.70f); lineTo(18.10f, 7.80f);
            lineTo(21.70f, 7.79f); lineTo(21.89f, 7.70f); lineTo(22.11f, 7.50f); lineTo(22.19f, 7.30f);
            lineTo(22.20f, 7.10f); lineTo(22.20f, 3.70f); lineTo(22.10f, 3.60f); close();
            moveTo(14.10f, 9.09f); lineTo(13.50f, 9.29f); lineTo(13.30f, 9.41f); lineTo(12.96f, 9.70f);
            lineTo(12.62f, 10.10f); lineTo(12.25f, 10.90f); lineTo(12.14f, 11.70f); lineTo(12.11f, 12.10f);
            lineTo(12.14f, 12.50f); lineTo(12.25f, 13.30f); lineTo(12.41f, 13.70f); lineTo(12.62f, 14.10f);
            lineTo(12.96f, 14.50f); lineTo(13.30f, 14.79f); lineTo(13.70f, 14.99f); lineTo(14.30f, 15.15f);
            lineTo(14.90f, 15.15f); lineTo(15.50f, 14.99f); lineTo(15.90f, 14.79f); lineTo(16.30f, 14.44f);
            lineTo(16.58f, 14.10f); lineTo(16.70f, 13.89f); lineTo(16.95f, 13.30f); lineTo(17.06f, 12.50f);
            lineTo(17.08f, 11.90f); lineTo(16.99f, 11.10f); lineTo(16.95f, 10.90f); lineTo(16.79f, 10.50f);
            lineTo(16.58f, 10.10f); lineTo(16.24f, 9.70f); lineTo(15.90f, 9.41f); lineTo(15.50f, 9.21f);
            lineTo(14.90f, 9.05f); lineTo(14.50f, 9.04f); close();
            moveTo(9.70f, 9.25f); lineTo(9.30f, 9.38f); lineTo(8.90f, 9.44f); lineTo(8.50f, 9.57f);
            lineTo(7.90f, 9.69f); lineTo(7.70f, 9.83f); lineTo(7.65f, 9.90f); lineTo(7.65f, 10.90f);
            lineTo(7.70f, 10.99f); lineTo(7.90f, 11.04f); lineTo(8.90f, 10.82f); lineTo(8.98f, 10.90f);
            lineTo(8.98f, 14.90f); lineTo(9.10f, 15.00f); lineTo(10.50f, 14.98f); lineTo(10.58f, 14.90f);
            lineTo(10.58f, 9.30f); lineTo(10.50f, 9.10f); close();
            moveTo(14.50f, 10.46f); lineTo(14.30f, 10.55f); lineTo(14.09f, 10.70f); lineTo(13.87f, 11.10f);
            lineTo(13.79f, 11.50f); lineTo(13.77f, 12.50f); lineTo(13.81f, 12.90f); lineTo(13.87f, 13.10f);
            lineTo(14.09f, 13.50f); lineTo(14.50f, 13.74f); lineTo(14.70f, 13.75f); lineTo(15.11f, 13.50f);
            lineTo(15.33f, 13.10f); lineTo(15.41f, 12.70f); lineTo(15.43f, 11.70f); lineTo(15.39f, 11.30f);
            lineTo(15.33f, 11.10f); lineTo(15.11f, 10.70f); lineTo(14.90f, 10.55f); lineTo(14.70f, 10.46f);
            close();
        }
    }
    /** Player bottom-bar Clip scissors — 14x14 dp ink, render at 20 dp. */
    val NfClipIcon: ImageVector = nfVec("NfClipIcon") {
        nfTraced {
            moveTo(6.20f, 3.71f); lineTo(5.80f, 3.96f); lineTo(5.40f, 4.10f); lineTo(4.60f, 4.78f);
            lineTo(4.07f, 5.40f); lineTo(3.71f, 6.20f); lineTo(3.63f, 6.60f); lineTo(3.61f, 7.40f);
            lineTo(3.72f, 8.20f); lineTo(4.04f, 9.00f); lineTo(4.60f, 9.66f); lineTo(5.40f, 10.36f);
            lineTo(7.40f, 11.52f); lineTo(7.80f, 11.66f); lineTo(7.98f, 11.80f); lineTo(7.98f, 12.20f);
            lineTo(5.40f, 13.64f); lineTo(4.74f, 14.20f); lineTo(4.04f, 15.00f); lineTo(3.72f, 15.80f);
            lineTo(3.64f, 16.20f); lineTo(3.63f, 17.40f); lineTo(3.70f, 17.80f); lineTo(4.06f, 18.60f);
            lineTo(4.60f, 19.29f); lineTo(5.40f, 19.97f); lineTo(6.20f, 20.33f); lineTo(6.60f, 20.40f);
            lineTo(7.80f, 20.34f); lineTo(9.00f, 19.96f); lineTo(9.80f, 19.31f); lineTo(10.35f, 18.60f);
            lineTo(10.66f, 17.80f); lineTo(10.78f, 17.00f); lineTo(10.76f, 16.20f); lineTo(10.68f, 15.80f);
            lineTo(10.33f, 15.00f); lineTo(9.19f, 13.80f); lineTo(9.50f, 13.40f); lineTo(9.80f, 13.21f);
            lineTo(10.20f, 13.09f); lineTo(10.60f, 13.24f); lineTo(13.80f, 15.13f); lineTo(14.20f, 15.29f);
            lineTo(16.60f, 16.73f); lineTo(17.00f, 16.90f); lineTo(19.00f, 18.05f); lineTo(19.40f, 18.36f);
            lineTo(19.80f, 18.23f); lineTo(20.30f, 17.40f); lineTo(20.43f, 17.00f); lineTo(20.20f, 16.76f);
            lineTo(12.60f, 12.39f); lineTo(12.31f, 12.20f); lineTo(12.31f, 11.80f); lineTo(20.20f, 7.25f);
            lineTo(20.43f, 7.00f); lineTo(20.30f, 6.60f); lineTo(19.80f, 5.76f); lineTo(19.40f, 5.64f);
            lineTo(19.00f, 5.95f); lineTo(17.00f, 7.11f); lineTo(16.60f, 7.27f); lineTo(11.40f, 10.32f);
            lineTo(10.20f, 10.91f); lineTo(9.80f, 10.79f); lineTo(9.50f, 10.60f); lineTo(9.18f, 10.20f);
            lineTo(10.33f, 9.00f); lineTo(10.66f, 8.20f); lineTo(10.78f, 7.40f); lineTo(10.75f, 6.60f);
            lineTo(10.34f, 5.40f); lineTo(9.80f, 4.77f); lineTo(9.00f, 4.08f); lineTo(7.80f, 3.66f);
            lineTo(7.40f, 3.60f); close();
            moveTo(6.20f, 5.66f); lineTo(5.69f, 6.20f); lineTo(5.46f, 7.00f); lineTo(5.45f, 7.40f);
            lineTo(5.72f, 8.20f); lineTo(6.20f, 8.73f); lineTo(7.00f, 9.00f); lineTo(7.40f, 9.00f);
            lineTo(8.20f, 8.64f); lineTo(8.66f, 8.20f); lineTo(8.94f, 7.40f); lineTo(8.94f, 7.00f);
            lineTo(8.74f, 6.20f); lineTo(8.20f, 5.66f); lineTo(7.40f, 5.40f); close();
            moveTo(6.20f, 15.24f); lineTo(5.67f, 15.80f); lineTo(5.56f, 16.20f); lineTo(5.49f, 17.00f);
            lineTo(5.72f, 17.80f); lineTo(6.20f, 18.26f); lineTo(6.60f, 18.43f); lineTo(7.40f, 18.54f);
            lineTo(8.20f, 18.28f); lineTo(8.68f, 17.80f); lineTo(8.96f, 17.00f); lineTo(8.97f, 16.60f);
            lineTo(8.75f, 15.80f); lineTo(8.20f, 15.22f); lineTo(7.80f, 15.06f); lineTo(7.40f, 15.00f);
            close();
        }
    }
    /** Player bottom-bar speed dial — 16x13.7 dp ink, render at 20 dp. */
    val NfSpeedIcon: ImageVector = nfVec("NfSpeedIcon") {
        nfTraced {
            moveTo(9.80f, 3.89f); lineTo(8.60f, 4.27f); lineTo(7.00f, 5.08f); lineTo(5.40f, 6.32f);
            lineTo(4.93f, 6.80f); lineTo(4.04f, 8.00f); lineTo(3.21f, 9.60f); lineTo(2.89f, 10.40f);
            lineTo(2.47f, 12.40f); lineTo(2.46f, 14.40f); lineTo(2.83f, 16.40f); lineTo(3.27f, 17.60f);
            lineTo(3.54f, 18.00f); lineTo(3.68f, 18.40f); lineTo(4.43f, 19.60f); lineTo(5.00f, 20.24f);
            lineTo(5.40f, 20.31f); lineTo(6.22f, 19.60f); lineTo(6.42f, 19.20f); lineTo(5.33f, 17.60f);
            lineTo(4.92f, 16.80f); lineTo(4.42f, 15.20f); lineTo(4.31f, 13.60f); lineTo(4.41f, 12.00f);
            lineTo(4.86f, 10.40f); lineTo(5.14f, 10.00f); lineTo(5.27f, 9.60f); lineTo(6.06f, 8.40f);
            lineTo(6.76f, 7.60f); lineTo(7.80f, 6.69f); lineTo(9.40f, 5.85f); lineTo(11.00f, 5.47f);
            lineTo(12.20f, 5.41f); lineTo(13.00f, 5.47f); lineTo(14.60f, 5.85f); lineTo(15.40f, 6.23f);
            lineTo(16.60f, 7.02f); lineTo(17.40f, 7.77f); lineTo(17.94f, 8.40f); lineTo(18.72f, 9.60f);
            lineTo(18.86f, 10.00f); lineTo(19.13f, 10.40f); lineTo(19.59f, 12.00f); lineTo(19.70f, 13.60f);
            lineTo(19.58f, 15.20f); lineTo(19.07f, 16.80f); lineTo(18.41f, 18.00f); lineTo(17.57f, 19.20f);
            lineTo(17.77f, 19.60f); lineTo(18.60f, 20.32f); lineTo(19.00f, 20.22f); lineTo(19.55f, 19.60f);
            lineTo(20.70f, 17.60f); lineTo(21.15f, 16.40f); lineTo(21.53f, 14.40f); lineTo(21.53f, 12.80f);
            lineTo(21.18f, 10.80f); lineTo(20.77f, 9.60f); lineTo(19.96f, 8.00f); lineTo(19.07f, 6.80f);
            lineTo(18.60f, 6.33f); lineTo(17.00f, 5.09f); lineTo(15.40f, 4.27f); lineTo(14.20f, 3.89f);
            lineTo(12.20f, 3.63f); close();
            moveTo(14.60f, 9.53f); lineTo(13.00f, 11.07f); lineTo(12.20f, 11.00f); lineTo(11.40f, 11.04f);
            lineTo(10.60f, 11.44f); lineTo(10.02f, 12.00f); lineTo(9.64f, 12.80f); lineTo(9.65f, 14.00f);
            lineTo(10.01f, 14.80f); lineTo(10.60f, 15.33f); lineTo(11.40f, 15.70f); lineTo(11.80f, 15.78f);
            lineTo(12.60f, 15.75f); lineTo(13.40f, 15.35f); lineTo(13.94f, 14.80f); lineTo(14.34f, 14.00f);
            lineTo(14.34f, 12.40f); lineTo(15.89f, 10.80f); lineTo(16.10f, 10.40f); lineTo(15.80f, 9.98f);
            lineTo(15.00f, 9.33f); close();
        }
    }
    /** Player bottom-bar episodes stacked cards — 16x13 dp ink, render at 20 dp. */
    val NfEpisodesIcon: ImageVector = nfVec("NfEpisodesIcon") {
        nfTraced {
            moveTo(9.80f, 4.20f); lineTo(9.60f, 4.40f); lineTo(9.60f, 5.60f); lineTo(9.80f, 6.00f);
            lineTo(19.40f, 6.00f); lineTo(19.80f, 6.40f); lineTo(19.80f, 12.40f); lineTo(20.20f, 12.60f);
            lineTo(21.40f, 12.60f); lineTo(21.60f, 12.40f); lineTo(21.56f, 5.60f); lineTo(21.45f, 5.20f);
            lineTo(21.17f, 4.80f); lineTo(20.60f, 4.32f); lineTo(19.80f, 4.20f); close();
            moveTo(6.20f, 7.80f); lineTo(6.00f, 8.00f); lineTo(6.00f, 9.20f); lineTo(6.20f, 9.60f);
            lineTo(15.80f, 9.60f); lineTo(16.20f, 10.00f); lineTo(16.20f, 16.00f); lineTo(16.60f, 16.20f);
            lineTo(17.80f, 16.20f); lineTo(18.00f, 16.00f); lineTo(17.96f, 9.20f); lineTo(17.85f, 8.80f);
            lineTo(17.57f, 8.40f); lineTo(17.00f, 7.92f); lineTo(16.20f, 7.80f); close();
            moveTo(3.00f, 11.44f); lineTo(2.60f, 11.73f); lineTo(2.43f, 12.00f); lineTo(2.40f, 12.40f);
            lineTo(2.40f, 18.80f); lineTo(2.43f, 19.20f); lineTo(2.74f, 19.60f); lineTo(3.00f, 19.76f);
            lineTo(3.40f, 19.80f); lineTo(13.40f, 19.80f); lineTo(13.80f, 19.79f); lineTo(14.20f, 19.47f);
            lineTo(14.38f, 19.20f); lineTo(14.40f, 18.80f); lineTo(14.40f, 12.40f); lineTo(14.37f, 12.00f);
            lineTo(14.09f, 11.60f); lineTo(13.80f, 11.41f); lineTo(13.40f, 11.40f); close();
            moveTo(4.60f, 13.20f); lineTo(4.20f, 13.60f); lineTo(4.20f, 17.60f); lineTo(4.60f, 18.00f);
            lineTo(12.20f, 18.00f); lineTo(12.60f, 17.60f); lineTo(12.60f, 13.60f); lineTo(12.20f, 13.20f);
            close();
        }
    }
    /** Player bottom-bar audio & subtitles bubble — 16x14.7 dp ink, render at 20 dp. */
    val NfSubtitlesIcon: ImageVector = nfVec("NfSubtitlesIcon") {
        nfTraced {
            moveTo(3.00f, 3.26f); lineTo(2.46f, 3.80f); lineTo(2.40f, 4.20f); lineTo(2.40f, 16.60f);
            lineTo(2.46f, 17.00f); lineTo(3.00f, 17.54f); lineTo(3.40f, 17.60f); lineTo(10.60f, 17.62f);
            lineTo(15.00f, 20.03f); lineTo(15.40f, 20.31f); lineTo(15.80f, 20.45f); lineTo(16.20f, 20.74f);
            lineTo(16.60f, 20.86f); lineTo(17.00f, 20.85f); lineTo(17.49f, 20.60f); lineTo(17.63f, 20.20f);
            lineTo(17.67f, 17.80f); lineTo(17.80f, 17.67f); lineTo(18.20f, 17.60f); lineTo(20.60f, 17.60f);
            lineTo(21.00f, 17.53f); lineTo(21.54f, 17.00f); lineTo(21.60f, 16.60f); lineTo(21.60f, 4.20f);
            lineTo(21.53f, 3.80f); lineTo(21.00f, 3.27f); lineTo(20.60f, 3.20f); lineTo(3.40f, 3.20f); close();
            moveTo(4.60f, 5.00f); lineTo(4.20f, 5.40f); lineTo(4.20f, 15.40f); lineTo(4.60f, 15.80f);
            lineTo(11.00f, 15.82f); lineTo(13.00f, 16.85f); lineTo(13.40f, 17.14f); lineTo(13.80f, 17.29f);
            lineTo(15.40f, 18.24f); lineTo(15.80f, 18.34f); lineTo(15.93f, 18.20f); lineTo(15.93f, 16.20f);
            lineTo(16.20f, 15.80f); lineTo(19.40f, 15.80f); lineTo(19.80f, 15.40f); lineTo(19.80f, 5.40f);
            lineTo(19.40f, 5.00f); close();
            moveTo(6.20f, 8.00f); lineTo(6.00f, 8.20f); lineTo(6.00f, 9.40f); lineTo(6.20f, 9.80f);
            lineTo(9.40f, 9.80f); lineTo(9.60f, 9.40f); lineTo(9.60f, 8.20f); lineTo(9.40f, 8.00f); close();
            moveTo(11.00f, 8.00f); lineTo(10.80f, 8.20f); lineTo(10.80f, 9.40f); lineTo(11.00f, 9.80f);
            lineTo(17.80f, 9.80f); lineTo(18.00f, 9.40f); lineTo(18.00f, 8.20f); lineTo(17.80f, 8.00f);
            close();
            moveTo(6.20f, 11.00f); lineTo(6.00f, 11.40f); lineTo(6.00f, 12.60f); lineTo(6.20f, 12.80f);
            lineTo(13.00f, 12.80f); lineTo(13.20f, 12.60f); lineTo(13.20f, 11.40f); lineTo(13.00f, 11.00f);
            close();
            moveTo(14.60f, 11.00f); lineTo(14.40f, 11.40f); lineTo(14.40f, 12.60f); lineTo(14.60f, 12.80f);
            lineTo(17.80f, 12.80f); lineTo(18.00f, 12.60f); lineTo(18.00f, 11.40f); lineTo(17.80f, 11.00f);
            close();
        }
    }
    /** Player bottom-bar next episode play+bar — 14x12 dp ink, render at 20 dp. */
    val NfNextEpIcon: ImageVector = nfVec("NfNextEpIcon") {
        nfTraced {
            moveTo(18.60f, 5.00f); lineTo(18.60f, 19.00f); lineTo(19.00f, 19.20f); lineTo(20.20f, 19.20f);
            lineTo(20.40f, 19.00f); lineTo(20.40f, 5.00f); lineTo(20.20f, 4.80f); lineTo(19.00f, 4.80f);
            close();
            moveTo(4.20f, 5.60f); lineTo(3.70f, 6.20f); lineTo(3.61f, 6.60f); lineTo(3.61f, 17.40f);
            lineTo(3.70f, 17.80f); lineTo(4.20f, 18.37f); lineTo(5.00f, 18.60f); lineTo(5.80f, 18.30f);
            lineTo(11.80f, 14.47f); lineTo(13.40f, 13.54f); lineTo(14.12f, 13.00f); lineTo(14.44f, 12.60f);
            lineTo(14.60f, 12.20f); lineTo(14.60f, 11.80f); lineTo(14.44f, 11.40f); lineTo(14.20f, 11.08f);
            lineTo(13.40f, 10.46f); lineTo(11.80f, 9.53f); lineTo(5.80f, 5.70f); lineTo(5.00f, 5.45f);
            lineTo(4.60f, 5.44f); close();
            moveTo(5.40f, 8.19f); lineTo(5.40f, 15.80f); lineTo(5.80f, 16.12f); lineTo(6.20f, 15.93f);
            lineTo(7.80f, 14.86f); lineTo(9.40f, 13.92f); lineTo(11.80f, 12.39f); lineTo(12.06f, 12.20f);
            lineTo(12.06f, 11.80f); lineTo(9.40f, 10.08f); lineTo(7.80f, 9.14f); lineTo(6.20f, 8.07f);
            lineTo(5.80f, 7.88f); close();
        }
    }
    /**
     * Hold-to-speed-up mark shown beside "1.5x" at the top centre of the real
     * player while a press-hold is active: two solid right-pointing triangles
     * with rounded corners, 44 x 34 px = 14.67 x 11.33 dp ink at 3 px/dp
     * (each triangle 8 dp wide, the second shifted 6.67 dp, 1 dp corner
     * radius). Ink sits in the 24 unit box at x 4.67..19.34, y 6.33..17.67 so
     * rendering the 24 dp vector lands the measured ink bounds.
     */
    val NfHoldForward: ImageVector = nfVec("NfHoldForward") {
        val top = 5.96f
        val bot = 18.04f
        val mid = 12f
        fun tri(tX: Float): PathBuilder.() -> Unit = {
            val ax = tX + 8f
            moveTo(tX, top + 1f)
            quadTo(tX, top, tX + 0.82f, top + 0.58f)
            lineTo(ax - 0.82f, mid - 0.58f)
            quadTo(ax, mid, ax - 0.82f, mid + 0.58f)
            lineTo(tX + 0.82f, bot - 0.58f)
            quadTo(tX, bot, tX, bot - 1f)
            close()
        }
        nfTraced(tri(4.67f))
        nfTraced(tri(11.34f))
    }
}

private fun nfVec(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

private fun ImageVector.Builder.nfTraced(p: PathBuilder.() -> Unit) {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = p)
}
