package com.boba.pet

enum class Move { TAP, PET, DRAG }

/** Decides what a finger movement means, from the farthest distance it reached. */
fun classifyMove(farthest: Float, slop: Float, dragThreshold: Float) = when {
    farthest > dragThreshold -> Move.DRAG
    farthest > slop -> Move.PET
    else -> Move.TAP
}
