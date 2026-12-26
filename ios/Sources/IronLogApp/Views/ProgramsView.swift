import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Programs Browser & Active Program Config

public struct ProgramsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var activateTarget: ProgramInfo? = nil
    @State private var selectedStartMode: ProgramStartMode = .equivalent
    @State private var editingProgramId: String? = nil
    @State private var showingNewProgram: Bool = false
    @State private var statusBanner: String? = nil

    public init() {}

    private var catalog: [ProgramInfo] {
        Programs.catalog(overrides: appState.programs)
    }

    private var activeProgram: ProgramInfo? {
        Programs.findProgram(appState.settings.activeProgramId, overrides: appState.programs)
    }

    private var groupedCatalog: [(group: String, items: [ProgramInfo])] {
        var order: [String] = []
        var map: [String: [ProgramInfo]] = [:]
        for p in catalog {
            if map[p.group] == nil { order.append(p.group) }
            map[p.group, default: []].append(p)
        }
        return order.map { ($0, map[$0] ?? []) }
    }

    public var body: some View {
        let settings = appState.settings
        let unit = appState.weightUnit

        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text("One program can be active at a time so your routine list and Next Up rotation stay focused. Switching lets you continue at equivalent weights or start fresh from 1RMs.")
                    .font(.subheadline)
                    .foregroundColor(palette.onSurfaceVariant)

                // Active Program Card
                AppCard(containerColor: activeProgram != nil ? palette.primaryContainer : palette.surfaceContainerLow) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(activeProgram != nil ? "ACTIVE PROGRAM" : "NO ACTIVE PROGRAM")
                            .font(.caption2.weight(.bold))
                            .foregroundColor(activeProgram != nil ? palette.onPrimaryContainer : palette.onSurfaceVariant)
                        if let active = activeProgram {
                            Text(active.fullLabel)
                                .font(.title3.weight(.bold))
                                .foregroundColor(palette.onPrimaryContainer)
                            Text(active.summary)
                                .font(.caption)
                                .foregroundColor(palette.onPrimaryContainer.opacity(0.85))
                            HStack(spacing: 10) {
                                Button("Edit program") {
                                    editingProgramId = active.id
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.primary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(palette.surface)
                                .clipShape(Capsule())

                                Button("Turn off") {
                                    appState.repository.setActiveProgram(programId: nil)
                                    appState.refresh()
                                    statusBanner = "\(active.fullLabel) turned off and removed from your routine list."
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.error)
                            }
                            .padding(.top, 2)
                        } else {
                            Text("Choose a preset program below or create your own custom program with subroutine stages.")
                                .font(.subheadline)
                                .foregroundColor(palette.onSurfaceVariant)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
                }

                if let banner = statusBanner {
                    Text(banner)
                        .font(.caption.weight(.medium))
                        .foregroundColor(palette.primary)
                }

                // Active Program Training Maxes & 5/3/1 Cycle Settings
                if let active = activeProgram, active.usesTrainingMax {
                    SectionTitle("Training Maxes (\(unit.label))")
                    AppCard {
                        VStack(spacing: 10) {
                            ForEach(Programs.coreLifts, id: \.id) { lift in
                                HStack {
                                    Text(lift.label)
                                        .font(.subheadline.weight(.medium))
                                        .foregroundColor(palette.onSurface)
                                    Spacer()
                                    NumberField(
                                        "0",
                                        label: "Training max, \(lift.label)",
                                        value: settings.trainingMaxKg[lift.id].flatMap { $0 > 0 ? unit.fromKg($0) : nil }
                                    ) { val in
                                        appState.updateSettings { $0.trainingMaxKg[lift.id] = Limits.weightKg(unit.toKg(val ?? 0)) }
                                    }
                                    .frame(width: 92)
                                    Text(unit.label)
                                        .font(.caption)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                            }

                            if active.usesFiveThreeOneCycle {
                                Divider()
                                HStack {
                                    Text("5/3/1 Cycle Week")
                                        .font(.subheadline.weight(.medium))
                                    Spacer()
                                    Picker("Week", selection: Binding(
                                        get: { settings.fiveThreeOneWeek },
                                        set: { w in
                                            appState.updateSettings { $0.fiveThreeOneWeek = w }
                                            appState.repository.resyncActiveProgramRoutines()
                                            appState.refresh()
                                        }
                                    )) {
                                        Text("Wk 1 (5s)").tag(1)
                                        Text("Wk 2 (3s)").tag(2)
                                        Text("Wk 3 (5/3/1)").tag(3)
                                        Text("Wk 4 (Deload)").tag(4)
                                    }
                                    .pickerStyle(.menu)
                                }
                            }
                        }
                        .padding(14)
                    }
                }

                // Catalog grouped by category
                ForEach(groupedCatalog, id: \.group) { section in
                    SectionTitle(section.group)
                    ForEach(section.items) { prog in
                        let isActive = prog.id == settings.activeProgramId
                        AppCard(containerColor: isActive ? palette.secondaryContainer.opacity(0.4) : palette.surfaceContainerLow) {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(prog.fullLabel)
                                        .font(.headline.weight(.bold))
                                        .foregroundColor(palette.onSurface)
                                    Spacer()
                                    if isActive {
                                        Text("Active")
                                            .font(.caption2.weight(.bold))
                                            .foregroundColor(palette.onPrimary)
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 3)
                                            .background(palette.primary)
                                            .clipShape(Capsule())
                                    }
                                }
                                Text(prog.summary)
                                    .font(.caption)
                                    .foregroundColor(palette.onSurfaceVariant)
                                Text("\(WeightFormatter.count(prog.days.count, "day")) · " + prog.days.map(\.name).prefix(2).joined(separator: ", "))
                                    .font(.caption2)
                                    .foregroundColor(palette.onSurfaceVariant)
                                    .lineLimit(1)

                                HStack(spacing: 12) {
                                    Button(isActive ? "Restart" : "Activate") {
                                        selectedStartMode = .equivalent
                                        activateTarget = prog
                                    }
                                    .font(.caption.weight(.bold))
                                    .foregroundColor(palette.primary)

                                    Button("Customize") {
                                        editingProgramId = prog.id
                                    }
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(palette.onSurfaceVariant)

                                    if !prog.isBuiltIn {
                                        Button("Delete", role: .destructive) {
                                            if settings.activeProgramId == prog.id {
                                                appState.repository.setActiveProgram(programId: nil)
                                            }
                                            appState.repository.deleteProgramOverride(id: prog.id)
                                            appState.refresh()
                                        }
                                        .font(.caption.weight(.semibold))
                                    } else if prog.isModified {
                                        Button("Reset to default") {
                                            appState.repository.deleteProgramOverride(id: prog.id)
                                            appState.repository.resyncActiveProgramRoutines()
                                            appState.refresh()
                                        }
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(palette.tertiary)
                                    }
                                }
                                .padding(.top, 2)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(14)
                        }
                    }
                }
            }
            .padding(16)
            .padding(.bottom, 120)
        }
        .background(palette.background.ignoresSafeArea())
        .keyboardDone()
        .navigationTitle("Preset programs")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    showingNewProgram = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel("New program")
            }
        }
        .confirmationDialog(
            "Activate \(activateTarget?.fullLabel ?? "program")",
            isPresented: Binding(get: { activateTarget != nil }, set: { if !$0 { activateTarget = nil } }),
            titleVisibility: .visible
        ) {
            Button(ProgramStartMode.equivalent.label) {
                if let p = activateTarget {
                    appState.repository.setActiveProgram(programId: p.id, startMode: .equivalent)
                    appState.refresh()
                    statusBanner = "\(p.fullLabel) is now active. Its routines were added to your Start menu."
                }
                activateTarget = nil
            }
            Button(ProgramStartMode.fresh1RM.label) {
                if let p = activateTarget {
                    appState.repository.setActiveProgram(programId: p.id, startMode: .fresh1RM)
                    appState.refresh()
                    statusBanner = "\(p.fullLabel) started fresh from 1RMs."
                }
                activateTarget = nil
            }
            Button("Cancel", role: .cancel) { activateTarget = nil }
        }
        .sheet(isPresented: $showingNewProgram) {
            ProgramEditView(programId: nil)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .sheet(item: Binding(
            get: { editingProgramId.map { IdentifiableString(id: $0) } },
            set: { if $0 == nil { editingProgramId = nil } }
        )) { wrap in
            ProgramEditView(programId: wrap.id)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
    }
}

