import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct ChartPoint: Identifiable, Equatable {
    public let id: Int
    public let label: String
    public let value: Double
    public let detail: String?
    public let date: Date?

    public init(id: Int, label: String, value: Double, detail: String? = nil, date: Date? = nil) {
        self.id = id
        self.label = label
        self.value = value
        self.detail = detail
        self.date = date
    }
}

private func compactChartNumber(_ v: Double) -> String {
    if v >= 100_000 { return WeightFormatter.format(v / 1000.0) + "k" }
    if v >= 10_000 { return WeightFormatter.format((v / 100.0).rounded() / 10.0) + "k" }
    return WeightFormatter.format(v)
}

// MARK: - 12-Week Bar Chart

public struct IronBarChart: View {
    @Environment(\.ironLogPalette) private var palette
    let points: [ChartPoint]
    var barColor: Color? = nil
    var valueSuffix: String = ""
    var labelEvery: Int = 3
    var height: CGFloat = 148

    public init(
        points: [ChartPoint],
        barColor: Color? = nil,
        valueSuffix: String = "",
        labelEvery: Int = 3,
        height: CGFloat = 148
    ) {
        self.points = points
        self.barColor = barColor
        self.valueSuffix = valueSuffix
        self.labelEvery = labelEvery
        self.height = height
    }

    public var body: some View {
        let color = barColor ?? palette.primary
        let maxVal = ChartSpacing.niceCeil(points.map(\.value).max() ?? 1.0)

        Canvas { ctx, size in
            let labelH: CGFloat = 18
            let topPad: CGFloat = 18
            let chartH = max(1, size.height - labelH - topPad)

            // Baseline & top gridline
            var base = Path()
            base.move(to: CGPoint(x: 0, y: topPad + chartH))
            base.addLine(to: CGPoint(x: size.width, y: topPad + chartH))
            ctx.stroke(base, with: .color(palette.outlineVariant), lineWidth: 1)

            var topLine = Path()
            topLine.move(to: CGPoint(x: 0, y: topPad))
            topLine.addLine(to: CGPoint(x: size.width, y: topPad))
            ctx.stroke(topLine, with: .color(palette.outlineVariant.opacity(0.5)), lineWidth: 1)

            // Top axis label
            let maxText = Text(compactChartNumber(maxVal) + valueSuffix)
                .font(.system(size: 10).monospacedDigit())
                .foregroundColor(palette.onSurfaceVariant)
            ctx.draw(maxText, at: CGPoint(x: 2, y: 2), anchor: .topLeading)

            let count = max(1, points.count)
            let slot = size.width / CGFloat(count)
            let barW = slot * 0.62
            // In the middle of its bar, but never cut off at the edge.
            func draw(_ text: Text, middle: CGFloat, y: CGFloat, anchor: UnitPoint) {
                let text = ctx.resolve(text)
                let half = text.measure(in: size).width / 2
                ctx.draw(text, at: CGPoint(x: min(max(middle, half), max(half, size.width - half)), y: y), anchor: anchor)
            }

            for (i, p) in points.enumerated() {
                let h = CGFloat(p.value / maxVal) * chartH
                let drawH = p.value > 0 ? max(2, h) : 0
                let x = CGFloat(i) * slot + (slot - barW) / 2
                let isLast = i == points.count - 1
                let rect = CGRect(x: x, y: topPad + chartH - drawH, width: barW, height: drawH)
                ctx.fill(Path(roundedRect: rect, cornerRadius: 3), with: .color(isLast ? color : color.opacity(0.45)))

                if p.value > 0 && (isLast || points.count <= 8) {
                    let valText = Text(compactChartNumber(p.value) + valueSuffix)
                        .font(.system(size: 10, weight: isLast ? .semibold : .regular).monospacedDigit())
                        .foregroundColor(palette.onSurfaceVariant)
                    draw(valText, middle: x + barW / 2, y: topPad + chartH - drawH - 2, anchor: .bottom)
                }
                // The last one always, so the one right before it may have to go.
                if isLast || (i % max(1, labelEvery) == 0 && CGFloat(points.count - 1 - i) * slot > 44) {
                    let lbl = Text(p.label)
                        .font(.system(size: 10))
                        .foregroundColor(palette.onSurfaceVariant)
                    draw(lbl, middle: CGFloat(i) * slot + slot / 2, y: topPad + chartH + 4, anchor: .top)
                }
            }
        }
        .frame(height: height)
    }
}

// MARK: - Proportionally Date-Spaced Scrubbing Line Chart

public struct IronLineChart: View {
    @Environment(\.ironLogPalette) private var palette
    let points: [ChartPoint]
    var unit: String = ""
    var lineColor: Color? = nil
    var height: CGFloat = 210

    @State private var selectedIndex: Int = 0

    public init(points: [ChartPoint], unit: String = "", lineColor: Color? = nil, height: CGFloat = 210) {
        self.points = points
        self.unit = unit
        self.lineColor = lineColor
        self.height = height
        self._selectedIndex = State(initialValue: max(0, points.count - 1))
    }

