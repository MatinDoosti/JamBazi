package com.example.game.dastehjoor

import com.example.game.carddeck.DeckSlotRef
import com.example.game.carddeck.SecretCardSlotEntry
import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException

sealed interface DastehJoorCommand {
    /**
     * ثبت پخش اولیه دست مهروموم‌شده HPKE توسط پخش‌کننده (همراه با `redealAttempt` برای بُر دوباره خودکار).
     */
    data class CommitInitialDeal(
        val dealerPlayerId: PlayerId,
        val roundIndex: Int,
        val deckEpoch: Int,
        val redealAttempt: Int,
        val seatOrder: List<PlayerId>,
        val activeCategoryIds: List<String>,
        val slotCommitments: List<ByteArray>,
        val fullDeckCommitmentHash: ByteArray,
        val dealerSealedDeckEnvelope: ByteArray,
        val sealedInitialHandsByPlayer: Map<PlayerId, ByteArray>,
        val initialHandSlotRefsByPlayer: Map<PlayerId, List<DeckSlotRef>>,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * پخش غیرمهروموم برای حالت یک‌گوشی / تک‌نفره محلی و تست‌های واحد قطعی.
     */
    data class CommitLocalDeal(
        val roundIndex: Int,
        val deckEpoch: Int,
        val redealAttempt: Int,
        val seatOrder: List<PlayerId>,
        val activeCategoryIds: List<String>,
        val unsealedHandsByPlayer: Map<PlayerId, List<DastehJoorCardInstance>>,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * پاس یک کارت در حالت کلاسیک نوبتی (در حالت مهروموم‌شده `sealedCardForRecipient` مستقیماً به کلید HPKE همسایه مهروموم شده است).
     */
    data class PassCard(
        val actorPlayerId: PlayerId,
        val roundIndex: Int,
        val expectedPassSeq: Int,
        val outgoingSlotRef: DeckSlotRef,
        val sealedCardForRecipient: ByteArray = ByteArray(0),
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PassCard) return false
            return actorPlayerId == other.actorPlayerId &&
                roundIndex == other.roundIndex &&
                expectedPassSeq == other.expectedPassSeq &&
                outgoingSlotRef == other.outgoingSlotRef &&
                sealedCardForRecipient.contentEquals(other.sealedCardForRecipient) &&
                nowLogicalMs == other.nowLogicalMs
        }

        override fun hashCode(): Int {
            var r = actorPlayerId.hashCode()
            r = 31 * r + roundIndex
            r = 31 * r + expectedPassSeq
            r = 31 * r + outgoingSlotRef.hashCode()
            r = 31 * r + sealedCardForRecipient.contentHashCode()
            return r
        }
    }

