package com.flowtimer.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RestMapTest {

    @Test
    fun encode_then_decode_roundtrips() {
        val map = mapOf("bench" to 60, "curl" to 120, "squat" to 180)
        assertThat(decodeRestMap(encodeRestMap(map))).isEqualTo(map)
    }

    @Test
    fun decode_blank_or_null_is_empty() {
        assertThat(decodeRestMap(null)).isEmpty()
        assertThat(decodeRestMap("")).isEmpty()
        assertThat(decodeRestMap("   ")).isEmpty()
    }

    @Test
    fun decode_skips_malformed_entries() {
        assertThat(decodeRestMap("bench=60;;curl=abc;=120;legs=90")).isEqualTo(
            mapOf("bench" to 60, "legs" to 90),
        )
    }

    @Test
    fun encode_empty_map_is_empty_string() {
        assertThat(encodeRestMap(emptyMap())).isEmpty()
    }
}
