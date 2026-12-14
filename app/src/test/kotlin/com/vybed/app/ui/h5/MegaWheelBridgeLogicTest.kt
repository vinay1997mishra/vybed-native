package com.vybed.app.ui.h5

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Mega Wheel `window.a` bridge protocol. */
class MegaWheelBridgeLogicTest {

    @Test
    fun parse_spin_withAmountAndRequestId() {
        val request = parseMegaWheelBridgeRequest(
            """{"req":"g1","action":"spin","amount":5000,"request_id":"abc-123"}""",
        )
        assertEquals("spin", request?.action)
        assertEquals("g1", request?.req)
        assertEquals(5000L, request?.amount)
        assertEquals("abc-123", request?.requestId)
    }

    @Test
    fun parse_actionVariants_normalise() {
        assertEquals("state", parseMegaWheelBridgeRequest("""{"action":"state"}""")?.action)
        assertEquals("my_spins", parseMegaWheelBridgeRequest("""{"action":"my-spins"}""")?.action)
        assertEquals("my_spins", parseMegaWheelBridgeRequest("""{"action":"mySpins"}""")?.action)
        assertEquals("balance", parseMegaWheelBridgeRequest("""{"action":"balance"}""")?.action)
        assertEquals(
            "open_recharge",
            parseMegaWheelBridgeRequest("""{"action":"open_recharge"}""")?.action,
        )
        assertEquals(
            "open_recharge",
            parseMegaWheelBridgeRequest("""{"action":"open-recharge"}""")?.action,
        )
        assertNull(parseMegaWheelBridgeRequest("""{"action":"nope"}"""))
        assertNull(parseMegaWheelBridgeRequest("""{}"""))
    }

    @Test
    fun result_spreadsServerAsIs_andEchoesIds() {
        val server = Json.parseToJsonElement(
            """{"ok":true,"result":{"segment":0,"multiplier":100},"win":50000}""",
        )
        val result = Json.parseToJsonElement(
            aviatorResultJson("spin", "req-1", server, req = "g9"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("spin", result["action"]?.jsonPrimitive?.content)
        assertEquals("req-1", result["request_id"]?.jsonPrimitive?.content)
        assertEquals("g9", result["req"]?.jsonPrimitive?.content)
        assertTrue(result.containsKey("result"))
        assertTrue(result.containsKey("data"))
    }

    @Test
    fun openRecharge_replyOk() {
        val result = Json.parseToJsonElement(
            megawheelOpenRechargeJson(req = "g3"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("open_recharge", result["action"]?.jsonPrimitive?.content)
        assertEquals("g3", result["req"]?.jsonPrimitive?.content)
    }
}
