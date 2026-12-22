package com.vybed.app.ui.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.GiftEventRow
import com.vybed.app.data.api.SendGiftResponse
import com.vybed.app.data.svgaUrlForKey
import com.vybed.app.data.videoUrlForKey
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.gifts.GiftFallbackArt
import com.vybed.app.ui.gifts.GiftImage
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.gifts.giftImageKey
import com.vybed.app.ui.theme.VybeDColors
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Jeevant (alive) gift show — Native Kotlin port of the approved
 * Tinni pattern (2026-12-17): NORMAL big gift 55-70% of screen
 * width, flower/coin/sparkle rain, small counting strip, win orb
 * only above 5x, chat win card. Native dark purple-gold look.
 *
 * LUCKY final (2026-12-19): a Lucky gift is NORMAL size (about
 * 1/4 of screen width), flies at once from the bottom straight
 * to the receiver's seat DP without stopping in the middle, and
 * has NO background / yellow curtain / shadow behind it — ever.
 * The flight itself lives in RoomScreen's overlay; the size and
 * path rules below are the single source both read.
 *
 * SERVER TRUTH RULE: every value shown here (count, multiplier,
 * win coins, received coins) comes from the server gift event /
 * `POST /api/gifts/send` response. This file never rolls a win,
 * never credits a wallet and never invents a gift. An optimistic
 * show on tap is keyed by the send's idempotency key and is
 * reconciled/replaced by the server response with the same key;
 * a duplicate delivery (response + poll + live) is dropped by
 * [JeevantExactlyOnceGate], so one gift can never show or count
 * twice.
 *
 * Speed: particles are precomputed once per seed, counts stay
 * small (18/34) for a low-end phone, effects run in PARALLEL
 * (no playback queue), and no overlay here takes pointer input,
 * so room taps and game bets are never blocked.
 */

// ---------------------------------------------------------------------------
// Pure rules (JVM unit-tested in GiftJeevantTest)
// ---------------------------------------------------------------------------

/**
 * BIG-gift threshold (Mr. Wrong, 2026-12-08: "200k se upar wala"):
 * unit price strictly OVER 200,000 coins. Category never decides.
 * Moved here from the old single-slot overlay — same value, one place.
 */
internal const val BIG_GIFT_COIN_THRESHOLD: Long = 200_000L

/** Pure rule: is this gift a BIG gift? Price strictly OVER the threshold. */
internal fun isBigGift(coinCost: Long): Boolean = coinCost > BIG_GIFT_COIN_THRESHOLD

/** Golden Tea Cup (Mr. Wrong, 2026-12-22): x1 par bada centre show. */
const val GOLDEN_TEA_CUP_GIFT_ID: String = "golden-tea-cup"
const val GOLDEN_TEA_CUP_SHOW_MS: Int = 5_800
const val GOLDEN_TEA_CUP_VISIBLE_MS: Long = 6_000L
const val GOLDEN_TEA_CUP_WIDTH_FRACTION: Float = 0.86f

fun isGoldenTeaCupSingle(giftId: String, count: Int): Boolean =
    giftId == GOLDEN_TEA_CUP_GIFT_ID && count <= 1

/** Counting-strip milestones: the strip turns gold on these counts. */
val JEEVANT_MILESTONES: Set<Int> =
    setOf(30, 50, 75, 100, 125, 150, 200, 250, 300, 350, 400, 500, 600, 700)

fun isJeevantMilestone(count: Int): Boolean = count in JEEVANT_MILESTONES

/**
 * Big-gift width as a fraction of screen width: always 55-70%.
 * Tier comes from BOTH unit price and multiplier, so a cheap gift
 * with a huge multiplier still gets the full show. Native
 * thresholds only (big gift > 200,000; SVGA gate 20,000) — the
 * coin scale of this app is untouched.
 */
fun jeevantGiftWidthFraction(unitCoinCost: Long, multiplier: Double): Float = when {
    multiplier >= 100.0 || unitCoinCost > BIG_GIFT_COIN_THRESHOLD -> 0.70f
    multiplier >= 25.0 || unitCoinCost >= 20_000L -> 0.63f
    else -> 0.55f
}

