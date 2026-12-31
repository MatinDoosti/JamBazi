package com.example.game.golyapooch

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.raft.model.PayloadEnvelopeCodecException

/**
 * فرمان‌های قطعی ماشین وضعیت و شبکه محلی بازی «گل یا پوچ».
 */
sealed interface GolYaPoochCommand {
    val nowLogicalMs: Long

    data class HideGol(
        val handIndex: Int,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand

    data class GuessGol(
        val handIndex: Int,
        val useTakZarb: Boolean = false,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand

    data class EliminatePooch(
        val handIndex: Int,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand

    data class NextRound(
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand

    data class SelectVariant(
        val variant: GolYaPoochVariant,
        val teamSize: Int = GolYaPoochConstants.DEFAULT_TEAM_SIZE,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand

    data class CommitHideGol(
        val commitmentHash: ByteArray,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is CommitHideGol) return false
            return commitmentHash.contentEquals(other.commitmentHash) && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int = 31 * commitmentHash.contentHashCode() + nowLogicalMs.hashCode()
    }

    data class RevealGol(
        val handIndex: Int,
        val isShahGol: Boolean = false,
        val salt: ByteArray,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is RevealGol) return false
            return handIndex == other.handIndex && isShahGol == other.isShahGol && salt.contentEquals(other.salt) && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int {
            var r = handIndex
            r = 31 * r + isShahGol.hashCode()
            r = 31 * r + salt.contentHashCode()
            r = 31 * r + nowLogicalMs.hashCode()
            return r
        }
    }

    data class RespondPoochCheck(
        val handIndex: Int,
        val containsGol: Boolean,
        val isShahGol: Boolean = false,
        val saltIfGol: ByteArray? = null,
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is RespondPoochCheck) return false
            val saltEq = if (saltIfGol == null && other.saltIfGol == null) true
            else if (saltIfGol != null && other.saltIfGol != null) saltIfGol.contentEquals(other.saltIfGol)
            else false
            return handIndex == other.handIndex && containsGol == other.containsGol && isShahGol == other.isShahGol && saltEq && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int = 31 * handIndex + containsGol.hashCode() + (saltIfGol?.contentHashCode() ?: 0)
    }

    data class ForfeitUnrevealedGol(
        override val nowLogicalMs: Long = 0L
    ) : GolYaPoochCommand
}

/**
 * کدگذار باینری فشرده Big-Endian با هدر جادویی `JBGP` برای همگام‌سازی بازی «گل یا پوچ» روی شبکه محلی.
 *
 * قالب: `[4B MAGIC='JBGP'][4B schemaVersion=1][1B tag][payload...]`
 */
object GolYaPoochWireCodec : GameCommandCodec<GolYaPoochCommand> {

    override val gameId: String = GolYaPoochConstants.GAME_ID
    const val MAGIC: Int = 0x4A424750 // "JBGP"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 17
    const val MAX_PAYLOAD_BYTES: Int = 256

    private const val TAG_HIDE_GOL: Byte = 1
    private const val TAG_GUESS_GOL: Byte = 2
    private const val TAG_ELIMINATE_POOCH: Byte = 3
    private const val TAG_NEXT_ROUND: Byte = 4
    private const val TAG_SELECT_VARIANT: Byte = 5
    private const val TAG_COMMIT_HIDE_GOL: Byte = 6
    private const val TAG_REVEAL_GOL: Byte = 7
    private const val TAG_RESPOND_POOCH_CHECK: Byte = 8
    private const val TAG_FORFEIT_UNREVEALED: Byte = 9

    override fun encodePayload(command: GolYaPoochCommand): ByteArray {
        val writer = GameBinaryWriter()
        writer.writeInt(MAGIC)
        writer.writeInt(schemaVersion)

        when (command) {
            is GolYaPoochCommand.HideGol -> {
                if (command.handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: ${command.handIndex}")
                }
                writer.writeByte(TAG_HIDE_GOL)
                writer.writeByte(command.handIndex.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.GuessGol -> {
                if (command.handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: ${command.handIndex}")
                }
                writer.writeByte(TAG_GUESS_GOL)
                writer.writeByte(command.handIndex.toByte())
                writer.writeByte(if (command.useTakZarb) 1 else 0)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.EliminatePooch -> {
                if (command.handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: ${command.handIndex}")
                }
                writer.writeByte(TAG_ELIMINATE_POOCH)
                writer.writeByte(command.handIndex.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.NextRound -> {
                writer.writeByte(TAG_NEXT_ROUND)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.SelectVariant -> {
                writer.writeByte(TAG_SELECT_VARIANT)
                writer.writeByte(command.variant.ordinal.toByte())
                writer.writeByte(command.teamSize.coerceIn(2, 3).toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.CommitHideGol -> {
                if (command.commitmentHash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch commitmentHash size: ${command.commitmentHash.size}")
                }
                writer.writeByte(TAG_COMMIT_HIDE_GOL)
                writer.writeBytes(command.commitmentHash)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.RevealGol -> {
                if (command.handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: ${command.handIndex}")
                }
                if (command.salt.size !in com.example.game.core.HiddenStateCommitHelper.MIN_SALT_BYTES..com.example.game.core.HiddenStateCommitHelper.MAX_SALT_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch salt size: ${command.salt.size}")
                }
                writer.writeByte(TAG_REVEAL_GOL)
                writer.writeByte(command.handIndex.toByte())
                writer.writeByte(if (command.isShahGol) 1 else 0)
                writer.writeBytes(command.salt)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.RespondPoochCheck -> {
                if (command.handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: ${command.handIndex}")
                }
                writer.writeByte(TAG_RESPOND_POOCH_CHECK)
                writer.writeByte(command.handIndex.toByte())
                writer.writeByte(if (command.containsGol) 1 else 0)
                writer.writeByte(if (command.isShahGol) 1 else 0)
                val saltBytes = command.saltIfGol
                if (saltBytes != null) {
                    writer.writeByte(1)
                    writer.writeBytes(saltBytes)
                } else {
                    writer.writeByte(0)
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is GolYaPoochCommand.ForfeitUnrevealedGol -> {
                writer.writeByte(TAG_FORFEIT_UNREVEALED)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        return writer.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): GolYaPoochCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid GolYaPooch payload length: ${bytes.size}")
        }
        val reader = GameBinaryReader(bytes)
        val magic = reader.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid GolYaPooch magic header: 0x${magic.toString(16)}")
        }
        val ver = reader.readInt()
        if (ver != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported GolYaPooch wire schemaVersion: $ver")
        }
        val tag = reader.readByte()
        return when (tag) {
            TAG_HIDE_GOL -> {
                val handIndex = reader.readByte().toInt() and 0xFF
                if (handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: $handIndex")
                }
                GolYaPoochCommand.HideGol(handIndex = handIndex, nowLogicalMs = reader.readLong())
            }
            TAG_GUESS_GOL -> {
                val handIndex = reader.readByte().toInt() and 0xFF
                if (handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: $handIndex")
                }
                val useTak = (reader.readByte().toInt() and 0xFF) != 0
                GolYaPoochCommand.GuessGol(
                    handIndex = handIndex,
                    useTakZarb = useTak,
                    nowLogicalMs = reader.readLong()
                )
            }
            TAG_ELIMINATE_POOCH -> {
                val handIndex = reader.readByte().toInt() and 0xFF
                if (handIndex !in 0..15) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: $handIndex")
                }
                GolYaPoochCommand.EliminatePooch(handIndex = handIndex, nowLogicalMs = reader.readLong())
            }
            TAG_NEXT_ROUND -> GolYaPoochCommand.NextRound(nowLogicalMs = reader.readLong())
            TAG_SELECT_VARIANT -> {
                val vOrd = reader.readByte().toInt() and 0xFF
                val variant = GolYaPoochVariant.entries.getOrNull(vOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid GolYaPooch variant ordinal: $vOrd")
                val teamSize = (reader.readByte().toInt() and 0xFF).coerceIn(2, 3)
                GolYaPoochCommand.SelectVariant(
                    variant = variant,
                    teamSize = teamSize,
                    nowLogicalMs = reader.readLong()
                )
            }
            TAG_COMMIT_HIDE_GOL -> {
                val hash = reader.readBytes()
                if (hash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch commitmentHash size: ${hash.size}")
                }
                GolYaPoochCommand.CommitHideGol(hash, reader.readLong())
            }
            TAG_REVEAL_GOL -> {
                val handIdx = reader.readByte().toInt() and 0xFF
                if (handIdx !in 0..15) throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: $handIdx")
                val isShah = (reader.readByte().toInt() and 0xFF) != 0
                val salt = reader.readBytes()
                if (salt.size !in com.example.game.core.HiddenStateCommitHelper.MIN_SALT_BYTES..com.example.game.core.HiddenStateCommitHelper.MAX_SALT_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid GolYaPooch salt size: ${salt.size}")
                }
                GolYaPoochCommand.RevealGol(handIdx, isShah, salt, reader.readLong())
            }
            TAG_RESPOND_POOCH_CHECK -> {
                val handIdx = reader.readByte().toInt() and 0xFF
                if (handIdx !in 0..15) throw PayloadEnvelopeCodecException("Invalid GolYaPooch handIndex: $handIdx")
                val containsGol = (reader.readByte().toInt() and 0xFF) != 0
                val isShah = (reader.readByte().toInt() and 0xFF) != 0
                val hasSalt = (reader.readByte().toInt() and 0xFF) != 0
                val salt = if (hasSalt) reader.readBytes() else null
                GolYaPoochCommand.RespondPoochCheck(handIdx, containsGol, isShah, salt, reader.readLong())
            }
            TAG_FORFEIT_UNREVEALED -> GolYaPoochCommand.ForfeitUnrevealedGol(reader.readLong())
            else -> throw PayloadEnvelopeCodecException("Unknown GolYaPooch command tag: $tag")
        }
    }
}
