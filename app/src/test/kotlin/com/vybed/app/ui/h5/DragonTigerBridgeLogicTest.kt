package com.vybed.app.ui.h5

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Dragon Tiger `window.a` bridge protocol. */
class DragonTigerBridgeLogicTest {

    @Test
    fun parse_deal_withAmountChoiceAndRequestId() {
        val request = parseDragonTigerBridgeRequest(
            """{"req":"g1","action":"deal","amount":5000,"choice":"dragon","request_id":"abc-123"}""",
        )
        assertEquals("deal", request?.action)
        assertEquals("g1", request?.req)
        assertEquals(5000L, request?.amount)
        assertEquals("dragon", request?.choice)
        assertEquals("abc-123", request?.requestId)
    }

    @Test
    fun parse_actionVariants_normalise() {
        assertEquals("state", parseDragonTigerBridgeRequest("""{"action":"state"}""")?.action)
        assertEquals("my_deals", parseDragonTigerBridgeRequest("""{"action":"my-deals"}""")?.action)
        assertEquals("my_deals", parseDragonTigerBridgeRequest("""{"action":"myDeals"}""")?.action)
        assertEquals("balance", parseDragonTigerBridgeRequest("""{"action":"balance"}""")?.action)
        assertEquals(
            "open_recharge",
            parseDragonTigerBridgeRequest("""{"action":"open_recharge"}""")?.action,
        )
        assertEquals(
            "open_recharge",
            parseDragonTigerBridgeRequest("""{"action":"open-recharge"}""")?.action,
        )
        assertNull(parseDragonTigerBridgeRequest("""{"action":"nope"}"""))
        assertNull(parseDragonTigerBridgeRequest("""{}"""))
    }

    @Test
    fun result_spreadsServerAsIs_andEchoesIds() {
        val server = Json.parseToJsonElement(
            """{"ok":true,"result":"dragon","payout":10000}""",
        )
        val result = Json.parseToJsonElement(
            aviatorResultJson("deal", "req-1", server, req = "g9"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("deal", result["action"]?.jsonPrimitive?.content)
        assertEquals("req-1", result["request_id"]?.jsonPrimitive?.content)
        assertEquals("g9", result["req"]?.jsonPrimitive?.content)
        assertTrue(result.containsKey("result"))
        assertTrue(result.containsKey("data"))
    }

    @Test
    fun openRecharge_replyOk() {
        val result = Json.parseToJsonElement(
            dragontigerOpenRechargeJson(req = "g3"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("open_recharge", result["action"]?.jsonPrimitive?.content)
        assertEquals("g3", result["req"]?.jsonPrimitive?.content)
    }
}