/** Lucky gift width: normal size, about 1/4 of the screen width. */
const val LUCKY_GIFT_WIDTH_FRACTION: Float = 0.25f

/** Lucky flight time, bottom -> seat DP, with no hold in between. */
const val LUCKY_GIFT_FLIGHT_MS: Int = 600

/**
 * Ek-baari combo stream (2026-12-20 final bar): saari copies
 * [LUCKY_STREAM_LAUNCH_MS] ke andar launch, har copy ki flight
 * [LUCKY_GIFT_FLIGHT_MS], aakhri copy ~1.2 second me seat DP par —
 * har size (7/77/120/177/777/7777) 1-2 second me pura. Dikhne
 * wali copies [LUCKY_STREAM_MAX_COPIES] tak (ek hi paint layer,
 * counting asal total xN dikhata hai).
 */
const val LUCKY_STREAM_LAUNCH_MS: Int = 600
const val LUCKY_STREAM_MAX_COPIES: Int = 30
const val LUCKY_STREAM_TOTAL_MS: Int =
    LUCKY_STREAM_LAUNCH_MS + LUCKY_GIFT_FLIGHT_MS

/** Stream me dikhne wali copies: count, lekin cap tak. */
fun luckyStreamCopies(count: Int): Int =
    count.coerceIn(1, LUCKY_STREAM_MAX_COPIES)

/** Copy [index] ka launch time (ms): saari copies launch window me. */
fun luckyStreamLaunchMs(index: Int, copies: Int): Int =
    if (copies <= 1) 0 else index * LUCKY_STREAM_LAUNCH_MS / copies

/**
 * Copy [index] ki flight progress 0..1 at [elapsedMs]: launch se
 * pehle 0, flight ke baad 1, beech me seedha bina ruke.
 */
fun luckyStreamCopyProgress(elapsedMs: Int, index: Int, copies: Int): Float {
    val start = luckyStreamLaunchMs(index, copies)
    return ((elapsedMs - start).toFloat() / LUCKY_GIFT_FLIGHT_MS)
        .coerceIn(0f, 1f)
}

/**
 * Gift width for one show: Lucky is ALWAYS the normal ~1/4 size
 * (price and multiplier never inflate it); a normal gift keeps
 * the big 55-70% show above.
 */
fun jeevantGiftWidthFraction(
    isLucky: Boolean,
    unitCoinCost: Long,
    multiplier: Double,
): Float = if (isLucky) {
    LUCKY_GIFT_WIDTH_FRACTION
} else {
    jeevantGiftWidthFraction(unitCoinCost, multiplier)
}

/**
 * One axis of the Lucky flight: a straight, continuous move from
 * [start] to [end] over the whole progress — no pop-in, no hold,
 * no stop in the middle. Progress is clamped to 0..1.
 */
fun luckyFlightLerp(start: Float, end: Float, progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return start + (end - start) * p
}

/** Win orb shows ONLY above 5x. 1x/2x/5x = counting strip + chat card. */
fun shouldShowJeevantWinOrb(multiplier: Double): Boolean = multiplier > 5.0

/** Rain tier: 0 = none, 1 = light (18 particles), 2 = full (34). */
fun jeevantRainTier(unitCoinCost: Long, multiplier: Double): Int = when {
    multiplier >= 100.0 -> 2
    multiplier >= 10.0 || unitCoinCost > BIG_GIFT_COIN_THRESHOLD -> 1
    else -> 0
}

fun jeevantRainParticleCount(tier: Int): Int = when (tier) {
    2 -> 34
    1 -> 18
    else -> 0
}

/**
 * Received value shown on the strip/card: Lucky receiver 20%,
 * normal receiver 100% — the existing single rule, never a copy.
 * The Lucky WIN itself is never cut; it is the server's
 * `lucky_win_coins`, shown in full.
 */
