import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct PlateCalculatorSheet: View {
    @Environment(\.dismiss) var dismiss
    @EnvironmentObject var state: AppState

    @State var targetWeight: Double
    @State private var barWeight: Double = 45.0

    public init(targetWeight: Double = 135.0) {
        _targetWeight = State(initialValue: targetWeight)
    }

    private var load: PlateLoad {
        PlateCalculator.compute(
            target: targetWeight,
            bar: barWeight,
            inventory: state.repository.plateInventory
        )
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 24) {
                    // Target Weight Header
                    VStack(spacing: 8) {
                        Text("TARGET WEIGHT")
                            .font(.caption)
                            .fontWeight(.bold)
                            .foregroundColor(.secondary)

                        HStack(spacing: 20) {
                            Button {
                                if targetWeight > barWeight + 5 {
                                    targetWeight -= 5
                                }
                            } label: {
                                Image(systemName: "minus.circle.fill")
                                    .font(.system(size: 36))
                            }

                            Text("\(WeightFormatter.format(targetWeight)) \(state.weightUnit.label)")
                                .font(.system(size: 40, weight: .bold, design: .rounded))

                            Button {
                                targetWeight += 5
                            } label: {
                                Image(systemName: "plus.circle.fill")
                                    .font(.system(size: 36))
                            }
                        }

                        if !load.exact {
                            Text("Closest buildable: \(WeightFormatter.format(load.total)) \(state.weightUnit.label)")
                                .font(.caption)
                                .foregroundColor(.orange)
                        } else {
                            Text("Exact buildable weight")
                                .font(.caption)
                                .foregroundColor(.green)
                        }
                    }
                    .padding()
                    .frame(maxWidth: .infinity)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(16)

                    // Barbell Visual Graphic
                    barbellGraphicView

                    // Plates Breakdown Per Side
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Plates Per Side (Inner to Outer)")
                            .font(.headline)

                        if load.perSide.isEmpty {
                            Text("Empty Bar (No plates required)")
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                                .padding(.vertical, 8)
                        } else {
                            ForEach(load.grouped, id: \.plate) { item in
                                HStack {
                                    Circle()
                                        .fill(plateColor(item.plate))
                                        .frame(width: 32, height: 32)
                                        .overlay(
                                            Text(WeightFormatter.format(item.plate))
                                                .font(.caption2)
                                                .fontWeight(.bold)
                                                .foregroundColor(.white)
                                        )

                                    Text("\(item.count) × \(WeightFormatter.format(item.plate)) \(state.weightUnit.label)")
                                        .font(.body)
                                        .fontWeight(.semibold)

                                    Spacer()

                                    Text("= \(WeightFormatter.format(item.plate * Double(item.count))) \(state.weightUnit.label)")
                                        .font(.subheadline)
                                        .foregroundColor(.secondary)
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                    .padding()
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(16)

                    // Bar Weight Selector
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Bar Weight")
                            .font(.subheadline)
                            .foregroundColor(.secondary)

                        let barOptions: [Double] = state.weightUnit == .lb ? [45.0, 35.0, 15.0] : [20.0, 15.0, 10.0]
                        Picker("Bar Weight", selection: $barWeight) {
                            ForEach(barOptions, id: \.self) { b in
                                Text("\(WeightFormatter.format(b)) \(state.weightUnit.label)").tag(b)
                            }
                        }
                        .pickerStyle(.segmented)
                    }
                }
                .padding()
            }
            .navigationTitle("Plate Calculator")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
            .onAppear {
                barWeight = state.repository.barbellWeight
            }
        }
    }

    private var barbellGraphicView: some View {
        HStack(spacing: 3) {
            // Left bar sleeve
            Rectangle()
                .fill(Color.gray.opacity(0.4))
                .frame(width: 20, height: 12)

            // Left plates reversed
            ForEach(Array(load.perSide.reversed().enumerated()), id: \.offset) { _, p in
                RoundedRectangle(cornerRadius: 3)
                    .fill(plateColor(p))
                    .frame(width: 14, height: plateHeight(p))
            }

            // Left Bar collar
            Rectangle()
                .fill(Color.gray)
                .frame(width: 10, height: 44)

            // Central barbell shaft
            Rectangle()
                .fill(Color.gray.opacity(0.6))
                .frame(height: 14)

            // Right Bar collar
            Rectangle()
                .fill(Color.gray)
                .frame(width: 10, height: 44)

            // Right plates
            ForEach(Array(load.perSide.enumerated()), id: \.offset) { _, p in
                RoundedRectangle(cornerRadius: 3)
                    .fill(plateColor(p))
                    .frame(width: 14, height: plateHeight(p))
            }

            // Right bar sleeve
            Rectangle()
                .fill(Color.gray.opacity(0.4))
                .frame(width: 20, height: 12)
        }
        .frame(height: 110)
        .padding(.horizontal)
    }

    private func plateHeight(_ plate: Double) -> CGFloat {
        if plate >= 45.0 || plate >= 20.0 { return 96 }
        if plate >= 35.0 || plate >= 15.0 { return 82 }
        if plate >= 25.0 || plate >= 10.0 { return 70 }
        if plate >= 10.0 || plate >= 5.0 { return 54 }
        if plate >= 5.0 || plate >= 2.5 { return 42 }
        return 32
    }

    private func plateColor(_ plate: Double) -> Color {
        if plate >= 45.0 || plate >= 25.0 { return .blue }
        if plate >= 35.0 || plate >= 20.0 { return .yellow }
        if plate >= 25.0 || plate >= 15.0 { return .green }
        if plate >= 10.0 || plate >= 10.0 { return .gray }
        if plate >= 5.0 || plate >= 5.0 { return .orange }
        return .purple
    }
}
