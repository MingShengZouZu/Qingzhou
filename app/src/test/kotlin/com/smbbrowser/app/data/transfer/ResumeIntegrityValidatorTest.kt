package com.smbbrowser.app.data.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeIntegrityValidatorTest {

    @Test
    fun decideResumeOffset_resumesOnlyWhenLiveIdentityMatchesAndPartIsValid() {
        val id = RemoteFileIdentity(size = 10_000L, lastModifiedMillis = 1_700_000_000_000L)
        val decision = ResumeIntegrityValidator.decideResumeOffset(
            cachedIdentity = id,
            liveIdentity = id,
            partLength = 4_096L,
        )
        assertEquals(ResumeDecision.ResumeFrom(4_096L), decision)
    }

    @Test
    fun decideResumeOffset_restartsWhenRemoteSizeOrMtimeChangesOrStatUnavailable() {
        val cached = RemoteFileIdentity(size = 10_000L, lastModifiedMillis = 1_700_000_000_000L)

        // Remote size changed
        assertTrue(
            ResumeIntegrityValidator.decideResumeOffset(
                cachedIdentity = cached,
                liveIdentity = cached.copy(size = 12_000L),
                partLength = 4_096L,
            ) is ResumeDecision.RestartFromZero,
        )

        // Remote mtime changed
        assertTrue(
            ResumeIntegrityValidator.decideResumeOffset(
                cachedIdentity = cached,
                liveIdentity = cached.copy(lastModifiedMillis = 1_700_000_099_000L),
                partLength = 4_096L,
            ) is ResumeDecision.RestartFromZero,
        )

        // Live stat failed -> fail-safe restart from 0
        assertTrue(
            ResumeIntegrityValidator.decideResumeOffset(
                cachedIdentity = cached,
                liveIdentity = null,
                partLength = 4_096L,
            ) is ResumeDecision.RestartFromZero,
        )
    }

    @Test
    fun verifyCompletedPart_rejectsTruncatedOrMidDownloadModifiedFile() {
        val initial = RemoteFileIdentity(size = 8_192L, lastModifiedMillis = 1_700_000_000_000L)

        // Exact match -> Valid
        assertEquals(
            CompletionCheckResult.Valid,
            ResumeIntegrityValidator.verifyCompletedPart(
                actualPartLength = 8_192L,
                initialIdentity = initial,
                postDownloadIdentity = initial,
            ),
        )

        // Truncated part -> Corrupted
        assertTrue(
            ResumeIntegrityValidator.verifyCompletedPart(
                actualPartLength = 8_000L,
                initialIdentity = initial,
                postDownloadIdentity = initial,
            ) is CompletionCheckResult.Corrupted,
        )

        // Remote file overwritten during transfer -> Corrupted
        assertTrue(
            ResumeIntegrityValidator.verifyCompletedPart(
                actualPartLength = 8_192L,
                initialIdentity = initial,
                postDownloadIdentity = initial.copy(lastModifiedMillis = 1_700_000_050_000L),
            ) is CompletionCheckResult.Corrupted,
        )
    }
}
