package de.nicolasmahn.momentum.feature.mo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import de.nicolasmahn.momentum.domain.mo.moHash
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * His fire. He is three flames inside each other, and each of them is balls with a skin stretched over them: a round body,
 * one tall flame that is always there, and small ones that are born round him, let go of their tips and are gone. From any
 * side a ball is a circle and the skin over many is an outline, so a flame is one path, and where the balls are follows from
 * the time and a seed alone. It never comes round: one can look at him for an hour. MoLight.kt lays the light into these outlines.
 */

/** A ball of his body: x to the viewer's right of his middle, y away from the viewer, z up from the floor. */
internal class MoBall(val x: Float, val y: Float, val z: Float, val r: Float)

/** One of the flames he is made of: its round body, and the measures of what stands on it. */
internal class MoFlame(
    val low: MoBall,
    val high: MoBall,
    /** His tall flame: the height of its foot over the floor, its length, and how broad it is there. */
    val crestFoot: Float,
    val crest: Float,
    val crestBroad: Float,
    /** The radius of its round tip. */
    val crestTip: Float,
    /** How much of what a temper bends his tall flame by is its own: what is inside him droops less, and stays inside him. */
    val droops: Float = 1f,
    /** The small flames: how far from his middle they are born, how high over the floor, how long and how broad they grow. */
    val lickOut: Float = 0f,
    val lickFoot: Float = 0f,
    val lick: Float = 0f,
    val lickBroad: Float = 0f,
    /** How softly a small flame joins him. */
    val melt: Float = 0f,
    /** How many seconds it is behind the flame around it. */
    val late: Float = 0f,
) {
    /** Half of how wide his round body is at the height [z] over the floor. */
    fun halfWidthAt(z: Float): Float {
        val slope = (low.r - high.r) / (high.z - low.z)
        // The ball between its two whose edge the skin touches at that height.
        val at = ((z - slope * low.r - slope * slope * low.z) / (1f - slope * slope)).coerceIn(low.z, high.z)
        val r = low.r - slope * (at - low.z)
        return sqrt((r * r - (z - at) * (z - at)).coerceAtLeast(1f))
    }
}

/** His flames from the outside in: red, orange and yellow while he burns, and one of coal once he is out. */
internal fun flamesOf(kind: MoBodyKind): List<MoFlame> = when (kind) {
    MoBodyKind.Tall -> TALL
    MoBodyKind.Low -> LOW
    MoBodyKind.Droplet -> COAL
    MoBodyKind.Husk -> HUSK
}

// The inner flames lie a little towards his face, so it stands on yellow from half a side too.
private val TALL = listOf(
    MoFlame(MoBall(0f, -3f, 138f, 107f), MoBall(0f, -13f, 190f, 83f), 210f, 129f, 50f, 7.5f, 1f, 68f, 200f, 112f, 36f, 22f),
    MoFlame(MoBall(0f, -9f, 133f, 86.5f), MoBall(0f, -16f, 178f, 65f), 184f, 112f, 42f, 6.3f, 0.85f, 54f, 176f, 92f, 28f, 17f, late = 0.10f),
    MoFlame(MoBall(-1f, -14f, 126f, 65.5f), MoBall(-1f, -20f, 158f, 45f), 158f, 86f, 37f, 5.6f, 0.65f, 33f, 150f, 62f, 20f, 12f, late = 0.20f),
)
private val LOW = listOf(
    MoFlame(MoBall(0f, -3f, 131f, 101.5f), MoBall(0f, -10f, 172f, 69f), 179f, 124f, 60f, 6.8f, 1f, 60f, 176f, 70f, 28f, 20f),
    MoFlame(MoBall(0f, -9f, 125f, 80f), MoBall(0f, -14f, 162f, 56f), 162f, 84f, 42f, 7f, 0.4f, 46f, 156f, 56f, 22f, 15f, late = 0.12f),
    MoFlame(MoBall(0f, -14f, 116f, 60f), MoBall(0f, -18f, 143f, 40f), 138f, 78f, 32f, 6f, 0.3f, 28f, 132f, 38f, 16f, 11f, late = 0.24f),
)
private val COAL = listOf(MoFlame(MoBall(0f, 0f, 113f, 90f), MoBall(0f, 0f, 158f, 57f), 183f, 98f, 41f, 7.2f))
private val HUSK = listOf(MoFlame(MoBall(1f, 0f, 97f, 77f), MoBall(2f, 0f, 134f, 56f), 150f, 74f, 32f, 9.5f))

/**
 * Where all of his fire is at one moment, and the outline of each flame.
 *
 * It keeps its arrays and paths from frame to frame, because he is drawn sixty times a second for minutes. [here] gives each
 * thread its own, for the widget is drawn beside the screen.
 */
internal class MoFlames private constructor() {
    private val skins = List(MOST_FLAMES) { Skin() }
    private val outlines = List(MOST_FLAMES) { MoOutline() }

    /** How many flames he has now. */
    var count = 0
        private set

    /** A little inside the highest place of his tall flame, which is its end, or its bend once it hangs over: where something can lie on him. */
    var tip = Offset.Zero
        private set

    /** The very end of his tall flame, wherever it hangs. */
    val tipEnd: Offset get() = Offset(crest[3 * (CREST_BALLS - 1)], crest[3 * (CREST_BALLS - 1) + 1])

    /** The balls of his outermost tall flame, from its foot to its tip, as x, y and radius. */
    val crest = FloatArray(3 * CREST_BALLS)

    /** The same of the tall flame that was made last, which goes around the next one. */
    private val around = FloatArray(3 * CREST_BALLS)

    /** How much of its length each small flame has room for. */
    private val rooms = FloatArray(PLACES)

    /** Where each small flame has gone out of the way of the others. */
    private val ways = List(PLACES) { Way() }

    /** What moves his tall flame, and the small ones a moment later. */
    private val air = Air()
    private val airBelow = Air()

