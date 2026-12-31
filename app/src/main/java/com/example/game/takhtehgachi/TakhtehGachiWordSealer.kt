package com.example.game.takhtehgachi

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.core.HiddenStateSealerHook
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.SealedPrivateGamePayload
import com.example.game.esmfamil.PersianWordNormalizer
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.security.CryptoSecureRandom
import com.example.security.HpkePublicKey
import com.example.security.PeerId
import com.example.security.PrivatePayloadSealer
import com.example.security.SecurityRandom

data class TakhtehGachiSealedChoiceBundle(
    val choices: List<TakhtehGachiWord>,
    val salts: List<ByteArray>,
    val summaries: List<TakhtehGachiWordChoiceSummary>,
    val sealedChoicesCiphertext: ByteArray
)

data class TakhtehGachiSealedActiveWordPackage(
    val word: TakhtehGachiWord,
    val salt: ByteArray,
    val sealedWordCiphertext: ByteArray,
    val wordCommitmentHash: ByteArray,
    val normalizedLength: Int,
    val spaceIndices: List<Int>,
    val wordCount: Int
)

/**
 * مهروموم‌ساز HPKE ویژه «تخته گچی» (نوزدهمین بازی اطلاعات مخفی جم‌بازی) بر پایه الگوی `PantomimeWordSealer`.
 *
 * تضمین‌های امنیتی:
 * - بلوک ثابت `256` بایتی (`HiddenStateCommitHelper.padToFixedBlock`) تا طول متن‌رمز هرگز طول کلمه فارسی را فاش نکند.
 * - مهروموم جداگانه ۳ گزینه پیشنهادی و واژه فعال صرفاً برای کلید X25519 نقاش نوبت.
 * - تعهد SHA-256 مقید به `(roomId, gameId, matchId, turnNumber, drawerPlayerId, salt)`.
 */
object TakhtehGachiWordSealer {

    private const val PADDED_VERSION: Int = 1
    const val FIXED_WORD_BLOCK_BYTES: Int = 256
    const val FIXED_CHOICES_BLOCK_BYTES: Int = 512

    fun choicesPurpose(matchId: String, turnNumber: Int): String =
        "choices:$matchId:t$turnNumber"

    fun wordPurpose(matchId: String, turnNumber: Int, swapIndex: Int): String =
        "word:$matchId:t$turnNumber:sw$swapIndex"

    fun computeMaskMetadata(textFa: String): Triple<Int, List<Int>, Int> {
        val norm = PersianWordNormalizer.normalize(textFa)
        val spaces = ArrayList<Int>()
        for (i in norm.indices) {
            if (norm[i] == ' ') spaces += i
        }
        val words = norm.split(' ').count { it.isNotBlank() }.coerceAtLeast(1)
        return Triple(norm.length, spaces, words)
    }

    fun encodeCanonicalWordPayload(
        wordId: String,
        textFa: String,
        category: TakhtehGachiCategory,
        difficulty: TakhtehGachiDifficulty
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(wordId)
        w.writeString(textFa)
        w.writeString(category.wireCode)
        w.writeString(difficulty.wireCode)
        return w.toByteArray()
    }