private struct IdentifiableString: Identifiable {
    let id: String
}

// MARK: - Custom Program & Subroutine Stage Editor (`ProgramEditView`)

public struct ProgramEditView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let programId: String?

    @State private var name: String = ""
    @State private var groupName: String = "Custom"
    @State private var summary: String = ""
    @State private var days: [PresetDay] = []
    @State private var loaded: Bool = false
    @State private var addingToDay: String? = nil

    public init(programId: String?) {
        self.programId = programId
    }

    /// Whether the sets and reps of the exercise itself count, and not those of a plan or of stages.
    private func hasOwnSets(_ ex: PresetExercise) -> Bool { ex.setPlan == nil && ex.stages.isEmpty }

    public var body: some View {
        let exMap = appState.exercisesById
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    AppCard {
                        VStack(spacing: 10) {
                            TextField("Program name", text: $name)
                                .font(.headline)
                                .padding(10)
                                .background(palette.surfaceContainerHighest)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            TextField("Summary", text: $summary)
                                .font(.subheadline)
                                .padding(10)
                                .background(palette.surfaceContainerHighest)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                        .padding(14)
                    }

                    ForEach(days) { shownDay in
                        let day = $days.element(shownDay)
                        AppCard {
                            VStack(alignment: .leading, spacing: 10) {
                                HStack {
                                    TextField("Day name", text: day.name)
                                        .font(.headline.weight(.bold))
                                        .foregroundColor(palette.primary)
                                    Button(role: .destructive) {
                                        days.removeAll { $0.id == shownDay.id }
                                    } label: {
                                        Image(systemName: "trash").font(.caption)
                                    }
                                    .accessibilityLabel("Remove \(shownDay.name)")
                                }

                                ForEach(shownDay.exercises) { ex in
                                    let entry = day.exercises.element(ex)
                                    VStack(alignment: .leading, spacing: 6) {
                                        HStack {
                                            Text(exMap[ex.exerciseId]?.displayName ?? ex.exerciseId)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundColor(palette.onSurface)
                                            Spacer()
                                            if !hasOwnSets(ex) {
                                                Text("Sets follow the program")
                                                    .font(.caption)
                                                    .foregroundColor(palette.onSurfaceVariant)
                                            }
                                            Button(role: .destructive) {
                                                day.wrappedValue.exercises.removeAll { $0.id == ex.id }
                                            } label: {
                                                Image(systemName: "minus.circle").font(.subheadline)
                                            }
                                            .accessibilityLabel("Remove \(exMap[ex.exerciseId]?.displayName ?? ex.exerciseId)")
                                        }

                                        if hasOwnSets(ex) {
                                            HStack(spacing: 8) {
                                                StepperPill(label: "Sets", value: entry.targetSets, range: 1...20)
                                                StepperPill(label: "Min reps", value: Binding(
                                                    get: { ex.repsMin },
                                                    set: {
                                                        entry.wrappedValue.repsMin = $0
                                                        entry.wrappedValue.repsMax = max(ex.repsMax, $0)
                                                    }
                                                ), range: 1...100)
                                                StepperPill(label: "Max reps", value: Binding(
                                                    get: { max(ex.repsMin, ex.repsMax) },
                                                    set: { entry.wrappedValue.repsMax = max(ex.repsMin, $0) }
                                                ), range: 1...100)
                                            }
                                        }

                                        // Subroutine stages chain
                                        if !ex.stages.isEmpty {
                                            ScrollView(.horizontal, showsIndicators: false) {
                                                HStack(spacing: 6) {
                                                    ForEach(Array(ex.stages.enumerated()), id: \.element.id) { sIdx, st in
                                                        Menu {
                                                            Button(role: .destructive) {
                                                                entry.wrappedValue.stages.removeAll { $0.id == st.id }
                                                            } label: { Label("Remove stage", systemImage: "trash") }
                                                        } label: {
                                                            HStack(spacing: 4) {
                                                                Text(st.label.isEmpty ? "\(st.targetSets)×\(st.reps)" : st.label)
                                                                    .font(.caption2.weight(.semibold))
                                                                Text("(\(st.advanceTrigger.label))")
                                                                    .font(.caption2)
                                                                    .foregroundColor(palette.onSurfaceVariant)
                                                            }
                                                            .padding(.horizontal, 8)
                                                            .padding(.vertical, 4)
                                                            .background(palette.secondaryContainer.opacity(0.6))
                                                            .clipShape(Capsule())
                                                        }
                                                        if sIdx < ex.stages.count - 1 {
                                                            Image(systemName: "arrow.right").font(.caption2).foregroundColor(palette.outline)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HStack(spacing: 10) {
                                            Picker("Scheme", selection: entry.scheme) {
                                                ForEach(ExerciseScheme.allCases, id: \.self) { Text($0.label).tag($0) }
                                            }
                                            .labelsHidden()
                                            .font(.caption)

                                            Button("+ Stage") {
                                                let n = ex.stages.count + 1
                                                entry.wrappedValue.stages.append(
                                                    ProgramStage(label: "Stage \(n)", targetSets: 5, reps: 3, repsMax: 3, advanceTrigger: .onFail)
                                                )
                                            }
                                            .font(.caption.weight(.semibold))
                                            .foregroundColor(palette.primary)
                                        }
                                    }
                                    .padding(10)
                                    .background(palette.surfaceContainer)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                }

                                Button {
                                    addingToDay = shownDay.id
                                } label: {
                                    Label("Add exercise", systemImage: "plus")
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(palette.primary)
                                }
                            }
                            .padding(14)
                        }
                    }

                    Button {
                        let n = days.count + 1
                        days.append(PresetDay(id: "day_\(n)_\(UUID().uuidString.prefix(4))", name: "Day \(n)"))
                    } label: {
                        Label("Add workout day", systemImage: "plus.rectangle")
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(palette.primary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
                .padding(16)
            }
            .background(palette.background)
            .navigationTitle(programId == nil ? "New program" : "Edit program")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !trimmed.isEmpty else { return }
                        let id = programId ?? "custom_\(UUID().uuidString)"
                        let isBuiltIn = PresetProgram(rawValue: id) != nil
                        let entity = ProgramEntity(
                            id: id,
                            name: trimmed,
                            groupName: groupName,
                            summary: summary,
                            daysJson: Programs.encodeDays(days),
                            isBuiltIn: isBuiltIn,
                            isRemoved: false
                        )
                        appState.repository.saveProgram(entity)
                        if appState.settings.activeProgramId == id {
                            appState.repository.resyncActiveProgramRoutines()
                        }
                        appState.refresh()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .onAppear {
                guard !loaded else { return }
                loaded = true
                if let pid = programId, let info = Programs.findProgram(pid, overrides: appState.programs, includeRemoved: true) {
                    name = info.label
                    groupName = info.group
                    summary = info.summary
                    days = info.days
                } else {
                    days = [PresetDay(id: "day_1", name: "Day 1")]
                }
            }
            .sheet(isPresented: Binding(
                get: { addingToDay != nil },
                set: { if !$0 { addingToDay = nil } }
            )) {
                ExercisePickerSheet(multiSelect: true) { ids, _ in
                    if let dIdx = days.firstIndex(where: { $0.id == addingToDay }) {
                        for id in ids {
                            days[dIdx].exercises.append(
                                PresetExercise(exerciseId: id, targetSets: 3, repsMin: 5, repsMax: 8, restSeconds: 120, scheme: .doubleProgression)
                            )
                        }
                    }
                    addingToDay = nil
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
        }
    }
}
