package com.naryzach.ironlog.wear.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The phone and the watch each compile their own copy of WearProtocol.kt. If the two ever differ, one side sends or
 * expects something the other can't read, and nothing at build time would say so.
 */
class WearProtocolCopyTest {
    private val relative = "src/main/java/com/naryzach/ironlog/wear/protocol/WearProtocol.kt"

    @Test fun `the watch and phone copies of the protocol are identical`() {
        // unit tests run with the module folder (wear/) as the working directory
        val watch = File(relative)
        val phone = File("../app/$relative")
        assertTrue("missing ${watch.absolutePath}", watch.exists())
        assertTrue("missing ${phone.absolutePath}", phone.exists())
        assertEquals(
            "app/ and wear/ have different WearProtocol.kt; copy one over the other",
            phone.readText().replace("\r\n", "\n"),
            watch.readText().replace("\r\n", "\n"),
        )
    }
}
