import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - More ("Settings") Tab Root

public struct SettingsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    public init() {}

    public var body: some View {
        let settings = appState.settings
        let activeProgram = Programs.findProgram(settings.activeProgramId, overrides: appState.programs)

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 6) {
                    SectionTitle("Library & programs")
                    AppCard {
                        VStack(spacing: 0) {
                            navRow(
                                icon: "dumbbell.fill",
                                title: "Exercises",
                                subtitle: "Browse, search and create exercises"
                            ) {
                                ExercisesView()
                            }
                            Divider().padding(.leading, 56)
                            navRow(
                                icon: "sparkles",
                                title: "Preset programs",
                                subtitle: activeProgram.map { "\($0.fullLabel) · Active" } ?? "None active · GZCLP, 5/3/1, StrongLifts, Madcow & more"
                            ) {
                                ProgramsView()
                            }
                        }
                    }

                    SectionTitle("Training & stats")
                    AppCard {
                        VStack(spacing: 0) {
                            navRow(
                                icon: "play.circle",
                                title: "Workout & logging",
                                subtitle: "\(settings.unit.label) · \(settings.oneRmFormula.label) · Rest \(WeightFormatter.formatDuration(Int64(settings.defaultRestSeconds)))\(settings.focusMode ? " · Focus mode" : "")"
                            ) {
                                WorkoutSettingsView()
                            }
                            Divider().padding(.leading, 56)
                            navRow(
                                icon: "chart.xyaxis.line",
                                title: "Stats & volume tracking",
                                subtitle: settings.volumeLandmarksEnabled
                                    ? "MEV / MAV / MRV (\(settings.countSecondaryMusclesHalf ? "direct + 0.5× sec" : "direct only"))"
                                    : "Classic set tracker"
                            ) {
                                StatsSettingsView()
                            }
                        }
                    }

                    SectionTitle("Equipment & data")
                    AppCard {
                        VStack(spacing: 0) {
                            navRow(
                                icon: "slider.horizontal.3",
                                title: "Bars & plates",
                                subtitle: "Bar weights and the plates you own - used to show how to load a weight"
                            ) {
                                EquipmentView()
                            }
                            Divider().padding(.leading, 56)
                            navRow(
                                icon: "arrow.up.arrow.down.circle",
                                title: "Import & export",
                                subtitle: "JSON, routines, programs and CSV"
                            ) {
                                DataManagerView()
                            }
                        }
                    }

                    SectionTitle("Look")
                    AppCard {
                        navRow(
                            icon: "paintpalette.fill",
                            title: "Appearance & colors",
                            subtitle: "\(settings.theme.label) theme, \(settings.background.label.lowercased()) background, your accent and muscle colors"
                        ) {
                            AppearanceView()
                        }
                    }

                    Text("IronLog \(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")")
                        .font(.caption)
                        .foregroundColor(palette.outline)
                        .padding(.top, 10)
                        .padding(.horizontal, 4)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 120)
            }
            .background(palette.background.ignoresSafeArea())
            .navigationTitle("More")
        }
    }

    private func navRow<Dest: View>(
        icon: String,
        title: String,
        subtitle: String,
        @ViewBuilder destination: () -> Dest
    ) -> some View {
        NavigationLink(destination: destination) {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.body.weight(.semibold))
                    .foregroundColor(palette.primary)
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.body.weight(.medium))
                        .foregroundColor(palette.onSurface)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(palette.onSurfaceVariant)
                        .lineLimit(2)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Workout & Logging Settings

