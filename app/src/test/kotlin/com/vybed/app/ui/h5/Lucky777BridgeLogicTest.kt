package com.vybed.app.ui.h5

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Lucky 777 `window.a` bridge protocol. */
class Lucky777BridgeLogicTest {

    @Test
    fun parse_spin_withAmountAndRequestId() {
        val request = parseLucky777BridgeRequest(
            """{"req":"g1","action":"spin","amount":5000,"request_id":"abc-123"}""",
        )
        assertEquals("spin", request?.action)
        assertEquals("g1", request?.req)
        assertEquals(5000L, request?.amount)
        assertEquals("abc-123", request?.requestId)
    }

    @Test
    fun parse_actionVariants_normalise() {
        assertEquals("state", parseLucky777BridgeRequest("""{"action":"state"}""")?.action)
        assertEquals("my_spins", parseLucky777BridgeRequest("""{"action":"my-spins"}""")?.action)
        assertEquals("my_spins", parseLucky777BridgeRequest("""{"action":"mySpins"}""")?.action)
        assertEquals("balance", parseLucky777BridgeRequest("""{"action":"balance"}""")?.action)
        assertEquals(
            "open_recharge",
            parseLucky777BridgeRequest("""{"action":"open_recharge"}""")?.action,
        )
        assertEquals(
            "open_recharge",
            parseLucky777BridgeRequest("""{"action":"open-recharge"}""")?.action,
        )
        assertNull(parseLucky777BridgeRequest("""{"action":"nope"}"""))
        assertNull(parseLucky777BridgeRequest("""{}"""))
    }

    @Test
    fun result_spreadsServerAsIs_andEchoesIds() {
        val server = Json.parseToJsonElement(
            """{"ok":true,"result":{"symbols":[7,7,7]},"win":50000}""",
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
            lucky777OpenRechargeJson(req = "g3"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("open_recharge", result["action"]?.jsonPrimitive?.content)
        assertEquals("g3", result["req"]?.jsonPrimitive?.content)
    }
}
