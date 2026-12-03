import OxtopusCore
import SwiftUI

struct OxtopusColors: Sendable {
    let primary: Color
    let onPrimary: Color
    let mint: Color
    let mintBorder: Color
    let mintDivider: Color
    let bg: Color
    let ink: Color
    let muted: Color
    let debt: Color
    let line: Color
    let card: Color
    let avatarBg: Color
    let avatarFg: Color
    let sandBg: Color
    let sandFg: Color
    let lilacBg: Color
    let lilacFg: Color
    let skyBg: Color
    let skyFg: Color
    let coralBg: Color
    let coralFg: Color
    let isDark: Bool

    static let light = OxtopusColors(
        primary: Color(hex: 0x22754A),
        onPrimary: Color(hex: 0xFFFFFF),
        mint: Color(hex: 0xE2F3E8),
        mintBorder: Color(hex: 0xD6EADC),
        mintDivider: Color(hex: 0xC8E1D1),
        bg: Color(hex: 0xF5F8F6),
        ink: Color(hex: 0x18392B),
        muted: Color(hex: 0x667B70),
        debt: Color(hex: 0xB65336),
        line: Color(hex: 0xE3EBE5),
        card: Color(hex: 0xFFFFFF),
        avatarBg: Color(hex: 0xF1E5D7),
        avatarFg: Color(hex: 0x815A39),
        sandBg: Color(hex: 0xF5EBDB),
        sandFg: Color(hex: 0x946835),
        lilacBg: Color(hex: 0xECE8F5),
        lilacFg: Color(hex: 0x7965A0),
        skyBg: Color(hex: 0xE4EFF7),
        skyFg: Color(hex: 0x3B6E94),
        coralBg: Color(hex: 0xF9E6E1),
        coralFg: Color(hex: 0xB65336),
        isDark: false
    )

    static let dark = OxtopusColors(
        primary: Color(hex: 0x56C288),
        onPrimary: Color(hex: 0x0A2417),
        mint: Color(hex: 0x1A3427),
        mintBorder: Color(hex: 0x274A38),
        mintDivider: Color(hex: 0x2E5843),
        bg: Color(hex: 0x0F1914),
        ink: Color(hex: 0xE8F1EC),
        muted: Color(hex: 0x96ADA1),
        debt: Color(hex: 0xE58668),
        line: Color(hex: 0x22332A),
        card: Color(hex: 0x16231C),
        avatarBg: Color(hex: 0x3B2F24),
        avatarFg: Color(hex: 0xE3C2A3),
        sandBg: Color(hex: 0x342A1E),
        sandFg: Color(hex: 0xE0B889),
        lilacBg: Color(hex: 0x29243A),
        lilacFg: Color(hex: 0xBDB0DF),
        skyBg: Color(hex: 0x1D2D3A),
        skyFg: Color(hex: 0x8EC2E6),
        coralBg: Color(hex: 0x3B231D),
        coralFg: Color(hex: 0xE58668),
        isDark: true
    )

    func tileColors(for theme: GroupThemeColor) -> (bg: Color, fg: Color) {
        switch theme {
        case .mint: return (mint, primary)
        case .sand: return (sandBg, sandFg)
        case .lilac: return (lilacBg, lilacFg)
        case .sky: return (skyBg, skyFg)
        case .coral: return (coralBg, coralFg)
        }
    }
}

private struct OxtopusColorsKey: EnvironmentKey {
    static let defaultValue: OxtopusColors = .light
}