public struct WorkoutSettingsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var weightStepsText: String = ""
    @State private var secondStepsText: String = ""

    private func saveSteps() {
        let weights = StepSizes.cleanWeight(StepSizes.decodeWeight(weightStepsText).map(Optional.some), unit: appState.weightUnit)
        let seconds = StepSizes.cleanSeconds(StepSizes.decodeSeconds(secondStepsText).map(Optional.some))
        weightStepsText = StepSizes.encodeWeight(weights)
        secondStepsText = StepSizes.encodeSeconds(seconds)
        guard weights != appState.settings.weightSteps || seconds != appState.settings.secondSteps else { return }
        appState.updateSettings {
            $0.weightSteps = weights
            $0.secondSteps = seconds
        }
    }

    public var body: some View {
        let s = appState.settings
        Form {
            Section("Units & estimation") {
                Picker("Weight unit", selection: Binding(
                    get: { s.unit },
                    set: { u in
                        appState.repository.setWeightUnit(u)
                        weightStepsText = StepSizes.encodeWeight(appState.settings.weightSteps)
                        appState.refresh()
                    }
                )) {
                    ForEach(WeightUnit.allCases, id: \.self) { Text($0.label.uppercased()).tag($0) }
                }

                Picker("1RM formula", selection: Binding(
                    get: { s.oneRmFormula },
                    set: { f in appState.updateSettings { $0.oneRmFormula = f } }
                )) {
                    ForEach(OneRmFormula.allCases, id: \.self) { Text($0.label).tag($0) }
                }
            }

            Section("Rest & screen") {
                Stepper(
                    "Default rest: \(WeightFormatter.formatDuration(Int64(s.defaultRestSeconds)))",
                    value: Binding(
                        get: { s.defaultRestSeconds },
                        set: { v in appState.updateSettings { $0.defaultRestSeconds = v } }
                    ),
                    in: 15...600,
                    step: 15
                )
                Toggle("Auto-start rest timer", isOn: Binding(
                    get: { s.autoStartRest },
                    set: { v in appState.updateSettings { $0.autoStartRest = v } }
                ))
                Toggle("Keep screen on during workout", isOn: Binding(
                    get: { s.keepScreenOn },
                    set: { v in appState.updateSettings { $0.keepScreenOn = v } }
                ))
            }

            Section("Logging experience") {
                Toggle("Focus mode (one set at a time)", isOn: Binding(
                    get: { s.focusMode },
                    set: { v in appState.updateSettings { $0.focusMode = v } }
                ))
                Toggle("Previous from same workout", isOn: Binding(
                    get: { s.previousFromSameWorkout },
                    set: { v in appState.updateSettings { $0.previousFromSameWorkout = v } }
                ))
                Toggle("Pin workout totals bar", isOn: Binding(
                    get: { s.pinWorkoutStats },
                    set: { v in appState.updateSettings { $0.pinWorkoutStats = v } }
                ))
                Toggle("Pin Focus Mode totals bar", isOn: Binding(
                    get: { s.pinFocusStats },
                    set: { v in appState.updateSettings { $0.pinFocusStats = v } }
                ))
                Toggle("Confirm before finishing workout", isOn: Binding(
                    get: { s.confirmFinishWorkout },
                    set: { v in appState.updateSettings { $0.confirmFinishWorkout = v } }
                ))
            }

            Section {
                HStack {
                    Text("Weight (\(s.unit.label))")
                    Spacer()
                    TextField("5;2.5;1", text: $weightStepsText)
                        .multilineTextAlignment(.trailing)
                        .onSubmit(saveSteps)
                }
                HStack {
                    Text("Seconds")
                    Spacer()
                    TextField("5;1", text: $secondStepsText)
                        .multilineTextAlignment(.trailing)
                        .onSubmit(saveSteps)
                }
            } header: {
                Text("Focus Mode +/- step sizes")
            } footer: {
                Text("Separate them with semicolons. The first one is used until you tap the step size in Focus Mode.")
            }
        }
        .onAppear {
            weightStepsText = StepSizes.encodeWeight(appState.settings.weightSteps)
            secondStepsText = StepSizes.encodeSeconds(appState.settings.secondSteps)
        }
        .onDisappear(perform: saveSteps)
        .scrollDismissesKeyboard(.interactively)
        .aboveTabBar()
        .navigationTitle("Workout & logging")
        .navigationBarTitleDisplayMode(.inline)
    }
}

// MARK: - Stats & Volume Tracking Settings

