package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.IconKey
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

data class SharedSplitPayload(
    val memberSyncKey: String,
    val owedAmountCents: Long
)

data class SharedExpensePayload(
    val syncKey: String,
    val description: String,
    val totalAmountCents: Long,
    val paidByMemberSyncKey: String,
    val splitType: String,
    val categoryIconKey: String,
    val isSettlement: Boolean,
    val createdAtEpochMs: Long,
    val notes: String,
    val splits: List<SharedSplitPayload>
)

data class SharedMemberPayload(
    val syncKey: String,
    val name: String,
    val avatarColorKey: String
)

data class SharedTripPayload(
    val version: Int = 3,
    val shareToken: String,
    val groupName: String,
    val iconKey: String,
    val colorKey: String,
    val currencyCode: String,
    val sharedByName: String,
    val members: List<SharedMemberPayload>,
    val expenses: List<SharedExpensePayload>,
    val simplifyDebts: Boolean = true
)

sealed class InviteDecodeResult {
    data class Success(val payload: SharedTripPayload) : InviteDecodeResult()
    data class Error(val message: String) : InviteDecodeResult()
}

/**
 * Pure JVM codec that encodes a trip snapshot (members, expenses, splits, and sync tokens)
 * into a compact URL-safe Base64 token for zero-login invite links.
 */
object InviteLinkCodec {

    private const val MAGIC = 0x534D4731 // "SMG1"
    private const val FORMAT_VERSION_V1 = 1
    private const val FORMAT_VERSION_V2 = 2
    private const val FORMAT_VERSION_V3 = 3

    private const val V3_FRAME_RAW = 0x83
    private const val V3_FRAME_DEFLATE = 0xC3

    private const val INVITE_BASE_URL = "https://lofrancolabs.dev/o"
    private val secureRandom = SecureRandom()

    private val SHORT_LINK_REGEX = Regex(
        """https?://lofrancolabs\.dev/o/?\?(?:[^\s]*&)?(?:d=)?([A-Za-z0-9_-]{12,})"""
    )
    private val LEGACY_LINK_REGEX = Regex(
        """(?:oxtopus://join|https?://lofrancolabs\.dev/oxtopus/join|sharemigo://join|https?://sharemigo\.app/join)\?[^\s]*\bd=([A-Za-z0-9_-]+)"""
    )
    private val QUERY_D_REGEX = Regex("""(?:^|[?&])d=([A-Za-z0-9_-]+)""")
    private val TOKEN_REGEX = Regex("""^[A-Za-z0-9_-]{12,}$""")

    private val CURRENCY_CODES = listOf("EUR", "USD", "GBP", "CHF", "JPY")
    private val COLOR_NAMES = listOf("MINT", "SAND", "LILAC", "SKY", "CORAL")
    private val SPLIT_TYPES = listOf("EQUAL", "EXACT", "PERCENT", "SHARES")