    /**
     * Lets his fire burn in [kind] with [temper] at [t], turned by [turn] radians to the viewer's right. [sway] and [flare] are
     * the pose's, and [placed] says where in his picture that pose, which leans and moves all of him, puts a spot of him.
     *
     * [burnt] is how long it has been burning, in seconds of its own, which run faster in a rage than in his sleep. At 0 he has
     * the shape he is known by, and from there every [seed] burns another way.
     */
    fun burn(
        kind: MoBodyKind,
        temper: MoTemper,
        t: Float,
        turn: Float = 0f,
        sway: Float = 0f,
        flare: Float = 0f,
        burnt: Float = t * temper.pace,
        seed: Int = 0,
        placed: (Offset) -> Offset = { it },
    ): MoFlames {
        val body = MoBodies.of(kind)
        val flames = flamesOf(kind)
        val time = REST + burnt
        // A hook that is blown back or pressed down lands on his head, so it gives way only a little.
        val hooked = hooked(temper)
        val blown = if (temper.hang > 0f) max(sway, -HOOK_GIVES) else min(sway, HOOK_GIVES)
        val view = View(cos(turn), sin(turn), body.pivot, body.pivot - body.top, mix(sway, blown, hooked), mix(flare, max(flare, -0.25f * HOOK_GIVES), hooked), placed)
        count = flames.size
        flames.forEachIndexed { index, flame ->
            val skin = skins[index]
            skin.clear()
            skin.begin(0f)
            view.add(skin, flame.low.x, flame.low.y, flame.low.z, flame.low.r)
            view.add(skin, flame.high.x, flame.high.y, flame.high.z, flame.high.r)
            skin.end()
            air.blow(time - flame.late, seed)
            crest(skin, flame, temper, air, t - flame.late, view)
            if (index > 0) skin.keepIn(around, flame, flames[index - 1])
            skin.end()
            skin.copyChain(1, around)
            if (index == 0) {
                around.copyInto(crest)
                tip = highest()
            }
            airBelow.blow(time - flame.late - 0.12f, seed)
            for (number in 0 until PLACES) lick(index, flame, number, temper, time - flame.late, seed, view)
            // An inner flame goes where the one around it goes, or it would look out of it.
            if (index == 0) skin.spread(ways, view)
            skin.follow(ways)
            if (index > 0) skin.stayUnder(skins[index - 1])
            // A flame that has let go carries a smaller one of the next colour inside it.
            if (index == 1) skins[0].dropInto(skin)
            skin.outline(outlines[index])
        }
        return this
    }

    /** Where his tall flame is highest. It glides from ball to ball as the flame bends, for things lie there. */
    private fun highest(): Offset {
        fun top(ball: Int) = crest[3 * ball + 1] - crest[3 * ball + 2]
        var highest = top(0)
        for (ball in 1 until CREST_BALLS) highest = min(highest, top(ball))
        var x = 0f
        var y = 0f
        var all = 0f
        for (ball in 0 until CREST_BALLS) {
            val share = exp((highest - top(ball)) / 3f)
            x += share * crest[3 * ball]
            y += share * top(ball)
            all += share
        }
        return Offset(x / all, y / all + TIP_LIES_IN)
    }

    /** Small flame [number] of flame [index] at its moment: it is born, grows, lets go of its tip, sinks into him and is gone. */
    private fun lick(index: Int, flame: MoFlame, number: Int, temper: MoTemper, t: Float, seed: Int, view: View) {
        val skin = skins[index]
        val place = LICKS[number]
        // Some live long and some do not, but none of them ever grows younger.
        val age = t * LIVES + place.first + LIVES_DIFFER * wander(seed, 20 + number, (t + flame.late - REST) / 3.7f)
        val life = floor(age).toInt()
        val s = age - life
        // Those he shows at rest are the same in every fire, and what comes after them is new.
        val isNew = life > floor(REST * LIVES + place.first).toInt()
        fun luck(salt: Int) = if (isNew) chance(seed, 40 + 10 * number + salt, life) else atRest(number, life, salt)
        val grows = if (isNew) 0.86f + 0.24f * luck(4) else 1f
        val size = place.size * grows * (temper.tongues - number).coerceIn(0f, 1f)
        if (size == 0f) return
        val angle = place.angle + luck(0) * if (isNew) 0.23f else 0.157f
        val wayX = cos(angle)
        val wayY = sin(angle)
        val grown = ease(s / 0.5f)
        val gone = ease((s - 0.56f) / 0.36f)
        // It sinks into him before it gets thin: a thin end is a spike and no flame.
        val thick = size * flame.lickBroad * (0.45f + 0.55f * grown) * sqrt(1f - gone)
        val side = airBelow.lean(0.75f)
        val across = 0.12f * luck(3)
        // What stands before him or behind him does not melt into his edge, for it is not at it.
        val depth = wayX * view.sin + wayY * view.cos
        var x = wayX * (flame.lickOut - 13f * s)
        var y = wayY * (flame.lickOut - 13f * s) - 10f
        var z = flame.lickFoot + 26f * s
        val behind = ((depth - BEHIND) / (1f - BEHIND)).coerceAtLeast(0f)
        // However wild he gets, what stands behind him does not grow past his tall flame.
        val high = min(temper.lick, 1f) + max(temper.lick - 1f, 0f) * (1f - behind)
        val long = size * flame.lick * high * (1f + 0.14f * luck(1)) * (1f + 0.16f * airBelow.gust)
        // The flames inside it come after it and still stand there when it is gone, so its room is found first.
        if (index == 0) rooms[number] = view.room(x, y, z, x + 0.6f * long * sin(side), z + long)
        if (thick < 0.5f) return
        val step = long * rooms[number] * grown * (1f - 0.9f * gone) / (LICK_BALLS - 1)
        skin.begin(flame.melt * (1f - abs(depth) / BEHIND).coerceIn(0.1f, 1f), number, behind)
        for (i in 0 until LICK_BALLS) {
            val u = i / (LICK_BALLS - 1f)
            if (i > 0) {
                // Out from his side, up along him, and its tip curls away.
                val out = 0.34f - 2f * u * (1f - u) + 0.12f * luck(2)
                val toX = wayX * sin(out) - wayY * across + sin(side * u)
                val toY = wayY * sin(out) + wayX * across
                val toZ = cos(out)
                val far = step / sqrt(toX * toX + toY * toY + toZ * toZ)
                x += toX * far
                y += toY * far
                z += toZ * far
            }
            view.add(skin, x, y, z, thick * (1f - 0.73f * u.pow(temper.plump)))
        }
        skin.end()

        if (index > 0 || s <= 0.5f || place.size < 0.9f) return
        // It has burnt up by the time the flame it came from is gone.
        val risen = (s - 0.5f) / 0.41f
        if (risen >= 1f) return
        x += 5f * sin(6f * risen + luck(0))
        z += (50f * risen * place.size + 26f * gone) * temper.lick
        // A low fire does not throw it clear of him, and a tip that only peeps out of him is a thorn.
        val thrown = ease((temper.lick - 0.52f) / 0.08f)
        val r = size * thrown * 0.36f * flame.lickBroad * ease(risen / 0.16f) * sqrt(1f - risen) * view.left(x, y, z)
        if (r < 0.4f) return
        skin.begin(9f, number)
        view.add(skin, x, y, z, r)
        view.add(skin, x, y, z + 2f * r, 0.42f * r)
        skin.end(isLoose = true)
    }

    /** Where the last bit of his tall flame is, drawn in by [inset]. It reaches past his edge, which cuts it off. */
    fun end(inset: Float): Path {
        val last = 3 * (CREST_BALLS - 1)
        end.rewind()
        end.addOval(Rect(Offset(crest[last], crest[last + 1]), crest[last + 2] + 2.5f - inset))
        return end
    }

    private val end = Path()

