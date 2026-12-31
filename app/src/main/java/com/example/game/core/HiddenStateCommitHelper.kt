package com.example.game.core

import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.raft.model.PayloadEnvelopeCodecException
import com.example.security.ConstantTime
import com.example.security.CryptoSecureRandom
import com.example.security.SecurityRandom
import java.security.MessageDigest

/**
 * Shared cryptographic helper for Batch 3A hidden-information protocols:
 * - Fixed-length block padding prior to Tink HPKE sealing (eliminating ciphertext-length side channels),
 *   matching the Phase 1 Mafia & Spy padding wire format: `[4B version][4B payloadLen][payload][0x00...]`.
 * - Domain-separated SHA-256 commitments bound to `(roomId, gameId, matchId, roundNumber, playerId, salt)`
 *   with 32-byte CSPRNG salts (constant-time verification).
 *
 * Uses zero homegrown crypto primitives (standard `SHA-256` + `ConstantTime.equals` + `SecureRandom`).
 */
object HiddenStateCommitHelper {
    const val HASH_SIZE_BYTES: Int = 32
    const val DEFAULT_SALT_BYTES: Int = 32
    const val MIN_SALT_BYTES: Int = 16
    const val MAX_SALT_BYTES: Int = 64

    private val COMMIT_DOMAIN: ByteArray = "JAMBAZI-B3A-COMMIT-V1".toByteArray(Charsets.UTF_8)

    fun generateSalt(random: SecurityRandom = CryptoSecureRandom()): ByteArray =
        random.nextBytes(DEFAULT_SALT_BYTES)

    fun padToFixedBlock(version: Int, payload: ByteArray, blockSize: Int): ByteArray {
        require(blockSize >= 16) { "blockSize must be >= 16, got $blockSize" }
        val minTotal = 8 + payload.size
        val paddedTotal = if (minTotal <= blockSize) {
            blockSize
        } else {
            ((minTotal + blockSize - 1) / blockSize) * blockSize
        }
        val out = ByteArray(paddedTotal)
        out[0] = ((version ushr 24) and 0xFF).toByteArray()
        out[1] = ((version ushr 16) and 0xFF).toByte()
        out[2] = ((version ushr 8) and 0xFF).toByte()
        out[3] = (version and 0xFF).toByte()
        val len = payload.size
        out[4] = ((len ushr 24) and 0xFF).toByte()
        out[5] = ((len ushr 16) and 0xFF).toByte()
        out[6] = ((len ushr 8) and 0xFF).toByte()
        out[7] = (len and 0xFF).toByte()
        System.arraycopy(payload, 0, out, 8, len)
        return out
    }

    fun unpadFromFixedBlock(bytes: ByteArray, expectedVersion: Int): ByteArray {
        if (bytes.size < 8) {
            throw PayloadEnvelopeCodecException("Truncated padded hidden-state payload (${bytes.size} bytes)")
        }
        val version = ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)
        if (version != expectedVersion) {
            throw PayloadEnvelopeCodecException(
                "Unexpected padded hidden-state version: $version (expected $expectedVersion)"
            )
        }
        val payloadLen = ((bytes[4].toInt() and 0xFF) shl 24) or
            ((bytes[5].toInt() and 0xFF) shl 16) or
            ((bytes[6].toInt() and 0xFF) shl 8) or
            (bytes[7].toInt() and 0xFF)
        if (payloadLen < 0 || 8 + payloadLen > bytes.size) {
            throw PayloadEnvelopeCodecException("Corrupt padded payload length: $payloadLen (total=${bytes.size})")
        }
        return bytes.copyOfRange(8, 8 + payloadLen)
    }

    fun computeScopedCommitment(
        roomId: RoomId,
        gameId: String,
        matchId: String,
        roundNumber: Int,
        playerId: PlayerId,
        payload: ByteArray,
        salt: ByteArray
    ): ByteArray {
        require(gameId.isNotBlank()) { "gameId must not be blank" }
        require(matchId.isNotBlank()) { "matchId must not be blank" }
        require(roundNumber >= 1) { "roundNumber must be >= 1" }
        require(payload.isNotEmpty()) { "payload must not be empty" }
        require(salt.size in MIN_SALT_BYTES..MAX_SALT_BYTES) {
            "salt must be in $MIN_SALT_BYTES..$MAX_SALT_BYTES bytes, got ${salt.size}"
        }
        val w = GameBinaryWriter()
        w.writeBytes(COMMIT_DOMAIN)
        w.writeString(roomId.value)
        w.writeString(gameId)
        w.writeString(matchId)
        w.writeInt(roundNumber)
        w.writeString(playerId.value)
        w.writeBytes(payload)
        w.writeBytes(salt)
        return MessageDigest.getInstance("SHA-256").digest(w.toByteArray())
    }

    fun verifyScopedCommitment(
        expectedHash: ByteArray?,
        roomId: RoomId,
        gameId: String,
        matchId: String,
        roundNumber: Int,
        playerId: PlayerId,
        payload: ByteArray,
        salt: ByteArray
    ): Boolean {
        if (expectedHash == null || expectedHash.size != HASH_SIZE_BYTES) return false
        if (gameId.isBlank() || matchId.isBlank() || roundNumber < 1) return false
        if (payload.isEmpty() || salt.size !in MIN_SALT_BYTES..MAX_SALT_BYTES) return false
        val actual = computeScopedCommitment(
            roomId = roomId,
            gameId = gameId,
            matchId = matchId,
            roundNumber = roundNumber,
            playerId = playerId,
            payload = payload,
            salt = salt
        )
        return ConstantTime.equals(expectedHash, actual)
    }

    private fun Int.toByteArray(): Byte = this.toByte()
}
