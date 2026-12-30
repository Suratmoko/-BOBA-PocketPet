package com.boba.pet

import org.junit.Assert.assertEquals
import org.junit.Test

class TouchRulesTest {
    @Test fun tapPetAndDragAreSeparate() {
        assertEquals(Move.TAP, classifyMove(16f, 16f, 80f))
        assertEquals(Move.PET, classifyMove(40f, 16f, 80f))
        assertEquals(Move.PET, classifyMove(80f, 16f, 80f))
        assertEquals(Move.DRAG, classifyMove(81f, 16f, 80f))
    }
}
