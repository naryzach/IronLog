import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - PathGeometry & SVG-Subset Path Builder (Exact Port of Android PathGeometry + BodyShapes)

private struct BodyPathBuilder {
    struct TP {
        let x: CGFloat
        let y: CGFloat
        let w: CGFloat
    }

    static func tube(_ points: [TP]) -> Path {
        guard points.count >= 2 else { return Path() }
        func unit(_ dx: CGFloat, _ dy: CGFloat) -> (CGFloat, CGFloat) {
            let len = max(0.0001, sqrt(dx * dx + dy * dy))
            return (dx / len, dy / len)
        }
        let first = points[0], second = points[1]
        let last = points[points.count - 1], prev = points[points.count - 2]
        let (sx, sy) = unit(first.x - second.x, first.y - second.y)
        let (ex, ey) = unit(last.x - prev.x, last.y - prev.y)

        var all: [TP] = []
        all.append(TP(x: first.x + sx * first.w * 0.85, y: first.y + sy * first.w * 0.85, w: first.w * 0.5))
        all.append(contentsOf: points)
        all.append(TP(x: last.x + ex * last.w * 0.85, y: last.y + ey * last.w * 0.85, w: last.w * 0.5))

        var left: [CGPoint] = []
        var right: [CGPoint] = []
        for i in all.indices {
            let a = all[max(0, i - 1)]
            let b = all[min(all.count - 1, i + 1)]
            let (tx, ty) = unit(b.x - a.x, b.y - a.y)
            let nx = -ty, ny = tx
            let p = all[i]
            left.append(CGPoint(x: p.x + nx * p.w, y: p.y + ny * p.w))
            right.append(CGPoint(x: p.x - nx * p.w, y: p.y - ny * p.w))
        }

        var path = Path()
        path.move(to: left[0])
        addCatmull(&path, left)
        path.addLine(to: right[right.count - 1])
        addCatmull(&path, right.reversed())
        path.closeSubpath()
        return path
    }

    private static func addCatmull(_ path: inout Path, _ q: [CGPoint]) {
        guard q.count >= 2 else { return }
        for i in 0..<(q.count - 1) {
            let p0 = q[max(0, i - 1)]
            let p1 = q[i]
            let p2 = q[i + 1]
            let p3 = q[min(q.count - 1, i + 2)]
            let c1 = CGPoint(x: p1.x + (p2.x - p0.x) / 6.0, y: p1.y + (p2.y - p0.y) / 6.0)
            let c2 = CGPoint(x: p2.x - (p3.x - p1.x) / 6.0, y: p2.y - (p3.y - p1.y) / 6.0)
            path.addCurve(to: p2, control1: c1, control2: c2)
        }
    }

    static func ellipse(_ cx: CGFloat, _ cy: CGFloat, _ rx: CGFloat, _ ry: CGFloat, deg: CGFloat = 0) -> Path {
        let k: CGFloat = 0.5522847
        let a = deg * .pi / 180.0
        let ca = cos(a), sa = sin(a)
        func r(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: cx + x * ca - y * sa, y: cy + x * sa + y * ca)
        }
        let p = [
            r(rx, 0), r(rx, ry * k), r(rx * k, ry), r(0, ry),
            r(-rx * k, ry), r(-rx, ry * k), r(-rx, 0),
            r(-rx, -ry * k), r(-rx * k, -ry), r(0, -ry),
            r(rx * k, -ry), r(rx, -ry * k),
        ]
        var path = Path()
        path.move(to: p[0])
        path.addCurve(to: p[3], control1: p[1], control2: p[2])
        path.addCurve(to: p[6], control1: p[4], control2: p[5])
        path.addCurve(to: p[9], control1: p[7], control2: p[8])
        path.addCurve(to: p[0], control1: p[10], control2: p[11])
        path.closeSubpath()
        return path
    }

    static func roundRect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat) -> Path {
        Path(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r)
    }

    /// Parses simple SVG path strings (`M`, `L`, `C`, `Q`, `Z`) used in Android `BodyShapes`.
    static func svg(_ d: String) -> Path {
        var path = Path()
        let tokens = d.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        var idx = 0
        func nextFloat() -> CGFloat {
            defer { idx += 1 }
            return CGFloat(Double(tokens[idx]) ?? 0)
        }
        while idx < tokens.count {
            let cmd = tokens[idx]
            idx += 1
            switch cmd {
            case "M":
                path.move(to: CGPoint(x: nextFloat(), y: nextFloat()))
            case "L":
                path.addLine(to: CGPoint(x: nextFloat(), y: nextFloat()))
            case "C":
                let c1 = CGPoint(x: nextFloat(), y: nextFloat())
                let c2 = CGPoint(x: nextFloat(), y: nextFloat())
                let to = CGPoint(x: nextFloat(), y: nextFloat())
                path.addCurve(to: to, control1: c1, control2: c2)
            case "Q":
                let c = CGPoint(x: nextFloat(), y: nextFloat())
                let to = CGPoint(x: nextFloat(), y: nextFloat())
                path.addQuadCurve(to: to, control: c)
            case "Z":
                path.closeSubpath()
            default:
                break
            }
        }
        return path
    }
}

