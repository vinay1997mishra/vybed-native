package com.vybed.app.ui.wallet

import com.vybed.app.data.api.*

/**
 * Test fake for [BackendApi] (Batch 1e wiring tests).
 *
 * Generated from the real interface (see /tmp/gen_fake.py) so it
 * stays in step with the 221-method contract: every method is
 * overridden; methods the wiring does not call return null, and
 * the wired methods record their calls in [calls] and return
 * their configurable `*Response` var (null by default, i.e. a
 * failed/empty server answer). Set a var to an `ok = true`
 * response to simulate the server answering, or leave it null
 * to simulate no answer. [calls] proves the wiring invoked the
 * right method with the right arguments.
 *
 * [throwingMethods] lets a test make one method throw, proving
 * the wiring never propagates an exception (last-known state).
 */
class FakeBackendApi : BackendApi {

    /** One recorded call: method name + arguments in order. */
    data class Call(val method: String, val args: List<Any?>)

    /** Every call the wiring made, in order. */
    val calls = mutableListOf<Call>()

    /** Methods that throw instead of answering (by name). */
    val throwingMethods = mutableSetOf<String>()

    /** Canned answer for [bindGoogleIdentity] (null = no server answer). */
    var bindGoogleIdentityResponse: BindGoogleResponse? = null
    /** Canned answer for [bindInvitationCode] (null = no server answer). */
    var bindInvitationCodeResponse: BindInvitationResponse? = null
    /** Canned answer for [claimIdLevelReward] (null = no server answer). */
    var claimIdLevelRewardResponse: OkResponse? = null
    /** Canned answer for [claimVipDailyReward] (null = no server answer). */
    var claimVipDailyRewardResponse: VipDailyRewardResponse? = null
    /** Canned answer for [claimWeeklySignIn] (null = no server answer). */
    var claimWeeklySignInResponse: WeeklySignInClaimResponse? = null
    /** Canned answer for [coinsHistory] (null = no server answer). */
    var coinsHistoryResponse: CoinsHistoryResponse? = null
    /** Canned answer for [completeEmailPassword] (null = no server answer). */
    var completeEmailPasswordResponse: SessionResponse? = null
    /** Canned answer for [convertDiamonds] (null = no server answer). */
    var convertDiamondsResponse: ConvertDiamondsResponse? = null
    /** Canned answer for [diamondsHistory] (null = no server answer). */
    var diamondsHistoryResponse: DiamondsHistoryResponse? = null
    /** Canned answer for [idLevelStatus] (null = no server answer). */
    var idLevelStatusResponse: IdLevelResponse? = null
    /** Canned answer for [inviteSummary] (null = no server answer). */
    var inviteSummaryResponse: InviteSummaryResponse? = null
    /** Canned answer for [profileVisitorsSummary] (null = no server answer). */
    var profileVisitorsSummaryResponse: VisitorsResponse? = null
    /** Canned answer for [purchaseUniqueId] (null = no server answer). */
    var purchaseUniqueIdResponse: PurchaseUniqueIdResponse? = null
    /** Canned answer for [roleWalletCoinTransfer] (null = no server answer). */
    var roleWalletCoinTransferResponse: RoleWalletTransferResponse? = null
    /** Canned answer for [roleWalletDetail] (null = no server answer). */
    var roleWalletDetailResponse: RoleWalletDetailResponse? = null
    /** Canned answer for [saveUserProfile] (null = no server answer). */
    var saveUserProfileResponse: SaveProfileResponse? = null
    /** Canned answer for [setRoleWalletCredential] (null = no server answer). */
    var setRoleWalletCredentialResponse: RoleWalletCredentialResponse? = null
    /** Canned answer for [setUserLanguage] (null = no server answer). */
    var setUserLanguageResponse: OkResponse? = null
    /** Canned answer for [socialStats] (null = no server answer). */
    var socialStatsResponse: SocialStatsResponse? = null
    /** Canned answer for [startEmailOtp] (null = no server answer). */
    var startEmailOtpResponse: EmailOtpStartResponse? = null
    /** Canned answer for [startEmailSession] (null = no server answer). */
    var startEmailSessionResponse: SessionResponse? = null
    /** Canned answer for [startGoogleSession] (null = no server answer). */
    var startGoogleSessionResponse: SessionResponse? = null
    /** Canned answer for [uniqueIdCatalog] (null = no server answer). */
    var uniqueIdCatalogResponse: UniqueIdCatalogResponse? = null
    /** Canned answer for [userProfile] (null = no server answer). */
    var userProfileResponse: UserProfileResponse? = null
    /** Canned answer for [verifyEmailOtp] (null = no server answer). */
    var verifyEmailOtpResponse: EmailOtpVerifyResponse? = null
    /** Canned answer for [vipDailyRewardStatus] (null = no server answer). */
    var vipDailyRewardStatusResponse: VipDailyRewardResponse? = null
    /** Canned answer for [vipStatus] (null = no server answer). */
    var vipStatusResponse: VipStatusResponse? = null
    /** Canned answer for [wallet] (null = no server answer). */
    var walletResponse: WalletResponse? = null
    /** Canned answer for [weeklySignInStatus] (null = no server answer). */
    var weeklySignInStatusResponse: WeeklySignInResponse? = null
    /** Canned answer for [withdrawInviteDollars] (null = no server answer). */
    var withdrawInviteDollarsResponse: WithdrawInviteDollarsResponse? = null

