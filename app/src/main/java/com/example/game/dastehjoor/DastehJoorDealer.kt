package com.example.game.dastehjoor

import com.example.game.carddeck.CardDeckBinaryCodec
import com.example.game.carddeck.CardDeckCommitment
import com.example.game.carddeck.CardDeckContext
import com.example.game.carddeck.DealerSecretDeckBundle
import com.example.game.carddeck.DeckShuffleUtil
import com.example.game.carddeck.DeckSlotRef
import com.example.game.carddeck.SealedCardHandPayload
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.core.HiddenStateSealerHook
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.SealedPrivateGamePayload
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.security.CryptoSecureRandom
import com.example.security.HpkePublicKey
import com.example.security.PeerId
import com.example.security.PrivatePayloadSealer
import com.example.security.SecurityRandom

data class DastehJoorGeneratedSealedDeal(
    val command: DastehJoorCommand.CommitInitialDeal,
    val dealerBundle: DealerSecretDeckBundle,
    val entriesBySlotRef: Map<DeckSlotRef, SecretCardSlotEntry>
)

data class DastehJoorGeneratedLocalDeal(
    val command: DastehJoorCommand.CommitLocalDeal,
    val entriesByPlayer: Map<PlayerId, List<DastehJoorCardInstance>>
)

/**
 * پخش‌کننده رمزنگاری‌شده «دسته‌جور» با بازاستفاده مستقیم از `CardDeckCommitment`، `CardDeckBinaryCodec`
 * و `HiddenStateCommitHelper`:
 * - پدینگ ثابت `512B` برای دست ۴ کارتی اولیه و `128B` برای تک‌کارت در حال عبور (A -> B).
 * - بُر دوباره خودکار در صورتی که هر بازیکنی در شروع دارای ۴ کارت هم‌دسته باشد (تا ۸ تلاش + جایگشت قطعی).
 * - مهروموم‌کردن مستقیم کارت خروجی توسط فرستنده A به کلید عمومی HPKE همسایه B.
 */
object DastehJoorDealer {
    private const val PADDED_INITIAL_HAND_VERSION = 1
    private const val PADDED_TRANSFER_VERSION = 1
    private const val PADDED_DEALER_BUNDLE_VERSION = 1

    fun deckContext(roomId: RoomId, matchId: String, roundIndex: Int): CardDeckContext =
        CardDeckContext(
            roomId = roomId,
            gameId = DastehJoorConstants.GAME_ID,
            matchId = matchId,
            roundIndex = roundIndex
        )

    /**
     * بررسی اینکه آیا در دست اول هیچ بازیکنی ۴ کارت هم‌دسته دریافت کرده است یا خیر.
     */
    fun hasAnyStartingFourOfAKind(handsByPlayer: Map<PlayerId, List<String>>): Boolean =
        handsByPlayer.values.any { codes ->
            if (codes.size != DastehJoorConstants.CARDS_PER_CATEGORY) return@any false
            val firstCat = DastehJoorCard.parseCode(codes.first())?.first ?: codes.first()
            codes.all { (DastehJoorCard.parseCode(it)?.first ?: it) == firstCat }
        }

    /**
     * بُر ایمن با بُر دوباره خودکار تا هیچ بازیکنی با ۴ کارت هم‌دسته شروع نکند.
     * در صورت تمام شدن ۸ تلاش، یک جایگشت قطعی تضمینی اعمال می‌کند.
     */
    fun shuffleWithoutStartingFourOfAKind(
        seatOrder: List<PlayerId>,
        rawCodes: List<String>,
        random: SecurityRandom
    ): Pair<List<String>, Int> {
        var attempt = 0
        while (attempt < DastehJoorConstants.MAX_REDEAL_ATTEMPTS) {
            val shuffled = DeckShuffleUtil.shuffle(rawCodes, random)
            val dealt = allocateRoundRobin(seatOrder, shuffled)
            if (!hasAnyStartingFourOfAKind(dealt)) {
                return shuffled to attempt
            }
            attempt++
        }
        // جایگشت قطعی تضمینی: هر بازیکن از هر دسته دقیقاً یکی در دست آغازین نمی‌گیرد،
        // اما چیدمان متقاطع (slot = catIdx + pIdx) همیشه جلوی ۴تایی اولیه را برای N >= 3 می‌گیرد.
        val deterministic = ArrayList<String>(rawCodes.size)
        val n = seatOrder.size
        for (i in 0 until DastehJoorConstants.CARDS_PER_CATEGORY) {
            for (p in 0 until n) {
                val catIdx = (p + i) % n
                deterministic += rawCodes[catIdx * DastehJoorConstants.CARDS_PER_CATEGORY + i]
            }
        }
        return deterministic to DastehJoorConstants.MAX_REDEAL_ATTEMPTS
    }