fun jeevantReceivedCoins(totalCoins: Long, isLucky: Boolean): Long =
    luckyReceivedCoins(totalCoins, isLucky)

/**
 * Exactly-once gate for gift shows. The first sight of an id
 * (server `event_id`, or the send's idempotency key for the
 * optimistic show) is accepted; every re-delivery of the same id
 * is refused. Blank ids are refused outright — a show without an
 * identity can never be deduped, so it must not render as a
 * server gift. Bounded memory: oldest ids fall out past [cap].
 */
class JeevantExactlyOnceGate(private val cap: Int = 8192) {
    private val seen = LinkedHashSet<String>()

    @Synchronized
    fun tryAccept(id: String): Boolean {
        val key = id.trim()
        if (key.isEmpty()) return false
        if (!seen.add(key)) return false
        while (seen.size > cap) {
            val oldest = seen.iterator().next()
            seen.remove(oldest)
        }
        return true
    }

    @Synchronized
    fun hasSeen(id: String): Boolean = id.trim() in seen
}

/** One gift show on screen. [id] is the exactly-once identity. */
data class JeevantGiftShow(
    val id: String,
    val gift: GiftItem,
    val senderName: String,
    val receiverName: String,
    val count: Int,
    val unitCoinCost: Long,
    val isLucky: Boolean,
    val multiplier: Double = 0.0,
    val winCoins: Long = 0L,
    val receivedCoins: Long = 0L,
    val senderAvatarUrl: String? = null,
    val isHighest: Boolean = false,
    val isPro: Boolean = false,
    /** True until the server response/event confirms this show. */
    val optimistic: Boolean = false,
    /** Sender user id (chat-card key + own-send dedupe); "" if unknown. */
    val senderId: String = "",
    /** Receiver user id (chat-card key); "" if unknown. */
    val receiverId: String = "",
) {
    /** Counting-strip / chat-card run identity: one run per sender+receiver+gift. */
    val runKey: String get() = jeevantChatCardKey(senderId, receiverId, gift.id)
}

/**
 * Adds [next] to the parallel show list — effects never queue
 * behind each other. Same id = update in place (optimistic show
 * confirmed by the server, count growing), never a second copy.
 * At most [maxParallel] shows at once; the oldest drops first so
 * a busy room stays smooth on a low-end phone.
 */
fun addJeevantShowParallel(
    current: List<JeevantGiftShow>,
    next: JeevantGiftShow,
    maxParallel: Int = 6,
): List<JeevantGiftShow> {
    val existing = current.indexOfFirst { it.id == next.id }
    val merged = if (existing >= 0) {
        current.toMutableList().also { it[existing] = next }
    } else {
        current + next
    }
    return merged.takeLast(maxParallel.coerceAtLeast(1))
}

/** Removes one finished show; unknown ids are a no-op. */
fun removeJeevantShow(
    current: List<JeevantGiftShow>,
    id: String,
): List<JeevantGiftShow> = current.filterNot { it.id == id }

/** One chat win/gift card. Keyed so a combo updates ONE card. */
data class JeevantChatCard(
    val key: String,
    val senderName: String,
    val receiverName: String,
    val giftName: String,
    val count: Int,
    val coins: Long,
    val multiplier: Double = 0.0,
    val isHighest: Boolean = false,
    val isPro: Boolean = false,
    /** Sender user id — blocked-user chat filter reads it. */
    val senderId: String = "",
)

fun jeevantChatCardKey(senderId: String, receiverId: String, giftId: String): String =
    "$senderId|$receiverId|$giftId"

/**
 * Upserts a chat card: same sender+receiver+gift updates the
 * existing card's xN/coins in place instead of spamming a new
 * chat line per tap. Highest/Pro tags only ever turn on.
 */
fun upsertJeevantChatCard(
    current: List<JeevantChatCard>,
    next: JeevantChatCard,
): List<JeevantChatCard> {
    val existing = current.indexOfFirst { it.key == next.key }
    if (existing < 0) return current + next
    val old = current[existing]
    return current.toMutableList().also {
        it[existing] = next.copy(
            isHighest = old.isHighest || next.isHighest,
            isPro = old.isPro || next.isPro,
        )
    }
}

