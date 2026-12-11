import SwiftUI

// Contact Sheet design system for SwiftUI: grey ground, ink text, red only as
// a mark, oxblood only on index chips, contour placemats inside hairline
// frames, square corners, no shadows.

struct SheetColors {
    let ground: Color
    let ink: Color
    let inkMuted: Color
    let hairline: Color
    let frameEmpty: Color
    let contour: Color
    let contourIndex: Color
    let oxblood = Color(hex: 0x5E1222)
    let onOxblood = Color(hex: 0xEDEDED)
    let red = Color(hex: 0xC0291C)

    static let dark = SheetColors(
        ground: Color(hex: 0x161616), ink: Color(hex: 0xEDEDED), inkMuted: Color(hex: 0xADADAD),
        hairline: Color(hex: 0xADADAD), frameEmpty: Color(hex: 0x2E1519),
        contour: Color(hex: 0x5E1222), contourIndex: Color(hex: 0x7F2438))
    static let light = SheetColors(
        ground: Color(hex: 0xEDEDED), ink: Color(hex: 0x161616), inkMuted: Color(hex: 0x5C5C5C),
        hairline: Color(hex: 0x161616), frameEmpty: Color(hex: 0xE0E0E0),
        contour: Color(hex: 0xC9C9C9), contourIndex: Color(hex: 0xAFAFAF))
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

private struct SheetKey: EnvironmentKey { static let defaultValue = SheetColors.dark }
extension EnvironmentValues {
    var sheet: SheetColors {
        get { self[SheetKey.self] }
        set { self[SheetKey.self] = newValue }
    }
}

/// Headings and section labels use TeX Gyre Schola, a free (GUST Font License)
/// Century Schoolbook, bundled in Fonts/ and registered in Info.plist (UIAppFonts).
/// If it ever fails to load, iOS falls back to the system font.
enum SheetFont {
    static let headingFace = "TeXGyreSchola-Bold"
    static let kicker = Font.system(size: 13, weight: .bold)
    static let section = Font.custom(headingFace, size: 14)
    static let caption = Font.system(size: 14)
    static let body = Font.system(size: 17)
    static let field = Font.system(size: 20)
    static let figure = Font.system(size: 24, weight: .bold)
    static let heading = Font.custom(headingFace, size: 30)
    static func label(_ size: CGFloat) -> Font { .custom(headingFace, size: size) }
}

let hairline: CGFloat = 1.5

struct KickerRow<Trailing: View>: View {
    @Environment(\.sheet) var c
    let text: String
    let trailing: Trailing
    init(text: String, @ViewBuilder trailing: () -> Trailing) {
        self.text = text
        self.trailing = trailing()
    }
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 14) {
                Rectangle().fill(c.red).frame(width: 10.5, height: 10.5)
                Text(text.uppercased()).font(SheetFont.section).tracking(2).foregroundColor(c.inkMuted)
                Spacer()
                trailing
            }
            .frame(minHeight: 48)
            Rectangle().fill(c.ink).frame(height: 2)
        }
    }
}

struct FieldLabel: View {
    @Environment(\.sheet) var c
    let text: String
    var body: some View {
        Text(text.uppercased()).font(SheetFont.kicker).tracking(2).foregroundColor(c.inkMuted)
    }
}

struct IndexChip: View {
    @Environment(\.sheet) var c
    let number: Int
    var body: some View {
        Text(String(format: "%02d", number))
            .font(SheetFont.kicker).tracking(2).foregroundColor(c.onOxblood)
            .frame(width: 36, height: 22).background(c.oxblood)
            .accessibilityLabel("Step \(number)")
    }
}

struct SheetField: View {
    @Environment(\.sheet) var c
    let description: String
    @Binding var text: String
    var keyboard: UIKeyboardType = .decimalPad
    var isError = false
    var placeholder = ""
    var height: CGFloat = 48
    var font: Font = SheetFont.field
    var body: some View {
        TextField("", text: $text, prompt: Text(placeholder).foregroundColor(c.inkMuted))
            .font(font).foregroundColor(c.ink)
            .keyboardType(keyboard)
            .autocorrectionDisabled()
            .padding(.horizontal, 12)
            .frame(height: height)
            .overlay(Rectangle().stroke(isError ? c.ink : c.hairline, lineWidth: isError ? 3 : hairline))
            .accessibilityLabel(description)
            .accessibilityIdentifier(description)
    }
}

struct FieldError: View {
    @Environment(\.sheet) var c
    let text: String?
    var body: some View {
        if let text {
            HStack(spacing: 8) {
                Rectangle().fill(c.red).frame(width: 8, height: 8)
                Text(text).font(SheetFont.caption).foregroundColor(c.ink)
            }
            .padding(.top, 6)
        }
    }
}

struct Segmented<T: Hashable>: View {
    @Environment(\.sheet) var c
    let options: [T]
    let selected: T
    let label: (T) -> String
    let onSelect: (T) -> Void
    var width: CGFloat = 56
    /// Prefix for each segment's accessibility identifier, for UI tests.
    var idPrefix = ""
    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.self) { o in
                let on = o == selected
                Button { onSelect(o) } label: {
                    Text(label(o)).font(.system(size: 16, weight: .bold))
                        .foregroundColor(on ? c.ground : c.ink)
                        .frame(width: width, height: 48)
                        .background(on ? c.ink : c.ground)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
                .accessibilityIdentifier("\(idPrefix)\(label(o))")
            }
        }
        .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
    }
}

