import Foundation
import Security
import zlib

public struct SharedSplitPayload: Equatable, Codable, Sendable {
    public let memberSyncKey: String
    public let owedAmountCents: Int64

    public init(memberSyncKey: String, owedAmountCents: Int64) {
        self.memberSyncKey = memberSyncKey
        self.owedAmountCents = owedAmountCents
    }
}

public struct SharedExpensePayload: Equatable, Codable, Sendable {
    public let syncKey: String
    public let description: String
    public let totalAmountCents: Int64
    public let paidByMemberSyncKey: String
    public let splitType: String
    public let categoryIconKey: String
    public let isSettlement: Bool
    public let createdAtEpochMs: Int64
    public let notes: String
    public let splits: [SharedSplitPayload]

    public init(
        syncKey: String,
        description: String,
        totalAmountCents: Int64,
        paidByMemberSyncKey: String,
        splitType: String,
        categoryIconKey: String,
        isSettlement: Bool,
        createdAtEpochMs: Int64,
        notes: String,
        splits: [SharedSplitPayload]
    ) {
        self.syncKey = syncKey
        self.description = description
        self.totalAmountCents = totalAmountCents
        self.paidByMemberSyncKey = paidByMemberSyncKey
        self.splitType = splitType
        self.categoryIconKey = categoryIconKey
        self.isSettlement = isSettlement
        self.createdAtEpochMs = createdAtEpochMs
        self.notes = notes
        self.splits = splits
    }
}

public struct SharedMemberPayload: Equatable, Codable, Sendable {
    public let syncKey: String
    public let name: String
    public let avatarColorKey: String

    public init(syncKey: String, name: String, avatarColorKey: String) {
        self.syncKey = syncKey
        self.name = name
        self.avatarColorKey = avatarColorKey
    }
}

public struct SharedTripPayload: Equatable, Codable, Sendable {
    public let version: Int
    public let shareToken: String
    public let groupName: String
    public let iconKey: String
    public let colorKey: String
    public let currencyCode: String
    public let sharedByName: String
    public let members: [SharedMemberPayload]
    public let expenses: [SharedExpensePayload]
    public let simplifyDebts: Bool

    public init(
        version: Int = 3,
        shareToken: String,
        groupName: String,
        iconKey: String,
        colorKey: String,
        currencyCode: String,
        sharedByName: String,
        members: [SharedMemberPayload],
        expenses: [SharedExpensePayload],
        simplifyDebts: Bool = true
    ) {
        self.version = version
        self.shareToken = shareToken
        self.groupName = groupName
        self.iconKey = iconKey
        self.colorKey = colorKey
        self.currencyCode = currencyCode
        self.sharedByName = sharedByName
        self.members = members
        self.expenses = expenses
        self.simplifyDebts = simplifyDebts
    }
}

public enum InviteDecodeResult: Equatable, Sendable {
    case success(SharedTripPayload)
    case error(String)
}

public enum InviteLinkCodec {

    private static let magic: UInt32 = 0x534D4731 // "SMG1"
    private static let formatVersionV1 = 1
    private static let formatVersionV2 = 2
    private static let formatVersionV3 = 3

    private static let v3FrameRaw: UInt8 = 0x83
    private static let v3FrameDeflate: UInt8 = 0xC3

    private static let inviteBaseURL = "https://lofrancolabs.dev/o"

    private static let currencyCodes = ["EUR", "USD", "GBP", "CHF", "JPY"]
    private static let colorNames = ["MINT", "SAND", "LILAC", "SKY", "CORAL"]
    private static let splitTypes = ["EQUAL", "EXACT", "PERCENT", "SHARES"]

    public static func generateSecureShareToken() -> String {
        randomBase64Url(byteCount: 10)
    }

    public static func generateCompactSyncKey() -> String {
        randomBase64Url(byteCount: 8)
    }

