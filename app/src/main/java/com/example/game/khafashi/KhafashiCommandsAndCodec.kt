package com.example.game.khafashi

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException

sealed interface KhafashiCommand {

    data class StartCountingRound(
        val actorPlayerId: PlayerId,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class CompleteCountStep(
        val playerId: PlayerId,
        val expectedStep: Int,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class ReportMistake(
        val reporterPlayerId: PlayerId,
        val accusedPlayerId: PlayerId? = null,
        val stepIndex: Int,
        val reason: KhafashiMistakeReason = KhafashiMistakeReason.PLAYER_ERROR,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class ExpireStepTimer(
        val expectedStep: Int,
        val expectedTurnSeq: Long,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class ConfirmMistake(
        val actorPlayerId: PlayerId,
        val expectedTurnSeq: Long,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class DismissMistake(
        val actorPlayerId: PlayerId,
        val expectedTurnSeq: Long,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class AcknowledgeNewRule(
        val actorPlayerId: PlayerId,
        val completedRunIndex: Int,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class CommitSealedRuleDeck(
        val dealerPlayerId: PlayerId,
        val swapNumberA: Int,
        val swapNumberB: Int,
        val totalAvailableMissions: Int,
        val commitmentHash: ByteArray,
        val dealerSealedEnvelope: ByteArray,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class RevealNextRule(
        val unlockOrder: Int,
        val targetNumber: Int,
        val missionId: String,
        val nowLogicalMs: Long
    ) : KhafashiCommand

    data class VerifyRuleDeckReveal(
        val numberOrder: List<Int>,
        val missionIds: List<String>,
        val salt: ByteArray,
        val nowLogicalMs: Long
    ) : KhafashiCommand
}

/**
 * کدگذار/رمزگشای باینری قطعی Big-Endian برای بازی «خفاشی» با جادوی یکتای `JBKH`.
 */
object KhafashiBinaryCodec : GameCommandCodec<KhafashiCommand> {
    override val gameId: String = KhafashiConstants.GAME_ID
    override val schemaVersion: Int = 1

    const val MAGIC: Int = 0x4A424B48 // "JBKH"

    private const val TYPE_START_COUNTING_ROUND: Byte = 1
    private const val TYPE_COMPLETE_COUNT_STEP: Byte = 2
    private const val TYPE_REPORT_MISTAKE: Byte = 3
    private const val TYPE_EXPIRE_STEP_TIMER: Byte = 4
    private const val TYPE_CONFIRM_MISTAKE: Byte = 5
    private const val TYPE_DISMISS_MISTAKE: Byte = 6
    private const val TYPE_ACKNOWLEDGE_NEW_RULE: Byte = 7
    private const val TYPE_COMMIT_SEALED_DECK: Byte = 8
    private const val TYPE_REVEAL_NEXT_RULE: Byte = 9
    private const val TYPE_VERIFY_RULE_DECK: Byte = 10

    override fun encodePayload(command: KhafashiCommand): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(MAGIC)
        w.writeInt(schemaVersion)
        when (command) {
            is KhafashiCommand.StartCountingRound -> {
                w.writeByte(TYPE_START_COUNTING_ROUND)
                w.writeString(command.actorPlayerId.value)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.CompleteCountStep -> {
                w.writeByte(TYPE_COMPLETE_COUNT_STEP)
                w.writeString(command.playerId.value)
                w.writeInt(command.expectedStep)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.ReportMistake -> {
                w.writeByte(TYPE_REPORT_MISTAKE)
                w.writeString(command.reporterPlayerId.value)
                w.writeBoolean(command.accusedPlayerId != null)
                if (command.accusedPlayerId != null) {
                    w.writeString(command.accusedPlayerId.value)
                }
                w.writeInt(command.stepIndex)
                w.writeString(command.reason.wireCode)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.ExpireStepTimer -> {
                w.writeByte(TYPE_EXPIRE_STEP_TIMER)
                w.writeInt(command.expectedStep)
                w.writeLong(command.expectedTurnSeq)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.ConfirmMistake -> {
                w.writeByte(TYPE_CONFIRM_MISTAKE)
                w.writeString(command.actorPlayerId.value)
                w.writeLong(command.expectedTurnSeq)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.DismissMistake -> {
                w.writeByte(TYPE_DISMISS_MISTAKE)
                w.writeString(command.actorPlayerId.value)
                w.writeLong(command.expectedTurnSeq)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.AcknowledgeNewRule -> {
                w.writeByte(TYPE_ACKNOWLEDGE_NEW_RULE)
                w.writeString(command.actorPlayerId.value)
                w.writeInt(command.completedRunIndex)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.CommitSealedRuleDeck -> {
                w.writeByte(TYPE_COMMIT_SEALED_DECK)
                w.writeString(command.dealerPlayerId.value)
                w.writeInt(command.swapNumberA)
                w.writeInt(command.swapNumberB)
                w.writeInt(command.totalAvailableMissions)
                w.writeBytes(command.commitmentHash)
                w.writeBytes(command.dealerSealedEnvelope)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.RevealNextRule -> {
                w.writeByte(TYPE_REVEAL_NEXT_RULE)
                w.writeInt(command.unlockOrder)
                w.writeInt(command.targetNumber)
                w.writeString(command.missionId)
                w.writeLong(command.nowLogicalMs)
            }
            is KhafashiCommand.VerifyRuleDeckReveal -> {
                w.writeByte(TYPE_VERIFY_RULE_DECK)
                w.writeInt(command.numberOrder.size)
                for (n in command.numberOrder) w.writeInt(n)
                w.writeInt(command.missionIds.size)
                for (id in command.missionIds) w.writeString(id)
                w.writeBytes(command.salt)
                w.writeLong(command.nowLogicalMs)
            }
        }
        return w.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): KhafashiCommand {
        if (bytes.size < 9) {
            throw PayloadEnvelopeCodecException("Truncated JBKH command (${bytes.size} bytes)")
        }
        val r = GameBinaryReader(bytes)
        val magic = r.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid JBKH magic: 0x${magic.toString(16)}")
        }
        val version = r.readInt()
        if (version != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported JBKH schemaVersion: $version")
        }
        val type = r.readByte()
        val cmd: KhafashiCommand = when (type) {
            TYPE_START_COUNTING_ROUND -> KhafashiCommand.StartCountingRound(
                actorPlayerId = PlayerId(r.readString()),
                nowLogicalMs = r.readLong()
            )
            TYPE_COMPLETE_COUNT_STEP -> {
                val playerId = PlayerId(r.readString())
                val step = r.readInt()
                if (step !in 1..KhafashiConstants.MAX_COUNT_STEP) {
                    throw PayloadEnvelopeCodecException("Invalid JBKH step: $step")
                }
                KhafashiCommand.CompleteCountStep(
                    playerId = playerId,
                    expectedStep = step,
                    nowLogicalMs = r.readLong()
                )
            }
            TYPE_REPORT_MISTAKE -> {
                val reporter = PlayerId(r.readString())
                val hasAccused = r.readBoolean()
                val accused = if (hasAccused) PlayerId(r.readString()) else null
                val stepIdx = r.readInt()
                if (stepIdx !in 1..KhafashiConstants.MAX_COUNT_STEP) {
                    throw PayloadEnvelopeCodecException("Invalid JBKH report stepIndex: $stepIdx")
                }
                val reasonCode = r.readString()
                val reason = KhafashiMistakeReason.entries.firstOrNull { it.wireCode == reasonCode }
                    ?: throw PayloadEnvelopeCodecException("Invalid JBKH mistake reason: $reasonCode")
                KhafashiCommand.ReportMistake(
                    reporterPlayerId = reporter,
                    accusedPlayerId = accused,
                    stepIndex = stepIdx,
                    reason = reason,
                    nowLogicalMs = r.readLong()
                )
            }
            TYPE_EXPIRE_STEP_TIMER -> {
                val step = r.readInt()
                if (step !in 1..KhafashiConstants.MAX_COUNT_STEP) {
                    throw PayloadEnvelopeCodecException("Invalid JBKH expired step: $step")
                }
                KhafashiCommand.ExpireStepTimer(
                    expectedStep = step,
                    expectedTurnSeq = r.readLong(),
                    nowLogicalMs = r.readLong()
                )
            }
            TYPE_CONFIRM_MISTAKE -> KhafashiCommand.ConfirmMistake(
                actorPlayerId = PlayerId(r.readString()),
                expectedTurnSeq = r.readLong(),
                nowLogicalMs = r.readLong()
            )
            TYPE_DISMISS_MISTAKE -> KhafashiCommand.DismissMistake(
                actorPlayerId = PlayerId(r.readString()),
                expectedTurnSeq = r.readLong(),
                nowLogicalMs = r.readLong()
            )
            TYPE_ACKNOWLEDGE_NEW_RULE -> {
                val actor = PlayerId(r.readString())
                val runIdx = r.readInt()
                if (runIdx < 0) {
                    throw PayloadEnvelopeCodecException("Invalid JBKH completedRunIndex: $runIdx")
                }
                KhafashiCommand.AcknowledgeNewRule(
                    actorPlayerId = actor,
                    completedRunIndex = runIdx,
                    nowLogicalMs = r.readLong()
                )
            }
            TYPE_COMMIT_SEALED_DECK -> {
                val dealer = PlayerId(r.readString())
                val swapA = r.readInt()
                val swapB = r.readInt()
                val totalM = r.readInt()
                val commitHash = r.readBytes()
                val sealedEnv = r.readBytes()
                KhafashiCommand.CommitSealedRuleDeck(dealer, swapA, swapB, totalM, commitHash, sealedEnv, r.readLong())
            }
            TYPE_REVEAL_NEXT_RULE -> {
                val unlockOrder = r.readInt()
                val targetNumber = r.readInt()
                val missionId = r.readString()
                KhafashiCommand.RevealNextRule(unlockOrder, targetNumber, missionId, r.readLong())
            }
            TYPE_VERIFY_RULE_DECK -> {
                val nCount = r.readInt()
                if (nCount !in 2..30) throw PayloadEnvelopeCodecException("Invalid JBKH numberOrder count: $nCount")
                val nums = List(nCount) { r.readInt() }
                val mCount = r.readInt()
                if (mCount !in 1..100) throw PayloadEnvelopeCodecException("Invalid JBKH missionIds count: $mCount")
                val missions = List(mCount) { r.readString() }
                val salt = r.readBytes()
                KhafashiCommand.VerifyRuleDeckReveal(nums, missions, salt, r.readLong())
            }
            else -> throw PayloadEnvelopeCodecException("Unknown JBKH command type: $type")
        }
        if (r.hasRemaining()) {
            throw PayloadEnvelopeCodecException("Unexpected trailing bytes in JBKH command (${r.remaining()})")
        }
        return cmd
    }
}
