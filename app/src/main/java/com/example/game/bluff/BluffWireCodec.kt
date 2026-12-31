package com.example.game.bluff

import com.example.game.carddeck.PlayingRank
import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.raft.model.PayloadEnvelopeCodecException

/**
 * فرمان‌های قطعی ماشین وضعیت و شبکه محلی بازی «بلوف».
 */
sealed interface BluffCommand {
    data class PlayClaim(
        val cardIds: List<String>,
        val claimedRank: PlayingRank,
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class CallBluff(
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class PassTurn(
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class AcknowledgeReveal(
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class SelectVariant(
        val variant: BluffVariant,
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class CommitSealedDeal(
        val dealerPlayerId: com.example.governance.PlayerId,
        val seatOrder: List<com.example.governance.PlayerId>,
        val slotCommitments: List<ByteArray>,
        val fullDeckCommitmentHash: ByteArray,
        val dealerSealedDeckEnvelope: ByteArray,
        val sealedInitialHandsByPlayer: Map<com.example.governance.PlayerId, ByteArray>,
        val initialHandSlotRefsByPlayer: Map<com.example.governance.PlayerId, List<com.example.game.carddeck.DeckSlotRef>>,
        val nowLogicalMs: Long = 0L
    ) : BluffCommand

    data class PlaySealedClaim(
        val slotRefs: List<com.example.game.carddeck.DeckSlotRef>,
        val claimedRank: PlayingRank,
        val batchCommitmentHash: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : BluffCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PlaySealedClaim) return false
            return slotRefs == other.slotRefs && claimedRank == other.claimedRank && batchCommitmentHash.contentEquals(other.batchCommitmentHash) && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int = 31 * slotRefs.hashCode() + claimedRank.hashCode() + batchCommitmentHash.contentHashCode()
    }

    data class RevealChallengedBatch(
        val entries: List<com.example.game.carddeck.SecretCardSlotEntry>,
        val nowLogicalMs: Long = 0L
    ) : BluffCommand
}

/**
 * کدگذار باینری فشرده Big-Endian با هدر جادویی `JBBL` برای همگام‌سازی بازی «بلوف» روی شبکه محلی.
 *
 * قالب: `[4B MAGIC='JBBL'][4B schemaVersion=1][1B tag][payload...]`
 */
object BluffWireCodec : GameCommandCodec<BluffCommand> {

    override val gameId: String = BluffConstants.GAME_ID
    const val MAGIC: Int = 0x4A42424C // "JBBL"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 9
    const val MAX_PAYLOAD_BYTES: Int = 32_768

    private const val TAG_PLAY_CLAIM: Byte = 1
    private const val TAG_CALL_BLUFF: Byte = 2
    private const val TAG_PASS_TURN: Byte = 3
    private const val TAG_ACKNOWLEDGE_REVEAL: Byte = 4
    private const val TAG_SELECT_VARIANT: Byte = 5
    private const val TAG_COMMIT_SEALED_DEAL: Byte = 6
    private const val TAG_PLAY_SEALED_CLAIM: Byte = 7
    private const val TAG_REVEAL_CHALLENGED_BATCH: Byte = 8

    override fun encodePayload(command: BluffCommand): ByteArray {
        val writer = GameBinaryWriter()
        writer.writeInt(MAGIC)
        writer.writeInt(schemaVersion)

        when (command) {
            is BluffCommand.PlayClaim -> {
                if (command.cardIds.size !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff batch size: ${command.cardIds.size}")
                }
                writer.writeByte(TAG_PLAY_CLAIM)
                writer.writeByte(command.claimedRank.ordinal.toByte())
                writer.writeByte(command.cardIds.size.toByte())
                for (code in command.cardIds) {
                    val bytes = code.encodeToByteArray()
                    if (bytes.size > 8) {
                        throw PayloadEnvelopeCodecException("Invalid Bluff card code: $code")
                    }
                    writer.writeByte(bytes.size.toByte())
                    for (b in bytes) writer.writeByte(b)
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.CallBluff -> {
                writer.writeByte(TAG_CALL_BLUFF)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.PassTurn -> {
                writer.writeByte(TAG_PASS_TURN)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.AcknowledgeReveal -> {
                writer.writeByte(TAG_ACKNOWLEDGE_REVEAL)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.SelectVariant -> {
                writer.writeByte(TAG_SELECT_VARIANT)
                writer.writeByte(command.variant.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.CommitSealedDeal -> {
                writer.writeByte(TAG_COMMIT_SEALED_DEAL)
                writer.writeString(command.dealerPlayerId.value)
                writer.writeInt(command.seatOrder.size)
                command.seatOrder.forEach { writer.writeString(it.value) }
                writer.writeInt(command.slotCommitments.size)
                command.slotCommitments.forEach { writer.writeBytes(it) }
                writer.writeBytes(command.fullDeckCommitmentHash)
                writer.writeBytes(command.dealerSealedDeckEnvelope)
                val sortedHands = command.sealedInitialHandsByPlayer.entries.sortedBy { it.key.value }
                writer.writeInt(sortedHands.size)
                for ((pid, ct) in sortedHands) {
                    writer.writeString(pid.value)
                    writer.writeBytes(ct)
                }
                val sortedSlots = command.initialHandSlotRefsByPlayer.entries.sortedBy { it.key.value }
                writer.writeInt(sortedSlots.size)
                for ((pid, refs) in sortedSlots) {
                    writer.writeString(pid.value)
                    writer.writeInt(refs.size)
                    for (ref in refs) {
                        writer.writeInt(ref.deckEpoch)
                        writer.writeInt(ref.slotIndex)
                    }
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.PlaySealedClaim -> {
                if (command.slotRefs.size !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff sealed batch size: ${command.slotRefs.size}")
                }
                writer.writeByte(TAG_PLAY_SEALED_CLAIM)
                writer.writeByte(command.claimedRank.ordinal.toByte())
                writer.writeByte(command.slotRefs.size.toByte())
                for (ref in command.slotRefs) {
                    writer.writeInt(ref.deckEpoch)
                    writer.writeInt(ref.slotIndex)
                }
                writer.writeBytes(command.batchCommitmentHash)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BluffCommand.RevealChallengedBatch -> {
                if (command.entries.size !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff reveal batch size: ${command.entries.size}")
                }
                writer.writeByte(TAG_REVEAL_CHALLENGED_BATCH)
                writer.writeByte(command.entries.size.toByte())
                for (e in command.entries) {
                    writer.writeInt(e.deckEpoch)
                    writer.writeInt(e.slotIndex)
                    writer.writeString(e.cardCode)
                    writer.writeBytes(e.salt)
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        return writer.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): BluffCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid Bluff payload length: ${bytes.size}")
        }
        val reader = GameBinaryReader(bytes)
        val magic = reader.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid Bluff magic header: 0x${magic.toString(16)}")
        }
        val ver = reader.readInt()
        if (ver != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported Bluff wire schemaVersion: $ver")
        }
        val tag = reader.readByte()
        return when (tag) {
            TAG_PLAY_CLAIM -> {
                val rankOrdinal = reader.readByte().toInt() and 0xFF
                val rank = PlayingRank.entries.getOrNull(rankOrdinal)
                    ?: throw PayloadEnvelopeCodecException("Invalid Bluff rank ordinal: $rankOrdinal")
                val count = reader.readByte().toInt() and 0xFF
                if (count !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff card count: $count")
                }
                val cardIds = ArrayList<String>(count)
                repeat(count) {
                    val len = reader.readByte().toInt() and 0xFF
                    if (len !in 2..8) {
                        throw PayloadEnvelopeCodecException("Invalid Bluff card code length: $len")
                    }
                    val buf = ByteArray(len) { reader.readByte() }
                    cardIds.add(buf.decodeToString())
                }
                val logicalMs = reader.readLong()
                BluffCommand.PlayClaim(cardIds = cardIds, claimedRank = rank, nowLogicalMs = logicalMs)
            }
            TAG_CALL_BLUFF -> BluffCommand.CallBluff(nowLogicalMs = reader.readLong())
            TAG_PASS_TURN -> BluffCommand.PassTurn(nowLogicalMs = reader.readLong())
            TAG_ACKNOWLEDGE_REVEAL -> BluffCommand.AcknowledgeReveal(nowLogicalMs = reader.readLong())
            TAG_SELECT_VARIANT -> {
                val vOrd = reader.readByte().toInt() and 0xFF
                val variant = BluffVariant.entries.getOrNull(vOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid Bluff variant ordinal: $vOrd")
                val logicalMs = reader.readLong()
                BluffCommand.SelectVariant(variant = variant, nowLogicalMs = logicalMs)
            }
            TAG_COMMIT_SEALED_DEAL -> {
                val dealer = com.example.governance.PlayerId(reader.readString())
                val seatCount = reader.readInt()
                if (seatCount !in BluffConstants.MIN_PLAYERS..BluffConstants.MAX_PLAYERS) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff seatCount: $seatCount")
                }
                val seats = List(seatCount) { com.example.governance.PlayerId(reader.readString()) }
                val commitCount = reader.readInt()
                if (commitCount !in 1..60) throw PayloadEnvelopeCodecException("Invalid Bluff commitCount: $commitCount")
                val commits = List(commitCount) { reader.readBytes() }
                val fullHash = reader.readBytes()
                val dealerEnv = reader.readBytes()
                val handCount = reader.readInt()
                if (handCount !in BluffConstants.MIN_PLAYERS..BluffConstants.MAX_PLAYERS) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff handCount: $handCount")
                }
                val sealedHands = LinkedHashMap<com.example.governance.PlayerId, ByteArray>(handCount)
                repeat(handCount) {
                    val pid = com.example.governance.PlayerId(reader.readString())
                    sealedHands[pid] = reader.readBytes()
                }
                val slotMapCount = reader.readInt()
                if (slotMapCount !in BluffConstants.MIN_PLAYERS..BluffConstants.MAX_PLAYERS) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff slotMapCount: $slotMapCount")
                }
                val slotRefs = LinkedHashMap<com.example.governance.PlayerId, List<com.example.game.carddeck.DeckSlotRef>>(slotMapCount)
                repeat(slotMapCount) {
                    val pid = com.example.governance.PlayerId(reader.readString())
                    val n = reader.readInt()
                    if (n !in 0..60) throw PayloadEnvelopeCodecException("Invalid Bluff hand slot count: $n")
                    slotRefs[pid] = List(n) {
                        com.example.game.carddeck.DeckSlotRef(reader.readInt(), reader.readInt())
                    }
                }
                BluffCommand.CommitSealedDeal(dealer, seats, commits, fullHash, dealerEnv, sealedHands, slotRefs, reader.readLong())
            }
            TAG_PLAY_SEALED_CLAIM -> {
                val rankOrd = reader.readByte().toInt() and 0xFF
                val rank = PlayingRank.entries.getOrNull(rankOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid Bluff rank ordinal: $rankOrd")
                val count = reader.readByte().toInt() and 0xFF
                if (count !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff sealed batch count: $count")
                }
                val refs = List(count) {
                    com.example.game.carddeck.DeckSlotRef(reader.readInt(), reader.readInt())
                }
                val batchHash = reader.readBytes()
                BluffCommand.PlaySealedClaim(refs, rank, batchHash, reader.readLong())
            }
            TAG_REVEAL_CHALLENGED_BATCH -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count !in BluffConstants.MIN_BATCH_SIZE..BluffConstants.MAX_BATCH_SIZE) {
                    throw PayloadEnvelopeCodecException("Invalid Bluff reveal batch count: $count")
                }
                val entries = List(count) {
                    com.example.game.carddeck.SecretCardSlotEntry(
                        deckEpoch = reader.readInt(),
                        slotIndex = reader.readInt(),
                        cardCode = reader.readString(),
                        salt = reader.readBytes()
                    )
                }
                BluffCommand.RevealChallengedBatch(entries, reader.readLong())
            }
            else -> throw PayloadEnvelopeCodecException("Unknown Bluff command tag: $tag")
        }
    }
}