    private fun encodeSingleWordBody(word: TakhtehGachiWord, salt: ByteArray): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(word.id)
        w.writeString(word.textFa)
        w.writeString(word.category.wireCode)
        w.writeString(word.difficulty.wireCode)
        w.writeInt(word.synonymsFa.size)
        word.synonymsFa.forEach { w.writeString(it) }
        w.writeBytes(salt)
        return w.toByteArray()
    }

    private fun encodeChoicesBody(choices: List<TakhtehGachiWord>, salts: List<ByteArray>): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(choices.size)
        for (i in choices.indices) {
            val word = choices[i]
            w.writeString(word.id)
            w.writeString(word.textFa)
            w.writeString(word.category.wireCode)
            w.writeString(word.difficulty.wireCode)
            w.writeInt(word.synonymsFa.size)
            word.synonymsFa.forEach { w.writeString(it) }
            w.writeBytes(salts[i])
        }
        return w.toByteArray()
    }

    fun commitWordHash(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        drawerPlayerId: PlayerId,
        word: TakhtehGachiWord,
        salt: ByteArray
    ): ByteArray = HiddenStateCommitHelper.computeScopedCommitment(
        roomId = roomId,
        gameId = TakhtehGachiConstants.GAME_ID,
        matchId = matchId,
        roundNumber = turnNumber,
        playerId = drawerPlayerId,
        payload = encodeCanonicalWordPayload(word.id, word.textFa, word.category, word.difficulty),
        salt = salt
    )

    fun sealThreeChoicesForDrawer(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        drawerPlayerId: PlayerId,
        drawerHpkeKey: HpkePublicKey,
        choices: List<TakhtehGachiWord>,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<TakhtehGachiSealedChoiceBundle> {
        if (choices.size != TakhtehGachiConstants.WORD_CHOICE_COUNT) {
            return Result.failure(IllegalArgumentException("Exactly 3 word choices required"))
        }
        val salts = List(choices.size) { HiddenStateCommitHelper.generateSalt(random) }
        val summaries = choices.mapIndexed { idx, word ->
            TakhtehGachiWordChoiceSummary(
                choiceIndex = idx,
                difficulty = word.difficulty,
                category = word.category,
                commitmentHash = commitWordHash(roomId, matchId, turnNumber, drawerPlayerId, word, salts[idx])
            )
        }
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_VERSION,
            payload = encodeChoicesBody(choices, salts),
            blockSize = FIXED_CHOICES_BLOCK_BYTES
        )
        return sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = TakhtehGachiConstants.GAME_ID,
            purpose = choicesPurpose(matchId, turnNumber),
            recipientPeerId = PeerId(drawerPlayerId.value),
            recipientPublicKeysetBytes = drawerHpkeKey.keysetBytes,
            plaintext = padded
        ).map { sealed ->
            TakhtehGachiSealedChoiceBundle(
                choices = choices,
                salts = salts,
                summaries = summaries,
                sealedChoicesCiphertext = sealed.ciphertext
            )
        }
    }

    fun openChoicesForDrawer(
        roomId: RoomId,
        state: TakhtehGachiState,
        drawerPlayerId: PlayerId,
        drawerHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<List<Pair<TakhtehGachiWord, ByteArray>>> {
        if (state.sealedChoicesForDrawer.isEmpty()) {
            return Result.failure(IllegalStateException("No sealed choices available"))
        }
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = TakhtehGachiConstants.GAME_ID,
                recipientPeerId = PeerId(drawerPlayerId.value),
                purpose = choicesPurpose(state.matchId, state.turnNumber),
                ciphertext = state.sealedChoicesForDrawer
            ),
            recipientKeyPair = drawerHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_VERSION)
            val r = GameBinaryReader(raw)
            val count = r.readInt()
            require(count == TakhtehGachiConstants.WORD_CHOICE_COUNT) { "Unexpected choice count: $count" }
            List(count) {
                val id = r.readString()
                val text = r.readString()
                val cat = TakhtehGachiCategory.fromWireCode(r.readString())
                    ?: throw IllegalArgumentException("Unknown category")
                val diff = TakhtehGachiDifficulty.fromWireCode(r.readString())
                    ?: throw IllegalArgumentException("Unknown difficulty")
                val synCount = r.readInt().coerceIn(0, 8)
                val syns = List(synCount) { r.readString() }
                val salt = r.readBytes()
                TakhtehGachiWord(id, text, cat, diff, syns, cat.titleFa) to salt
            }
        }
    }

    fun sealActiveWordForDrawer(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        swapIndex: Int,
        drawerPlayerId: PlayerId,
        drawerHpkeKey: HpkePublicKey,
        word: TakhtehGachiWord,
        saltOverride: ByteArray? = null,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<TakhtehGachiSealedActiveWordPackage> {
        val salt = saltOverride ?: HiddenStateCommitHelper.generateSalt(random)
        val commitment = commitWordHash(roomId, matchId, turnNumber, drawerPlayerId, word, salt)
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_VERSION,
            payload = encodeSingleWordBody(word, salt),
            blockSize = FIXED_WORD_BLOCK_BYTES
        )
        val (len, spaces, words) = computeMaskMetadata(word.textFa)
        return sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = TakhtehGachiConstants.GAME_ID,
            purpose = wordPurpose(matchId, turnNumber, swapIndex),
            recipientPeerId = PeerId(drawerPlayerId.value),
            recipientPublicKeysetBytes = drawerHpkeKey.keysetBytes,
            plaintext = padded
        ).map { sealed ->
            TakhtehGachiSealedActiveWordPackage(
                word = word,
                salt = salt,
                sealedWordCiphertext = sealed.ciphertext,
                wordCommitmentHash = commitment,
                normalizedLength = len,
                spaceIndices = spaces,
                wordCount = words
            )
        }
    }

    fun openActiveWordForDrawer(
        roomId: RoomId,
        state: TakhtehGachiState,
        drawerPlayerId: PlayerId,
        drawerHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<Pair<TakhtehGachiWord, ByteArray>> {
        if (state.sealedActiveWordForDrawer.isEmpty()) {
            return Result.failure(IllegalStateException("No sealed active word available"))
        }
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = TakhtehGachiConstants.GAME_ID,
                recipientPeerId = PeerId(drawerPlayerId.value),
                purpose = wordPurpose(state.matchId, state.turnNumber, state.swapCount),
                ciphertext = state.sealedActiveWordForDrawer
            ),
            recipientKeyPair = drawerHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_VERSION)
            val r = GameBinaryReader(raw)
            val id = r.readString()
            val text = r.readString()
            val cat = TakhtehGachiCategory.fromWireCode(r.readString())
                ?: throw IllegalArgumentException("Unknown category")
            val diff = TakhtehGachiDifficulty.fromWireCode(r.readString())
                ?: throw IllegalArgumentException("Unknown difficulty")
            val synCount = r.readInt().coerceIn(0, 8)
            val syns = List(synCount) { r.readString() }
            val salt = r.readBytes()
            TakhtehGachiWord(id, text, cat, diff, syns, cat.titleFa) to salt
        }
    }
}