    /** The outline of his flame number [index], counted from the outside. It is good until the next [burn] on this thread. */
    fun outline(index: Int): MoOutline = outlines[index]

    companion object {
        /** How many places round him small flames can stand in. */
        const val PLACES = 7

        private val his = object : ThreadLocal<MoFlames>() {
            override fun initialValue() = MoFlames()
        }
        private val others = object : ThreadLocal<MoFlames>() {
            override fun initialValue() = MoFlames()
        }

        /** The flames of this thread. */
        fun here(): MoFlames = checkNotNull(his.get())

        /** Flames for somebody beside him, who may burn while his own are still being drawn. */
        fun besideHim(): MoFlames = checkNotNull(others.get())
    }
}

/**
 * The outline of flame [flame] of his at rest, with every place of it where [put] puts it: for a statue, a shadow or a coin
 * that is meant to be him. Drawn after his fire, such a thing cannot go on showing somebody he no longer is.
 */
internal fun MoBodyKind.likeness(flame: Int = 0, put: (Offset) -> Offset = { it }): Path {
    val spots = Likenesses.getOrPut(this) {
        val fire = MoFlames.besideHim().burn(this, temperOf(this, MoPose()), t = 0f)
        List(fire.count) { index -> fire.outline(index).let { seen -> List(seen.spots - 1) { Offset(seen.edge[MoOutline.SPOT * it], seen.edge[MoOutline.SPOT * it + 1]) } } }
    }[flame]
    val pen = Pen()
    return Path().apply {
        for (spot in spots) put(spot).let { pen.to(this, it.x, it.y) }
        pen.close(this)
    }
}

private val Likenesses = ConcurrentHashMap<MoBodyKind, List<List<Offset>>>()

/** One flame of his as the viewer sees it: its [skin], what it takes to light its edge, and the small flames that stand behind it. */
internal class MoOutline {
    val skin = Path()

    /** The skin a hair's breadth further in. */
    val inside = Path()

    /** The flames that have let go of him. They rise from his sides and his back, so all of him stands before them. */
    val loose = Path()

    /** The spots his skin was drawn through, going round him, each as x, y, the way out of him (x, y), and how deep the shade of its edge reaches. */
    val edge = FloatArray(SPOT * MOST_SPOTS)
    var spots = 0
        private set

    /** Where in the [spots] his edge begins, and after it the edge of each hole in him. */
    val lines = IntArray(MOST_HOLES + 1)
    var holes = 0
        private set

    private val tongues = List(MoFlames.PLACES) { Path() }
    private val depths = FloatArray(MoFlames.PLACES)
    var behind = 0
        private set

    /** The small flame [index] of those [behind] him. */
    fun behind(index: Int): Path = tongues[index]

    /** How far back it stands, from 0 beside him to 1. */
    fun depth(index: Int): Float = depths[index]

    fun clear() {
        skin.rewind()
        inside.rewind()
        loose.rewind()
        behind = 0
        spots = 0
        holes = 0
    }

    fun beginHole() {
        lines[++holes] = spots
    }

    fun forgetHole() {
        spots = lines[holes--]
    }

    /** Leads the line that was begun last back to its first spot, and draws it. */
    fun close() {
        val start = lines[holes]
        edge.copyInto(edge, SPOT * spots, SPOT * start, SPOT * (start + 1))
        for (at in SPOT * start until SPOT * spots step SPOT) {
            skinPen.to(skin, edge[at], edge[at + 1])
            insidePen.to(inside, edge[at] - edge[at + 2] * HAIR, edge[at + 1] - edge[at + 3] * HAIR)
        }
        skinPen.close(skin)
        insidePen.close(inside)
        spots++
    }

    private val skinPen = Pen()
    private val insidePen = Pen()

    /** Whether one of the [spots] is closer to this place than [reach]. */
    fun isNear(x: Float, y: Float, reach: Float): Boolean {
        for (spot in 0 until spots) if (length(edge[SPOT * spot] - x, edge[SPOT * spot + 1] - y) < reach) return true
        return false
    }

    /** Whether the line that was begun last has come round to where it began. */
    fun isBackAtStart(x: Float, y: Float, reach: Float): Boolean {
        val start = SPOT * lines[holes]
        return length(edge[start] - x, edge[start + 1] - y) < reach
    }

    fun addSpot(x: Float, y: Float, outX: Float, outY: Float, shade: Float) {
        val at = SPOT * spots++
        edge[at] = x
        edge[at + 1] = y
        edge[at + 2] = outX
        edge[at + 3] = outY
        edge[at + 4] = shade
    }

    fun addBehind(depth: Float): Path {
        depths[behind] = depth
        return tongues[behind++].also { it.rewind() }
    }

    companion object {
        const val SPOT = 5
        const val MOST_SPOTS = 520
        const val MOST_HOLES = 2
        const val HAIR = 1.2f
    }
}

private const val MOST_FLAMES = 3
internal const val CREST_BALLS = 13

/** How far inside him his tip is said to be. */
private const val TIP_LIES_IN = 12f

/** The ball his tip hooks over after. */
private const val BEND = 9

/** How far inside the tall flame around it the edge of a tall flame stays. */
private const val LIES_IN = 4f

/** The same for a small flame, whose edge may come close to that of the one around it. */
private const val UNDER = 1f

/** How far a hook goes back towards his head, whatever blows at it. */
private const val HOOK_GIVES = 8f

/** How much of a hook his tall flame has, from 0 to 1. */
private fun hooked(temper: MoTemper): Float = ease((abs(temper.hang) - 0.35f) / 0.4f)

private const val LICK_BALLS = 6

/** Where in his fire he starts: the widget and every still picture show this moment, with his tip hooked to the right and a flame on either side. */
internal const val REST = 2f

private const val TAU = 2f * PI.toFloat()

/**
 * The air that moves his fire. It rolls to and fro at a pace of its own, now wider and now less, sooner or later than one
 * would think, and every few seconds a gust goes through him. No moment of it comes back.
 */
private class Air {
    /** How far each of the two ways he swings has come, in rounds, and how wide it is. */
    private var slow = 0f
    private var slowWide = 0f
    private var fast = 0f
    private var fastWide = 0f

    /** Which way it blows on the whole. */
    private var push = 0f

    /** The gust that goes through him now, from 0 to 1. */
    var gust = 0f
        private set

    /** How much longer his tall flame is than it is on average, as a share of it. */
    var breath = 0f
        private set

