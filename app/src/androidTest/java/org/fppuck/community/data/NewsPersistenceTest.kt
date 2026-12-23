package org.fppuck.community.data

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class NewsPersistenceTest {
    @Test fun profilesSurviveSeparateAppProcesses() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.containsKey("newsPersistenceStage"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val run = requireNotNull(args.getString("newsPersistenceRun"))
        val first = "uid/test-first-$run"
        val second = "uid/test-second-$run"
        val items = News.cached(context)
        assertTrue(items.size >= 2)
        val a = items[0].id
        val b = items[1].id
        if (args.getString("newsPersistenceStage") == "write") {
            assertTrue(News.opened(context, first).isEmpty())
            assertTrue(News.opened(context, second).isEmpty())
            News.mark(context, first, setOf(a))
            News.mark(context, second, setOf(b))
        }
        assertEquals(setOf(a), News.opened(context, first))
        assertEquals(setOf(b), News.opened(context, second))
    }
}
