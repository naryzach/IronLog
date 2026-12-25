import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

private func defaultCalcWeightText(_ weightKg: Double, unit: WeightUnit) -> String {
    weightKg > 0 ? WeightFormatter.formatKg(weightKg, unit: unit) : (unit == .kg ? "60" : "135")
}

private func defaultCalcRepsText(_ reps: Int) -> String {
    reps > 0 ? "\(reps)" : "5"
}

// MARK: - Embedded Collapsible 1RM Calculator Card

public struct OneRmCalculatorCard: View {
    @Environment(\.ironLogPalette) private var palette
    let unit: WeightUnit
    let defaultFormula: OneRmFormula
    let initialWeightKg: Double
    let initialReps: Int
    let seedKey: String
    let forceCollapsed: Bool

    @State private var expanded: Bool = false
    @State private var userEdited: Bool = false
    @State private var weightText: String
    @State private var repsText: String
    @State private var formula: OneRmFormula
    @State private var seenSeed: String

    public init(
        unit: WeightUnit,
        defaultFormula: OneRmFormula = .epley,
        initialWeightKg: Double = 0.0,
        initialReps: Int = 5,
        seedKey: String = "",
        forceCollapsed: Bool = false
    ) {
        self.unit = unit
        self.defaultFormula = defaultFormula
        self.initialWeightKg = initialWeightKg
        self.initialReps = initialReps
        self.seedKey = seedKey
        self.forceCollapsed = forceCollapsed
        self._weightText = State(initialValue: defaultCalcWeightText(initialWeightKg, unit: unit))
        self._repsText = State(initialValue: defaultCalcRepsText(initialReps))
        self._formula = State(initialValue: defaultFormula)
        self._seenSeed = State(initialValue: seedKey)
    }

    private var parsedWeight: Double {
        max(0, Limits.number(weightText) ?? 0)
    }

    private var parsedReps: Int {
        Limits.whole(Limits.number(repsText) ?? 0, max: 1000)
    }

    private var oneRm: Double {
        (parsedWeight > 0 && parsedReps > 0) ? OneRepMax.calculate(weight: parsedWeight, reps: parsedReps, formula: formula) : 0
    }

    public var body: some View {
        let isExpanded = expanded && !forceCollapsed
        AppCard(cornerRadius: 20) {
            VStack(spacing: 0) {
                Button {
                    guard !forceCollapsed else { return }
                    withAnimation(.easeInOut(duration: 0.2)) {
                        expanded.toggle()
                        if !expanded { userEdited = false }
                    }
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "function")
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(palette.primary)
                        Text("1RM Calculator")
                            .font(.headline.weight(.bold))
                            .foregroundColor(palette.onSurface)
                        Spacer()
                        if oneRm > 0 {
                            Text("1RM: \(WeightFormatter.format(oneRm)) \(unit.label)")
                                .font(.caption.weight(.bold).monospacedDigit())
                                .foregroundColor(palette.onPrimaryContainer)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(palette.primaryContainer)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                        Image(systemName: isExpanded ? "chevron.up" : "chevron.down")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.onSurfaceVariant)
                    }
                    .padding(14)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)

                if isExpanded {
                    OneRmCalculatorBody(
                        weightText: $weightText,
                        repsText: $repsText,
                        formula: $formula,
                        unit: unit,
                        oneRm: oneRm,
                        onUserEdit: { userEdited = true }
                    )
                    .padding([.horizontal, .bottom], 14)
                }
            }
        }
        .onChange(of: forceCollapsed) { collapsed in
            if collapsed {
                expanded = false
                userEdited = false
            }
        }
        .onChange(of: seedKey) { newSeed in
            if seenSeed != newSeed {
                seenSeed = newSeed
                userEdited = false
                weightText = defaultCalcWeightText(initialWeightKg, unit: unit)
                repsText = defaultCalcRepsText(initialReps)
            }
        }
        .onChange(of: initialWeightKg) { _ in
            if !expanded || !userEdited {
                weightText = defaultCalcWeightText(initialWeightKg, unit: unit)
            }
        }
        .onChange(of: initialReps) { _ in
            if !expanded || !userEdited {
                repsText = defaultCalcRepsText(initialReps)
            }
        }
    }
}

// MARK: - Modal 1RM Calculator Sheet

public struct OneRmCalculatorSheet: View {
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let unit: WeightUnit
    @State private var weightText: String
    @State private var repsText: String
    @State private var formula: OneRmFormula

    public init(unit: WeightUnit, defaultFormula: OneRmFormula = .epley, initialWeightKg: Double = 0, initialReps: Int = 5) {
        self.unit = unit
        self._weightText = State(initialValue: defaultCalcWeightText(initialWeightKg, unit: unit))
        self._repsText = State(initialValue: defaultCalcRepsText(initialReps))
        self._formula = State(initialValue: defaultFormula)
    }

    private var oneRm: Double {
        let w = max(0, Limits.number(weightText) ?? 0)
        let r = Limits.whole(Limits.number(repsText) ?? 0, max: 1000)
        return (w > 0 && r > 0) ? OneRepMax.calculate(weight: w, reps: r, formula: formula) : 0
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                OneRmCalculatorBody(
                    weightText: $weightText,
                    repsText: $repsText,
                    formula: $formula,
                    unit: unit,
                    oneRm: oneRm,
                    onUserEdit: {}
                )
                .padding(20)
            }
            .background(palette.background)
            .keyboardDone()
            .navigationTitle("1RM Calculator")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

// MARK: - Shared Calculator Content

private struct OneRmCalculatorBody: View {
    @Environment(\.ironLogPalette) private var palette
    @Binding var weightText: String
    @Binding var repsText: String
    @Binding var formula: OneRmFormula
    let unit: WeightUnit
    let oneRm: Double
    let onUserEdit: () -> Void

