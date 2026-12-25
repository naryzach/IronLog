import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct StartSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    @State private var deletingRoutine: Routine? = nil
    @State private var showingWeakSpot: Bool = false

    public init() {}

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 4) {
                    sheetRow(icon: "plus", title: "Empty workout", subtitle: "Add exercises as you go") {
                        dismiss()
                        appState.startEmptyWorkout()
                    }
                    sheetRow(icon: "sparkles", title: "Smart weak-spot workout", subtitle: "Build a routine targeting your least-worked muscles") {
                        showingWeakSpot = true
                    }

                    if !appState.routines.isEmpty {
                        Divider().padding(.vertical, 6)
                        Text("Your routines")
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(palette.onSurfaceVariant)
                            .padding(.horizontal, 20)
                            .padding(.vertical, 4)

                        ForEach(appState.routines) { routine in
                            HStack(spacing: 0) {
                                sheetRow(
                                    icon: "play.fill",
                                    title: routine.name,
                                    subtitle: "\(WeightFormatter.count(routine.exercises.count, "exercise")) · \(WeightFormatter.count(routine.totalSets, "set"))",
                                    enabled: !routine.exercises.isEmpty
                                ) {
                                    dismiss()
                                    appState.startWorkout(from: routine)
                                }

                                Menu {
                                    Button {
                                        dismiss()
                                        appState.editingRoutineId = routine.id
                                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                                            appState.showingRoutineEditor = true
                                        }
                                    } label: {
                                        Label("Edit", systemImage: "pencil")
                                    }
                                    Button {
                                        _ = appState.repository.duplicateRoutine(id: routine.id)
                                        appState.refresh()
                                    } label: {
                                        Label("Duplicate", systemImage: "doc.on.doc")
                                    }
                                    Button(role: .destructive) {
                                        deletingRoutine = routine
                                    } label: {
                                        Label("Delete", systemImage: "trash")
                                    }
                                } label: {
                                    Image(systemName: "ellipsis")
                                        .font(.body)
                                        .foregroundColor(palette.onSurfaceVariant)
                                        .frame(width: 44, height: 44)
                                }
                                .padding(.trailing, 8)
                            }
                        }
                    }

                    Divider().padding(.vertical, 6)
                    sheetRow(icon: "plus.rectangle.on.folder", title: "New routine", subtitle: "Plan a workout to repeat") {
                        dismiss()
                        appState.editingRoutineId = nil
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) {
                            appState.showingRoutineEditor = true
                        }
                    }
                }
                .padding(.vertical, 12)
            }
            .background(palette.background)
            .navigationTitle("Start a workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
            }
            .sheet(isPresented: $showingWeakSpot) {
                WeakSpotSheet(days: 30) { started in
                    showingWeakSpot = false
                    dismiss()
                    if started {
                        appState.presentingActiveWorkout = true
                    }
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
            .alert(
                "Delete \"\(deletingRoutine?.name ?? "")\"?",
                isPresented: Binding(get: { deletingRoutine != nil }, set: { if !$0 { deletingRoutine = nil } })
            ) {
                Button("Delete", role: .destructive) {
                    if let r = deletingRoutine {
                        appState.repository.deleteRoutine(id: r.id)
                        appState.refresh()
                    }
                    deletingRoutine = nil
                }
                Button("Cancel", role: .cancel) { deletingRoutine = nil }
            } message: {
                Text("Your logged workouts are not affected.")
            }
        }
    }

    private func sheetRow(
        icon: String,
        title: String,
        subtitle: String,
        enabled: Bool = true,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.body.weight(.semibold))
                    .foregroundColor(enabled ? palette.primary : palette.outline)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.body.weight(.medium))
                        .foregroundColor(enabled ? palette.onSurface : palette.outline)
                        .lineLimit(1)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(palette.onSurfaceVariant)
                        .lineLimit(1)
                }
                Spacer()
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 10)
            .contentShape(Rectangle())
        }
        .disabled(!enabled)
        .buttonStyle(.plain)
    }
}
