package com.vybed.app.data.api

import kotlinx.serialization.json.JsonElement

/**
 * Test fake for [BackendApi] (217 methods, generated from the
 * interface — regenerate from `interface BackendApi` if the
 * interface changes; every method is overridden below).
 *
 * Every method records its call (see [calls]) and then consults
 * [handlers]: when no handler is installed for a method it
 * returns null — exactly the transport-failure value the real
 * client returns, so a test that installs no handler exercises
 * the keep-last-known-state path. Tests install a handler per
 * method under test, e.g.:
 * `fake.handlers["familyState"] = { args -> FamilyStateResponse(ok = true, ...) }`
 * and assert on [calls] that the right method ran with the right args.
 *
 * This fake lives in the unit-test source set only; it never ships,
 * never touches the network, and never constructs a real client.
 */
class FakeBackendApi : BackendApi {

    /** One recorded call: the method name + its argument values, in order. */
    data class Call(val method: String, val args: List<Any?>)

    /** Calls in order. Tests assert on this (method name + args). */
    val calls = mutableListOf<Call>()

    /**
     * Per-method response handlers, keyed by method name. A handler
     * receives the argument values in order and returns the response
     * (or null for a transport failure). Unset = return null.
     */
    val handlers = mutableMapOf<String, (List<Any?>) -> Any?>()

    private fun record(method: String, vararg args: Any?) {
        calls.add(Call(method, args.toList()))
    }

    /** True when [method] was called at least once. */
    fun wasCalled(method: String): Boolean = calls.any { it.method == method }

    /** All calls to [method], in order. */
    fun callsTo(method: String): List<Call> = calls.filter { it.method == method }

    /** The most recent call to [method], or null. */
    fun lastCall(method: String): Call? = calls.lastOrNull { it.method == method }

    /** Clears [calls] (handlers are kept). */
    fun resetCalls() { calls.clear() }

    override suspend fun health(): HealthResponse? {
        record("health")
        @Suppress("UNCHECKED_CAST")
        return handlers["health"]?.invoke(emptyList()) as HealthResponse?
    }

    override suspend fun authConfig(): AuthConfig? {
        record("authConfig")
        @Suppress("UNCHECKED_CAST")
        return handlers["authConfig"]?.invoke(emptyList()) as AuthConfig?
    }

    override suspend fun apiConfig(): ApiConfig? {
        record("apiConfig")
        @Suppress("UNCHECKED_CAST")
        return handlers["apiConfig"]?.invoke(emptyList()) as ApiConfig?
    }

    override suspend fun startGoogleSession(idToken: String): SessionResponse? {
        record("startGoogleSession", idToken)
        @Suppress("UNCHECKED_CAST")
        return handlers["startGoogleSession"]?.invoke(listOf(idToken)) as SessionResponse?
    }

    override suspend fun bindGoogleIdentity(idToken: String): BindGoogleResponse? {
        record("bindGoogleIdentity", idToken)
        @Suppress("UNCHECKED_CAST")
        return handlers["bindGoogleIdentity"]?.invoke(listOf(idToken)) as BindGoogleResponse?
    }

    override suspend fun refreshSession(): SessionResponse? {
        record("refreshSession")
        @Suppress("UNCHECKED_CAST")
        return handlers["refreshSession"]?.invoke(emptyList()) as SessionResponse?
    }

    override suspend fun listRooms(): RoomListResponse? {
        record("listRooms")
        @Suppress("UNCHECKED_CAST")
        return handlers["listRooms"]?.invoke(emptyList()) as RoomListResponse?
    }

    override suspend fun createRoom(ownerUserId: String, ownerName: String, name: String, seatCount: Int, partyMode: String, roomMode: String, vipOnly: Int): CreateRoomResponse? {
        record("createRoom", ownerUserId, ownerName, name, seatCount, partyMode, roomMode, vipOnly)
        @Suppress("UNCHECKED_CAST")
        return handlers["createRoom"]?.invoke(listOf(ownerUserId, ownerName, name, seatCount, partyMode, roomMode, vipOnly)) as CreateRoomResponse?
    }