    override suspend fun health(): HealthResponse? {
        return null
    }

    override suspend fun authConfig(): AuthConfig? {
        return null
    }

    override suspend fun apiConfig(): ApiConfig? {
        return null
    }

    override suspend fun startEmailOtp(email: String, purpose: String = "signup"): EmailOtpStartResponse? {
        if (throwingMethods.contains("startEmailOtp")) throw IllegalStateException("fake startEmailOtp failure")
        calls += Call("startEmailOtp", listOf(email, purpose))
        return startEmailOtpResponse
    }

    override suspend fun verifyEmailOtp(requestId: String, otp: String): EmailOtpVerifyResponse? {
        if (throwingMethods.contains("verifyEmailOtp")) throw IllegalStateException("fake verifyEmailOtp failure")
        calls += Call("verifyEmailOtp", listOf(requestId, otp))
        return verifyEmailOtpResponse
    }

    override suspend fun completeEmailPassword(setupToken: String,
        password: String,
        displayName: String? = null,
        dateOfBirth: String? = null,): SessionResponse? {
        if (throwingMethods.contains("completeEmailPassword")) throw IllegalStateException("fake completeEmailPassword failure")
        calls += Call("completeEmailPassword", listOf(setupToken, password, displayName, dateOfBirth))
        return completeEmailPasswordResponse
    }

    override suspend fun startEmailSession(email: String, password: String): SessionResponse? {
        if (throwingMethods.contains("startEmailSession")) throw IllegalStateException("fake startEmailSession failure")
        calls += Call("startEmailSession", listOf(email, password))
        return startEmailSessionResponse
    }

    override suspend fun startGoogleSession(idToken: String): SessionResponse? {
        if (throwingMethods.contains("startGoogleSession")) throw IllegalStateException("fake startGoogleSession failure")
        calls += Call("startGoogleSession", listOf(idToken))
        return startGoogleSessionResponse
    }

    override suspend fun bindGoogleIdentity(idToken: String): BindGoogleResponse? {
        if (throwingMethods.contains("bindGoogleIdentity")) throw IllegalStateException("fake bindGoogleIdentity failure")
        calls += Call("bindGoogleIdentity", listOf(idToken))
        return bindGoogleIdentityResponse
    }

    override suspend fun refreshSession(): SessionResponse? {
        return null
    }

    override suspend fun listRooms(): RoomListResponse? {
        return null
    }

    override suspend fun createRoom(ownerUserId: String,
        ownerName: String,
        name: String,
        seatCount: Int,
        partyMode: String = "Friends-making Party",
        roomMode: String = "voice",
        vipOnly: Int = 0,): CreateRoomResponse? {
        return null
    }

    override suspend fun roomMembers(roomId: String): RoomMembersResponse? {
        return null
    }

    override suspend fun wallet(userId: String): WalletResponse? {
        if (throwingMethods.contains("wallet")) throw IllegalStateException("fake wallet failure")
        calls += Call("wallet", listOf(userId))
        return walletResponse
    }

    override suspend fun userProfile(userId: String, recordVisit: Boolean = true): UserProfileResponse? {
        if (throwingMethods.contains("userProfile")) throw IllegalStateException("fake userProfile failure")
        calls += Call("userProfile", listOf(userId, recordVisit))
        return userProfileResponse
    }

    override suspend fun saveUserProfile(request: SaveProfileRequest): SaveProfileResponse? {
        if (throwingMethods.contains("saveUserProfile")) throw IllegalStateException("fake saveUserProfile failure")
        calls += Call("saveUserProfile", listOf(request))
        return saveUserProfileResponse
    }

    override suspend fun giftCatalog(userId: String): GiftCatalogResponse? {
        return null
    }

    override suspend fun setUserLanguage(userId: String, language: String): OkResponse? {
        if (throwingMethods.contains("setUserLanguage")) throw IllegalStateException("fake setUserLanguage failure")
        calls += Call("setUserLanguage", listOf(userId, language))
        return setUserLanguageResponse
    }

    override suspend fun setUserAvatar(userId: String, avatarKey: String): OkResponse? {
        return null
    }

    override suspend fun userByPublicId(publicId: String): UserByPublicIdResponse? {
        return null
    }

