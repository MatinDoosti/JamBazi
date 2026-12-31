package com.example.game.kahroba

import com.example.game.carddeck.DeckShuffleUtil
import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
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

data class KahrobaGeneratedDeckDeal(
    val command: KahrobaCommand.CommitInitialSealedDecks,
    val tier1Order: List<Int>,
    val tier2Order: List<Int>,
    val tier3Order: List<Int>,
    val salt: ByteArray
)

/**
 * CSPRNG 3-tier deck shuffler and fixed-length padded HPKE dealer for Kahroba (`kahroba`).
 * - Public Raft state receives only the 4 face-up market cards per tier, remaining deck counts,
 *   and a salted SHA-256 commitment over the full 3-tier draw order.
 * - Unseen deck order is sealed strictly to the dealer's HPKE public key (1024-byte padded block).
 * - Blind deck reserves are sealed strictly to the reserving player's HPKE public key (128-byte padded block).
 */
object KahrobaDeckDealer {

    private const val PADDED_DECK_VERSION: Int = 1
    private const val PADDED_CARD_VERSION: Int = 1
    const val FIXED_DECK_BLOCK_BYTES: Int = 1_024
    const val FIXED_CARD_BLOCK_BYTES: Int = 128

    fun dealerDeckPurpose(matchId: String): String = "kahroba-deck:$matchId"
    fun blindReservePurpose(matchId: String, tier: Int, seq: Long): String = "kahroba-reserve:$matchId:t$tier:s$seq"

    fun encodeCanonicalTierDecks(
        tier1Order: List<Int>,
        tier2Order: List<Int>,
        tier3Order: List<Int>
    ): ByteArray {
        val w = GameBinaryWriter()
        for (order in listOf(tier1Order, tier2Order, tier3Order)) {
            w.writeInt(order.size)
            for (id in order) w.writeInt(id)
        }
        return w.toByteArray()
    }

    fun generateAndSealInitialDecks(
        roomId: RoomId,
        matchId: String,
        variant: KahrobaVariant,
        playerCount: Int,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<KahrobaGeneratedDeckDeal> {
        val t1Full = DeckShuffleUtil.shuffle(KahrobaDeckCatalog.tier1Cards.map { it.id }, random)
        val t2Full = DeckShuffleUtil.shuffle(KahrobaDeckCatalog.tier2Cards.map { it.id }, random)
        val t3Full = DeckShuffleUtil.shuffle(KahrobaDeckCatalog.tier3Cards.map { it.id }, random)

        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = KahrobaConstants.GAME_ID,
            matchId = matchId,
            roundNumber = 1,
            playerId = dealerPlayerId,
            payload = encodeCanonicalTierDecks(t1Full, t2Full, t3Full),
            salt = salt
        )

        val bundleWriter = GameBinaryWriter().apply {
            writeBytes(encodeCanonicalTierDecks(t1Full, t2Full, t3Full))
            writeBytes(salt)
        }
        val paddedBundle = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_DECK_VERSION,
            payload = bundleWriter.toByteArray(),
            blockSize = FIXED_DECK_BLOCK_BYTES
        )
        val dealerSealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = KahrobaConstants.GAME_ID,
            purpose = dealerDeckPurpose(matchId),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerHpkeKey.keysetBytes,
            plaintext = paddedBundle
        ).getOrElse { return Result.failure(it) }.ciphertext

        val nobleIds = if (variant.usesCities) emptyList() else {
            DeckShuffleUtil.shuffle(KahrobaDeckCatalog.allNobles.map { it.id }, random).take(playerCount + 1)
        }
        val cityIds = if (!variant.usesCities) emptyList() else {
            DeckShuffleUtil.shuffle(KahrobaDeckCatalog.allCities.map { it.id }, random).take(3)
        }

        val cmd = KahrobaCommand.CommitInitialSealedDecks(
            dealerPlayerId = dealerPlayerId,
            tier1MarketIds = t1Full.take(4),
            tier2MarketIds = t2Full.take(4),
            tier3MarketIds = t3Full.take(4),
            tier1DeckCount = (t1Full.size - 4).coerceAtLeast(0),
            tier2DeckCount = (t2Full.size - 4).coerceAtLeast(0),
            tier3DeckCount = (t3Full.size - 4).coerceAtLeast(0),
            nobleIds = nobleIds,
            cityIds = cityIds,
            deckCommitmentHash = commitHash,
            dealerSealedDeckEnvelope = dealerSealed,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            KahrobaGeneratedDeckDeal(cmd, t1Full, t2Full, t3Full, salt)
        )
    }

    fun sealBlindReserveCard(
        roomId: RoomId,
        matchId: String,
        tier: Int,
        seq: Long,
        cardId: Int,
        recipientPlayerId: PlayerId,
        recipientHpkeKey: HpkePublicKey,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<ByteArray> {
        val raw = GameBinaryWriter().apply { writeInt(cardId) }.toByteArray()
        val padded = HiddenStateCommitHelper.padToFixedBlock(PADDED_CARD_VERSION, raw, FIXED_CARD_BLOCK_BYTES)
        return sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = KahrobaConstants.GAME_ID,
            purpose = blindReservePurpose(matchId, tier, seq),
            recipientPeerId = PeerId(recipientPlayerId.value),
            recipientPublicKeysetBytes = recipientHpkeKey.keysetBytes,
            plaintext = padded
        ).map { it.ciphertext }
    }

    fun openBlindReserveCard(
        roomId: RoomId,
        matchId: String,
        tier: Int,
        seq: Long,
        recipientPlayerId: PlayerId,
        ciphertext: ByteArray,
        recipientKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<Int> {
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = KahrobaConstants.GAME_ID,
                recipientPeerId = PeerId(recipientPlayerId.value),
                purpose = blindReservePurpose(matchId, tier, seq),
                ciphertext = ciphertext
            ),
            recipientKeyPair = recipientKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_CARD_VERSION)
            GameBinaryReader(raw).readInt()
        }
    }
}