struct PrimaryButton: View {
    @Environment(\.sheet) var c
    let title: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title.uppercased()).font(.system(size: 15, weight: .bold)).tracking(2)
                .foregroundColor(c.ground).frame(maxWidth: .infinity).frame(height: 52).background(c.ink)
        }
        .buttonStyle(.plain)
    }
}

struct OutlineButton: View {
    @Environment(\.sheet) var c
    let title: String
    let action: () -> Void
    var body: some View {
        Button(action: action) { OutlineLabel(title: title) }.buttonStyle(.plain)
    }
}

struct OutlineLabel: View {
    @Environment(\.sheet) var c
    let title: String
    var body: some View {
        Text(title.uppercased()).font(SheetFont.kicker).tracking(2).foregroundColor(c.ink)
            .frame(maxWidth: .infinity).frame(height: 52)
            .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
    }
}

struct TextAction: View {
    @Environment(\.sheet) var c
    let title: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title).font(.system(size: 15)).foregroundColor(c.ink).frame(minHeight: 48).padding(.horizontal, 4)
        }
        .buttonStyle(.plain)
    }
}

struct HairlineRule: View {
    @Environment(\.sheet) var c
    var body: some View { Rectangle().fill(c.hairline).frame(height: hairline) }
}

/// Contour placemat: contour lines on frame-empty, every fifth heavier. Decorative.
struct Placemat: View {
    @Environment(\.sheet) var c
    var seed: UInt64 = 7
    var lines = 28

    var body: some View {
        Canvas { ctx, size in
            var rng = SeededRandom(seed: seed)
            let hills: [(Double, Double, Double, Double)] = (0..<5).map { _ in
                (rng.next(), rng.next(), 0.35 + rng.next() * 0.35, rng.next() * 2 - 1)
            }
            let w = size.width, h = size.height
            // Height field = y + gaussian hills; each contour is found per x by bisection.
            func g(_ x: Double, _ y: Double) -> Double {
                hills.reduce(0.0) { s, hl in
                    let dx = (x - hl.0 * w) / (hl.2 * h * 2.2), dy = (y - hl.1 * h) / (hl.2 * h)
                    return s + hl.3 * exp(-(dx * dx + dy * dy))
                }
            }
            let amp = h * 0.28, pad = h * 0.4, steps = 40
            for k in 0..<lines {
                let target = -pad + (h + 2 * pad) * Double(k) / Double(lines - 1)
                var path = Path()
                for i in 0...steps {
                    let x = w * Double(i) / Double(steps)
                    var lo = -h, hi = 2 * h
                    for _ in 0..<24 {
                        let m = (lo + hi) / 2
                        if m + amp * g(x, m) < target { lo = m } else { hi = m }
                    }
                    if i == 0 { path.move(to: CGPoint(x: x, y: lo)) } else { path.addLine(to: CGPoint(x: x, y: lo)) }
                }
                let index = k % 5 == 0
                ctx.stroke(path, with: .color(index ? c.contourIndex : c.contour), lineWidth: index ? 1.4 : 0.8)
            }
        }
        .background(c.frameEmpty)
        .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
        .clipped()
        .accessibilityHidden(true)
    }
}

/// Small deterministic generator so each placemat always draws the same contours.
struct SeededRandom {
    private var state: UInt64
    init(seed: UInt64) { state = seed &* 6364136223846793005 &+ 1442695040888963407 }
    mutating func next() -> Double {
        state = state &* 6364136223846793005 &+ 1442695040888963407
        return Double(state >> 11) / Double(UInt64(1) << 53)
    }
}

/// The big serif capitals label on the bottom edge, bleeding off it; shrinks to fit one line.
/// It sits above the home indicator, and only the foot of the letters runs past the edge:
/// a small underhang that keeps the bleed without hurting legibility.
struct BleedLabel: View {
    @Environment(\.sheet) var c
    let text: String
    var body: some View {
        ZStack(alignment: .bottomLeading) {
            Color.clear
            Text(text.uppercased())
                .font(SheetFont.label(104)).tracking(-1)
                .lineLimit(1).minimumScaleFactor(0.25)
                .foregroundColor(c.ink)
                .offset(y: 8) // about 8% of the 104 pt size, as on Android
                .accessibilityAddTraits(.isHeader)
        }
        .frame(maxWidth: .infinity)
        .frame(height: 96)
        .overlay(alignment: .top) { Rectangle().fill(c.ink).frame(height: 2) }
        .clipped()
    }
}

struct WarningCard: View {
    @Environment(\.sheet) var c
    let warnings: [String]
    var body: some View {
        if !warnings.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 12) {
                    Rectangle().fill(c.red).frame(width: 10.5, height: 10.5)
                    Text("CHECK").font(SheetFont.section).tracking(2).foregroundColor(c.ink)
                }
                ForEach(warnings, id: \.self) { Text($0).font(.system(size: 15)).foregroundColor(c.ink) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(c.frameEmpty)
            .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
        }
    }
}

struct RadioRow: View {
    @Environment(\.sheet) var c
    let title: String
    let selected: Bool
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    Rectangle().stroke(c.ink, lineWidth: hairline).frame(width: 18, height: 18)
                    if selected { Rectangle().fill(c.ink).frame(width: 8, height: 8) }
                }
                Text(title).font(SheetFont.body).foregroundColor(c.ink)
                Spacer()
            }
            .frame(minHeight: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