    override suspend fun profileVisitorsSummary(userId: String): VisitorsResponse? {
        if (throwingMethods.contains("profileVisitorsSummary")) throw IllegalStateException("fake profileVisitorsSummary failure")
        calls += Call("profileVisitorsSummary", listOf(userId))
        return profileVisitorsSummaryResponse
    }

    override suspend fun search(query: String): SearchResponse? {
        return null
    }

    override suspend fun socialStats(userId: String): SocialStatsResponse? {
        if (throwingMethods.contains("socialStats")) throw IllegalStateException("fake socialStats failure")
        calls += Call("socialStats", listOf(userId))
        return socialStatsResponse
    }

    override suspend fun followStatus(userId: String, targetUserId: String): FollowStatusResponse? {
        return null
    }

    override suspend fun setUserFollow(userId: String, targetUserId: String, follow: Boolean): FollowResponse? {
        return null
    }

    override suspend fun followers(userId: String): FollowersResponse? {
        return null
    }

    override suspend fun following(userId: String): FollowingResponse? {
        return null
    }

    override suspend fun blockedUsers(userId: String): BlockedUsersResponse? {
        return null
    }

    override suspend fun setUserBlocked(userId: String, targetUserId: String, blocked: Boolean): BlockResponse? {
        return null
    }

    override suspend fun friends(userId: String): FriendsResponse? {
        return null
    }

    override suspend fun addFriend(userId: String, friendUserId: String): OkResponse? {
        return null
    }

    override suspend fun removeFriend(userId: String, friendUserId: String): OkResponse? {
        return null
    }

    override suspend fun profileMedia(userId: String?): ProfileMediaResponse? {
        return null
    }

    override suspend fun saveProfileMedia(slot: String, assetKey: String): OkResponse? {
        return null
    }

    override suspend fun deleteProfileMedia(slot: String): OkResponse? {
        return null
    }

    override suspend fun profileTrends(userId: String, limit: Int = 40): ProfileTrendsResponse? {
        return null
    }

    override suspend fun addProfileTrend(userId: String, text: String): AddProfileTrendResponse? {
        return null
    }

    override suspend fun medals(userId: String): MedalsResponse? {
        return null
    }

    override suspend fun idLevelStatus(userId: String): IdLevelResponse? {
        if (throwingMethods.contains("idLevelStatus")) throw IllegalStateException("fake idLevelStatus failure")
        calls += Call("idLevelStatus", listOf(userId))
        return idLevelStatusResponse
    }

    override suspend fun shareRoomForIdLevel(userId: String, roomId: String): IdLevelShareResponse? {
        return null
    }

    override suspend fun claimIdLevelReward(userId: String, level: Int): OkResponse? {
        if (throwingMethods.contains("claimIdLevelReward")) throw IllegalStateException("fake claimIdLevelReward failure")
        calls += Call("claimIdLevelReward", listOf(userId, level))
        return claimIdLevelRewardResponse
    }

    override suspend fun joinRoom(roomId: String, userId: String, displayName: String, password: String? = null): OkResponse? {
        return null
    }

    override suspend fun leaveRoom(roomId: String, userId: String): OkResponse? {
        return null
    }

    override suspend fun deleteRoom(roomId: String, userId: String): OkResponse? {
        return null
    }

    override suspend fun setSeat(roomId: String, userId: String, seatIndex: Int?, micMuted: Boolean): OkResponse? {
        return null
    }

    override suspend fun setRoomAdmin(roomId: String, actorUserId: String, targetUserId: String, admin: Boolean): OkResponse? {
        return null
    }

    override suspend fun removeRoomMember(roomId: String, actorUserId: String, targetUserId: String, ban: Boolean = false): OkResponse? {
        return null
    }

    override suspend fun roomControls(roomId: String): RoomControlsResponse? {
        return null
    }

    override suspend fun setRoomControl(roomId: String,
        userId: String,
        action: String,
        seatIndex: Int? = null,
        targetUserId: String? = null,
        enabled: Boolean? = null,
        locked: Boolean? = null,
        muted: Boolean? = null,
        banned: Boolean? = null,
        accepted: Boolean? = null,
        micMode: String? = null,
        vipOnly: Int? = null,): RoomControlResponse? {
        return null
    }

    override suspend fun requestRoomSeat(roomId: String, userId: String, seatIndex: Int): OkResponse? {
        return null
    }

    override suspend fun resolveRoomSeatRequest(roomId: String, userId: String, targetUserId: String, approved: Boolean): OkResponse? {
        return null
    }

    override suspend fun roomSettings(roomId: String): RoomSettingsResponse? {
        return null
    }