    private fun allocateRoundRobin(seatOrder: List<PlayerId>, shuffled: List<String>): Map<PlayerId, List<String>> {
        val out = seatOrder.associateWith { ArrayList<String>(DastehJoorConstants.CARDS_PER_CATEGORY) }
        shuffled.forEachIndexed { idx, code ->
            out.getValue(seatOrder[idx % seatOrder.size]).add(code)
        }
        return out
    }

    fun generateLocalDeal(
        config: DastehJoorConfig,
        seatOrder: List<PlayerId>,
        matchSeed: ByteArray,
        roundIndex: Int,
        deckEpoch: Int,
        random: SecurityRandom = CryptoSecureRandom()
    ): DastehJoorGeneratedLocalDeal {
        val categories = DastehJoorCategoryCatalog.selectCategoriesForMatch(
            config = config,
            playerCount = seatOrder.size,
            matchSeed = matchSeed,
            roundIndex = roundIndex
        )
        val rawCodes = DastehJoorCategoryCatalog.buildDeckCodes(categories)
        val (shuffled, redealAttempt) = shuffleWithoutStartingFourOfAKind(seatOrder, rawCodes, random)
        val handsMap = seatOrder.associateWith { ArrayList<DastehJoorCardInstance>(DastehJoorConstants.CARDS_PER_CATEGORY) }
        shuffled.forEachIndexed { slotIdx, code ->
            val pid = seatOrder[slotIdx % seatOrder.size]
            val card = DastehJoorCategoryCatalog.resolveCard(code, config.customCategories)
            handsMap.getValue(pid).add(
                DastehJoorCardInstance(
                    slotRef = DeckSlotRef(deckEpoch = deckEpoch, slotIndex = slotIdx),
                    card = card,
                    receivedAtPassSeq = 0
                )
            )
        }
        val cmd = DastehJoorCommand.CommitLocalDeal(
            roundIndex = roundIndex,
            deckEpoch = deckEpoch,
            redealAttempt = redealAttempt,
            seatOrder = seatOrder,
            activeCategoryIds = categories.map { it.id },
            unsealedHandsByPlayer = handsMap
        )
        return DastehJoorGeneratedLocalDeal(cmd, handsMap)
    }