public struct StatsSettingsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    public var body: some View {
        let s = appState.settings
        Form {
            Section("Volume landmarks") {
                Toggle("MEV / MAV / MRV volume landmarks", isOn: Binding(
                    get: { s.volumeLandmarksEnabled },
                    set: { v in appState.updateSettings { $0.volumeLandmarksEnabled = v } }
                ))
                Toggle("Count secondary muscles as 0.5 sets", isOn: Binding(
                    get: { s.countSecondaryMusclesHalf },
                    set: { v in appState.updateSettings { $0.countSecondaryMusclesHalf = v } }
                ))
                Picker("Calendar week starts on", selection: Binding(
                    get: { s.weekStart },
                    set: { v in appState.updateSettings { $0.weekStart = v } }
                )) {
                    ForEach(WeekStartPref.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Picker("Sort muscle breakdown by", selection: Binding(
                    get: { s.volumeSortOrder },
                    set: { v in appState.updateSettings { $0.volumeSortOrder = v } }
                )) {
                    ForEach(VolumeSortOrder.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Toggle("Share timeframe across exercises", isOn: Binding(
                    get: { s.unifiedExerciseTimeframe },
                    set: { v in appState.updateSettings { $0.unifiedExerciseTimeframe = v } }
                ))
            }

            if s.countSecondaryMusclesHalf {
                Section("Secondary 0.5× credit per muscle") {
                    ForEach(Muscle.allCases, id: \.self) { m in
                        Toggle(m.label, isOn: Binding(
                            get: { !s.excludedSecondaryMuscles.contains(m.androidKey) },
                            set: { included in
                                appState.updateSettings {
                                    if included { $0.excludedSecondaryMuscles.remove(m.androidKey) }
                                    else { $0.excludedSecondaryMuscles.insert(m.androidKey) }
                                }
                            }
                        ))
                    }
                }
            }
        }
        .aboveTabBar()
        .navigationTitle("Stats & volume tracking")
        .navigationBarTitleDisplayMode(.inline)
    }
}

// MARK: - Equipment (Bars & Plates) Settings

public struct EquipmentView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var newBarPlate = ""
    @State private var newDbPlate = ""
    @State private var colorPickerWeight: Double? = nil

    public init() {}

    public var body: some View {
        let s = appState.settings
        let unit = s.unit
        let sample = PlateCalculator.compute(
            target: s.barWeight + 2 * (unit == .kg ? 47.5 : 105.0),
            bar: s.barWeight,
            inventory: s.plates
        )

        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("Tell IronLog what you have and it will only ever suggest plate combinations you can actually build. Everything below is in \(unit.label).")
                    .font(.subheadline)
                    .foregroundColor(palette.onSurfaceVariant)

                AppCard {
                    BarbellDiagramView(load: sample, unit: unit, plateColors: s.plateColors, height: 110)
                        .padding(10)
                }

                SectionTitle("Bar weights (\(unit.label))")
                AppCard {
                    VStack(spacing: 10) {
                        HStack(spacing: 10) {
                            barField("Barbell", \.barWeight, standard: EquipmentDefaults.bar(unit))
                            barField("EZ bar", \.ezBarWeight, standard: EquipmentDefaults.ezBar(unit))
                        }
                        HStack(spacing: 10) {
                            barField("Trap bar", \.trapBarWeight, standard: EquipmentDefaults.trapBar(unit))
                            barField("Smith bar", \.smithBarWeight, standard: EquipmentDefaults.smithBar(unit))
                        }
                        HStack(spacing: 10) {
                            barField("Plate-loaded sled", \.plateLoadedBarWeight, standard: EquipmentDefaults.plateLoadedBar(unit))
                            barField("Dumbbell handle", \.dumbbellHandleWeight, standard: EquipmentDefaults.dumbbellHandle(unit))
                        }
                    }
                    .padding(14)
                }

                SectionTitle("Plates for barbells")
                Text("Tap a plate's color dot to match it to the plates in your gym.")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
                plateInventoryCard(
                    inventory: s.plates,
                    unit: unit,
                    newPlateText: $newBarPlate,
                    onUpdate: { inv in appState.updateSettings { $0.plates = inv } },
                    onReset: { appState.updateSettings { $0.plates = EquipmentDefaults.plates(unit) } }
                )

                SectionTitle("Plates for dumbbells")
                plateInventoryCard(
                    inventory: s.dumbbellPlates,
                    unit: unit,
                    newPlateText: $newDbPlate,
                    onUpdate: { inv in appState.updateSettings { $0.dumbbellPlates = inv } },
                    onReset: { appState.updateSettings { $0.dumbbellPlates = EquipmentDefaults.dumbbellPlates(unit) } }
                )

                if !s.plateColors.isEmpty {
                    Button("Reset plate colors to standard") {
                        appState.updateSettings { $0.plateColors = [:] }
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(palette.primary)
                }
            }
            .padding(16)
            .padding(.bottom, 120)
        }
        .background(palette.background.ignoresSafeArea())
        .keyboardDone()
        .navigationTitle("Bars & plates")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: Binding(get: { colorPickerWeight != nil }, set: { if !$0 { colorPickerWeight = nil } })) {
            if let w = colorPickerWeight {
                ColorChoiceSheet(
                    title: "\(WeightFormatter.format(w)) \(unit.label) plate",
                    current: PlateStyle.argb(weight: w, unit: unit, overrides: s.plateColors),
                    presets: PlateStyle.platePresets,
                    defaultARGB: PlateStyle.standardARGB(weight: w, unit: unit),
                    onPick: { argb in appState.updateSettings { $0.plateColors[w] = argb } },
                    onResetDefault: { appState.updateSettings { $0.plateColors.removeValue(forKey: w) } }
                )
                .environment(\.ironLogPalette, palette)
            }
        }
    }