    override suspend fun saveRoomSettings(roomId: String,
        userId: String,
        name: String,
        seatCount: Int,
        locked: Boolean,
        announcement: String,
        themeId: String = "dark",
        groupPkEnabled: Boolean = false,
        welcomeImageKey: String = "",
        partyMode: String = "Friends-making Party",
        roomMode: String = "voice",
        seatThemeId: String = "royal-gold",): OkResponse? {
        return null
    }

    override suspend fun roomThemes(roomId: String): RoomThemesResponse? {
        return null
    }

    override suspend fun createRoomTheme(roomId: String,
        name: String,
        assetKey: String,
        policyConfirmed: Boolean = true,
        durationDays: Int = 7,
        permanent: Boolean = false,): OkResponse? {
        return null
    }

    override suspend fun roomMessagesState(roomId: String): RoomMessagesResponse? {
        return null
    }

    override suspend fun sendRoomMessage(roomId: String, userId: String, text: String = "", imageKey: String? = null): SendRoomMessageResponse? {
        return null
    }

    override suspend fun clearRoomChat(roomId: String, userId: String): OkResponse? {
        return null
    }

    override suspend fun roomGiftEvents(roomId: String, after: Int, afterId: String = "", eventId: String = ""): RoomGiftEventsResponse? {
        return null
    }

    override suspend fun roomGiftRanking(roomId: String, period: String? = null): RoomGiftRankingResponse? {
        return null
    }

    override suspend fun globalRanking(kind: String, period: String): GlobalRankingResponse? {
        return null
    }

    override suspend fun roomRocketRewardStatus(roomId: String, rocketLevel: Int): RocketRewardResponse? {
        return null
    }

    override suspend fun claimRoomRocketReward(roomId: String, rocketLevel: Int): RocketRewardResponse? {
        return null
    }

    override suspend fun roomBlacklist(roomId: String): RoomBlacklistResponse? {
        return null
    }

    override suspend fun unblockRoomMember(roomId: String, targetUserId: String): OkResponse? {
        return null
    }

    override suspend fun roomJoinMode(roomId: String): RoomJoinModeResponse? {
        return null
    }

    override suspend fun setRoomJoinMode(roomId: String, joinMode: String): OkResponse? {
        return null
    }

    override suspend fun roomJoinRequests(roomId: String): RoomJoinRequestsResponse? {
        return null
    }

    override suspend fun resolveJoinRequest(roomId: String, targetUserId: String, action: String): OkResponse? {
        return null
    }

    override suspend fun claimRoomReward(roomId: String, type: String): ClaimRoomRewardResponse? {
        return null
    }

    override suspend fun reportRoom(roomId: String, userId: String, reason: String, details: String): OkResponse? {
        return null
    }

    override suspend fun followedRooms(userId: String): RoomListResponse? {
        return null
    }

    override suspend fun roomFollowStatus(roomId: String, userId: String): RoomFollowStatusResponse? {
        return null
    }

    override suspend fun setRoomFollow(roomId: String, userId: String, follow: Boolean): OkResponse? {
        return null
    }

    override suspend fun roomKickStatus(roomId: String, userId: String): RoomKickStatusResponse? {
        return null
    }

    override suspend fun activeBanners(): BannersResponse? {
        return null
    }

    override suspend fun globalBanners(): GlobalBannersResponse? {
        return null
    }

    override suspend fun getRoomBgm(roomId: String): RoomBgmResponse? {
        return null
    }

    override suspend fun broadcastRoomBgm(roomId: String, songTitle: String, singer: String): OkResponse? {
        return null
    }

    override suspend fun stopRoomBgm(roomId: String): OkResponse? {
        return null
    }

    override suspend fun roomMembersOrNull(roomId: String): RoomMembersResponse? {
        return null
    }

    override suspend fun sendGift(roomId: String? = null,
        senderUserId: String,
        receiverUserId: String,
        giftId: String,
        coinCost: Long,
        count: Int = 1,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): SendGiftResponse? {
        return null
    }

    override suspend fun customGifts(userId: String): CustomGiftsResponse? {
        return null
    }

    override suspend fun createCustomGift(): OkResponse? {
        return null
    }

    override suspend fun uniqueIdCatalog(userId: String): UniqueIdCatalogResponse? {
        if (throwingMethods.contains("uniqueIdCatalog")) throw IllegalStateException("fake uniqueIdCatalog failure")
        calls += Call("uniqueIdCatalog", listOf(userId))
        return uniqueIdCatalogResponse
    }

    override suspend fun purchaseUniqueId(userId: String, publicId: String): PurchaseUniqueIdResponse? {
        if (throwingMethods.contains("purchaseUniqueId")) throw IllegalStateException("fake purchaseUniqueId failure")
        calls += Call("purchaseUniqueId", listOf(userId, publicId))
        return purchaseUniqueIdResponse
    }

    override suspend fun cosmetics(userId: String): CosmeticsResponse? {
        return null
    }

    override suspend fun purchaseCosmetic(userId: String, itemId: String, recipientUserId: String? = null): PurchaseCosmeticResponse? {
        return null
    }