    public static func encodeToToken(_ payload: SharedTripPayload) -> String {
        let v3Body = encodeV3Body(payload)
        let framed: Data
        if let deflated = deflateRaw(v3Body), deflated.count < v3Body.count {
            var data = Data([v3FrameDeflate])
            data.append(deflated)
            framed = data
        } else {
            var data = Data([v3FrameRaw])
            data.append(v3Body)
            framed = data
        }
        return base64UrlEncode(framed)
    }

    public static func buildInviteUrl(_ payload: SharedTripPayload) -> String {
        "\(inviteBaseURL)?\(encodeToToken(payload))"
    }

    public static func buildDeepLink(_ payload: SharedTripPayload) -> String {
        buildInviteUrl(payload)
    }

    public static func buildShareMessage(_ payload: SharedTripPayload) -> String {
        let link = buildInviteUrl(payload)
        let inviter = payload.sharedByName.trimmingCharacters(in: .whitespacesAndNewlines)
        let headline = if !ProfileHelper.needsDisplayName(inviter) {
            "\(inviter) invited you to the trip \"\(payload.groupName)\" on Oxtopus!"
        } else {
            "Join the trip \"\(payload.groupName)\" on Oxtopus!"
        }
        return "\(headline)\nTap this link to join and split expenses (if you don't have Oxtopus yet, you'll be prompted to install it and join automatically):\n\(link)"
    }

