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
                                    TextField("0", text: Binding(
                                        get: {
                                            let kg = settings.trainingMaxKg[lift.id] ?? 0
                                            return kg > 0 ? WeightFormatter.formatKg(kg, unit: unit) : ""
                                        },
                                        set: { raw in
                                            let val = Double(raw.replacingOccurrences(of: ",", with: ".")) ?? 0
                                            appState.updateSettings {
                                                $0.trainingMaxKg[lift.id] = val > 0 ? unit.toKg(val) : 0
                                            }
                                        }
                                    ))
                                    .keyboardType(.decimalPad)
                                    .multilineTextAlignment(.center)
                                    .font(.subheadline.weight(.semibold).monospacedDigit())
                                    .frame(width: 82, height: 34)
                                    .background(palette.surfaceContainerHighest)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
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
            .padding(.bottom, 40)
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle("Preset programs")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    showingNewProgram = true
                } label: {
                    Image(systemName: "plus")
                }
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
    @State private var addingToDayIndex: Int? = nil

    public init(programId: String?) {
        self.programId = programId
    }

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

                    ForEach(Array(days.enumerated()), id: \.element.id) { dIdx, _ in
                        AppCard {
                            VStack(alignment: .leading, spacing: 10) {
                                HStack {
                                    TextField("Day name", text: $days[dIdx].name)
                                        .font(.headline.weight(.bold))
                                        .foregroundColor(palette.primary)
                                    Button(role: .destructive) {
                                        days.remove(at: dIdx)
                                    } label: {
                                        Image(systemName: "trash").font(.caption)
                                    }
                                }

                                ForEach(Array(days[dIdx].exercises.enumerated()), id: \.element.id) { eIdx, ex in
                                    VStack(alignment: .leading, spacing: 6) {
                                        HStack {
                                            Text(exMap[ex.exerciseId]?.displayName ?? ex.exerciseId)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundColor(palette.onSurface)
                                            Spacer()
                                            Text("\(ex.targetSets) × \(ex.repsMin)–\(ex.repsMax)")
                                                .font(.caption.monospacedDigit())
                                                .foregroundColor(palette.onSurfaceVariant)
                                            Button(role: .destructive) {
                                                days[dIdx].exercises.remove(at: eIdx)
                                            } label: {
                                                Image(systemName: "minus.circle").font(.caption)
                                            }
                                        }

                                        // Subroutine stages chain
                                        if !ex.stages.isEmpty {
                                            ScrollView(.horizontal, showsIndicators: false) {
                                                HStack(spacing: 6) {
                                                    ForEach(Array(ex.stages.enumerated()), id: \.element.id) { sIdx, st in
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
                                                        if sIdx < ex.stages.count - 1 {
                                                            Image(systemName: "arrow.right").font(.caption2).foregroundColor(palette.outline)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HStack(spacing: 10) {
                                            Picker("Scheme", selection: $days[dIdx].exercises[eIdx].scheme) {
                                                ForEach(ExerciseScheme.allCases, id: \.self) { Text($0.label).tag($0) }
                                            }
                                            .labelsHidden()
                                            .font(.caption)

                                            Button("+ Stage") {
                                                let n = days[dIdx].exercises[eIdx].stages.count + 1
                                                days[dIdx].exercises[eIdx].stages.append(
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
                                    addingToDayIndex = dIdx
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
                get: { addingToDayIndex != nil },
                set: { if !$0 { addingToDayIndex = nil } }
            )) {
                ExercisePickerSheet(multiSelect: true) { ids, _ in
                    if let dIdx = addingToDayIndex, days.indices.contains(dIdx) {
                        for id in ids {
                            days[dIdx].exercises.append(
                                PresetExercise(exerciseId: id, targetSets: 3, repsMin: 5, repsMax: 8, restSeconds: 120, scheme: .doubleProgression)
                            )
                        }
                    }
                    addingToDayIndex = nil
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
        }
    }
}
