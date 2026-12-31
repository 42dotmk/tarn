package app.tarn.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun app(label: String, custom: String? = null, user: Long = 0) =
    AppEntry("p.${label.lowercase()}", "Main", user, label, custom, isWorkProfile = user != 0L)

class SectionsTest {
    @Test fun `accented latin joins its base letter`() {
        assertEquals("E", sectionLetter("École", Locale.FRENCH))
    }

    @Test fun `macedonian letters stay separate`() {
        assertEquals("Ѓ", sectionLetter("ѓон", Locale.forLanguageTag("mk")))
        assertEquals("Г", sectionLetter("Град", Locale.forLanguageTag("mk")))
    }

    @Test fun `digits symbols and blanks go to other`() {
        listOf("1Password", "  ", "", "😀 Fun").forEach { assertEquals(OTHER_SECTION, sectionLetter(it)) }
    }

    @Test fun `sections are ordered with other last`() {
        val sections = buildSections(listOf(app("zoom"), app("2048"), app("Bank"), app("alarm"), app("Atlas")), Locale.ENGLISH)
        assertEquals(listOf("A", "B", "Z", "#"), sections.map { it.letter })
        assertEquals(listOf("alarm", "Atlas"), sections[0].apps.map { it.label })
    }

    @Test fun `renamed app moves to its new letter`() {
        assertEquals("C", buildSections(listOf(app("Photos", custom = "Camera roll"))).single().letter)
    }

    @Test fun `same app in two profiles has two keys`() {
        assertEquals(2, listOf(app("Mail"), app("Mail", user = 10)).map { it.key }.toSet().size)
    }
}

class SearchTest {
    private val apps = listOf(app("Google Maps"), app("Maps"), app("Mapsicle"), app("Roadmap"), app("Mail"), app("YouTube Music"))

    @Test fun `best match first`() {
        assertEquals(listOf("Maps", "Mapsicle", "Google Maps"), searchApps(apps, "maps", Locale.ENGLISH).map { it.label })
        assertEquals("Roadmap", searchApps(apps, "map", Locale.ENGLISH).last().label)
    }

    @Test fun `initials and gaps match`() {
        assertEquals("Google Maps", searchApps(apps, "gm").first().label)
        assertEquals("YouTube Music", searchApps(apps, "ytm").first().label)
    }

    @Test fun `accents are ignored and blank finds nothing`() {
        assertEquals(1, searchApps(listOf(app("Pokédex")), "poke").size)
        assertTrue(searchApps(apps, "  ").isEmpty())
        assertNull(matchRank("Mail", "x"))
    }

    @Test fun `renamed app is found by its original name`() {
        assertEquals(1, searchApps(listOf(app("Chrome", custom = "Web")), "chro").size)
    }
}

class RailTest {
    @Test fun `positions clamp to the rail`() {
        assertEquals(0, railIndexAt(-50f, 100f, 10))
        assertEquals(9, railIndexAt(400f, 100f, 10))
        assertEquals(5, railIndexAt(55f, 100f, 10))
        assertEquals(-1, railIndexAt(5f, 100f, 0))
    }

    @Test fun `influence peaks at the finger`() {
        assertEquals(1f, railInfluence(10f, 10f, 5f), 0f)
        assertTrue(railInfluence(12f, 10f, 5f) > railInfluence(20f, 10f, 5f))
    }

    @Test fun `group opens at the thumb but stays on screen`() {
        assertEquals(300f, groupTop(300f, 200f, 1000f, 50f), 0f)
        assertEquals(800f, groupTop(950f, 200f, 1000f, 50f), 0f)
        assertEquals(50f, groupTop(950f, 2000f, 1000f, 50f), 0f)
    }
}

class ContrastTest {
    @Test fun `scrim is light over easy pictures and enough over hard ones`() {
        val ground = 0.05f
        val text = 0.83f
        assertEquals(0.2f, scrimFor(ground, text, 0f, 0.2f, least = 0.2f), 0.001f)
        val hard = scrimFor(ground, text, 0f, 1f, least = 0.2f)
        assertTrue(contrast(text, 1f - hard + ground * hard) >= 5.0)
        assertTrue(hard in 0.5f..0.8f)
    }