/**
 * Builds a show from the REAL server send response. Null when the
 * server did not confirm (`ok` false and not an idempotent
 * duplicate) or carries no event identity — the caller then
 * rolls the optimistic show back instead of showing a gift the
 * server never took. Multiplier/win/received all read from the
 * response; nothing is rolled or computed locally beyond the
 * shared 20%/100% received rule.
 */
fun jeevantShowFromServer(
    response: SendGiftResponse,
    gift: GiftItem,
    senderName: String,
    receiverName: String,
    fallbackId: String,
    senderId: String = "",
    receiverId: String = "",
    senderAvatarUrl: String? = null,
): JeevantGiftShow? {
    if (!response.ok && !response.duplicate) return null
    val id = response.eventId?.trim()?.takeIf { it.isNotEmpty() }
        ?: fallbackId.trim().takeIf { it.isNotEmpty() }
        ?: return null
    val count = response.giftCount.coerceAtLeast(1)
    val unit = if (response.giftCost > 0L) response.giftCost else gift.coinCost
    val lucky = isLuckyGift(gift)
    return JeevantGiftShow(
        id = id,
        gift = gift,
        senderName = response.senderName?.takeIf { it.isNotBlank() } ?: senderName,
        receiverName = response.receiverName?.takeIf { it.isNotBlank() } ?: receiverName,
        count = count,
        unitCoinCost = unit,
        isLucky = lucky,
        multiplier = response.luckyMultiplier.toDouble(),
        winCoins = response.luckyWinCoins,
        receivedCoins = jeevantReceivedCoins(unit * count.toLong(), lucky),
        senderAvatarUrl = senderAvatarUrl,
        isPro = isJeevantProSender(response.senderVipLevel),
        optimistic = false,
        senderId = senderId,
        receiverId = receiverId,
    )
}

/**
 * Pro tag rule: the sender's SERVER VIP level decides (response
 * `sender_vip_level` / member row), never a local guess. VIP10+
 * senders carry the Pro tag on the chat card.
 */
fun isJeevantProSender(senderVipLevel: Int): Boolean = senderVipLevel >= 10

/**
 * Builds a show from a REAL server gift event (another user's gift,
 * or my own confirmed by the poll). Null for a blank event id — an
 * event without identity cannot be deduped and must not render.
 * Multiplier/win/received all read from the event row.
 */
fun jeevantShowFromEvent(
    event: GiftEventRow,
    gift: GiftItem,
    senderAvatarUrl: String? = null,
    senderVipLevel: Int = 0,
): JeevantGiftShow? {
    val id = event.id.trim().takeIf { it.isNotEmpty() } ?: return null
    val count = event.count.coerceAtLeast(1)
    val unit = if (event.coinCost > 0L) event.coinCost else gift.coinCost
    val lucky = isLuckyGift(gift)
    return JeevantGiftShow(
        id = id,
        gift = gift,
        senderName = event.senderName?.takeIf { it.isNotBlank() } ?: "Someone",
        receiverName = event.receiverName?.takeIf { it.isNotBlank() } ?: "Guest",
        count = count,
        unitCoinCost = unit,
        isLucky = lucky,
        multiplier = event.luckyMultiplier.toDouble(),
        winCoins = event.luckyWinCoins,
        receivedCoins = jeevantReceivedCoins(unit * count.toLong(), lucky),
        senderAvatarUrl = senderAvatarUrl,
        isPro = isJeevantProSender(senderVipLevel),
        optimistic = false,
        senderId = event.senderUserId,
        receiverId = event.receiverUserId,
    )
}

/**
 * The optimistic show for my own tap: same run, count and received
 * value as the send, but NO multiplier/win — the win exists only
 * when the server response says so. Keyed by the send's
 * idempotency key; the server response replaces it in place.
 */