    fun generateAndSealDeal(
        roomId: RoomId,
        matchId: String,
        config: DastehJoorConfig,
        matchSeed: ByteArray,
        roundIndex: Int,
        deckEpoch: Int,
        seatOrder: List<PlayerId>,
        dealerPlayerId: PlayerId,
        verifiedHpkeKeys: Map<PlayerId, HpkePublicKey>,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<DastehJoorGeneratedSealedDeal> {
        if (!sealerHook.isSealingEnabled) {
            return Result.failure(IllegalStateException("HiddenStateSealerHook is disabled for dasteh_joor"))
        }
        if (seatOrder.size !in DastehJoorConstants.MIN_PLAYERS..DastehJoorConstants.MAX_PLAYERS) {
            return Result.failure(IllegalArgumentException("Invalid DastehJoor player count: ${seatOrder.size}"))
        }
        val dealerKey = verifiedHpkeKeys[dealerPlayerId]
            ?: return Result.failure(IllegalStateException("Missing verified HPKE key for dealer ${dealerPlayerId.value}"))

        val categories = DastehJoorCategoryCatalog.selectCategoriesForMatch(
            config = config,
            playerCount = seatOrder.size,
            matchSeed = matchSeed,
            roundIndex = roundIndex
        )
        val rawCodes = DastehJoorCategoryCatalog.buildDeckCodes(categories)
        val (shuffled, redealAttempt) = shuffleWithoutStartingFourOfAKind(seatOrder, rawCodes, random)

        val context = deckContext(roomId, matchId, roundIndex)
        val entries = ArrayList<SecretCardSlotEntry>(shuffled.size)
        val commitments = ArrayList<ByteArray>(shuffled.size)
        shuffled.forEachIndexed { slotIdx, code ->
            val salt = HiddenStateCommitHelper.generateSalt(random)
            val entry = SecretCardSlotEntry(
                deckEpoch = deckEpoch,
                slotIndex = slotIdx,
                cardCode = code,
                salt = salt
            )
            entries += entry
            commitments += CardDeckCommitment.computeSlotCommitment(context, entry)
        }

        val deckSalt = HiddenStateCommitHelper.generateSalt(random)
        val fullDeckHash = CardDeckCommitment.computeFullDeckCommitment(
            context = context,
            deckEpoch = deckEpoch,
            slotCommitments = commitments,
            deckSalt = deckSalt
        )

        val entriesByPlayer = seatOrder.associateWith { ArrayList<SecretCardSlotEntry>(DastehJoorConstants.CARDS_PER_CATEGORY) }
        entries.forEachIndexed { idx, entry ->
            entriesByPlayer.getValue(seatOrder[idx % seatOrder.size]).add(entry)
        }

        val sealedHands = LinkedHashMap<PlayerId, ByteArray>(seatOrder.size)
        val initialSlotRefs = LinkedHashMap<PlayerId, List<DeckSlotRef>>(seatOrder.size)
        val handPurpose = context.initialHandPurpose(deckEpoch)

        for (pid in seatOrder.sortedBy { it.value }) {
            val recipientKey = verifiedHpkeKeys[pid]
                ?: return Result.failure(IllegalStateException("Missing verified HPKE key for ${pid.value}"))
            val playerEntries = entriesByPlayer.getValue(pid)
            val rawHand = CardDeckBinaryCodec.encodeHandPayload(SealedCardHandPayload(playerEntries))
            val padded = HiddenStateCommitHelper.padToFixedBlock(
                version = PADDED_INITIAL_HAND_VERSION,
                payload = rawHand,
                blockSize = DastehJoorConstants.FIXED_INITIAL_HAND_BLOCK_BYTES
            )
            val sealed = sealerHook.sealForPlayer(
                roomId = roomId,
                gameId = DastehJoorConstants.GAME_ID,
                purpose = handPurpose,
                recipientPeerId = PeerId(pid.value),
                recipientPublicKeysetBytes = recipientKey.keysetBytes,
                plaintext = padded
            ).getOrElse { return Result.failure(it) }
            sealedHands[pid] = sealed.ciphertext
            initialSlotRefs[pid] = playerEntries.map { it.slotRef }
        }

        val bundle = DealerSecretDeckBundle(
            deckEpoch = deckEpoch,
            entries = entries,
            deckSalt = deckSalt
        )
        val paddedDealer = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_DEALER_BUNDLE_VERSION,
            payload = CardDeckBinaryCodec.encodeDealerDeckBundle(bundle),
            blockSize = DastehJoorConstants.FIXED_DEALER_BUNDLE_BLOCK_BYTES
        )
        val dealerEnv = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = DastehJoorConstants.GAME_ID,
            purpose = context.dealerBundlePurpose(deckEpoch),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerKey.keysetBytes,
            plaintext = paddedDealer
        ).getOrElse { return Result.failure(it) }.ciphertext