    fun blow(t: Float, seed: Int) {
        val burnt = t - REST
        fun wanders(salt: Int, seconds: Float) = wander(seed, salt, burnt / seconds)
        slow = (t + 0.5f * wanders(0, 2.9f)) / 3f
        slowWide = 1f + 0.26f * wanders(1, 2.1f) + 0.14f * wanders(2, 11f)
        fast = (t + 0.2f * wanders(3, 1.3f)) / 1.2f
        fastWide = 1f + 0.4f * wanders(4, 1.7f)
        breath = 0.07f * sin(TAU * ((t + 0.35f * wanders(5, 1.9f)) / 2f + 0.2f)) + 0.03f * sin(TAU * (t + 0.15f * wanders(6, 1.1f)) * 7f / 6f)

        val number = floor(burnt / GUST_EVERY).toInt()
        val since = burnt - GUST_EVERY * (number + 0.42f + 0.28f * chance(seed, 7, number))
        gust = if (burnt < 0f) 0f else ease(since / 0.35f) * (1f - ease((since - 0.35f) / 1.5f)) * (0.65f + 0.35f * chance(seed, 8, number))
        push = 0.07f * wanders(9, 3.3f) + 0.13f * gust * if (chance(seed, 10, number) > 0f) 1f else -1f
    }

    /** How far his fire leans at the share [u] of its height: the foot first and the tip last. */
    fun lean(u: Float): Float = u * (0.33f * slowWide * sin(TAU * (slow - 0.24f * u)) + 0.12f * fastWide * sin(TAU * (fast + 0.13f - 0.4f * u)) + push)

    private companion object {
        /** In seconds of his fire. The next one never begins before the last is over. */
        const val GUST_EVERY = 7f
    }
}

/** Him as the viewer sees him: turned, and swayed and drawn out as his pose has him. */
private class View(val cos: Float, val sin: Float, val pivot: Float, val reach: Float, val sway: Float, flare: Float, val placed: (Offset) -> Offset) {
    // His tall flame grows and shrinks by itself, and a flare on top of that has to end inside his picture.
    private val flare = if (flare > 0f) 0.8f * flare else flare

    fun add(skin: Skin, x: Float, y: Float, z: Float, r: Float) = skin.ball(across(x, y, z), down(z), r)

    /** The same for a ball of his hook, which reaches [x] and [y] past its bend: it stays as wide as it is from the front, a share of [hooked]. */
    fun addHook(skin: Skin, bendX: Float, bendY: Float, x: Float, y: Float, z: Float, r: Float, hooked: Float) =
        skin.ball(across(bendX + x, bendY + y, z) + hooked * (x - x * cos + y * sin), down(z), r)

    /** How much of its size a loose flame at this place still has: it burns up before it reaches the edge of his picture. */
    fun left(x: Float, y: Float, z: Float): Float = ((inside(x, y, z) - 10f) / 40f).coerceIn(0f, 1f)

    /** The share of its length for which a flame from here to a tip at [toX] and [toZ] has room in his picture. */
    fun room(x: Float, y: Float, z: Float, toX: Float, toZ: Float): Float {
        val tip = inside(toX, y, toZ)
        if (tip >= BEFORE_THE_EDGE) return 1f
        val foot = inside(x, y, z)
        return if (foot <= tip) 1f else ((foot - BEFORE_THE_EDGE) / (foot - tip)).coerceIn(0.3f, 1f)
    }

    /** How far a ball of him that is seen at ([x], [y]) may go to one [side] until it leaves his picture. */
    fun roomBeside(x: Float, y: Float, r: Float, side: Float): Float =
        (HALF_PICTURE - r - side * (placed(Offset(x, y)).x - CENTRE)).coerceAtLeast(0f)

    /** How far a place is inside his picture. */
    private fun inside(x: Float, y: Float, z: Float): Float {
        val spot = placed(Offset(across(x, y, z), down(z)))
        return min(HALF_PICTURE - abs(spot.x - CENTRE), spot.y)
    }

    private fun across(x: Float, y: Float, z: Float) = CENTRE + x * cos - y * sin + sway * pulled(z)

    private fun down(z: Float) = FEET - z - flare * pulled(z)

    /** How far the height [z] goes with his sway and his flare: nothing below his middle, all of it at his tip. */
    private fun pulled(z: Float): Float = ((pivot - FEET + z) / reach).coerceIn(0f, 1f).let { it * it }

    private companion object {
        /** From his middle to the edge of the picture where it is the tightest. */
        const val HALF_PICTURE = 160f
        const val BEFORE_THE_EDGE = 20f
    }
}

/** How fast he trembles, in radians a second: a little over three times. It keeps the time of the clock, so its strength may change at any moment. */
private const val FLUTTER = 21f

/** Begins his tall flame, for the caller to end. It is always there: it swings as a whole, and it is now longer, now shorter. */
private fun crest(skin: Skin, flame: MoFlame, temper: MoTemper, air: Air, seconds: Float, view: View) {
    val hang = temper.hang * flame.droops
    var x = -4f - 4f * hang
    var y = 4f
    var z = flame.crestFoot
    val breath = min(temper.swing, 1f) * (air.breath + 0.07f * air.gust) + 0.04f * temper.flutter * sin(FLUTTER * 0.7f * seconds)
    val flop = temper.flop * flame.droops
    val flopped = abs(flop)
    // One that lies over needs more of its length, to hang clear of him at his side.
    val wanted = flame.crest * temper.tall * (1f + breath) * (1f + 0.35f * flopped)
    val aside = mix(0.6f * sin(temper.swing * air.lean(0.75f) + 0.2f), 0.9f * flop, flopped)
    val long = wanted * view.room(x, y, z, x + aside * wanted, z + mix(1f, 0.3f, flopped) * wanted)
    // One that lies over stays full, or he has a quiff.
    val slim = max(0.77f * abs(hang), 0.45f * flopped)
    val hooked = hooked(temper)
    // At rest his tip hooks to the right, and once he lies over to the left, to the left.
    val curl = 0.95f * (1f - flopped) * (1f - 2f * ease(-flop / 0.4f))
    // A hook that trembles as well closes the gap under it.
    val trembling = 0.3f * temper.flutter * (1f - 0.7f * hooked)
    var before = 0f
    var bendX = 0f
    var bendY = 0f
    skin.begin(0.45f * flame.crestBroad)
    for (i in 0 until CREST_BALLS) {
        val u = crestShare(i / (CREST_BALLS - 1f))
        if (i > 0) {
            val step = (u - before) * long
            before = u
            val angle = temper.swing * air.lean(u) + trembling * u * sin(FLUTTER * seconds - 4f * u) + curl * (u - 0.42f) * u +
                hang * (0.6f * u + 1.45f * u * u * u * u * u * u) + flop * 1.2f * (ease(u / 0.4f) + u * u * u * u)
            x += sin(angle) * step
            y += 0.16f * (u - 0.35f) * step
            z += cos(angle) * step
        }
        // Only what is thin hangs.
        val tip = flame.crestTip * temper.plump
        val r = tip + (flame.crestBroad - tip) * (1f - u.pow(temper.plump)) * (1f - slim * u)
        if (i == BEND) {
            bendX = x
            bendY = y
        }
        if (i <= BEND) view.add(skin, x, y, z, r) else view.addHook(skin, bendX, bendY, x - bendX, y - bendY, z, r, hooked)
    }
}