    private var step: Double { unit == .kg ? 2.5 : 5.0 }
    private var curWeight: Double { max(0, Limits.number(weightText) ?? 0) }
    private var curReps: Int { Limits.whole(Limits.number(repsText) ?? 0, max: 1000) }

    private let percentages: [(Double, String)] = [
        (1.00, "1 rep"),
        (0.95, "2 reps"),
        (0.90, "3-4 reps"),
        (0.85, "5-6 reps"),
        (0.80, "7-8 reps"),
        (0.75, "9-10 reps"),
        (0.70, "11-12 reps"),
        (0.65, "13-15 reps"),
        (0.60, "16-18 reps"),
        (0.50, "Speed / Warm-up"),
    ]

    var body: some View {
        VStack(spacing: 12) {
            HStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Weight (\(unit.label))")
                        .font(.caption)
                        .foregroundColor(palette.onSurfaceVariant)
                    HStack(spacing: 4) {
                        stepBtn("minus", "Less weight") {
                            onUserEdit()
                            weightText = WeightFormatter.format(max(0, curWeight - step))
                        }
                        TextField("0", text: $weightText)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.center)
                            .font(.body.weight(.bold).monospacedDigit())
                            .frame(height: 38)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .onChange(of: weightText) { _ in onUserEdit() }
                        stepBtn("plus", "More weight") {
                            onUserEdit()
                            weightText = WeightFormatter.format(curWeight + step)
                        }
                    }
                }
                VStack(alignment: .leading, spacing: 4) {
                    Text("Reps")
                        .font(.caption)
                        .foregroundColor(palette.onSurfaceVariant)
                    HStack(spacing: 4) {
                        stepBtn("minus", "Fewer reps") {
                            onUserEdit()
                            repsText = "\(max(1, curReps - 1))"
                        }
                        TextField("5", text: $repsText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.center)
                            .font(.body.weight(.bold).monospacedDigit())
                            .frame(height: 38)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .onChange(of: repsText) { _ in onUserEdit() }
                        stepBtn("plus", "More reps") {
                            onUserEdit()
                            repsText = "\(min(30, curReps + 1))"
                        }
                    }
                }
            }

            HStack {
                Menu {
                    ForEach(OneRmFormula.allCases, id: \.self) { f in
                        Button {
                            formula = f
                        } label: {
                            Text("\(f.label)  (\(f.formulaText))")
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Text("Formula: \(formula.label)")
                            .font(.subheadline.weight(.medium))
                        Image(systemName: "chevron.down")
                            .font(.caption)
                    }
                    .foregroundColor(palette.primary)
                }
                Spacer()
            }

            // Result Banner
            VStack(spacing: 2) {
                Text("ESTIMATED ONE-REP MAX")
                    .font(.caption2.weight(.bold))
                    .tracking(1)
                    .foregroundColor(palette.onPrimaryContainer.opacity(0.75))
                Text(oneRm > 0 ? "\(WeightFormatter.format(oneRm)) \(unit.label)" : "—")
                    .font(.largeTitle.weight(.heavy).monospacedDigit())
                    .foregroundColor(palette.primary)
            }
            .frame(maxWidth: .infinity)
            .padding(14)
            .background(palette.primaryContainer.opacity(0.65))
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

            if oneRm > 0 {
                VStack(spacing: 6) {
                    HStack {
                        Text("% 1RM").frame(maxWidth: .infinity, alignment: .leading)
                        Text("EST. REPS").frame(maxWidth: .infinity, alignment: .center)
                        Text("WEIGHT").frame(maxWidth: .infinity, alignment: .trailing)
                    }
                    .font(.caption2.weight(.bold))
                    .foregroundColor(palette.onSurfaceVariant)
                    Divider()

                    ForEach(percentages, id: \.0) { pct, repDesc in
                        HStack {
                            Text("\(Int(pct * 100))%")
                                .font(.subheadline.weight(.semibold).monospacedDigit())
                                .foregroundColor(palette.onSurface)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            Text(repDesc)
                                .font(.caption)
                                .foregroundColor(palette.onSurfaceVariant)
                                .frame(maxWidth: .infinity, alignment: .center)
                            Text("\(WeightFormatter.format(oneRm * pct)) \(unit.label)")
                                .font(.subheadline.weight(.bold).monospacedDigit())
                                .foregroundColor(palette.primary)
                                .frame(maxWidth: .infinity, alignment: .trailing)
                        }
                    }
                }
                .padding(10)
                .background(palette.surface)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
        }
    }

    private func stepBtn(_ icon: String, _ label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.caption.weight(.bold))
                .foregroundColor(palette.onSecondaryContainer)
                .frame(width: 34, height: 38)
                .background(palette.secondaryContainer)
                .clipShape(RoundedRectangle(cornerRadius: 8))
        }
        .accessibilityLabel(label)
        .buttonStyle(.plain)
    }
}