private struct BodyPiece {
    let path: Path
    let mirror: Bool
}

private struct BodyMusclePiece {
    let muscle: Muscle
    let path: Path
    let mirror: Bool
}

private struct BodyModel {
    let silhouette: [BodyPiece]
    let muscles: [BodyMusclePiece]
    let strokes: [BodyPiece]
    let dots: [BodyPiece]

    static let width: CGFloat = 200
    static let height: CGFloat = 400

    private typealias TP = BodyPathBuilder.TP

    private static let sharedSilhouette: [BodyPiece] = {
        let B = BodyPathBuilder.self
        return [
            BodyPiece(path: B.ellipse(100, 27, 15.5, 18), mirror: false),
            BodyPiece(path: B.tube([TP(x: 100, y: 40, w: 7), TP(x: 100, y: 58, w: 9)]), mirror: false),
            BodyPiece(path: B.svg("M 92 52 C 80 55 66 58 57 66 C 54 74 56 90 60 104 C 64 122 72 136 72 150 C 70 164 66 178 67 194 L 133 194 C 134 178 130 164 128 150 C 128 136 136 122 140 104 C 144 90 146 74 143 66 C 134 58 120 55 108 52 Z"), mirror: false),
            BodyPiece(path: B.tube([TP(x: 52, y: 70, w: 10), TP(x: 46, y: 98, w: 9), TP(x: 40, y: 128, w: 7.5)]), mirror: true),
            BodyPiece(path: B.tube([TP(x: 40, y: 130, w: 7.5), TP(x: 35, y: 160, w: 6.5), TP(x: 30, y: 190, w: 4.5)]), mirror: true),
            BodyPiece(path: B.ellipse(29, 200, 5, 7, deg: 10), mirror: true),
            BodyPiece(path: B.tube([TP(x: 84, y: 192, w: 17.5), TP(x: 84, y: 232, w: 15.5), TP(x: 85, y: 272, w: 10.5)]), mirror: true),
            BodyPiece(path: B.tube([TP(x: 85, y: 274, w: 10.5), TP(x: 85, y: 310, w: 11.5), TP(x: 86, y: 350, w: 8), TP(x: 86, y: 378, w: 5.5)]), mirror: true),
            BodyPiece(path: B.ellipse(84, 391, 7.5, 6), mirror: true),
        ]
    }()

    private static let forearmPath: Path = {
        return BodyPathBuilder.tube([TP(x: 39, y: 134, w: 6), TP(x: 35, y: 160, w: 5.4), TP(x: 31, y: 184, w: 3.4)])
    }()