fun jeevantOptimisticShow(
    idempotencyKey: String,
    gift: GiftItem,
    senderId: String,
    senderName: String,
    receiverId: String,
    receiverName: String,
    count: Int,
    senderAvatarUrl: String? = null,
): JeevantGiftShow {
    val copies = count.coerceAtLeast(1)
    val lucky = isLuckyGift(gift)
    return JeevantGiftShow(
        id = idempotencyKey,
        gift = gift,
        senderName = senderName,
        receiverName = receiverName,
        count = copies,
        unitCoinCost = gift.coinCost,
        isLucky = lucky,
        receivedCoins = jeevantReceivedCoins(gift.coinCost * copies.toLong(), lucky),
        senderAvatarUrl = senderAvatarUrl,
        optimistic = true,
        senderId = senderId,
        receiverId = receiverId,
    )
}

/**
 * Adds one show to the counting-strip runs: same sender+receiver+
 * gift accumulates xN / win / received in ONE strip (the strip
 * ticks up, it never stacks a new strip per tap); a different run
 * gets its own strip beside it. At most [maxStrips] runs at once,
 * oldest first out. The accumulated show keeps the LATEST show's
 * identity fields and multiplier.
 */
fun accumulateJeevantStrip(
    current: List<JeevantGiftShow>,
    next: JeevantGiftShow,
    maxStrips: Int = 3,
): List<JeevantGiftShow> {
    val existing = current.indexOfFirst { it.runKey == next.runKey }
    val merged = if (existing >= 0) {
        val old = current[existing]
        val accumulated = next.copy(
            count = old.count + next.count,
            winCoins = old.winCoins + next.winCoins,
            receivedCoins = old.receivedCoins + next.receivedCoins,
            isHighest = old.isHighest || next.isHighest,
            isPro = old.isPro || next.isPro,
        )
        // The live run moves to the end so the cap drops stale runs.
        current.filterIndexed { index, _ -> index != existing } + accumulated
    } else {
        current + next
    }
    return merged.takeLast(maxStrips.coerceAtLeast(1))
}

/** Removes one finished strip run; unknown keys are a no-op. */
fun removeJeevantStrip(
    current: List<JeevantGiftShow>,
    runKey: String,
): List<JeevantGiftShow> = current.filterNot { it.runKey == runKey }

/** The chat card for one accumulated strip run. */
fun jeevantChatCardFromShow(show: JeevantGiftShow): JeevantChatCard =
    JeevantChatCard(
        key = show.runKey,
        senderName = show.senderName,
        receiverName = show.receiverName,
        giftName = show.gift.name,
        count = show.count,
        coins = if (show.isLucky && show.winCoins > 0L) show.winCoins else show.receivedCoins,
        multiplier = show.multiplier,
        isHighest = show.isHighest,
        isPro = show.isPro,
        senderId = show.senderId,
    )

// ---------------------------------------------------------------------------
// Compose pieces (render only — state lives in the ViewModel)
// ---------------------------------------------------------------------------

private data class RainParticle(
    val xFrac: Float,
    val speed: Float,
    val swayPhase: Float,
    val radius: Float,
    val kind: Int,
    val delayFrac: Float,
)

private fun rainParticles(seed: Int, count: Int): List<RainParticle> {
    val random = Random(seed)
    return List(count) { i ->
        RainParticle(
            xFrac = random.nextFloat(),
            speed = 0.55f + random.nextFloat() * 0.7f,
            swayPhase = random.nextFloat() * 6.283f,
            radius = 7f + random.nextFloat() * 11f,
            kind = i % 3,
            delayFrac = random.nextFloat() * 0.25f,
        )
    }
}

/**
 * Flower/coin/sparkle rain. [progress] 0..1 is driven by the
 * caller (or [JeevantRainAnimated]); particles are precomputed
 * once, so a frame only does arithmetic + draws. No pointer
 * input — taps pass through to the room.
 */