/** How far along his tall flame the ball at [place] of the way through its balls is. They lie closer to each other towards his tip, where he bends the most. */
private fun crestShare(place: Float): Float = place * (1.4f - 0.4f * place)

/** The place for a [share] of its length: [crestShare] the other way round. */
private fun crestPlace(share: Float): Float = (1.4f - sqrt(1.96f - 1.6f * share)) / 0.8f

/** Where a small flame stands, in radians from his right side over his back, when in its life it is at first, and its size. */
private class Lick(degrees: Float, val first: Float, val size: Float) {
    val angle = degrees * PI.toFloat() / 180f
}

// The first two are on his left: when he dies down, his tall flame hangs over on his right.
private val LICKS = listOf(
    Lick(180f, 0.52f, 1f), Lick(126f, 0.12f, 0.8f), Lick(2f, 0.02f, 1f), Lick(54f, 0.60f, 0.8f),
    Lick(90f, 0.35f, 0.92f), Lick(-48f, 0.45f, 0.75f), Lick(-130f, 0.95f, 0.75f),
)

/** How many of them stand in one place after each other in a second. */
private const val LIVES = 1f / 3f

/** How far a life may be ahead of its time or behind it. More, and one would stand still or run backwards. */
private const val LIVES_DIFFER = 0.2f

/** What sets the small flames apart that he shows at rest. */
private fun atRest(place: Int, life: Int, salt: Int): Float = moHash((place * 31L + life) * 4 + salt).mod(2001) / 1000f - 1f

/** How far back a small flame stands, as a share of the way to his back, before it is seen behind him and not at his side. */
private const val BEHIND = 0.6f

/**
 * The balls of one flame as the viewer sees them, in chains: neighbours in a chain have a skin stretched over them, and the
 * chains melt into each other.
 */
private class Skin {
    private val x = FloatArray(MOST_BALLS)
    private val y = FloatArray(MOST_BALLS)
    private val r = FloatArray(MOST_BALLS)
    private var balls = 0

    // Of each chain: its first ball, how softly it melts into the others, and a circle around all of it.
    private val first = IntArray(MOST_CHAINS + 1)
    private val melts = FloatArray(MOST_CHAINS)
    private val aroundX = FloatArray(MOST_CHAINS)
    private val aroundY = FloatArray(MOST_CHAINS)
    private val aroundR = FloatArray(MOST_CHAINS)
    private val loose = BooleanArray(MOST_CHAINS)
    private val behind = FloatArray(MOST_CHAINS)
    private val number = IntArray(MOST_CHAINS)
    private val followed = BooleanArray(MOST_CHAINS)
    private var chains = 0

    /** How thick the flame is at the place whose distance was asked for last. */
    private var thick = 0f

    fun clear() {
        balls = 0
        chains = 0
    }

    /** Begins a chain. A small flame says its [number], and how far [behind] him it stands. */
    fun begin(melt: Float, number: Int = 0, behind: Float = 0f) {
        first[chains] = balls
        this.number[chains] = number
        followed[chains] = false
        melts[chains] = melt
        this.behind[chains] = behind
    }

    fun ball(atX: Float, atY: Float, radius: Float) {
        x[balls] = atX
        y[balls] = atY
        r[balls] = radius
        balls++
    }

    fun end(isLoose: Boolean = false) {
        val from = first[chains]
        val midX = (x[from] + x[balls - 1]) / 2f
        val midY = (y[from] + y[balls - 1]) / 2f
        var reach = 0f
        for (i in from until balls) reach = max(reach, length(x[i] - midX, y[i] - midY) + r[i])
        aroundX[chains] = midX
        aroundY[chains] = midY
        aroundR[chains] = reach
        loose[chains] = isLoose
        first[++chains] = balls
    }

    /**
     * Keeps [flame], the tall one that was begun last, inside the one [around] it, whose balls these are and whose measures are
     * [outer]. It burns as it likes, but where that one is at the same height at rest it gets no further from its middle than
     * its edge. Else it comes out at the inside of every bend.
     */
    fun keepIn(around: FloatArray, flame: MoFlame, outer: MoFlame) {
        for (i in first[chains] until balls) {
            val up = (flame.crestFoot + crestShare((i - first[chains]) / (CREST_BALLS - 1f)) * flame.crest - outer.crestFoot) / outer.crest
            if (up <= 0f) continue
            val at = crestPlace(up) * (CREST_BALLS - 1)
            val ball = at.toInt().coerceAtMost(CREST_BALLS - 2)
            fun there(part: Int) = mix(around[3 * ball + part], around[3 * ball + 3 + part], at - ball)
            val offX = x[i] - there(0)
            val offY = y[i] - there(1)
            r[i] = min(r[i], there(2) - LIES_IN)
            val far = length(offX, offY)
            val out = far - (there(2) - LIES_IN - r[i])
            if (out <= 0f) continue
            // Nearer to his body there is more of him around it than this flame.
            val back = out / far * ease(up / 0.2f)
            x[i] -= offX * back
            y[i] -= offY * back
        }
    }

    /**
     * Leaves in [ways] where each small flame has to go to stay clear of his tall one and of those that stand between: a flame
     * gives way to its neighbour. Were two to touch with air under them, a hole would be in him from one frame to the next.
     */
    fun spread(ways: List<Way>, view: View) {
        for (way in ways) way.clear()
        for (side in SIDES) {
            var out = nextOut(side, 0f)
            while (out > 0) {
                val way = ways[number[out]]
                val far = side * beside(out)
                // What has gone out of the way does not come back further up, or it would end in a claw.
                var gone = 0f
                for (i in first[out] until first[out + 1]) {
                    var needed = away(i, side, first[1] + CREST_NARROWS, first[2]) * min(far / NEIGHBOURS, 1f)
                    for (chain in 2 until chains) if (isAtHisSide(chain)) {
                        val between = far - side * beside(chain)
                        if (between <= 0f || between >= far) continue
                        needed = max(needed, away(i, side, first[chain], first[chain + 1]) * grown(chain) * min(between / NEIGHBOURS, 1f) * (1f - 5f * behind[chain]))
                    }
                    val along = (i - first[out]) / (LICK_BALLS - 1f)
                    gone = max(gone, needed * ease((along - 0.2f) / 0.5f))
                    val by = gone.coerceAtMost(view.roomBeside(x[i], y[i], r[i], side))
                    way.go(i - first[out], y[i], side * by * grown(out) * (1f - 5f * behind[out]).coerceAtLeast(0f))
                }
                // Those further out give way to where this one is now.
                follow(out, way)
                followed[out] = true
                out = nextOut(side, far)
            }
        }
    }

    /** Takes every small flame that has not gone there yet where its way leads. */
    fun follow(ways: List<Way>) {
        for (chain in 2 until chains) if (!followed[chain]) follow(chain, ways[number[chain]])
    }

