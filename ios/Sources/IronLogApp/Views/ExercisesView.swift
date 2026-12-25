import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Exercise Library Browser (More > Exercises)

public struct ExercisesView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var searchText: String = ""
    @State private var selectedGroup: MuscleGroup? = nil
    @State private var selectedEquipment: Equipment? = nil
    @State private var favoritesOnly: Bool = false
    @State private var mostUsedFirst: Bool = false
    @State private var showArchived: Bool = false
    @State private var showingCreate: Bool = false

    public init() {}

    private var filteredExercises: [Exercise] {
        let usage = appState.exerciseUsageCounts()
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let base = appState.exercises.filter { ex in
            if showArchived {
                guard ex.isArchived else { return false }
            } else {
                guard !ex.isArchived else { return false }
            }
            if favoritesOnly && !ex.isFavorite { return false }
            if let g = selectedGroup, !ex.primaryMuscles.contains(where: { $0.group == g }) { return false }
            if let eq = selectedEquipment, ex.equipment != eq { return false }
            if !q.isEmpty {
                let hay = "\(ex.name) \(ex.displayName) \(ex.equipmentLabel) \(ex.muscleSummary(max: 6))".lowercased()
                if !hay.contains(q) { return false }
            }
            return true
        }
        return base.sorted { a, b in
            if mostUsedFirst {
                let ua = usage[a.id] ?? 0
                let ub = usage[b.id] ?? 0
                if ua != ub { return ua > ub }
            }
            if a.isFavorite != b.isFavorite { return a.isFavorite && !b.isFavorite }
            return a.displayName.localizedCaseInsensitiveCompare(b.displayName) == .orderedAscending
        }
    }

    public var body: some View {
        let usage = appState.exerciseUsageCounts()
        let results = filteredExercises

        VStack(spacing: 0) {
            filterChipsBar

            if results.isEmpty {
                EmptyStateView(
                    systemImage: "dumbbell",
                    title: "No exercises found",
                    message: "Try adjusting your filters or create a custom exercise."
                )
            } else {
                List {
                    ForEach(results) { ex in
                        NavigationLink {
                            ExerciseDetailView(exercise: ex)
                        } label: {
                            exerciseListRow(ex, setsLogged: usage[ex.id] ?? 0)
                        }
                        .listRowBackground(palette.background)
                    }
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
            }
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle("Exercises (\(results.count))")
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $searchText, prompt: "Search exercises")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    showingCreate = true
                } label: {
                    Image(systemName: "plus")
                }
            }
        }
        .sheet(isPresented: $showingCreate) {
            ExerciseEditSheet(existing: nil)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
    }

    private var filterChipsBar: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                chip("Favorites", selected: favoritesOnly) { favoritesOnly.toggle() }
                chip("Most used", selected: mostUsedFirst) { mostUsedFirst.toggle() }
                chip("Archived", selected: showArchived) { showArchived.toggle() }

                Menu {
                    Button("All muscles") { selectedGroup = nil }
                    ForEach(MuscleGroup.allCases, id: \.self) { g in
                        Button(g.label) { selectedGroup = g }
                    }
                } label: {
                    chipLabel(selectedGroup?.label ?? "Muscle", selected: selectedGroup != nil)
                }

                Menu {
                    Button("All equipment") { selectedEquipment = nil }
                    ForEach(Equipment.allCases, id: \.self) { eq in
                        Button(eq.label) { selectedEquipment = eq }
                    }
                } label: {
                    chipLabel(selectedEquipment?.label ?? "Equipment", selected: selectedEquipment != nil)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
        }
    }

    private func chip(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            chipLabel(title, selected: selected)
        }
        .buttonStyle(.plain)
    }

    private func chipLabel(_ title: String, selected: Bool) -> some View {
        Text(title)
            .font(.caption.weight(.semibold))
            .foregroundColor(selected ? palette.onPrimaryContainer : palette.onSurfaceVariant)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(selected ? palette.primaryContainer : palette.surfaceContainer)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(selected ? palette.primary : palette.outlineVariant, lineWidth: 1))
    }

    private func exerciseListRow(_ ex: Exercise, setsLogged: Int) -> some View {
        HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 10)
                    .fill(palette.surfaceContainerHigh)
                    .frame(width: 44, height: 44)
                Image(systemName: ex.equipment.sfSymbol)
                    .font(.body)
                    .foregroundColor(palette.primary)
            }
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 4) {
                    Text(ex.displayName)
                        .font(.body.weight(.medium))
                        .foregroundColor(palette.onSurface)
                        .lineLimit(1)
                    if ex.isFavorite {
                        Image(systemName: "star.fill")
                            .font(.caption2)
                            .foregroundColor(palette.tertiary)
                    }
                }
                Text("\(ex.equipmentLabel) · \(ex.muscleSummary())")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
                    .lineLimit(1)
            }
            Spacer()
            if setsLogged > 0 {
                Text("\(setsLogged)")
                    .font(.caption.weight(.semibold).monospacedDigit())
                    .foregroundColor(palette.onSurfaceVariant)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(palette.surfaceContainer)
                    .clipShape(Capsule())
            }
        }
        .padding(.vertical, 2)
    }
}

