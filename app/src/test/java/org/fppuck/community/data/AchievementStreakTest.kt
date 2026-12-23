package org.fppuck.community.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementStreakTest {
    @Test fun firstOpenStartsAtOne() = assertEquals(1, AchievementProgress.nextStreak(null, 20_000, 0))
    @Test fun sameDayKeepsStreak() = assertEquals(4, AchievementProgress.nextStreak(20_000, 20_000, 4))
    @Test fun nextDayAddsOne() = assertEquals(5, AchievementProgress.nextStreak(20_000, 20_001, 4))
    @Test fun skippedDayResets() = assertEquals(1, AchievementProgress.nextStreak(20_000, 20_002, 4))
    @Test fun clockMovedBackResets() = assertEquals(1, AchievementProgress.nextStreak(20_000, 19_999, 4))
}
