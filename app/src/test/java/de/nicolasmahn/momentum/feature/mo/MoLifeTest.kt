package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.feature.mo.acts.MoActBook
import de.nicolasmahn.momentum.feature.mo.acts.MoScene
import de.nicolasmahn.momentum.feature.mo.acts.MoVariant
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tap may come at any moment of any act, so what it does to him must never stay and never get out of hand. */
class MoLifeTest {
    private val body = MoBodies.of(MoBodyKind.Tall)
    private val finger = Offset(CENTRE + 30f, 300f)
    private val hisWay = MoPose(leftEye = MoEye(open = 0.7f), rightEye = MoEye(open = 0.7f), brows = MoBrows(MoBrowKind.Worried), mouth = MoMouth.Pout)

    @Test
    fun aMomentAfterATapHeIsBackAtWhatHeWasDoing() {
        for (spot in MoSpotTouched.entries) for (manner in MoManner.entries) {
            val life = MoLife(seed = 3)
            life.tap(spot, manner, finger, MoBodyKind.Tall)
            life.live(10f)
            val after = life.felt(hisWay, body)
            assertEquals("$spot, $manner", hisWay, after.copy(squash = 0f, tilt = 0f, sway = 0f, shake = 0f))
            assertTrue("$spot, $manner: $after", abs(after.squash) < 0.001f && abs(after.tilt) < 0.01f && abs(after.sway) < 0.05f && abs(after.shake) < 0.01f)
            assertEquals("$spot, $manner", 0f, life.heat, 0.001f)
        }
    }

    @Test
    fun aHailOfTapsNeverThrowsHimAbout() {
        for (spot in MoSpotTouched.entries) for (manner in MoManner.entries) {
            val life = MoLife(seed = 5)
            repeat(80) { tap ->
                life.tap(spot, manner, finger, MoBodyKind.Tall)
                repeat(3 + tap % 5) {
                    life.pass(FRAME, pace = 1f)
                    val felt = life.felt(MoPose(), body)
                    assertTrue("$spot, $manner: $felt", abs(felt.squash) < 0.25f && abs(felt.tilt) < 9f && abs(felt.sway) < 60f && abs(felt.shake) < 3f)
                    assertTrue("$spot, $manner", life.felt(MoTempers.Calm).tall in 0.4f * MoTempers.Calm.tall..1.3f * MoTempers.Calm.tall)
                }
            }
        }
    }

    @Test
    fun aMouthThatIsAtSomethingGoesOnWithIt() {
        for (manner in MoManner.entries) for (mouth in listOf(MoMouth.Hidden, MoMouth.Whistle, MoMouth.Beam, MoMouth.Chew(), MoMouth.Oh(5f), MoMouth.Yawn())) {
            val life = MoLife(seed = 3)
            life.tap(MoSpotTouched.Belly, manner, finger, MoBodyKind.Tall)
            repeat(120) {
                life.pass(FRAME, pace = 1f)
                assertEquals(mouth, life.felt(MoPose(mouth = mouth), body).mouth)
            }
        }
    }

    @Test
    fun anEyeUnderHisHandStaysShut() {
        val shut = MoEye(shape = MoEyeShape.Shut)
        val hiding = MoPose(leftEye = shut, armsInFront = true).let { it.copy(leftArm = MoArm(it.reachTo(Offset(body.leftEyeX, body.eyeY), side = -1f, body))) }
        for (manner in MoManner.entries) {
            val life = MoLife(seed = 3)
            life.tap(MoSpotTouched.Belly, manner, finger, MoBodyKind.Tall)
            repeat(120) {
                life.pass(FRAME, pace = 1f)
                assertEquals("$manner", shut, life.felt(hiding, body).leftEye)
            }
        }
    }

    @Test
    fun aRowOfQuickTapsMakesHimDizzyAndASlowOneDoesNot() {
        fun eyesAfter(taps: Int, apart: Float): MoEyeShape {
            val life = MoLife(seed = 3)
            repeat(taps) {
                life.live(apart)
                life.tap(MoSpotTouched.Belly, MoManner.Ticklish, finger, MoBodyKind.Tall)
            }
            life.live(0.5f)
            return life.felt(MoPose(), body).leftEye.shape
        }
        assertEquals(MoEyeShape.Spiral, eyesAfter(taps = 9, apart = 0.2f))
        assertNotEquals(MoEyeShape.Spiral, eyesAfter(taps = 9, apart = 3f))
    }

