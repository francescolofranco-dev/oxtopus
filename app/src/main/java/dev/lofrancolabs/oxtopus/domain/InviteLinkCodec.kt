package dev.lofrancolabs.oxtopus.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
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
    val version: Int = 2,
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
 * into a compressed URL-safe Base64 token for zero-login invite links.
 */
object InviteLinkCodec {

    private const val MAGIC = 0x534D4731 // "SMG1"
    private const val FORMAT_VERSION_V1 = 1
    private const val FORMAT_VERSION = 2
    private const val INVITE_BASE_URL = "https://lofrancolabs.dev/oxtopus/join"
    private val secureRandom = SecureRandom()

    private val LINK_REGEX = Regex(
        """(?:oxtopus://join|https?://lofrancolabs\.dev/oxtopus/join|sharemigo://join|https?://sharemigo\.app/join)\?[^\s]*\bd=([A-Za-z0-9_-]+)"""
    )
    private val TOKEN_REGEX = Regex("""^[A-Za-z0-9_-]{12,}$""")

    fun generateSecureShareToken(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun encodeToToken(payload: SharedTripPayload): String {
        val rawBytes = ByteArrayOutputStream().use { rawOut ->
            DataOutputStream(rawOut).use { out ->
                out.writeInt(MAGIC)
                out.writeByte(FORMAT_VERSION)
                out.writeUTF(payload.shareToken)
                out.writeUTF(payload.groupName)
                out.writeUTF(payload.iconKey)
                out.writeUTF(payload.colorKey)
                out.writeUTF(payload.currencyCode)
                out.writeUTF(payload.sharedByName)

                out.writeInt(payload.members.size)
                for (member in payload.members) {
                    out.writeUTF(member.syncKey)
                    out.writeUTF(member.name)
                    out.writeUTF(member.avatarColorKey)
                }

                out.writeInt(payload.expenses.size)
                for (expense in payload.expenses) {
                    out.writeUTF(expense.syncKey)
                    out.writeUTF(expense.description)
                    out.writeLong(expense.totalAmountCents)
                    out.writeUTF(expense.paidByMemberSyncKey)
                    out.writeUTF(expense.splitType)
                    out.writeUTF(expense.categoryIconKey)
                    out.writeBoolean(expense.isSettlement)
                    out.writeLong(expense.createdAtEpochMs)
                    out.writeUTF(expense.notes)

                    out.writeInt(expense.splits.size)
                    for (split in expense.splits) {
                        out.writeUTF(split.memberSyncKey)
                        out.writeLong(split.owedAmountCents)
                    }
                }
                out.writeBoolean(payload.simplifyDebts)
                out.flush()
            }
            rawOut.toByteArray()
        }

        val compressed = ByteArrayOutputStream().use { compOut ->
            DeflaterOutputStream(compOut, Deflater(Deflater.BEST_COMPRESSION)).use { deflater ->
                deflater.write(rawBytes)
            }
            compOut.toByteArray()
        }

        return Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
    }

    fun buildInviteUrl(payload: SharedTripPayload): String {
        return "$INVITE_BASE_URL?d=${encodeToToken(payload)}"
    }

    fun buildDeepLink(payload: SharedTripPayload): String = buildInviteUrl(payload)

    fun buildShareMessage(payload: SharedTripPayload): String {
        val link = buildInviteUrl(payload)
        return buildString {
            appendLine("Join \"${payload.groupName}\" on Oxtopus!")
            appendLine("Tap this link to join the trip (if you don't have Oxtopus yet, you'll be prompted to install it and join automatically):")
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
        LINK_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }

        // Handle generic query param `?d=...` or `&d=...`
        val queryMatch = Regex("""[?&]d=([A-Za-z0-9_-]+)""").find(input)
        if (queryMatch != null) return queryMatch.groupValues[1]

        // Accept raw token pasted directly
        return if (TOKEN_REGEX.matches(input)) input else null
    }

    fun decodeToken(token: String): InviteDecodeResult {
        return try {
            val compressed = Base64.getUrlDecoder().decode(token)
            val decompressed = InflaterInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
            DataInputStream(ByteArrayInputStream(decompressed)).use { input ->
                val magic = input.readInt()
                if (magic != MAGIC) {
                    return InviteDecodeResult.Error("This link is not a valid Oxtopus trip invite.")
                }
                val version = input.readUnsignedByte()
                if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION) {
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

                val simplifyDebts = if (version >= FORMAT_VERSION) {
                    input.readBoolean()
                } else {
                    true
                }

                InviteDecodeResult.Success(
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
        } catch (_: Exception) {
            InviteDecodeResult.Error("Invalid or incomplete Oxtopus invite link.")
        }
    }
}