    override suspend fun equipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? {
        return null
    }

    override suspend fun unequipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? {
        return null
    }

    override suspend fun vipStatus(userId: String): VipStatusResponse? {
        if (throwingMethods.contains("vipStatus")) throw IllegalStateException("fake vipStatus failure")
        calls += Call("vipStatus", listOf(userId))
        return vipStatusResponse
    }

    override suspend fun vipDailyRewardStatus(userId: String): VipDailyRewardResponse? {
        if (throwingMethods.contains("vipDailyRewardStatus")) throw IllegalStateException("fake vipDailyRewardStatus failure")
        calls += Call("vipDailyRewardStatus", listOf(userId))
        return vipDailyRewardStatusResponse
    }

    override suspend fun claimVipDailyReward(userId: String): VipDailyRewardResponse? {
        if (throwingMethods.contains("claimVipDailyReward")) throw IllegalStateException("fake claimVipDailyReward failure")
        calls += Call("claimVipDailyReward", listOf(userId))
        return claimVipDailyRewardResponse
    }

    override suspend fun updateVipPreference(userId: String, key: String, enabled: Boolean): VipPreferenceResponse? {
        return null
    }

    override suspend fun changeVipUniqueId(userId: String, customId: String): ChangeVipUniqueIdResponse? {
        return null
    }

    override suspend fun sendVipSayHi(userId: String, receiverUserId: String, message: String): VipSayHiResponse? {
        return null
    }

    override suspend fun vipSupportTickets(userId: String): VipSupportTicketsResponse? {
        return null
    }

    override suspend fun createVipSupportTicket(userId: String, subject: String, message: String): CreateVipSupportTicketResponse? {
        return null
    }

    override suspend fun vipSupportTicket(userId: String, ticketId: String): VipSupportTicketResponse? {
        return null
    }

    override suspend fun replyVipSupportTicket(userId: String, ticketId: String, message: String): OkResponse? {
        return null
    }

    override suspend fun rechargeProviders(): RechargeProvidersResponse? {
        return null
    }

    override suspend fun playPacks(): PlayPacksResponse? {
        return null
    }

    override suspend fun verifyPlayPurchase(productId: String, purchaseToken: String): VerifyPlayPurchaseResponse? {
        return null
    }

    override suspend fun coinsHistory(userId: String): CoinsHistoryResponse? {
        if (throwingMethods.contains("coinsHistory")) throw IllegalStateException("fake coinsHistory failure")
        calls += Call("coinsHistory", listOf(userId))
        return coinsHistoryResponse
    }

    override suspend fun diamondsHistory(userId: String): DiamondsHistoryResponse? {
        if (throwingMethods.contains("diamondsHistory")) throw IllegalStateException("fake diamondsHistory failure")
        calls += Call("diamondsHistory", listOf(userId))
        return diamondsHistoryResponse
    }

    override suspend fun convertDiamonds(userId: String, diamonds: Long): ConvertDiamondsResponse? {
        if (throwingMethods.contains("convertDiamonds")) throw IllegalStateException("fake convertDiamonds failure")
        calls += Call("convertDiamonds", listOf(userId, diamonds))
        return convertDiamondsResponse
    }

    override suspend fun roleWalletDetail(userId: String, walletType: String): RoleWalletDetailResponse? {
        if (throwingMethods.contains("roleWalletDetail")) throw IllegalStateException("fake roleWalletDetail failure")
        calls += Call("roleWalletDetail", listOf(userId, walletType))
        return roleWalletDetailResponse
    }

    override suspend fun setRoleWalletCredential(userId: String, walletType: String, credential: String, oldCredential: String? = null): RoleWalletCredentialResponse? {
        if (throwingMethods.contains("setRoleWalletCredential")) throw IllegalStateException("fake setRoleWalletCredential failure")
        calls += Call("setRoleWalletCredential", listOf(userId, walletType, credential, oldCredential))
        return setRoleWalletCredentialResponse
    }

    override suspend fun roleWalletCoinTransfer(userId: String,
        walletType: String,
        receiverUserId: String,
        receiverWalletType: String? = null,
        coins: Long,
        credential: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): RoleWalletTransferResponse? {
        if (throwingMethods.contains("roleWalletCoinTransfer")) throw IllegalStateException("fake roleWalletCoinTransfer failure")
        calls += Call("roleWalletCoinTransfer", listOf(userId, walletType, receiverUserId, receiverWalletType, coins, credential, idempotencyKey))
        return roleWalletCoinTransferResponse
    }

    override suspend fun coinSellerTransfer(sellerUserId: String,
        receiverUserId: String,
        coins: Long,
        pin: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): RoleWalletTransferResponse? {
        return null
    }