// MARK: - Multi-Select Exercise Picker (with "Add as superset" when 2+ selected)

public struct ExercisePickerSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let multiSelect: Bool
    let onPick: ([String], Bool) -> Void

    @State private var searchText: String = ""
    @State private var selectedGroup: MuscleGroup? = nil
    @State private var selectedEquipment: Equipment? = nil
    @State private var favoritesOnly: Bool = false
    @State private var selectedIds: [String] = []
    @State private var showingCreate: Bool = false

    public init(multiSelect: Bool = true, onPick: @escaping ([String], Bool) -> Void) {
        self.multiSelect = multiSelect
        self.onPick = onPick
    }

    private var filtered: [Exercise] {
        let usage = appState.exerciseUsageCounts()
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return appState.exercises.filter { ex in
            guard !ex.isArchived else { return false }
            if favoritesOnly && !ex.isFavorite { return false }
            if let g = selectedGroup, !ex.primaryMuscles.contains(where: { $0.group == g }) { return false }
            if let eq = selectedEquipment, ex.equipment != eq { return false }
            if !q.isEmpty {
                let hay = "\(ex.name) \(ex.displayName) \(ex.equipmentLabel) \(ex.muscleSummary(max: 6))".lowercased()
                if !hay.contains(q) { return false }
            }
            return true
        }.sorted { a, b in
            let ua = usage[a.id] ?? 0
            let ub = usage[b.id] ?? 0
            if ua != ub { return ua > ub }
            if a.isFavorite != b.isFavorite { return a.isFavorite && !b.isFavorite }
            return a.displayName.localizedCaseInsensitiveCompare(b.displayName) == .orderedAscending
        }
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        filterChip("Favorites", selected: favoritesOnly) { favoritesOnly.toggle() }
                        Menu {
                            Button("All muscles") { selectedGroup = nil }
                            ForEach(MuscleGroup.allCases, id: \.self) { g in Button(g.label) { selectedGroup = g } }
                        } label: {
                            chipText(selectedGroup?.label ?? "Muscle", selected: selectedGroup != nil)
                        }
                        Menu {
                            Button("All equipment") { selectedEquipment = nil }
                            ForEach(Equipment.allCases, id: \.self) { eq in Button(eq.label) { selectedEquipment = eq } }
                        } label: {
                            chipText(selectedEquipment?.label ?? "Equipment", selected: selectedEquipment != nil)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }

                List {
                    ForEach(filtered) { ex in
                        let isChosen = selectedIds.contains(ex.id)
                        Button {
                            if multiSelect {
                                if let i = selectedIds.firstIndex(of: ex.id) {
                                    selectedIds.remove(at: i)
                                } else {
                                    selectedIds.append(ex.id)
                                }
                            } else {
                                onPick([ex.id], false)
                            }
                        } label: {
                            HStack(spacing: 12) {
                                if multiSelect {
                                    Image(systemName: isChosen ? "checkmark.circle.fill" : "circle")
                                        .foregroundColor(isChosen ? palette.primary : palette.outline)
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(ex.displayName)
                                        .font(.body.weight(.medium))
                                        .foregroundColor(palette.onSurface)
                                    Text("\(ex.equipmentLabel) · \(ex.muscleSummary())")
                                        .font(.caption)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                                Spacer()
                                if ex.isFavorite {
                                    Image(systemName: "star.fill")
                                        .font(.caption)
                                        .foregroundColor(palette.tertiary)
                                }
                            }
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .listRowBackground(isChosen ? palette.primaryContainer.opacity(0.35) : palette.background)
                    }
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)

                if multiSelect && !selectedIds.isEmpty {
                    HStack(spacing: 10) {
                        Button {
                            onPick(selectedIds, false)
                        } label: {
                            Text("Add (\(selectedIds.count))")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(palette.onPrimary)
                                .frame(maxWidth: .infinity)
                                .frame(height: 44)
                                .background(palette.primary)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)

                        if selectedIds.count >= 2 {
                            Button {
                                onPick(selectedIds, true)
                            } label: {
                                Label("Add as superset", systemImage: "link")
                                    .font(.subheadline.weight(.bold))
                                    .foregroundColor(palette.onSecondaryContainer)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 44)
                                    .background(palette.secondaryContainer)
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(14)
                    .background(palette.surfaceContainer)
                }
            }
            .background(palette.background)
            .searchable(text: $searchText, prompt: "Search exercises")
            .navigationTitle(multiSelect ? "Add exercises" : "Replace exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .primaryAction) {
                    Button { showingCreate = true } label: { Image(systemName: "plus") }
                }
            }
            .sheet(isPresented: $showingCreate) {
                ExerciseEditSheet(existing: nil)
                    .environmentObject(appState)
                    .environment(\.ironLogPalette, palette)
            }
        }
    }

    private func filterChip(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) { chipText(title, selected: selected) }.buttonStyle(.plain)
    }

    private func chipText(_ title: String, selected: Bool) -> some View {
        Text(title)
            .font(.caption.weight(.semibold))
            .foregroundColor(selected ? palette.onPrimaryContainer : palette.onSurfaceVariant)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(selected ? palette.primaryContainer : palette.surfaceContainer)
            .clipShape(Capsule())
            .overlay(Capsule().stroke(selected ? palette.primary : palette.outlineVariant, lineWidth: 1))
    }
}

