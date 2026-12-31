package com.example.data.security

import android.content.Context
import com.example.security.IdentityKeyAlgorithm
import com.example.security.InMemoryPeerTrustStore
import com.example.security.PeerId
import com.example.security.PeerPublicIdentity
import com.example.security.PeerTrustRecord
import com.example.security.PeerTrustStore
import com.example.security.PeerVerificationStatus
import com.example.security.SasCode
import com.example.security.SecurityConstants
import com.example.security.TrustEvaluationResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.GeneralSecurityException

/**
 * Raised when the encrypted persistent peer trust store cannot be decrypted or parsed.
 * Callers must fail closed rather than silently resetting pinned peer keys.
 */
class PeerTrustStoreCorruptException(
    message: String,
    cause: Throwable? = null
) : SecurityException(message, cause)

/**
 * AEAD-encrypted persistent [PeerTrustStore] stored in `noBackupFilesDir` (excluded from cloud backup
 * and device transfer) so `VERIFIED` pins, `REJECTED` blocks, and `KEY_MISMATCH` records survive restarts.
 *
 * Uses Google Tink `Aead` (typically backed by `AndroidKeyStore`) with deterministic binary wire format
 * (`JBT1`, Big-Endian, schema v1) and domain-separated AAD.
 * Bounds unverified `SAS_PENDING` entries via LRU eviction (never evicting `VERIFIED`, `REJECTED`, or `KEY_MISMATCH`).
 */