        val cmd = DastehJoorCommand.CommitInitialDeal(
            dealerPlayerId = dealerPlayerId,
            roundIndex = roundIndex,
            deckEpoch = deckEpoch,
            redealAttempt = redealAttempt,
            seatOrder = seatOrder,
            activeCategoryIds = categories.map { it.id },
            slotCommitments = commitments,
            fullDeckCommitmentHash = fullDeckHash,
            dealerSealedDeckEnvelope = dealerEnv,
            sealedInitialHandsByPlayer = sealedHands,
            initialHandSlotRefsByPlayer = initialSlotRefs,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            DastehJoorGeneratedSealedDeal(
                command = cmd,
                dealerBundle = bundle,
                entriesBySlotRef = entries.associateBy { it.slotRef }
            )
        )
    }

    /**
     * مهروموم‌کردن یک کارت خروجی از بازیکن A مستقیم برای کلید HPKE همسایه B با پدینگ ثابت `128B`.
     */
    fun sealCardTransfer(
        roomId: RoomId,
        matchId: String,
        roundIndex: Int,
        passSeq: Int,
        recipientPlayerId: PlayerId,
        entry: SecretCardSlotEntry,
        recipientHpkeKey: HpkePublicKey,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<ByteArray> {
        val context = deckContext(roomId, matchId, roundIndex)
        val raw = CardDeckBinaryCodec.encodeHandPayload(SealedCardHandPayload(listOf(entry)))
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_TRANSFER_VERSION,
            payload = raw,
            blockSize = DastehJoorConstants.FIXED_SINGLE_CARD_BLOCK_BYTES
        )
        return sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = DastehJoorConstants.GAME_ID,
            purpose = context.transferPurpose(passSeq),
            recipientPeerId = PeerId(recipientPlayerId.value),
            recipientPublicKeysetBytes = recipientHpkeKey.keysetBytes,
            plaintext = padded
        ).map { it.ciphertext }
    }

    fun openLocalInitialHand(
        roomId: RoomId,
        matchState: DastehJoorState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<List<SecretCardSlotEntry>> {
        val ct = matchState.sealedInitialHandsByPlayer[localPlayerId]
            ?: return Result.failure(IllegalStateException("No sealed initial hand for ${localPlayerId.value}"))
        val context = deckContext(roomId, matchState.matchId, matchState.roundIndex)
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = DastehJoorConstants.GAME_ID,
                recipientPeerId = PeerId(localPlayerId.value),
                purpose = context.initialHandPurpose(matchState.deckEpoch),
                ciphertext = ct
            ),
            recipientKeyPair = localHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_INITIAL_HAND_VERSION)
            CardDeckBinaryCodec.decodeHandPayload(raw).entries
        }
    }

    fun openCardTransfer(
        roomId: RoomId,
        matchId: String,
        roundIndex: Int,
        passSeq: Int,
        recipientPlayerId: PlayerId,
        ciphertext: ByteArray,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<SecretCardSlotEntry> {
        val context = deckContext(roomId, matchId, roundIndex)
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = DastehJoorConstants.GAME_ID,
                recipientPeerId = PeerId(recipientPlayerId.value),
                purpose = context.transferPurpose(passSeq),
                ciphertext = ciphertext
            ),
            recipientKeyPair = localHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_TRANSFER_VERSION)
            val entries = CardDeckBinaryCodec.decodeHandPayload(raw).entries
            require(entries.size == 1) { "Expected exactly 1 card in transfer payload, got ${entries.size}" }
            entries.first()
        }
    }

    fun openDealerDeckBundle(
        roomId: RoomId,
        matchState: DastehJoorState,
        dealerPlayerId: PlayerId,
        dealerHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<DealerSecretDeckBundle> {
        val ct = matchState.dealerSealedDeckEnvelope
        if (ct.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty dealer deck envelope"))
        }
        val context = deckContext(roomId, matchState.matchId, matchState.roundIndex)
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = DastehJoorConstants.GAME_ID,
                recipientPeerId = PeerId(dealerPlayerId.value),
                purpose = context.dealerBundlePurpose(matchState.deckEpoch),
                ciphertext = ct
            ),
            recipientKeyPair = dealerHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_DEALER_BUNDLE_VERSION)
            CardDeckBinaryCodec.decodeDealerDeckBundle(raw)
        }
    }
}
