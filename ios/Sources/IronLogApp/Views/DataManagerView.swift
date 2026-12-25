import SwiftUI
import UniformTypeIdentifiers
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Data Manager (JSON / Templates / CSV Export & Import + Erase All)

public struct DataManagerView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var showingImport = false
    @State private var importReport: String? = nil
    @State private var confirmErase = false
    @State private var sharedFile: SharedFile? = nil
    @State private var alertInfo: (title: String, body: String)? = nil

    public init() {}

    public var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                SectionTitle("Export")
                exportCard(
                    title: "Full backup (.json)",
                    body: "Workouts, routines, programs, your own and changed exercises, and settings. Keep a copy somewhere else than on this phone.",
                    fileName: "IronLog-backup", fileType: "json"
                ) { appState.repository.exportFullJson() }
                exportCard(
                    title: "Routines & programs (.json)",
                    body: "Your routines, your own programs and changed preset programs, without the workout log. To share or move them.",
                    fileName: "IronLog-routines", fileType: "json"
                ) { appState.repository.exportTemplatesJson() }
                exportCard(
                    title: "Workout log (.csv)",
                    body: "One row per set, in \(appState.weightUnit.label). Opens in Excel, Numbers and Google Sheets.",
                    fileName: "IronLog-workouts", fileType: "csv"
                ) { appState.repository.exportCsv() }

                SectionTitle("Import")
                Text("A backup of IronLog, a routines & programs file, or routine JSON that an AI made from screenshots.")
                    .font(.subheadline)
                    .foregroundColor(palette.onSurfaceVariant)

                Button {
                    showingImport = true
                } label: {
                    Label("Import from a file or text", systemImage: "square.and.arrow.down")
                        .font(.headline)
                        .foregroundColor(palette.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(palette.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .buttonStyle(.plain)

                Button {
                    copy(RoutineImporter.claudePrompt, label: "The prompt for turning screenshots into routines")
                } label: {
                    Label("Copy AI screenshot-to-routine prompt", systemImage: "doc.on.doc")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(palette.primary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.outlineVariant, lineWidth: 1))
                }
                .buttonStyle(.plain)

                SectionTitle("Danger zone")
                Button {
                    confirmErase = true
                } label: {
                    Label("Erase all workout data", systemImage: "trash.fill")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(palette.error)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.error.opacity(0.6), lineWidth: 1))
                }
                .buttonStyle(.plain)
            }
            .padding(16)
            .padding(.bottom, 120)
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle("Import & export")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showingImport, onDismiss: {
            if let importReport { alertInfo = ("Import complete", importReport) }
            importReport = nil
        }) {
            ImportSheet { importReport = $0 }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .sheet(item: $sharedFile) { ShareSheet(url: $0.url) }
        .alert("Erase all workout data?", isPresented: $confirmErase) {
            Button("Erase everything", role: .destructive) {
                appState.discardActiveWorkout()
                appState.repository.eraseAllWorkoutData()
                appState.refresh()
                alertInfo = ("Done", "All workout data was erased.")
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This permanently deletes every workout, routine, custom program, and custom exercise on this device. Export a backup first if you might want this back.")
        }
        .alert(
            alertInfo?.title ?? "",
            isPresented: Binding(get: { alertInfo != nil }, set: { if !$0 { alertInfo = nil } })
        ) {
            Button("OK") { alertInfo = nil }
        } message: {
            Text(alertInfo?.body ?? "")
        }
    }

    private func exportCard(title: String, body: String, fileName: String, fileType: String, make: @escaping () -> String) -> some View {
        AppCard {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(palette.onSurface)
                Text(body)
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
                HStack(spacing: 20) {
                    Button {
                        share(make(), name: fileName, type: fileType)
                    } label: {
                        Label("Share file", systemImage: "square.and.arrow.up").frame(height: 36)
                    }
                    .accessibilityLabel("Share \(title)")
                    Button {
                        copy(make(), label: title)
                    } label: {
                        Label("Copy", systemImage: "doc.on.doc").frame(height: 36)
                    }
                    .accessibilityLabel("Copy \(title)")
                }
                .font(.subheadline.weight(.semibold))
                .foregroundColor(palette.primary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 14)
            .padding(.top, 14)
            .padding(.bottom, 6)
        }
    }

    private func share(_ text: String, name: String, type: String) {
        let day = DateFormatter()
        day.locale = Locale(identifier: "en_US_POSIX")
        day.dateFormat = "yyyy-MM-dd"
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("\(name)-\(day.string(from: Date())).\(type)")
        do {
            try Data(text.utf8).write(to: url, options: .atomic)
            sharedFile = SharedFile(url: url)
        } catch {
            alertInfo = ("The file could not be made", error.localizedDescription)
        }
    }

    private func copy(_ text: String, label: String) {
        UIPasteboard.general.string = text
        alertInfo = ("Copied", "\(label) is on the clipboard.")
    }
}