extension EnvironmentValues {
    var oxtopusColors: OxtopusColors {
        get { self[OxtopusColorsKey.self] }
        set { self[OxtopusColorsKey.self] = newValue }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

extension IconKey {
    var sfSymbolName: String {
        switch self {
        case .handshake: return "hands.clap.fill"
        case .home: return "house.fill"
        case .users: return "person.2.fill"
        case .activity: return "bolt.fill"
        case .person: return "person.fill"
        case .plus: return "plus"
        case .transfer: return "arrow.left.arrow.right"
        case .plane: return "airplane"
        case .coffee: return "cup.and.saucer.fill"
        case .receipt: return "doc.text.fill"
        case .check: return "checkmark"
        case .sun: return "sun.max.fill"
        case .mountain: return "mountain.2.fill"
        case .car: return "car.fill"
        case .utensils: return "fork.knife"
        case .settings: return "gearshape.fill"
        case .camera: return "camera.fill"
        }
    }
}

struct OctopusLogoView: View {
    var tint: Color
    var eyeColor: Color

    var body: some View {
        Canvas { context, size in
            let s = min(size.width, size.height) / 108.0
            var head = Path()
            head.addArc(
                center: CGPoint(x: 54 * s, y: 48.5 * s),
                radius: 19 * s,
                startAngle: .degrees(180),
                endAngle: .degrees(0),
                clockwise: false
            )
            head.addCurve(
                to: CGPoint(x: 54 * s, y: 62 * s),
                control1: CGPoint(x: 73 * s, y: 57 * s),
                control2: CGPoint(x: 66.5 * s, y: 62 * s)
            )
            head.addCurve(
                to: CGPoint(x: 35 * s, y: 48.5 * s),
                control1: CGPoint(x: 41.5 * s, y: 62 * s),
                control2: CGPoint(x: 35 * s, y: 57 * s)
            )
            context.fill(head, with: .color(tint))

            let leftEye = Path(
                roundedRect: CGRect(x: 44.8 * s, y: 43.5 * s, width: 4.6 * s, height: 8.2 * s),
                cornerRadius: 2.3 * s
            )
            let rightEye = Path(
                roundedRect: CGRect(x: 58.6 * s, y: 43.5 * s, width: 4.6 * s, height: 8.2 * s),
                cornerRadius: 2.3 * s
            )
            context.fill(leftEye, with: .color(eyeColor))
            context.fill(rightEye, with: .color(eyeColor))

            let strokeStyle = StrokeStyle(lineWidth: 6.0 * s, lineCap: .round)

            var arm1 = Path()
            arm1.move(to: CGPoint(x: 40 * s, y: 57.5 * s))
            arm1.addCurve(to: CGPoint(x: 29.5 * s, y: 72 * s), control1: CGPoint(x: 32 * s, y: 59.5 * s), control2: CGPoint(x: 27 * s, y: 65.5 * s))
            arm1.addCurve(to: CGPoint(x: 37.5 * s, y: 72 * s), control1: CGPoint(x: 31 * s, y: 75.8 * s), control2: CGPoint(x: 36 * s, y: 75.5 * s))
            context.stroke(arm1, with: .color(tint), style: strokeStyle)

            var arm2 = Path()
            arm2.move(to: CGPoint(x: 48.5 * s, y: 60.5 * s))
            arm2.addCurve(to: CGPoint(x: 44.5 * s, y: 78.5 * s), control1: CGPoint(x: 47.5 * s, y: 68 * s), control2: CGPoint(x: 46.5 * s, y: 74.5 * s))
            context.stroke(arm2, with: .color(tint), style: strokeStyle)

            var arm3 = Path()
            arm3.move(to: CGPoint(x: 59.5 * s, y: 60.5 * s))
            arm3.addCurve(to: CGPoint(x: 63.5 * s, y: 78.5 * s), control1: CGPoint(x: 60.5 * s, y: 68 * s), control2: CGPoint(x: 61.5 * s, y: 74.5 * s))
            context.stroke(arm3, with: .color(tint), style: strokeStyle)

            var arm4 = Path()
            arm4.move(to: CGPoint(x: 68 * s, y: 57.5 * s))
            arm4.addCurve(to: CGPoint(x: 78.5 * s, y: 72 * s), control1: CGPoint(x: 76 * s, y: 59.5 * s), control2: CGPoint(x: 81 * s, y: 65.5 * s))
            arm4.addCurve(to: CGPoint(x: 70.5 * s, y: 72 * s), control1: CGPoint(x: 77 * s, y: 75.8 * s), control2: CGPoint(x: 72 * s, y: 75.5 * s))
            context.stroke(arm4, with: .color(tint), style: strokeStyle)
        }
    }
}
