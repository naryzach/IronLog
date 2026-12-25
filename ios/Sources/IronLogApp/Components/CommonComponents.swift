import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - AppCard

public struct AppCard<Content: View>: View {
    @Environment(\.ironLogPalette) private var palette
    let containerColor: Color?
    let cornerRadius: CGFloat?
    let content: Content

    public init(
        containerColor: Color? = nil,
        cornerRadius: CGFloat? = nil,
        @ViewBuilder content: () -> Content
    ) {
        self.containerColor = containerColor
        self.cornerRadius = cornerRadius
        self.content = content()
    }

    public var body: some View {
        let radius = palette.isClean ? 10 : (cornerRadius ?? 16)
        let bg = containerColor ?? palette.surfaceContainerLow
        content
            .background(bg)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .stroke(palette.isClean ? palette.outlineVariant : Color.clear, lineWidth: 1)
            )
    }
}

// MARK: - StatTile (auto-shrinking tabular value)

public struct StatTile: View {
    @Environment(\.ironLogPalette) private var palette
    let label: String
    let value: String
    var sub: String? = nil
    var onTap: (() -> Void)? = nil

    public init(_ label: String, value: String, sub: String? = nil, onTap: (() -> Void)? = nil) {
        self.label = label
        self.value = value
        self.sub = sub
        self.onTap = onTap
    }

    public var body: some View {
        let card = AppCard(containerColor: palette.surfaceContainer) {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.caption.weight(.medium))
                    .foregroundColor(palette.onSurfaceVariant)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Text(value)
                    .font(.title3.weight(.bold).monospacedDigit())
                    .foregroundColor(palette.onSurface)
                    .lineLimit(1)
                    .minimumScaleFactor(0.55)
                if let sub = sub {
                    Text(sub)
                        .font(.caption2)
                        .foregroundColor(palette.onSurfaceVariant)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
        }
        if let onTap = onTap {
            Button(action: onTap) { card }.buttonStyle(.plain)
        } else {
            card
        }
    }
}

// MARK: - SectionTitle

public struct SectionTitle: View {
    @Environment(\.ironLogPalette) private var palette
    let text: String

    public init(_ text: String) {
        self.text = text
    }

    public var body: some View {
        Text(text)
            .font(.headline.weight(.semibold))
            .foregroundColor(palette.onSurface)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 12)
            .padding(.bottom, 4)
    }
}

// MARK: - EmptyStateView

public struct EmptyStateView<Action: View>: View {
    @Environment(\.ironLogPalette) private var palette
    let systemImage: String
    let title: String
    let message: String
    let action: Action

    public init(
        systemImage: String,
        title: String,
        message: String,
        @ViewBuilder action: () -> Action = { EmptyView() }
    ) {
        self.systemImage = systemImage
        self.title = title
        self.message = message
        self.action = action()
    }

    public var body: some View {
        VStack(spacing: 10) {
            Image(systemName: systemImage)
                .font(.system(size: 44))
                .foregroundColor(palette.outline)
            Text(title)
                .font(.headline.weight(.semibold))
                .foregroundColor(palette.onSurface)
                .multilineTextAlignment(.center)
            Text(message)
                .font(.subheadline)
                .foregroundColor(palette.onSurfaceVariant)
                .multilineTextAlignment(.center)
            action.padding(.top, 4)
        }
        .frame(maxWidth: .infinity)
        .padding(32)
    }
}

// MARK: - CompactField (pill numeric input matching Android)

public struct CompactField: View {
    @Environment(\.ironLogPalette) private var palette
    @Binding var text: String
    let placeholder: String
    var decimal: Bool = false
    var highlight: Bool = false

    public init(text: Binding<String>, placeholder: String, decimal: Bool = false, highlight: Bool = false) {
        self._text = text
        self.placeholder = placeholder
        self.decimal = decimal
        self.highlight = highlight
    }

