package io.github.kiwiwhale.kiwi.voice.connection

import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin

/** One 20 ms (usually) piece of what a member said, still Opus encoded. */
class VoiceFrame(val userId: String, val opus: ByteArray, val timestamp: Int)

/** A recording in progress. Closing it finishes the file. */
class Recording internal constructor(private val job: Job) {
    suspend fun stop() = job.cancelAndJoin()
}
