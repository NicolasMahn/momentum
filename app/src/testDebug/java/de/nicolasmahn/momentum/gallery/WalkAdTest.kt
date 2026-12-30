package de.nicolasmahn.momentum.gallery

import android.animation.ValueAnimator
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.app.HomeScreen
import de.nicolasmahn.momentum.app.homeDayPictures
import de.nicolasmahn.momentum.app.homeStatuses
import de.nicolasmahn.momentum.core.ui.LocalTrackerIdentity
import de.nicolasmahn.momentum.core.ui.theme.MomentumDarkBackground
import de.nicolasmahn.momentum.core.ui.theme.WorkoutTrackerTheme
import de.nicolasmahn.momentum.domain.AppState
import de.nicolasmahn.momentum.domain.checklist.ChecklistConfiguration
import de.nicolasmahn.momentum.domain.checklist.ChecklistItem
import de.nicolasmahn.momentum.domain.checklist.ChecklistRewards
import de.nicolasmahn.momentum.domain.checklist.Checkpoint
import de.nicolasmahn.momentum.domain.checklist.CheckpointTime
import de.nicolasmahn.momentum.domain.checklist.DayRecord
import de.nicolasmahn.momentum.domain.checklist.ViewHue
import de.nicolasmahn.momentum.domain.checklist.ViewIcon
import de.nicolasmahn.momentum.domain.checklist.addChecklist
import de.nicolasmahn.momentum.domain.checklist.applyingEdits
import de.nicolasmahn.momentum.domain.checklist.progressOf
import de.nicolasmahn.momentum.domain.checklist.recordOn
import de.nicolasmahn.momentum.domain.checklist.rulesOn
import de.nicolasmahn.momentum.domain.checklist.setDayRecord
import de.nicolasmahn.momentum.domain.checklist.starterChecklist
import de.nicolasmahn.momentum.domain.checklist.ticks
import de.nicolasmahn.momentum.domain.holiday.HolidaySchedule
import de.nicolasmahn.momentum.domain.mo.MoState
import de.nicolasmahn.momentum.domain.mo.moMood
import de.nicolasmahn.momentum.domain.reminder.Bedtime
import de.nicolasmahn.momentum.domain.reminder.ReminderSettings
import de.nicolasmahn.momentum.domain.settings.DashboardFeature
import de.nicolasmahn.momentum.domain.settings.FeatureVisibilitySettings
import de.nicolasmahn.momentum.feature.checklist.ChecklistScreen
import de.nicolasmahn.momentum.feature.checklist.presentation
import de.nicolasmahn.momentum.feature.mo.drawFreezeCube
import de.nicolasmahn.momentum.feature.mo.drawStreakCoin
import de.nicolasmahn.momentum.feature.mo.moPicture
import de.nicolasmahn.momentum.feature.mo.renderMoBitmap
import de.nicolasmahn.momentum.feature.mo.renderMoIcon
import de.nicolasmahn.momentum.feature.settings.ChecklistSetup
import de.nicolasmahn.momentum.feature.settings.SetupReminders
import de.nicolasmahn.momentum.feature.tracker.ChecklistTrackerModule
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Film the walk, the dashboard and the widget for the launch ads. Each take uses one fictional history. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB-w1320dp-h2760dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WalkAdTest {
    companion object {
        @JvmStatic
        @BeforeClass
        fun requested() = assumeTrue(System.getProperty("mo.acts.out") != null)

        private const val WIDTH = 360
        private const val HEIGHT = 760
        private const val SCALE = 3
    }

    @get:Rule
    val compose = createComposeRule()

    private val out = File(requireNotNull(System.getProperty("mo.acts.out")))
    private lateinit var dir: File
    private val monday = LocalDate.of(2026, 11, 2)
    private var today = monday.plusDays(4)
    private val reminderAt = LocalTime.of(18, 45)
    private val daysOff = HolidaySchedule()
    private val visibility = FeatureVisibilitySettings(disabledFeatures = setOf(DashboardFeature.Activity, DashboardFeature.Substances))
    private var checklist = ChecklistConfiguration(
        id = "chk_walk",
        label = "Walk after dinner",
        icon = ViewIcon.Walk,
        hue = ViewHue.Teal,
        checkpoints = listOf(Checkpoint("evening", CheckpointTime.Fixed(reminderAt), remind = true)),
        items = listOf(ChecklistItem("walk", "Walk after dinner")),
        rewards = ChecklistRewards(maxPasses = 1, everyKeptDays = 30),
    )

    /** Let the ledger decide when he goes cold, including any pass that covers an early miss. */
    private fun history(): AppState {
        val clock = DemoDayClock(today.toString())
        return (1..12).asSequence().map { gap ->
            var state = AppState(checklists = listOf(checklist))
            for (ago in gap + 3 downTo gap + 1) {
                val day = clock.dateKey(ago)
                val tick = DayRecord(checklist.rulesOn(LocalDate.parse(day)).ticks)
                state = setDayRecord(state, checklist, day, tick, clock.millis(ago, 20))
            }
            state
        }.firstOrNull { moMood(it, visibility, today).state == MoState.Cold }
            ?: error("No cold Friday for the walk. Check the fictional week against Mo's reward rules.")
    }

    private fun picture(state: AppState, day: LocalDate) = moPicture(
        moMood(state, visibility, day),
        ReminderSettings(),
        day.atTime(
            when {
                day == monday -> reminderAt
                day == today && state.recordOn(checklist.id, day.toString()).ticks.isNotEmpty() -> reminderAt.plusMinutes(65)
                else -> reminderAt.plusMinutes(45)
            },
        ),
        Bedtime(LocalTime.of(7, 0), null),
    )

    private fun save(bitmap: Bitmap, path: String) {
        val file = File(dir, "$path.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }

    /** Inflate the actual widget without installing the app or reading the device's repositories. */
    private fun widget(state: AppState, day: LocalDate, name: String) {
        val app = RuntimeEnvironment.getApplication()
        val context = app.createConfigurationContext(Configuration(app.resources.configuration).apply { densityDpi = 640 })
        val root = LayoutInflater.from(context).inflate(R.layout.mo_widget, null)
        val streak = moMood(state, visibility, day).streak
        val look = picture(state, day).look
        root.findViewById<ImageView>(R.id.mo_widget_figure).setImageBitmap(renderMoBitmap(context, look, 170f, MomentumDarkBackground))
        root.findViewById<ImageView>(R.id.mo_widget_coin).setImageBitmap(renderMoIcon(context, 22f) { drawStreakCoin() })
        root.findViewById<ImageView>(R.id.mo_widget_cube).setImageBitmap(renderMoIcon(context, 22f) { drawFreezeCube() })
        root.findViewById<TextView>(R.id.mo_widget_streak).text = streak.days.toString()
        root.findViewById<TextView>(R.id.mo_widget_freezes).text = streak.freezes.toString()
        val w = 184 * 4
        val h = 212 * 4
        fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
        root.measure(exact(w), exact(h))
        root.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        save(bitmap, "widget/$name")
    }

    @Test
    fun walk() = shoot(File(out, "walk"), history())

    @Test
    fun firstWalk() {
        checklist = AppState().starterChecklist("Evening walk", monday).copy(icon = ViewIcon.Walk, hue = ViewHue.Teal)
        shoot(File(out, "first/walk"), null)
    }

    private fun shoot(directory: File, history: AppState?) {
        dir = directory.apply { mkdirs() }
        val app = RuntimeEnvironment.getApplication()
        val config = Configuration(app.resources.configuration).apply {
            setLocale(Locale.UK)
            screenWidthDp = WIDTH
            screenHeightDp = HEIGHT
            densityDpi = SCALE * 160
        }
        val context = app.createConfigurationContext(config)
        var screen by mutableStateOf<@Composable () -> Unit>({})
        lateinit var view: View
        compose.mainClock.autoAdvance = false
        compose.setContent {
            view = LocalView.current
            CompositionLocalProvider(
                LocalContext provides context, LocalConfiguration provides config, LocalDensity provides Density(context),
                LocalTrackerIdentity provides { checklist.presentation() },
            ) {
                WorkoutTrackerTheme {
                    Surface(Modifier.size(WIDTH.dp, HEIGHT.dp).testTag("frame")) {
                        key(screen) { screen() }
                    }
                }
            }
        }

        fun show(content: @Composable () -> Unit) {
            compose.runOnUiThread {
                screen = content
                Snapshot.sendApplyNotifications()
            }
            repeat(2) { compose.mainClock.advanceTimeByFrame() }
        }

        fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

        fun film(name: String, frames: Int, act: (Int) -> Unit = {}) {
            val viewport = bounds("frame")
            val w = WIDTH * SCALE
            val h = HEIGHT * SCALE
            check(viewport.width == w.toFloat() && viewport.height == h.toFloat()) { "Clipped viewport: $viewport" }
            for (index in 0 until frames) {
                act(index)
                // Snap to the closest 16 ms tick without letting rounding accumulate over the take.
                val ticks = ((index + 1) * 25 + 6) / 12 - (index * 25 + 6) / 12
                compose.mainClock.advanceTimeBy(ticks * 16L)
                val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                compose.runOnIdle {
                    val canvas = Canvas(frame)
                    canvas.translate(-viewport.left, -viewport.top)
                    view.draw(canvas)
                }
                save(frame, "$name/" + index.toString().padStart(4, '0'))
            }
        }

        // The overlay follows the Compose hit point even if a future layout moves the row.
        val taps = File(dir, "taps.csv")
        taps.writeText("scene,frame,x,y\n")
        fun press(scene: String, frame: Int, tag: String, x: Float? = null) {
            val rect = bounds(tag)
            val origin = bounds("frame").topLeft
            val point = (Offset(rect.left + (x ?: rect.width / 2), rect.center.y) - origin) / SCALE.toFloat()
            taps.appendText("$scene,$frame,${point.x},${point.y}\n")
            compose.onNodeWithTag(tag).performTouchInput { down(Offset(x ?: center.x, center.y)) }
        }

        fun release(tag: String) {
            compose.onNodeWithTag(tag).performTouchInput { up() }
        }

        val animators = ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType)
        val oldScale = ValueAnimator.getDurationScale()
        animators.invoke(null, 1f)
        try {
            val before = history ?: run {
                var created: AppState? = null
                var closed = false
                show {
                    ChecklistSetup(
                        starter = { checklist },
                        today = monday,
                        reminders = SetupReminders(false, Bedtime(LocalTime.of(7, 0), null), daysOff) { _, _, _, _, _ -> },
                        mood = null,
                        progress = { AppState().progressOf(it, monday.toString(), daysOff) },
                        onCreate = { starter, edits ->
                            created = AppState().addChecklist(starter).applyingEdits(starter.id, edits, monday)
                            true
                        },
                        onClose = { closed = it == checklist.id },
                        leaveRequested = false,
                        onLeaveAnswered = {},
                        onUnsavedWorkChange = {},
                        // The illustrated keyboard takes the lower part of the screen in this close-up.
                        modifier = Modifier.padding(bottom = 372.dp),
                    )
                }
                val task = "Walk after dinner"
                val field = "checklist_setup_item_0_0"
                val create = "checklist_setup_create"
                val strokes = listOf(10, 12, 14, 16, 19, 21, 23, 24, 26, 28, 31, 33, 35, 37, 38, 40, 42)
                check(strokes.size == task.length)
                // Light the same keys in the illustrated keyboard that actually changed the field.
                File(dir, "typing.csv").printWriter().use { keys ->
                    keys.println("frame,key")
                    strokes.zip(task.toList()).forEach { (frame, key) -> keys.println("$frame,$key") }
                }
                film("setup", 84) { frame ->
                    when (frame) {
                        3 -> press("setup", frame, field, 46f * SCALE)
                        6 -> release(field)
                        in strokes -> compose.onNodeWithTag(field).performTextReplacement(task.take(strokes.indexOf(frame) + 1))
                        65 -> press("setup", frame, create)
                        69 -> release(create)
                    }
                }
                check(closed)
                val fresh = checkNotNull(created)
                checklist = fresh.checklists.single()
                check(checklist.items.single().label == task && checklist.checkpoints.none { it.remind })
                check(fresh.checklistDays.isEmpty())
                today = monday.plusDays(2)
                fresh
            }
            val days = if (history == null) {
                val evenings = listOf(monday, monday.plusDays(1), today)
                val moods = evenings.map { moMood(before, visibility, it).state }
                check(moods == listOf(MoState.Steady, MoState.Dimming, MoState.Cold)) {
                    "The first three evenings now show $moods. Check the narration before filming."
                }
                evenings
            } else {
                (6L downTo 0).map(today::minusDays)
            }
            val ledger = days.map { day ->
                widget(before, day, day.dayOfWeek.name.lowercase())
                "$day " + moMood(before, visibility, day).state
            }
            File(dir, "days.txt").writeText(ledger.joinToString("\n") + "\n")
            var state by mutableStateOf(before)
            var entered = false
            val row = "home_checklist_${checklist.id}"
            val item = "ad_status_${checklist.items.single().id}"
            val save = "ad_save"
            show { Dashboard(state, today, false) { entered = true } }
            film("cold", 66) { frame ->
                when (frame) {
                    57 -> press("cold", frame, row)
                    61 -> release(row)
                }
            }
            check(entered)
            show {
                Box(Modifier.padding(16.dp)) {
                    ChecklistScreen(
                        state = state, checklist = checklist, todayKey = today.toString(), daysOff = daysOff,
                        onStateChange = { state = it; true }, testTagPrefix = "ad",
                    )
                }
            }
            film("check", 69) { frame ->
                when (frame) {
                    15 -> press("check", frame, item, 24f * SCALE)
                    19 -> release(item)
                    37 -> press("check", frame, save)
                    41 -> release(save)
                }
            }
            check(state.recordOn(checklist.id, today.toString()).ticks == checklist.rulesOn(today).ticks)
            if (history == null) check(state.checklistDays.size == 1)
            check(days.dropLast(1).all { state.recordOn(checklist.id, it.toString()) == before.recordOn(checklist.id, it.toString()) })
            val after = moMood(state, visibility, today).state
            check(after > MoState.Cold)
            File(dir, "days.txt").appendText("After saving $after\n")
            widget(state, today, "saved")
            show { Dashboard(state, today, true) {} }
            film("saved", 92)
            show { Dashboard(before, monday, false) {} }
            film("intro", 70)
        } finally {
            animators.invoke(null, oldScale)
        }
    }

    @Composable
    private fun Dashboard(state: AppState, day: LocalDate, saved: Boolean, open: () -> Unit) {
        val mood = moMood(state, visibility, day)
        val picture = picture(state, day)
        val tracker = ChecklistTrackerModule(
            state, visibility, day, daysOff, mood,
            onVisibilityChange = { _, _ -> false }, onStateChange = { _, _ -> false },
            onSave = { _, _ -> false }, onCreate = { _, _ -> false }, onDelete = { false },
            starter = { checklist },
            progress = { state.progressOf(it, day.toString(), daysOff) },
            recordedDays = { state.checklistDays.size },
            recordedDates = { emptySet() },
            homeStatuses = mood.homeStatuses(mood.trackerOrder.toSet()),
        ).views.single()
        HomeScreen(
            mood = mood, moOverdue = picture.asked.overdueBy.keys, moScene = picture.scene, moEvent = null, onMoEventDone = {},
            celebrateMo = tracker.ref.takeIf { saved }, moSaveTurn = picture.saveTurn, onMoCelebrated = {},
            featureVisibility = visibility, trackers = listOf(tracker), pictures = homeDayPictures(state, day, daysOff),
            onOpenTracker = { open() }, onLogActivity = {}, onOpenSubstances = {}, onOpenStatistics = {}, onOpenSettings = {},
        )
    }
}