    /// Saves while typing. An empty field stands for the usual weight, which it shows as a hint.
    private func barField(_ label: String, _ weight: WritableKeyPath<AppSettings, Double>, standard: Double) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(label)
                .font(.caption)
                .foregroundColor(palette.onSurfaceVariant)
            NumberField(WeightFormatter.format(standard), label: label, value: appState.settings[keyPath: weight]) { value in
                appState.updateSettings { $0[keyPath: weight] = min(1000, value ?? standard) }
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func plateInventoryCard(
        inventory: [Double: Int],
        unit: WeightUnit,
        newPlateText: Binding<String>,
        onUpdate: @escaping ([Double: Int]) -> Void,
        onReset: @escaping () -> Void
    ) -> some View {
        AppCard {
            VStack(spacing: 10) {
                ForEach(inventory.keys.sorted(by: >), id: \.self) { w in
                    let count = inventory[w] ?? 0
                    HStack(spacing: 10) {
                        Button {
                            colorPickerWeight = w
                        } label: {
                            Circle()
                                .fill(PlateStyle.color(weight: w, unit: unit, overrides: appState.settings.plateColors))
                                .frame(width: 26, height: 26)
                                .overlay(Circle().stroke(palette.outlineVariant, lineWidth: 1))
                                .frame(width: 36, height: 36)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Color of the \(WeightFormatter.format(w)) \(unit.label) plate")

                        Text("\(WeightFormatter.format(w)) \(unit.label)")
                            .font(.subheadline.weight(.semibold).monospacedDigit())
                            .frame(width: 72, alignment: .leading)

                        Button {
                            var copy = inventory
                            if count <= 1 { copy.removeValue(forKey: w) } else { copy[w] = count - 1 }
                            onUpdate(copy)
                        } label: {
                            Image(systemName: "minus.circle").frame(width: 32, height: 36)
                        }
                        .accessibilityLabel("One \(WeightFormatter.format(w)) \(unit.label) plate less")
                        Text("\(count)")
                            .font(.subheadline.weight(.bold).monospacedDigit())
                            .frame(width: 26)
                        Button {
                            var copy = inventory
                            copy[w] = count + 1
                            onUpdate(copy)
                        } label: {
                            Image(systemName: "plus.circle").frame(width: 32, height: 36)
                        }
                        .accessibilityLabel("One \(WeightFormatter.format(w)) \(unit.label) plate more")

                        Spacer()
                        Text(count % 2 == 1 ? "\(count / 2) pairs + 1" : "\(count / 2) pairs")
                            .font(.caption)
                            .foregroundColor(palette.onSurfaceVariant)
                    }
                }

                Divider()
                HStack(spacing: 8) {
                    TextField("Add plate (\(unit.label))", text: newPlateText)
                        .keyboardType(.decimalPad)
                        .padding(8)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    Button("Add pair") {
                        if let w = Limits.number(newPlateText.wrappedValue), w > 0, w <= 500 {
                            var copy = inventory
                            copy[w] = (copy[w] ?? 0) + 2
                            onUpdate(copy)
                            newPlateText.wrappedValue = ""
                        }
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(palette.primary)
                }

                Button("Reset to default", action: onReset)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(palette.onSurfaceVariant)
            }
            .padding(14)
        }
    }
}