@Composable
fun JeevantRain(progress: Float, tier: Int, seed: Int = 7) {
    val count = jeevantRainParticleCount(tier)
    val particles = remember(seed, count) { rainParticles(seed, count) }
    if (count == 0) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.coerceIn(0f, 1f)
        for (particle in particles) {
            val t = ((p * particle.speed - particle.delayFrac) /
                (1f - particle.delayFrac)).coerceIn(0f, 1f)
            if (t <= 0f) continue
            val x = particle.xFrac * size.width +
                sin(particle.swayPhase + t * 6f) * 26f
            val y = -24f + t * (size.height * 0.78f)
            val alpha = ((1f - t) * 0.95f).coerceIn(0f, 1f)
            if (alpha <= 0.02f) continue
            val r = particle.radius
            when (particle.kind) {
                0 -> {
                    // Gold coin.
                    drawCircle(Color(0xFFFFD45A).copy(alpha = alpha), r, Offset(x, y))
                    drawCircle(
                        Color(0xFFFFF3C4).copy(alpha = alpha),
                        r * 0.55f,
                        Offset(x, y),
                    )
                }
                1 -> {
                    // Pink petal.
                    rotate(
                        degrees = (particle.swayPhase + t * 4f) * 57.3f,
                        pivot = Offset(x, y),
                    ) {
                        drawOval(
                            color = Color(0xFFFF8FC7).copy(alpha = alpha),
                            topLeft = Offset(x - r * 0.85f, y - r * 0.5f),
                            size = Size(r * 1.7f, r),
                        )
                    }
                }
                else -> {
                    // Purple sparkle.
                    val color = Color(0xFFC9A7FF).copy(alpha = alpha)
                    drawLine(color, Offset(x - r, y), Offset(x + r, y), 3f)
                    drawLine(color, Offset(x, y - r), Offset(x, y + r), 3f)
                }
            }
        }
    }
}

/** Self-driving rain: one 2.8s run, then [onDone] exactly once. */
@Composable
fun JeevantRainAnimated(tier: Int, seed: Int = 7, onDone: () -> Unit) {
    val progress = remember(seed, tier) { Animatable(0f) }
    LaunchedEffect(seed, tier) {
        progress.animateTo(1f, tween(durationMillis = 2_800))
        onDone()
    }
    JeevantRain(progress = progress.value, tier = tier, seed = seed)
}

/** Designed fallback (shared art — see [GiftFallbackArt]). */
@Composable
fun JeevantGiftFallback(giftName: String, sizeDp: Float) {
    // Sent-gift show: NO background behind the gift, ever
    // (2026-12-19) — the fallback glyph stands on its own.
    GiftFallbackArt(giftName = giftName, size = sizeDp.dp, showBackground = false)
}

/**
 * The gift itself: Lucky at normal ~1/4 width, a normal big gift
 * at 55-70% of screen width; SVGA when the existing gate allows
 * it, else the real server photo, else the designed fallback —
 * a sent gift is never invisible, never trapped inside a gold
 * circle border, and never has a background behind it.
 */
