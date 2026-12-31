package com.example.game.khafashi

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

data class KhafashiGeneratedDeckDeal(
    val command: KhafashiCommand.CommitSealedRuleDeck,
    val numberOrder: List<Int>,
    val missionOrder: List<KhafashiMission>,
    val salt: ByteArray
)

/**
 * CSPRNG rule & mission deck shuffler + fixed-length padded HPKE dealer for Khafashi (`khafashi`).
 * - Public Raft state keeps `remainingNumberPool = emptyList()` and `remainingMissionPool = emptyList()`
 *   (ZERO upcoming unrevealed rules in Raft or SQLite).
 * - Commitment binds `(roomId, gameId, matchId, 1, dealerPlayerId, numberOrder, missionIds, salt)`.
 * - Full deck order + salt is sealed strictly to the dealer's HPKE key in a 1,024-byte padded block.
 */
object KhafashiDeckDealer {

    private const val PADDED_DECK_VERSION: Int = 1
    const val FIXED_DECK_BLOCK_BYTES: Int = 1_024

    fun dealerDeckPurpose(matchId: String): String = "khafashi-deck:$matchId"

    fun encodeCanonicalRuleDeck(numberOrder: List<Int>, missionIds: List<String>): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(numberOrder.size)
        for (n in numberOrder) w.writeInt(n)
        w.writeInt(missionIds.size)
        for (id in missionIds) w.writeString(id)
        return w.toByteArray()
    }

    fun generateAndSealRuleDeck(
        roomId: RoomId,
        matchId: String,
        config: KhafashiConfig,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<KhafashiGeneratedDeckDeal> {
        val numberOrder = DeckShuffleUtil.shuffle((1..KhafashiConstants.MAX_COUNT_STEP).toList(), random)
        val missionPool = KhafashiMissionCatalog.resolvePool(config.customMissions)
        val missionOrder = DeckShuffleUtil.shuffle(missionPool, random)
        val missionIds = missionOrder.map { it.id }
        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = KhafashiConstants.GAME_ID,
            matchId = matchId,
            roundNumber = 1,
            playerId = dealerPlayerId,
            payload = encodeCanonicalRuleDeck(numberOrder, missionIds),
            salt = salt
        )
        val body = GameBinaryWriter().apply {
            writeBytes(encodeCanonicalRuleDeck(numberOrder, missionIds))
            writeBytes(salt)
        }.toByteArray()
        val padded = HiddenStateCommitHelper.padToFixedBlock(PADDED_DECK_VERSION, body, FIXED_DECK_BLOCK_BYTES)
        val sealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = KhafashiConstants.GAME_ID,
            purpose = dealerDeckPurpose(matchId),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerHpkeKey.keysetBytes,
            plaintext = padded
        ).getOrElse { return Result.failure(it) }.ciphertext

        val cmd = KhafashiCommand.CommitSealedRuleDeck(
            dealerPlayerId = dealerPlayerId,
            swapNumberA = numberOrder[0],
            swapNumberB = numberOrder[1],
            totalAvailableMissions = missionOrder.size,
            commitmentHash = commitHash,
            dealerSealedEnvelope = sealed,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(KhafashiGeneratedDeckDeal(cmd, numberOrder, missionOrder, salt))
    }

    fun openSealedRuleDeck(
        roomId: RoomId,
        matchId: String,
        dealerPlayerId: PlayerId,
        ciphertext: ByteArray,
        dealerKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<Triple<List<Int>, List<String>, ByteArray>> =
        sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = KhafashiConstants.GAME_ID,
                recipientPeerId = PeerId(dealerPlayerId.value),
                purpose = dealerDeckPurpose(matchId),
                ciphertext = ciphertext
            ),
            recipientKeyPair = dealerKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_DECK_VERSION)
            val r = GameBinaryReader(raw)
            val deckBytes = r.readBytes()
            val salt = r.readBytes()
            val dr = GameBinaryReader(deckBytes)
            val nCount = dr.readInt()
            val nums = List(nCount) { dr.readInt() }
            val mCount = dr.readInt()
            val missions = List(mCount) { dr.readString() }
            Triple(nums, missions, salt)
        }
}