    public var body: some View {
        TextField(placeholder, text: $text)
            .keyboardType(decimal ? .decimalPad : .numberPad)
            .multilineTextAlignment(.center)
            .font(.subheadline.weight(.semibold).monospacedDigit())
            .foregroundColor(palette.onSurface)
            .frame(height: 36)
            .padding(.horizontal, 6)
            .background(highlight ? palette.primary.opacity(0.14) : palette.surfaceContainerHighest)
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

// MARK: - Date & Text Formatters

public enum Fmt {
    private static let monthFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "MMMM yyyy"
        return f
    }()
    private static let shortDayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "MMM d"
        return f
    }()
    private static let shortDayYearFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "MMM d, yyyy"
        return f
    }()
    private static let weekdayDayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "EEE, MMM d"
        return f
    }()
    private static let fullDateFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateStyle = .full
        f.timeStyle = .none
        return f
    }()
    private static let timeFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateStyle = .none
        f.timeStyle = .short
        return f
    }()
    private static let todayHeaderFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "EEEE, MMMM d"
        return f
    }()

    public static func todayHeader(_ date: Date = Date()) -> String {
        todayHeaderFormatter.string(from: date)
    }

    public static func month(_ millis: Int64) -> String {
        monthFormatter.string(from: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }

    public static func shortDay(_ date: Date) -> String {
        shortDayFormatter.string(from: date)
    }

    public static func shortDayYear(_ date: Date) -> String {
        shortDayYearFormatter.string(from: date)
    }

    public static func fullDate(_ millis: Int64) -> String {
        fullDateFormatter.string(from: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }

    public static func time(_ millis: Int64) -> String {
        timeFormatter.string(from: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }

    public static func relativeDay(_ millis: Int64) -> String {
        let date = Date(timeIntervalSince1970: Double(millis) / 1000.0)
        let cal = Calendar.current
        if cal.isDateInToday(date) { return "Today" }
        if cal.isDateInYesterday(date) { return "Yesterday" }
        return weekdayDayFormatter.string(from: date)
    }

    public static func setText(_ set: WorkoutSet, track: TrackType, unit: WeightUnit, withRpe: Bool = false) -> String {
        let base: String
        switch track {
        case .duration:
            base = WeightFormatter.formatDuration(Int64(set.durationSec))
        case .bodyweightReps:
            if set.weightKg > 0 {
                base = "+\(WeightFormatter.formatKg(set.weightKg, unit: unit)) \(unit.label) × \(set.reps)"
            } else {
                base = "BW × \(set.reps)"
            }
        case .weightReps:
            if set.weightKg > 0 {
                base = "\(WeightFormatter.formatKg(set.weightKg, unit: unit)) \(unit.label) × \(set.reps)"
            } else {
                base = "\(set.reps) reps"
            }
        }
        if withRpe, let rpe = set.rpe {
            return "\(base)  @\(WeightFormatter.format(rpe))"
        }
        return base
    }

    public static func previousText(_ prev: WorkoutSet?, unit: WeightUnit, track: TrackType) -> String {
        guard let p = prev else { return "-" }
        switch track {
        case .duration: return "\(p.durationSec)s"
        case .bodyweightReps:
            return p.weightKg == 0 ? "BW × \(p.reps)" : "+\(WeightFormatter.formatKg(p.weightKg, unit: unit)) × \(p.reps)"
        case .weightReps:
            return "\(WeightFormatter.formatKg(p.weightKg, unit: unit)) × \(p.reps)"
        }
    }

    public static func setTypeColor(_ type: SetType, palette: IronLogPalette) -> Color {
        switch type {
        case .warmup: return palette.tertiary
        case .drop: return palette.secondary
        case .failure: return palette.error
        case .normal: return palette.onSurface
        }
    }
}

// MARK: - Color Swatch & Custom Hex Picker Sheet

public struct ColorSwatch: View {
    @Environment(\.ironLogPalette) private var palette
    let argb: UInt32
    let selected: Bool
    let onTap: () -> Void

    public init(argb: UInt32, selected: Bool, onTap: @escaping () -> Void) {
        self.argb = argb
        self.selected = selected
        self.onTap = onTap
    }

    public var body: some View {
        Button(action: onTap) {
            ZStack {
                Circle()
                    .fill(Color(argb: argb))
                    .frame(width: 34, height: 34)
                    .overlay(Circle().stroke(palette.outlineVariant, lineWidth: 1))
                if selected {
                    Image(systemName: "checkmark")
                        .font(.caption.weight(.bold))
                        .foregroundColor(PlateStyle.onColor(argb: argb))
                }
            }
            .padding(2)
            .overlay(
                Circle().stroke(selected ? palette.primary : Color.clear, lineWidth: 2)
            )
        }
        .buttonStyle(.plain)
    }
}

public struct ColorChoiceSheet: View {
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let title: String
    let presets: [UInt32]
    let defaultARGB: UInt32
    let onPick: (UInt32) -> Void
    let onResetDefault: (() -> Void)?

    @State private var hexInput: String
    @State private var currentARGB: UInt32

    public init(
        title: String,
        current: UInt32,
        presets: [UInt32],
        defaultARGB: UInt32,
        onPick: @escaping (UInt32) -> Void,
        onResetDefault: (() -> Void)? = nil
    ) {
        self.title = title
        self.presets = presets
        self.defaultARGB = defaultARGB
        self.onPick = onPick
        self.onResetDefault = onResetDefault
        self._currentARGB = State(initialValue: current)
        self._hexInput = State(initialValue: RGBColor(argb: current).hexString)
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                HStack(spacing: 12) {
                    Circle()
                        .fill(Color(argb: currentARGB))
                        .frame(width: 44, height: 44)
                        .overlay(Circle().stroke(palette.outlineVariant, lineWidth: 1))
                    TextField("#2563EB", text: $hexInput)
                        .textInputAutocapitalization(.characters)
                        .autocorrectionDisabled()
                        .font(.body.monospaced())
                        .padding(10)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .onChange(of: hexInput) { newVal in
                            if let parsed = RGBColor.parseHex(newVal) {
                                currentARGB = parsed
                            }
                        }
                }

                LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 6), spacing: 12) {
                    ForEach(presets, id: \.self) { argb in
                        ColorSwatch(argb: argb, selected: argb == currentARGB) {
                            currentARGB = argb
                            hexInput = RGBColor(argb: argb).hexString
                        }
                    }
                }

                if let onResetDefault = onResetDefault {
                    Button("Reset to default") {
                        onResetDefault()
                        dismiss()
                    }
                    .foregroundColor(palette.primary)
                    .padding(.top, 4)
                }

                Spacer()
            }
            .padding(20)
            .background(palette.background)
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        onPick(currentARGB)
                        dismiss()
                    }
                    .fontWeight(.semibold)
                }
            }
        }
    }
}

public extension View {
    @ViewBuilder
    func compatNavigationDestination<V: Hashable, D: View>(
        item: Binding<V?>,
        @ViewBuilder destination: @escaping (V) -> D
    ) -> some View {
        let isPresented = Binding<Bool>(
            get: { item.wrappedValue != nil },
            set: { if !$0 { item.wrappedValue = nil } }
        )
        self.navigationDestination(isPresented: isPresented) {
            if let value = item.wrappedValue {
                destination(value)
            }
        }
    }
}