    override suspend fun weeklySignInStatus(userId: String): WeeklySignInResponse? {
        if (throwingMethods.contains("weeklySignInStatus")) throw IllegalStateException("fake weeklySignInStatus failure")
        calls += Call("weeklySignInStatus", listOf(userId))
        return weeklySignInStatusResponse
    }

    override suspend fun claimWeeklySignIn(userId: String): WeeklySignInClaimResponse? {
        if (throwingMethods.contains("claimWeeklySignIn")) throw IllegalStateException("fake claimWeeklySignIn failure")
        calls += Call("claimWeeklySignIn", listOf(userId))
        return claimWeeklySignInResponse
    }

    override suspend fun mineTasks(userId: String): MineTasksResponse? {
        return null
    }

    override suspend fun claimMineTask(userId: String, taskId: String): ClaimMineTaskResponse? {
        return null
    }

    override suspend fun inviteSummary(userId: String): InviteSummaryResponse? {
        if (throwingMethods.contains("inviteSummary")) throw IllegalStateException("fake inviteSummary failure")
        calls += Call("inviteSummary", listOf(userId))
        return inviteSummaryResponse
    }

    override suspend fun bindInvitationCode(userId: String, invitationCode: String, deviceKey: String? = null): BindInvitationResponse? {
        if (throwingMethods.contains("bindInvitationCode")) throw IllegalStateException("fake bindInvitationCode failure")
        calls += Call("bindInvitationCode", listOf(userId, invitationCode, deviceKey))
        return bindInvitationCodeResponse
    }

    override suspend fun withdrawInviteDollars(userId: String,
        providerUserId: String,
        amountUsdCents: Long,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): WithdrawInviteDollarsResponse? {
        if (throwingMethods.contains("withdrawInviteDollars")) throw IllegalStateException("fake withdrawInviteDollars failure")
        calls += Call("withdrawInviteDollars", listOf(userId, providerUserId, amountUsdCents, idempotencyKey))
        return withdrawInviteDollarsResponse
    }

    override suspend fun inbox(userId: String): InboxResponse? {
        return null
    }

    override suspend fun messageThread(userId: String, otherUserId: String): MessageThreadResponse? {
        return null
    }

    override suspend fun sendDirectMessage(senderUserId: String,
        receiverUserId: String,
        text: String,
        imageKey: String? = null,): SendDirectMessageResponse? {
        return null
    }

    override suspend fun deleteConversation(userId: String, otherUserId: String): DeleteConversationResponse? {
        return null
    }

    override suspend fun muteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? {
        return null
    }

    override suspend fun unmuteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? {
        return null
    }

    override suspend fun mutedMessageUsers(userId: String): MutedMessageUsersResponse? {
        return null
    }

    override suspend fun officialMessages(): OfficialMessagesResponse? {
        return null
    }

    override suspend fun activityMessages(userId: String): ActivityMessagesResponse? {
        return null
    }

    override suspend fun markActivityMessagesRead(userId: String, itemIds: List<String>): MarkActivityReadResponse? {
        return null
    }

    override suspend fun inboxRedEnvelopes(userId: String, otherUserId: String): RedEnvelopesResponse? {
        return null
    }

    override suspend fun sendInboxRedEnvelope(senderUserId: String, receiverUserId: String, amount: Long): SendRedEnvelopeResponse? {
        return null
    }

    override suspend fun claimInboxRedEnvelope(userId: String, envelopeId: String): ClaimRedEnvelopeResponse? {
        return null
    }

    override suspend fun startDirectCall(userId: String, receiverUserId: String): DirectCallResponse? {
        return null
    }

    override suspend fun incomingDirectCall(userId: String): DirectCallResponse? {
        return null
    }

    override suspend fun respondDirectCall(userId: String, callId: String, accept: Boolean): DirectCallResponse? {
        return null
    }

    override suspend fun directCallStatus(userId: String, callId: String): DirectCallResponse? {
        return null
    }

    override suspend fun endDirectCall(userId: String, callId: String): DirectCallResponse? {
        return null
    }

    override suspend fun callMuteSettings(userId: String): CallMuteSettingsResponse? {
        return null
    }

    override suspend fun setCallMuteSettings(userId: String, muteAll: Boolean? = null, ringtone: String? = null): CallMuteSettingsResponse? {
        return null
    }

    override suspend fun muteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? {
        return null
    }

    override suspend fun unmuteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? {
        return null
    }

    override suspend fun mutedCallUsers(userId: String): MutedCallUsersResponse? {
        return null
    }

    override suspend fun registerPushDevice(userId: String, token: String, enabled: Boolean, deviceKey: String? = null): PushDeviceResponse? {
        return null
    }

    override suspend fun setMessagePushEnabled(userId: String, enabled: Boolean): PushPreferencesResponse? {
        return null
    }

    override suspend fun fruitPartyRound(): FruitPartyRoundResponse? {
        return null
    }