    @Test fun `dark text is protected from the dark parts`() {
        val scrim = scrimFor(ground = 0.96f, text = 0.2f, darkest = 0f, brightest = 1f, least = 0.2f)
        assertTrue(contrast(0.2f, 0.96f * scrim) >= 5.0)
    }
}

class PictureTest {
    @Test fun `blur smooths an edge and keeps flat areas as they were`() {
        val width = 40
        val pixels = IntArray(width * 4) { if (it % width < 20) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        boxBlur(pixels, width, 4, 3)
        val row = List(width) { pixels[width + it] and 0xFF }
        assertEquals(row.sorted(), row)
        assertEquals(0, row.first())
        assertEquals(255, row.last())
        assertTrue(row[19] in 90..165)
        assertTrue(pixels.all { it ushr 24 == 0xFF })
    }

    @Test fun `every step on the slider blurs more than the last`() {
        val spreads = (10..100 step 10).map { percent -> blurPlan(percent).let { (it.radius + 0.5f) / it.side } }
        assertEquals(spreads.sorted().distinct(), spreads)
        assertTrue((10..100).all { blurPlan(it).side in 80..800 })
    }

    @Test fun `a framed picture shows the right part`() {
        // Twice as wide as the screen: half of it shows, in the middle unless moved.
        assertEquals(Frame(0.25f, 0f, 0.5f, 1f), Framing().frame(1f, 0.5f))
        assertEquals(Frame(0.5f, 0f, 0.5f, 1f), Framing(x = 1f).frame(1f, 0.5f))
        assertEquals(Frame(0f, 0f, 1f, 1f), Framing(stretch = true).frame(1f, 0.5f))
        assertEquals(Frame(0.375f, 0.25f, 0.25f, 0.5f), Framing(zoom = 200).frame(1f, 0.5f))
        // The picture follows the finger, also when mirrored, and stops at its edges.
        val start = Framing().frame(1f, 0.5f)
        val right = Framing().dragged(0.2f, 0.2f, 1f, 0.5f)
        assertEquals(start.left - 0.2f * start.width, right.frame(1f, 0.5f).left, 0.001f)
        assertEquals(0.5f, right.y)
        assertEquals(start.left + 0.2f * start.width, Framing(mirror = true).dragged(0.2f, 0f, 1f, 0.5f).frame(1f, 0.5f).left, 0.001f)
        assertEquals(0f, Framing().dragged(5f, 0f, 1f, 0.5f).x)
        // Brightness is read from what shows: black, grey, white and grey columns.
        val columns = floatArrayOf(0f, 0.25f, 1f, 0.5f)
        val grid = GreyGrid(FloatArray(16) { columns[it % 4] }, 4, aspect = 1f)
        assertEquals(0f to 0f, grid.range(0.5f, 0f, 0.4f, skip = 0f, framing = Framing(x = 0f)))
        assertEquals(1f to 1f, grid.range(0.5f, 0.1f, 0.4f, skip = 0f, framing = Framing(mirror = true)))
    }

    @Test fun `open apps are read from Android's list without the home and recents screens`() {
        fun root(id: Int, type: String, vararg tasks: String) =
            "RootTask id=$id bounds=[0,0][1080,2340] displayId=0 userId=0\n" +
                " configuration={1.0 310mcc260mnc [en_US] winConfig={ mBounds=Rect(0, 0 - 1080, 2340) mWindowingMode=fullscreen mActivityType=$type mAlwaysOnTop=undefined}}\n" +
                tasks.joinToString("") { "  $it\n" } + "\n"
        val text = root(1, "home", "taskId=2: app.tarn/app.tarn.LauncherActivity bounds=[0,0][1080,2340] userId=0 visible=true topActivity=ComponentInfo{app.tarn/app.tarn.LauncherActivity}") +
            root(40, "standard", "taskId=40: com.whatsapp/com.whatsapp.Main bounds=[0,0][1080,2340] userId=0 visible=false topActivity=ComponentInfo{com.whatsapp/com.whatsapp.HomeActivity}") +
            root(41, "undefined", "taskId=42: org.a_b.mail/.Main bounds=[0,0][540,2340] userId=10 visible=false", "taskId=43: unknown bounds=[0,0][540,2340] userId=0 visible=false") +
            root(50, "recents", "taskId=51: com.sec.android.app.launcher/com.android.quickstep.RecentsActivity bounds=[0,0][1080,2340] userId=0 visible=false")
        assertEquals(listOf(OpenTask(40, "com.whatsapp", 0), OpenTask(42, "org.a_b.mail", 10)), parseTasks(text))
        assertEquals(emptyList<OpenTask>(), parseTasks("Error: Security exception"))
    }

    @Test fun `range looks only at the part of the picture on that side of the screen`() {
        // Black, grey, white and grey columns; the picture is twice as wide as the screen, so the middle two show.
        val columns = floatArrayOf(0f, 0.25f, 1f, 0.5f)
        val grid = GreyGrid(FloatArray(16) { columns[it % 4] }, 4, aspect = 1f)
        assertEquals(0.25f to 0.25f, grid.range(0.5f, 0f, 0.4f, skip = 0f))
        assertEquals(1f to 1f, grid.range(0.5f, 0.6f, 0.9f, skip = 0f))
        assertEquals(0f to 1f, grid.range(1f, skip = 0f))
    }
}

class FavouritesTest {
    @Test fun `toggle adds then removes`() {
        assertEquals(listOf("a", "b"), listOf("a").toggled("b"))
        assertEquals(listOf("a"), listOf("a", "b").toggled("b"))
    }

