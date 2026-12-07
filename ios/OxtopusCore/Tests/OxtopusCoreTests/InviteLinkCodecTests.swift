import XCTest
import zlib
@testable import OxtopusCore

final class InviteLinkCodecTests: XCTestCase {

    func testRoundTrip_preservesTripMembersExpensesAndSimplifyFlag() {
        let m1 = InviteLinkCodec.generateCompactSyncKey()
        let m2 = UUID().uuidString.lowercased()
        let m3 = "custom-member-key"

        let payload = SharedTripPayload(
            shareToken: InviteLinkCodec.generateSecureShareToken(),
            groupName: "Weekend in Lisbon 🇵🇹",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "USD",
            sharedByName: "Alex Morgan",
            members: [
                SharedMemberPayload(syncKey: m1, name: "Alex Morgan", avatarColorKey: "SAND"),
                SharedMemberPayload(syncKey: m2, name: "Sofia Silva", avatarColorKey: "MINT"),
                SharedMemberPayload(syncKey: m3, name: "Liam Chen", avatarColorKey: "SKY")
            ],
            expenses: [
                SharedExpensePayload(
                    syncKey: InviteLinkCodec.generateCompactSyncKey(),
                    description: "Pastéis de Belém & Café",
                    totalAmountCents: 1850,
                    paidByMemberSyncKey: m1,
                    splitType: "EQUAL",
                    categoryIconKey: "COFFEE",
                    isSettlement: false,
                    createdAtEpochMs: 1_700_000_000_000,
                    notes: "Morning snack",
                    splits: [
                        SharedSplitPayload(memberSyncKey: m1, owedAmountCents: 616),
                        SharedSplitPayload(memberSyncKey: m2, owedAmountCents: 617),
                        SharedSplitPayload(memberSyncKey: m3, owedAmountCents: 617)
                    ]
                ),
                SharedExpensePayload(
                    syncKey: UUID().uuidString.lowercased(),
                    description: "Settlement recorded",
                    totalAmountCents: 617,
                    paidByMemberSyncKey: m2,
                    splitType: "EXACT",
                    categoryIconKey: "CHECK",
                    isSettlement: true,
                    createdAtEpochMs: 1_700_000_123_456,
                    notes: "",
                    splits: [SharedSplitPayload(memberSyncKey: m1, owedAmountCents: 617)]
                )
            ],
            simplifyDebts: false
        )

        let link = InviteLinkCodec.buildInviteUrl(payload)
        XCTAssertTrue(link.hasPrefix("https://lofrancolabs.dev/o?"))

        let decoded = InviteLinkCodec.decodeFromAnyText(link)
        XCTAssertEqual(decoded, .success(payload))
    }

