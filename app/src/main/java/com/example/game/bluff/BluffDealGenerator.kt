package com.example.game.bluff

import com.example.game.carddeck.CardDeckBinaryCodec
import com.example.game.carddeck.CardDeckCommitment
import com.example.game.carddeck.CardDeckContext
import com.example.game.carddeck.DealerSecretDeckBundle
import com.example.game.carddeck.DeckSlotRef
import com.example.game.carddeck.SealedCardHandPayload
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.game.carddeck.DeckShuffleUtil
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

data class BluffGeneratedSealedDeal(
    val command: BluffCommand.CommitSealedDeal,
    val dealerBundle: DealerSecretDeckBundle,
    val entriesBySlotRef: Map<DeckSlotRef, SecretCardSlotEntry>
)

/**
 * CSPRNG trusted-dealer HPKE sealer for Bluff (`bluff`).
 * Uses fixed-length block padding prior to HPKE sealing (eliminating ciphertext-length side channels)
 * and domain-separated SHA-256 commitments via [CardDeckCommitment] and [HiddenStateCommitHelper].
 */
object BluffDealGenerator {

    private const val PADDED_HAND_VERSION: Int = 1
    private const val PADDED_DEALER_VERSION: Int = 1
    const val FIXED_HAND_BLOCK_BYTES: Int = 2_048
    const val FIXED_DEALER_BLOCK_BYTES: Int = 4_096

    fun deckContext(roomId: RoomId, matchId: String, roundIndex: Int): CardDeckContext =
        CardDeckContext(
            roomId = roomId,
            gameId = BluffConstants.GAME_ID,
            matchId = matchId,
            roundIndex = roundIndex
        )

    fun generateAndSealDeal(
        roomId: RoomId,
        matchId: String,
        roundIndex: Int = 1,
        variant: BluffVariant,
        seatOrder: List<PlayerId>,
        dealerPlayerId: PlayerId,
        verifiedHpkeKeys: Map<PlayerId, HpkePublicKey>,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<BluffGeneratedSealedDeal> {
        if (seatOrder.size !in BluffConstants.MIN_PLAYERS..BluffConstants.MAX_PLAYERS) {
            return Result.failure(IllegalArgumentException("Invalid Bluff player count: ${seatOrder.size}"))
        }
        val dealerKey = verifiedHpkeKeys[dealerPlayerId]
            ?: return Result.failure(IllegalStateException("Missing verified HPKE key for dealer ${dealerPlayerId.value}"))

        val context = deckContext(roomId, matchId, roundIndex)
        val rawCodes = BluffRulesEngine.buildDeck(variant).map { it.toCode() }
        val shuffled = DeckShuffleUtil.shuffle(rawCodes, random)

        val entries = ArrayList<SecretCardSlotEntry>(shuffled.size)
        val slotCommitments = ArrayList<ByteArray>(shuffled.size)
        shuffled.forEachIndexed { slotIdx, code ->
            val salt = HiddenStateCommitHelper.generateSalt(random)
            val entry = SecretCardSlotEntry(deckEpoch = 1, slotIndex = slotIdx, cardCode = code, salt = salt)
            entries += entry
            slotCommitments += CardDeckCommitment.computeSlotCommitment(context, entry)
        }

        val deckSalt = HiddenStateCommitHelper.generateSalt(random)
        val fullDeckHash = CardDeckCommitment.computeFullDeckCommitment(
            context = context,
            deckEpoch = 1,
            slotCommitments = slotCommitments,
            deckSalt = deckSalt
        )

        val entriesByPlayer = seatOrder.associateWith { mutableListOf<SecretCardSlotEntry>() }
        entries.forEachIndexed { idx, entry ->
            entriesByPlayer.getValue(seatOrder[idx % seatOrder.size]).add(entry)
        }

        val handPurpose = context.initialHandPurpose(1)
        val sealedHands = LinkedHashMap<PlayerId, ByteArray>(seatOrder.size)
        val initialSlotRefs = LinkedHashMap<PlayerId, List<DeckSlotRef>>(seatOrder.size)

        for (pid in seatOrder.sortedBy { it.value }) {
            val recipientKey = verifiedHpkeKeys[pid]
                ?: return Result.failure(IllegalStateException("Missing verified HPKE key for player ${pid.value}"))
            val playerEntries = entriesByPlayer.getValue(pid)
            val rawHandBytes = CardDeckBinaryCodec.encodeHandPayload(SealedCardHandPayload(playerEntries))
            val paddedHand = HiddenStateCommitHelper.padToFixedBlock(
                version = PADDED_HAND_VERSION,
                payload = rawHandBytes,
                blockSize = FIXED_HAND_BLOCK_BYTES
            )
            val sealed = sealerHook.sealForPlayer(
                roomId = roomId,
                gameId = BluffConstants.GAME_ID,
                purpose = handPurpose,
                recipientPeerId = PeerId(pid.value),
                recipientPublicKeysetBytes = recipientKey.keysetBytes,
                plaintext = paddedHand
            ).getOrElse { return Result.failure(it) }
            sealedHands[pid] = sealed.ciphertext
            initialSlotRefs[pid] = playerEntries.map { it.slotRef }
        }

        val bundle = DealerSecretDeckBundle(deckEpoch = 1, entries = entries, deckSalt = deckSalt)
        val paddedDealer = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_DEALER_VERSION,
            payload = CardDeckBinaryCodec.encodeDealerDeckBundle(bundle),
            blockSize = FIXED_DEALER_BLOCK_BYTES
        )
        val dealerSealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = BluffConstants.GAME_ID,
            purpose = context.dealerBundlePurpose(1),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerKey.keysetBytes,
            plaintext = paddedDealer
        ).getOrElse { return Result.failure(it) }.ciphertext