    override suspend fun fruitPartyMyBets(): FruitPartyMyBetsResponse? {
        return null
    }

    override suspend fun fruitPartyHistory(): FruitPartyHistoryResponse? {
        return null
    }

    override suspend fun fruitPartyBet(userId: String,
        fruitKey: String,
        amount: Long,
        requestId: String = ApiClient.newIdempotencyKey(),): FruitPartyBetResponse? {
        return null
    }

    override suspend fun greedyGirlRound(): GreedyGirlRoundResponse? {
        return null
    }

    override suspend fun greedyGirlMyBets(): GreedyGirlMyBetsResponse? {
        return null
    }

    override suspend fun greedyGirlHistory(): GreedyGirlHistoryResponse? {
        return null
    }

    override suspend fun greedyGirlBet(userId: String,
        foodKey: String,
        amount: Long,
        requestId: String = ApiClient.newIdempotencyKey(),): GreedyGirlBetResponse? {
        return null
    }

    override suspend fun ludoState(roomId: String, playerCount: Int? = null, colorPair: String? = null): LudoStateResponse? {
        return null
    }

    override suspend fun ludoRoll(roomId: String): LudoStateResponse? {
        return null
    }

    override suspend fun ludoMove(roomId: String, tokenIndex: Int): LudoStateResponse? {
        return null
    }

    override suspend fun ludoLeave(roomId: String): LudoStateResponse? {
        return null
    }

    override suspend fun ludoReset(roomId: String): LudoStateResponse? {
        return null
    }

    override suspend fun createLuckyGame(roomId: String, price: Long, range: String): LuckyGameResponse? {
        return null
    }

    override suspend fun getLuckyGame(roomId: String): LuckyGameResponse? {
        return null
    }

    override suspend fun joinLuckyGame(roomId: String, gameId: String, seatIndex: Int): LuckyGameResponse? {
        return null
    }