    /**
     * ثبت کارت خروجی در حالت سریع هم‌زمان (تا زمانی که همه بازیکنان یا تایمر قفل شوند، چرخش یکجا انجام نمی‌شود).
     */
    data class SubmitSimultaneousPass(
        val actorPlayerId: PlayerId,
        val roundIndex: Int,
        val expectedPassSeq: Int,
        val outgoingSlotRef: DeckSlotRef,
        val sealedCardForRecipient: ByteArray = ByteArray(0),
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is SubmitSimultaneousPass) return false
            return actorPlayerId == other.actorPlayerId &&
                roundIndex == other.roundIndex &&
                expectedPassSeq == other.expectedPassSeq &&
                outgoingSlotRef == other.outgoingSlotRef &&
                sealedCardForRecipient.contentEquals(other.sealedCardForRecipient) &&
                nowLogicalMs == other.nowLogicalMs
        }

        override fun hashCode(): Int {
            var r = actorPlayerId.hashCode()
            r = 31 * r + roundIndex
            r = 31 * r + expectedPassSeq
            r = 31 * r + outgoingSlotRef.hashCode()
            r = 31 * r + sealedCardForRecipient.contentHashCode()
            return r
        }
    }

    /**
     * پاس خودکار رهبر پس از پایان تایمر نوبت (قدیمی‌ترین کارت مجاز غیر دریافت‌شده).
     */
    data class AutoPassOnTimeout(
        val expectedPassSeq: Int,
        val nowLogicalMs: Long = 0L,
        val fallbackSealedByPlayer: Map<PlayerId, ByteArray> = emptyMap()
    ) : DastehJoorCommand

    /**
     * ادعای دستی «دست!» (یا اعلام بلوف در حالت بلوف) همراه با اثبات تعهد ۴ کارت دست.
     */
    data class ClaimHand(
        val claimantPlayerId: PlayerId,
        val roundIndex: Int,
        val revealedEntries: List<SecretCardSlotEntry> = emptyList(),
        val localClaimSlotRefs: List<DeckSlotRef> = emptyList(),
        val isBluffDeclaration: Boolean = false,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * ضربه بازیکن روی دکمه «بزن رو دست!» همراه با زمان واکنش محلی مونو تونیک برای انصاف شبکه و ضدتقلب.
     */
    data class SlapHand(
        val playerId: PlayerId,
        val raceEpoch: Int,
        val localReactionMs: Long,
        val clientClaimedAtMs: Long = 0L,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * بستن مسابقه اسلپ توسط رهبر پس از زدن همه بازیکنان یا اتمام مهلت.
     */
    data class ResolveSlapRace(
        val raceEpoch: Int,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * بازگشت از نمایش افشای بلوف به ادامه دور جاری.
     */
    data class ResumeAfterBluffReveal(
        val raceEpoch: Int,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * رفتن به دور بعدی یا پایان مسابقه.
     */
    data class AdvanceNextRound(
        val completedRoundIndex: Int,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand

    /**
     * لغو ایمن دور در صورت خروج غیرمنتظره پخش‌کننده.
     */
    data class CancelDealerUnavailable(
        val roundIndex: Int,
        val nowLogicalMs: Long = 0L
    ) : DastehJoorCommand
}

/**
 * کدک باینری Big-Endian با هدر جادویی یکتای `JBDJ` (`0x4A42444A`, `schemaVersion = 1`)
 * برای همگام‌سازی کامل بازی «دسته‌جور» داخل `JGM1`.
 */
object DastehJoorWireCodec : GameCommandCodec<DastehJoorCommand> {
    override val gameId: String = DastehJoorConstants.GAME_ID
    const val MAGIC: Int = 0x4A42444A // "JBDJ"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 9
    const val MAX_PAYLOAD_BYTES: Int = 65_536

    private const val OP_COMMIT_INITIAL_DEAL: Byte = 1
    private const val OP_PASS_CARD: Byte = 2
    private const val OP_SUBMIT_SIMULTANEOUS_PASS: Byte = 3
    private const val OP_AUTO_PASS_TIMEOUT: Byte = 4
    private const val OP_CLAIM_HAND: Byte = 5
    private const val OP_SLAP_HAND: Byte = 6
    private const val OP_RESOLVE_SLAP_RACE: Byte = 7
    private const val OP_ADVANCE_NEXT_ROUND: Byte = 8
    private const val OP_CANCEL_DEALER_UNAVAILABLE: Byte = 9
    private const val OP_RESUME_AFTER_BLUFF: Byte = 10

    override fun encodePayload(command: DastehJoorCommand): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(MAGIC)
        w.writeInt(schemaVersion)
        when (command) {
            is DastehJoorCommand.CommitInitialDeal -> {
                w.writeByte(OP_COMMIT_INITIAL_DEAL)
                w.writeString(command.dealerPlayerId.value)
                w.writeInt(command.roundIndex)
                w.writeInt(command.deckEpoch)
                w.writeInt(command.redealAttempt)
                w.writeInt(command.seatOrder.size)
                command.seatOrder.forEach { w.writeString(it.value) }
                w.writeInt(command.activeCategoryIds.size)
                command.activeCategoryIds.forEach { w.writeString(it) }
                w.writeInt(command.slotCommitments.size)
                command.slotCommitments.forEach { w.writeBytes(it) }
                w.writeBytes(command.fullDeckCommitmentHash)
                w.writeBytes(command.dealerSealedDeckEnvelope)
                w.writeInt(command.sealedInitialHandsByPlayer.size)
                command.sealedInitialHandsByPlayer.entries.sortedBy { it.key.value }.forEach { (pid, ct) ->
                    w.writeString(pid.value)
                    w.writeBytes(ct)
                }
                w.writeInt(command.initialHandSlotRefsByPlayer.size)
                command.initialHandSlotRefsByPlayer.entries.sortedBy { it.key.value }.forEach { (pid, refs) ->
                    w.writeString(pid.value)
                    w.writeInt(refs.size)
                    refs.forEach { ref ->
                        w.writeInt(ref.deckEpoch)
                        w.writeInt(ref.slotIndex)
                    }
                }
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.CommitLocalDeal -> {
                throw PayloadEnvelopeCodecException("CommitLocalDeal is strictly local-only and cannot be encoded on LAN wire")
            }

            is DastehJoorCommand.PassCard -> {
                w.writeByte(OP_PASS_CARD)
                w.writeString(command.actorPlayerId.value)
                w.writeInt(command.roundIndex)
                w.writeInt(command.expectedPassSeq)
                w.writeInt(command.outgoingSlotRef.deckEpoch)
                w.writeInt(command.outgoingSlotRef.slotIndex)
                w.writeBytes(command.sealedCardForRecipient)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.SubmitSimultaneousPass -> {
                w.writeByte(OP_SUBMIT_SIMULTANEOUS_PASS)
                w.writeString(command.actorPlayerId.value)
                w.writeInt(command.roundIndex)
                w.writeInt(command.expectedPassSeq)
                w.writeInt(command.outgoingSlotRef.deckEpoch)
                w.writeInt(command.outgoingSlotRef.slotIndex)
                w.writeBytes(command.sealedCardForRecipient)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.AutoPassOnTimeout -> {
                w.writeByte(OP_AUTO_PASS_TIMEOUT)
                w.writeInt(command.expectedPassSeq)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
                w.writeInt(command.fallbackSealedByPlayer.size)
                command.fallbackSealedByPlayer.entries.sortedBy { it.key.value }.forEach { (pid, ct) ->
                    w.writeString(pid.value)
                    w.writeBytes(ct)
                }
            }

            is DastehJoorCommand.ClaimHand -> {
                w.writeByte(OP_CLAIM_HAND)
                w.writeString(command.claimantPlayerId.value)
                w.writeInt(command.roundIndex)
                w.writeBoolean(command.isBluffDeclaration)
                w.writeInt(command.revealedEntries.size)
                command.revealedEntries.forEach { entry ->
                    w.writeInt(entry.deckEpoch)
                    w.writeInt(entry.slotIndex)
                    w.writeString(entry.cardCode)
                    w.writeBytes(entry.salt)
                }
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.SlapHand -> {
                w.writeByte(OP_SLAP_HAND)
                w.writeString(command.playerId.value)
                w.writeInt(command.raceEpoch)
                w.writeLong(command.localReactionMs)
                w.writeLong(command.clientClaimedAtMs.coerceAtLeast(0L))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.ResolveSlapRace -> {
                w.writeByte(OP_RESOLVE_SLAP_RACE)
                w.writeInt(command.raceEpoch)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.ResumeAfterBluffReveal -> {
                w.writeByte(OP_RESUME_AFTER_BLUFF)
                w.writeInt(command.raceEpoch)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.AdvanceNextRound -> {
                w.writeByte(OP_ADVANCE_NEXT_ROUND)
                w.writeInt(command.completedRoundIndex)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is DastehJoorCommand.CancelDealerUnavailable -> {
                w.writeByte(OP_CANCEL_DEALER_UNAVAILABLE)
                w.writeInt(command.roundIndex)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        val out = w.toByteArray()
        if (out.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("JBDJ payload exceeds $MAX_PAYLOAD_BYTES bytes: ${out.size}")
        }
        return out
    }

    override fun decodePayload(bytes: ByteArray): DastehJoorCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid JBDJ payload length: ${bytes.size}")
        }
        val r = GameBinaryReader(bytes)
        val magic = r.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid JBDJ magic: 0x${magic.toString(16)}")
        }
        val version = r.readInt()
        if (version != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported JBDJ schema version: $version")
        }
        val op = r.readByte()
        val cmd = when (op) {
            OP_COMMIT_INITIAL_DEAL -> {
                val dealer = PlayerId(r.readString())
                val roundIndex = r.readInt()
                val deckEpoch = r.readInt()
                val redealAttempt = r.readInt()
                val seatCount = readBoundedCount(r, DastehJoorConstants.MAX_PLAYERS, "seatOrder")
                val seatOrder = List(seatCount) { PlayerId(r.readString()) }
                val catCount = readBoundedCount(r, DastehJoorConstants.MAX_PLAYERS, "categories")
                val cats = List(catCount) { r.readString() }
                val commitCount = readBoundedCount(r, 64, "slotCommitments")
                val commits = List(commitCount) { r.readBytes() }
                val fullHash = r.readBytes()
                val dealerEnv = r.readBytes()
                val sealedCount = readBoundedCount(r, DastehJoorConstants.MAX_PLAYERS, "sealedHands")
                val sealedHands = LinkedHashMap<PlayerId, ByteArray>(sealedCount)
                repeat(sealedCount) {
                    sealedHands[PlayerId(r.readString())] = r.readBytes()
                }
                val refsCount = readBoundedCount(r, DastehJoorConstants.MAX_PLAYERS, "handSlotRefs")
                val refsMap = LinkedHashMap<PlayerId, List<DeckSlotRef>>(refsCount)
                repeat(refsCount) {
                    val pid = PlayerId(r.readString())
                    val n = readBoundedCount(r, DastehJoorConstants.CARDS_PER_CATEGORY, "handSlots")
                    refsMap[pid] = List(n) { DeckSlotRef(r.readInt(), r.readInt()) }
                }
                val nowMs = r.readLong()
                DastehJoorCommand.CommitInitialDeal(
                    dealerPlayerId = dealer,
                    roundIndex = roundIndex,
                    deckEpoch = deckEpoch,
                    redealAttempt = redealAttempt,
                    seatOrder = seatOrder,
                    activeCategoryIds = cats,
                    slotCommitments = commits,
                    fullDeckCommitmentHash = fullHash,
                    dealerSealedDeckEnvelope = dealerEnv,
                    sealedInitialHandsByPlayer = sealedHands,
                    initialHandSlotRefsByPlayer = refsMap,
                    nowLogicalMs = nowMs
                )
            }

            OP_PASS_CARD -> DastehJoorCommand.PassCard(
                actorPlayerId = PlayerId(r.readString()),
                roundIndex = r.readInt(),
                expectedPassSeq = r.readInt(),
                outgoingSlotRef = DeckSlotRef(r.readInt(), r.readInt()),
                sealedCardForRecipient = r.readBytes(),
                nowLogicalMs = r.readLong()
            )

            OP_SUBMIT_SIMULTANEOUS_PASS -> DastehJoorCommand.SubmitSimultaneousPass(
                actorPlayerId = PlayerId(r.readString()),
                roundIndex = r.readInt(),
                expectedPassSeq = r.readInt(),
                outgoingSlotRef = DeckSlotRef(r.readInt(), r.readInt()),
                sealedCardForRecipient = r.readBytes(),
                nowLogicalMs = r.readLong()
            )

            OP_AUTO_PASS_TIMEOUT -> {
                val expectedSeq = r.readInt()
                val nowMs = r.readLong()
                val mapCount = readBoundedCount(r, DastehJoorConstants.MAX_PLAYERS, "fallbackSealed")
                val map = LinkedHashMap<PlayerId, ByteArray>(mapCount)
                repeat(mapCount) {
                    map[PlayerId(r.readString())] = r.readBytes()
                }
                DastehJoorCommand.AutoPassOnTimeout(
                    expectedPassSeq = expectedSeq,
                    nowLogicalMs = nowMs,
                    fallbackSealedByPlayer = map
                )
            }

            OP_CLAIM_HAND -> {
                val claimant = PlayerId(r.readString())
                val roundIndex = r.readInt()
                val isBluff = r.readBoolean()
                val count = readBoundedCount(r, DastehJoorConstants.CARDS_PER_CATEGORY, "revealedEntries")
                val entries = List(count) {
                    SecretCardSlotEntry(
                        deckEpoch = r.readInt(),
                        slotIndex = r.readInt(),
                        cardCode = r.readString(),
                        salt = r.readBytes()
                    )
                }
                val nowMs = r.readLong()
                DastehJoorCommand.ClaimHand(
                    claimantPlayerId = claimant,
                    roundIndex = roundIndex,
                    revealedEntries = entries,
                    isBluffDeclaration = isBluff,
                    nowLogicalMs = nowMs
                )
            }

            OP_SLAP_HAND -> DastehJoorCommand.SlapHand(
                playerId = PlayerId(r.readString()),
                raceEpoch = r.readInt(),
                localReactionMs = r.readLong(),
                clientClaimedAtMs = r.readLong(),
                nowLogicalMs = r.readLong()
            )

            OP_RESOLVE_SLAP_RACE -> DastehJoorCommand.ResolveSlapRace(
                raceEpoch = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_RESUME_AFTER_BLUFF -> DastehJoorCommand.ResumeAfterBluffReveal(
                raceEpoch = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_ADVANCE_NEXT_ROUND -> DastehJoorCommand.AdvanceNextRound(
                completedRoundIndex = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_CANCEL_DEALER_UNAVAILABLE -> DastehJoorCommand.CancelDealerUnavailable(
                roundIndex = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            else -> throw PayloadEnvelopeCodecException("Unknown JBDJ opcode: $op")
        }
        if (r.hasRemaining()) {
            throw PayloadEnvelopeCodecException("Unexpected trailing bytes in JBDJ frame (${r.remaining()})")
        }
        return cmd
    }

    private fun readBoundedCount(r: GameBinaryReader, max: Int, label: String): Int {
        val count = r.readInt()
        if (count < 0 || count > max) {
            throw PayloadEnvelopeCodecException("Invalid JBDJ $label count: $count (max=$max)")
        }
        return count
    }
}
