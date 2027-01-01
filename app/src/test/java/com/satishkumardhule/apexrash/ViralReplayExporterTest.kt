package com.satishkumardhule.apexrash

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.DirectorCutReplay
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.ViralReplayExporter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViralReplayExporterTest {

    @Test
    fun directorCutCapturesUpToTenSecondsAndKeepsHighestPriorityHighlight() {
        val replay = DirectorCutReplay()
        val base = RashUiState(screen = RashScreen.RACE, overlay = RashOverlay.None, countdownTimer = 0f)

        // Feed 650 frames @ divider 2 -> caps cleanly at MAX_FRAMES (300 frames = ~10s @ 30 Hz)
        for (i in 0 until 650) {
            replay.record(base.copy(playerZ = i.toFloat(), playerSpeed = 120f + (i % 40)))
        }
        replay.markHighlight(
            eventType = "BAITED_ESCAPE",
            badgeTitle = "BAITED!",
            payoutText = "+$175",
            rivalQuote = "Hey! That was my lane!",
            accentArgb = 0xFF22D3EE,
            priority = 2
        )
        replay.markHighlight(
            eventType = "POLICE_TAKEDOWN",
            badgeTitle = "COP WRECKED",
            payoutText = "+$500",
            rivalQuote = "Dispatch, interceptor down!",
            accentArgb = 0xFF38BDF8,
            priority = 5
        )
        // Lower priority event should not overwrite higher priority clip badge
        replay.markHighlight(
            eventType = "BAITED_ESCAPE",
            badgeTitle = "BAITED!",
            payoutText = "+$175",
            rivalQuote = "Lower priority quote",
            accentArgb = 0xFF22D3EE,
            priority = 1
        )

        replay.start(base.copy(playerZ = 700f, playerSpeed = 165f))
        val export = replay.snapshotClipForExport()
        assertEquals(DirectorCutReplay.MAX_FRAMES, export.frames.size)
        assertNotNull(export.highlight)
        assertEquals("POLICE_TAKEDOWN", export.highlight?.eventType)
        assertEquals("+$500", export.highlight?.payoutText)

        replay.clear()
        val afterClear = replay.snapshotClipForExport()
        assertTrue(afterClear.frames.isEmpty())
        assertNull(afterClear.highlight)
    }

    @Test
    fun exporterFallsBackGracefullyWhenEncoderUnavailable() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val replay = DirectorCutReplay()
        val state = RashUiState(screen = RashScreen.RACE, overlay = RashOverlay.None, playerSpeed = 140f)
        replay.record(state, force = true)
        replay.start(state)

        val result = ViralReplayExporter.exportVerticalMp4(
            context = context,
            clipData = replay.snapshotClipForExport(),
            encoderCheck = { false }
        )
        assertTrue(
            "Expected graceful Unavailable result when H.264 encoder is missing",
            result is ViralReplayExporter.ExportResult.Unavailable
        )
    }

    @Test
    fun exporterFailsCleanlyOnEmptyClip() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val replay = DirectorCutReplay()
        val result = ViralReplayExporter.exportVerticalMp4(
            context = context,
            clipData = replay.snapshotClipForExport(),
            encoderCheck = { true }
        )
        assertTrue(result is ViralReplayExporter.ExportResult.Failed)
    }
}
