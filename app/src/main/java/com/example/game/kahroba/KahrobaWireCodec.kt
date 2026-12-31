package com.example.game.kahroba

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.raft.model.PayloadEnvelopeCodecException

/**
 * فرمان‌های قطعی ماشین وضعیت و شبکه محلی بازی «کهربا» (Splendor).
 */
sealed interface KahrobaCommand {
    val nowLogicalMs: Long

    data class TakeDifferentGems(
        val gems: Set<KahrobaGem>,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class TakeTwoSameGem(
        val gem: KahrobaGem,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class ReserveBoardCard(
        val tier: Int,
        val slot: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class ReserveDeckTop(
        val tier: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class PurchaseBoardCard(
        val tier: Int,
        val slot: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class PurchaseReservedCard(
        val cardId: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class DiscardTokens(
        val tokens: Map<KahrobaGem, Int>,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class SelectNoble(
        val nobleId: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class SelectVariant(
        val variant: KahrobaVariant,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class CommitInitialSealedDecks(
        val dealerPlayerId: com.example.governance.PlayerId,
        val tier1MarketIds: List<Int>,
        val tier2MarketIds: List<Int>,
        val tier3MarketIds: List<Int>,
        val tier1DeckCount: Int,
        val tier2DeckCount: Int,
        val tier3DeckCount: Int,
        val nobleIds: List<Int>,
        val cityIds: List<Int>,
        val deckCommitmentHash: ByteArray,
        val dealerSealedDeckEnvelope: ByteArray,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class RevealDrawnCard(
        val tier: Int,
        val slot: Int,
        val drawnCardId: Int,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class RevealBlindReserveSealed(
        val tier: Int,
        val targetPlayerId: com.example.governance.PlayerId,
        val sealedCardCiphertext: ByteArray,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand

    data class VerifyFullDeckReveal(
        val tier1Order: List<Int>,
        val tier2Order: List<Int>,
        val tier3Order: List<Int>,
        val salt: ByteArray,
        override val nowLogicalMs: Long = 0L
    ) : KahrobaCommand
}

/**
 * کدگذار باینری فشرده Big-Endian با هدر جادویی `JBKH` برای همگام‌سازی بازی «کهربا» روی LAN.
 *
 * قالب: `[4B MAGIC='JBKH'][4B schemaVersion=1][1B tag][payload...]`
 */
object KahrobaWireCodec : GameCommandCodec<KahrobaCommand> {

    override val gameId: String = KahrobaConstants.GAME_ID
    const val MAGIC: Int = 0x4A424B48 // "JBKH"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 18
    const val MAX_PAYLOAD_BYTES: Int = 8_192

    private const val TAG_TAKE_DIFF_GEMS: Byte = 1
    private const val TAG_TAKE_TWO_SAME: Byte = 2
    private const val TAG_RESERVE_BOARD: Byte = 3
    private const val TAG_RESERVE_DECK: Byte = 4
    private const val TAG_PURCHASE_BOARD: Byte = 5
    private const val TAG_PURCHASE_RESERVED: Byte = 6
    private const val TAG_DISCARD_TOKENS: Byte = 7
    private const val TAG_SELECT_NOBLE: Byte = 8
    private const val TAG_SELECT_VARIANT: Byte = 9
    private const val TAG_COMMIT_SEALED_DECKS: Byte = 10
    private const val TAG_REVEAL_DRAWN_CARD: Byte = 11
    private const val TAG_REVEAL_BLIND_RESERVE_SEALED: Byte = 12
    private const val TAG_VERIFY_FULL_DECK_REVEAL: Byte = 13

    override fun encodePayload(command: KahrobaCommand): ByteArray {
        val writer = GameBinaryWriter()
        writer.writeInt(MAGIC)
        writer.writeInt(schemaVersion)

        when (command) {
            is KahrobaCommand.TakeDifferentGems -> {
                if (command.gems.isEmpty() || command.gems.size > 3 || KahrobaGem.GOLD in command.gems) {
                    throw PayloadEnvelopeCodecException("Invalid TakeDifferentGems set: ${command.gems}")
                }
                writer.writeByte(TAG_TAKE_DIFF_GEMS)
                writer.writeByte(command.gems.size.toByte())
                command.gems.sortedBy { it.ordinal }.forEach { writer.writeByte(it.ordinal.toByte()) }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.TakeTwoSameGem -> {
                if (command.gem == KahrobaGem.GOLD) {
                    throw PayloadEnvelopeCodecException("Cannot take 2 GOLD tokens")
                }
                writer.writeByte(TAG_TAKE_TWO_SAME)
                writer.writeByte(command.gem.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.ReserveBoardCard -> {
                if (command.tier !in 1..3 || command.slot !in 0..3) {
                    throw PayloadEnvelopeCodecException("Invalid ReserveBoardCard coords: ${command.tier}/${command.slot}")
                }
                writer.writeByte(TAG_RESERVE_BOARD)
                writer.writeByte(command.tier.toByte())
                writer.writeByte(command.slot.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.ReserveDeckTop -> {
                if (command.tier !in 1..3) {
                    throw PayloadEnvelopeCodecException("Invalid ReserveDeckTop tier: ${command.tier}")
                }
                writer.writeByte(TAG_RESERVE_DECK)
                writer.writeByte(command.tier.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.PurchaseBoardCard -> {
                if (command.tier !in 1..3 || command.slot !in 0..3) {
                    throw PayloadEnvelopeCodecException("Invalid PurchaseBoardCard coords: ${command.tier}/${command.slot}")
                }
                writer.writeByte(TAG_PURCHASE_BOARD)
                writer.writeByte(command.tier.toByte())
                writer.writeByte(command.slot.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.PurchaseReservedCard -> {
                if (command.cardId !in 1..90) {
                    throw PayloadEnvelopeCodecException("Invalid PurchaseReservedCard id: ${command.cardId}")
                }
                writer.writeByte(TAG_PURCHASE_RESERVED)
                writer.writeInt(command.cardId)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.DiscardTokens -> {
                val positive = command.tokens.filterValues { it > 0 }
                if (command.tokens.values.any { it < 0 } || positive.isEmpty()) {
                    throw PayloadEnvelopeCodecException("Invalid DiscardTokens map: ${command.tokens}")
                }
                writer.writeByte(TAG_DISCARD_TOKENS)
                writer.writeByte(positive.size.toByte())
                positive.entries.sortedBy { it.key.ordinal }.forEach { (gem, count) ->
                    writer.writeByte(gem.ordinal.toByte())
                    writer.writeByte(count.coerceIn(1, 20).toByte())
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.SelectNoble -> {
                if (command.nobleId !in 1..10) {
                    throw PayloadEnvelopeCodecException("Invalid SelectNoble id: ${command.nobleId}")
                }
                writer.writeByte(TAG_SELECT_NOBLE)
                writer.writeByte(command.nobleId.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.SelectVariant -> {
                writer.writeByte(TAG_SELECT_VARIANT)
                writer.writeByte(command.variant.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.CommitInitialSealedDecks -> {
                writer.writeByte(TAG_COMMIT_SEALED_DECKS)
                writer.writeString(command.dealerPlayerId.value)
                for (ids in listOf(command.tier1MarketIds, command.tier2MarketIds, command.tier3MarketIds)) {
                    writer.writeByte(ids.size.toByte())
                    ids.forEach { writer.writeByte(it.toByte()) }
                }
                writer.writeByte(command.tier1DeckCount.toByte())
                writer.writeByte(command.tier2DeckCount.toByte())
                writer.writeByte(command.tier3DeckCount.toByte())
                writer.writeByte(command.nobleIds.size.toByte())
                command.nobleIds.forEach { writer.writeByte(it.toByte()) }
                writer.writeByte(command.cityIds.size.toByte())
                command.cityIds.forEach { writer.writeByte(it.toByte()) }
                writer.writeBytes(command.deckCommitmentHash)
                writer.writeBytes(command.dealerSealedDeckEnvelope)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.RevealDrawnCard -> {
                writer.writeByte(TAG_REVEAL_DRAWN_CARD)
                writer.writeByte(command.tier.toByte())
                writer.writeByte(command.slot.toByte())
                writer.writeInt(command.drawnCardId)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.RevealBlindReserveSealed -> {
                writer.writeByte(TAG_REVEAL_BLIND_RESERVE_SEALED)
                writer.writeByte(command.tier.toByte())
                writer.writeString(command.targetPlayerId.value)
                writer.writeBytes(command.sealedCardCiphertext)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is KahrobaCommand.VerifyFullDeckReveal -> {
                writer.writeByte(TAG_VERIFY_FULL_DECK_REVEAL)
                for (order in listOf(command.tier1Order, command.tier2Order, command.tier3Order)) {
                    writer.writeByte(order.size.toByte())
                    order.forEach { writer.writeByte(it.toByte()) }
                }
                writer.writeBytes(command.salt)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        return writer.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): KahrobaCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid Kahroba payload length: ${bytes.size}")
        }
        val reader = GameBinaryReader(bytes)
        val magic = reader.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid Kahroba magic header: 0x${magic.toString(16)}")
        }
        val ver = reader.readInt()
        if (ver != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported Kahroba wire schemaVersion: $ver")
        }
        val tag = reader.readByte()
        return when (tag) {
            TAG_TAKE_DIFF_GEMS -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count !in 1..3) {
                    throw PayloadEnvelopeCodecException("Invalid TakeDifferentGems count: $count")
                }
                val gems = LinkedHashSet<KahrobaGem>(count)
                repeat(count) {
                    val ord = reader.readByte().toInt() and 0xFF
                    val gem = KahrobaGem.fromOrdinalSafe(ord)
                        ?: throw PayloadEnvelopeCodecException("Invalid Kahroba gem ordinal: $ord")
                    if (gem == KahrobaGem.GOLD) {
                        throw PayloadEnvelopeCodecException("GOLD is not valid in TakeDifferentGems")
                    }
                    gems += gem
                }
                KahrobaCommand.TakeDifferentGems(gems = gems, nowLogicalMs = reader.readLong())
            }
            TAG_TAKE_TWO_SAME -> {
                val ord = reader.readByte().toInt() and 0xFF
                val gem = KahrobaGem.fromOrdinalSafe(ord)
                    ?: throw PayloadEnvelopeCodecException("Invalid Kahroba gem ordinal: $ord")
                if (gem == KahrobaGem.GOLD) {
                    throw PayloadEnvelopeCodecException("GOLD is not valid in TakeTwoSameGem")
                }
                KahrobaCommand.TakeTwoSameGem(gem = gem, nowLogicalMs = reader.readLong())
            }
            TAG_RESERVE_BOARD -> {
                val tier = reader.readByte().toInt() and 0xFF
                val slot = reader.readByte().toInt() and 0xFF
                if (tier !in 1..3 || slot !in 0..3) {
                    throw PayloadEnvelopeCodecException("Invalid ReserveBoardCard coords: $tier/$slot")
                }
                KahrobaCommand.ReserveBoardCard(tier = tier, slot = slot, nowLogicalMs = reader.readLong())
            }
            TAG_RESERVE_DECK -> {
                val tier = reader.readByte().toInt() and 0xFF
                if (tier !in 1..3) {
                    throw PayloadEnvelopeCodecException("Invalid ReserveDeckTop tier: $tier")
                }
                KahrobaCommand.ReserveDeckTop(tier = tier, nowLogicalMs = reader.readLong())
            }
            TAG_PURCHASE_BOARD -> {
                val tier = reader.readByte().toInt() and 0xFF
                val slot = reader.readByte().toInt() and 0xFF
                if (tier !in 1..3 || slot !in 0..3) {
                    throw PayloadEnvelopeCodecException("Invalid PurchaseBoardCard coords: $tier/$slot")
                }
                KahrobaCommand.PurchaseBoardCard(tier = tier, slot = slot, nowLogicalMs = reader.readLong())
            }
            TAG_PURCHASE_RESERVED -> {
                val cardId = reader.readInt()
                if (cardId !in 1..90) {
                    throw PayloadEnvelopeCodecException("Invalid PurchaseReservedCard id: $cardId")
                }
                KahrobaCommand.PurchaseReservedCard(cardId = cardId, nowLogicalMs = reader.readLong())
            }
            TAG_DISCARD_TOKENS -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count !in 1..6) {
                    throw PayloadEnvelopeCodecException("Invalid DiscardTokens entries: $count")
                }
                val map = LinkedHashMap<KahrobaGem, Int>(count)
                repeat(count) {
                    val ord = reader.readByte().toInt() and 0xFF
                    val qty = reader.readByte().toInt() and 0xFF
                    val gem = KahrobaGem.fromOrdinalSafe(ord)
                        ?: throw PayloadEnvelopeCodecException("Invalid Kahroba gem ordinal: $ord")
                    if (qty !in 1..20) {
                        throw PayloadEnvelopeCodecException("Invalid DiscardTokens qty: $qty")
                    }
                    map[gem] = qty
                }
                KahrobaCommand.DiscardTokens(tokens = map, nowLogicalMs = reader.readLong())
            }
            TAG_SELECT_NOBLE -> {
                val nobleId = reader.readByte().toInt() and 0xFF
                if (nobleId !in 1..10) {
                    throw PayloadEnvelopeCodecException("Invalid SelectNoble id: $nobleId")
                }
                KahrobaCommand.SelectNoble(nobleId = nobleId, nowLogicalMs = reader.readLong())
            }
            TAG_SELECT_VARIANT -> {
                val ord = reader.readByte().toInt() and 0xFF
                val variant = KahrobaVariant.entries.getOrNull(ord)
                    ?: throw PayloadEnvelopeCodecException("Invalid Kahroba variant ordinal: $ord")
                KahrobaCommand.SelectVariant(variant = variant, nowLogicalMs = reader.readLong())
            }
            TAG_COMMIT_SEALED_DECKS -> {
                val dealer = com.example.governance.PlayerId(reader.readString())
                fun readByteList(max: Int): List<Int> {
                    val n = reader.readByte().toInt() and 0xFF
                    if (n > max) throw PayloadEnvelopeCodecException("Kahroba list too large: $n")
                    return List(n) { reader.readByte().toInt() and 0xFF }
                }
                val t1M = readByteList(4)
                val t2M = readByteList(4)
                val t3M = readByteList(4)
                val t1C = reader.readByte().toInt() and 0xFF
                val t2C = reader.readByte().toInt() and 0xFF
                val t3C = reader.readByte().toInt() and 0xFF
                val nobles = readByteList(10)
                val cities = readByteList(6)
                val commitHash = reader.readBytes()
                val sealedEnv = reader.readBytes()
                KahrobaCommand.CommitInitialSealedDecks(dealer, t1M, t2M, t3M, t1C, t2C, t3C, nobles, cities, commitHash, sealedEnv, reader.readLong())
            }
            TAG_REVEAL_DRAWN_CARD -> {
                val tier = reader.readByte().toInt() and 0xFF
                val slot = reader.readByte().toInt() and 0xFF
                val cardId = reader.readInt()
                if (tier !in 1..3 || slot !in 0..3 || cardId !in 1..90) {
                    throw PayloadEnvelopeCodecException("Invalid RevealDrawnCard payload")
                }
                KahrobaCommand.RevealDrawnCard(tier, slot, cardId, reader.readLong())
            }
            TAG_REVEAL_BLIND_RESERVE_SEALED -> {
                val tier = reader.readByte().toInt() and 0xFF
                val target = com.example.governance.PlayerId(reader.readString())
                val ct = reader.readBytes()
                if (tier !in 1..3 || ct.isEmpty()) throw PayloadEnvelopeCodecException("Invalid RevealBlindReserveSealed payload")
                KahrobaCommand.RevealBlindReserveSealed(tier, target, ct, reader.readLong())
            }
            TAG_VERIFY_FULL_DECK_REVEAL -> {
                fun readOrder(): List<Int> {
                    val n = reader.readByte().toInt() and 0xFF
                    if (n > 50) throw PayloadEnvelopeCodecException("Kahroba tier order too large: $n")
                    return List(n) { reader.readByte().toInt() and 0xFF }
                }
                val t1 = readOrder()
                val t2 = readOrder()
                val t3 = readOrder()
                val salt = reader.readBytes()
                KahrobaCommand.VerifyFullDeckReveal(t1, t2, t3, salt, reader.readLong())
            }
            else -> throw PayloadEnvelopeCodecException("Unknown Kahroba command tag: $tag")
        }
    }
}
