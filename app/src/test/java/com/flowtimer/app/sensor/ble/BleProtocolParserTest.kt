package com.flowtimer.app.sensor.ble

import com.flowtimer.sensor.domain.SampleTimingQuality
import com.flowtimer.sensor.domain.SensorSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Plan §5.4: parser stays a pure byte conversion; timing metadata is honest. */
class BleProtocolParserTest {
    private fun sample(i: Int) =
        SensorSample(
            timestampMs = 1000L + i * 20L,
            ax = 0.100 + i * 0.001,
            ay = -0.200,
            az = 1.0,
            gx = 10.0 * (i + 1),
            gy = -20.0,
            gz = 30.0,
        )

    @Test
    fun `v2 batch parses scales timestamps and exact timing`() {
        val input = (0 until 4).map { sample(it) }
        val parsed = BleProtocolParser.parseBatch(BleProtocolParser.encodeBatch(1000, input, protocolVersion = 2))
        assertEquals(4, parsed.size)
        assertEquals(listOf(1000L, 1020L, 1040L, 1060L), parsed.map { it.timestampMs })
        parsed.forEach { sample ->
            assertEquals(SampleTimingQuality.EXACT, sample.timingQuality)
            assertEquals(2, sample.protocolVersion)
        }
        // Raw int16 values round-trip through the 0.001 g / 0.02 deg/s scales.
        assertEquals(0.100, parsed[0].ax, 1e-9)
        assertEquals(10.0, parsed[0].gx, 1e-9)
        assertEquals(40.0, parsed[3].gx, 1e-9)
    }

    @Test
    fun `v1 batch uses the legacy gyro scale and unknown timing`() {
        val input = (0 until 4).map { sample(it) }
        val parsed = BleProtocolParser.parseBatch(BleProtocolParser.encodeBatch(2000, input, protocolVersion = 1))
        assertEquals(1, parsed.first().protocolVersion)
        assertEquals(SampleTimingQuality.UNKNOWN, parsed.first().timingQuality)
        assertEquals(10.0, parsed[0].gx, 1e-9)
    }

    @Test
    fun `malformed lengths and unknown versions are rejected`() {
        assertThrows(BleProtocolException::class.java) {
            BleProtocolParser.parseBatch(ByteArray(51))
        }
        val unknownVersion = BleProtocolParser.encodeBatch(0, (0 until 4).map { sample(it) }, protocolVersion = 2)
        unknownVersion[4] = 9
        assertThrows(BleProtocolException::class.java) {
            BleProtocolParser.parseBatch(unknownVersion)
        }
        assertThrows(BleProtocolException::class.java) {
            BleProtocolParser.timestampOf(ByteArray(3))
        }
    }
}
