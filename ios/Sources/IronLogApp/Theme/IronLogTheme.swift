import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Color Helpers & HSL Math

public extension Color {
    init(argb: UInt32) {
        let a = Double((argb >> 24) & 0xFF) / 255.0
        let r = Double((argb >> 16) & 0xFF) / 255.0
        let g = Double((argb >> 8) & 0xFF) / 255.0
        let b = Double(argb & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a)
    }

    init(hex24: UInt32, alpha: Double = 1.0) {
        let r = Double((hex24 >> 16) & 0xFF) / 255.0
        let g = Double((hex24 >> 8) & 0xFF) / 255.0
        let b = Double(hex24 & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

public struct RGBColor: Equatable, Sendable {
    public let r: Double
    public let g: Double
    public let b: Double

    public init(argb: UInt32) {
        self.r = Double((argb >> 16) & 0xFF) / 255.0
        self.g = Double((argb >> 8) & 0xFF) / 255.0
        self.b = Double(argb & 0xFF) / 255.0
    }

    public init(r: Double, g: Double, b: Double) {
        self.r = min(1.0, max(0.0, r))
        self.g = min(1.0, max(0.0, g))
        self.b = min(1.0, max(0.0, b))
    }

    public var color: Color {
        Color(.sRGB, red: r, green: g, blue: b, opacity: 1.0)
    }

    public var argb: UInt32 {
        let ri = UInt32((r * 255.0).rounded()) & 0xFF
        let gi = UInt32((g * 255.0).rounded()) & 0xFF
        let bi = UInt32((b * 255.0).rounded()) & 0xFF
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi
    }

    public var hexString: String {
        String(format: "#%06X", argb & 0x00FFFFFF)
    }

    public static func parseHex(_ raw: String) -> UInt32? {
        let cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "#", with: "")
            .uppercased()
        guard cleaned.count == 6, let rgb = UInt32(cleaned, radix: 16) else { return nil }
        return 0xFF000000 | rgb
    }

    public var relativeLuminance: Double {
        func linear(_ c: Double) -> Double {
            c <= 0.03928 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)
    }

    public func contrast(with other: RGBColor) -> Double {
        let l1 = max(relativeLuminance, other.relativeLuminance)
        let l2 = min(relativeLuminance, other.relativeLuminance)
        return (l1 + 0.05) / (l2 + 0.05)
    }

    public func toHSL() -> (h: Double, s: Double, l: Double) {
        let maxV = max(r, max(g, b))
        let minV = min(r, min(g, b))
        let d = maxV - minV
        let l = (maxV + minV) / 2.0
        let s: Double
        if d == 0 {
            s = 0
        } else {
            s = d / (1.0 - abs(2.0 * l - 1.0))
        }
        var h: Double = 0
        if d != 0 {
            if maxV == r {
                h = 60.0 * (((g - b) / d).truncatingRemainder(dividingBy: 6.0))
            } else if maxV == g {
                h = 60.0 * (((b - r) / d) + 2.0)
            } else {
                h = 60.0 * (((r - g) / d) + 4.0)
            }
        }
        if h < 0 { h += 360.0 }
        return (h, min(1.0, max(0.0, s)), min(1.0, max(0.0, l)))
    }

    public static func fromHSL(h: Double, s: Double, l: Double) -> RGBColor {
        let cs = min(1.0, max(0.0, s))
        let cl = min(1.0, max(0.0, l))
        let c = (1.0 - abs(2.0 * cl - 1.0)) * cs
        let x = c * (1.0 - abs((h / 60.0).truncatingRemainder(dividingBy: 2.0) - 1.0))
        let m = cl - c / 2.0
        let (r1, g1, b1): (Double, Double, Double)
        switch h {
        case 0..<60: (r1, g1, b1) = (c, x, 0)
        case 60..<120: (r1, g1, b1) = (x, c, 0)
        case 120..<180: (r1, g1, b1) = (0, c, x)
        case 180..<240: (r1, g1, b1) = (0, x, c)
        case 240..<300: (r1, g1, b1) = (x, 0, c)
        default: (r1, g1, b1) = (c, 0, x)
        }
        return RGBColor(r: r1 + m, g: g1 + m, b: b1 + m)
    }

    public func lightened(by delta: Double) -> RGBColor {
        let hsl = toHSL()
        return RGBColor.fromHSL(h: hsl.h, s: hsl.s, l: hsl.l + delta)
    }

    public static func lerp(_ a: RGBColor, _ b: RGBColor, t: Double) -> RGBColor {
        let ct = min(1.0, max(0.0, t))
        return RGBColor(
            r: a.r + (b.r - a.r) * ct,
            g: a.g + (b.g - a.g) * ct,
            b: a.b + (b.b - a.b) * ct
        )
    }
}

// MARK: - Palette Engine (Exact Port of Android Theme.kt)

public struct IronLogPalette: Equatable, Sendable {
    public let isDark: Bool
    public let isClean: Bool
    public let backgroundStyle: BackgroundStyle

    public let primary: Color
    public let onPrimary: Color
    public let primaryContainer: Color
    public let onPrimaryContainer: Color

    public let secondary: Color
    public let onSecondary: Color
    public let secondaryContainer: Color
    public let onSecondaryContainer: Color

    public let tertiary: Color
    public let tertiaryContainer: Color
    public let onTertiaryContainer: Color

    public let error: Color
    public let success: Color

    public let background: Color
    public let onBackground: Color
    public let surface: Color
    public let onSurface: Color
    public let surfaceVariant: Color
    public let onSurfaceVariant: Color

    public let surfaceContainerLowest: Color
    public let surfaceContainerLow: Color
    public let surfaceContainer: Color
    public let surfaceContainerHigh: Color
    public let surfaceContainerHighest: Color
    public let surfaceContainerLowRGB: RGBColor

    public let outline: Color
    public let outlineVariant: Color

    public let inverseSurface: Color
    public let inverseOnSurface: Color

    // Extra colors (muscles & body diagram)
    public let muscleHotRGB: RGBColor
    public let muscleWarmRGB: RGBColor
    public let muscleIdleRGB: RGBColor
    public let muscleHot: Color
    public let muscleWarm: Color
    public let muscleIdle: Color
    public let body: Color
    public let bodyOutline: Color

    public var cardCornerRadius: CGFloat { isClean ? 10 : 16 }
    public var largeCardCornerRadius: CGFloat { isClean ? 10 : 20 }

    private struct Tones {
        let main: Color
        let onMain: Color
        let container: Color
        let onContainer: Color
    }

    private static func deriveTones(seed: RGBColor, dark: Bool) -> Tones {
        let hsl = seed.toHSL()
        let h = hsl.h
        let s = min(0.95, max(0.25, hsl.s))
        if !dark {
            var l = min(0.50, max(0.28, hsl.l))
            var main = RGBColor.fromHSL(h: h, s: s, l: l)
            let white = RGBColor(r: 1, g: 1, b: 1)
            while white.contrast(with: main) < 4.5 && l > 0.12 {
                l -= 0.02
                main = RGBColor.fromHSL(h: h, s: s, l: l)
            }
            return Tones(
                main: main.color,
                onMain: .white,
                container: RGBColor.fromHSL(h: h, s: s * 0.85, l: 0.90).color,
                onContainer: RGBColor.fromHSL(h: h, s: s, l: 0.14).color
            )
        } else {
            return Tones(
                main: RGBColor.fromHSL(h: h, s: s, l: 0.76).color,
                onMain: RGBColor.fromHSL(h: h, s: s, l: 0.12).color,
                container: RGBColor.fromHSL(h: h, s: s * 0.8, l: 0.26).color,
                onContainer: RGBColor.fromHSL(h: h, s: s * 0.7, l: 0.90).color
            )
        }
    }

    private struct Surfaces {
        let bg, onBg, variant, onVariant: UInt32
        let lowest, low, container, high, highest: UInt32
        let outline, outlineVariant: UInt32
        let body, bodyOutline, muscleIdle: UInt32
    }

    private static func surfaces(dark: Bool, style: BackgroundStyle) -> Surfaces {
        switch (dark, style) {
        case (false, .clean):
            return Surfaces(bg: 0xFFFFFFFF, onBg: 0xFF111827, variant: 0xFFF3F4F6, onVariant: 0xFF4B5563, lowest: 0xFFFFFFFF, low: 0xFFFFFFFF, container: 0xFFF9FAFB, high: 0xFFF3F4F6, highest: 0xFFECEEF1, outline: 0xFF9CA3AF, outlineVariant: 0xFFE5E7EB, body: 0xFFECEFF3, bodyOutline: 0xFF111827, muscleIdle: 0xFFD9DDE3)
        case (true, .clean):
            return Surfaces(bg: 0xFF0B0D10, onBg: 0xFFE5E7EB, variant: 0xFF1F2329, onVariant: 0xFF9CA3AF, lowest: 0xFF0B0D10, low: 0xFF111418, container: 0xFF15181D, high: 0xFF1C2025, highest: 0xFF252A31, outline: 0xFF6B7280, outlineVariant: 0xFF262B33, body: 0xFF1F2329, bodyOutline: 0xFFD1D5DB, muscleIdle: 0xFF3A404A)
        case (false, .warm):
            return Surfaces(bg: 0xFFFBF8F5, onBg: 0xFF1F1B18, variant: 0xFFEFE5DD, onVariant: 0xFF51453C, lowest: 0xFFFFFFFF, low: 0xFFF7F1EC, container: 0xFFF2EBE5, high: 0xFFECE4DD, highest: 0xFFE6DDD5, outline: 0xFF85746A, outlineVariant: 0xFFD7C8BD, body: 0xFFEFE6DE, bodyOutline: 0xFF3B2F2F, muscleIdle: 0xFFD9CDC2)
        case (false, .neutral):
            return Surfaces(bg: 0xFFF9F9F9, onBg: 0xFF1B1B1B, variant: 0xFFE7E7E7, onVariant: 0xFF4A4A4A, lowest: 0xFFFFFFFF, low: 0xFFF3F3F3, container: 0xFFEEEEEE, high: 0xFFE8E8E8, highest: 0xFFE2E2E2, outline: 0xFF7A7A7A, outlineVariant: 0xFFCFCFCF, body: 0xFFECECEC, bodyOutline: 0xFF333333, muscleIdle: 0xFFD6D6D6)
        case (false, .pure):
            return Surfaces(bg: 0xFFFFFFFF, onBg: 0xFF111111, variant: 0xFFEDEDED, onVariant: 0xFF4A4A4A, lowest: 0xFFFFFFFF, low: 0xFFF7F7F7, container: 0xFFF2F2F2, high: 0xFFECECEC, highest: 0xFFE6E6E6, outline: 0xFF767676, outlineVariant: 0xFFD0D0D0, body: 0xFFEFEFEF, bodyOutline: 0xFF222222, muscleIdle: 0xFFD6D6D6)
        case (true, .warm):
            return Surfaces(bg: 0xFF14110F, onBg: 0xFFEBE0DA, variant: 0xFF51453C, onVariant: 0xFFD7C8BD, lowest: 0xFF0F0C0A, low: 0xFF1C1816, container: 0xFF201B18, high: 0xFF2B2522, highest: 0xFF36302C, outline: 0xFFA08F84, outlineVariant: 0xFF51453C, body: 0xFF332D29, bodyOutline: 0xFFD9CDC2, muscleIdle: 0xFF4A413A)
        case (true, .neutral):
            return Surfaces(bg: 0xFF121212, onBg: 0xFFE6E6E6, variant: 0xFF3D3D3D, onVariant: 0xFFCFCFCF, lowest: 0xFF0D0D0D, low: 0xFF1A1A1A, container: 0xFF1E1E1E, high: 0xFF282828, highest: 0xFF333333, outline: 0xFF9A9A9A, outlineVariant: 0xFF444444, body: 0xFF2E2E2E, bodyOutline: 0xFFCFCFCF, muscleIdle: 0xFF454545)
        case (true, .pure):
            return Surfaces(bg: 0xFF000000, onBg: 0xFFE8E8E8, variant: 0xFF2A2A2A, onVariant: 0xFFCCCCCC, lowest: 0xFF000000, low: 0xFF0C0C0C, container: 0xFF121212, high: 0xFF1A1A1A, highest: 0xFF242424, outline: 0xFF8E8E8E, outlineVariant: 0xFF333333, body: 0xFF1E1E1E, bodyOutline: 0xFFCFCFCF, muscleIdle: 0xFF3A3A3A)
        }
    }

    public static func build(settings: AppSettings, systemColorScheme: ColorScheme) -> IronLogPalette {
        let dark: Bool
        switch settings.theme {
        case .system: dark = (systemColorScheme == .dark)
        case .light: dark = false
        case .dark: dark = true
        }
        let sf = surfaces(dark: dark, style: settings.background)
        let p = deriveTones(seed: RGBColor(argb: settings.color(for: .accent)), dark: dark)
        let s = deriveTones(seed: RGBColor(argb: settings.color(for: .secondary)), dark: dark)

        let rawHot = RGBColor(argb: settings.color(for: .musclePrimary))
        let rawWarm = RGBColor(argb: settings.color(for: .muscleSecondary))
        let hotRGB = dark ? rawHot.lightened(by: 0.08) : rawHot
        let warmRGB = dark ? rawWarm.lightened(by: 0.08) : rawWarm
        let idleRGB = RGBColor(argb: sf.muscleIdle)

        return IronLogPalette(
            isDark: dark,
            isClean: settings.background == .clean,
            backgroundStyle: settings.background,
            primary: p.main,
            onPrimary: p.onMain,
            primaryContainer: p.container,
            onPrimaryContainer: p.onContainer,
            secondary: s.main,
            onSecondary: s.onMain,
            secondaryContainer: s.container,
            onSecondaryContainer: s.onContainer,
            tertiary: Color(argb: dark ? 0xFFD6C961 : 0xFF6A5F00),
            tertiaryContainer: Color(argb: dark ? 0xFF4F4700 : 0xFFF3E57A),
            onTertiaryContainer: Color(argb: dark ? 0xFFF3E57A : 0xFF211C00),
            error: Color(argb: dark ? 0xFFFFB4AB : 0xFFBA1A1A),
            success: Color(argb: dark ? 0xFF55C987 : 0xFF2E9E5B),
            background: Color(argb: sf.bg),
            onBackground: Color(argb: sf.onBg),
            surface: Color(argb: sf.bg),
            onSurface: Color(argb: sf.onBg),
            surfaceVariant: Color(argb: sf.variant),
            onSurfaceVariant: Color(argb: sf.onVariant),
            surfaceContainerLowest: Color(argb: sf.lowest),
            surfaceContainerLow: Color(argb: sf.low),
            surfaceContainer: Color(argb: sf.container),
            surfaceContainerHigh: Color(argb: sf.high),
            surfaceContainerHighest: Color(argb: sf.highest),
            surfaceContainerLowRGB: RGBColor(argb: sf.low),
            outline: Color(argb: sf.outline),
            outlineVariant: Color(argb: sf.outlineVariant),
            inverseSurface: Color(argb: dark ? 0xFFE5E7EB : 0xFF1F2329),
            inverseOnSurface: Color(argb: dark ? 0xFF111418 : 0xFFF9FAFB),
            muscleHotRGB: hotRGB,
            muscleWarmRGB: warmRGB,
            muscleIdleRGB: idleRGB,
            muscleHot: hotRGB.color,
            muscleWarm: warmRGB.color,
            muscleIdle: idleRGB.color,
            body: Color(argb: sf.body),
            bodyOutline: Color(argb: sf.bodyOutline)
        )
    }

    public func muscleHeatColor(level: Double) -> Color {
        let l = min(1.0, max(0.0, level))
        if l <= 0.001 { return muscleIdle }
        if l < 0.5 { return RGBColor.lerp(muscleIdleRGB, muscleWarmRGB, t: l / 0.5).color }
        return RGBColor.lerp(muscleWarmRGB, muscleHotRGB, t: (l - 0.5) / 0.5).color
    }
}

// MARK: - Superset Colors (Exact Port of Android SupersetColors.kt)

public enum SupersetColors {
    private static let lightRGB: [RGBColor] = [
        RGBColor(argb: 0xFF2F6FDE),
        RGBColor(argb: 0xFFE0700F),
        RGBColor(argb: 0xFF8A4FD3),
        RGBColor(argb: 0xFF1F9A55),
        RGBColor(argb: 0xFFD63A6E),
        RGBColor(argb: 0xFF0E8FA3),
    ]
    private static let darkRGB: [RGBColor] = [
        RGBColor(argb: 0xFF7DA9FF),
        RGBColor(argb: 0xFFFFA95C),
        RGBColor(argb: 0xFFC6A0FF),
        RGBColor(argb: 0xFF6ED49A),
        RGBColor(argb: 0xFFFF8DB0),
        RGBColor(argb: 0xFF5DD3E6),
    ]

    public static func rgb(slot: Int, dark: Bool) -> RGBColor {
        let idx = ((slot % SupersetMarks.slots) + SupersetMarks.slots) % SupersetMarks.slots
        return dark ? darkRGB[idx] : lightRGB[idx]
    }

    public static func color(slot: Int, palette: IronLogPalette) -> Color {
        rgb(slot: slot, dark: palette.isDark).color
    }

    /// 9% blend of the superset accent over the card background.
    public static func tintedCardColor(slot: Int, palette: IronLogPalette) -> Color {
        let accent = rgb(slot: slot, dark: palette.isDark)
        return RGBColor.lerp(palette.surfaceContainerLowRGB, accent, t: 0.09).color
    }
}

// MARK: - Plate Style (Exact Port of Android PlateStyle)

public enum PlateStyle {
    public static let platePresets: [UInt32] = [
        0xFFD32F2F, 0xFFF57C00, 0xFFF2C300, 0xFF2E9E5B, 0xFF1E5FBF, 0xFF7B1FA2,
        0xFFE91E63, 0xFF00897B, 0xFFF2F2F2, 0xFFBDBDBD, 0xFF6B7683, 0xFF2B2F3A,
    ]

    public static func argb(weight: Double, unit: WeightUnit, overrides: [Double: UInt32]) -> UInt32 {
        if let match = overrides.first(where: { abs($0.key - weight) < 0.005 }) {
            return match.value
        }
        return standardARGB(weight: weight, unit: unit)
    }

    public static func color(weight: Double, unit: WeightUnit, overrides: [Double: UInt32]) -> Color {
        Color(argb: argb(weight: weight, unit: unit, overrides: overrides))
    }

    public static func standardARGB(weight: Double, unit: WeightUnit) -> UInt32 {
        if unit == .kg {
            if weight >= 25 { return 0xFFD32F2F }
            if weight >= 20 { return 0xFF1E5FBF }
            if weight >= 15 { return 0xFFF2C300 }
            if weight >= 10 { return 0xFF2E9E5B }
            if weight >= 5 { return 0xFFF2F2F2 }
            if weight >= 2.5 { return 0xFFB71C1C }
            if weight >= 2 { return 0xFF1E5FBF }
            if weight >= 1.5 { return 0xFFF2C300 }
            if weight >= 1 { return 0xFF2E9E5B }
            return 0xFFBDBDBD
        } else {
            if weight >= 45 { return 0xFF1E5FBF }
            if weight >= 35 { return 0xFFF2C300 }
            if weight >= 25 { return 0xFF2E9E5B }
            if weight >= 10 { return 0xFFF2F2F2 }
            if weight >= 5 { return 0xFFD32F2F }
            return 0xFFBDBDBD
        }
    }

    public static func onColor(argb: UInt32) -> Color {
        let rgb = RGBColor(argb: argb)
        return (rgb.r * 0.299 + rgb.g * 0.587 + rgb.b * 0.114 > 0.62) ? Color(argb: 0xFF1B1B1B) : .white
    }

    public static func diameterFraction(weight: Double, unit: WeightUnit) -> CGFloat {
        let ref = unit == .kg ? 20.0 : 45.0
        return CGFloat(max(0.34, min(1.0, sqrt(weight / ref))))
    }

    public static func thicknessFraction(weight: Double, unit: WeightUnit) -> CGFloat {
        let ref = unit == .kg ? 25.0 : 45.0
        return CGFloat(0.45 + 0.55 * min(1.0, sqrt(weight / ref)))
    }
}

// MARK: - Environment Injection

private struct IronLogPaletteKey: EnvironmentKey {
    static let defaultValue: IronLogPalette = IronLogPalette.build(settings: AppSettings(), systemColorScheme: .light)
}

public extension EnvironmentValues {
    var ironLogPalette: IronLogPalette {
        get { self[IronLogPaletteKey.self] }
        set { self[IronLogPaletteKey.self] = newValue }
    }
}
