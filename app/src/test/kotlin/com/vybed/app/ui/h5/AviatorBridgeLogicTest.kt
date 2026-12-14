package com.vybed.app.ui.h5

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Aviator `window.a` bridge protocol. */
class AviatorBridgeLogicTest {

    @Test
    fun parse_bet_withAutoCashout() {
        val request = parseAviatorBridgeRequest(
            """{"req":"g1","action":"bet","amount":5000,"request_id":"abc-123","auto_cashout":2.5}""",
        )
        assertEquals("bet", request?.action)
        assertEquals("g1", request?.req)
        assertEquals(5000L, request?.amount)
        assertEquals("abc-123", request?.requestId)
        assertEquals(2.5, request?.autoCashout)
    }

    @Test
    fun parse_actionVariants_normalise() {
        assertEquals("my_bets", parseAviatorBridgeRequest("""{"action":"my-bets"}""")?.action)
        assertEquals("cashout", parseAviatorBridgeRequest("""{"action":"cash_out"}""")?.action)
        assertEquals("round", parseAviatorBridgeRequest("""{"action":"round"}""")?.action)
        assertEquals("history", parseAviatorBridgeRequest("""{"action":"history"}""")?.action)
        assertEquals("balance", parseAviatorBridgeRequest("""{"action":"balance"}""")?.action)
        assertNull(parseAviatorBridgeRequest("""{"action":"nope"}"""))
        assertNull(parseAviatorBridgeRequest("""{}"""))
    }

    @Test
    fun result_spreadsServer_andEchoesRequestId() {
        val server = Json.parseToJsonElement(
            """{"ok":true,"round":{"round_id":7},"config":{"bet_amounts":[5000]}}""",
        )
        val result = Json.parseToJsonElement(
            aviatorResultJson("round", "req-1", server, req = "g9"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertEquals("round", result["action"]?.jsonPrimitive?.content)
        assertEquals("req-1", result["request_id"]?.jsonPrimitive?.content)
        assertEquals("g9", result["req"]?.jsonPrimitive?.content)
        assertTrue(result.containsKey("round"))
        assertTrue(result.containsKey("data"))
        assertTrue(aviatorServerOk(server))
    }

    @Test
    fun result_nullServer_isNetworkError_neverFakeSuccess() {
        val result = Json.parseToJsonElement(
            aviatorResultJson("bet", "req-2", null),
        ).jsonObject
        assertEquals("false", result["ok"]?.jsonPrimitive?.content)
        assertEquals("network", result["error"]?.jsonPrimitive?.content)
        assertEquals("bet", result["action"]?.jsonPrimitive?.content)
    }

    @Test
    fun parse_greedyBet_withKey() {
        val request = parseAviatorBridgeRequest(
            """{"req":"g2","action":"bet","key":"skewer","amount":5000,"request_id":"abc-9"}""",
        )
        assertEquals("bet", request?.action)
        assertEquals("skewer", request?.key)
        assertEquals(5000L, request?.amount)
    }

    @Test
    fun result_stateAlias_becomesRound() {
        val server = Json.parseToJsonElement(
            """{"state":{"round_id":3,"phase":"betting"}}""",
        )
        val result = Json.parseToJsonElement(
            aviatorResultJson("round", "", server, req = "g3"),
        ).jsonObject
        assertEquals("true", result["ok"]?.jsonPrimitive?.content)
        assertTrue(result.containsKey("round"))
        assertEquals("g3", result["req"]?.jsonPrimitive?.content)
    }

    @Test
    fun balance_carriesCoins() {
        val result = Json.parseToJsonElement(aviatorBalanceJson(123456L)).jsonObject
        assertEquals("balance", result["action"]?.jsonPrimitive?.content)
        assertEquals("123456", result["coins"]?.jsonPrimitive?.content)
        assertEquals("123456", result["balance"]?.jsonPrimitive?.content)
    }
}