    static let front: BodyModel = {
        let B = BodyPathBuilder.self
        var absPath = Path()
        for y in [109, 123, 137, 151] as [CGFloat] {
            absPath.addPath(B.roundRect(91, y, 8, 12, 2.5))
            absPath.addPath(B.roundRect(101, y, 8, 12, 2.5))
        }
        return BodyModel(
            silhouette: sharedSilhouette,
            muscles: [
                BodyMusclePiece(muscle: .traps, path: B.svg("M 94 48 C 84 54 72 58 60 64 C 66 69 78 67 90 60 Z"), mirror: true),
                BodyMusclePiece(muscle: .sideDelts, path: B.ellipse(47.5, 78, 5.5, 11, deg: 8), mirror: true),
                BodyMusclePiece(muscle: .frontDelts, path: B.ellipse(57, 74, 7.5, 11, deg: 12), mirror: true),
                BodyMusclePiece(muscle: .chest, path: B.svg("M 98 67 C 88 64 74 66 64 73 C 60 84 63 97 73 104 C 83 108 94 106 98 101 Z"), mirror: true),
                BodyMusclePiece(muscle: .abs, path: absPath, mirror: false),
                BodyMusclePiece(muscle: .obliques, path: B.svg("M 89 108 C 81 108 73 111 69 119 C 69 134 72 150 76 166 C 81 168 86 166 89 161 C 87 146 87 126 89 108 Z"), mirror: true),
                BodyMusclePiece(muscle: .biceps, path: B.tube([TP(x: 51, y: 80, w: 6.2), TP(x: 47, y: 100, w: 6.8), TP(x: 43, y: 120, w: 5)]), mirror: true),
                BodyMusclePiece(muscle: .forearms, path: forearmPath, mirror: true),
                BodyMusclePiece(muscle: .quads, path: B.tube([TP(x: 80, y: 198, w: 12.5), TP(x: 82, y: 234, w: 12), TP(x: 85, y: 264, w: 7.5)]), mirror: true),
                BodyMusclePiece(muscle: .adductors, path: B.tube([TP(x: 94.5, y: 200, w: 5), TP(x: 92.5, y: 236, w: 4.5), TP(x: 89.5, y: 262, w: 3.2)]), mirror: true),
                BodyMusclePiece(muscle: .abductors, path: B.ellipse(70.5, 200, 3.8, 8), mirror: true),
                BodyMusclePiece(muscle: .calves, path: B.tube([TP(x: 84, y: 288, w: 6.5), TP(x: 85, y: 320, w: 7.8), TP(x: 86, y: 352, w: 5)]), mirror: true),
            ],
            strokes: [BodyPiece(path: B.svg("M 95 33 Q 100 37 105 33"), mirror: false)],
            dots: [
                BodyPiece(path: B.ellipse(94, 26, 1.7, 1.9), mirror: true),
                BodyPiece(path: B.ellipse(100, 158, 1.4, 1.4), mirror: false),
            ]
        )
    }()

    static let back: BodyModel = {
        let B = BodyPathBuilder.self
        return BodyModel(
            silhouette: sharedSilhouette,
            muscles: [
                BodyMusclePiece(muscle: .traps, path: B.svg("M 100 46 C 88 52 74 58 62 64 C 72 74 88 84 100 102 C 112 84 128 74 138 64 C 126 58 112 52 100 46 Z"), mirror: false),
                BodyMusclePiece(muscle: .sideDelts, path: B.ellipse(47.5, 78, 5.5, 11, deg: 8), mirror: true),
                BodyMusclePiece(muscle: .rearDelts, path: B.ellipse(57, 74, 7.5, 11, deg: 12), mirror: true),
                BodyMusclePiece(muscle: .lats, path: B.svg("M 68 108 C 64 120 70 136 85 154 C 92 152 97 144 97 132 L 97 118 C 86 116 76 112 68 108 Z"), mirror: true),
                BodyMusclePiece(muscle: .upperBack, path: B.svg("M 98 104 C 90 96 78 88 69 90 C 67 97 70 104 77 109 C 85 113 92 114 98 114 Z"), mirror: true),
                BodyMusclePiece(muscle: .lowerBack, path: B.svg("M 98.5 124 C 93 124 89 131 89 141 C 89 156 91 172 96 186 L 98.5 186 Z"), mirror: true),
                BodyMusclePiece(muscle: .glutes, path: B.svg("M 98.5 190 C 86 184 72 187 68 199 C 66 213 74 229 90 231 C 96 227 98.5 214 98.5 200 Z"), mirror: true),
                BodyMusclePiece(muscle: .abductors, path: B.ellipse(71, 184, 6, 7, deg: -15), mirror: true),
                BodyMusclePiece(muscle: .triceps, path: B.tube([TP(x: 51, y: 80, w: 6.8), TP(x: 47, y: 100, w: 7.2), TP(x: 43, y: 120, w: 5.4)]), mirror: true),
                BodyMusclePiece(muscle: .forearms, path: forearmPath, mirror: true),
                BodyMusclePiece(muscle: .hamstrings, path: B.tube([TP(x: 83, y: 236, w: 13.5), TP(x: 84, y: 262, w: 11.8), TP(x: 86, y: 282, w: 7.5)]), mirror: true),
                BodyMusclePiece(muscle: .calves, path: B.tube([TP(x: 84, y: 290, w: 8), TP(x: 85, y: 312, w: 9.8), TP(x: 86, y: 336, w: 6.5), TP(x: 86, y: 358, w: 3.8)]), mirror: true),
            ],
            strokes: [BodyPiece(path: B.svg("M 100 56 L 100 188"), mirror: false)],
            dots: []
        )
    }()
}