    func testNewTripInviteUrl_isCompactUnder90Characters() {
        let payload = SharedTripPayload(
            shareToken: InviteLinkCodec.generateSecureShareToken(),
            groupName: "Lisbon Trip",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Francesco",
            members: [
                SharedMemberPayload(
                    syncKey: InviteLinkCodec.generateCompactSyncKey(),
                    name: "Francesco",
                    avatarColorKey: "SAND"
                )
            ],
            expenses: [],
            simplifyDebts: true
        )

        let url = InviteLinkCodec.buildInviteUrl(payload)
        XCTAssertTrue(url.hasPrefix("https://lofrancolabs.dev/o?"))
        XCTAssertLessThan(url.count, 90)
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText(url), .success(payload))
    }

    func testDecodeFromAnyText_supportsShortLegacyAndV2Payloads() {
        let payload = SharedTripPayload(
            shareToken: "trip-ski",
            groupName: "Alps Ski Trip",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Sofia",
            members: [SharedMemberPayload(syncKey: "m1", name: "Sofia", avatarColorKey: "MINT")],
            expenses: [],
            simplifyDebts: true
        )

        let shareMessage = InviteLinkCodec.buildShareMessage(payload)
        guard case let .success(fromMsg) = InviteLinkCodec.decodeFromAnyText(shareMessage) else {
            return XCTFail("Expected success from share message")
        }
        XCTAssertEqual(fromMsg.groupName, "Alps Ski Trip")

        let token = InviteLinkCodec.encodeToToken(payload)
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/o?\(token)"), .success(payload))
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/o/?\(token)"), .success(payload))
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText("https://lofrancolabs.dev/oxtopus/join?d=\(token)"), .success(payload))
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=\(token)"), .success(payload))
        XCTAssertEqual(InviteLinkCodec.decodeFromAnyText("d=\(token)"), .success(payload))

        let legacyV2Token = buildLegacyV2Token(payload)
        guard case let .success(fromV2) = InviteLinkCodec.decodeToken(legacyV2Token) else {
            return XCTFail("Expected success from legacy V2 token")
        }
        XCTAssertEqual(fromV2.groupName, "Alps Ski Trip")
        XCTAssertEqual(fromV2.version, 2)
    }

    func testIconKeyOrdinalParityWithAndroid() {
        XCTAssertEqual(IconKey.allCases.count, 17)
        XCTAssertEqual(IconKey.allCases[0], .handshake)
        XCTAssertEqual(IconKey.allCases[7], .plane)
        XCTAssertEqual(IconKey.allCases[8], .coffee)
        XCTAssertEqual(IconKey.allCases[9], .receipt)
        XCTAssertEqual(IconKey.allCases[10], .check)
        XCTAssertEqual(IconKey.allCases[16], .camera)
    }

    func testBuildShareMessage_usesInviterNameAndTripLabel() {
        let withInviterPayload = SharedTripPayload(
            shareToken: "trip-china",
            groupName: "China",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "Francesco",
            members: [SharedMemberPayload(syncKey: "m1", name: "Francesco", avatarColorKey: "SAND")],
            expenses: [],
            simplifyDebts: true
        )

        let withInviter = InviteLinkCodec.buildShareMessage(withInviterPayload)
        XCTAssertTrue(withInviter.hasPrefix("Francesco invited you to the trip \"China\" on Oxtopus!\n"))
        if case .error = InviteLinkCodec.decodeFromAnyText(withInviter) {
            XCTFail("Expected valid decode from share message")
        }

        let withYouPayload = SharedTripPayload(
            shareToken: "trip-china",
            groupName: "China",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "You",
            members: [SharedMemberPayload(syncKey: "m1", name: "You", avatarColorKey: "SAND")],
            expenses: [],
            simplifyDebts: true
        )
        let withYou = InviteLinkCodec.buildShareMessage(withYouPayload)
        XCTAssertTrue(withYou.hasPrefix("Join the trip \"China\" on Oxtopus!\n"))

        let withBlankPayload = SharedTripPayload(
            shareToken: "trip-china",
            groupName: "China",
            iconKey: "PLANE",
            colorKey: "MINT",
            currencyCode: "EUR",
            sharedByName: "   ",
            members: [SharedMemberPayload(syncKey: "m1", name: "Alex", avatarColorKey: "SAND")],
            expenses: [],
            simplifyDebts: true
        )
        let withBlank = InviteLinkCodec.buildShareMessage(withBlankPayload)
        XCTAssertTrue(withBlank.hasPrefix("Join the trip \"China\" on Oxtopus!\n"))
    }

    func testInvalidInputReturnsError() {
        if case .success = InviteLinkCodec.decodeFromAnyText("") { XCTFail() }
        if case .success = InviteLinkCodec.decodeFromAnyText("https://example.com/hello") { XCTFail() }
        if case .success = InviteLinkCodec.decodeFromAnyText("oxtopus://join?d=not_valid_data_123") { XCTFail() }
    }

    private func buildLegacyV2Token(_ payload: SharedTripPayload) -> String {
        var raw = Data()
        appendUInt32BE(&raw, 0x534D4731)
        raw.append(2)
        appendJavaUTF(&raw, payload.shareToken)
        appendJavaUTF(&raw, payload.groupName)
        appendJavaUTF(&raw, payload.iconKey)
        appendJavaUTF(&raw, payload.colorKey)
        appendJavaUTF(&raw, payload.currencyCode)
        appendJavaUTF(&raw, payload.sharedByName)
        appendUInt32BE(&raw, UInt32(payload.members.count))
        for m in payload.members {
            appendJavaUTF(&raw, m.syncKey)
            appendJavaUTF(&raw, m.name)
            appendJavaUTF(&raw, m.avatarColorKey)
        }
        appendUInt32BE(&raw, UInt32(payload.expenses.count))
        raw.append(payload.simplifyDebts ? 1 : 0)

        let compressed = deflateZlib(raw)
        return compressed.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }

    private func appendUInt32BE(_ data: inout Data, _ val: UInt32) {
        data.append(UInt8((val >> 24) & 0xFF))
        data.append(UInt8((val >> 16) & 0xFF))
        data.append(UInt8((val >> 8) & 0xFF))
        data.append(UInt8(val & 0xFF))
    }

    private func appendJavaUTF(_ data: inout Data, _ str: String) {
        let utf = Data(str.utf8)
        let len = UInt16(utf.count)
        data.append(UInt8((len >> 8) & 0xFF))
        data.append(UInt8(len & 0xFF))
        data.append(utf)
    }

    private func deflateZlib(_ data: Data) -> Data {
        var stream = z_stream()
        deflateInit_(&stream, Z_BEST_COMPRESSION, ZLIB_VERSION, Int32(MemoryLayout<z_stream>.size))
        defer { deflateEnd(&stream) }
        var out = Data()
        let chunkSize = 4096
        var buf = [UInt8](repeating: 0, count: chunkSize)
        data.withUnsafeBytes { raw in
            stream.next_in = UnsafeMutablePointer(mutating: raw.bindMemory(to: Bytef.self).baseAddress!)
            stream.avail_in = uInt(data.count)
            var status: Int32 = Z_OK
            repeat {
                buf.withUnsafeMutableBytes { outRaw in
                    stream.next_out = outRaw.bindMemory(to: Bytef.self).baseAddress!
                    stream.avail_out = uInt(chunkSize)
                    status = deflate(&stream, Z_FINISH)
                }
                let have = chunkSize - Int(stream.avail_out)
                if have > 0 { out.append(buf, count: have) }
            } while status == Z_OK
        }
        return out
    }
}
