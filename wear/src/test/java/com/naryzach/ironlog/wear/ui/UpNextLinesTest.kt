package com.naryzach.ironlog.wear.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UpNextLinesTest {
    @Test fun theNameGetsItsOwnLine() {
        assertEquals(listOf("Bench Press", "Set 4 of 4 · 185 lb × 6"), upNextLines("Set 4 of 4 · Bench Press · 185 lb × 6"))
    }

    @Test fun aNameContainingTheSeparatorStaysWhole() {
        assertEquals(listOf("Push · Pull", "Drop set · 40s"), upNextLines("Drop set · Push · Pull · 40s"))
    }

    @Test fun anythingElseIsShownAsItIs() {
        assertEquals(listOf("Almost there"), upNextLines("Almost there"))
    }
}