    private fun follow(chain: Int, way: Way) {
        for (i in first[chain] until first[chain + 1]) x[i] += way.at(y[i])
    }

    /**
     * Keeps every small flame under the same one of the skin [around] this. It comes a little after that one, so where that one
     * sinks and bends away, it would come out at its side. It goes in to the middle of that one, and what has no room there is thinner.
     */
    fun stayUnder(around: Skin) {
        for (chain in 2 until chains) {
            if (loose[chain] || behind[chain] > 0f) continue
            val over = (2 until around.chains).firstOrNull { around.number[it] == number[chain] && !around.loose[it] } ?: continue
            for (i in first[chain] until first[chain + 1]) {
                val out = around.distance(x[i], y[i]) + r[i] + UNDER
                if (out <= 0f) continue
                around.pull(over, i, out, this)
                r[i] = (r[i] - max(around.distance(x[i], y[i]) + r[i] + UNDER, 0f)).coerceAtLeast(0.5f)
            }
        }
    }

    /** Moves ball [i] of [inner] as [far] as that towards the middle line of the small flame [chain]. */
    private fun pull(chain: Int, i: Int, far: Float, inner: Skin) {
        var nearest = Float.MAX_VALUE
        var toX = 0f
        var toY = 0f
        for (j in first[chain] until first[chain + 1] - 1) {
            val alongX = x[j + 1] - x[j]
            val alongY = y[j + 1] - y[j]
            val share = (((inner.x[i] - x[j]) * alongX + (inner.y[i] - y[j]) * alongY) / (alongX * alongX + alongY * alongY).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            val offX = x[j] + share * alongX - inner.x[i]
            val offY = y[j] + share * alongY - inner.y[i]
            val off = length(offX, offY)
            if (off < nearest) {
                nearest = off
                toX = offX
                toY = offY
            }
        }
        val step = (far / nearest.coerceAtLeast(0.01f)).coerceAtMost(1f)
        inner.x[i] += step * toX
        inner.y[i] += step * toY
    }

    /** How much of a flame a small one is: just born or nearly gone, it takes no room and needs none. */
    private fun grown(chain: Int): Float {
        val foot = first[chain]
        return min(r[foot] / 8f, 1f) * ((y[foot] - y[first[chain + 1] - 1]) / 30f).coerceIn(0f, 1f)
    }

    /** How far to one side of his tall flame a small one stands. */
    private fun beside(chain: Int) = x[first[chain]] - x[first[1]]

    private fun isAtHisSide(chain: Int) = !loose[chain] && behind[chain] < 0.2f

    /** The small flame that comes next after [far] on this [side] of his tall one, or 0. */
    private fun nextOut(side: Float, far: Float): Int {
        var next = 0
        for (chain in 2 until chains) {
            if (!isAtHisSide(chain) || side * beside(chain) <= far) continue
            if (next == 0 || side * beside(chain) < side * beside(next)) next = chain
        }
        return next
    }

    /** How far ball [i] has to go to this [side] to be clear of all balls [from] one [to] another. */
    private fun away(i: Int, side: Float, from: Int, to: Int): Float {
        var needed = 0f
        for (j in from until to) {
            val reach = r[i] + r[j] + CLEAR
            val apart = (y[i] - y[j]) / (1.3f * reach)
            if (abs(apart) < 1f) needed = max(needed, reach * (1f - apart * apart) - side * (x[i] - x[j]))
        }
        return needed
    }

    fun copyChain(chain: Int, into: FloatArray) {
        for (i in first[chain] until first[chain + 1]) {
            val at = 3 * (i - first[chain])
            into[at] = x[i]
            into[at + 1] = y[i]
            into[at + 2] = r[i]
        }
    }

    /** Puts a flame of half its size into each flame of this skin that has let go, as part of the skin [inside] it. */
    fun dropInto(inside: Skin) {
        for (chain in 0 until chains) if (loose[chain]) {
            val low = first[chain]
            inside.begin(4f, number[chain])
            inside.ball(x[low], y[low], r[low] / 2f)
            inside.ball(mix(x[low], x[low + 1], 0.6f), mix(y[low], y[low + 1], 0.6f), r[low + 1] / 2f)
            inside.end(isLoose = true)
        }
    }

    /** How far a point is from the skin, negative inside it. */
    private fun distance(px: Float, py: Float): Float {
        var d = cone(px, py, 0)
        thick = r[0]
        for (chain in 1 until chains) {
            if (behind[chain] > 0f || loose[chain]) continue
            val melt = melts[chain]
            if (length(px - aroundX[chain], py - aroundY[chain]) - aroundR[chain] > max(d, 0f) + melt) continue
            var own = Float.MAX_VALUE
            var ownThick = 0f
            for (i in first[chain] until first[chain + 1] - 1) {
                val near = cone(px, py, i)
                if (near < own) {
                    own = near
                    ownThick = r[i + 1]
                }
            }
            if (own < d) thick = ownThick
            d = melted(d, own, melt)
        }
        return d
    }

    /** The distance to ball [i], the next one and the skin over both. */
    private fun cone(px: Float, py: Float, i: Int): Float {
        val alongX = x[i + 1] - x[i]
        val alongY = y[i + 1] - y[i]
        val fromX = px - x[i]
        val fromY = py - y[i]
        val square = alongX * alongX + alongY * alongY
        val thins = r[i] - r[i + 1]
        val room = square - thins * thins
        // One ball inside the other: there is no skin between them.
        if (room < 0.02f * square + 1e-4f) return min(length(fromX, fromY) - r[i], length(px - x[i + 1], py - y[i + 1]) - r[i + 1])
        val along = fromX * alongX + fromY * alongY
        val beside = abs(fromX * alongY - fromY * alongX)
        val slope = thins * beside
        val root = sqrt(room)
        if (root * (along - square) > slope) return length(px - x[i + 1], py - y[i + 1]) - r[i + 1]
        if (root * along < slope) return length(fromX, fromY) - r[i]
        return (beside * root + along * thins) / square - r[i]
    }

    /** Leaves in [seen] the outline of the skin, of the holes in it, and of the flames that are not part of it. */
    fun outline(seen: MoOutline) {
        // From his left side over all his tips to his right side, and back along his lowest ball, where nothing else ever is.
        val floor = y[0] + r[0] * sin(START)
        val most = MoOutline.MOST_SPOTS - MoOutline.MOST_HOLES * (HOLE + 1) - ARC - 1
        val left = x[0] - r[0] * cos(START)
        seen.clear()
        if (!walk(seen, left, floor, most) { atX, atY -> atX > x[0] && atY > floor }) {
            // Deep in a crook a walk may turn round and round.
            seen.clear()
            feel(seen, left, floor, most) { atX, atY -> atX > x[0] && atY > floor }
        }
        thick = r[0]
        for (i in 0 until ARC) {
            val angle = START + (PI.toFloat() - 2f * START) * i / (ARC - 1)
            spot(seen, x[0] + r[0] * cos(angle), y[0] + r[0] * sin(angle), cos(angle), sin(angle), follows = 1f)
        }
        seen.close()
        holes(seen)

        for (chain in 1 until chains) if (loose[chain]) {
            val i = first[chain]
            seen.loose.looseFlame(x[i], y[i], r[i], x[i + 1], y[i + 1])
        } else if (behind[chain] > 0f) {
            tongue(seen.addBehind(behind[chain]), chain)
        }
    }

    /** Where the tip of his tall flame leans on a small one, there is a hole under it: air beside him whose edge no walk has come along. */
    private fun holes(seen: MoOutline) {
        for (i in first[1] + 2 until first[2] - 1) for (side in SIDES) {
            val alongX = x[i + 1] - x[i - 1]
            val alongY = y[i + 1] - y[i - 1]
            val far = side * (r[i] + BESIDE) / length(alongX, alongY).coerceAtLeast(0.01f)
            val airX = x[i] - alongY * far
            val airY = y[i] + alongX * far
            if (distance(airX, airY) < SMALLEST_HOLE) continue
            var spots = 0
            var isKnown = false
            seen.beginHole()
            val isClosed = walk(seen, airX, airY, HOLE) { atX, atY ->
                if (spots++ == 0) isKnown = seen.isNear(atX, atY, 0.6f * LONGEST_STEP)
                isKnown || spots > 5 && seen.isBackAtStart(atX, atY, 0.6f * LONGEST_STEP)
            }
            if (isClosed && !isKnown) seen.close() else seen.forgetHole()
            if (seen.holes == MoOutline.MOST_HOLES) return
        }
    }

    /**
     * Walks along the skin from the spot of it that is the nearest to ([fromX], [fromY]), with him on its right, and says
     * whether it [arrives] within so many spots.
     */
    private inline fun walk(seen: MoOutline, fromX: Float, fromY: Float, most: Int, arrives: (Float, Float) -> Boolean): Boolean {
        var atX = fromX
        var atY = fromY
        var step = LONGEST_STEP
        var lastX = 0f
        var lastY = 0f
        var lastOutX = 0f
        var lastOutY = 0f
        var crossings = 0
        var isInCrook = false
        val start = seen.spots
        for (attempt in 0 until 4 * most) {
            if (seen.spots == start + most) return false
            val off = distance(atX, atY)
            var outX = (distance(atX + NUDGE, atY) - off) / NUDGE
            var outY = (distance(atX, atY + NUDGE) - off) / NUDGE
            val slope = length(outX, outY).coerceAtLeast(1e-4f)
            outX /= slope
            outY /= slope
            val straight = outX * lastOutX + outY * lastOutY
            val bend = lastOutX * outY - lastOutY * outX
            val isSharp = bend < -0.5f || straight < 0f
            val isAcross = off <= 2f && step > SHORTEST_STEP && seen.spots > start && distance((atX + lastX) / 2f, (atY + lastY) / 2f) > 0.12f * step
            val isBack = (atY - lastY) * lastOutX - (atX - lastX) * lastOutY < 0f
            if (seen.spots > start && step < LONGEST_STEP && (isBack || crossings > 0 && straight < 0f)) {
                // Down in a crook the side he came from is still the nearer one, and further out no longer.
                step += SHORTEST_STEP
                isInCrook = true
            } else if (!isInCrook && (isSharp || isAcross) && crossings == 0 && step > SHORTEST_JUMP) {
                // So sharp a bend may be a gap this step led across, to the flame beside it, and so may air half way.
                step *= 0.4f
            } else {
                val far = off / slope.coerceAtLeast(0.2f)
                atX -= outX * far
                atY -= outY * far
                // From here the way to his skin was only roughly known.
                if (abs(far) > ROUGHLY) continue
                if (arrives(atX, atY)) return true
                // The shade follows his shape a little late, so that it has no steps where a thin flame begins.
                spot(seen, atX, atY, outX, outY, follows = if (seen.spots == start) 1f else 0.3f)
                crossings = if (isSharp) crossings + 1 else 0
                isInCrook = false
                step = when {
                    isSharp -> min(crossings * SHORTEST_STEP, LONGEST_STEP)
                    straight < 0.93f -> max(step * 0.55f, min(step, SHORTEST_STEP))
                    straight > 0.985f -> min(step * 1.35f, LONGEST_STEP)
                    else -> step
                }
                lastX = atX
                lastY = atY
                lastOutX = outX
                lastOutY = outY
            }
            atX = lastX - lastOutY * step
            atY = lastY + lastOutX * step
        }
        return false
    }

    /**
     * Goes the way of a [walk] from square to square of a grid instead, along those his edge runs through. That cuts the crooks
     * a little short, but no two squares lead into the same one, so it can turn nowhere and always [arrives].
     */
    private inline fun feel(seen: MoOutline, fromX: Float, fromY: Float, most: Int, arrives: (Float, Float) -> Boolean) {
        // The two ends of the side of a square his edge crosses: one in him, one out of him.
        var inX = fromX + SQUARE / 2f
        var inY = fromY
        var outX = fromX - SQUARE / 2f
        var outY = fromY
        var deep = distance(inX, inY)
        var off = distance(outX, outY)
        val start = seen.spots
        while (seen.spots < start + most) {
            val share = deep / (deep - off)
            val atX = mix(inX, outX, share)
            val atY = mix(inY, outY, share)
            if (arrives(atX, atY)) return
            val here = distance(atX, atY)
            val slopeX = (distance(atX + NUDGE, atY) - here) / NUDGE
            val slopeY = (distance(atX, atY + NUDGE) - here) / NUDGE
            val slope = length(slopeX, slopeY).coerceAtLeast(1e-4f)
            spot(seen, atX, atY, slopeX / slope, slopeY / slope, follows = if (seen.spots == start) 1f else 0.3f)

            // The other two corners of the square ahead.
            val aheadX = inY - outY
            val aheadY = outX - inX
            val besideIn = distance(inX + aheadX, inY + aheadY)
            if (besideIn >= 0f) {
                outX = inX + aheadX
                outY = inY + aheadY
                off = besideIn
                continue
            }
            val besideOut = distance(outX + aheadX, outY + aheadY)
            if (besideOut < 0f) {
                inX = outX + aheadX
                inY = outY + aheadY
                deep = besideOut
            } else {
                inX += aheadX
                inY += aheadY
                outX += aheadX
                outY += aheadY
                deep = besideIn
                off = besideOut
            }
        }
    }

    private fun spot(seen: MoOutline, atX: Float, atY: Float, outX: Float, outY: Float, follows: Float) {
        // The more he turns away from the light, the deeper the shade reaches into him.
        val wanted = min(thick, 60f) * (0.30f - 0.22f * (outX * LIGHT_X + outY * LIGHT_Y))
        shade += (wanted - shade) * follows
        seen.addSpot(atX, atY, outX, outY, shade)
    }

    private var shade = 0f

    /** The outline of one [chain] alone: up its one side, round its tip and down the other. */
    private fun tongue(path: Path, chain: Int) {
        val foot = first[chain]
        val tip = first[chain + 1] - 1
        // It grows out of him: its foot runs on down into his body.
        path.moveTo(mix(x[foot], x[0], 0.6f), y[foot] + 1.5f * r[foot])
        for (side in floatArrayOf(-1f, 1f)) for (step in foot..tip) {
            val i = if (side < 0f) step else foot + tip - step
            val alongX = x[min(i + 1, tip)] - x[max(i - 1, foot)]
            val alongY = y[min(i + 1, tip)] - y[max(i - 1, foot)]
            val far = r[i] * side / length(alongX, alongY).coerceAtLeast(0.01f)
            val outX = -alongY * far
            val outY = alongX * far
            if (step == foot) pen.join(path, x[i] + outX, y[i] + outY) else pen.to(path, x[i] + outX, y[i] + outY)
            if (side < 0f && i == tip) path.arcTo(Rect(Offset(x[i], y[i]), r[i]), atan2(outY, outX) * 180f / PI.toFloat(), 180f, forceMoveTo = false)
        }
        pen.close(path)
    }

    private val pen = Pen()

    private companion object {
        const val MOST_CHAINS = 2 + 2 * MoFlames.PLACES
        const val MOST_BALLS = 2 + CREST_BALLS + MoFlames.PLACES * (LICK_BALLS + 2)

        /** Where the walk begins, in radians below his widest: no flame ever reaches down there. */
        const val START = 0.25f
        const val LONGEST_STEP = 8f
        const val SHORTEST_STEP = 1.6f

        /** How wide a square of the grid is that he is felt out with. */
        const val SQUARE = 6f

        /** A gap narrower than this is none. */
        const val SHORTEST_JUMP = 0.05f
        const val NUDGE = 0.02f

        /** From closer than this the walk finds his skin in one go. */
        const val ROUGHLY = 0.8f

        val SIDES = floatArrayOf(-1f, 1f)

        /** How much air a small flame leaves between a neighbour and itself. Closer, their skins would run together over a gap. */
        const val CLEAR = 14f

        /** Closer than this two flames are one on its way out of the other, and give each other less room. */
        const val NEIGHBOURS = 25f

        /** The ball from which on his tall flame is so narrow that there is air beside it. */
        const val CREST_NARROWS = 5

        /** Spots along his lowest ball. */
        const val ARC = 18

        /** How far beside his tall flame a hole is looked for: further than the skin that joins a small flame to it reaches. */
        const val BESIDE = 6f

        /** Half of how wide it is at least: a smaller one is a speck on him. */
        const val SMALLEST_HOLE = 3f

        /** The most spots round one hole. */
        const val HOLE = 60

        /** Where the light on him comes from: above and to the left. */
        const val LIGHT_X = -0.65f
        const val LIGHT_Y = -0.76f
    }
}

/** How far to the side a small flame has moved, at each height it has. */
private class Way {
    private val heights = FloatArray(LICK_BALLS)
    private val aside = FloatArray(LICK_BALLS)