    override suspend fun cancelLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        return null
    }

    override suspend fun startLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        return null
    }

    override suspend fun drawLuckyGame(roomId: String, gameId: String): LuckyGameResponse? {
        return null
    }

    override suspend fun drawRoomLuckyNumber(roomId: String, price: Long = 0L, range: String = "10-99"): LuckyNumberDrawResponse? {
        return null
    }

    override suspend fun luckyNumberEvents(roomId: String): LuckyNumberEventsResponse? {
        return null
    }

    override suspend fun roomLuckyPouch(roomId: String): LuckyPouchResponse? {
        return null
    }

    override suspend fun createRoomLuckyPouch(roomId: String,
        userId: String,
        totalCoins: Long,
        slots: Int,
        requestId: String = ApiClient.newIdempotencyKey(),): CreateLuckyPouchResponse? {
        return null
    }

    override suspend fun claimRoomLuckyPouch(roomId: String, userId: String): ClaimLuckyPouchResponse? {
        return null
    }

    override suspend fun gameRooms(userId: String): GameRoomsResponse? {
        return null
    }

    override suspend fun createGameRoom(userId: String, name: String): CreateGameRoomResponse? {
        return null
    }

    override suspend fun gameRoom(roomId: String, userId: String): GameRoomResponse? {
        return null
    }

    override suspend fun joinGameRoom(roomId: String, userId: String): JoinGameRoomResponse? {
        return null
    }

    override suspend fun tapGameRoom(roomId: String, userId: String): TapGameRoomResponse? {
        return null
    }

    override suspend fun leaveGameRoom(roomId: String, userId: String): OkResponse? {
        return null
    }

    override suspend fun gameRoomMessages(roomId: String, userId: String): GameRoomMessagesResponse? {
        return null
    }

    override suspend fun sendGameRoomMessage(roomId: String, userId: String, text: String): SendGameRoomMessageResponse? {
        return null
    }

    override suspend fun familyList(country: String? = null): FamilyListResponse? {
        return null
    }

    override suspend fun familyState(userId: String): FamilyStateResponse? {
        return null
    }

    override suspend fun createFamily(userId: String,
        name: String,
        tag: String,
        approvalRequired: Boolean = true,
        logoKey: String? = null,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): CreateFamilyResponse? {
        return null
    }

    override suspend fun requestFamilyJoin(userId: String, familyId: String): FamilyJoinRequestResponse? {
        return null
    }

    override suspend fun resolveFamilyJoin(userId: String, targetUserId: String, approve: Boolean): FamilyJoinResolveResponse? {
        return null
    }

    override suspend fun setFamilyAdmin(userId: String, targetUserId: String, admin: Boolean): FamilySetRoleResponse? {
        return null
    }

    override suspend fun setFamilyRole(userId: String, targetUserId: String, role: String): FamilySetRoleResponse? {
        return null
    }

    override suspend fun removeFamilyMember(userId: String, targetUserId: String): OkResponse? {
        return null
    }

    override suspend fun leaveFamily(userId: String): FamilyLeaveResponse? {
        return null
    }

    override suspend fun updateFamilyNameTag(userId: String, name: String? = null, tag: String? = null): UpdateFamilyNameTagResponse? {
        return null
    }

    override suspend fun updateFamilyNotice(userId: String, notice: String): FamilyNoticeResponse? {
        return null
    }

    override suspend fun familyWalletTransfers(limit: Int = 100): FamilyWalletTransfersResponse? {
        return null
    }

    override suspend fun sendFamilyCoins(receiverUserId: String,
        coins: Long,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): SendFamilyCoinsResponse? {
        return null
    }

    override suspend fun familyCheckIn(userId: String): FamilyCheckInResponse? {
        return null
    }

    override suspend fun familyDetail(familyId: String): FamilyDetailResponse? {
        return null
    }

    override suspend fun familyMonthlyRanking(familyId: String, kind: String): FamilyMonthlyRankingResponse? {
        return null
    }

    override suspend fun familyTasks(): FamilyTasksResponse? {
        return null
    }

    override suspend fun familyTaskProgress(userId: String, kind: String, minutes: Int): FamilyTaskProgressResponse? {
        return null
    }

    override suspend fun familyVault(familyId: String, limit: Int = 50): FamilyVaultResponse? {
        return null
    }

    override suspend fun familyTrends(familyId: String, limit: Int = 50): FamilyTrendsResponse? {
        return null
    }

    override suspend fun createFamilyTrendPost(userId: String, text: String): CreateFamilyTrendPostResponse? {
        return null
    }

    override suspend fun likeFamilyTrendPost(userId: String, postId: String): LikeFamilyTrendPostResponse? {
        return null
    }

    override suspend fun commentFamilyTrendPost(userId: String, postId: String, text: String): CommentFamilyTrendPostResponse? {
        return null
    }

    override suspend fun familyTrendComments(postId: String): FamilyTrendCommentsResponse? {
        return null
    }

    override suspend fun familyWeekly(familyId: String): FamilyWeeklyResponse? {
        return null
    }

    override suspend fun familyLuckyWheelSpin(userId: String,
        familyId: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): FamilyLuckyWheelSpinResponse? {
        return null
    }

    override suspend fun familyLuckyDrawRecords(familyId: String, limit: Int = 100): FamilyLuckyDrawRecordsResponse? {
        return null
    }

    override suspend fun cpState(userId: String): CpResponse? {
        return null
    }

    override suspend fun cpRequest(userId: String,
        targetUserId: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): CpRequestResponse? {
        return null
    }

    override suspend fun cpRespond(userId: String, accept: Boolean): CpResponse? {
        return null
    }

    override suspend fun cpDisconnectRequest(userId: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): CpResponse? {
        return null
    }

    override suspend fun cpDisconnectRespond(userId: String, accept: Boolean): CpResponse? {
        return null
    }

    override suspend fun cpHeartbeat(userId: String, action: String, choice: String? = null): CpResponse? {
        return null
    }

    override suspend fun cpDisconnect(userId: String,
        idempotencyKey: String = ApiClient.newIdempotencyKey(),): CpResponse? {
        return null
    }

    override suspend fun cpSetRing(userId: String, ringId: String? = null): CpResponse? {
        return null
    }

    override suspend fun cpMemories(userId: String): CpMemoriesResponse? {
        return null
    }

    override suspend fun addCpMemory(userId: String, text: String): AddCpMemoryResponse? {
        return null
    }

    override suspend fun cpRanking(limit: Int = 100): CpRankingResponse? {
        return null
    }

    override suspend fun feedbackHistory(userId: String): FeedbackHistoryResponse? {
        return null
    }

    override suspend fun submitFeedback(userId: String,
        category: String,
        message: String,
        deviceInfo: String? = null,
        screenshotKey: String? = null,): SubmitFeedbackResponse? {
        return null
    }

    override suspend fun submitCrashReport(userId: String,
        error: String,
        stack: String = "",
        route: String = "",
        deviceInfo: String = "",
        appVersion: String = "",): CrashReportResponse? {
        return null
    }

    override suspend fun legalConsentAccepted(version: String): LegalConsentResponse? {
        return null
    }

    override suspend fun acceptLegalConsent(version: String): LegalConsentResponse? {
        return null
    }

    override suspend fun signH5Page(key: String): H5SignResponse? {
        return null
    }

    override suspend fun setRoomAvatar(roomId: String, userId: String, avatarKey: String): SetRoomAvatarResponse? {
        return null
    }

    override suspend fun uploadImage(key: String, bytes: ByteArray, contentType: String): String? {
        return null
    }

    override suspend fun uploadUserFile(key: String, bytes: ByteArray, contentType: String): String? {
        return null
    }
}