    fun generateSecureShareToken(): String {
        val bytes = ByteArray(10)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun generateCompactSyncKey(): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun encodeToToken(payload: SharedTripPayload): String {
        val v3Body = encodeV3Body(payload)
        val deflatedBody = ByteArrayOutputStream().use { compOut ->
            val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
            DeflaterOutputStream(compOut, deflater).use { stream ->
                stream.write(v3Body)
            }
            deflater.end()
            compOut.toByteArray()
        }

        val framed = if (deflatedBody.size < v3Body.size) {
            ByteArray(1 + deflatedBody.size).apply {
                this[0] = V3_FRAME_DEFLATE.toByte()
                System.arraycopy(deflatedBody, 0, this, 1, deflatedBody.size)
            }
        } else {
            ByteArray(1 + v3Body.size).apply {
                this[0] = V3_FRAME_RAW.toByte()
                System.arraycopy(v3Body, 0, this, 1, v3Body.size)
            }
        }

        return Base64.getUrlEncoder().withoutPadding().encodeToString(framed)
    }

    fun buildInviteUrl(payload: SharedTripPayload): String {
        return "$INVITE_BASE_URL?${encodeToToken(payload)}"
    }

    fun buildDeepLink(payload: SharedTripPayload): String = buildInviteUrl(payload)

    fun buildShareMessage(payload: SharedTripPayload): String {
        val link = buildInviteUrl(payload)
        val inviter = payload.sharedByName.trim()
        val headline = if (!ProfileHelper.needsDisplayName(inviter)) {
            "$inviter invited you to the trip \"${payload.groupName}\" on Oxtopus!"
        } else {
            "Join the trip \"${payload.groupName}\" on Oxtopus!"
        }
        return buildString {
            appendLine(headline)
            appendLine("Tap this link to join and split expenses (if you don't have Oxtopus yet, you'll be prompted to install it and join automatically):")
            append(link)
        }
    }

    fun decodeFromAnyText(rawInput: String): InviteDecodeResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return InviteDecodeResult.Error("Paste an Oxtopus invite link first.")
        }

        val token = extractToken(trimmed)
            ?: return InviteDecodeResult.Error("Couldn't find a valid Oxtopus invite link.")