    fun clear() = aside.fill(0f)

    fun go(ball: Int, height: Float, by: Float) {
        heights[ball] = height
        aside[ball] = by
    }

    fun at(height: Float): Float {
        for (ball in 1 until LICK_BALLS) if (height >= heights[ball]) {
            val share = (heights[ball - 1] - height) / (heights[ball - 1] - heights[ball]).coerceAtLeast(0.01f)
            return mix(aside[ball - 1], aside[ball], share.coerceAtLeast(0f))
        }
        return aside.last()
    }
}

/** Draws a round line through points: it goes through the middles between them and is bent by the points themselves. */
internal class Pen {
    private var x = 0f
    private var y = 0f
    private var isDown = false

    fun close(path: Path) {
        path.close()
        isDown = false
    }

    /** Takes over a [path] whose end lies at ([atX], [atY]) or a straight line away from there. */
    fun join(path: Path, atX: Float, atY: Float) {
        path.lineTo(atX, atY)
        x = atX
        y = atY
        isDown = true
    }

    fun to(path: Path, atX: Float, atY: Float) {
        if (isDown) path.quadraticTo(x, y, (x + atX) / 2f, (y + atY) / 2f) else path.moveTo(atX, atY)
        x = atX
        y = atY
        isDown = true
    }
}

/** Adds a small flame on its own: a ball with a radius of [r] that runs out into a round tip. */
internal fun Path.looseFlame(x: Float, y: Float, r: Float, tipX: Float, tipY: Float) {
    val tip = 0.32f * r
    // Its sides lean on the tip from below, or it would have the neck of a bottle.
    val lean = 0.42f
    val beside = 0.91f
    val long = 0.3f * (y - tipY)
    val shoulder = mix(y, tipY, 0.45f)
    val top = tipY - lean * tip
    moveTo(x - r, y)
    cubicTo(x - r, shoulder, tipX - beside * tip - lean * long, top + beside * long, tipX - beside * tip, top)
    arcTo(Rect(Offset(tipX, tipY), tip), 205f, 130f, forceMoveTo = false)
    cubicTo(tipX + beside * tip + lean * long, top + beside * long, x + r, shoulder, x + r, y)
    arcTo(Rect(Offset(x, y), r), 0f, 180f, forceMoveTo = false)
    close()
}

internal fun Path.skinOver(from: Offset, r: Float, to: Offset, toR: Float) = skinOver(from.x, from.y, r, to.x, to.y, toR)

/** Adds two balls and the skin over both. */
internal fun Path.skinOver(x: Float, y: Float, r: Float, tipX: Float, tipY: Float, tipR: Float) {
    val up = atan2(tipY - y, tipX - x) * 180f / PI.toFloat()
    val open = acos(((r - tipR) / length(tipX - x, tipY - y).coerceAtLeast(0.01f)).coerceIn(-1f, 1f)) * 180f / PI.toFloat()
    arcTo(Rect(Offset(x, y), r), up + open, 360f - 2f * open, forceMoveTo = true)
    arcTo(Rect(Offset(tipX, tipY), tipR), up - open, 2f * open, forceMoveTo = false)
    close()
}

private fun length(x: Float, y: Float): Float = sqrt(x * x + y * y)

/** The nearer of two distances, with the corner between them filled as softly as [melt]. */
private fun melted(a: Float, b: Float, melt: Float): Float {
    if (melt <= 0f) return min(a, b)
    val h = max(melt - abs(a - b), 0f) / melt
    return min(a, b) - h * h * melt * 0.25f
}