// MARK: - Exercise Detail View (Demo / Muscles / History tabs + DemoBuilder)

public struct ExerciseDetailView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    let exercise: Exercise

    @State private var selectedTab: Int = 0
    @State private var showingEdit: Bool = false
    @State private var showingDemoBuilder: Bool = false

    public init(exercise: Exercise) {
        self.exercise = exercise
    }

    private var liveExercise: Exercise {
        appState.exercisesById[exercise.id] ?? exercise
    }

    public var body: some View {
        let ex = liveExercise
        VStack(spacing: 0) {
            Picker("Tab", selection: $selectedTab) {
                Text("Demo").tag(0)
                Text("Muscles").tag(1)
                Text("History").tag(2)
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .onChange(of: selectedTab) { newTab in
                appState.updateSettings { $0.exerciseTab = newTab }
            }

            if selectedTab == 0 {
                demoTab(ex)
            } else if selectedTab == 1 {
                musclesTab(ex)
            } else {
                ExerciseStatsView(exercise: ex)
            }
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle(ex.displayName)
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            selectedTab = min(2, max(0, appState.settings.exerciseTab))
        }
        .toolbar {
            ToolbarItemGroup(placement: .primaryAction) {
                Button {
                    appState.repository.toggleFavorite(exerciseId: ex.id)
                    appState.refresh()
                } label: {
                    Image(systemName: ex.isFavorite ? "star.fill" : "star")
                        .foregroundColor(ex.isFavorite ? palette.tertiary : palette.onSurfaceVariant)
                }
                Menu {
                    Button { showingEdit = true } label: { Label("Edit exercise", systemImage: "pencil") }
                    Button { showingDemoBuilder = true } label: { Label("Customize demo", systemImage: "figure.strengthtraining.traditional") }
                    Button {
                        appState.repository.toggleArchived(exerciseId: ex.id)
                        appState.refresh()
                    } label: {
                        Label(ex.isArchived ? "Unarchive" : "Archive", systemImage: "archivebox")
                    }
                } label: {
                    Image(systemName: "ellipsis.circle")
                }
            }
        }
        .sheet(isPresented: $showingEdit) {
            ExerciseEditSheet(existing: ex)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .sheet(isPresented: $showingDemoBuilder) {
            DemoBuilderSheet(exercise: ex)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
    }

    private func demoTab(_ ex: Exercise) -> some View {
        let spec = DemoBuilder.inferSpec(for: ex)
        return ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                // Movement Demo Spec Card
                AppCard(cornerRadius: 20) {
                    VStack(spacing: 10) {
                        HStack(spacing: 14) {
                            MuscleMapView(primary: Set(ex.primaryMuscles), secondary: Set(ex.secondaryMuscles), showLabels: false)
                                .frame(width: 120)
                            VStack(alignment: .leading, spacing: 6) {
                                Text(ex.equipmentLabel)
                                    .font(.caption.weight(.bold))
                                    .foregroundColor(palette.primary)
                                Text(spec.movement.label)
                                    .font(.headline.weight(.bold))
                                    .foregroundColor(palette.onSurface)
                                Text("\(spec.orientation.label) · \(spec.setup.label)")
                                    .font(.caption)
                                    .foregroundColor(palette.onSurfaceVariant)
                                Text(spec.unilateral ? "Unilateral (\(spec.preferredView.rawValue) view)" : "Bilateral (\(spec.preferredView.rawValue) view)")
                                    .font(.caption2)
                                    .foregroundColor(palette.onSurfaceVariant)
                                Button("Customize demo") {
                                    showingDemoBuilder = true
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.primary)
                                .padding(.top, 2)
                            }
                            Spacer()
                        }
                    }
                    .padding(14)
                }

                if !ex.instructions.isEmpty {
                    SectionTitle("Instructions")
                    AppCard {
                        VStack(alignment: .leading, spacing: 8) {
                            let steps = ex.instructions.components(separatedBy: .newlines).filter { !$0.isEmpty }
                            ForEach(Array(steps.enumerated()), id: \.offset) { idx, step in
                                HStack(alignment: .top, spacing: 8) {
                                    Text("\(idx + 1).")
                                        .font(.subheadline.weight(.bold).monospacedDigit())
                                        .foregroundColor(palette.primary)
                                    Text(step)
                                        .font(.subheadline)
                                        .foregroundColor(palette.onSurface)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(14)
                    }
                }

                if !ex.tips.isEmpty {
                    SectionTitle("Tips")
                    AppCard(containerColor: palette.secondaryContainer.opacity(0.45)) {
                        Text(ex.tips)
                            .font(.subheadline)
                            .foregroundColor(palette.onSurface)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(14)
                    }
                }
            }
            .padding(16)
        }
    }

    private func musclesTab(_ ex: Exercise) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                AppCard(cornerRadius: 20) {
                    MuscleMapView(primary: Set(ex.primaryMuscles), secondary: Set(ex.secondaryMuscles))
                        .padding(16)
                }

                if !ex.primaryMuscles.isEmpty {
                    SectionTitle("Primary muscles")
                    muscleChips(ex.primaryMuscles, color: palette.muscleHot)
                }
                if !ex.secondaryMuscles.isEmpty {
                    SectionTitle("Assisting muscles")
                    muscleChips(ex.secondaryMuscles, color: palette.muscleWarm)
                }
            }
            .padding(16)
        }
    }

    private func muscleChips(_ muscles: [Muscle], color: Color) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 110), spacing: 8)], alignment: .leading, spacing: 8) {
            ForEach(muscles, id: \.self) { m in
                HStack(spacing: 6) {
                    Circle().fill(color).frame(width: 10, height: 10)
                    Text(m.label)
                        .font(.caption.weight(.semibold))
                        .foregroundColor(palette.onSurface)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(palette.surfaceContainer)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(palette.outlineVariant, lineWidth: 1))
            }
        }
    }
}