        return decodeToken(token)
    }

    private fun extractToken(input: String): String? {
        SHORT_LINK_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }
        LEGACY_LINK_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }
        QUERY_D_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }
        return if (TOKEN_REGEX.matches(input)) input else null
    }

    fun decodeToken(token: String): InviteDecodeResult {
        return try {
            val raw = Base64.getUrlDecoder().decode(token)
            if (raw.isEmpty()) {
                return InviteDecodeResult.Error("Invalid or incomplete Oxtopus invite link.")
            }

            val firstByte = raw[0].toInt() and 0xFF
            when (firstByte) {
                V3_FRAME_RAW -> decodeV3Body(raw.copyOfRange(1, raw.size))
                V3_FRAME_DEFLATE -> {
                    val inflater = Inflater(true)
                    val decompressed = try {
                        InflaterInputStream(ByteArrayInputStream(raw, 1, raw.size - 1), inflater).use {
                            it.readBytes()
                        }
                    } finally {
                        inflater.end()
                    }
                    decodeV3Body(decompressed)
                }
                else -> decodeLegacyV1V2(raw)
            }
        } catch (_: Exception) {
            InviteDecodeResult.Error("Invalid or incomplete Oxtopus invite link.")
        }
    }

    private fun encodeV3Body(payload: SharedTripPayload): ByteArray {
        val out = ByteArrayOutputStream()

        val currencyIdx = CURRENCY_CODES.indexOf(payload.currencyCode).let { if (it >= 0) it else 7 }
        val simplifyBit = if (payload.simplifyDebts) 1 else 0
        val isDefaultStyle = payload.iconKey == "PLANE" && payload.colorKey == "MINT"
        val styleBit = if (isDefaultStyle) 1 else 0
        val sharedByIsFirst = payload.members.isNotEmpty() && payload.sharedByName == payload.members[0].name
        val sharedByBit = if (sharedByIsFirst) 1 else 0

        val shareTokenEnc = encodeCompactId(payload.shareToken, compactRawLen = 10)
        val flags = (currencyIdx and 0x07) or
            ((simplifyBit and 0x01) shl 3) or
            ((styleBit and 0x01) shl 4) or
            ((sharedByBit and 0x01) shl 5) or
            ((shareTokenEnc.mode and 0x03) shl 6)

        out.write(flags)
        writeCompactIdBytes(out, shareTokenEnc)
        writeUtf(out, payload.groupName)

        if (currencyIdx == 7) {
            writeUtf(out, payload.currencyCode)
        }
        if (!isDefaultStyle) {
            writeUtf(out, payload.iconKey)
            writeUtf(out, payload.colorKey)
        }

        writeVarUInt(out, payload.members.size.toLong())
        val memberIndexBySyncKey = LinkedHashMap<String, Int>(payload.members.size)
        for ((idx, member) in payload.members.withIndex()) {
            memberIndexBySyncKey[member.syncKey] = idx
            val syncEnc = encodeCompactId(member.syncKey, compactRawLen = 8)
            val colorIdx = COLOR_NAMES.indexOf(member.avatarColorKey).let { if (it >= 0) it else 7 }
            val memberHeader = (syncEnc.mode and 0x03) or ((colorIdx and 0x07) shl 2)
            out.write(memberHeader)
            writeCompactIdBytes(out, syncEnc)
            if (colorIdx == 7) {
                writeUtf(out, member.avatarColorKey)
            }
            writeUtf(out, member.name)
        }

        if (!sharedByIsFirst) {
            val sharedByIdx = payload.members.indexOfFirst { it.name == payload.sharedByName }
            if (sharedByIdx >= 0) {
                writeVarUInt(out, sharedByIdx.toLong())
            } else {
                writeVarUInt(out, payload.members.size.toLong())
                writeUtf(out, payload.sharedByName)
            }
        }

        writeVarUInt(out, payload.expenses.size.toLong())
        for (expense in payload.expenses) {
            val splitIdx = SPLIT_TYPES.indexOf(expense.splitType)
            val hasCustomSplit = splitIdx < 0
            val splitBits = if (hasCustomSplit) 0 else splitIdx
            val settlementBit = if (expense.isSettlement) 1 else 0
            val hasNotes = expense.notes.isNotEmpty()
            val notesBit = if (hasNotes) 1 else 0
            val expSyncEnc = encodeCompactId(expense.syncKey, compactRawLen = 8)
            val wholeSeconds = expense.createdAtEpochMs >= 0L && expense.createdAtEpochMs % 1000L == 0L
            val secBit = if (wholeSeconds) 1 else 0
            val customSplitBit = if (hasCustomSplit) 1 else 0

            val expHeader = (splitBits and 0x03) or
                ((settlementBit and 0x01) shl 2) or
                ((notesBit and 0x01) shl 3) or
                ((expSyncEnc.mode and 0x03) shl 4) or
                ((secBit and 0x01) shl 6) or
                ((customSplitBit and 0x01) shl 7)
            out.write(expHeader)

            val iconIdx = IconKey.entries.indexOfFirst { it.name == expense.categoryIconKey }
            if (iconIdx in 0..254) {
                out.write(iconIdx)
            } else {
                out.write(255)
                writeUtf(out, expense.categoryIconKey)
            }
            if (hasCustomSplit) {
                writeUtf(out, expense.splitType)
            }

            writeCompactIdBytes(out, expSyncEnc)
            writeUtf(out, expense.description)
            writeVarUInt(out, expense.totalAmountCents)

            val payerIdx = memberIndexBySyncKey[expense.paidByMemberSyncKey]
            if (payerIdx != null) {
                writeVarUInt(out, payerIdx.toLong())
            } else {
                writeVarUInt(out, payload.members.size.toLong())
                writeUtf(out, expense.paidByMemberSyncKey)
            }

            val tsValue = if (wholeSeconds) expense.createdAtEpochMs / 1000L else expense.createdAtEpochMs
            writeVarUInt(out, tsValue)
            if (hasNotes) {
                writeUtf(out, expense.notes)
            }

            writeVarUInt(out, expense.splits.size.toLong())
            for (split in expense.splits) {
                val splitMemberIdx = memberIndexBySyncKey[split.memberSyncKey]
                if (splitMemberIdx != null) {
                    writeVarUInt(out, splitMemberIdx.toLong())
                } else {
                    writeVarUInt(out, payload.members.size.toLong())
                    writeUtf(out, split.memberSyncKey)
                }
                writeVarUInt(out, split.owedAmountCents)
            }
        }

        return out.toByteArray()
    }

    private fun decodeV3Body(bytes: ByteArray): InviteDecodeResult {
        val input = ByteArrayInputStream(bytes)
        val flags = readByteUnsigned(input)

        val currencyIdx = flags and 0x07
        val simplifyDebts = ((flags shr 3) and 0x01) == 1
        val isDefaultStyle = ((flags shr 4) and 0x01) == 1
        val sharedByIsFirst = ((flags shr 5) and 0x01) == 1
        val shareTokenMode = (flags shr 6) and 0x03

        val shareToken = readCompactId(input, shareTokenMode, compactRawLen = 10)
        val groupName = readUtf(input)
        val currencyCode = if (currencyIdx == 7) {
            readUtf(input)
        } else {
            CURRENCY_CODES.getOrNull(currencyIdx)
                ?: return InviteDecodeResult.Error("Corrupted currency in invite link.")
        }
        val iconKey = if (isDefaultStyle) "PLANE" else readUtf(input)
        val colorKey = if (isDefaultStyle) "MINT" else readUtf(input)

        val memberCountLong = readVarUInt(input)
        if (memberCountLong < 1L || memberCountLong > 500L) {
            return InviteDecodeResult.Error("Corrupted member list in invite link.")
        }
        val memberCount = memberCountLong.toInt()
        val members = List(memberCount) {
            val header = readByteUnsigned(input)
            val syncMode = header and 0x03
            val colorIdx = (header shr 2) and 0x07
            val syncKey = readCompactId(input, syncMode, compactRawLen = 8)
            val avatarColorKey = if (colorIdx == 7) {
                readUtf(input)
            } else {
                COLOR_NAMES.getOrNull(colorIdx)
                    ?: return InviteDecodeResult.Error("Corrupted member color in invite link.")
            }
            val name = readUtf(input)
            SharedMemberPayload(
                syncKey = syncKey,
                name = name,
                avatarColorKey = avatarColorKey
            )
        }

        val sharedByName = if (sharedByIsFirst) {
            members[0].name
        } else {
            val idx = readVarUInt(input).toInt()
            if (idx in 0 until memberCount) members[idx].name else readUtf(input)
        }

        val expenseCountLong = readVarUInt(input)
        if (expenseCountLong < 0L || expenseCountLong > 5000L) {
            return InviteDecodeResult.Error("Corrupted expense list in invite link.")
        }
        val expenseCount = expenseCountLong.toInt()
        val expenses = List(expenseCount) {
            val expHeader = readByteUnsigned(input)
            val splitIdx = expHeader and 0x03
            val isSettlement = ((expHeader shr 2) and 0x01) == 1
            val hasNotes = ((expHeader shr 3) and 0x01) == 1
            val expSyncMode = (expHeader shr 4) and 0x03
            val wholeSeconds = ((expHeader shr 6) and 0x01) == 1
            val hasCustomSplit = ((expHeader shr 7) and 0x01) == 1

            val iconIdx = readByteUnsigned(input)
            val categoryIconKey = if (iconIdx == 255) {
                readUtf(input)
            } else {
                IconKey.entries.getOrNull(iconIdx)?.name
                    ?: return InviteDecodeResult.Error("Corrupted expense icon in invite link.")
            }
            val splitType = if (hasCustomSplit) readUtf(input) else SPLIT_TYPES[splitIdx]
            val expSyncKey = readCompactId(input, expSyncMode, compactRawLen = 8)
            val description = readUtf(input)
            val totalAmountCents = readVarUInt(input)

            val payerIdx = readVarUInt(input).toInt()
            val paidBySyncKey = if (payerIdx in 0 until memberCount) {
                members[payerIdx].syncKey
            } else {
                readUtf(input)
            }

            val tsRaw = readVarUInt(input)
            val createdAtEpochMs = if (wholeSeconds) tsRaw * 1000L else tsRaw
            val notes = if (hasNotes) readUtf(input) else ""

            val splitCount = readVarUInt(input).toInt()
            if (splitCount < 0 || splitCount > 500) {
                return InviteDecodeResult.Error("Corrupted split list in invite link.")
            }
            val splits = List(splitCount) {
                val memberIdx = readVarUInt(input).toInt()
                val memberSyncKey = if (memberIdx in 0 until memberCount) {
                    members[memberIdx].syncKey
                } else {
                    readUtf(input)
                }
                val owedAmountCents = readVarUInt(input)
                SharedSplitPayload(
                    memberSyncKey = memberSyncKey,
                    owedAmountCents = owedAmountCents
                )
            }

            SharedExpensePayload(
                syncKey = expSyncKey,
                description = description,
                totalAmountCents = totalAmountCents,
                paidByMemberSyncKey = paidBySyncKey,
                splitType = splitType,
                categoryIconKey = categoryIconKey,
                isSettlement = isSettlement,
                createdAtEpochMs = createdAtEpochMs,
                notes = notes,
                splits = splits
            )
        }

        return InviteDecodeResult.Success(
            SharedTripPayload(
                version = FORMAT_VERSION_V3,
                shareToken = shareToken,
                groupName = groupName,
                iconKey = iconKey,
                colorKey = colorKey,
                currencyCode = currencyCode,
                sharedByName = sharedByName,
                members = members,
                expenses = expenses,
                simplifyDebts = simplifyDebts
            )
        )
    }

    private fun decodeLegacyV1V2(compressed: ByteArray): InviteDecodeResult {
        val decompressed = InflaterInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
        DataInputStream(ByteArrayInputStream(decompressed)).use { input ->
            val magic = input.readInt()
            if (magic != MAGIC) {
                return InviteDecodeResult.Error("This link is not a valid Oxtopus trip invite.")
            }
            val version = input.readUnsignedByte()
            if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION_V2) {
                return InviteDecodeResult.Error("This invite link requires a newer version of Oxtopus.")
            }

            val shareToken = input.readUTF()
            val groupName = input.readUTF()
            val iconKey = input.readUTF()
            val colorKey = input.readUTF()
            val currencyCode = input.readUTF()
            val sharedByName = input.readUTF()

            val memberCount = input.readInt()
            if (memberCount < 1 || memberCount > 500) {
                return InviteDecodeResult.Error("Corrupted member list in invite link.")
            }
            val members = List(memberCount) {
                SharedMemberPayload(
                    syncKey = input.readUTF(),
                    name = input.readUTF(),
                    avatarColorKey = input.readUTF()
                )
            }

            val expenseCount = input.readInt()
            if (expenseCount < 0 || expenseCount > 5000) {
                return InviteDecodeResult.Error("Corrupted expense list in invite link.")
            }
            val expenses = List(expenseCount) {
                val expSyncKey = input.readUTF()
                val description = input.readUTF()
                val totalAmountCents = input.readLong()
                val paidByMemberSyncKey = input.readUTF()
                val splitType = input.readUTF()
                val categoryIconKey = input.readUTF()
                val isSettlement = input.readBoolean()
                val createdAtEpochMs = input.readLong()
                val notes = input.readUTF()
                val splitCount = input.readInt()
                val splits = List(splitCount) {
                    SharedSplitPayload(
                        memberSyncKey = input.readUTF(),
                        owedAmountCents = input.readLong()
                    )
                }
                SharedExpensePayload(
                    syncKey = expSyncKey,
                    description = description,
                    totalAmountCents = totalAmountCents,
                    paidByMemberSyncKey = paidByMemberSyncKey,
                    splitType = splitType,
                    categoryIconKey = categoryIconKey,
                    isSettlement = isSettlement,
                    createdAtEpochMs = createdAtEpochMs,
                    notes = notes,
                    splits = splits
                )
            }

            val simplifyDebts = if (version >= FORMAT_VERSION_V2) {
                input.readBoolean()
            } else {
                true
            }

            return InviteDecodeResult.Success(
                SharedTripPayload(
                    version = version,
                    shareToken = shareToken,
                    groupName = groupName,
                    iconKey = iconKey,
                    colorKey = colorKey,
                    currencyCode = currencyCode,
                    sharedByName = sharedByName,
                    members = members,
                    expenses = expenses,
                    simplifyDebts = simplifyDebts
                )
            )
        }
    }

    private data class CompactIdEncoding(val mode: Int, val rawBytes: ByteArray)

    private fun encodeCompactId(value: String, compactRawLen: Int): CompactIdEncoding {
        try {
            val decoded = Base64.getUrlDecoder().decode(value)
            if (decoded.size == compactRawLen &&
                Base64.getUrlEncoder().withoutPadding().encodeToString(decoded) == value
            ) {
                return CompactIdEncoding(mode = 0, rawBytes = decoded)
            }
        } catch (_: IllegalArgumentException) {
            // Not compact base64
        }

        if (value.length == 36) {
            try {
                val uuid = UUID.fromString(value)
                if (uuid.toString() == value) {
                    val buf = ByteArray(16)
                    writeLongBigEndian(buf, 0, uuid.mostSignificantBits)
                    writeLongBigEndian(buf, 8, uuid.leastSignificantBits)
                    return CompactIdEncoding(mode = 1, rawBytes = buf)
                }
            } catch (_: IllegalArgumentException) {
                // Not canonical UUID
            }
        }

        return CompactIdEncoding(mode = 2, rawBytes = value.toByteArray(Charsets.UTF_8))
    }

    private fun writeCompactIdBytes(out: OutputStream, encoded: CompactIdEncoding) {
        if (encoded.mode == 2) {
            writeVarUInt(out, encoded.rawBytes.size.toLong())
        }
        out.write(encoded.rawBytes)
    }

    private fun readCompactId(input: InputStream, mode: Int, compactRawLen: Int): String {
        return when (mode) {
            0 -> {
                val bytes = readExactBytes(input, compactRawLen)
                Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
            }
            1 -> {
                val bytes = readExactBytes(input, 16)
                UUID(readLongBigEndian(bytes, 0), readLongBigEndian(bytes, 8)).toString()
            }
            2 -> {
                val len = readVarUInt(input).toInt()
                if (len < 0 || len > 1024) throw IllegalArgumentException("Invalid id length")
                String(readExactBytes(input, len), Charsets.UTF_8)
            }
            else -> throw IllegalArgumentException("Invalid compact id mode")
        }
    }

    private fun writeUtf(out: OutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeVarUInt(out, bytes.size.toLong())
        out.write(bytes)
    }

    private fun readUtf(input: InputStream): String {
        val len = readVarUInt(input).toInt()
        if (len < 0 || len > 16_384) throw IllegalArgumentException("Invalid string length")
        return String(readExactBytes(input, len), Charsets.UTF_8)
    }

    private fun writeVarUInt(out: OutputStream, value: Long) {
        var v = value
        while ((v ushr 7) != 0L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7FL).toInt())
    }

    private fun readVarUInt(input: InputStream): Long {
        var result = 0L
        var shift = 0
        while (shift < 64) {
            val b = readByteUnsigned(input)
            result = result or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        throw IllegalArgumentException("Varint overflow")
    }

    private fun readByteUnsigned(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw EOFException("Unexpected end of stream")
        return b
    }

    private fun readExactBytes(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read < 0) throw EOFException("Unexpected end of stream")
            offset += read
        }
        return buf
    }

    private fun writeLongBigEndian(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            buf[offset + i] = ((value ushr ((7 - i) * 8)) and 0xFFL).toByte()
        }
    }

    private fun readLongBigEndian(buf: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (buf[offset + i].toLong() and 0xFFL)
        }
        return result
    }
}
