package com.ratings2k.tracker

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.ratings2k.tracker.data.db.AppDatabase
import com.ratings2k.tracker.data.db.HistoryEntity
import com.ratings2k.tracker.data.db.MetaEntity
import com.ratings2k.tracker.data.db.MoverEntity
import com.ratings2k.tracker.data.db.PlayerEntity
import com.ratings2k.tracker.data.db.ScheduleEntity
import com.ratings2k.tracker.ui.AppRoot
import com.ratings2k.tracker.ui.theme.RatingsTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the real screens with sample data into PNGs (app/build/screenshots).
 *  Only runs with -Pscreenshots=true so CI release builds stay fast. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Before fun seed() {
        assumeTrue(System.getProperty("screenshots") == "true")
        val app = ApplicationProvider.getApplicationContext<App>()
        val dao = AppDatabase.build(app).dao()
        val attrs = "[99,90,98,98,98,90,97,36]"
        val deltas = "[0,-4,0,2,0,10,0,0]"
        runBlocking {
            val cur = listOf(
                Triple("victor-wembanyama", "Victor Wembanyama", 98), Triple("nikola-jokic", "Nikola Jokic", 97),
                Triple("stephen-curry", "Stephen Curry", 96), Triple("cade-cunningham", "Cade Cunningham", 86),
                Triple("jalen-brunson", "Jalen Brunson", 93), Triple("rookie-guy", "Rookie Guy", 74),
                Triple("bench-guy", "Bench Guy", 66),
            ).map { (id, n, o) ->
                PlayerEntity("current", id, n, "GSW", "PG/SG", o, 1, attrs, deltas, "A+", null, null, null)
            }
            dao.replaceEra("current", cur)
            dao.replaceEra("classic", listOf(
                PlayerEntity("classic", "michael-jordan-1995-96-chicago-bulls", "Michael Jordan", "1995-96 Chicago Bulls",
                    "SG/SF", 99, null, null, null, null, null, null, "none")))
            dao.replaceEra("alltime", listOf(
                PlayerEntity("alltime", "stephen-curry-all-time-golden-state-warriors", "Stephen Curry",
                    "All-Time Golden State Warriors", "PG", 98, null, null, null, null, "NBA 2K10", 69, "ok")))
            dao.replaceSchedule(listOf(
                ScheduleEntity(0, "NBA 2K27 Launch Rating", "2026-09-04", "past", true),
                ScheduleEntity(1, "Nov. 5, 2026", "2026-11-05", "past", true),
                ScheduleEntity(2, "Dec. 17, 2026", "2026-12-17", "past", true),
                ScheduleEntity(3, "Jan. 7, 2027", "2027-01-07", "expected", false),
                ScheduleEntity(4, "NBA All-Star Weekend", null, "expected", false),
            ))
            dao.replaceMovers("2026-12-17", "Dec. 17, 2026", listOf(
                MoverEntity("2026-12-17", "luka", "Luka Doncic", "LAL", "PG", 98, 97),
                MoverEntity("2026-12-17", "steph", "Stephen Curry", "GSW", "PG/SG", 95, 96),
                MoverEntity("2026-12-17", "cade", "Cade Cunningham", "DET", "PG", 82, 86),
                MoverEntity("2026-12-17", "wemby", "Victor Wembanyama", "SAS", "C", 97, 98),
                MoverEntity("2026-12-17", "drop", "Some Faller", "MIA", "SF", 84, 80),
            ))
            dao.replaceHistory(listOf("2026-09-04" to 93, "2026-11-05" to 95, "2026-11-19" to 95,
                "2026-12-03" to 95, "2026-12-17" to 96).mapIndexed { i, (u, o) -> HistoryEntity("stephen-curry", i, u, o) })
            dao.putMeta(listOf(
                MetaEntity("latestUpdate", "2026-12-17"),
                MetaEntity("catalog", """[{"key":"shot-3pt","name":"Three-Point Shot","category":"Outside Scoring"},{"key":"mid-range-shot","name":"Mid-Range Shot","category":"Outside Scoring"},{"key":"close-shot","name":"Close Shot","category":"Outside Scoring"},{"key":"free-throw","name":"Free Throw","category":"Outside Scoring"},{"key":"offensive-consistency","name":"Offensive Consistency","category":"Outside Scoring"},{"key":"shot-iq","name":"Shot IQ","category":"Outside Scoring"},{"key":"layup","name":"Layup","category":"Inside Scoring"},{"key":"driving-dunk","name":"Driving Dunk","category":"Inside Scoring"}]"""),
            ))
        }
    }

    private fun show() {
        val app = ApplicationProvider.getApplicationContext<App>()
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RatingsTheme { AppRoot(app, MutableStateFlow(null)) }
            }
        }
        compose.waitForIdle()
        Thread.sleep(300)
        compose.waitForIdle()
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/screenshots/$name.png")

    @Test fun home() { show(); shot("1_home") }

    @Test fun movers() {
        show(); compose.onNodeWithText("Top Rating Movers של העדכון").performClick(); compose.waitForIdle(); shot("2_movers")
        compose.onNodeWithText("לפי גודל השינוי").performClick(); compose.waitForIdle(); shot("3_movers_change")
    }

    @Test fun top() { show(); compose.onNodeWithText("טופ 100").performClick(); compose.waitForIdle(); shot("4_top") }

    @Test fun schedule() { show(); compose.onNodeWithText("עדכונים").performClick(); compose.waitForIdle(); shot("5_schedule") }

    @Test fun player() {
        show(); compose.onNodeWithText("טופ 100").performClick(); compose.waitForIdle()
        compose.onNodeWithText("Stephen Curry").performClick(); compose.waitForIdle(); Thread.sleep(300); compose.waitForIdle()
        shot("6_player")
    }

    @Test fun settings() { show(); compose.onNodeWithText("הגדרות").performClick(); compose.waitForIdle(); shot("7_settings") }
}
