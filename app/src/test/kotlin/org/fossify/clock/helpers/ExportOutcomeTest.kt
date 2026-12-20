package org.fossify.clock.helpers

import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportOutcomeTest {
    @Test fun successIsReportedOnceAndOnlyAfterClose() {
        val effects = mutableListOf<String>()
        val sink = object : OutputStream() {
            override fun write(b: Int) { effects += "write" }
            override fun close() { effects += "close" }
        }
        exportWithOneOutcome({ sink }, { it.write(0) }, { effects += "result $it" })
        assertEquals(listOf("write", "close", "result true"), effects)
    }

    @Test fun nullWriteFailureAndCloseFailureEachReportExactlyOneFailure() {
        for (mode in listOf("null", "write", "close")) {
            val outcomes = mutableListOf<Boolean>()
            val sink = object : OutputStream() {
                override fun write(b: Int) { if (mode == "write") throw IOException("fixture") }
                override fun close() { if (mode == "close") throw IOException("fixture") }
            }
            exportWithOneOutcome({ if (mode == "null") null else sink }, { it.write(0) }, { outcomes += it })
            assertEquals(listOf(false), outcomes)
        }
    }
}
