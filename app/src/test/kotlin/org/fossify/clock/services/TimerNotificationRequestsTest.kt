package org.fossify.clock.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerNotificationRequestsTest {
    @Test fun stoppedOrDestroyedServiceCannotLetAQueuedReadPublish() {
        val requests = TimerNotificationRequests()
        assertNull(requests.begin())
        requests.start()
        val beforeStop = requireNotNull(requests.begin())
        requests.stop()
        assertFalse(requests.isCurrent(beforeStop))
        assertNull(requests.begin())
    }

    @Test fun priorRunCannotPublishIntoRestartAndOnlyLatestRefreshApplies() {
        val requests = TimerNotificationRequests()
        requests.start()
        val olderRun = requireNotNull(requests.begin())
        requests.start()
        val olderRead = requireNotNull(requests.begin())
        val latest = requireNotNull(requests.begin())
        assertFalse(requests.isCurrent(olderRun))
        assertFalse(requests.isCurrent(olderRead))
        assertTrue(requests.isCurrent(latest))
    }
}