@Composable
fun JeevantBigGift(show: JeevantGiftShow, modifier: Modifier = Modifier) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val goldenTeaCup = isGoldenTeaCupSingle(show.gift.id, show.count)
    val fraction = if (goldenTeaCup) {
        GOLDEN_TEA_CUP_WIDTH_FRACTION
    } else {
        jeevantGiftWidthFraction(
            show.isLucky,
            show.unitCoinCost,
            show.multiplier,
        )
    }
    val sizeDp = screenWidthDp * fraction
    val size = sizeDp.dp
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (shouldPlaySvga(show.gift.svgaKey, show.gift.coinCost)) {
            var loadFailed by remember(show.id) { mutableStateOf(false) }
            var svgaReady by remember(show.id) { mutableStateOf(false) }
            val url = remember(show.id) { svgaUrlForKey(show.gift.svgaKey) }
            if (loadFailed || url.isBlank()) {
                JeevantGiftPhotoOrFallback(show, sizeDp)
            } else {
                // SVGA load hote hue cup photo saaf dikhe; ready hote
                // hi photo hat jaye, do cup kabhi nahi.
                if (goldenTeaCup && !svgaReady) {
                    Box(
                        modifier = Modifier
                            .offset(y = (sizeDp * 0.10f).dp)
                            .alpha(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        JeevantGiftPhotoOrFallback(show, sizeDp * 0.887f)
                    }
                }
                androidx.compose.runtime.key(show.id) {
                    SvgaGiftView(
                        url = url,
                        modifier = Modifier.size(size),
                        onLoadFailed = { loadFailed = true },
                        onReady = { svgaReady = true },
                    )
                }
            }
        } else if (shouldPlayVideo(show.gift.videoKey)) {
            // Server video gift (video_key): MP4 plays big; a load
            // failure falls back to the photo/fallback, never blank.
            var loadFailed by remember(show.id) { mutableStateOf(false) }
            val url = remember(show.id) { videoUrlForKey(show.gift.videoKey) }
            if (loadFailed || url.isBlank()) {
                JeevantGiftPhotoOrFallback(show, sizeDp)
            } else {
                androidx.compose.runtime.key(show.id) {
                    VideoGiftView(
                        url = url,
                        modifier = Modifier.size(size),
                        onLoadFailed = { loadFailed = true },
                        onReady = {},
                    )
                }
            }
        } else {
            JeevantGiftPhotoOrFallback(show, sizeDp)
        }
        if (goldenTeaCup) {
            GoldenTeaSteamHeart(
                sizeDp = sizeDp * 0.42f,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

/**
 * Steam heart above the Golden Tea Cup (Mr. Wrong, 2026-12-22:
 * bhaap se heart banta hua dikhna chahiye). Drawn over the SVGA
 * so the heart is always saaf visible while the cup holds centre.
 */
@Composable
private fun GoldenTeaSteamHeart(sizeDp: Float, modifier: Modifier = Modifier) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            pulse.animateTo(1f, tween(durationMillis = 900))
            pulse.animateTo(0f, tween(durationMillis = 900))
        }
    }
    val scale = 0.92f + pulse.value * 0.14f
    Canvas(
        modifier = modifier
            .size(sizeDp.dp)
            .scale(scale)
            .alpha(0.95f),
    ) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.08f, h * 0.58f, w * 0.06f, h * 0.30f, w * 0.24f, h * 0.18f)
            cubicTo(w * 0.38f, h * 0.09f, w * 0.48f, h * 0.16f, w * 0.50f, h * 0.28f)
            cubicTo(w * 0.52f, h * 0.16f, w * 0.62f, h * 0.09f, w * 0.76f, h * 0.18f)
            cubicTo(w * 0.94f, h * 0.30f, w * 0.92f, h * 0.58f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(
            path = heart,
            color = Color(0xFFFF7EB6),
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round),
            alpha = 0.55f,
        )
        drawPath(
            path = heart,
            color = Color.White,
            style = Stroke(width = w * 0.038f, cap = StrokeCap.Round),
            alpha = 0.96f,
        )
    }
}

@Composable
private fun JeevantGiftPhotoOrFallback(show: JeevantGiftShow, sizeDp: Float) {
    if (giftImageKey(show.gift).isBlank()) {
        JeevantGiftFallback(giftName = show.gift.name, sizeDp = sizeDp)
    } else {
        GiftImage(gift = show.gift, size = sizeDp.dp, showBackground = false)
    }
}

/**
 * Small counting strip: sender DP, sender -> receiver, gift,
 * xN ticking in place, red +coins pill. Milestone counts turn
 * gold. One strip per sender run; it updates, never stacks.
 */