// MARK: - DemoBuilder Sheet

private struct DemoBuilderSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let exercise: Exercise
    @State private var spec: DemoBuildSpec

    init(exercise: Exercise) {
        self.exercise = exercise
        self._spec = State(initialValue: DemoBuilder.inferSpec(for: exercise))
    }

    var body: some View {
        NavigationStack {
            Form {
                Picker("Orientation", selection: $spec.orientation) {
                    ForEach(DemoOrientation.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Picker("Movement", selection: $spec.movement) {
                    ForEach(DemoMovement.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Picker("Implement", selection: $spec.weight) {
                    ForEach(DemoWeight.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Picker("Setup", selection: $spec.setup) {
                    ForEach(DemoSetup.allCases, id: \.self) { Text($0.label).tag($0) }
                }
                Picker("View", selection: $spec.preferredView) {
                    ForEach(FigureView.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                }
                Toggle("Unilateral (single arm / leg)", isOn: $spec.unilateral)
            }
            .navigationTitle("Customize demo")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        var copy = exercise
                        copy.demoSpec = spec.encode()
                        appState.repository.updateExercise(copy)
                        appState.refresh()
                        dismiss()
                    }
                }
            }
        }
    }
}

// MARK: - Create / Edit Exercise Sheet

public struct ExerciseEditSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let existing: Exercise?

    @State private var name: String = ""
    @State private var equipment: Equipment = .barbell
    @State private var trackType: TrackType = .weightReps
    @State private var primaryMuscles: Set<Muscle> = []
    @State private var secondaryMuscles: Set<Muscle> = []
    @State private var instructions: String = ""
    @State private var tips: String = ""

    public init(existing: Exercise?) {
        self.existing = existing
        if let e = existing {
            self._name = State(initialValue: e.name)
            self._equipment = State(initialValue: e.equipment)
            self._trackType = State(initialValue: e.trackType)
            self._primaryMuscles = State(initialValue: Set(e.primaryMuscles))
            self._secondaryMuscles = State(initialValue: Set(e.secondaryMuscles))
            self._instructions = State(initialValue: e.instructions)
            self._tips = State(initialValue: e.tips)
        }
    }

    public var body: some View {
        NavigationStack {
            Form {
                Section("Basics") {
                    TextField("Exercise name", text: $name)
                    Picker("Equipment", selection: $equipment) {
                        ForEach(Equipment.allCases, id: \.self) { Text($0.label).tag($0) }
                    }
                    Picker("Tracking", selection: $trackType) {
                        ForEach(TrackType.allCases, id: \.self) { Text($0.label).tag($0) }
                    }
                }

                Section("Primary muscles") {
                    ForEach(Muscle.allCases, id: \.self) { m in
                        Toggle(m.label, isOn: Binding(
                            get: { primaryMuscles.contains(m) },
                            set: { on in
                                if on { primaryMuscles.insert(m); secondaryMuscles.remove(m) }
                                else { primaryMuscles.remove(m) }
                            }
                        ))
                    }
                }

                Section("Assisting muscles") {
                    ForEach(Muscle.allCases, id: \.self) { m in
                        Toggle(m.label, isOn: Binding(
                            get: { secondaryMuscles.contains(m) },
                            set: { on in
                                if on { secondaryMuscles.insert(m); primaryMuscles.remove(m) }
                                else { secondaryMuscles.remove(m) }
                            }
                        ))
                    }
                }

                Section("Instructions & tips") {
                    TextField("Step-by-step instructions", text: $instructions, axis: .vertical).lineLimit(3...8)
                    TextField("Tips", text: $tips, axis: .vertical).lineLimit(2...5)
                }
            }
            .navigationTitle(existing == nil ? "New exercise" : "Edit exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !trimmed.isEmpty else { return }
                        if var ex = existing {
                            ex.name = trimmed
                            ex.equipment = equipment
                            ex.trackType = trackType
                            ex.primaryMuscles = Array(primaryMuscles).sorted { $0.ordinal < $1.ordinal }
                            ex.secondaryMuscles = Array(secondaryMuscles).sorted { $0.ordinal < $1.ordinal }
                            ex.instructions = instructions
                            ex.tips = tips
                            appState.repository.updateExercise(ex)
                        } else {
                            let newEx = Exercise(
                                id: "custom_\(UUID().uuidString)",
                                name: trimmed,
                                equipment: equipment,
                                trackType: trackType,
                                primaryMuscles: Array(primaryMuscles).sorted { $0.ordinal < $1.ordinal },
                                secondaryMuscles: Array(secondaryMuscles).sorted { $0.ordinal < $1.ordinal },
                                instructions: instructions,
                                tips: tips,
                                isBuiltIn: false
                            )
                            appState.repository.addExercise(newEx)
                        }
                        appState.refresh()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
    }
}
