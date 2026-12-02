package com.upchiapas.misprestamos.core.notifications

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncEventBusTest {

    @Test
    fun `emit entrega eventos de sincronizacion a suscriptores activos`() = runTest {
        val bus = SyncEventBus()
        var received: SyncTopic? = null

        val job = launch {
            received = bus.events.first()
        }

        testScheduler.runCurrent()
        bus.emit(SyncTopic.LOANS)
        job.join()

        assertEquals(SyncTopic.LOANS, received)
    }
}