    override suspend fun roomMembers(roomId: String): RoomMembersResponse? {
        record("roomMembers", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomMembers"]?.invoke(listOf(roomId)) as RoomMembersResponse?
    }

    override suspend fun wallet(userId: String): WalletResponse? {
        record("wallet", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["wallet"]?.invoke(listOf(userId)) as WalletResponse?
    }

    override suspend fun userProfile(userId: String, recordVisit: Boolean): UserProfileResponse? {
        record("userProfile", userId, recordVisit)
        @Suppress("UNCHECKED_CAST")
        return handlers["userProfile"]?.invoke(listOf(userId, recordVisit)) as UserProfileResponse?
    }

    override suspend fun saveUserProfile(request: SaveProfileRequest): SaveProfileResponse? {
        record("saveUserProfile", request)
        @Suppress("UNCHECKED_CAST")
        return handlers["saveUserProfile"]?.invoke(listOf(request)) as SaveProfileResponse?
    }

    override suspend fun giftCatalog(userId: String): GiftCatalogResponse? {
        record("giftCatalog", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["giftCatalog"]?.invoke(listOf(userId)) as GiftCatalogResponse?
    }

    override suspend fun setUserLanguage(userId: String, language: String): OkResponse? {
        record("setUserLanguage", userId, language)
        @Suppress("UNCHECKED_CAST")
        return handlers["setUserLanguage"]?.invoke(listOf(userId, language)) as OkResponse?
    }

    override suspend fun setUserAvatar(userId: String, avatarKey: String): OkResponse? {
        record("setUserAvatar", userId, avatarKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["setUserAvatar"]?.invoke(listOf(userId, avatarKey)) as OkResponse?
    }

    override suspend fun userByPublicId(publicId: String): UserByPublicIdResponse? {
        record("userByPublicId", publicId)
        @Suppress("UNCHECKED_CAST")
        return handlers["userByPublicId"]?.invoke(listOf(publicId)) as UserByPublicIdResponse?
    }

    override suspend fun profileVisitorsSummary(userId: String): VisitorsResponse? {
        record("profileVisitorsSummary", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["profileVisitorsSummary"]?.invoke(listOf(userId)) as VisitorsResponse?
    }

    override suspend fun search(query: String): SearchResponse? {
        record("search", query)
        @Suppress("UNCHECKED_CAST")
        return handlers["search"]?.invoke(listOf(query)) as SearchResponse?
    }

    override suspend fun socialStats(userId: String): SocialStatsResponse? {
        record("socialStats", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["socialStats"]?.invoke(listOf(userId)) as SocialStatsResponse?
    }

    override suspend fun followStatus(userId: String, targetUserId: String): FollowStatusResponse? {
        record("followStatus", userId, targetUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["followStatus"]?.invoke(listOf(userId, targetUserId)) as FollowStatusResponse?
    }

    override suspend fun setUserFollow(userId: String, targetUserId: String, follow: Boolean): FollowResponse? {
        record("setUserFollow", userId, targetUserId, follow)
        @Suppress("UNCHECKED_CAST")
        return handlers["setUserFollow"]?.invoke(listOf(userId, targetUserId, follow)) as FollowResponse?
    }

    override suspend fun followers(userId: String): FollowersResponse? {
        record("followers", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["followers"]?.invoke(listOf(userId)) as FollowersResponse?
    }

    override suspend fun following(userId: String): FollowingResponse? {
        record("following", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["following"]?.invoke(listOf(userId)) as FollowingResponse?
    }

    override suspend fun blockedUsers(userId: String): BlockedUsersResponse? {
        record("blockedUsers", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["blockedUsers"]?.invoke(listOf(userId)) as BlockedUsersResponse?
    }

    override suspend fun setUserBlocked(userId: String, targetUserId: String, blocked: Boolean): BlockResponse? {
        record("setUserBlocked", userId, targetUserId, blocked)
        @Suppress("UNCHECKED_CAST")
        return handlers["setUserBlocked"]?.invoke(listOf(userId, targetUserId, blocked)) as BlockResponse?
    }

    override suspend fun friends(userId: String): FriendsResponse? {
        record("friends", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["friends"]?.invoke(listOf(userId)) as FriendsResponse?
    }

    override suspend fun addFriend(userId: String, friendUserId: String): OkResponse? {
        record("addFriend", userId, friendUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["addFriend"]?.invoke(listOf(userId, friendUserId)) as OkResponse?
    }

    override suspend fun removeFriend(userId: String, friendUserId: String): OkResponse? {
        record("removeFriend", userId, friendUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["removeFriend"]?.invoke(listOf(userId, friendUserId)) as OkResponse?
    }

    override suspend fun profileMedia(userId: String?): ProfileMediaResponse? {
        record("profileMedia", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["profileMedia"]?.invoke(listOf(userId)) as ProfileMediaResponse?
    }

    override suspend fun saveProfileMedia(slot: String, assetKey: String): OkResponse? {
        record("saveProfileMedia", slot, assetKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["saveProfileMedia"]?.invoke(listOf(slot, assetKey)) as OkResponse?
    }

    override suspend fun deleteProfileMedia(slot: String): OkResponse? {
        record("deleteProfileMedia", slot)
        @Suppress("UNCHECKED_CAST")
        return handlers["deleteProfileMedia"]?.invoke(listOf(slot)) as OkResponse?
    }

    override suspend fun profileTrends(userId: String, limit: Int): ProfileTrendsResponse? {
        record("profileTrends", userId, limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["profileTrends"]?.invoke(listOf(userId, limit)) as ProfileTrendsResponse?
    }

    override suspend fun addProfileTrend(userId: String, text: String): AddProfileTrendResponse? {
        record("addProfileTrend", userId, text)
        @Suppress("UNCHECKED_CAST")
        return handlers["addProfileTrend"]?.invoke(listOf(userId, text)) as AddProfileTrendResponse?
    }

    override suspend fun medals(userId: String): MedalsResponse? {
        record("medals", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["medals"]?.invoke(listOf(userId)) as MedalsResponse?
    }

    override suspend fun idLevelStatus(userId: String): IdLevelResponse? {
        record("idLevelStatus", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["idLevelStatus"]?.invoke(listOf(userId)) as IdLevelResponse?
    }

    override suspend fun shareRoomForIdLevel(userId: String, roomId: String): IdLevelShareResponse? {
        record("shareRoomForIdLevel", userId, roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["shareRoomForIdLevel"]?.invoke(listOf(userId, roomId)) as IdLevelShareResponse?
    }

    override suspend fun claimIdLevelReward(userId: String, level: Int): OkResponse? {
        record("claimIdLevelReward", userId, level)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimIdLevelReward"]?.invoke(listOf(userId, level)) as OkResponse?
    }

    override suspend fun joinRoom(roomId: String, userId: String, displayName: String, password: String?): OkResponse? {
        record("joinRoom", roomId, userId, displayName, password)
        @Suppress("UNCHECKED_CAST")
        return handlers["joinRoom"]?.invoke(listOf(roomId, userId, displayName, password)) as OkResponse?
    }

    override suspend fun leaveRoom(roomId: String, userId: String): OkResponse? {
        record("leaveRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["leaveRoom"]?.invoke(listOf(roomId, userId)) as OkResponse?
    }

    override suspend fun deleteRoom(roomId: String, userId: String): OkResponse? {
        record("deleteRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["deleteRoom"]?.invoke(listOf(roomId, userId)) as OkResponse?
    }

    override suspend fun setSeat(roomId: String, userId: String, seatIndex: Int?, micMuted: Boolean): OkResponse? {
        record("setSeat", roomId, userId, seatIndex, micMuted)
        @Suppress("UNCHECKED_CAST")
        return handlers["setSeat"]?.invoke(listOf(roomId, userId, seatIndex, micMuted)) as OkResponse?
    }

    override suspend fun setRoomAdmin(roomId: String, actorUserId: String, targetUserId: String, admin: Boolean): OkResponse? {
        record("setRoomAdmin", roomId, actorUserId, targetUserId, admin)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoomAdmin"]?.invoke(listOf(roomId, actorUserId, targetUserId, admin)) as OkResponse?
    }

    override suspend fun removeRoomMember(roomId: String, actorUserId: String, targetUserId: String, ban: Boolean): OkResponse? {
        record("removeRoomMember", roomId, actorUserId, targetUserId, ban)
        @Suppress("UNCHECKED_CAST")
        return handlers["removeRoomMember"]?.invoke(listOf(roomId, actorUserId, targetUserId, ban)) as OkResponse?
    }

    override suspend fun roomControls(roomId: String): RoomControlsResponse? {
        record("roomControls", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomControls"]?.invoke(listOf(roomId)) as RoomControlsResponse?
    }

    override suspend fun setRoomControl(roomId: String, userId: String, action: String, seatIndex: Int?, targetUserId: String?, enabled: Boolean?, locked: Boolean?, muted: Boolean?, banned: Boolean?, accepted: Boolean?, micMode: String?, vipOnly: Int?): RoomControlResponse? {
        record("setRoomControl", roomId, userId, action, seatIndex, targetUserId, enabled, locked, muted, banned, accepted, micMode, vipOnly)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoomControl"]?.invoke(listOf(roomId, userId, action, seatIndex, targetUserId, enabled, locked, muted, banned, accepted, micMode, vipOnly)) as RoomControlResponse?
    }

    override suspend fun requestRoomSeat(roomId: String, userId: String, seatIndex: Int): OkResponse? {
        record("requestRoomSeat", roomId, userId, seatIndex)
        @Suppress("UNCHECKED_CAST")
        return handlers["requestRoomSeat"]?.invoke(listOf(roomId, userId, seatIndex)) as OkResponse?
    }

    override suspend fun resolveRoomSeatRequest(roomId: String, userId: String, targetUserId: String, approved: Boolean): OkResponse? {
        record("resolveRoomSeatRequest", roomId, userId, targetUserId, approved)
        @Suppress("UNCHECKED_CAST")
        return handlers["resolveRoomSeatRequest"]?.invoke(listOf(roomId, userId, targetUserId, approved)) as OkResponse?
    }

    override suspend fun roomSettings(roomId: String): RoomSettingsResponse? {
        record("roomSettings", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomSettings"]?.invoke(listOf(roomId)) as RoomSettingsResponse?
    }

    override suspend fun saveRoomSettings(roomId: String, userId: String, name: String, seatCount: Int, locked: Boolean, announcement: String, themeId: String, groupPkEnabled: Boolean, welcomeImageKey: String, partyMode: String, roomMode: String, seatThemeId: String): OkResponse? {
        record("saveRoomSettings", roomId, userId, name, seatCount, locked, announcement, themeId, groupPkEnabled, welcomeImageKey, partyMode, roomMode, seatThemeId)
        @Suppress("UNCHECKED_CAST")
        return handlers["saveRoomSettings"]?.invoke(listOf(roomId, userId, name, seatCount, locked, announcement, themeId, groupPkEnabled, welcomeImageKey, partyMode, roomMode, seatThemeId)) as OkResponse?
    }

    override suspend fun roomThemes(roomId: String): RoomThemesResponse? {
        record("roomThemes", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomThemes"]?.invoke(listOf(roomId)) as RoomThemesResponse?
    }

    override suspend fun createRoomTheme(roomId: String, name: String, assetKey: String, policyConfirmed: Boolean, durationDays: Int, permanent: Boolean): OkResponse? {
        record("createRoomTheme", roomId, name, assetKey, policyConfirmed, durationDays, permanent)
        @Suppress("UNCHECKED_CAST")
        return handlers["createRoomTheme"]?.invoke(listOf(roomId, name, assetKey, policyConfirmed, durationDays, permanent)) as OkResponse?
    }

    override suspend fun roomMessagesState(roomId: String): RoomMessagesResponse? {
        record("roomMessagesState", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomMessagesState"]?.invoke(listOf(roomId)) as RoomMessagesResponse?
    }

    override suspend fun sendRoomMessage(roomId: String, userId: String, text: String, imageKey: String?): SendRoomMessageResponse? {
        record("sendRoomMessage", roomId, userId, text, imageKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendRoomMessage"]?.invoke(listOf(roomId, userId, text, imageKey)) as SendRoomMessageResponse?
    }

    override suspend fun clearRoomChat(roomId: String, userId: String): OkResponse? {
        record("clearRoomChat", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["clearRoomChat"]?.invoke(listOf(roomId, userId)) as OkResponse?
    }

    override suspend fun roomGiftEvents(roomId: String, after: Int, afterId: String, eventId: String): RoomGiftEventsResponse? {
        record("roomGiftEvents", roomId, after, afterId, eventId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomGiftEvents"]?.invoke(listOf(roomId, after, afterId, eventId)) as RoomGiftEventsResponse?
    }

    override suspend fun roomGiftRanking(roomId: String, period: String?): RoomGiftRankingResponse? {
        record("roomGiftRanking", roomId, period)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomGiftRanking"]?.invoke(listOf(roomId, period)) as RoomGiftRankingResponse?
    }

    override suspend fun globalRanking(kind: String, period: String): GlobalRankingResponse? {
        record("globalRanking", kind, period)
        @Suppress("UNCHECKED_CAST")
        return handlers["globalRanking"]?.invoke(listOf(kind, period)) as GlobalRankingResponse?
    }

    override suspend fun roomRocketRewardStatus(roomId: String, rocketLevel: Int): RocketRewardResponse? {
        record("roomRocketRewardStatus", roomId, rocketLevel)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomRocketRewardStatus"]?.invoke(listOf(roomId, rocketLevel)) as RocketRewardResponse?
    }

    override suspend fun claimRoomRocketReward(roomId: String, rocketLevel: Int): RocketRewardResponse? {
        record("claimRoomRocketReward", roomId, rocketLevel)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimRoomRocketReward"]?.invoke(listOf(roomId, rocketLevel)) as RocketRewardResponse?
    }

    override suspend fun roomBlacklist(roomId: String): RoomBlacklistResponse? {
        record("roomBlacklist", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomBlacklist"]?.invoke(listOf(roomId)) as RoomBlacklistResponse?
    }

    override suspend fun unblockRoomMember(roomId: String, targetUserId: String): OkResponse? {
        record("unblockRoomMember", roomId, targetUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["unblockRoomMember"]?.invoke(listOf(roomId, targetUserId)) as OkResponse?
    }

    override suspend fun roomJoinMode(roomId: String): RoomJoinModeResponse? {
        record("roomJoinMode", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomJoinMode"]?.invoke(listOf(roomId)) as RoomJoinModeResponse?
    }

    override suspend fun setRoomJoinMode(roomId: String, joinMode: String): OkResponse? {
        record("setRoomJoinMode", roomId, joinMode)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoomJoinMode"]?.invoke(listOf(roomId, joinMode)) as OkResponse?
    }

    override suspend fun roomJoinRequests(roomId: String): RoomJoinRequestsResponse? {
        record("roomJoinRequests", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomJoinRequests"]?.invoke(listOf(roomId)) as RoomJoinRequestsResponse?
    }

    override suspend fun resolveJoinRequest(roomId: String, targetUserId: String, action: String): OkResponse? {
        record("resolveJoinRequest", roomId, targetUserId, action)
        @Suppress("UNCHECKED_CAST")
        return handlers["resolveJoinRequest"]?.invoke(listOf(roomId, targetUserId, action)) as OkResponse?
    }

    override suspend fun claimRoomReward(roomId: String, type: String): ClaimRoomRewardResponse? {
        record("claimRoomReward", roomId, type)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimRoomReward"]?.invoke(listOf(roomId, type)) as ClaimRoomRewardResponse?
    }

    override suspend fun reportRoom(roomId: String, userId: String, reason: String, details: String): OkResponse? {
        record("reportRoom", roomId, userId, reason, details)
        @Suppress("UNCHECKED_CAST")
        return handlers["reportRoom"]?.invoke(listOf(roomId, userId, reason, details)) as OkResponse?
    }

    override suspend fun followedRooms(userId: String): RoomListResponse? {
        record("followedRooms", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["followedRooms"]?.invoke(listOf(userId)) as RoomListResponse?
    }

    override suspend fun roomFollowStatus(roomId: String, userId: String): RoomFollowStatusResponse? {
        record("roomFollowStatus", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomFollowStatus"]?.invoke(listOf(roomId, userId)) as RoomFollowStatusResponse?
    }

    override suspend fun setRoomFollow(roomId: String, userId: String, follow: Boolean): OkResponse? {
        record("setRoomFollow", roomId, userId, follow)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoomFollow"]?.invoke(listOf(roomId, userId, follow)) as OkResponse?
    }

    override suspend fun roomKickStatus(roomId: String, userId: String): RoomKickStatusResponse? {
        record("roomKickStatus", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomKickStatus"]?.invoke(listOf(roomId, userId)) as RoomKickStatusResponse?
    }

    override suspend fun activeBanners(): BannersResponse? {
        record("activeBanners")
        @Suppress("UNCHECKED_CAST")
        return handlers["activeBanners"]?.invoke(emptyList()) as BannersResponse?
    }

    override suspend fun globalBanners(): GlobalBannersResponse? {
        record("globalBanners")
        @Suppress("UNCHECKED_CAST")
        return handlers["globalBanners"]?.invoke(emptyList()) as GlobalBannersResponse?
    }

    override suspend fun getRoomBgm(roomId: String): RoomBgmResponse? {
        record("getRoomBgm", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["getRoomBgm"]?.invoke(listOf(roomId)) as RoomBgmResponse?
    }

    override suspend fun broadcastRoomBgm(roomId: String, songTitle: String, singer: String): OkResponse? {
        record("broadcastRoomBgm", roomId, songTitle, singer)
        @Suppress("UNCHECKED_CAST")
        return handlers["broadcastRoomBgm"]?.invoke(listOf(roomId, songTitle, singer)) as OkResponse?
    }

    override suspend fun stopRoomBgm(roomId: String): OkResponse? {
        record("stopRoomBgm", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["stopRoomBgm"]?.invoke(listOf(roomId)) as OkResponse?
    }

    override suspend fun roomMembersOrNull(roomId: String): RoomMembersResponse? {
        record("roomMembersOrNull", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomMembersOrNull"]?.invoke(listOf(roomId)) as RoomMembersResponse?
    }

    override suspend fun sendGift(roomId: String?, senderUserId: String, receiverUserId: String, giftId: String, coinCost: Long, count: Int, idempotencyKey: String): SendGiftResponse? {
        record("sendGift", roomId, senderUserId, receiverUserId, giftId, coinCost, count, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendGift"]?.invoke(listOf(roomId, senderUserId, receiverUserId, giftId, coinCost, count, idempotencyKey)) as SendGiftResponse?
    }

    override suspend fun customGifts(userId: String): CustomGiftsResponse? {
        record("customGifts", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["customGifts"]?.invoke(listOf(userId)) as CustomGiftsResponse?
    }

    override suspend fun createCustomGift(): OkResponse? {
        record("createCustomGift")
        @Suppress("UNCHECKED_CAST")
        return handlers["createCustomGift"]?.invoke(emptyList()) as OkResponse?
    }

    override suspend fun uniqueIdCatalog(userId: String): UniqueIdCatalogResponse? {
        record("uniqueIdCatalog", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["uniqueIdCatalog"]?.invoke(listOf(userId)) as UniqueIdCatalogResponse?
    }

    override suspend fun purchaseUniqueId(userId: String, publicId: String): PurchaseUniqueIdResponse? {
        record("purchaseUniqueId", userId, publicId)
        @Suppress("UNCHECKED_CAST")
        return handlers["purchaseUniqueId"]?.invoke(listOf(userId, publicId)) as PurchaseUniqueIdResponse?
    }

    override suspend fun cosmetics(userId: String): CosmeticsResponse? {
        record("cosmetics", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["cosmetics"]?.invoke(listOf(userId)) as CosmeticsResponse?
    }

    override suspend fun purchaseCosmetic(userId: String, itemId: String, recipientUserId: String?): PurchaseCosmeticResponse? {
        record("purchaseCosmetic", userId, itemId, recipientUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["purchaseCosmetic"]?.invoke(listOf(userId, itemId, recipientUserId)) as PurchaseCosmeticResponse?
    }

    override suspend fun equipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? {
        record("equipCosmetic", userId, itemId)
        @Suppress("UNCHECKED_CAST")
        return handlers["equipCosmetic"]?.invoke(listOf(userId, itemId)) as EquipCosmeticResponse?
    }

    override suspend fun unequipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? {
        record("unequipCosmetic", userId, itemId)
        @Suppress("UNCHECKED_CAST")
        return handlers["unequipCosmetic"]?.invoke(listOf(userId, itemId)) as EquipCosmeticResponse?
    }

    override suspend fun vipStatus(userId: String): VipStatusResponse? {
        record("vipStatus", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["vipStatus"]?.invoke(listOf(userId)) as VipStatusResponse?
    }

    override suspend fun vipDailyRewardStatus(userId: String): VipDailyRewardResponse? {
        record("vipDailyRewardStatus", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["vipDailyRewardStatus"]?.invoke(listOf(userId)) as VipDailyRewardResponse?
    }

    override suspend fun claimVipDailyReward(userId: String): VipDailyRewardResponse? {
        record("claimVipDailyReward", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimVipDailyReward"]?.invoke(listOf(userId)) as VipDailyRewardResponse?
    }

    override suspend fun updateVipPreference(userId: String, key: String, enabled: Boolean): VipPreferenceResponse? {
        record("updateVipPreference", userId, key, enabled)
        @Suppress("UNCHECKED_CAST")
        return handlers["updateVipPreference"]?.invoke(listOf(userId, key, enabled)) as VipPreferenceResponse?
    }

    override suspend fun changeVipUniqueId(userId: String, customId: String): ChangeVipUniqueIdResponse? {
        record("changeVipUniqueId", userId, customId)
        @Suppress("UNCHECKED_CAST")
        return handlers["changeVipUniqueId"]?.invoke(listOf(userId, customId)) as ChangeVipUniqueIdResponse?
    }

    override suspend fun sendVipSayHi(userId: String, receiverUserId: String, message: String): VipSayHiResponse? {
        record("sendVipSayHi", userId, receiverUserId, message)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendVipSayHi"]?.invoke(listOf(userId, receiverUserId, message)) as VipSayHiResponse?
    }

    override suspend fun vipSupportTickets(userId: String): VipSupportTicketsResponse? {
        record("vipSupportTickets", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["vipSupportTickets"]?.invoke(listOf(userId)) as VipSupportTicketsResponse?
    }

    override suspend fun createVipSupportTicket(userId: String, subject: String, message: String): CreateVipSupportTicketResponse? {
        record("createVipSupportTicket", userId, subject, message)
        @Suppress("UNCHECKED_CAST")
        return handlers["createVipSupportTicket"]?.invoke(listOf(userId, subject, message)) as CreateVipSupportTicketResponse?
    }

    override suspend fun vipSupportTicket(userId: String, ticketId: String): VipSupportTicketResponse? {
        record("vipSupportTicket", userId, ticketId)
        @Suppress("UNCHECKED_CAST")
        return handlers["vipSupportTicket"]?.invoke(listOf(userId, ticketId)) as VipSupportTicketResponse?
    }

    override suspend fun replyVipSupportTicket(userId: String, ticketId: String, message: String): OkResponse? {
        record("replyVipSupportTicket", userId, ticketId, message)
        @Suppress("UNCHECKED_CAST")
        return handlers["replyVipSupportTicket"]?.invoke(listOf(userId, ticketId, message)) as OkResponse?
    }

    override suspend fun rechargeProviders(): RechargeProvidersResponse? {
        record("rechargeProviders")
        @Suppress("UNCHECKED_CAST")
        return handlers["rechargeProviders"]?.invoke(emptyList()) as RechargeProvidersResponse?
    }

    override suspend fun playPacks(): PlayPacksResponse? {
        record("playPacks")
        @Suppress("UNCHECKED_CAST")
        return handlers["playPacks"]?.invoke(emptyList()) as PlayPacksResponse?
    }

    override suspend fun verifyPlayPurchase(productId: String, purchaseToken: String): VerifyPlayPurchaseResponse? {
        record("verifyPlayPurchase", productId, purchaseToken)
        @Suppress("UNCHECKED_CAST")
        return handlers["verifyPlayPurchase"]?.invoke(listOf(productId, purchaseToken)) as VerifyPlayPurchaseResponse?
    }

    override suspend fun coinsHistory(userId: String): CoinsHistoryResponse? {
        record("coinsHistory", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["coinsHistory"]?.invoke(listOf(userId)) as CoinsHistoryResponse?
    }

    override suspend fun diamondsHistory(userId: String): DiamondsHistoryResponse? {
        record("diamondsHistory", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["diamondsHistory"]?.invoke(listOf(userId)) as DiamondsHistoryResponse?
    }

    override suspend fun convertDiamonds(userId: String, diamonds: Long): ConvertDiamondsResponse? {
        record("convertDiamonds", userId, diamonds)
        @Suppress("UNCHECKED_CAST")
        return handlers["convertDiamonds"]?.invoke(listOf(userId, diamonds)) as ConvertDiamondsResponse?
    }

    override suspend fun roleWalletDetail(userId: String, walletType: String): RoleWalletDetailResponse? {
        record("roleWalletDetail", userId, walletType)
        @Suppress("UNCHECKED_CAST")
        return handlers["roleWalletDetail"]?.invoke(listOf(userId, walletType)) as RoleWalletDetailResponse?
    }

    override suspend fun setRoleWalletCredential(userId: String, walletType: String, credential: String, oldCredential: String?): RoleWalletCredentialResponse? {
        record("setRoleWalletCredential", userId, walletType, credential, oldCredential)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoleWalletCredential"]?.invoke(listOf(userId, walletType, credential, oldCredential)) as RoleWalletCredentialResponse?
    }

    override suspend fun roleWalletCoinTransfer(userId: String, walletType: String, receiverUserId: String, receiverWalletType: String?, coins: Long, credential: String, idempotencyKey: String): RoleWalletTransferResponse? {
        record("roleWalletCoinTransfer", userId, walletType, receiverUserId, receiverWalletType, coins, credential, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["roleWalletCoinTransfer"]?.invoke(listOf(userId, walletType, receiverUserId, receiverWalletType, coins, credential, idempotencyKey)) as RoleWalletTransferResponse?
    }

    override suspend fun coinSellerTransfer(sellerUserId: String, receiverUserId: String, coins: Long, pin: String, idempotencyKey: String): RoleWalletTransferResponse? {
        record("coinSellerTransfer", sellerUserId, receiverUserId, coins, pin, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["coinSellerTransfer"]?.invoke(listOf(sellerUserId, receiverUserId, coins, pin, idempotencyKey)) as RoleWalletTransferResponse?
    }

    override suspend fun weeklySignInStatus(userId: String): WeeklySignInResponse? {
        record("weeklySignInStatus", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["weeklySignInStatus"]?.invoke(listOf(userId)) as WeeklySignInResponse?
    }

    override suspend fun claimWeeklySignIn(userId: String): WeeklySignInClaimResponse? {
        record("claimWeeklySignIn", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimWeeklySignIn"]?.invoke(listOf(userId)) as WeeklySignInClaimResponse?
    }

    override suspend fun mineTasks(userId: String): MineTasksResponse? {
        record("mineTasks", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["mineTasks"]?.invoke(listOf(userId)) as MineTasksResponse?
    }

    override suspend fun claimMineTask(userId: String, taskId: String): ClaimMineTaskResponse? {
        record("claimMineTask", userId, taskId)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimMineTask"]?.invoke(listOf(userId, taskId)) as ClaimMineTaskResponse?
    }

    override suspend fun inviteSummary(userId: String): InviteSummaryResponse? {
        record("inviteSummary", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["inviteSummary"]?.invoke(listOf(userId)) as InviteSummaryResponse?
    }

    override suspend fun bindInvitationCode(userId: String, invitationCode: String, deviceKey: String?): BindInvitationResponse? {
        record("bindInvitationCode", userId, invitationCode, deviceKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["bindInvitationCode"]?.invoke(listOf(userId, invitationCode, deviceKey)) as BindInvitationResponse?
    }

    override suspend fun withdrawInviteDollars(userId: String, providerUserId: String, amountUsdCents: Long, idempotencyKey: String): WithdrawInviteDollarsResponse? {
        record("withdrawInviteDollars", userId, providerUserId, amountUsdCents, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["withdrawInviteDollars"]?.invoke(listOf(userId, providerUserId, amountUsdCents, idempotencyKey)) as WithdrawInviteDollarsResponse?
    }

    override suspend fun inbox(userId: String): InboxResponse? {
        record("inbox", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["inbox"]?.invoke(listOf(userId)) as InboxResponse?
    }

    override suspend fun messageThread(userId: String, otherUserId: String): MessageThreadResponse? {
        record("messageThread", userId, otherUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["messageThread"]?.invoke(listOf(userId, otherUserId)) as MessageThreadResponse?
    }

    override suspend fun sendDirectMessage(senderUserId: String, receiverUserId: String, text: String, imageKey: String?): SendDirectMessageResponse? {
        record("sendDirectMessage", senderUserId, receiverUserId, text, imageKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendDirectMessage"]?.invoke(listOf(senderUserId, receiverUserId, text, imageKey)) as SendDirectMessageResponse?
    }

    override suspend fun deleteConversation(userId: String, otherUserId: String): DeleteConversationResponse? {
        record("deleteConversation", userId, otherUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["deleteConversation"]?.invoke(listOf(userId, otherUserId)) as DeleteConversationResponse?
    }

    override suspend fun muteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? {
        record("muteMessageUser", userId, mutedUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["muteMessageUser"]?.invoke(listOf(userId, mutedUserId)) as MessageMuteResponse?
    }

    override suspend fun unmuteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? {
        record("unmuteMessageUser", userId, mutedUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["unmuteMessageUser"]?.invoke(listOf(userId, mutedUserId)) as MessageMuteResponse?
    }

    override suspend fun mutedMessageUsers(userId: String): MutedMessageUsersResponse? {
        record("mutedMessageUsers", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["mutedMessageUsers"]?.invoke(listOf(userId)) as MutedMessageUsersResponse?
    }

    override suspend fun officialMessages(): OfficialMessagesResponse? {
        record("officialMessages")
        @Suppress("UNCHECKED_CAST")
        return handlers["officialMessages"]?.invoke(emptyList()) as OfficialMessagesResponse?
    }

    override suspend fun activityMessages(userId: String): ActivityMessagesResponse? {
        record("activityMessages", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["activityMessages"]?.invoke(listOf(userId)) as ActivityMessagesResponse?
    }

    override suspend fun markActivityMessagesRead(userId: String, itemIds: List<String>): MarkActivityReadResponse? {
        record("markActivityMessagesRead", userId, itemIds)
        @Suppress("UNCHECKED_CAST")
        return handlers["markActivityMessagesRead"]?.invoke(listOf(userId, itemIds)) as MarkActivityReadResponse?
    }

    override suspend fun inboxRedEnvelopes(userId: String, otherUserId: String): RedEnvelopesResponse? {
        record("inboxRedEnvelopes", userId, otherUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["inboxRedEnvelopes"]?.invoke(listOf(userId, otherUserId)) as RedEnvelopesResponse?
    }

    override suspend fun sendInboxRedEnvelope(senderUserId: String, receiverUserId: String, amount: Long): SendRedEnvelopeResponse? {
        record("sendInboxRedEnvelope", senderUserId, receiverUserId, amount)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendInboxRedEnvelope"]?.invoke(listOf(senderUserId, receiverUserId, amount)) as SendRedEnvelopeResponse?
    }

    override suspend fun claimInboxRedEnvelope(userId: String, envelopeId: String): ClaimRedEnvelopeResponse? {
        record("claimInboxRedEnvelope", userId, envelopeId)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimInboxRedEnvelope"]?.invoke(listOf(userId, envelopeId)) as ClaimRedEnvelopeResponse?
    }

    override suspend fun startDirectCall(userId: String, receiverUserId: String): DirectCallResponse? {
        record("startDirectCall", userId, receiverUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["startDirectCall"]?.invoke(listOf(userId, receiverUserId)) as DirectCallResponse?
    }

    override suspend fun incomingDirectCall(userId: String): DirectCallResponse? {
        record("incomingDirectCall", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["incomingDirectCall"]?.invoke(listOf(userId)) as DirectCallResponse?
    }

    override suspend fun respondDirectCall(userId: String, callId: String, accept: Boolean): DirectCallResponse? {
        record("respondDirectCall", userId, callId, accept)
        @Suppress("UNCHECKED_CAST")
        return handlers["respondDirectCall"]?.invoke(listOf(userId, callId, accept)) as DirectCallResponse?
    }

    override suspend fun directCallStatus(userId: String, callId: String): DirectCallResponse? {
        record("directCallStatus", userId, callId)
        @Suppress("UNCHECKED_CAST")
        return handlers["directCallStatus"]?.invoke(listOf(userId, callId)) as DirectCallResponse?
    }

    override suspend fun endDirectCall(userId: String, callId: String): DirectCallResponse? {
        record("endDirectCall", userId, callId)
        @Suppress("UNCHECKED_CAST")
        return handlers["endDirectCall"]?.invoke(listOf(userId, callId)) as DirectCallResponse?
    }

    override suspend fun callMuteSettings(userId: String): CallMuteSettingsResponse? {
        record("callMuteSettings", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["callMuteSettings"]?.invoke(listOf(userId)) as CallMuteSettingsResponse?
    }

    override suspend fun setCallMuteSettings(userId: String, muteAll: Boolean?, ringtone: String?): CallMuteSettingsResponse? {
        record("setCallMuteSettings", userId, muteAll, ringtone)
        @Suppress("UNCHECKED_CAST")
        return handlers["setCallMuteSettings"]?.invoke(listOf(userId, muteAll, ringtone)) as CallMuteSettingsResponse?
    }

    override suspend fun muteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? {
        record("muteCallUser", userId, mutedUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["muteCallUser"]?.invoke(listOf(userId, mutedUserId)) as CallMuteSettingsResponse?
    }

    override suspend fun unmuteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? {
        record("unmuteCallUser", userId, mutedUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["unmuteCallUser"]?.invoke(listOf(userId, mutedUserId)) as CallMuteSettingsResponse?
    }

    override suspend fun mutedCallUsers(userId: String): MutedCallUsersResponse? {
        record("mutedCallUsers", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["mutedCallUsers"]?.invoke(listOf(userId)) as MutedCallUsersResponse?
    }

    override suspend fun registerPushDevice(userId: String, token: String, enabled: Boolean, deviceKey: String?): PushDeviceResponse? {
        record("registerPushDevice", userId, token, enabled, deviceKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["registerPushDevice"]?.invoke(listOf(userId, token, enabled, deviceKey)) as PushDeviceResponse?
    }

    override suspend fun setMessagePushEnabled(userId: String, enabled: Boolean): PushPreferencesResponse? {
        record("setMessagePushEnabled", userId, enabled)
        @Suppress("UNCHECKED_CAST")
        return handlers["setMessagePushEnabled"]?.invoke(listOf(userId, enabled)) as PushPreferencesResponse?
    }

    override suspend fun fruitPartyRound(): FruitPartyRoundResponse? {
        record("fruitPartyRound")
        @Suppress("UNCHECKED_CAST")
        return handlers["fruitPartyRound"]?.invoke(emptyList()) as FruitPartyRoundResponse?
    }

    override suspend fun fruitPartyMyBets(): FruitPartyMyBetsResponse? {
        record("fruitPartyMyBets")
        @Suppress("UNCHECKED_CAST")
        return handlers["fruitPartyMyBets"]?.invoke(emptyList()) as FruitPartyMyBetsResponse?
    }

    override suspend fun fruitPartyHistory(): FruitPartyHistoryResponse? {
        record("fruitPartyHistory")
        @Suppress("UNCHECKED_CAST")
        return handlers["fruitPartyHistory"]?.invoke(emptyList()) as FruitPartyHistoryResponse?
    }

    override suspend fun fruitPartyBet(userId: String, fruitKey: String, amount: Long, requestId: String): FruitPartyBetResponse? {
        record("fruitPartyBet", userId, fruitKey, amount, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["fruitPartyBet"]?.invoke(listOf(userId, fruitKey, amount, requestId)) as FruitPartyBetResponse?
    }

    override suspend fun greedyGirlRound(): GreedyGirlRoundResponse? {
        record("greedyGirlRound")
        @Suppress("UNCHECKED_CAST")
        return handlers["greedyGirlRound"]?.invoke(emptyList()) as GreedyGirlRoundResponse?
    }

    override suspend fun greedyGirlMyBets(): GreedyGirlMyBetsResponse? {
        record("greedyGirlMyBets")
        @Suppress("UNCHECKED_CAST")
        return handlers["greedyGirlMyBets"]?.invoke(emptyList()) as GreedyGirlMyBetsResponse?
    }

    override suspend fun greedyGirlHistory(): GreedyGirlHistoryResponse? {
        record("greedyGirlHistory")
        @Suppress("UNCHECKED_CAST")
        return handlers["greedyGirlHistory"]?.invoke(emptyList()) as GreedyGirlHistoryResponse?
    }

    override suspend fun greedyGirlBet(userId: String, foodKey: String, amount: Long, requestId: String): GreedyGirlBetResponse? {
        record("greedyGirlBet", userId, foodKey, amount, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["greedyGirlBet"]?.invoke(listOf(userId, foodKey, amount, requestId)) as GreedyGirlBetResponse?
    }

    override suspend fun aviatorRound(): JsonElement? {
        record("aviatorRound")
        @Suppress("UNCHECKED_CAST")
        return handlers["aviatorRound"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun aviatorMyBets(): JsonElement? {
        record("aviatorMyBets")
        @Suppress("UNCHECKED_CAST")
        return handlers["aviatorMyBets"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun aviatorHistory(): JsonElement? {
        record("aviatorHistory")
        @Suppress("UNCHECKED_CAST")
        return handlers["aviatorHistory"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun aviatorBet(amount: Long, requestId: String, autoCashout: Double?): JsonElement? {
        record("aviatorBet", amount, requestId, autoCashout)
        @Suppress("UNCHECKED_CAST")
        return handlers["aviatorBet"]?.invoke(listOf(amount, requestId, autoCashout)) as JsonElement?
    }

    override suspend fun aviatorCashout(requestId: String): JsonElement? {
        record("aviatorCashout", requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["aviatorCashout"]?.invoke(listOf(requestId)) as JsonElement?
    }

    override suspend fun lucky777State(): JsonElement? {
        record("lucky777State")
        @Suppress("UNCHECKED_CAST")
        return handlers["lucky777State"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun lucky777Spin(amount: Long, requestId: String): JsonElement? {
        record("lucky777Spin", amount, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["lucky777Spin"]?.invoke(listOf(amount, requestId)) as JsonElement?
    }

    override suspend fun lucky777MySpins(): JsonElement? {
        record("lucky777MySpins")
        @Suppress("UNCHECKED_CAST")
        return handlers["lucky777MySpins"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun megawheelState(): JsonElement? {
        record("megawheelState")
        @Suppress("UNCHECKED_CAST")
        return handlers["megawheelState"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun megawheelSpin(amount: Long, requestId: String): JsonElement? {
        record("megawheelSpin", amount, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["megawheelSpin"]?.invoke(listOf(amount, requestId)) as JsonElement?
    }

    override suspend fun megawheelMySpins(): JsonElement? {
        record("megawheelMySpins")
        @Suppress("UNCHECKED_CAST")
        return handlers["megawheelMySpins"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun dragontigerState(): JsonElement? {
        record("dragontigerState")
        @Suppress("UNCHECKED_CAST")
        return handlers["dragontigerState"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun dragontigerDeal(amount: Long, choice: String, requestId: String): JsonElement? {
        record("dragontigerDeal", amount, choice, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["dragontigerDeal"]?.invoke(listOf(amount, choice, requestId)) as JsonElement?
    }

    override suspend fun dragontigerMyDeals(): JsonElement? {
        record("dragontigerMyDeals")
        @Suppress("UNCHECKED_CAST")
        return handlers["dragontigerMyDeals"]?.invoke(emptyList()) as JsonElement?
    }

    override suspend fun ludoState(roomId: String, playerCount: Int?, colorPair: String?): LudoStateResponse? {
        record("ludoState", roomId, playerCount, colorPair)
        @Suppress("UNCHECKED_CAST")
        return handlers["ludoState"]?.invoke(listOf(roomId, playerCount, colorPair)) as LudoStateResponse?
    }

    override suspend fun ludoRoll(roomId: String): LudoStateResponse? {
        record("ludoRoll", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["ludoRoll"]?.invoke(listOf(roomId)) as LudoStateResponse?
    }

    override suspend fun ludoMove(roomId: String, tokenIndex: Int): LudoStateResponse? {
        record("ludoMove", roomId, tokenIndex)
        @Suppress("UNCHECKED_CAST")
        return handlers["ludoMove"]?.invoke(listOf(roomId, tokenIndex)) as LudoStateResponse?
    }

    override suspend fun ludoLeave(roomId: String): LudoStateResponse? {
        record("ludoLeave", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["ludoLeave"]?.invoke(listOf(roomId)) as LudoStateResponse?
    }

    override suspend fun ludoReset(roomId: String): LudoStateResponse? {
        record("ludoReset", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["ludoReset"]?.invoke(listOf(roomId)) as LudoStateResponse?
    }

    override suspend fun createLuckyGame(roomId: String, price: Long, range: String): LuckyGameResponse? {
        record("createLuckyGame", roomId, price, range)
        @Suppress("UNCHECKED_CAST")
        return handlers["createLuckyGame"]?.invoke(listOf(roomId, price, range)) as LuckyGameResponse?
    }

    override suspend fun getLuckyGame(roomId: String): LuckyGameResponse? {
        record("getLuckyGame", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["getLuckyGame"]?.invoke(listOf(roomId)) as LuckyGameResponse?
    }

    override suspend fun joinLuckyGame(roomId: String, gameId: String, seatIndex: Int): LuckyGameResponse? {
        record("joinLuckyGame", roomId, gameId, seatIndex)
        @Suppress("UNCHECKED_CAST")
        return handlers["joinLuckyGame"]?.invoke(listOf(roomId, gameId, seatIndex)) as LuckyGameResponse?
    }

    override suspend fun cancelLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        record("cancelLuckyGame", roomId, gameId)
        @Suppress("UNCHECKED_CAST")
        return handlers["cancelLuckyGame"]?.invoke(listOf(roomId, gameId)) as LuckyGameResponse?
    }

    override suspend fun startLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        record("startLuckyGame", roomId, gameId)
        @Suppress("UNCHECKED_CAST")
        return handlers["startLuckyGame"]?.invoke(listOf(roomId, gameId)) as LuckyGameResponse?
    }

    override suspend fun drawLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        record("drawLuckyGame", roomId, gameId)
        @Suppress("UNCHECKED_CAST")
        return handlers["drawLuckyGame"]?.invoke(listOf(roomId, gameId)) as LuckyGameResponse?
    }

    override suspend fun drawRoomLuckyNumber(roomId: String, price: Long, range: String): LuckyNumberDrawResponse? {
        record("drawRoomLuckyNumber", roomId, price, range)
        @Suppress("UNCHECKED_CAST")
        return handlers["drawRoomLuckyNumber"]?.invoke(listOf(roomId, price, range)) as LuckyNumberDrawResponse?
    }

    override suspend fun luckyNumberEvents(roomId: String): LuckyNumberEventsResponse? {
        record("luckyNumberEvents", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["luckyNumberEvents"]?.invoke(listOf(roomId)) as LuckyNumberEventsResponse?
    }

    override suspend fun roomLuckyPouch(roomId: String): LuckyPouchResponse? {
        record("roomLuckyPouch", roomId)
        @Suppress("UNCHECKED_CAST")
        return handlers["roomLuckyPouch"]?.invoke(listOf(roomId)) as LuckyPouchResponse?
    }

    override suspend fun createRoomLuckyPouch(roomId: String, userId: String, totalCoins: Long, slots: Int, requestId: String): CreateLuckyPouchResponse? {
        record("createRoomLuckyPouch", roomId, userId, totalCoins, slots, requestId)
        @Suppress("UNCHECKED_CAST")
        return handlers["createRoomLuckyPouch"]?.invoke(listOf(roomId, userId, totalCoins, slots, requestId)) as CreateLuckyPouchResponse?
    }

    override suspend fun claimRoomLuckyPouch(roomId: String, userId: String): ClaimLuckyPouchResponse? {
        record("claimRoomLuckyPouch", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["claimRoomLuckyPouch"]?.invoke(listOf(roomId, userId)) as ClaimLuckyPouchResponse?
    }

    override suspend fun gameRooms(userId: String): GameRoomsResponse? {
        record("gameRooms", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["gameRooms"]?.invoke(listOf(userId)) as GameRoomsResponse?
    }

    override suspend fun createGameRoom(userId: String, name: String): CreateGameRoomResponse? {
        record("createGameRoom", userId, name)
        @Suppress("UNCHECKED_CAST")
        return handlers["createGameRoom"]?.invoke(listOf(userId, name)) as CreateGameRoomResponse?
    }

    override suspend fun gameRoom(roomId: String, userId: String): GameRoomResponse? {
        record("gameRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["gameRoom"]?.invoke(listOf(roomId, userId)) as GameRoomResponse?
    }

    override suspend fun joinGameRoom(roomId: String, userId: String): JoinGameRoomResponse? {
        record("joinGameRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["joinGameRoom"]?.invoke(listOf(roomId, userId)) as JoinGameRoomResponse?
    }

    override suspend fun tapGameRoom(roomId: String, userId: String): TapGameRoomResponse? {
        record("tapGameRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["tapGameRoom"]?.invoke(listOf(roomId, userId)) as TapGameRoomResponse?
    }

    override suspend fun leaveGameRoom(roomId: String, userId: String): OkResponse? {
        record("leaveGameRoom", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["leaveGameRoom"]?.invoke(listOf(roomId, userId)) as OkResponse?
    }

    override suspend fun gameRoomMessages(roomId: String, userId: String): GameRoomMessagesResponse? {
        record("gameRoomMessages", roomId, userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["gameRoomMessages"]?.invoke(listOf(roomId, userId)) as GameRoomMessagesResponse?
    }

    override suspend fun sendGameRoomMessage(roomId: String, userId: String, text: String): SendGameRoomMessageResponse? {
        record("sendGameRoomMessage", roomId, userId, text)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendGameRoomMessage"]?.invoke(listOf(roomId, userId, text)) as SendGameRoomMessageResponse?
    }

    override suspend fun familyList(country: String?): FamilyListResponse? {
        record("familyList", country)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyList"]?.invoke(listOf(country)) as FamilyListResponse?
    }

    override suspend fun familyState(userId: String): FamilyStateResponse? {
        record("familyState", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyState"]?.invoke(listOf(userId)) as FamilyStateResponse?
    }

    override suspend fun createFamily(userId: String, name: String, tag: String, approvalRequired: Boolean, logoKey: String?, idempotencyKey: String): CreateFamilyResponse? {
        record("createFamily", userId, name, tag, approvalRequired, logoKey, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["createFamily"]?.invoke(listOf(userId, name, tag, approvalRequired, logoKey, idempotencyKey)) as CreateFamilyResponse?
    }

    override suspend fun requestFamilyJoin(userId: String, familyId: String): FamilyJoinRequestResponse? {
        record("requestFamilyJoin", userId, familyId)
        @Suppress("UNCHECKED_CAST")
        return handlers["requestFamilyJoin"]?.invoke(listOf(userId, familyId)) as FamilyJoinRequestResponse?
    }

    override suspend fun resolveFamilyJoin(userId: String, targetUserId: String, approve: Boolean): FamilyJoinResolveResponse? {
        record("resolveFamilyJoin", userId, targetUserId, approve)
        @Suppress("UNCHECKED_CAST")
        return handlers["resolveFamilyJoin"]?.invoke(listOf(userId, targetUserId, approve)) as FamilyJoinResolveResponse?
    }

    override suspend fun setFamilyAdmin(userId: String, targetUserId: String, admin: Boolean): FamilySetRoleResponse? {
        record("setFamilyAdmin", userId, targetUserId, admin)
        @Suppress("UNCHECKED_CAST")
        return handlers["setFamilyAdmin"]?.invoke(listOf(userId, targetUserId, admin)) as FamilySetRoleResponse?
    }

    override suspend fun setFamilyRole(userId: String, targetUserId: String, role: String): FamilySetRoleResponse? {
        record("setFamilyRole", userId, targetUserId, role)
        @Suppress("UNCHECKED_CAST")
        return handlers["setFamilyRole"]?.invoke(listOf(userId, targetUserId, role)) as FamilySetRoleResponse?
    }

    override suspend fun removeFamilyMember(userId: String, targetUserId: String): OkResponse? {
        record("removeFamilyMember", userId, targetUserId)
        @Suppress("UNCHECKED_CAST")
        return handlers["removeFamilyMember"]?.invoke(listOf(userId, targetUserId)) as OkResponse?
    }

    override suspend fun leaveFamily(userId: String): FamilyLeaveResponse? {
        record("leaveFamily", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["leaveFamily"]?.invoke(listOf(userId)) as FamilyLeaveResponse?
    }

    override suspend fun updateFamilyNameTag(userId: String, name: String?, tag: String?): UpdateFamilyNameTagResponse? {
        record("updateFamilyNameTag", userId, name, tag)
        @Suppress("UNCHECKED_CAST")
        return handlers["updateFamilyNameTag"]?.invoke(listOf(userId, name, tag)) as UpdateFamilyNameTagResponse?
    }

    override suspend fun updateFamilyNotice(userId: String, notice: String): FamilyNoticeResponse? {
        record("updateFamilyNotice", userId, notice)
        @Suppress("UNCHECKED_CAST")
        return handlers["updateFamilyNotice"]?.invoke(listOf(userId, notice)) as FamilyNoticeResponse?
    }

    override suspend fun familyWalletTransfers(limit: Int): FamilyWalletTransfersResponse? {
        record("familyWalletTransfers", limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyWalletTransfers"]?.invoke(listOf(limit)) as FamilyWalletTransfersResponse?
    }

    override suspend fun sendFamilyCoins(receiverUserId: String, coins: Long, idempotencyKey: String): SendFamilyCoinsResponse? {
        record("sendFamilyCoins", receiverUserId, coins, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["sendFamilyCoins"]?.invoke(listOf(receiverUserId, coins, idempotencyKey)) as SendFamilyCoinsResponse?
    }

    override suspend fun familyCheckIn(userId: String): FamilyCheckInResponse? {
        record("familyCheckIn", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyCheckIn"]?.invoke(listOf(userId)) as FamilyCheckInResponse?
    }

    override suspend fun familyDetail(familyId: String): FamilyDetailResponse? {
        record("familyDetail", familyId)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyDetail"]?.invoke(listOf(familyId)) as FamilyDetailResponse?
    }

    override suspend fun familyMonthlyRanking(familyId: String, kind: String): FamilyMonthlyRankingResponse? {
        record("familyMonthlyRanking", familyId, kind)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyMonthlyRanking"]?.invoke(listOf(familyId, kind)) as FamilyMonthlyRankingResponse?
    }

    override suspend fun familyTasks(): FamilyTasksResponse? {
        record("familyTasks")
        @Suppress("UNCHECKED_CAST")
        return handlers["familyTasks"]?.invoke(emptyList()) as FamilyTasksResponse?
    }

    override suspend fun familyTaskProgress(userId: String, kind: String, minutes: Int): FamilyTaskProgressResponse? {
        record("familyTaskProgress", userId, kind, minutes)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyTaskProgress"]?.invoke(listOf(userId, kind, minutes)) as FamilyTaskProgressResponse?
    }

    override suspend fun familyVault(familyId: String, limit: Int): FamilyVaultResponse? {
        record("familyVault", familyId, limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyVault"]?.invoke(listOf(familyId, limit)) as FamilyVaultResponse?
    }

    override suspend fun familyTrends(familyId: String, limit: Int): FamilyTrendsResponse? {
        record("familyTrends", familyId, limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyTrends"]?.invoke(listOf(familyId, limit)) as FamilyTrendsResponse?
    }

    override suspend fun createFamilyTrendPost(userId: String, text: String): CreateFamilyTrendPostResponse? {
        record("createFamilyTrendPost", userId, text)
        @Suppress("UNCHECKED_CAST")
        return handlers["createFamilyTrendPost"]?.invoke(listOf(userId, text)) as CreateFamilyTrendPostResponse?
    }

    override suspend fun likeFamilyTrendPost(userId: String, postId: String): LikeFamilyTrendPostResponse? {
        record("likeFamilyTrendPost", userId, postId)
        @Suppress("UNCHECKED_CAST")
        return handlers["likeFamilyTrendPost"]?.invoke(listOf(userId, postId)) as LikeFamilyTrendPostResponse?
    }

    override suspend fun commentFamilyTrendPost(userId: String, postId: String, text: String): CommentFamilyTrendPostResponse? {
        record("commentFamilyTrendPost", userId, postId, text)
        @Suppress("UNCHECKED_CAST")
        return handlers["commentFamilyTrendPost"]?.invoke(listOf(userId, postId, text)) as CommentFamilyTrendPostResponse?
    }

    override suspend fun familyTrendComments(postId: String): FamilyTrendCommentsResponse? {
        record("familyTrendComments", postId)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyTrendComments"]?.invoke(listOf(postId)) as FamilyTrendCommentsResponse?
    }

    override suspend fun familyWeekly(familyId: String): FamilyWeeklyResponse? {
        record("familyWeekly", familyId)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyWeekly"]?.invoke(listOf(familyId)) as FamilyWeeklyResponse?
    }

    override suspend fun familyLuckyWheelSpin(userId: String, familyId: String, idempotencyKey: String): FamilyLuckyWheelSpinResponse? {
        record("familyLuckyWheelSpin", userId, familyId, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyLuckyWheelSpin"]?.invoke(listOf(userId, familyId, idempotencyKey)) as FamilyLuckyWheelSpinResponse?
    }

    override suspend fun familyLuckyDrawRecords(familyId: String, limit: Int): FamilyLuckyDrawRecordsResponse? {
        record("familyLuckyDrawRecords", familyId, limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["familyLuckyDrawRecords"]?.invoke(listOf(familyId, limit)) as FamilyLuckyDrawRecordsResponse?
    }

    override suspend fun cpState(userId: String): CpResponse? {
        record("cpState", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpState"]?.invoke(listOf(userId)) as CpResponse?
    }

    override suspend fun cpRequest(userId: String, targetUserId: String, idempotencyKey: String): CpRequestResponse? {
        record("cpRequest", userId, targetUserId, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpRequest"]?.invoke(listOf(userId, targetUserId, idempotencyKey)) as CpRequestResponse?
    }

    override suspend fun cpRespond(userId: String, accept: Boolean): CpResponse? {
        record("cpRespond", userId, accept)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpRespond"]?.invoke(listOf(userId, accept)) as CpResponse?
    }

    override suspend fun cpDisconnectRequest(userId: String, idempotencyKey: String): CpResponse? {
        record("cpDisconnectRequest", userId, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpDisconnectRequest"]?.invoke(listOf(userId, idempotencyKey)) as CpResponse?
    }

    override suspend fun cpDisconnectRespond(userId: String, accept: Boolean): CpResponse? {
        record("cpDisconnectRespond", userId, accept)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpDisconnectRespond"]?.invoke(listOf(userId, accept)) as CpResponse?
    }

    override suspend fun cpHeartbeat(userId: String, action: String, choice: String?): CpResponse? {
        record("cpHeartbeat", userId, action, choice)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpHeartbeat"]?.invoke(listOf(userId, action, choice)) as CpResponse?
    }

    override suspend fun cpDisconnect(userId: String, idempotencyKey: String): CpResponse? {
        record("cpDisconnect", userId, idempotencyKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpDisconnect"]?.invoke(listOf(userId, idempotencyKey)) as CpResponse?
    }

    override suspend fun cpSetRing(userId: String, ringId: String?): CpResponse? {
        record("cpSetRing", userId, ringId)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpSetRing"]?.invoke(listOf(userId, ringId)) as CpResponse?
    }

    override suspend fun cpMemories(userId: String): CpMemoriesResponse? {
        record("cpMemories", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpMemories"]?.invoke(listOf(userId)) as CpMemoriesResponse?
    }

    override suspend fun addCpMemory(userId: String, text: String): AddCpMemoryResponse? {
        record("addCpMemory", userId, text)
        @Suppress("UNCHECKED_CAST")
        return handlers["addCpMemory"]?.invoke(listOf(userId, text)) as AddCpMemoryResponse?
    }

    override suspend fun cpRanking(limit: Int): CpRankingResponse? {
        record("cpRanking", limit)
        @Suppress("UNCHECKED_CAST")
        return handlers["cpRanking"]?.invoke(listOf(limit)) as CpRankingResponse?
    }

    override suspend fun feedbackHistory(userId: String): FeedbackHistoryResponse? {
        record("feedbackHistory", userId)
        @Suppress("UNCHECKED_CAST")
        return handlers["feedbackHistory"]?.invoke(listOf(userId)) as FeedbackHistoryResponse?
    }

    override suspend fun submitFeedback(userId: String, category: String, message: String, deviceInfo: String?, screenshotKey: String?): SubmitFeedbackResponse? {
        record("submitFeedback", userId, category, message, deviceInfo, screenshotKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["submitFeedback"]?.invoke(listOf(userId, category, message, deviceInfo, screenshotKey)) as SubmitFeedbackResponse?
    }

    override suspend fun submitCrashReport(userId: String, error: String, stack: String, route: String, deviceInfo: String, appVersion: String): CrashReportResponse? {
        record("submitCrashReport", userId, error, stack, route, deviceInfo, appVersion)
        @Suppress("UNCHECKED_CAST")
        return handlers["submitCrashReport"]?.invoke(listOf(userId, error, stack, route, deviceInfo, appVersion)) as CrashReportResponse?
    }

    override suspend fun submitProblemReport(userId: String, type: String, route: String, durationMs: Long?, errorCode: String, giftId: String, roomId: String, message: String, deviceInfo: String, appVersion: String): ProblemReportResponse? {
        record("submitProblemReport", userId, type, route, durationMs, errorCode, giftId, roomId, message, deviceInfo, appVersion)
        @Suppress("UNCHECKED_CAST")
        return handlers["submitProblemReport"]?.invoke(listOf(userId, type, route, durationMs, errorCode, giftId, roomId, message, deviceInfo, appVersion)) as ProblemReportResponse?
    }

    override suspend fun legalConsentAccepted(version: String): LegalConsentResponse? {
        record("legalConsentAccepted", version)
        @Suppress("UNCHECKED_CAST")
        return handlers["legalConsentAccepted"]?.invoke(listOf(version)) as LegalConsentResponse?
    }

    override suspend fun acceptLegalConsent(version: String): LegalConsentResponse? {
        record("acceptLegalConsent", version)
        @Suppress("UNCHECKED_CAST")
        return handlers["acceptLegalConsent"]?.invoke(listOf(version)) as LegalConsentResponse?
    }

    override suspend fun signH5Page(key: String): H5SignResponse? {
        record("signH5Page", key)
        @Suppress("UNCHECKED_CAST")
        return handlers["signH5Page"]?.invoke(listOf(key)) as H5SignResponse?
    }

    override suspend fun setRoomAvatar(roomId: String, userId: String, avatarKey: String): SetRoomAvatarResponse? {
        record("setRoomAvatar", roomId, userId, avatarKey)
        @Suppress("UNCHECKED_CAST")
        return handlers["setRoomAvatar"]?.invoke(listOf(roomId, userId, avatarKey)) as SetRoomAvatarResponse?
    }

    override suspend fun uploadImage(key: String, bytes: ByteArray, contentType: String): String? {
        record("uploadImage", key, bytes, contentType)
        @Suppress("UNCHECKED_CAST")
        return handlers["uploadImage"]?.invoke(listOf(key, bytes, contentType)) as String?
    }

    override suspend fun uploadUserFile(key: String, bytes: ByteArray, contentType: String): String? {
        record("uploadUserFile", key, bytes, contentType)
        @Suppress("UNCHECKED_CAST")
        return handlers["uploadUserFile"]?.invoke(listOf(key, bytes, contentType)) as String?
    }

}
