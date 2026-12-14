package com.mrctool.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueryTypeDetectorTest {

    @Test
    fun `detects 24 hex characters as cdk`() {
        assertEquals(QueryType.CDK, QueryTypeDetector.detect("0123456789abcdef01234567"))
        assertEquals(QueryType.CDK, QueryTypeDetector.detect("0123456789ABCDEF01234567"))
    }

    @Test
    fun `detects WeN and ALN order ids`() {
        assertEquals(
            QueryType.ORDER_ID,
            QueryTypeDetector.detect("WeN20250101000000abcdefghijklmn"),
        )
        assertEquals(
            QueryType.ORDER_ID,
            QueryTypeDetector.detect("ALN20250101000000abcdefghijklmn"),
        )
    }

    @Test
    fun `returns null for ambiguous input`() {
        assertNull(QueryTypeDetector.detect("hello"))
        assertNull(QueryTypeDetector.detect("0badf00d"))
        assertNull(QueryTypeDetector.detect("WeN123"))
        assertNull(QueryTypeDetector.detect("   "))
    }

    @Test
    fun `manual override wins over detection`() {
        val cdkInput = "0123456789abcdef01234567"
        assertEquals(
            QueryType.ORDER_ID,
            QueryTypeDetector.resolve(cdkInput, QueryType.ORDER_ID),
        )
        assertEquals(
            QueryType.CDK,
            QueryTypeDetector.resolve("not-a-cdk", QueryType.CDK),
        )
        assertEquals(
            QueryType.CDK,
            QueryTypeDetector.resolve(cdkInput, QueryType.AUTO),
        )
    }
}
