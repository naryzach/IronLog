import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Exact port of Android `AppearanceScreen`: live preview with `MuscleMapView` + buttons + chip,
/// ThemeMode picker, BackgroundStyle picker (`Clean`, `Warm`, `Neutral`, `Pure`),
/// 4 ColorSlot preset rows + custom hex picker, and Reset colors to default.
public struct AppearanceView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var pickingSlot: ColorSlot? = nil

    public init() {}

    public var body: some View {
        let settings = appState.settings

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                // Live Preview Card
                AppCard(cornerRadius: 20) {
                    HStack(spacing: 14) {
                        MuscleMapView(
                            primary: [.chest, .quads],
                            secondary: [.frontDelts, .triceps, .abs],
                            showLabels: false
                        )
                        .frame(maxWidth: 145)

                        VStack(alignment: .leading, spacing: 8) {
                            Text("Preview")
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.onSurfaceVariant)

                            Text("Finish")
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(palette.onPrimary)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 9)
                                .background(palette.primary)
                                .clipShape(Capsule())

                            Text("Add set")
                                .font(.subheadline.weight(.medium))
                                .foregroundColor(palette.primary)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .overlay(Capsule().stroke(palette.outlineVariant, lineWidth: 1))

                            Text("Chest")
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.onSecondaryContainer)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 5)
                                .background(palette.secondaryContainer)
                                .clipShape(Capsule())
                        }
                    }
                    .padding(16)
                }

                SectionTitle("Theme")
                Picker("Theme", selection: Binding(
                    get: { settings.theme },
                    set: { m in appState.updateSettings { $0.theme = m } }
                )) {
                    ForEach(ThemeMode.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                .pickerStyle(.segmented)

                SectionTitle("Background")
                Picker("Background", selection: Binding(
                    get: { settings.background },
                    set: { b in appState.updateSettings { $0.background = b } }
                )) {
                    ForEach(BackgroundStyle.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                .pickerStyle(.segmented)

                Text("Clean is white (or near-black) with outlined cards. Warm and Neutral tint the surfaces. Pure is white in light mode and true black in dark mode, best on OLED screens. This applies to both light and dark themes.")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)

                ForEach(ColorSlot.allCases, id: \.self) { slot in
                    colorSlotSection(slot, current: settings.color(for: slot))
                }

                Button("Reset colors to default") {
                    appState.updateSettings {
                        $0.colors = [:]
                        $0.background = .clean
                    }
                }
                .font(.subheadline.weight(.semibold))
                .foregroundColor(palette.primary)
                .padding(.top, 6)
            }
            .padding(16)
            .padding(.bottom, 120)
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle("Appearance & colors")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $pickingSlot) { slot in
            ColorChoiceSheet(
                title: slot.label,
                current: settings.color(for: slot),
                presets: slot.presets,
                defaultARGB: slot.defaultARGB,
                onPick: { argb in appState.updateSettings { $0.setColor(argb, for: slot) } },
                onResetDefault: { appState.updateSettings { $0.setColor(slot.defaultARGB, for: slot) } }
            )
            .environment(\.ironLogPalette, palette)
        }
    }

    private func colorSlotSection(_ slot: ColorSlot, current: UInt32) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(slot.label)
                .font(.subheadline.weight(.semibold))
                .foregroundColor(palette.onSurface)
            Text(slot.hint)
                .font(.caption)
                .foregroundColor(palette.onSurfaceVariant)

            LazyVGrid(columns: [GridItem(.adaptive(minimum: 40), spacing: 10)], alignment: .leading, spacing: 10) {
                ForEach(slot.presets, id: \.self) { argb in
                    ColorSwatch(argb: argb, selected: argb == current) {
                        appState.updateSettings { $0.setColor(argb, for: slot) }
                    }
                }
                if !slot.presets.contains(current) {
                    ColorSwatch(argb: current, selected: true) {
                        pickingSlot = slot
                    }
                }
                Button {
                    pickingSlot = slot
                } label: {
                    Image(systemName: "pencil")
                        .font(.caption.weight(.bold))
                        .foregroundColor(palette.onSurfaceVariant)
                        .frame(width: 36, height: 36)
                        .overlay(Circle().stroke(palette.outline, lineWidth: 1.5))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Custom color")
            }
            .padding(.top, 2)
        }
        .padding(.top, 8)
    }
}

extension ColorSlot: Identifiable {
    public var id: String { rawValue }
}