@Composable
fun JeevantCountingStrip(show: JeevantGiftShow, modifier: Modifier = Modifier) {
    val milestone = isJeevantMilestone(show.count)
    val pillCoins = if (show.isLucky && show.winCoins > 0L) {
        show.winCoins
    } else {
        show.receivedCoins
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                Brush.horizontalGradient(
                    colors = if (milestone) {
                        listOf(Color(0xF2B8860B), Color(0xF2FFD45A))
                    } else {
                        listOf(Color(0xE61E0B33), Color(0xE65A2D65))
                    },
                ),
            )
            .border(
                width = if (milestone) 1.6.dp else 1.dp,
                color = if (milestone) Color.White else VybeDColors.GoldBright,
                shape = RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = show.senderAvatarUrl,
            displayName = show.senderName,
            modifier = Modifier.size(30.dp),
            background = VybeDColors.PurpleDeep,
            textColor = VybeDColors.Gold,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${show.senderName} → ${show.receiverName} · ${show.gift.name}",
            color = if (milestone) Color(0xFF2A1440) else Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(8.dp))
        AnimatedContent(targetState = show.count, label = "jeevant-count") { count ->
            Text(
                text = "x$count",
                color = if (milestone) Color(0xFF8B0000) else VybeDColors.GoldBright,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "+$pillCoins",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFFE53935))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/**
 * Big-win crystal orb — renders NOTHING at 5x or below, so the
 * old every-win blue ball can never come back through this path.
 * Bigger multiplier = bigger orb, different colour tier.
 */
@Composable
fun JeevantWinOrb(multiplier: Double, winCoins: Long, progress: Float) {
    if (!shouldShowJeevantWinOrb(multiplier)) return
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val fraction = when {
        multiplier >= 100.0 -> 0.66f
        multiplier >= 25.0 -> 0.58f
        else -> 0.50f
    }
    val sizeDp = screenWidthDp * fraction
    val colors = when {
        multiplier >= 100.0 -> listOf(Color(0xFFFFD45A), Color(0xFFFF7A18))
        multiplier >= 25.0 -> listOf(Color(0xFFC9A7FF), Color(0xFF7B2FF7))
        else -> listOf(Color(0xFF8FE3FF), Color(0xFF2D7FF9))
    }
    val pop = 0.4f + 0.6f * progress.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .scale(pop),
        contentAlignment = Alignment.Center,
    ) {
        // Ribbon coins around the orb.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val random = Random(11)
            repeat(22) {
                val angle = random.nextFloat() * 6.283f
                val dist = size.width * (0.38f + random.nextFloat() * 0.13f)
                drawCircle(
                    color = Color(0xFFFFD45A).copy(alpha = 0.9f),
                    radius = 8f + random.nextFloat() * 10f,
                    center = Offset(
                        center.x + cos(angle) * dist,
                        center.y + sin(angle) * dist,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .size((sizeDp * 0.72f).dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            colors[0].copy(alpha = 0.85f),
                            colors[1].copy(alpha = 0.92f),
                        ),
                    ),
                )
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (multiplier >= 100.0) {
                    Text(
                        text = "HIGHEST",
                        color = Color(0xFF8B0000),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = "x${multiplier.toInt()}",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = (sizeDp * 0.20f).sp,
                )
                Text(
                    text = "WIN +$winCoins",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

/** Chat win/gift card: gradient, xN, coins, Highest/Pro tags. */
@Composable
fun JeevantChatCardView(card: JeevantChatCard, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF2A1440),
                        Color(0xFF7B2FF7),
                        Color(0xFFB8860B),
                    ),
                ),
            )
            .border(1.dp, VybeDColors.GoldBright, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = card.senderName,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.isPro) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pro",
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VybeDColors.GoldBright)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                if (card.isHighest) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Highest",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE53935))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                text = if (card.multiplier > 0.0) {
                    "Won ${card.coins} by sending ${card.count}x ${card.giftName} to ${card.receiverName}"
                } else {
                    "Sent ${card.count}x ${card.giftName} to ${card.receiverName} · +${card.coins}"
                },
                color = VybeDColors.Cream,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (card.multiplier > 0.0) {
                "x${card.multiplier.toInt()}"
            } else {
                "x${card.count}"
            },
            color = VybeDColors.GoldBright,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
        )
    }
}
