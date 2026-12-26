import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Keyboard

public enum Keyboard {
    public static func close() {
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
    }
}

public extension View {
    /// Lets a list scroll far enough for its last row to come out from under the tab bar.
    func aboveTabBar() -> some View {
        safeAreaInset(edge: .bottom, spacing: 0) { Color.clear.frame(height: 90).allowsHitTesting(false) }
    }

    /// A way to close the number keyboard, which has no return key. Use it once per screen, inside its navigation stack.
    func keyboardDone() -> some View {
        self
            .scrollDismissesKeyboard(.interactively)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") { Keyboard.close() }.fontWeight(.semibold)
                }
            }
    }
}

// MARK: - Number field

/// A field for a number. The text belongs to the field while it is being edited, so "82." and "82,5" can be typed,
/// and a value that changes from outside shows up as soon as the field is not in use.
public struct NumberField: View {
    @Environment(\.ironLogPalette) private var palette
    private let placeholder: String
    private let label: String
    private let decimal: Bool
    private let value: Double?
    private let onChange: (Double?) -> Void

    @State private var text: String
    @FocusState private var focused: Bool

    /// - Parameter value: nil shows the placeholder. `onChange` gets nil when the field is empty.
    public init(_ placeholder: String, label: String, value: Double?, decimal: Bool = true, onChange: @escaping (Double?) -> Void) {
        self.placeholder = placeholder
        self.label = label
        self.value = value
        self.decimal = decimal
        self.onChange = onChange
        _text = State(initialValue: Self.format(value))
    }

    private static func format(_ value: Double?) -> String {
        value.map { WeightFormatter.format($0) } ?? ""
    }

    public var body: some View {
        TextField(placeholder, text: $text)
            .keyboardType(decimal ? .decimalPad : .numberPad)
            .multilineTextAlignment(.center)
            .font(.subheadline.weight(.semibold).monospacedDigit())
            .foregroundColor(palette.onSurface)
            .frame(height: 36)
            .padding(.horizontal, 6)
            .background(palette.surfaceContainerHighest)
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .focused($focused)
            .accessibilityLabel(label)
            .onChange(of: text) { new in
                if focused { onChange(Limits.number(new).map { max(0, $0) }) }
            }
            .onChange(of: focused) { now in
                guard now else {
                    text = Self.format(value)
                    return
                }
                // What is typed takes the place of the old number, wherever the finger landed.
                DispatchQueue.main.async {
                    UIApplication.shared.sendAction(#selector(UIResponder.selectAll(_:)), to: nil, from: nil, for: nil)
                }
            }
            .onChange(of: value) { new in
                if !focused { text = Self.format(new) }
            }
    }
}

// MARK: - Bindings that survive a deletion

public extension Binding {
    /// The element with this id, for a row that may still be drawn once after its element was deleted.
    /// A binding by index crashes then.
    func element<Element: Identifiable>(_ element: Element) -> Binding<Element> where Value == [Element] {
        Binding<Element>(
            get: { wrappedValue.first { $0.id == element.id } ?? element },
            set: { new in
                if let i = wrappedValue.firstIndex(where: { $0.id == element.id }) { wrappedValue[i] = new }
            }
        )
    }
}

// MARK: - Running time

/// Redraws its content every second, and only its content, while it is on the screen.
public struct EverySecond<Content: View>: View {
    private let phase: Date
    private let content: (Date) -> Content

    /// - Parameter date: the moment that is counted from or to. The redraw comes just after a second has passed.
    public init(countingFrom date: Date, @ViewBuilder content: @escaping (Date) -> Content) {
        phase = date.addingTimeInterval(-7 * 86_400 + 0.02)
        self.content = content
    }

    public init(countingFrom millis: Int64, @ViewBuilder content: @escaping (Date) -> Content) {
        self.init(countingFrom: Date(timeIntervalSince1970: Double(millis) / 1000), content: content)
    }

    public var body: some View {
        TimelineView(.periodic(from: phase, by: 1)) { content($0.date) }
    }
}

public extension Workout {
    /// "12:34" since the start.
    func runningTime(at date: Date) -> String {
        WeightFormatter.formatDuration(max(0, Int64(date.timeIntervalSince1970 * 1000) - startedAt) / 1000)
    }
}

// MARK: - Stepper pill

/// A small "- 3 +" with a caption above it.
struct StepperPill: View {
    @Environment(\.ironLogPalette) private var palette
    let label: String
    @Binding var value: Int
    let range: ClosedRange<Int>

    var body: some View {
        VStack(spacing: 3) {
            Text(label)
                .font(.caption2)
                .foregroundColor(palette.onSurfaceVariant)
            HStack(spacing: 0) {
                button("minus", "Fewer") { value = max(range.lowerBound, value - 1) }
                    .disabled(value <= range.lowerBound)
                Text("\(value)")
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundColor(palette.onSurface)
                    .frame(minWidth: 24)
                button("plus", "More") { value = min(range.upperBound, value + 1) }
                    .disabled(value >= range.upperBound)
            }
            .background(palette.surfaceContainerHighest)
            .clipShape(RoundedRectangle(cornerRadius: 8))
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .contain)
    }

    private func button(_ icon: String, _ word: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.caption.weight(.bold))
                .foregroundColor(palette.primary)
                .frame(width: 32, height: 34)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(word), \(label)")
    }
}

// MARK: - A field to paste text into

/// A sheet for pasted JSON. What went wrong is shown in the sheet itself, so nothing that was pasted is lost.
struct PasteSheet: View {
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    let title: String
    let hint: String
    /// Does the import. An error keeps the sheet open.
    let onImport: (String) throws -> Void

    @State private var text = ""
    @State private var problem: String?

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 12) {
                Text(hint)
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
                if let problem {
                    Label(problem, systemImage: "exclamationmark.triangle.fill")
                        .font(.caption.weight(.medium))
                        .foregroundColor(palette.error)
                }
            }
            .padding(16)
            .background(palette.background.ignoresSafeArea())
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Import") {
                        do {
                            try onImport(text)
                            dismiss()
                        } catch {
                            problem = error.localizedDescription
                        }
                    }
                    .disabled(text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
    }
}
