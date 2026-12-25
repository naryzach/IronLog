import SwiftUI
import UniformTypeIdentifiers
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct SettingsView: View {
    @EnvironmentObject var state: AppState

    @State private var showingExportSheet = false
    @State private var exportUrl: URL? = nil

    public init() {}

    public var body: some View {
        NavigationStack {
            Form {
                // Units
                Section(header: Text("Units")) {
                    Picker("Weight Unit", selection: Binding(
                        get: { state.repository.weightUnit },
                        set: {
                            state.repository.setWeightUnit($0)
                            state.refresh()
                        }
                    )) {
                        ForEach(WeightUnit.allCases, id: \.self) { u in
                            Text(u.label.uppercased()).tag(u)
                        }
                    }
                    .pickerStyle(.segmented)
                }

                // 1RM Formula
                Section(header: Text("One-Rep Max Calculation")) {
                    Picker("Formula", selection: Binding(
                        get: { state.repository.defaultFormula },
                        set: {
                            state.repository.setDefaultFormula($0)
                            state.refresh()
                        }
                    )) {
                        ForEach(OneRmFormula.allCases, id: \.self) { f in
                            VStack(alignment: .leading) {
                                Text(f.label)
                            }.tag(f)
                        }
                    }

                    Text("Formula: \(state.repository.defaultFormula.formulaText)")
                        .font(.caption)
                        .foregroundColor(.secondary)
                }

                // Barbell & Equipment
                Section(header: Text("Barbell Settings")) {
                    HStack {
                        Text("Default Barbell Weight")
                        Spacer()
                        Text("\(WeightFormatter.format(state.repository.barbellWeight)) \(state.weightUnit.label)")
                            .foregroundColor(.secondary)
                    }
                }

                // Data & Export
                Section(header: Text("Data & Export")) {
                    Button {
                        prepareExport()
                    } label: {
                        Label("Export Workouts (CSV)", systemImage: "square.and.arrow.up")
                    }
                }

                // About
                Section(header: Text("About")) {
                    HStack {
                        Text("App")
                        Spacer()
                        Text("IronLog for iOS")
                            .foregroundColor(.secondary)
                    }
                    HStack {
                        Text("Version")
                        Spacer()
                        Text("1.0.0 (Native Swift)")
                            .foregroundColor(.secondary)
                    }
                }
            }
            .navigationTitle("Settings")
            .sheet(isPresented: $showingExportSheet) {
                if let url = exportUrl {
                    ActivityShareView(activityItems: [url])
                }
            }
        }
    }

    private func prepareExport() {
        let csv = state.repository.exportCsv()
        let tempUrl = FileManager.default.temporaryDirectory.appendingPathComponent("IronLog_Workouts_Export.csv")
        try? csv.write(to: tempUrl, atomically: true, encoding: .utf8)
        self.exportUrl = tempUrl
        self.showingExportSheet = true
    }
}

private struct ActivityShareView: UIViewControllerRepresentable {
    let activityItems: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: activityItems, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