class EncryptedFilePeerTrustStore(
    private val storageFile: File,
    private val masterKeyAlias: String = AndroidKeyStoreIdentityStore.DEFAULT_MASTER_KEY_ALIAS,
    private val masterAeadProvider: MasterKeyAeadProvider = AndroidKeyStoreMasterAeadProvider(),
    private val maxPendingRecords: Int = InMemoryPeerTrustStore.DEFAULT_MAX_PENDING_RECORDS
) : PeerTrustStore {

    constructor(
        context: Context,
        fileName: String = DEFAULT_FILE_NAME,
        masterKeyAlias: String = AndroidKeyStoreIdentityStore.DEFAULT_MASTER_KEY_ALIAS,
        masterAeadProvider: MasterKeyAeadProvider = AndroidKeyStoreMasterAeadProvider(),
        maxPendingRecords: Int = InMemoryPeerTrustStore.DEFAULT_MAX_PENDING_RECORDS
    ) : this(
        storageFile = File(context.applicationContext.noBackupFilesDir, fileName),
        masterKeyAlias = masterKeyAlias,
        masterAeadProvider = masterAeadProvider,
        maxPendingRecords = maxPendingRecords
    )

    private val delegate = InMemoryPeerTrustStore(maxPendingRecords = maxPendingRecords)

    @Volatile
    private var loaded: Boolean = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        if (storageFile.exists() && storageFile.length() > 0L) {
            val aead = masterAeadProvider.getOrCreateMasterAead(masterKeyAlias)
            val encrypted = storageFile.readBytes()
            val plaintext = try {
                aead.decrypt(encrypted, STORE_AAD)
            } catch (ex: GeneralSecurityException) {
                throw PeerTrustStoreCorruptException(
                    "Failed to authenticate/decrypt persistent PeerTrustStore '${storageFile.name}'",
                    ex
                )
            }
            val records = decodeRecords(plaintext)
            plaintext.fill(0)
            delegate.loadSnapshot(records)
        }
        loaded = true
    }

    @Synchronized
    private fun persistLocked() {
        val records = delegate.allRecords()
        val plaintext = encodeRecords(records)
        val aead = masterAeadProvider.getOrCreateMasterAead(masterKeyAlias)
        val ciphertext = aead.encrypt(plaintext, STORE_AAD)
        plaintext.fill(0)

        val parent = storageFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
        FileOutputStream(tmpFile).use { fos ->
            fos.write(ciphertext)
            fos.flush()
            fos.fd.sync()
        }
        if (!tmpFile.renameTo(storageFile)) {
            if (storageFile.exists() && !storageFile.delete()) {
                tmpFile.delete()
                throw IllegalStateException("Failed to replace persistent PeerTrustStore file '${storageFile.name}'")
            }
            if (!tmpFile.renameTo(storageFile)) {
                tmpFile.delete()
                throw IllegalStateException("Failed to commit persistent PeerTrustStore file '${storageFile.name}'")
            }
        }
    }

    @Synchronized
    override fun getRecord(peerId: PeerId): PeerTrustRecord? {
        ensureLoaded()
        return delegate.getRecord(peerId)
    }

    @Synchronized
    override fun getRecordByParticipantKey(participantKey: String): PeerTrustRecord? {
        ensureLoaded()
        return delegate.getRecordByParticipantKey(participantKey)
    }

    @Synchronized
    override fun allRecords(): List<PeerTrustRecord> {
        ensureLoaded()
        return delegate.allRecords()
    }

    @Synchronized
    override fun evaluateAndObservePeer(
        presentedIdentity: PeerPublicIdentity,
        participantKey: String?
    ): TrustEvaluationResult {
        ensureLoaded()
        val result = delegate.evaluateAndObservePeer(presentedIdentity, participantKey)
        persistLocked()
        return result
    }

    @Synchronized
    override fun markSasVerified(
        peerId: PeerId,
        sasCode: SasCode,
        nowLogicalMs: Long,
        participantKey: String?
    ): PeerTrustRecord {
        ensureLoaded()
        val record = delegate.markSasVerified(peerId, sasCode, nowLogicalMs, participantKey)
        persistLocked()
        return record
    }

    @Synchronized
    override fun markSasRejected(peerId: PeerId): PeerTrustRecord? {
        ensureLoaded()
        val record = delegate.markSasRejected(peerId)
        if (record != null) {
            persistLocked()
        }
        return record
    }

    @Synchronized
    override fun isVerified(peerId: PeerId): Boolean {
        ensureLoaded()
        return delegate.isVerified(peerId)
    }

    @Synchronized
    override fun isVerifiedForIdentity(identity: PeerPublicIdentity): Boolean {
        ensureLoaded()
        return delegate.isVerifiedForIdentity(identity)
    }

    companion object {
        const val DEFAULT_FILE_NAME: String = "jambazi_peer_trust_store.bin"
        private val MAGIC = byteArrayOf('J'.code.toByte(), 'B'.code.toByte(), 'T'.code.toByte(), '1'.code.toByte())
        private const val FORMAT_VERSION: Int = 1
        private val STORE_AAD: ByteArray = "JAMBAZI-PEER-TRUST-STORE-V1".toByteArray(Charsets.UTF_8)
        private const val MAX_RECORDS: Int = 4_096

        private fun encodeRecords(records: List<PeerTrustRecord>): ByteArray {
            val baos = ByteArrayOutputStream()
            DataOutputStream(baos).use { out ->
                out.write(MAGIC)
                out.writeShort(FORMAT_VERSION)
                out.writeInt(records.size)
                for (rec in records) {
                    writeUtf8(out, rec.peerId.value)
                    out.writeByte(rec.pinnedIdentity.algorithm.wireCode.toInt())
                    val keyBytes = rec.pinnedIdentity.publicKeyBytes
                    out.writeInt(keyBytes.size)
                    out.write(keyBytes)
                    out.writeByte(rec.status.ordinal)
                    writeNullableUtf8(out, rec.boundParticipantKey)
                    val ts = rec.verifiedAtLogicalMs
                    if (ts != null) {
                        out.writeBoolean(true)
                        out.writeLong(ts)
                    } else {
                        out.writeBoolean(false)
                    }
                    writeNullableUtf8(out, rec.lastSasNumericCode)
                }
            }
            return baos.toByteArray()
        }

        private fun decodeRecords(bytes: ByteArray): List<PeerTrustRecord> {
            val bais = ByteArrayInputStream(bytes)
            val input = DataInputStream(bais)
            return try {
                val magic = ByteArray(4)
                input.readFully(magic)
                if (!magic.contentEquals(MAGIC)) {
                    throw PeerTrustStoreCorruptException("Invalid PeerTrustStore magic header")
                }
                val version = input.readUnsignedShort()
                if (version != FORMAT_VERSION) {
                    throw PeerTrustStoreCorruptException("Unsupported PeerTrustStore version: $version")
                }
                val count = input.readInt()
                if (count < 0 || count > MAX_RECORDS) {
                    throw PeerTrustStoreCorruptException("Invalid PeerTrustStore record count: $count")
                }
                val list = ArrayList<PeerTrustRecord>(count)
                repeat(count) {
                    val peerId = PeerId(readUtf8(input, bais))
                    val algByte = input.readByte()
                    val alg = IdentityKeyAlgorithm.fromWireCode(algByte)
                        ?: throw PeerTrustStoreCorruptException("Unknown algorithm wire code: $algByte")
                    val keyLen = input.readInt()
                    if (keyLen <= 0 || keyLen > SecurityConstants.MAX_FRAME_SIZE_BYTES || keyLen > bais.available()) {
                        throw PeerTrustStoreCorruptException("Invalid public key length: $keyLen")
                    }
                    val keyBytes = ByteArray(keyLen)
                    input.readFully(keyBytes)
                    val identity = PeerPublicIdentity(peerId = peerId, algorithm = alg, publicKeyBytes = keyBytes)
                    val statusOrd = input.readUnsignedByte()
                    val status = PeerVerificationStatus.entries.getOrNull(statusOrd)
                        ?: throw PeerTrustStoreCorruptException("Unknown PeerVerificationStatus ordinal: $statusOrd")
                    val boundParticipantKey = if (input.readBoolean()) readUtf8(input, bais) else null
                    val verifiedAt = if (input.readBoolean()) input.readLong() else null
                    val lastSas = if (input.readBoolean()) readUtf8(input, bais) else null
                    list += PeerTrustRecord(
                        peerId = peerId,
                        pinnedIdentity = identity,
                        status = status,
                        boundParticipantKey = boundParticipantKey,
                        verifiedAtLogicalMs = verifiedAt,
                        lastSasNumericCode = lastSas
                    )
                }
                if (bais.available() != 0) {
                    throw PeerTrustStoreCorruptException("Trailing bytes (${bais.available()}) in PeerTrustStore")
                }
                list
            } catch (ex: PeerTrustStoreCorruptException) {
                throw ex
            } catch (ex: EOFException) {
                throw PeerTrustStoreCorruptException("Truncated PeerTrustStore payload", ex)
            } catch (ex: IllegalArgumentException) {
                throw PeerTrustStoreCorruptException("Malformed PeerTrustStore entry: ${ex.message}", ex)
            }
        }

        private fun writeUtf8(out: DataOutputStream, value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            out.writeInt(bytes.size)
            out.write(bytes)
        }

        private fun writeNullableUtf8(out: DataOutputStream, value: String?) {
            if (value == null) {
                out.writeBoolean(false)
            } else {
                out.writeBoolean(true)
                writeUtf8(out, value)
            }
        }

        private fun readUtf8(input: DataInputStream, bais: ByteArrayInputStream): String {
            val len = input.readInt()
            if (len < 0 || len > SecurityConstants.MAX_ID_LENGTH_BYTES || len > bais.available()) {
                throw PeerTrustStoreCorruptException("Invalid UTF-8 field length: $len")
            }
            val buf = ByteArray(len)
            input.readFully(buf)
            return try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(buf))
                    .toString()
            } catch (ex: CharacterCodingException) {
                throw PeerTrustStoreCorruptException("Invalid UTF-8 bytes in PeerTrustStore", ex)
            }
        }
    }
}
