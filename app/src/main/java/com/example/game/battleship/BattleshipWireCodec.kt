package com.example.game.battleship

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.raft.model.PayloadEnvelopeCodecException

/**
 * فرمان‌های قطعی ماشین وضعیت و شبکه محلی بازی «نبرد دریایی».
 */
sealed interface BattleshipCommand {
    data class SubmitPlacement(
        val ships: List<PlacedShip>,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class FireShot(
        val row: Int,
        val col: Int,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class FireSalvo(
        val targets: List<GridCell>,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class UseSonar(
        val centerRow: Int,
        val centerCol: Int,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class Resign(val nowLogicalMs: Long = 0L) : BattleshipCommand

    data class SelectVariant(
        val variant: BattleshipVariant,
        val noAdjacentShips: Boolean = true
    ) : BattleshipCommand

    data class CommitPlacement(
        val commitmentHash: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is CommitPlacement) return false
            return commitmentHash.contentEquals(other.commitmentHash) && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int = 31 * commitmentHash.contentHashCode() + nowLogicalMs.hashCode()
    }

    data class RespondShot(
        val outcomes: List<ShotOutcomeEntry>,
        val sunkShips: List<PlacedShip> = emptyList(),
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class RespondSonar(
        val detectedShipCells: Int,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand

    data class RevealFleet(
        val ships: List<PlacedShip>,
        val salt: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : BattleshipCommand {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is RevealFleet) return false
            return ships == other.ships && salt.contentEquals(other.salt) && nowLogicalMs == other.nowLogicalMs
        }
        override fun hashCode(): Int {
            var r = ships.hashCode()
            r = 31 * r + salt.contentHashCode()
            r = 31 * r + nowLogicalMs.hashCode()
            return r
        }
    }
}

/**
 * کدگذار باینری فشرده Big-Endian با هدر جادویی `JBBS` برای همگام‌سازی بازی «نبرد دریایی» روی شبکه محلی.
 *
 * قالب: `[4B MAGIC='JBBS'][4B schemaVersion=1][1B tag][payload...]`
 */
object BattleshipWireCodec : GameCommandCodec<BattleshipCommand> {

    override val gameId: String = BattleshipConstants.GAME_ID
    const val MAGIC: Int = 0x4A424253 // "JBBS"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 9
    const val MAX_PAYLOAD_BYTES: Int = 1_024

    private const val TAG_SUBMIT_PLACEMENT: Byte = 1
    private const val TAG_FIRE_SHOT: Byte = 2
    private const val TAG_FIRE_SALVO: Byte = 3
    private const val TAG_USE_SONAR: Byte = 4
    private const val TAG_RESIGN: Byte = 5
    private const val TAG_SELECT_VARIANT: Byte = 6
    private const val TAG_COMMIT_PLACEMENT: Byte = 7
    private const val TAG_RESPOND_SHOT: Byte = 8
    private const val TAG_RESPOND_SONAR: Byte = 9
    private const val TAG_REVEAL_FLEET: Byte = 10

    override fun encodePayload(command: BattleshipCommand): ByteArray {
        val writer = GameBinaryWriter()
        writer.writeInt(MAGIC)
        writer.writeInt(schemaVersion)

        when (command) {
            is BattleshipCommand.SubmitPlacement -> {
                if (command.ships.size > 12) {
                    throw PayloadEnvelopeCodecException("Too many Battleship ships: ${command.ships.size}")
                }
                writer.writeByte(TAG_SUBMIT_PLACEMENT)
                writer.writeByte(command.ships.size.toByte())
                for (ship in command.ships) {
                    validateCoord(ship.row, "ship.row")
                    validateCoord(ship.col, "ship.col")
                    writer.writeByte(ship.id.toByte())
                    writer.writeByte(ship.type.ordinal.toByte())
                    writer.writeByte(ship.row.toByte())
                    writer.writeByte(ship.col.toByte())
                    writer.writeByte(ship.orientation.ordinal.toByte())
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.FireShot -> {
                validateCoord(command.row, "row")
                validateCoord(command.col, "col")
                writer.writeByte(TAG_FIRE_SHOT)
                writer.writeByte(command.row.toByte())
                writer.writeByte(command.col.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.FireSalvo -> {
                if (command.targets.size > 10) {
                    throw PayloadEnvelopeCodecException("Too many salvo targets: ${command.targets.size}")
                }
                writer.writeByte(TAG_FIRE_SALVO)
                writer.writeByte(command.targets.size.toByte())
                for (cell in command.targets) {
                    validateCoord(cell.row, "salvo.row")
                    validateCoord(cell.col, "salvo.col")
                    writer.writeByte(cell.row.toByte())
                    writer.writeByte(cell.col.toByte())
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.UseSonar -> {
                validateCoord(command.centerRow, "centerRow")
                validateCoord(command.centerCol, "centerCol")
                writer.writeByte(TAG_USE_SONAR)
                writer.writeByte(command.centerRow.toByte())
                writer.writeByte(command.centerCol.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.Resign -> {
                writer.writeByte(TAG_RESIGN)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.SelectVariant -> {
                writer.writeByte(TAG_SELECT_VARIANT)
                writer.writeByte(command.variant.ordinal.toByte())
                writer.writeBoolean(command.noAdjacentShips)
            }
            is BattleshipCommand.CommitPlacement -> {
                if (command.commitmentHash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid Battleship commitmentHash size: ${command.commitmentHash.size}")
                }
                writer.writeByte(TAG_COMMIT_PLACEMENT)
                writer.writeBytes(command.commitmentHash)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.RespondShot -> {
                if (command.outcomes.isEmpty() || command.outcomes.size > 10 || command.sunkShips.size > 10) {
                    throw PayloadEnvelopeCodecException("Invalid RespondShot counts")
                }
                writer.writeByte(TAG_RESPOND_SHOT)
                writer.writeByte(command.outcomes.size.toByte())
                for (entry in command.outcomes) {
                    validateCoord(entry.cell.row, "resp.row")
                    validateCoord(entry.cell.col, "resp.col")
                    writer.writeByte(entry.cell.row.toByte())
                    writer.writeByte(entry.cell.col.toByte())
                    writer.writeByte(entry.outcome.ordinal.toByte())
                    writer.writeByte((entry.sunkShipType?.ordinal ?: 0xFF).toByte())
                }
                writer.writeByte(command.sunkShips.size.toByte())
                for (ship in command.sunkShips) {
                    validateCoord(ship.row, "sunk.row")
                    validateCoord(ship.col, "sunk.col")
                    writer.writeByte(ship.id.toByte())
                    writer.writeByte(ship.type.ordinal.toByte())
                    writer.writeByte(ship.row.toByte())
                    writer.writeByte(ship.col.toByte())
                    writer.writeByte(ship.orientation.ordinal.toByte())
                }
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.RespondSonar -> {
                if (command.detectedShipCells !in 0..9) {
                    throw PayloadEnvelopeCodecException("Invalid sonar cell count: ${command.detectedShipCells}")
                }
                writer.writeByte(TAG_RESPOND_SONAR)
                writer.writeByte(command.detectedShipCells.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is BattleshipCommand.RevealFleet -> {
                if (command.ships.size > 12) {
                    throw PayloadEnvelopeCodecException("Too many Battleship ships in RevealFleet: ${command.ships.size}")
                }
                if (command.salt.size !in com.example.game.core.HiddenStateCommitHelper.MIN_SALT_BYTES..com.example.game.core.HiddenStateCommitHelper.MAX_SALT_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid RevealFleet salt size: ${command.salt.size}")
                }
                writer.writeByte(TAG_REVEAL_FLEET)
                writer.writeByte(command.ships.size.toByte())
                for (ship in command.ships) {
                    validateCoord(ship.row, "rev.row")
                    validateCoord(ship.col, "rev.col")
                    writer.writeByte(ship.id.toByte())
                    writer.writeByte(ship.type.ordinal.toByte())
                    writer.writeByte(ship.row.toByte())
                    writer.writeByte(ship.col.toByte())
                    writer.writeByte(ship.orientation.ordinal.toByte())
                }
                writer.writeBytes(command.salt)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        return writer.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): BattleshipCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException(
                "Invalid Battleship payload size: ${bytes.size} (expected $MIN_PAYLOAD_BYTES..$MAX_PAYLOAD_BYTES)"
            )
        }
        val reader = GameBinaryReader(bytes)
        val magic = reader.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid Battleship magic: 0x${magic.toString(16)}")
        }
        val version = reader.readInt()
        if (version != schemaVersion) {
            throw PayloadEnvelopeCodecException(
                "Unsupported Battleship schema version: $version (expected $schemaVersion)"
            )
        }

        val command = when (val tag = reader.readByte()) {
            TAG_SUBMIT_PLACEMENT -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count > 12) {
                    throw PayloadEnvelopeCodecException("Too many ships in SubmitPlacement: $count")
                }
                val ships = List(count) {
                    val id = reader.readByte().toInt() and 0xFF
                    val typeOrd = reader.readByte().toInt() and 0xFF
                    val row = reader.readByte().toInt() and 0xFF
                    val col = reader.readByte().toInt() and 0xFF
                    val orientOrd = reader.readByte().toInt() and 0xFF
                    val type = BattleshipShipType.entries.getOrNull(typeOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship type ordinal: $typeOrd")
                    val orientation = ShipOrientation.entries.getOrNull(orientOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship orientation ordinal: $orientOrd")
                    validateCoord(row, "ship.row")
                    validateCoord(col, "ship.col")
                    PlacedShip(id, type, row, col, orientation)
                }
                val nowMs = readNonNegativeLong(reader)
                BattleshipCommand.SubmitPlacement(ships, nowMs)
            }
            TAG_FIRE_SHOT -> {
                val row = reader.readByte().toInt() and 0xFF
                val col = reader.readByte().toInt() and 0xFF
                validateCoord(row, "row")
                validateCoord(col, "col")
                val nowMs = readNonNegativeLong(reader)
                BattleshipCommand.FireShot(row, col, nowMs)
            }
            TAG_FIRE_SALVO -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count > 10) {
                    throw PayloadEnvelopeCodecException("Too many salvo targets: $count")
                }
                val targets = List(count) {
                    val r = reader.readByte().toInt() and 0xFF
                    val c = reader.readByte().toInt() and 0xFF
                    validateCoord(r, "salvo.row")
                    validateCoord(c, "salvo.col")
                    GridCell(r, c)
                }
                val nowMs = readNonNegativeLong(reader)
                BattleshipCommand.FireSalvo(targets, nowMs)
            }
            TAG_USE_SONAR -> {
                val row = reader.readByte().toInt() and 0xFF
                val col = reader.readByte().toInt() and 0xFF
                validateCoord(row, "centerRow")
                validateCoord(col, "centerCol")
                val nowMs = readNonNegativeLong(reader)
                BattleshipCommand.UseSonar(row, col, nowMs)
            }
            TAG_RESIGN -> BattleshipCommand.Resign(readNonNegativeLong(reader))
            TAG_SELECT_VARIANT -> {
                val ord = reader.readByte().toInt() and 0xFF
                val variant = BattleshipVariant.entries.getOrNull(ord)
                    ?: throw PayloadEnvelopeCodecException("Unknown BattleshipVariant ordinal: $ord")
                val noAdj = reader.readBoolean()
                BattleshipCommand.SelectVariant(variant, noAdj)
            }
            TAG_COMMIT_PLACEMENT -> {
                val hash = reader.readBytes()
                if (hash.size != com.example.game.core.HiddenStateCommitHelper.HASH_SIZE_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid Battleship commitmentHash size: ${hash.size}")
                }
                BattleshipCommand.CommitPlacement(hash, readNonNegativeLong(reader))
            }
            TAG_RESPOND_SHOT -> {
                val oCount = reader.readByte().toInt() and 0xFF
                if (oCount !in 1..10) throw PayloadEnvelopeCodecException("Invalid RespondShot outcome count: $oCount")
                val outcomes = List(oCount) {
                    val r = reader.readByte().toInt() and 0xFF
                    val c = reader.readByte().toInt() and 0xFF
                    validateCoord(r, "resp.row")
                    validateCoord(c, "resp.col")
                    val outOrd = reader.readByte().toInt() and 0xFF
                    val out = BattleshipShotOutcome.entries.getOrNull(outOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown shot outcome ordinal: $outOrd")
                    val sunkOrd = reader.readByte().toInt() and 0xFF
                    val sunkType = if (sunkOrd == 0xFF) null else {
                        BattleshipShipType.entries.getOrNull(sunkOrd)
                            ?: throw PayloadEnvelopeCodecException("Unknown sunk ship type ordinal: $sunkOrd")
                    }
                    ShotOutcomeEntry(GridCell(r, c), out, sunkType)
                }
                val sCount = reader.readByte().toInt() and 0xFF
                if (sCount > 10) throw PayloadEnvelopeCodecException("Too many sunk ships: $sCount")
                val sunkShips = List(sCount) {
                    val id = reader.readByte().toInt() and 0xFF
                    val typeOrd = reader.readByte().toInt() and 0xFF
                    val row = reader.readByte().toInt() and 0xFF
                    val col = reader.readByte().toInt() and 0xFF
                    val orientOrd = reader.readByte().toInt() and 0xFF
                    val type = BattleshipShipType.entries.getOrNull(typeOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship type ordinal: $typeOrd")
                    val orientation = ShipOrientation.entries.getOrNull(orientOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship orientation ordinal: $orientOrd")
                    validateCoord(row, "sunk.row")
                    validateCoord(col, "sunk.col")
                    PlacedShip(id, type, row, col, orientation)
                }
                BattleshipCommand.RespondShot(outcomes, sunkShips, readNonNegativeLong(reader))
            }
            TAG_RESPOND_SONAR -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count !in 0..9) throw PayloadEnvelopeCodecException("Invalid sonar cell count: $count")
                BattleshipCommand.RespondSonar(count, readNonNegativeLong(reader))
            }
            TAG_REVEAL_FLEET -> {
                val count = reader.readByte().toInt() and 0xFF
                if (count > 12) throw PayloadEnvelopeCodecException("Too many ships in RevealFleet: $count")
                val ships = List(count) {
                    val id = reader.readByte().toInt() and 0xFF
                    val typeOrd = reader.readByte().toInt() and 0xFF
                    val row = reader.readByte().toInt() and 0xFF
                    val col = reader.readByte().toInt() and 0xFF
                    val orientOrd = reader.readByte().toInt() and 0xFF
                    val type = BattleshipShipType.entries.getOrNull(typeOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship type ordinal: $typeOrd")
                    val orientation = ShipOrientation.entries.getOrNull(orientOrd)
                        ?: throw PayloadEnvelopeCodecException("Unknown ship orientation ordinal: $orientOrd")
                    validateCoord(row, "rev.row")
                    validateCoord(col, "rev.col")
                    PlacedShip(id, type, row, col, orientation)
                }
                val salt = reader.readBytes()
                if (salt.size !in com.example.game.core.HiddenStateCommitHelper.MIN_SALT_BYTES..com.example.game.core.HiddenStateCommitHelper.MAX_SALT_BYTES) {
                    throw PayloadEnvelopeCodecException("Invalid RevealFleet salt size: ${salt.size}")
                }
                BattleshipCommand.RevealFleet(ships, salt, readNonNegativeLong(reader))
            }
            else -> throw PayloadEnvelopeCodecException("Unknown Battleship command tag: $tag")
        }

        if (reader.hasRemaining()) {
            throw PayloadEnvelopeCodecException(
                "Trailing ${reader.remaining()} bytes in Battleship command payload"
            )
        }
        return command
    }

    private fun readNonNegativeLong(reader: GameBinaryReader): Long {
        val v = reader.readLong()
        if (v < 0L) throw PayloadEnvelopeCodecException("Negative long in Battleship payload: $v")
        return v
    }

    private fun validateCoord(value: Int, name: String) {
        if (value !in 0..9) {
            throw PayloadEnvelopeCodecException("Battleship coordinate '$name' out of range: $value")
        }
    }
}