    @Test
    fun hisFireBurnsOnThroughATapAndNeverBackwards() {
        val life = MoLife(seed = 3)
        life.live(4f)
        val before = life.burnt
        life.tap(MoSpotTouched.Flame, MoManner.Ticklish, finger, MoBodyKind.Tall)
        assertEquals(before, life.burnt, 0f)
        life.live(1f)
        assertTrue(life.burnt - before in 1f..1.6f)
    }

    @Test
    fun heTakesATapTheWayHeIs() {
        fun manner(look: MoLook) = look.mannerIn(look.poseAt(0f))
        assertEquals(MoManner.Ticklish, manner(MoLook(MoState.Blazing)))
        assertEquals(MoManner.Low, manner(MoLook(MoState.Dimming)))
        assertEquals(MoManner.Cold, manner(MoLook(MoState.Cold)))
        assertEquals(MoManner.Husk, manner(MoLook(MoState.Husk)))
        assertEquals(MoManner.Angry, manner(MoLook(MoState.Steady, angry = true)))
        fun manner(id: String, t: Float = 0f) = MoLook(MoState.Steady, scene = MoScene(MoActBook.first { it.id == id }, MoVariant.Plain)).let { it.mannerIn(it.poseAt(t)) }
        assertEquals(MoManner.Asleep, manner("sleepy_snore_bubble"))
        assertEquals(MoManner.Scared, manner("scared_draught"))
        // His streak dies tonight, and the task it hangs on is overdue: he acts out that he is scared, so he is.
        val inFear = MoLook(MoState.Steady, angry = true, scene = MoScene(MoActBook.first { it.id == "scared_draught" }, MoVariant.Plain))
        assertEquals(MoManner.Scared, manner(inFear))
        // He looks puzzled for a moment there, and is as cross as before.
        assertEquals(MoManner.Angry, manner("angry_service_bell", t = 1f))
        for (state in MoState.entries) assertEquals(MoManner.Frozen, manner(MoLook(state, frozen = true)))
    }

    @Test
    fun aFingerFindsWhatItPointsAtHoweverHeStandsAndLooks() {
        val look = MoLook(MoState.Steady)
        for (pose in listOf(MoPose(), MoPose(tilt = 12f), MoPose(facing = 24f), MoPose(facing = -24f, tilt = -8f), MoPose(squash = -0.2f), MoPose(offset = Offset(30f, -40f)))) {
            fun touched(at: Offset) = look.spotAt(pose.toWorld(at, body), pose).first
            fun eye(x: Float) = body.seen(Offset(x, body.eyeY), body.eyeRadius, pose.facing, pose.nod).at
            assertEquals("$pose", MoSpotTouched.LeftEye, touched(eye(body.leftEyeX)))
            assertEquals("$pose", MoSpotTouched.RightEye, touched(eye(body.rightEyeX)))
            assertEquals("$pose", MoSpotTouched.Belly, touched(Offset(CENTRE, body.mouth.y + 26f)))
            assertEquals("$pose", MoSpotTouched.Flame, touched(Offset(CENTRE, body.top + 45f)))
            assertEquals("$pose", MoSpotTouched.Feet, touched(Offset(CENTRE + 30f, FEET - 10f)))
            assertEquals("$pose", MoSpotTouched.Beside, touched(Offset(CENTRE + 150f, body.eyeY)))
        }
    }

    @Test
    fun hisFlameIsHisAsHighAsItStands() {
        val overHisHead = Offset(CENTRE, body.top - 35f)
        assertEquals(MoSpotTouched.Beside, MoLook(MoState.Steady).spotAt(overHisHead, MoPose()).first)
        assertEquals(MoSpotTouched.Flame, MoLook(MoState.Steady).spotAt(overHisHead, MoPose(temper = MoTempers.Proud.copy(tall = 1.45f))).first)
    }

    private fun MoLife.live(seconds: Float) = repeat((seconds / FRAME).toInt()) { pass(FRAME, pace = 1f) }

    private companion object {
        const val FRAME = 1f / 60f
    }
}
