package org.fold.live

import org.junit.Assert.*
import org.junit.Test

class FoldServiceCheckTest {
    private val own = "org.foldlive/org.fold.live.StandaloneService"
    private val duo = "org.duofold.live/org.duofold.live.StandaloneService"
    private val duoShort = "org.duofold.live/.StandaloneService"

    @Test fun bothInEitherOrderWarn() {
        assertEquals("Duo Fold Live", FoldServiceCheck.other("org.foldlive", sequenceOf(own, duo)))
        assertEquals("Duo Fold Live", FoldServiceCheck.other("org.foldlive", sequenceOf(duoShort, own)))
        assertEquals("Fold Live", FoldServiceCheck.other("org.duofold.live", sequenceOf(own, duo)))
    }
    @Test fun onlyOneOrNeitherDoesNotWarn() {
        for (ids in listOf(emptyList(), listOf(own), listOf(duo), listOf(own, own)))
            assertNull(FoldServiceCheck.other("org.foldlive", ids.asSequence()))
    }
    @Test fun unrelatedComponentsCannotTriggerWarning() {
        assertNull(FoldServiceCheck.other("org.foldlive", sequenceOf(own, "", "org.duofold.live/.Other",
            "org.duofold.fake/org.duofold.live.StandaloneService", "org.duofold.live", "org.duofold.live/org.fold.live.StandaloneService")))
        assertNull(FoldServiceCheck.other("unknown", sequenceOf(own, duo)))
    }
}
