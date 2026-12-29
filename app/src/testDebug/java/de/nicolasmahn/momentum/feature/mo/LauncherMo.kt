package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset

/** The launch film ends on the same frame the launcher and the splash screen use. */
internal object LauncherMo {
    const val MIDDLE = 238f

    /** One tall flame with a small one on either side, and nothing that has let go of him. */
    const val MOMENT = 8.3f

    fun body(tucked: Float = 1f) = MoBodies.Tall.run {
        MoBody(
            kind, top, pivot, eyeY, leftEyeX, rightEyeX, eyeRadius, mouth, shoulderY, shoulderHalf = mix(shoulderHalf, 40f, tucked),
            legTop, bottom, leftLegX, rightLegX, leftFootX, rightFootX, defaultPalette,
        )
    }

    val pose = MoPose(legs = MoLeg(lift = 60f).both(), blinks = false).arms(MoArm(Offset(-20f, -30f), bend = 0f, inFront = false))
}
