package com.example.labtools.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** An empty in-memory database (no seed data). */
fun emptyDb(): LabToolsDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LabToolsDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/** An in-memory database seeded as the app's is on first creation. */
fun seededDb(): LabToolsDatabase =
    LabToolsDatabase.inMemory(ApplicationProvider.getApplicationContext())

/**
 * Collects a Flow on a background thread so a test can wait for the emission
 * it expects. Room may re-emit an unchanged list, so [awaitMatching] skips
 * emissions until one matches.
 */
class FlowRecorder<T>(flow: Flow<T>, scope: CoroutineScope) {
    private val channel = Channel<T>(Channel.UNLIMITED)
    private val job: Job = scope.launch(Dispatchers.IO) { flow.collect { channel.send(it) } }

    suspend fun awaitMatching(timeoutMs: Long = 5_000, predicate: (T) -> Boolean): T = withTimeout(timeoutMs) {
        var item = channel.receive()
        while (!predicate(item)) item = channel.receive()
        item
    }

    fun cancel() = job.cancel()
}
