import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct PlateCalculatorSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let exercise: Exercise?
    @State private var weightKg: Double
    let onApplyWeightKg: ((Double) -> Void)?
    let onEditEquipment: (() -> Void)?

    public init(
        exercise: Exercise? = nil,
        weightKg: Double = 60.0,
        onApplyWeightKg: ((Double) -> Void)? = nil,
        onEditEquipment: (() -> Void)? = nil
    ) {
        self.exercise = exercise
        self._weightKg = State(initialValue: weightKg)
        self.onApplyWeightKg = onApplyWeightKg
        self.onEditEquipment = onEditEquipment
    }

    private var unit: WeightUnit { appState.weightUnit }
    private var settings: AppSettings { appState.settings }
    private var eq: Equipment { exercise?.equipment ?? .barbell }
    private var isDumbbell: Bool { eq == .dumbbell }
    private var plateMode: Bool { eq.isBarLoaded || (isDumbbell && settings.dumbbellPlateLoaded) }

    private var barWeight: Double {
        isDumbbell ? settings.dumbbellHandleWeight : settings.barWeightFor(eq)
    }

    private var inventory: [Double: Int] {
        isDumbbell ? settings.dumbbellPlates : settings.plates
    }

    private var shownDisplay: Double {
        (unit.fromKg(weightKg) * 100.0).rounded() / 100.0
    }

    private func applyDisplay(_ display: Double) {
        let kg = Limits.weightKg(unit.toKg(max(0, display)))
        weightKg = kg
        onApplyWeightKg?(kg)
    }

    public var body: some View {
        let load: PlateLoad? = plateMode ? PlateCalculator.compute(target: shownDisplay, bar: barWeight, inventory: inventory) : nil
        let fixedStep = unit == .kg ? 2.5 : 5.0

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(exercise?.displayName ?? "Plate Calculator")
                            .font(.title3.weight(.bold))
                            .foregroundColor(palette.onSurface)
                        Text(subtitleText)
                            .font(.subheadline)
                            .foregroundColor(palette.onSurfaceVariant)
                    }

                    if isDumbbell {
                        Picker("Dumbbell type", selection: Binding(
                            get: { settings.dumbbellPlateLoaded },
                            set: { val in appState.updateSettings { $0.dumbbellPlateLoaded = val } }
                        )) {
                            Text("Fixed dumbbells").tag(false)
                            Text("Plate-loaded").tag(true)
                        }
                        .pickerStyle(.segmented)
                    }

                    // Diagram
                    AppCard {
                        Group {
                            if let load = load {
                                BarbellDiagramView(
                                    load: load,
                                    unit: unit,
                                    plateColors: settings.plateColors,
                                    isHandle: isDumbbell,
                                    height: 145
                                )
                            } else {
                                FixedDumbbellDiagramView(weightText: WeightFormatter.format(shownDisplay), height: 120)
                            }
                        }
                        .padding(.vertical, 12)
                        .padding(.horizontal, 8)
                    }

                    // Big number + stepper using PlateCalculator.step
                    HStack {
                        Button {
                            if let load = load {
                                if let next = PlateCalculator.step(current: load.total, bar: barWeight, inventory: inventory, direction: -1) {
                                    applyDisplay(next)
                                }
                            } else {
                                applyDisplay(max(0, shownDisplay - fixedStep))
                            }
                        } label: {
                            Image(systemName: "minus")
                                .font(.title3.weight(.bold))
                                .foregroundColor(palette.onSecondaryContainer)
                                .frame(width: 48, height: 48)
                                .background(palette.secondaryContainer)
                                .clipShape(Circle())
                        }
                        .accessibilityLabel("Less weight")
                        .buttonStyle(.plain)

                        Spacer()

                        VStack(spacing: 2) {
                            Text("\(WeightFormatter.format(load?.total ?? shownDisplay)) \(unit.label)")
                                .font(.title.weight(.bold).monospacedDigit())
                                .foregroundColor(palette.onSurface)
                            if isDumbbell {
                                Text("each")
                                    .font(.caption)
                                    .foregroundColor(palette.onSurfaceVariant)
                            }
                        }

                        Spacer()

                        Button {
                            if let load = load {
                                if let next = PlateCalculator.step(current: load.total, bar: barWeight, inventory: inventory, direction: 1) {
                                    applyDisplay(next)
                                }
                            } else {
                                applyDisplay(shownDisplay + fixedStep)
                            }
                        } label: {
                            Image(systemName: "plus")
                                .font(.title3.weight(.bold))
                                .foregroundColor(palette.onSecondaryContainer)
                                .frame(width: 48, height: 48)
                                .background(palette.secondaryContainer)
                                .clipShape(Circle())
                        }
                        .accessibilityLabel("More weight")
                        .buttonStyle(.plain)
                    }
                    .padding(.vertical, 4)

                    // Breakdown chips & warnings
                    if let load = load {
                        if load.belowBar {
                            noticeBox("That's lighter than the \(isDumbbell ? "empty handle" : "empty bar") (\(WeightFormatter.format(barWeight)) \(unit.label)).")
                        } else if load.perSide.isEmpty {
                            Text(isDumbbell ? "Just the handle - no plates." : "Just the empty bar - no plates.")
                                .font(.subheadline)
                                .foregroundColor(palette.onSurfaceVariant)
                        } else {
                            Text("On each end")
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(palette.onSurfaceVariant)

                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 105), spacing: 8)], alignment: .leading, spacing: 8) {
                                ForEach(load.grouped, id: \.plate) { item in
                                    HStack(spacing: 6) {
                                        Circle()
                                            .fill(PlateStyle.color(weight: item.plate, unit: unit, overrides: settings.plateColors))
                                            .frame(width: 14, height: 14)
                                            .overlay(Circle().stroke(palette.outlineVariant, lineWidth: 0.7))
                                        Text("\(item.count > 1 ? "\(item.count) × " : "")\(WeightFormatter.format(item.plate)) \(unit.label)")
                                            .font(.caption.weight(.semibold).monospacedDigit())
                                            .foregroundColor(palette.onSurface)
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(palette.surfaceContainer)
                                    .clipShape(Capsule())
                                    .overlay(Capsule().stroke(palette.outlineVariant, lineWidth: 1))
                                }
                            }

                            Text("Load heaviest first, closest to the center. Both ends the same.")
                                .font(.caption)
                                .foregroundColor(palette.onSurfaceVariant)
                        }

                        if !load.exact && !load.belowBar {
                            noticeBox("You don't have plates for exactly \(WeightFormatter.format(shownDisplay)) \(unit.label). The closest you can load is \(WeightFormatter.format(load.total)) \(unit.label).")
                            Button {
                                applyDisplay(load.total)
                            } label: {
                                Text("Use \(WeightFormatter.format(load.total)) \(unit.label)")
                                    .font(.headline)
                                    .foregroundColor(palette.onPrimary)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 46)
                                    .background(palette.primary)
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                            }
                        }
                    }

                    if let onEditEquipment = onEditEquipment {
                        Button("Edit bars & plates") {
                            dismiss()
                            onEditEquipment()
                        }
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(palette.primary)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 4)
                    }
                }
                .padding(20)
            }
            .background(palette.background)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }

    private var subtitleText: String {
        if isDumbbell { return "Per dumbbell" }
        if eq == .plateLoaded {
            return barWeight > 0 ? "Plate loaded - sled \(WeightFormatter.format(barWeight)) \(unit.label)" : "Plate loaded - plates only"
        }
        return "\(eq.label) - bar \(WeightFormatter.format(barWeight)) \(unit.label)"
    }

    private func noticeBox(_ text: String) -> some View {
        Text(text)
            .font(.subheadline)
            .foregroundColor(palette.onTertiaryContainer)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(palette.tertiaryContainer)
            .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}
