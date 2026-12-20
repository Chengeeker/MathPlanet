package com.game.maths

import android.media.AudioTrack
import org.junit.Assert.*
import org.junit.Test

class DeviceAudioPolicyTest {
    @Test fun aNewStaticTrackBecomesReadyAfterOneCompleteWrite() {
        for (initial in listOf(AudioTrack.STATE_NO_STATIC_DATA, AudioTrack.STATE_INITIALIZED)) {
            var state = initial
            var writes = 0
            prefillStaticPcm(9600, { state }) {
                writes++
                state = AudioTrack.STATE_INITIALIZED
                9600
            }
            assertEquals(1, writes)
        }
    }

    @Test fun aShortStaticWriteCannotBeAppendedOrPlayed() {
        for (amount in listOf(-3, 0, 4, 9596)) {
            var writes = 0
            val failure = runCatching {
                prefillStaticPcm(9600, { AudioTrack.STATE_INITIALIZED }) { writes++; amount }
            }.exceptionOrNull()
            assertTrue(failure is IllegalStateException)
            assertEquals(1, writes)
        }
    }

    @Test fun brokenAndStillEmptyStaticTracksFailBeforePlayback() {
        for (state in listOf(AudioTrack.STATE_UNINITIALIZED, AudioTrack.STATE_NO_STATIC_DATA)) {
            var writes = 0
            val failure = runCatching {
                prefillStaticPcm(9600, { state }) { writes++; 9600 }
            }.exceptionOrNull()
            assertTrue(failure is IllegalStateException)
            assertEquals(if (state == AudioTrack.STATE_UNINITIALIZED) 0 else 1, writes)
        }
    }

    @Test fun tabletsUsePcmForInitialAudioPreferenceButPhonesKeepTheirPreference() {
        assertTrue(DeviceAudioPolicy.isTablet(800, 4))
        assertTrue(DeviceAudioPolicy.isTablet(590, 3))
        assertFalse(DeviceAudioPolicy.isTablet(392, 2))
        assertTrue(DeviceAudioPolicy.usePcmOnUpgrade(tablet = true, migrated = false))
        assertFalse(DeviceAudioPolicy.usePcmOnUpgrade(tablet = true, migrated = true))
        assertFalse(DeviceAudioPolicy.usePcmOnUpgrade(tablet = false, migrated = false))
    }

    @Test fun neverRestartsAnAlreadyAudibleVoicePhrase() {
        assertTrue(DeviceAudioPolicy.canFallbackAfterFailure(false, true))
        assertFalse(DeviceAudioPolicy.canFallbackAfterFailure(true, true))
        assertFalse(DeviceAudioPolicy.canFallbackAfterFailure(false, false))
    }

    @Test fun tabletPcmPrebufferIsLargeEnoughForStableSoftwarePlayback() {
        val target = DeviceAudioPolicy.streamBufferBytes(16384)
        assertTrue(target >= 48000 * 4 * 18 / 10)
        assertEquals(0, target % 4)
        val start = DeviceAudioPolicy.initialBytesForPrebuffer(target, 600000)
        assertTrue(start > 100000)
        assertTrue(start < target)
        assertEquals(0, start % 4)
        assertEquals(0, DeviceAudioPolicy.initialBytesForPrebuffer(target, 0))
        assertEquals(2048, DeviceAudioPolicy.initialBytesForPrebuffer(target, 2048))
        assertEquals(0, DeviceAudioPolicy.streamBufferBytes(1) % 4)
    }
}