private struct SharedFile: Identifiable {
    let url: URL
    var id: String { url.path }
}

private struct ShareSheet: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [url], applicationActivities: nil)
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

// MARK: - Import

private struct ImportSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    /// Gets the summary of a successful import.
    let onDone: (String) -> Void

    @State private var mode: ImportMode = .merge
    @State private var text = ""
    @State private var file: (name: String, text: String)? = nil
    @State private var choosingFile = false
    @State private var confirmReplace = false
    @State private var problem: String? = nil

    private var source: String { file?.text ?? text }

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 12) {
                Picker("Import mode", selection: $mode) {
                    Text("Add to my data").tag(ImportMode.merge)
                    Text("Replace all").tag(ImportMode.replace)
                }
                .pickerStyle(.segmented)

                Text(mode == .replace
                     ? "Everything in IronLog on this phone is deleted first."
                     : "What you have stays as it is. What you have already is left out.")
                    .font(.caption)
                    .foregroundColor(mode == .replace ? palette.error : palette.onSurfaceVariant)

                if let file {
                    HStack {
                        Label(file.name, systemImage: "doc.text")
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(palette.onSurface)
                            .lineLimit(1)
                        Spacer()
                        Button("Remove") { self.file = nil }.font(.subheadline)
                    }
                    .padding(12)
                    .background(palette.surfaceContainerHighest)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                } else {
                    Button {
                        choosingFile = true
                    } label: {
                        Label("Choose a file", systemImage: "folder")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    Text("or paste the text here:")
                        .font(.caption)
                        .foregroundColor(palette.onSurfaceVariant)
                    TextEditor(text: $text)
                        .font(.caption.monospaced())
                        .scrollContentBackground(.hidden)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                        .padding(8)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                        .accessibilityLabel("Text to import")
                }

                if let problem {
                    Label(problem, systemImage: "exclamationmark.triangle.fill")
                        .font(.caption.weight(.medium))
                        .foregroundColor(palette.error)
                }
                Spacer(minLength: 0)
            }
            .padding(16)
            .background(palette.background.ignoresSafeArea())
            .navigationTitle("Import")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Import") {
                        if mode == .replace { confirmReplace = true } else { run() }
                    }
                    .disabled(source.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .fileImporter(isPresented: $choosingFile, allowedContentTypes: [.json, .plainText], onCompletion: read)
            .alert("Replace all your data?", isPresented: $confirmReplace) {
                Button("Replace all", role: .destructive, action: run)
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("\(WeightFormatter.count(appState.workouts.count, "workout")) and \(WeightFormatter.count(appState.routines.count, "routine")) on this phone are deleted. This cannot be undone.")
            }
        }
    }

    private func read(_ result: Result<URL, Error>) {
        do {
            let url = try result.get()
            let mayRead = url.startAccessingSecurityScopedResource()
            defer { if mayRead { url.stopAccessingSecurityScopedResource() } }
            file = (url.lastPathComponent, String(decoding: try Data(contentsOf: url), as: UTF8.self))
            problem = nil
        } catch {
            problem = "The file could not be opened: \(error.localizedDescription)"
        }
    }

    private func run() {
        do {
            let report = try appState.repository.importFullJson(source, mode: mode)
            if mode == .replace { appState.reloadActiveWorkout() } else { appState.refresh() }
            onDone(report.summary)
            dismiss()
        } catch {
            problem = error.localizedDescription
        }
    }
}