        val cmd = BluffCommand.CommitSealedDeal(
            dealerPlayerId = dealerPlayerId,
            seatOrder = seatOrder,
            slotCommitments = slotCommitments,
            fullDeckCommitmentHash = fullDeckHash,
            dealerSealedDeckEnvelope = dealerSealed,
            sealedInitialHandsByPlayer = sealedHands,
            initialHandSlotRefsByPlayer = initialSlotRefs,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            BluffGeneratedSealedDeal(
                command = cmd,
                dealerBundle = bundle,
                entriesBySlotRef = entries.associateBy { it.slotRef }
            )
        )
    }

    fun openLocalInitialHand(
        roomId: RoomId,
        matchState: BluffMatchState,
        localPlayerId: PlayerId,
        localHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<List<SecretCardSlotEntry>> {
        val ct = matchState.sealedInitialHandsByPlayer[localPlayerId]
            ?: return Result.failure(IllegalStateException("No sealed initial hand for ${localPlayerId.value}"))
        val context = deckContext(roomId, matchState.matchId, matchState.dealRoundIndex)
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = BluffConstants.GAME_ID,
                recipientPeerId = PeerId(localPlayerId.value),
                purpose = context.initialHandPurpose(1),
                ciphertext = ct
            ),
            recipientKeyPair = localHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_HAND_VERSION)
            CardDeckBinaryCodec.decodeHandPayload(raw).entries
        }
    }

    fun computeBatchCommitment(
        roomId: RoomId,
        matchId: String,
        roundNumber: Int,
        actorPlayerId: PlayerId,
        slotRefs: List<DeckSlotRef>,
        slotCommitments: List<ByteArray>,
        batchSalt: ByteArray = HiddenStateCommitHelper.generateSalt()
    ): ByteArray {
        val w = com.example.game.core.GameBinaryWriter()
        w.writeInt(slotRefs.size)
        for (ref in slotRefs) {
            w.writeInt(ref.deckEpoch)
            w.writeInt(ref.slotIndex)
            val c = slotCommitments.getOrNull(ref.slotIndex)
                ?: throw IllegalArgumentException("Missing commitment for slot ${ref.slotIndex}")
            w.writeBytes(c)
        }
        return HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = BluffConstants.GAME_ID,
            matchId = matchId,
            roundNumber = roundNumber,
            playerId = actorPlayerId,
            payload = w.toByteArray(),
            salt = batchSalt
        )
    }
}
