import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Full Android-parity Routine Editor:
/// - Simple (sets + rep range) vs Detailed (`SetPlan` with fixed weight, `%1RM`, `%TM`, `%TW`)
/// - Routine Supersets (link with below / remove from superset, 5pt colored bar + 9% tint + `SUPERSET · X of Y`)
/// - Reorder, duplicate, per-exercise rest & notes
/// - Multi-select Exercise Picker with "Add as superset"
/// - JSON Import / Export + Copy AI prompt
public struct RoutineEditView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let routineId: String?

    @State private var name: String = ""
    @State private var notes: String = ""
    @State private var items: [RoutineExercise] = []
    @State private var loaded: Bool = false
    @State private var showingPicker: Bool = false
    @State private var replacingIndex: Int? = nil
    @State private var showingJsonImport: Bool = false
    @State private var importText: String = ""
    @State private var statusMessage: String? = nil

    public init(routineId: String? = nil) {
        self.routineId = routineId
    }

    public var body: some View {
        let exMap = appState.exercisesById
        let marks = SupersetMarks.ofRoutineExercises(items)
        let allDetailed = !items.isEmpty && items.allSatisfy(\.isDetailed)

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    // Name & notes
                    AppCard {
                        VStack(spacing: 10) {
                            TextField("Routine name (e.g. Push Day)", text: $name)
                                .font(.headline)
                                .padding(10)
                                .background(palette.surfaceContainerHighest)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            TextField("Notes (optional)", text: $notes)
                                .font(.subheadline)
                                .padding(10)
                                .background(palette.surfaceContainerHighest)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                        .padding(14)
                    }

                    // Simple vs Detailed mode switch
                    if !items.isEmpty {
                        Picker("Mode", selection: Binding(
                            get: { allDetailed },
                            set: { detailed in toggleAllDetailed(detailed) }
                        )) {
                            Text("Simple (sets & reps)").tag(false)
                            Text("Detailed (per-set / %)").tag(true)
                        }
                        .pickerStyle(.segmented)
                    }

                    ForEach(Array(items.enumerated()), id: \.element.id) { idx, item in
                        RoutineExerciseEditorCard(
                            index: idx,
                            totalCount: items.count,
                            item: $items[idx],
                            exercise: exMap[item.exerciseId],
                            mark: marks[idx],
                            unit: appState.weightUnit,
                            onJoinNext: {
                                let updated = RoutineSupersets.joinWithNext(items.map(\.supersetId), index: idx)
                                for i in items.indices { items[i].supersetId = updated[i] }
                            },
                            onLeaveSuperset: {
                                let updated = RoutineSupersets.leave(items.map(\.supersetId), index: idx)
                                for i in items.indices { items[i].supersetId = updated[i] }
                            },
                            onMoveUp: {
                                guard idx > 0 else { return }
                                items.swapAt(idx, idx - 1)
                            },
                            onMoveDown: {
                                guard idx < items.count - 1 else { return }
                                items.swapAt(idx, idx + 1)
                            },
                            onReplace: {
                                replacingIndex = idx
                                showingPicker = true
                            },
                            onRemove: {
                                items.remove(at: idx)
                            }
                        )
                    }

                    Button {
                        replacingIndex = nil
                        showingPicker = true
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "plus")
                            Text("Add exercise").fontWeight(.semibold)
                        }
                        .foregroundColor(palette.primary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(palette.surfaceContainerLow)
                        .clipShape(RoundedRectangle(cornerRadius: palette.cardCornerRadius))
                        .overlay(RoundedRectangle(cornerRadius: palette.cardCornerRadius).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
                .padding(16)
                .padding(.bottom, 40)
            }
            .background(palette.background.ignoresSafeArea())
            .navigationTitle(routineId == nil ? "New routine" : "Edit routine")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItemGroup(placement: .primaryAction) {
                    Menu {
                        Button {
                            showingJsonImport = true
                        } label: {
                            Label("Paste routine JSON", systemImage: "doc.on.clipboard")
                        }
                        Button {
                            #if canImport(UIKit)
                            UIPasteboard.general.string = RoutineImporter.claudePrompt
                            #endif
                            statusMessage = "AI screenshot-to-routine prompt copied to clipboard."
                        } label: {
                            Label("Copy AI prompt", systemImage: "sparkles")
                        }
                        if !items.isEmpty {
                            Button {
                                let draft = Routine(id: routineId ?? UUID().uuidString, name: name.isEmpty ? "Routine" : name, notes: notes, exercises: items)
                                let json = RoutineImporter.exportJSON(routines: [draft], exercises: appState.exercises, unit: appState.weightUnit)
                                #if canImport(UIKit)
                                UIPasteboard.general.string = json
                                #endif
                                statusMessage = "Routine JSON copied to clipboard."
                            } label: {
                                Label("Copy routine JSON", systemImage: "square.and.arrow.up")
                            }
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                    }

                    Button("Save") {
                        saveRoutine()
                    }
                    .fontWeight(.bold)
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .onAppear {
                if !loaded {
                    loaded = true
                    if let rid = routineId, let existing = appState.routines.first(where: { $0.id == rid }) {
                        name = existing.name
                        notes = existing.notes
                        items = existing.orderedExercises
                    }
                }
            }
            .sheet(isPresented: $showingPicker) {
                ExercisePickerSheet(
                    multiSelect: replacingIndex == nil,
                    onPick: { ids, asSuperset in
                        if let idx = replacingIndex, let first = ids.first, items.indices.contains(idx) {
                            items[idx].exerciseId = first
                            replacingIndex = nil
                        } else {
                            let group = (asSuperset && ids.count > 1) ? RoutineSupersets.newId() : nil
                            for id in ids {
                                items.append(RoutineExercise(
                                    exerciseId: id,
                                    position: items.count,
                                    targetSetsCount: 3,
                                    repsMin: 8,
                                    repsMax: 12,
                                    restSeconds: appState.settings.defaultRestSeconds,
                                    supersetId: group
                                ))
                            }
                        }
                        showingPicker = false
                    }
                )
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
            .sheet(isPresented: $showingJsonImport) {
                NavigationStack {
                    VStack(spacing: 12) {
                        Text("Paste routine JSON (including markdown code blocks from Claude/ChatGPT).")
                            .font(.caption)
                            .foregroundColor(palette.onSurfaceVariant)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        TextEditor(text: $importText)
                            .font(.caption.monospaced())
                            .padding(8)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                    .padding(16)
                    .background(palette.background)
                    .navigationTitle("Import routine JSON")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showingJsonImport = false } }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Import") {
                                do {
                                    let report = try appState.repository.importRoutinesText(importText, assumedUnit: appState.weightUnit)
                                    appState.refresh()
                                    showingJsonImport = false
                                    importText = ""
                                    statusMessage = report.summary
                                } catch {
                                    statusMessage = error.localizedDescription
                                }
                            }
                        }
                    }
                }
            }
            .alert("Routine", isPresented: Binding(get: { statusMessage != nil }, set: { if !$0 { statusMessage = nil } })) {
                Button("OK") { statusMessage = nil }
            } message: {
                Text(statusMessage ?? "")
            }
        }
    }

    private func toggleAllDetailed(_ detailed: Bool) {
        for i in items.indices {
            if detailed {
                if items[i].setPlan == nil {
                    let sets = (0..<max(1, items[i].targetSetsCount)).map { _ in
                        PlannedSet(type: .normal, reps: items[i].repsMin > 0 ? items[i].repsMin : 8)
                    }
                    items[i].setPlan = SetPlan.encode(sets)
                }
            } else {
                if let decoded = SetPlan.decode(items[i].setPlan) {
                    items[i].targetSetsCount = max(1, SetPlan.workingSets(decoded))
                    if let r = SetPlan.repsRange(decoded) {
                        items[i].repsMin = r.lowerBound
                        items[i].repsMax = r.upperBound
                    }
                }
                items[i].setPlan = nil
            }
        }
    }

    private func saveRoutine() {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let routine = Routine(
            id: routineId ?? UUID().uuidString,
            name: trimmed,
            notes: notes.trimmingCharacters(in: .whitespacesAndNewlines),
            exercises: items
        )
        appState.repository.saveRoutine(routine)
        appState.refresh()
        dismiss()
    }
}

