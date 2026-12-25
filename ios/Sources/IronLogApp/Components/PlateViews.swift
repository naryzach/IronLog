import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct BarbellDiagramView: View {
    @Environment(\.ironLogPalette) private var palette
    let load: PlateLoad
    let unit: WeightUnit
    let plateColors: [Double: UInt32]
    var isHandle: Bool = false
    var height: CGFloat = 140

    public init(
        load: PlateLoad,
        unit: WeightUnit,
        plateColors: [Double: UInt32] = [:],
        isHandle: Bool = false,
        height: CGFloat = 140
    ) {
        self.load = load
        self.unit = unit
        self.plateColors = plateColors
        self.isHandle = isHandle
        self.height = height
    }

    public var body: some View {
        Canvas { ctx, size in
            let cy = size.height / 2
            let maxPlateH = size.height * 0.90
            let plates = load.perSide
            let shaftHalf = isHandle ? size.width * 0.07 : size.width * 0.10
            let capW = size.width * 0.03
            let gap: CGFloat = 1.5
            let shoulderGap: CGFloat = 3.0

            let rawThickness = plates.map { 7.0 + 10.0 * PlateStyle.thicknessFraction(weight: $0, unit: unit) }
            let sleeveRoom = max(1, size.width / 2 - shaftHalf - capW - shoulderGap)
            let needed = rawThickness.reduce(0, +) + gap * CGFloat(plates.count)
            let k = (needed > sleeveRoom && needed > 0) ? sleeveRoom / needed : 1.0

            let steel = Color(argb: 0xFF9AA5B1)
            let steelDark = Color(argb: 0xFF6B7683)
            let barH = size.height * 0.07
            let sleeveH = size.height * 0.13

            // Sleeves & shaft
            ctx.fill(Path(roundedRect: CGRect(x: 0, y: cy - sleeveH / 2, width: size.width, height: sleeveH), cornerRadius: sleeveH / 2), with: .color(steelDark))
            ctx.fill(Path(CGRect(x: size.width / 2 - shaftHalf, y: cy - barH / 2, width: shaftHalf * 2, height: barH)), with: .color(steel))

            // Collars
            for side in [-1.0, 1.0] as [CGFloat] {
                let x = size.width / 2 + side * shaftHalf
                ctx.fill(Path(CGRect(x: x - 1.5, y: cy - sleeveH * 0.95, width: 3, height: sleeveH * 1.9)), with: .color(steelDark))
            }

            // Plates both sides
            for side in [-1.0, 1.0] as [CGFloat] {
                var x = size.width / 2 + side * (shaftHalf + shoulderGap)
                for (i, w) in plates.enumerated() {
                    let t = rawThickness[i] * k
                    let h = maxPlateH * PlateStyle.diameterFraction(weight: w, unit: unit)
                    let left = side < 0 ? x - t : x
                    let rect = CGRect(x: left, y: cy - h / 2, width: t, height: h)
                    let argb = PlateStyle.argb(weight: w, unit: unit, overrides: plateColors)
                    let path = Path(roundedRect: rect, cornerRadius: 3)
                    ctx.fill(path, with: .color(Color(argb: argb)))
                    ctx.stroke(path, with: .color(Color.black.opacity(0.35)), lineWidth: 1)

                    if t >= 12 && h > 30 {
                        let label = Text(WeightFormatter.format(w))
                            .font(.system(size: 10, weight: .bold).monospacedDigit())
                            .foregroundColor(PlateStyle.onColor(argb: argb))
                        var subCtx = ctx
                        subCtx.translateBy(x: left + t / 2, y: cy)
                        subCtx.rotate(by: .degrees(-90))
                        subCtx.draw(label, at: .zero, anchor: .center)
                    }
                    x += side * (t + gap)
                }
            }

            if plates.isEmpty {
                let emptyLabel = Text(isHandle ? "No plates" : "Empty bar")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
                ctx.draw(emptyLabel, at: CGPoint(x: size.width / 2, y: cy - sleeveH - 12), anchor: .center)
            }
        }
        .frame(height: height)
    }
}

public struct FixedDumbbellDiagramView: View {
    let weightText: String
    var height: CGFloat = 120

    public init(weightText: String, height: CGFloat = 120) {
        self.weightText = weightText
        self.height = height
    }

    public var body: some View {
        Canvas { ctx, size in
            let cy = size.height / 2
            let headW = size.width * 0.20
            let headH = size.height * 0.80
            let handleH = size.height * 0.12
            let steel = Color(argb: 0xFF6B7683)
            let head = Color(argb: 0xFF2B2F3A)

            ctx.fill(
                Path(roundedRect: CGRect(x: size.width * 0.18, y: cy - handleH / 2, width: size.width * 0.64, height: handleH), cornerRadius: handleH / 2),
                with: .color(steel)
            )

            for side in [0, 1] {
                let left = side == 0 ? size.width * 0.08 : size.width * 0.72
                let cut = headH * 0.22
                var path = Path()
                path.move(to: CGPoint(x: left + cut * 0.4, y: cy - headH / 2))
                path.addLine(to: CGPoint(x: left + headW - cut * 0.4, y: cy - headH / 2))
                path.addLine(to: CGPoint(x: left + headW, y: cy - headH / 2 + cut))
                path.addLine(to: CGPoint(x: left + headW, y: cy + headH / 2 - cut))
                path.addLine(to: CGPoint(x: left + headW - cut * 0.4, y: cy + headH / 2))
                path.addLine(to: CGPoint(x: left + cut * 0.4, y: cy + headH / 2))
                path.addLine(to: CGPoint(x: left, y: cy + headH / 2 - cut))
                path.addLine(to: CGPoint(x: left, y: cy - headH / 2 + cut))
                path.closeSubpath()
                ctx.fill(path, with: .color(head))

                let label = Text(weightText)
                    .font(.system(size: 15, weight: .bold).monospacedDigit())
                    .foregroundColor(.white)
                ctx.draw(label, at: CGPoint(x: left + headW / 2, y: cy), anchor: .center)
            }
        }
        .frame(height: height)
    }
}
