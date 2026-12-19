package com.example.flock

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.ComposeTestRule

/**
 * v137: time goes on after what was just written is sent on, as a phone does between frames. With the clock held by the test and no
 * drawing moving, nothing else sends it (before, a drawing running out of sight did).
 */
fun ComposeTestRule.step(ms: Long) { Snapshot.sendApplyNotifications(); mainClock.advanceTimeBy(ms) }