    @Test fun `new order leaves missing apps in place and ignores a stale list`() {
        val saved = listOf("a", "gone", "b", "c")
        assertEquals(listOf("c", "gone", "a", "b"), saved.reorderedAs(listOf("c", "a", "b")))
        assertEquals(saved, saved.reorderedAs(listOf("c", "removed", "a")))
    }

    @Test fun `dragged row lands once halfway over a neighbour`() {
        val heights = listOf(60f, 60f, 80f, 60f)
        assertEquals(Drop(0, 29f), dropFor(heights, 0, 29f))
        assertEquals(Drop(1, -29f), dropFor(heights, 0, 31f))
        assertEquals(Drop(2, 0f), dropFor(heights, 0, 140f))
        assertEquals(Drop(3, 800f), dropFor(heights, 0, 1000f))
        assertEquals(Drop(1, 0f), dropFor(heights, 3, -140f))
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").withMoved(0, 2))
    }

    @Test fun `move steps over missing apps and stops at the ends`() {
        val saved = listOf("a", "gone", "b")
        assertEquals(listOf("b", "gone", "a"), saved.movedBy("b", -1, setOf("a", "b")))
        assertEquals(saved, saved.movedBy("a", -1, setOf("a", "b")))
        assertEquals(saved, saved.movedBy("gone", 1, setOf("a", "b")))
    }
}

class HistoryTest {
    @Test fun `history keeps the newest, each once`() {
        val pizza = PastSearch.Elsewhere("Pizza", SearchPlace.WEB)
        val inStore = PastSearch.Elsewhere("pizza", SearchPlace.PLAY_STORE)
        val history = listOf(pizza, inStore).remembering(PastSearch.Elsewhere("pizza", SearchPlace.WEB))
        assertEquals(listOf(PastSearch.Elsewhere("pizza", SearchPlace.WEB), inStore), history)
        assertEquals(listOf(inStore), history.forgetting(pizza))
        val many = (1..30).fold(emptyList<PastSearch>()) { all, n -> all.remembering(PastSearch.App("$n")) }
        assertEquals(HISTORY_LIMIT, many.size)
        assertEquals(PastSearch.App("30"), many.first())
    }
}