    public var body: some View {
        if points.isEmpty {
            Text("No data yet")
                .font(.subheadline)
                .foregroundColor(palette.onSurfaceVariant)
                .frame(maxWidth: .infinity)
                .frame(height: height)
        } else {
            let color = lineColor ?? palette.primary
            let fractions = ChartSpacing.xFractions(dates: points.map(\.date))
            let safeIdx = min(max(0, selectedIndex), points.count - 1)

            let minV = points.map(\.value).min() ?? 0
            let maxV = points.map(\.value).max() ?? 1
            let span = max(1.0, max(maxV - minV, maxV * 0.1))
            let step = ChartSpacing.niceCeil(span / 3.0)
            let lo = max(0.0, floor((minV - span * 0.15) / step) * step)
            let hi = max(lo + step, ceil((maxV + span * 0.15) / step) * step)
            let hasDetail = points.contains { !($0.detail ?? "").isEmpty }

            GeometryReader { geo in
                let left: CGFloat = 44
                let right: CGFloat = 10
                let top: CGFloat = hasDetail ? 46 : 30
                let bottom: CGFloat = 22
                let w = max(1, geo.size.width - left - right)
                let h = max(1, geo.size.height - top - bottom)

                let xPos: (Int) -> CGFloat = { i in
                    left + w * CGFloat(fractions.indices.contains(i) ? fractions[i] : 0.5)
                }
                let yPos: (Double) -> CGFloat = { v in
                    top + h * CGFloat(1.0 - (v - lo) / (hi - lo))
                }

                ZStack(alignment: .topLeading) {
                    Canvas { ctx, size in
                        // Y gridlines
                        let ticks = min(8, max(1, Int(((hi - lo) / step + 0.5).rounded(.down))))
                        for g in 0...ticks {
                            let v = lo + step * Double(g)
                            if v > hi + 1e-9 { break }
                            let y = yPos(v)
                            var line = Path()
                            line.move(to: CGPoint(x: left, y: y))
                            line.addLine(to: CGPoint(x: size.width - right, y: y))
                            ctx.stroke(line, with: .color(palette.outlineVariant.opacity(g == 0 ? 1.0 : 0.5)), lineWidth: 1)

                            let lbl = Text(compactChartNumber(v))
                                .font(.system(size: 10).monospacedDigit())
                                .foregroundColor(palette.onSurfaceVariant)
                            ctx.draw(lbl, at: CGPoint(x: left - 6, y: y), anchor: .trailing)
                        }

                        // First & last date labels
                        let firstLbl = Text(points.first!.label)
                            .font(.system(size: 10))
                            .foregroundColor(palette.onSurfaceVariant)
                        ctx.draw(firstLbl, at: CGPoint(x: left, y: size.height - 2), anchor: .bottomLeading)
                        if points.count > 1 {
                            let lastLbl = Text(points.last!.label)
                                .font(.system(size: 10))
                                .foregroundColor(palette.onSurfaceVariant)
                            ctx.draw(lastLbl, at: CGPoint(x: size.width - right, y: size.height - 2), anchor: .bottomTrailing)
                        }

                        // Line path
                        var path = Path()
                        for (i, p) in points.enumerated() {
                            let pt = CGPoint(x: xPos(i), y: yPos(p.value))
                            if i == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
                        }
                        ctx.stroke(
                            path,
                            with: .color(color),
                            style: StrokeStyle(lineWidth: points.count > 80 ? 2 : 2.5, lineCap: .round, lineJoin: .round)
                        )

                        // Dots
                        if points.count <= 50 {
                            let r: CGFloat = points.count > 25 ? 2.2 : 3.0
                            for (i, p) in points.enumerated() where i != safeIdx {
                                let pt = CGPoint(x: xPos(i), y: yPos(p.value))
                                ctx.fill(Path(ellipseIn: CGRect(x: pt.x - r, y: pt.y - r, width: r * 2, height: r * 2)), with: .color(color))
                            }
                        }

                        // Selected vertical rule + halo dot
                        let sx = xPos(safeIdx)
                        let sy = yPos(points[safeIdx].value)
                        var rule = Path()
                        rule.move(to: CGPoint(x: sx, y: top))
                        rule.addLine(to: CGPoint(x: sx, y: top + h))
                        ctx.stroke(rule, with: .color(color.opacity(0.35)), lineWidth: 1)

                        ctx.fill(Path(ellipseIn: CGRect(x: sx - 8, y: sy - 8, width: 16, height: 16)), with: .color(color.opacity(0.24)))
                        ctx.fill(Path(ellipseIn: CGRect(x: sx - 5, y: sy - 5, width: 10, height: 10)), with: .color(palette.surfaceContainerLow))
                        ctx.fill(Path(ellipseIn: CGRect(x: sx - 4, y: sy - 4, width: 8, height: 8)), with: .color(color))
                    }

                    // Floating tooltip pill
                    let sel = points[safeIdx]
                    let sx = xPos(safeIdx)
                    VStack(spacing: 1) {
                        Text("\(sel.label) · \(WeightFormatter.format(sel.value))\(unit)")
                            .font(.system(size: 11, weight: .semibold).monospacedDigit())
                            .foregroundColor(palette.inverseOnSurface)
                        if let detail = sel.detail, !detail.isEmpty {
                            Text(detail)
                                .font(.system(size: 10))
                                .foregroundColor(palette.inverseOnSurface.opacity(0.85))
                        }
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(palette.inverseSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .position(
                        x: min(max(85, sx), max(85, geo.size.width - 85)),
                        y: hasDetail ? 18 : 13
                    )
                }
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            let tapX = value.location.x
                            var best = 0
                            var bestDist = CGFloat.greatestFiniteMagnitude
                            for i in points.indices {
                                let d = abs(xPos(i) - tapX)
                                if d < bestDist {
                                    bestDist = d
                                    best = i
                                }
                            }
                            selectedIndex = best
                        }
                )
            }
            .frame(height: height)
            .onChange(of: points.count) { newCount in
                selectedIndex = max(0, newCount - 1)
            }
        }
    }
}