// MARK: - MuscleMap SwiftUI View

public struct MuscleMapView: View {
    @Environment(\.ironLogPalette) private var palette
    public let primary: Set<Muscle>
    public let secondary: Set<Muscle>
    public let heat: [Muscle: Double]?
    public let showLabels: Bool

    public init(
        primary: Set<Muscle> = [],
        secondary: Set<Muscle> = [],
        heat: [Muscle: Double]? = nil,
        showLabels: Bool = true
    ) {
        self.primary = primary
        self.secondary = secondary
        self.heat = heat
        self.showLabels = showLabels
    }

    public var body: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(spacing: 4) {
                bodyCanvas(BodyModel.front)
                if showLabels {
                    Text("Front")
                        .font(.caption2)
                        .foregroundColor(palette.onSurfaceVariant)
                }
            }
            VStack(spacing: 4) {
                bodyCanvas(BodyModel.back)
                if showLabels {
                    Text("Back")
                        .font(.caption2)
                        .foregroundColor(palette.onSurfaceVariant)
                }
            }
        }
    }

    private func fillColor(for muscle: Muscle) -> Color {
        if let heat = heat {
            return palette.muscleHeatColor(level: heat[muscle] ?? 0.0)
        }
        if primary.contains(muscle) { return palette.muscleHot }
        if secondary.contains(muscle) { return palette.muscleWarm }
        return palette.muscleIdle
    }

    private func bodyCanvas(_ model: BodyModel) -> some View {
        Canvas { ctx, size in
            let s = min(size.width / BodyModel.width, size.height / BodyModel.height)
            let xOff = (size.width - BodyModel.width * s) / 2
            let yOff = (size.height - BodyModel.height * s) / 2

            let baseTransform = CGAffineTransform(translationX: xOff, y: yOff).scaledBy(x: s, y: s)
            let mirrorTransform = CGAffineTransform(translationX: xOff + BodyModel.width * s, y: yOff).scaledBy(x: -s, y: s)

            func drawBoth(_ path: Path, mirror: Bool, _ body: (Path) -> Void) {
                body(path.applying(baseTransform))
                if mirror { body(path.applying(mirrorTransform)) }
            }

            // Pass 1: outer outline
            let outerStroke = StrokeStyle(lineWidth: 3.2 * s, lineCap: .round, lineJoin: .round)
            for p in model.silhouette {
                drawBoth(p.path, mirror: p.mirror) { ctx.stroke($0, with: .color(palette.bodyOutline), style: outerStroke) }
            }
            // Pass 2: interior fill
            for p in model.silhouette {
                drawBoth(p.path, mirror: p.mirror) { ctx.fill($0, with: .color(palette.body)) }
            }
            // Pass 3: muscle regions
            let seamStroke = StrokeStyle(lineWidth: 0.8 * s, lineCap: .round, lineJoin: .round)
            for m in model.muscles {
                let fill = fillColor(for: m.muscle)
                drawBoth(m.path, mirror: m.mirror) {
                    ctx.fill($0, with: .color(fill))
                    ctx.stroke($0, with: .color(palette.bodyOutline.opacity(0.35)), style: seamStroke)
                }
            }
            // Pass 4: decorative strokes & dots
            let decoStroke = StrokeStyle(lineWidth: 1.4 * s, lineCap: .round)
            for p in model.strokes {
                drawBoth(p.path, mirror: p.mirror) { ctx.stroke($0, with: .color(palette.bodyOutline), style: decoStroke) }
            }
            for p in model.dots {
                drawBoth(p.path, mirror: p.mirror) { ctx.fill($0, with: .color(palette.bodyOutline)) }
            }
        }
        .aspectRatio(BodyModel.width / BodyModel.height, contentMode: .fit)
    }
}
