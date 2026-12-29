package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset

/** Framing for the launcher, splash screen and promotional art. */
internal object LauncherMo {
    const val MIDDLE = 238f

    /** One tall flame with a small one on either side, and nothing that has let go of him. */
    const val MOMENT = 9.65f

    fun body() = MoBodies.Tall.run {
        MoBody(
            kind, top, pivot, eyeY, leftEyeX, rightEyeX, eyeRadius, mouth, shoulderY, shoulderHalf = 40f,
            legTop, bottom, leftLegX, rightLegX, leftFootX, rightFootX, defaultPalette,
        )
    }

    val pose = MoPose(legs = MoLeg(lift = 60f).both(), blinks = false).arms(MoArm(Offset(-20f, -30f), bend = 0f, inFront = false))
}