    public static func decodeFromAnyText(_ rawInput: String) -> InviteDecodeResult {
        let trimmed = rawInput.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            return .error("Paste an Oxtopus invite link first.")
        }
        guard let token = extractToken(trimmed) else {
            return .error("Couldn't find a valid Oxtopus invite link.")
        }
        return decodeToken(token)
    }

    private static func extractToken(_ input: String) -> String? {
        let patterns = [
            #"https?://lofrancolabs\.dev/o/?\?(?:[^\s]*&)?(?:d=)?([A-Za-z0-9_-]{12,})"#,
            #"(?:oxtopus://join|https?://lofrancolabs\.dev/oxtopus/join|sharemigo://join|https?://sharemigo\.app/join)\?[^\s]*\bd=([A-Za-z0-9_-]+)"#,
            #"(?:^|[?&])d=([A-Za-z0-9_-]+)"#
        ]
        for pattern in patterns {
            if let match = firstCapture(pattern: pattern, in: input) {
                return match
            }
        }
        if let regex = try? NSRegularExpression(pattern: #"^[A-Za-z0-9_-]{12,}$"#) {
            let range = NSRange(input.startIndex..<input.endIndex, in: input)
            if regex.firstMatch(in: input, range: range) != nil {
                return input
            }
        }
        return nil
    }

    private static func firstCapture(pattern: String, in text: String) -> String? {
        guard let regex = try? NSRegularExpression(pattern: pattern) else { return nil }
        let range = NSRange(text.startIndex..<text.endIndex, in: text)
        guard let match = regex.firstMatch(in: text, range: range),
              match.numberOfRanges > 1,
              let captureRange = Range(match.range(at: 1), in: text) else {
            return nil
        }
        return String(text[captureRange])
    }

    public static func decodeToken(_ token: String) -> InviteDecodeResult {
        guard let raw = base64UrlDecode(token), !raw.isEmpty else {
            return .error("Invalid or incomplete Oxtopus invite link.")
        }

        do {
            let firstByte = raw[0]
            switch firstByte {
            case v3FrameRaw:
                return try decodeV3Body(Data(raw.dropFirst()))
            case v3FrameDeflate:
                guard let decompressed = inflateRaw(Data(raw.dropFirst())) else {
                    return .error("Invalid or incomplete Oxtopus invite link.")
                }
                return try decodeV3Body(decompressed)
            default:
                return try decodeLegacyV1V2(raw)
            }
        } catch {
            return .error("Invalid or incomplete Oxtopus invite link.")
        }
    }

    // MARK: - V3 Encoding

    private static func encodeV3Body(_ payload: SharedTripPayload) -> Data {
        var out = Data()

        let currencyIdx = currencyCodes.firstIndex(of: payload.currencyCode) ?? 7
        let simplifyBit = payload.simplifyDebts ? 1 : 0
        let isDefaultStyle = payload.iconKey == "PLANE" && payload.colorKey == "MINT"
        let styleBit = isDefaultStyle ? 1 : 0
        let sharedByIsFirst = !payload.members.isEmpty && payload.sharedByName == payload.members[0].name
        let sharedByBit = sharedByIsFirst ? 1 : 0

        let shareTokenEnc = encodeCompactId(payload.shareToken, compactRawLen: 10)
        let flags = UInt8(
            (currencyIdx & 0x07) |
            ((simplifyBit & 0x01) << 3) |
            ((styleBit & 0x01) << 4) |
            ((sharedByBit & 0x01) << 5) |
            ((shareTokenEnc.mode & 0x03) << 6)
        )

        out.append(flags)
        writeCompactIdBytes(&out, shareTokenEnc)
        writeUtf(&out, payload.groupName)

        if currencyIdx == 7 {
            writeUtf(&out, payload.currencyCode)
        }
        if !isDefaultStyle {
            writeUtf(&out, payload.iconKey)
            writeUtf(&out, payload.colorKey)
        }

        writeVarUInt(&out, UInt64(payload.members.count))
        var memberIndexBySyncKey: [String: Int] = [:]
        for (idx, member) in payload.members.enumerated() {
            memberIndexBySyncKey[member.syncKey] = idx
            let syncEnc = encodeCompactId(member.syncKey, compactRawLen: 8)
            let colorIdx = colorNames.firstIndex(of: member.avatarColorKey) ?? 7
            let memberHeader = UInt8((syncEnc.mode & 0x03) | ((colorIdx & 0x07) << 2))
            out.append(memberHeader)
            writeCompactIdBytes(&out, syncEnc)
            if colorIdx == 7 {
                writeUtf(&out, member.avatarColorKey)
            }
            writeUtf(&out, member.name)
        }

        if !sharedByIsFirst {
            if let sharedByIdx = payload.members.firstIndex(where: { $0.name == payload.sharedByName }) {
                writeVarUInt(&out, UInt64(sharedByIdx))
            } else {
                writeVarUInt(&out, UInt64(payload.members.count))
                writeUtf(&out, payload.sharedByName)
            }
        }

        writeVarUInt(&out, UInt64(payload.expenses.count))
        for expense in payload.expenses {
            let splitIdx = splitTypes.firstIndex(of: expense.splitType)
            let hasCustomSplit = splitIdx == nil
            let splitBits = splitIdx ?? 0
            let settlementBit = expense.isSettlement ? 1 : 0
            let hasNotes = !expense.notes.isEmpty
            let notesBit = hasNotes ? 1 : 0
            let expSyncEnc = encodeCompactId(expense.syncKey, compactRawLen: 8)
            let wholeSeconds = expense.createdAtEpochMs >= 0 && expense.createdAtEpochMs % 1000 == 0
            let secBit = wholeSeconds ? 1 : 0
            let customSplitBit = hasCustomSplit ? 1 : 0

            let expHeader = UInt8(
                (splitBits & 0x03) |
                ((settlementBit & 0x01) << 2) |
                ((notesBit & 0x01) << 3) |
                ((expSyncEnc.mode & 0x03) << 4) |
                ((secBit & 0x01) << 6) |
                ((customSplitBit & 0x01) << 7)
            )
            out.append(expHeader)

            if let iconIdx = IconKey.allCases.firstIndex(where: { $0.rawValue == expense.categoryIconKey }),
               iconIdx <= 254 {
                out.append(UInt8(iconIdx))
            } else {
                out.append(255)
                writeUtf(&out, expense.categoryIconKey)
            }

            if hasCustomSplit {
                writeUtf(&out, expense.splitType)
            }

            writeCompactIdBytes(&out, expSyncEnc)
            writeUtf(&out, expense.description)
            writeVarUInt(&out, UInt64(max(0, expense.totalAmountCents)))

            if let payerIdx = memberIndexBySyncKey[expense.paidByMemberSyncKey] {
                writeVarUInt(&out, UInt64(payerIdx))
            } else {
                writeVarUInt(&out, UInt64(payload.members.count))
                writeUtf(&out, expense.paidByMemberSyncKey)
            }

            let tsValue = wholeSeconds ? expense.createdAtEpochMs / 1000 : expense.createdAtEpochMs
            writeVarUInt(&out, UInt64(max(0, tsValue)))
            if hasNotes {
                writeUtf(&out, expense.notes)
            }

            writeVarUInt(&out, UInt64(expense.splits.count))
            for split in expense.splits {
                if let splitMemberIdx = memberIndexBySyncKey[split.memberSyncKey] {
                    writeVarUInt(&out, UInt64(splitMemberIdx))
                } else {
                    writeVarUInt(&out, UInt64(payload.members.count))
                    writeUtf(&out, split.memberSyncKey)
                }
                writeVarUInt(&out, UInt64(max(0, split.owedAmountCents)))
            }
        }

        return out
    }

    // MARK: - V3 Decoding

    private static func decodeV3Body(_ bytes: Data) throws -> InviteDecodeResult {
        var reader = ByteReader(data: bytes)
        let flags = Int(try reader.readByte())

        let currencyIdx = flags & 0x07
        let simplifyDebts = ((flags >> 3) & 0x01) == 1
        let isDefaultStyle = ((flags >> 4) & 0x01) == 1
        let sharedByIsFirst = ((flags >> 5) & 0x01) == 1
        let shareTokenMode = (flags >> 6) & 0x03

        let shareToken = try readCompactId(&reader, mode: shareTokenMode, compactRawLen: 10)
        let groupName = try readUtf(&reader)
        let currencyCode: String
        if currencyIdx == 7 {
            currencyCode = try readUtf(&reader)
        } else if currencyIdx < currencyCodes.count {
            currencyCode = currencyCodes[currencyIdx]
        } else {
            return .error("Corrupted currency in invite link.")
        }

        let iconKey = isDefaultStyle ? "PLANE" : try readUtf(&reader)
        let colorKey = isDefaultStyle ? "MINT" : try readUtf(&reader)

        let memberCountLong = try readVarUInt(&reader)
        if memberCountLong < 1 || memberCountLong > 500 {
            return .error("Corrupted member list in invite link.")
        }
        let memberCount = Int(memberCountLong)
        var members: [SharedMemberPayload] = []
        members.reserveCapacity(memberCount)

        for _ in 0..<memberCount {
            let header = Int(try reader.readByte())
            let syncMode = header & 0x03
            let colorIdx = (header >> 2) & 0x07
            let syncKey = try readCompactId(&reader, mode: syncMode, compactRawLen: 8)
            let avatarColorKey: String
            if colorIdx == 7 {
                avatarColorKey = try readUtf(&reader)
            } else if colorIdx < colorNames.count {
                avatarColorKey = colorNames[colorIdx]
            } else {
                return .error("Corrupted member color in invite link.")
            }
            let name = try readUtf(&reader)
            members.append(SharedMemberPayload(syncKey: syncKey, name: name, avatarColorKey: avatarColorKey))
        }

        let sharedByName: String
        if sharedByIsFirst {
            sharedByName = members[0].name
        } else {
            let idx = Int(try readVarUInt(&reader))
            sharedByName = idx < memberCount ? members[idx].name : try readUtf(&reader)
        }

        let expenseCountLong = try readVarUInt(&reader)
        if expenseCountLong > 5000 {
            return .error("Corrupted expense list in invite link.")
        }
        let expenseCount = Int(expenseCountLong)
        var expenses: [SharedExpensePayload] = []
        expenses.reserveCapacity(expenseCount)

        for _ in 0..<expenseCount {
            let expHeader = Int(try reader.readByte())
            let splitIdx = expHeader & 0x03
            let isSettlement = ((expHeader >> 2) & 0x01) == 1
            let hasNotes = ((expHeader >> 3) & 0x01) == 1
            let expSyncMode = (expHeader >> 4) & 0x03
            let wholeSeconds = ((expHeader >> 6) & 0x01) == 1
            let hasCustomSplit = ((expHeader >> 7) & 0x01) == 1

            let iconIdx = Int(try reader.readByte())
            let categoryIconKey: String
            if iconIdx == 255 {
                categoryIconKey = try readUtf(&reader)
            } else if let icon = IconKey.fromOrdinal(iconIdx) {
                categoryIconKey = icon.rawValue
            } else {
                return .error("Corrupted expense icon in invite link.")
            }

            let splitType = hasCustomSplit ? try readUtf(&reader) : splitTypes[splitIdx]
            let expSyncKey = try readCompactId(&reader, mode: expSyncMode, compactRawLen: 8)
            let description = try readUtf(&reader)
            let totalAmountCents = Int64(try readVarUInt(&reader))

            let payerIdx = Int(try readVarUInt(&reader))
            let paidBySyncKey = payerIdx < memberCount ? members[payerIdx].syncKey : try readUtf(&reader)

            let tsRaw = Int64(try readVarUInt(&reader))
            let createdAtEpochMs = wholeSeconds ? tsRaw * 1000 : tsRaw
            let notes = hasNotes ? try readUtf(&reader) : ""

            let splitCount = Int(try readVarUInt(&reader))
            if splitCount < 0 || splitCount > 500 {
                return .error("Corrupted split list in invite link.")
            }
            var splits: [SharedSplitPayload] = []
            splits.reserveCapacity(splitCount)
            for _ in 0..<splitCount {
                let memberIdx = Int(try readVarUInt(&reader))
                let memberSyncKey = memberIdx < memberCount ? members[memberIdx].syncKey : try readUtf(&reader)
                let owedAmountCents = Int64(try readVarUInt(&reader))
                splits.append(SharedSplitPayload(memberSyncKey: memberSyncKey, owedAmountCents: owedAmountCents))
            }

            expenses.append(
                SharedExpensePayload(
                    syncKey: expSyncKey,
                    description: description,
                    totalAmountCents: totalAmountCents,
                    paidByMemberSyncKey: paidBySyncKey,
                    splitType: splitType,
                    categoryIconKey: categoryIconKey,
                    isSettlement: isSettlement,
                    createdAtEpochMs: createdAtEpochMs,
                    notes: notes,
                    splits: splits
                )
            )
        }

        return .success(
            SharedTripPayload(
                version: formatVersionV3,
                shareToken: shareToken,
                groupName: groupName,
                iconKey: iconKey,
                colorKey: colorKey,
                currencyCode: currencyCode,
                sharedByName: sharedByName,
                members: members,
                expenses: expenses,
                simplifyDebts: simplifyDebts
            )
        )
    }

    // MARK: - Legacy V1/V2 Decoding (Zlib + Java DataInputStream)

    private static func decodeLegacyV1V2(_ compressed: Data) throws -> InviteDecodeResult {
        guard let decompressed = inflateZlib(compressed) else {
            return .error("Invalid or incomplete Oxtopus invite link.")
        }
        var reader = ByteReader(data: decompressed)
        let readMagic = try reader.readUInt32BigEndian()
        if readMagic != magic {
            return .error("This link is not a valid Oxtopus trip invite.")
        }
        let version = Int(try reader.readByte())
        if version != formatVersionV1 && version != formatVersionV2 {
            return .error("This invite link requires a newer version of Oxtopus.")
        }

        let shareToken = try reader.readJavaUTF()
        let groupName = try reader.readJavaUTF()
        let iconKey = try reader.readJavaUTF()
        let colorKey = try reader.readJavaUTF()
        let currencyCode = try reader.readJavaUTF()
        let sharedByName = try reader.readJavaUTF()

        let memberCount = Int(try reader.readInt32BigEndian())
        if memberCount < 1 || memberCount > 500 {
            return .error("Corrupted member list in invite link.")
        }
        var members: [SharedMemberPayload] = []
        members.reserveCapacity(memberCount)
        for _ in 0..<memberCount {
            let syncKey = try reader.readJavaUTF()
            let name = try reader.readJavaUTF()
            let avatarColorKey = try reader.readJavaUTF()
            members.append(SharedMemberPayload(syncKey: syncKey, name: name, avatarColorKey: avatarColorKey))
        }

        let expenseCount = Int(try reader.readInt32BigEndian())
        if expenseCount < 0 || expenseCount > 5000 {
            return .error("Corrupted expense list in invite link.")
        }
        var expenses: [SharedExpensePayload] = []
        expenses.reserveCapacity(expenseCount)
        for _ in 0..<expenseCount {
            let expSyncKey = try reader.readJavaUTF()
            let description = try reader.readJavaUTF()
            let totalAmountCents = try reader.readInt64BigEndian()
            let paidByMemberSyncKey = try reader.readJavaUTF()
            let splitType = try reader.readJavaUTF()
            let categoryIconKey = try reader.readJavaUTF()
            let isSettlement = try reader.readBool()
            let createdAtEpochMs = try reader.readInt64BigEndian()
            let notes = try reader.readJavaUTF()
            let splitCount = Int(try reader.readInt32BigEndian())
            if splitCount < 0 || splitCount > 500 {
                return .error("Corrupted split list in invite link.")
            }
            var splits: [SharedSplitPayload] = []
            splits.reserveCapacity(splitCount)
            for _ in 0..<splitCount {
                let memberSyncKey = try reader.readJavaUTF()
                let owedAmountCents = try reader.readInt64BigEndian()
                splits.append(SharedSplitPayload(memberSyncKey: memberSyncKey, owedAmountCents: owedAmountCents))
            }
            expenses.append(
                SharedExpensePayload(
                    syncKey: expSyncKey,
                    description: description,
                    totalAmountCents: totalAmountCents,
                    paidByMemberSyncKey: paidByMemberSyncKey,
                    splitType: splitType,
                    categoryIconKey: categoryIconKey,
                    isSettlement: isSettlement,
                    createdAtEpochMs: createdAtEpochMs,
                    notes: notes,
                    splits: splits
                )
            )
        }

        let simplifyDebts = version >= formatVersionV2 ? try reader.readBool() : true

        return .success(
            SharedTripPayload(
                version: version,
                shareToken: shareToken,
                groupName: groupName,
                iconKey: iconKey,
                colorKey: colorKey,
                currencyCode: currencyCode,
                sharedByName: sharedByName,
                members: members,
                expenses: expenses,
                simplifyDebts: simplifyDebts
            )
        )
    }

    // MARK: - Compact ID & Binary Helpers

    private struct CompactIdEncoding {
        let mode: Int
        let rawBytes: Data
    }

    private static func encodeCompactId(_ value: String, compactRawLen: Int) -> CompactIdEncoding {
        if let decoded = base64UrlDecode(value),
           decoded.count == compactRawLen,
           base64UrlEncode(decoded) == value {
            return CompactIdEncoding(mode: 0, rawBytes: decoded)
        }

        if value.count == 36, let uuid = UUID(uuidString: value), uuid.uuidString.lowercased() == value.lowercased() {
            // Preserve exact canonical lowercase match like Android's UUID.fromString(value).toString() == value
            if uuid.uuidString.lowercased() == value {
                let raw = withUnsafeBytes(of: uuid.uuid) { Data($0) }
                return CompactIdEncoding(mode: 1, rawBytes: raw)
            }
        }

        return CompactIdEncoding(mode: 2, rawBytes: Data(value.utf8))
    }

    private static func writeCompactIdBytes(_ out: inout Data, _ encoded: CompactIdEncoding) {
        if encoded.mode == 2 {
            writeVarUInt(&out, UInt64(encoded.rawBytes.count))
        }
        out.append(encoded.rawBytes)
    }

    private static func readCompactId(_ reader: inout ByteReader, mode: Int, compactRawLen: Int) throws -> String {
        switch mode {
        case 0:
            let bytes = try reader.readBytes(count: compactRawLen)
            return base64UrlEncode(bytes)
        case 1:
            let b = Array(try reader.readBytes(count: 16))
            let uuidTuple: uuid_t = (
                b[0], b[1], b[2], b[3],
                b[4], b[5], b[6], b[7],
                b[8], b[9], b[10], b[11],
                b[12], b[13], b[14], b[15]
            )
            return UUID(uuid: uuidTuple).uuidString.lowercased()
        case 2:
            let len = Int(try readVarUInt(&reader))
            if len < 0 || len > 1024 { throw CodecError.invalidData }
            let bytes = try reader.readBytes(count: len)
            guard let str = String(data: bytes, encoding: .utf8) else { throw CodecError.invalidData }
            return str
        default:
            throw CodecError.invalidData
        }
    }

    private static func writeUtf(_ out: inout Data, _ value: String) {
        let bytes = Data(value.utf8)
        writeVarUInt(&out, UInt64(bytes.count))
        out.append(bytes)
    }

    private static func readUtf(_ reader: inout ByteReader) throws -> String {
        let len = Int(try readVarUInt(&reader))
        if len < 0 || len > 16_384 { throw CodecError.invalidData }
        let bytes = try reader.readBytes(count: len)
        guard let str = String(data: bytes, encoding: .utf8) else { throw CodecError.invalidData }
        return str
    }

    private static func writeVarUInt(_ out: inout Data, _ value: UInt64) {
        var v = value
        while (v >> 7) != 0 {
            out.append(UInt8((v & 0x7F) | 0x80))
            v >>= 7
        }
        out.append(UInt8(v & 0x7F))
    }

    private static func readVarUInt(_ reader: inout ByteReader) throws -> UInt64 {
        var result: UInt64 = 0
        var shift: UInt64 = 0
        while shift < 64 {
            let b = UInt64(try reader.readByte())
            result |= (b & 0x7F) << shift
            if (b & 0x80) == 0 { return result }
            shift += 7
        }
        throw CodecError.invalidData
    }

    // MARK: - Base64URL & Random

    private static func randomBase64Url(byteCount: Int) -> String {
        var bytes = [UInt8](repeating: 0, count: byteCount)
        _ = SecRandomCopyBytes(kSecRandomDefault, byteCount, &bytes)
        return base64UrlEncode(Data(bytes))
    }

    private static func base64UrlEncode(_ data: Data) -> String {
        data.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }

    private static func base64UrlDecode(_ str: String) -> Data? {
        var base64 = str
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        let rem = base64.count % 4
        if rem > 0 {
            base64.append(String(repeating: "=", count: 4 - rem))
        }
        return Data(base64Encoded: base64)
    }

    // MARK: - Zlib Raw & Standard Deflate/Inflate

    private static func deflateRaw(_ data: Data) -> Data? {
        guard !data.isEmpty else { return Data() }
        var stream = z_stream()
        let initStatus = deflateInit2_(
            &stream,
            Z_BEST_COMPRESSION,
            Z_DEFLATED,
            -MAX_WBITS,
            MAX_MEM_LEVEL,
            Z_DEFAULT_STRATEGY,
            ZLIB_VERSION,
            Int32(MemoryLayout<z_stream>.size)
        )
        guard initStatus == Z_OK else { return nil }
        defer { deflateEnd(&stream) }

        var output = Data()
        let chunkSize = 16_384
        var buffer = [UInt8](repeating: 0, count: chunkSize)

        let success: Bool = data.withUnsafeBytes { rawBuffer in
            guard let basePtr = rawBuffer.bindMemory(to: Bytef.self).baseAddress else { return false }
            stream.next_in = UnsafeMutablePointer(mutating: basePtr)
            stream.avail_in = uInt(data.count)

            var status: Int32 = Z_OK
            repeat {
                buffer.withUnsafeMutableBytes { outRaw in
                    let outPtr = outRaw.bindMemory(to: Bytef.self).baseAddress!
                    stream.next_out = outPtr
                    stream.avail_out = uInt(chunkSize)
                    status = deflate(&stream, Z_FINISH)
                }
                let have = chunkSize - Int(stream.avail_out)
                if have > 0 {
                    output.append(buffer, count: have)
                }
            } while status == Z_OK

            return status == Z_STREAM_END
        }

        return success ? output : nil
    }

    private static func inflateRaw(_ data: Data) -> Data? {
        inflate(data, windowBits: -MAX_WBITS)
    }

    private static func inflateZlib(_ data: Data) -> Data? {
        inflate(data, windowBits: MAX_WBITS)
    }

    private static func inflate(_ data: Data, windowBits: Int32) -> Data? {
        guard !data.isEmpty else { return Data() }
        var stream = z_stream()
        let initStatus = inflateInit2_(
            &stream,
            windowBits,
            ZLIB_VERSION,
            Int32(MemoryLayout<z_stream>.size)
        )
        guard initStatus == Z_OK else { return nil }
        defer { inflateEnd(&stream) }

        var output = Data()
        let chunkSize = 16_384
        var buffer = [UInt8](repeating: 0, count: chunkSize)

        let success: Bool = data.withUnsafeBytes { rawBuffer in
            guard let basePtr = rawBuffer.bindMemory(to: Bytef.self).baseAddress else { return false }
            stream.next_in = UnsafeMutablePointer(mutating: basePtr)
            stream.avail_in = uInt(data.count)

            var status: Int32 = Z_OK
            repeat {
                buffer.withUnsafeMutableBytes { outRaw in
                    let outPtr = outRaw.bindMemory(to: Bytef.self).baseAddress!
                    stream.next_out = outPtr
                    stream.avail_out = uInt(chunkSize)
                    status = zlib.inflate(&stream, Z_NO_FLUSH)
                }
                if status == Z_NEED_DICT || status == Z_DATA_ERROR || status == Z_MEM_ERROR || status == Z_STREAM_ERROR {
                    return false
                }
                let have = chunkSize - Int(stream.avail_out)
                if have > 0 {
                    output.append(buffer, count: have)
                }
                if output.count > 10_000_000 {
                    return false
                }
            } while status != Z_STREAM_END && (stream.avail_in > 0 || stream.avail_out == 0)

            return status == Z_STREAM_END
        }

        return success ? output : nil
    }

    private enum CodecError: Error {
        case invalidData
    }

    private struct ByteReader {
        let data: Data
        var offset: Int = 0

        mutating func readByte() throws -> UInt8 {
            guard offset < data.count else { throw CodecError.invalidData }
            let b = data[data.index(data.startIndex, offsetBy: offset)]
            offset += 1
            return b
        }

        mutating func readBytes(count: Int) throws -> Data {
            guard count >= 0, offset + count <= data.count else { throw CodecError.invalidData }
            let start = data.index(data.startIndex, offsetBy: offset)
            let end = data.index(start, offsetBy: count)
            offset += count
            return data[start..<end]
        }

        mutating func readBool() throws -> Bool {
            try readByte() != 0
        }

        mutating func readUInt32BigEndian() throws -> UInt32 {
            let b = try readBytes(count: 4)
            return (UInt32(b[b.startIndex]) << 24)
                | (UInt32(b[b.startIndex + 1]) << 16)
                | (UInt32(b[b.startIndex + 2]) << 8)
                | UInt32(b[b.startIndex + 3])
        }

        mutating func readInt32BigEndian() throws -> Int32 {
            Int32(bitPattern: try readUInt32BigEndian())
        }

        mutating func readInt64BigEndian() throws -> Int64 {
            let b = try readBytes(count: 8)
            var val: UInt64 = 0
            for i in 0..<8 {
                val = (val << 8) | UInt64(b[b.startIndex + i])
            }
            return Int64(bitPattern: val)
        }

        mutating func readJavaUTF() throws -> String {
            let b0 = UInt16(try readByte())
            let b1 = UInt16(try readByte())
            let len = Int((b0 << 8) | b1)
            let bytes = try readBytes(count: len)
            guard let str = String(data: bytes, encoding: .utf8) else {
                throw CodecError.invalidData
            }
            return str
        }
    }
}
