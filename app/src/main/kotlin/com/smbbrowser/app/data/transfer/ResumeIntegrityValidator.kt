package com.smbbrowser.app.data.transfer

data class RemoteFileIdentity(
    val size: Long,
    val lastModifiedMillis: Long,
)

sealed interface ResumeDecision {
    data class ResumeFrom(val offset: Long) : ResumeDecision
    data class RestartFromZero(val reason: String) : ResumeDecision
}

sealed interface CompletionCheckResult {
    data object Valid : CompletionCheckResult
    data class Corrupted(val reason: String) : CompletionCheckResult
}

/**
 * Pure integrity validator for resumable remote downloads.
 * Ensures a cached `.part` file is never concatenated onto a modified remote file,
 * and an incomplete/changed file is never committed to user storage.
 */
object ResumeIntegrityValidator {

    fun decideResumeOffset(
        cachedIdentity: RemoteFileIdentity,
        liveIdentity: RemoteFileIdentity?,
        partLength: Long,
    ): ResumeDecision {
        if (liveIdentity == null) {
            return ResumeDecision.RestartFromZero("无法确认远端文件实时身份，安全从头下载")
        }
        if (liveIdentity.size <= 0L) {
            return ResumeDecision.RestartFromZero("远端文件为空或大小未知")
        }
        if (cachedIdentity.size > 0L && liveIdentity.size != cachedIdentity.size) {
            return ResumeDecision.RestartFromZero("远端文件大小已变化，已废弃旧分片")
        }
        if (cachedIdentity.lastModifiedMillis > 0L &&
            liveIdentity.lastModifiedMillis > 0L &&
            liveIdentity.lastModifiedMillis != cachedIdentity.lastModifiedMillis
        ) {
            return ResumeDecision.RestartFromZero("远端文件修改时间已变化，已废弃旧分片")
        }
        if (partLength !in 1L until liveIdentity.size) {
            return ResumeDecision.RestartFromZero("本地分片长度无效")
        }
        return ResumeDecision.ResumeFrom(partLength)
    }

    fun verifyCompletedPart(
        actualPartLength: Long,
        initialIdentity: RemoteFileIdentity?,
        postDownloadIdentity: RemoteFileIdentity?,
    ): CompletionCheckResult {
        val expectedSize = postDownloadIdentity?.size?.takeIf { it > 0L }
            ?: initialIdentity?.size?.takeIf { it > 0L }

        if (expectedSize != null && actualPartLength != expectedSize) {
            return CompletionCheckResult.Corrupted(
                "下载文件大小不一致（实际 $actualPartLength 字节，预期 $expectedSize 字节），已中止保存",
            )
        }
        if (initialIdentity != null && postDownloadIdentity != null) {
            val sizeChanged = initialIdentity.size > 0L &&
                postDownloadIdentity.size > 0L &&
                initialIdentity.size != postDownloadIdentity.size
            val mtimeChanged = initialIdentity.lastModifiedMillis > 0L &&
                postDownloadIdentity.lastModifiedMillis > 0L &&
                initialIdentity.lastModifiedMillis != postDownloadIdentity.lastModifiedMillis
            if (sizeChanged || mtimeChanged) {
                return CompletionCheckResult.Corrupted("下载过程中远端文件被修改，已丢弃损坏分片，请重试")
            }
        }
        return CompletionCheckResult.Valid
    }
}