private struct RoutineExerciseEditorCard: View {
    @Environment(\.ironLogPalette) private var palette
    let index: Int
    let totalCount: Int
    @Binding var item: RoutineExercise
    let exercise: Exercise?
    let mark: SupersetMark?
    let unit: WeightUnit
    let onJoinNext: () -> Void
    let onLeaveSuperset: () -> Void
    let onMoveUp: () -> Void
    let onMoveDown: () -> Void
    let onReplace: () -> Void
    let onRemove: () -> Void

    var body: some View {
        let accent = mark.map { SupersetColors.color(slot: $0.slot, palette: palette) }
        let bg = mark.map { SupersetColors.tintedCardColor(slot: $0.slot, palette: palette) } ?? palette.surfaceContainerLow

        AppCard(containerColor: bg, cornerRadius: 16) {
            HStack(spacing: 0) {
                if let accent = accent {
                    Rectangle().fill(accent).frame(width: 5)
                }
                VStack(alignment: .leading, spacing: 8) {
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 2) {
                            if let m = mark, let accent = accent {
                                Text("SUPERSET · \(m.position) of \(m.size)")
                                    .font(.caption2.weight(.bold))
                                    .foregroundColor(accent)
                            }
                            Text(exercise?.displayName ?? item.exerciseId)
                                .font(.headline.weight(.bold))
                                .foregroundColor(palette.primary)
                            if let eq = exercise?.equipmentLabel {
                                Text(eq)
                                    .font(.caption)
                                    .foregroundColor(palette.onSurfaceVariant)
                            }
                        }
                        Spacer()
                        Menu {
                            Button {
                                if item.setPlan == nil {
                                    let sets = (0..<max(1, item.targetSetsCount)).map { _ in
                                        PlannedSet(type: .normal, reps: item.repsMin > 0 ? item.repsMin : 8)
                                    }
                                    item.setPlan = SetPlan.encode(sets)
                                } else {
                                    item.setPlan = nil
                                }
                            } label: {
                                Label(item.setPlan == nil ? "Switch to Detailed sets" : "Switch to Simple sets", systemImage: "slider.horizontal.3")
                            }
                            if index < totalCount - 1 {
                                Button(action: onJoinNext) {
                                    Label(mark == nil ? "Superset with below" : "Add below to superset", systemImage: "link")
                                }
                            }
                            if mark != nil {
                                Button(action: onLeaveSuperset) { Label("Remove from superset", systemImage: "link.badge.plus") }
                            }
                            if index > 0 { Button(action: onMoveUp) { Label("Move up", systemImage: "chevron.up") } }
                            if index < totalCount - 1 { Button(action: onMoveDown) { Label("Move down", systemImage: "chevron.down") } }
                            Button(action: onReplace) { Label("Replace exercise", systemImage: "arrow.left.arrow.right") }
                            Divider()
                            Button(role: .destructive, action: onRemove) { Label("Remove", systemImage: "trash") }
                        } label: {
                            Image(systemName: "ellipsis")
                                .foregroundColor(palette.onSurfaceVariant)
                                .frame(width: 30, height: 30)
                        }
                    }

                    if let plan = SetPlan.decode(item.setPlan) {
                        detailedSetPlanEditor(plan)
                    } else {
                        // Simple Mode: Sets, Min Reps, Max Reps, Rest
                        HStack(spacing: 10) {
                            stepperPill(label: "Sets", value: $item.targetSetsCount, range: 1...20)
                            stepperPill(label: "Min reps", value: $item.repsMin, range: 1...50)
                            stepperPill(label: "Max reps", value: Binding(
                                get: { max(item.repsMin, item.repsMax) },
                                set: { item.repsMax = max(item.repsMin, $0) }
                            ), range: 1...50)
                        }
                    }

                    // Rest & notes
                    HStack(spacing: 8) {
                        HStack(spacing: 4) {
                            Image(systemName: "timer").font(.caption).foregroundColor(palette.onSurfaceVariant)
                            Text("Rest \(item.restSeconds ?? 90)s")
                                .font(.caption.weight(.medium).monospacedDigit())
                                .foregroundColor(palette.onSurface)
                            Button("-") { item.restSeconds = max(15, (item.restSeconds ?? 90) - 15) }
                                .font(.caption.weight(.bold))
                                .padding(.horizontal, 6)
                            Button("+") { item.restSeconds = min(600, (item.restSeconds ?? 90) + 15) }
                                .font(.caption.weight(.bold))
                                .padding(.horizontal, 6)
                        }
                        .padding(.horizontal, 8)
                        .padding(.vertical, 5)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 8))

                        TextField("Exercise note", text: $item.notes)
                            .font(.caption)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 6)
                            .background(palette.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                }
                .padding(12)
            }
        }
    }

    private func stepperPill(label: String, value: Binding<Int>, range: ClosedRange<Int>) -> some View {
        VStack(spacing: 3) {
            Text(label)
                .font(.caption2)
                .foregroundColor(palette.onSurfaceVariant)
            HStack(spacing: 6) {
                Button("-") { if value.wrappedValue > range.lowerBound { value.wrappedValue -= 1 } }
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(palette.primary)
                Text("\(value.wrappedValue)")
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundColor(palette.onSurface)
                    .frame(minWidth: 22)
                Button("+") { if value.wrappedValue < range.upperBound { value.wrappedValue += 1 } }
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(palette.primary)
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 6)
            .background(palette.surfaceContainerHighest)
            .clipShape(RoundedRectangle(cornerRadius: 8))
        }
        .frame(maxWidth: .infinity)
    }

    private func detailedSetPlanEditor(_ sets: [PlannedSet]) -> some View {
        VStack(spacing: 6) {
            ForEach(Array(sets.enumerated()), id: \.offset) { sIdx, ps in
                HStack(spacing: 6) {
                    // SetType button
                    Menu {
                        ForEach(SetType.allCases, id: \.self) { t in
                            Button(t.label) {
                                var copy = sets
                                copy[sIdx].type = t
                                item.setPlan = SetPlan.encode(copy)
                            }
                        }
                        Divider()
                        Button("Fixed weight") {
                            var copy = sets
                            copy[sIdx].oneRmPercent = nil
                            copy[sIdx].isTrainingWeight = false
                            item.setPlan = SetPlan.encode(copy)
                        }
                        Button("% of 1RM") {
                            var copy = sets
                            copy[sIdx].oneRmPercent = copy[sIdx].oneRmPercent ?? 75
                            copy[sIdx].percentBase = .oneRm
                            copy[sIdx].isTrainingWeight = false
                            item.setPlan = SetPlan.encode(copy)
                        }
                        Button("% of TM") {
                            var copy = sets
                            copy[sIdx].oneRmPercent = copy[sIdx].oneRmPercent ?? 75
                            copy[sIdx].percentBase = .trainingMax
                            copy[sIdx].isTrainingWeight = false
                            item.setPlan = SetPlan.encode(copy)
                        }
                        Button("% of Train Wt") {
                            var copy = sets
                            copy[sIdx].oneRmPercent = copy[sIdx].oneRmPercent ?? 80
                            copy[sIdx].percentBase = .workingWeight
                            copy[sIdx].isTrainingWeight = false
                            item.setPlan = SetPlan.encode(copy)
                        }
                        Button("Training Weight anchor") {
                            var copy = sets
                            copy[sIdx].isTrainingWeight = true
                            copy[sIdx].oneRmPercent = nil
                            copy[sIdx].percentBase = .workingWeight
                            item.setPlan = SetPlan.encode(copy)
                        }
                    } label: {
                        Text(ps.isTrainingWeight ? "TW" : (ps.type == .normal ? "\(sIdx + 1)" : ps.type.short))
                            .font(.caption.weight(.bold))
                            .foregroundColor(Fmt.setTypeColor(ps.type, palette: palette))
                            .frame(width: 28, height: 32)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                    }

                    // Weight or % input
                    if ps.isTrainingWeight {
                        Text("Train Wt")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.primary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 32)
                            .background(palette.primaryContainer.opacity(0.5))
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                    } else if let pct = ps.oneRmPercent {
                        HStack(spacing: 4) {
                            TextField("75", value: Binding(
                                get: { pct },
                                set: { v in
                                    var copy = sets
                                    copy[sIdx].oneRmPercent = max(1, min(200, v))
                                    item.setPlan = SetPlan.encode(copy)
                                }
                            ), format: .number)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.center)
                            .font(.caption.weight(.semibold).monospacedDigit())
                            Text("% \(ps.percentBase.label)")
                                .font(.caption2.weight(.semibold))
                                .foregroundColor(palette.primary)
                        }
                        .padding(.horizontal, 6)
                        .frame(maxWidth: .infinity)
                        .frame(height: 32)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 6))
                    } else {
                        TextField("Auto (\(unit.label))", text: Binding(
                            get: { ps.weightKg.map { WeightFormatter.formatKg($0, unit: unit) } ?? "" },
                            set: { raw in
                                var copy = sets
                                if let v = Double(raw.replacingOccurrences(of: ",", with: ".")), v > 0 {
                                    copy[sIdx].weightKg = unit.toKg(v)
                                } else {
                                    copy[sIdx].weightKg = nil
                                }
                                item.setPlan = SetPlan.encode(copy)
                            }
                        ))
                        .keyboardType(.decimalPad)
                        .multilineTextAlignment(.center)
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .frame(maxWidth: .infinity)
                        .frame(height: 32)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 6))
                    }

                    // Reps
                    TextField("reps", text: Binding(
                        get: { ps.reps.map(String.init) ?? "" },
                        set: { raw in
                            var copy = sets
                            copy[sIdx].reps = Int(raw.filter(\.isNumber)).flatMap { $0 > 0 ? $0 : nil }
                            item.setPlan = SetPlan.encode(copy)
                        }
                    ))
                    .keyboardType(.numberPad)
                    .multilineTextAlignment(.center)
                    .font(.caption.weight(.semibold).monospacedDigit())
                    .frame(width: 56, height: 32)
                    .background(palette.surfaceContainerHighest)
                    .clipShape(RoundedRectangle(cornerRadius: 6))

                    Button {
                        var copy = sets
                        copy.remove(at: sIdx)
                        item.setPlan = copy.isEmpty ? nil : SetPlan.encode(copy)
                    } label: {
                        Image(systemName: "minus.circle")
                            .font(.caption)
                            .foregroundColor(palette.error)
                    }
                    .buttonStyle(.plain)
                }
            }

            HStack(spacing: 8) {
                Button("+ Working set") {
                    var copy = sets
                    copy.append(sets.last ?? PlannedSet(type: .normal, reps: 8))
                    item.setPlan = SetPlan.encode(copy)
                }
                Button("+ Warm-up") {
                    var copy = sets
                    copy.insert(PlannedSet(type: .warmup, reps: 8, oneRmPercent: 50, percentBase: .oneRm), at: 0)
                    item.setPlan = SetPlan.encode(copy)
                }
            }
            .font(.caption.weight(.semibold))
            .foregroundColor(palette.primary)
        }
    }
}
