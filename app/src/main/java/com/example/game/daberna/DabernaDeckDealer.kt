package com.example.game.daberna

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

data class DabernaGeneratedPoolDeal(
    val command: DabernaCommand.CommitSealedPool,
    val fullDrawOrder: List<Int>,
    val salt: ByteArray
)

/**
 * CSPRNG tile bag shuffler & fixed-length padded HPKE dealer for Daberna (`daberna`).
 * - Public Raft state keeps `drawPool = emptyList()` (ZERO undrawn tiles in Raft or SQLite).
 * - Full draw order commitment is domain-separated SHA-256 bound to `(roomId, gameId, matchId, 1, dealerPlayerId, salt)`.
 * - Full draw order + salt is sealed strictly to the dealer's HPKE key in a 1,024-byte padded block.
 */
object DabernaDeckDealer {

    private const val PADDED_POOL_VERSION: Int = 1
    const val FIXED_POOL_BLOCK_BYTES: Int = 1_024

    fun dealerPoolPurpose(matchId: String): String = "daberna-pool:$matchId"

    fun encodeCanonicalDrawOrder(order: List<Int>): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(order.size)
        for (n in order) w.writeInt(n)
        return w.toByteArray()
    }

    fun generateAndSealPool(
        roomId: RoomId,
        matchId: String,
        variant: DabernaVariant,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<DabernaGeneratedPoolDeal> {
        val fullOrder = DeckShuffleUtil.shuffle((1..variant.maxNumber).toList(), random)
        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = DabernaConstants.GAME_ID,
            matchId = matchId,
            roundNumber = 1,
            playerId = dealerPlayerId,
            payload = encodeCanonicalDrawOrder(fullOrder),
            salt = salt
        )
        val body = GameBinaryWriter().apply {
            writeBytes(encodeCanonicalDrawOrder(fullOrder))
            writeBytes(salt)
        }.toByteArray()
        val padded = HiddenStateCommitHelper.padToFixedBlock(PADDED_POOL_VERSION, body, FIXED_POOL_BLOCK_BYTES)
        val sealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = DabernaConstants.GAME_ID,
            purpose = dealerPoolPurpose(matchId),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerHpkeKey.keysetBytes,
            plaintext = padded
        ).getOrElse { return Result.failure(it) }.ciphertext

        val cmd = DabernaCommand.CommitSealedPool(
            dealerPlayerId = dealerPlayerId,
            totalTiles = fullOrder.size,
            poolCommitmentHash = commitHash,
            dealerSealedPoolEnvelope = sealed,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(DabernaGeneratedPoolDeal(cmd, fullOrder, salt))
    }

    fun openSealedPool(
        roomId: RoomId,
        matchId: String,
        dealerPlayerId: PlayerId,
        ciphertext: ByteArray,
        dealerKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<Pair<List<Int>, ByteArray>> =
        sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = DabernaConstants.GAME_ID,
                recipientPeerId = PeerId(dealerPlayerId.value),
                purpose = dealerPoolPurpose(matchId),
                ciphertext = ciphertext
            ),
            recipientKeyPair = dealerKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_POOL_VERSION)
            val r = GameBinaryReader(raw)
            val orderBytes = r.readBytes()
            val salt = r.readBytes()
            val orderReader = GameBinaryReader(orderBytes)
            val count = orderReader.readInt()
            val order = List(count) { orderReader.readInt() }
            order to salt
        }
}
