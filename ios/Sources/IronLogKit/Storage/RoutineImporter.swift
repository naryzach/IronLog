import Foundation

public enum RoutineImportError: LocalizedError, Equatable {
    case emptyInput
    case invalidJson(String)
    case unexpectedShape(String)

    public var errorDescription: String? {
        switch self {
        case .emptyInput: return "Nothing to import."
        case .invalidJson(let msg): return "Not valid JSON: \(msg)"
        case .unexpectedShape(let msg): return msg
        }
    }
}

public enum RoutineImporter {
    public struct ParsedSet: Equatable, Sendable {
        public let type: SetType
        public let weightKg: Double
        public let reps: Int
        public let oneRmPercent: Double?
        public let referenceOneRmKg: Double?
        public let percentBase: PercentBase
        public var isTrainingWeight: Bool = false
    }

    public struct ParsedExercise: Equatable, Sendable {
        public let exerciseId: String?
        public let exerciseName: String
        public let targetSets: Int
        public let repsMin: Int
        public let repsMax: Int
        public let restSeconds: Int?
        public let notes: String
        public let plannedSets: [ParsedSet]
        public let supersetLabel: String?
    }

    public struct ParsedRoutine: Equatable, Sendable {
        public let id: String?
        public let name: String
        public let notes: String
        public let exercises: [ParsedExercise]
    }

    public static let claudePrompt: String = """
Convert the workout routine(s) in these screenshot(s) into IronLog routine JSON.
Return ONLY raw JSON matching this schema (use `"unit": "lb"` or `"kg"` to match the screenshots):

{
  "unit": "lb",
  "routines": [
    {
      "name": "Push Day",
      "notes": "",
      "exercises": [
        {
          "name": "Bench Press (Barbell)",
          "restSeconds": 150,
          "notes": "",
          "sets": [
            { "type": "WARMUP", "weight": 95, "reps": 8 },
            { "type": "NORMAL", "weight": 185, "reps": 5 },
            { "type": "NORMAL", "weight": 185, "reps": 5 },
            { "type": "NORMAL", "weight": 185, "reps": 5 }
          ]
        },
        {
          "name": "Lateral Raise (Dumbbell)",
          "sets": 3,
          "repsMin": 12,
          "repsMax": 15,
          "restSeconds": 60
        }
      ]
    }
  ]
}

Rules:
- Set types may be WARMUP, NORMAL, DROP, or FAILURE.
- If exact weights/reps per set are shown in the screenshot, include the `"sets"` array; otherwise use `"sets"` as a count with `"repsMin"` / `"repsMax"`.
- If a weight is bodyweight or blank, use `0`.
- Exercises done as a superset get the same `"supersetId"` (any text, like "A"), and sit next to each other in the list.
"""

    public static func stripMarkdownFences(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("```") else { return trimmed }
        let lines = trimmed.components(separatedBy: .newlines)
        guard lines.count >= 2, lines[0].hasPrefix("```") else { return trimmed }
        let endIdx = lines.lastIndex { $0.trimmingCharacters(in: .whitespacesAndNewlines) == "```" } ?? lines.count
        let body = endIdx > 0 ? Array(lines[1..<endIdx]) : Array(lines.dropFirst())
        return body.joined(separator: "\n").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    public static func parse(_ rawText: String, assumedUnit: WeightUnit = .lb) throws -> [ParsedRoutine] {
        let cleaned = stripMarkdownFences(rawText).trimmingCharacters(in: .whitespacesAndNewlines)
        if cleaned.isEmpty { throw RoutineImportError.emptyInput }
        guard let data = cleaned.data(using: .utf8) else {
            throw RoutineImportError.invalidJson("Unable to encode UTF-8.")
        }
        let root: Any
        do {
            root = try JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed])
        } catch {
            throw RoutineImportError.invalidJson(error.localizedDescription)
        }

        if let arr = root as? [Any] {
            return arr.compactMap { ($0 as? [String: Any]).flatMap { parseRoutineObject($0, defaultUnit: assumedUnit) } }
        } else if let obj = root as? [String: Any] {
            let fileUnit = parseUnit(str(obj, "unit")) ?? assumedUnit
            if let routinesArr = obj["routines"] as? [Any] {
                return routinesArr.compactMap { ($0 as? [String: Any]).flatMap { parseRoutineObject($0, defaultUnit: fileUnit) } }
            } else if obj["exercises"] is [Any] || obj["items"] is [Any] {
                return [parseRoutineObject(obj, defaultUnit: fileUnit)].compactMap { $0 }
            } else {
                throw RoutineImportError.unexpectedShape("Expected a JSON routine object, a list of routines, or {\"routines\": [...]}.")
            }
        } else {
            throw RoutineImportError.unexpectedShape("Expected a JSON object or array.")
        }
    }

    /// Converts parsed routines into `Routine` models + any newly created custom exercises, matching against `existingExercises`.
    public static func materialize(
        parsed: [ParsedRoutine],
        existingExercises: [Exercise],
        existingRoutines: [Routine]
    ) -> (routines: [Routine], newExercises: [Exercise]) {
        var known = existingExercises
        var newExercises: [Exercise] = []
        var createdByLower: [String: String] = [:]
        var outRoutines: [Routine] = []
        let now = Int64(Date().timeIntervalSince1970 * 1000)

        for r in parsed {
            let trimmedName = r.name.trimmingCharacters(in: .whitespacesAndNewlines)
            let matched = existingRoutines.first {
                (r.id != nil && $0.id == r.id) || $0.name.trimmingCharacters(in: .whitespacesAndNewlines).caseInsensitiveCompare(trimmedName) == .orderedSame
            }
            let routineId = r.id?.isEmpty == false ? r.id! : (matched?.id ?? deterministicId("routine:\(trimmedName.lowercased())"))

            let rawSupersetIds: [String?] = r.exercises.map { ex in
                ex.supersetLabel.map { deterministicId("routine:\(routineId):superset:\($0)") }
            }
            let normalizedSupersets = RoutineSupersets.normalize(rawSupersetIds)

            var items: [RoutineExercise] = []
            for (idx, ex) in r.exercises.enumerated() {
                let lower = ex.exerciseName.lowercased()
                let resolvedId: String
                if let explicitId = ex.exerciseId, known.contains(where: { $0.id == explicitId }) {
                    resolvedId = explicitId
                } else if let found = matchExercise(name: ex.exerciseName, in: known) {
                    resolvedId = found.id
                } else if let created = createdByLower[lower] {
                    resolvedId = created
                } else {
                    let newId = "custom_\(UUID().uuidString)"
                    let entity = Exercise(
                        id: newId,
                        name: ex.exerciseName.trimmingCharacters(in: .whitespacesAndNewlines),
                        equipment: inferEquipment(ex.exerciseName),
                        trackType: .weightReps,
                        isBuiltIn: false,
                        updatedAt: now
                    )
                    known.append(entity)
                    newExercises.append(entity)
                    createdByLower[lower] = newId
                    resolvedId = newId
                }

                let encodedPlan: String?
                if !ex.plannedSets.isEmpty {
                    encodedPlan = SetPlan.encode(ex.plannedSets.map {
                        PlannedSet(
                            type: $0.type,
                            weightKg: $0.oneRmPercent == nil ? ($0.weightKg > 0 ? $0.weightKg : nil) : nil,
                            reps: $0.reps > 0 ? $0.reps : nil,
                            oneRmPercent: ($0.oneRmPercent ?? 0) > 0 ? $0.oneRmPercent : nil,
                            referenceOneRmKg: ($0.referenceOneRmKg ?? 0) > 0 ? $0.referenceOneRmKg : nil,
                            percentBase: $0.percentBase,
                            isTrainingWeight: $0.isTrainingWeight
                        )
                    })
                } else {
                    encodedPlan = nil
                }

                items.append(RoutineExercise(
                    id: deterministicId("routine:\(routineId):\(idx):\(resolvedId)"),
                    exerciseId: resolvedId,
                    position: idx,
                    targetSetsCount: max(1, ex.targetSets),
                    repsMin: max(0, ex.repsMin),
                    repsMax: max(max(0, ex.repsMin), ex.repsMax),
                    restSeconds: ex.restSeconds,
                    notes: ex.notes,
                    setPlan: encodedPlan,
                    supersetId: normalizedSupersets[idx]
                ))
            }

            outRoutines.append(Routine(
                id: routineId,
                name: trimmedName,
                notes: r.notes.trimmingCharacters(in: .whitespacesAndNewlines),
                exercises: items,
                createdAt: matched?.createdAt ?? now,
                updatedAt: now
            ))
        }

        return (outRoutines, newExercises)
    }

    public static func exportJSON(routines: [Routine], exercises: [Exercise], unit: WeightUnit) -> String {
        let exById = Dictionary(exercises.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let routineDicts: [[String: Any]] = routines.map { r in
            let exDicts: [[String: Any]] = r.orderedExercises.map { item in
                var d: [String: Any] = [
                    "exerciseId": item.exerciseId,
                    "name": exById[item.exerciseId]?.name ?? item.exerciseId,
                    "targetSets": item.targetSetsCount,
                    "repsMin": item.repsMin,
                    "repsMax": item.repsMax,
                    "notes": item.notes,
                ]
                if let rest = item.restSeconds { d["restSeconds"] = rest }
                if let plan = item.setPlan { d["setPlan"] = plan }
                if let ss = item.supersetId { d["supersetId"] = ss }
                return d
            }
            return [
                "id": r.id,
                "name": r.name,
                "notes": r.notes,
                "exercises": exDicts,
            ]
        }
        let wrapper: [String: Any] = ["unit": unit.rawValue, "routines": routineDicts]
        guard let data = try? JSONSerialization.data(withJSONObject: wrapper, options: [.prettyPrinted, .sortedKeys]),
              let str = String(data: data, encoding: .utf8) else { return "{}" }
        return str
    }

    // MARK: - Helpers

    private static func parseRoutineObject(_ obj: [String: Any], defaultUnit: WeightUnit) -> ParsedRoutine? {
        guard let name = str(obj, "name") ?? str(obj, "title") ?? str(obj, "routineName"),
              !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        let unit = parseUnit(str(obj, "unit")) ?? defaultUnit
        let notes = str(obj, "notes") ?? str(obj, "note") ?? str(obj, "description") ?? ""
        let id = str(obj, "id")
        let rawExercises = (obj["exercises"] as? [Any]) ?? (obj["items"] as? [Any]) ?? []
        let exercises = rawExercises.compactMap { ($0 as? [String: Any]).flatMap { parseExercise($0, routineUnit: unit) } }
        return ParsedRoutine(id: id, name: name, notes: notes, exercises: exercises)
    }

    private static func parseExercise(_ obj: [String: Any], routineUnit: WeightUnit) -> ParsedExercise? {
        let exId = str(obj, "exerciseId")
        guard let exName = str(obj, "exerciseName") ?? str(obj, "name") ?? str(obj, "exercise") ?? exId else { return nil }
        let unit = parseUnit(str(obj, "unit")) ?? routineUnit
        let notes = str(obj, "notes") ?? str(obj, "note") ?? ""
        let rest = intVal(obj["restSeconds"]) ?? intVal(obj["rest"]) ?? intVal(obj["restSec"])

        let planFromString: [ParsedSet]
        if let rawPlan = str(obj, "setPlan"), let decoded = SetPlan.decode(rawPlan) {
            planFromString = decoded.map {
                ParsedSet(
                    type: $0.type,
                    weightKg: $0.weightKg ?? 0.0,
                    reps: $0.reps ?? 0,
                    oneRmPercent: $0.oneRmPercent,
                    referenceOneRmKg: $0.referenceOneRmKg,
                    percentBase: $0.percentBase,
                    isTrainingWeight: $0.isTrainingWeight
                )
            }
        } else {
            planFromString = []
        }

        let setsEl = obj["sets"]
        let parsedSets: [ParsedSet]
        if !planFromString.isEmpty {
            parsedSets = planFromString
        } else if let arr = setsEl as? [Any] {
            parsedSets = arr.compactMap { ($0 as? [String: Any]).map { parseSet($0, fallbackUnit: unit) } }
        } else {
            parsedSets = []
        }

        let explicitTargetSets = intVal(obj["targetSets"]) ?? intVal(setsEl) ?? intVal(obj["setsCount"])
        let workingCount = parsedSets.filter { $0.type != .warmup }.count
        let targetSets = max(1, explicitTargetSets ?? (workingCount > 0 ? workingCount : parsedSets.count))

        let (parsedMin, parsedMax) = parseRepRange(obj["reps"])
        let workingReps = parsedSets.filter { $0.type != .warmup && $0.reps > 0 }.map(\.reps)
        let repsMin = intVal(obj["repsMin"]) ?? parsedMin ?? workingReps.min() ?? 8
        let repsMax = max(repsMin, intVal(obj["repsMax"]) ?? parsedMax ?? workingReps.max() ?? repsMin)

        return ParsedExercise(
            exerciseId: exId,
            exerciseName: exName,
            targetSets: targetSets,
            repsMin: repsMin,
            repsMax: repsMax,
            restSeconds: rest,
            notes: notes,
            plannedSets: parsedSets,
            supersetLabel: supersetLabel(obj)
        )
    }

    private static func supersetLabel(_ obj: [String: Any]) -> String? {
        for key in ["supersetId", "superset", "supersetGroup"] {
            guard let val = obj[key] else { continue }
            if val is NSNull { continue }
            if let num = val as? NSNumber, CFGetTypeID(num) == CFBooleanGetTypeID() { continue }
            let text = "\(val)".trimmingCharacters(in: .whitespacesAndNewlines)
            if !text.isEmpty && text.lowercased() != "null" {
                return text
            }
        }
        return nil
    }

    private static func parseSet(_ obj: [String: Any], fallbackUnit: WeightUnit) -> ParsedSet {
        let type = parseSetType(str(obj, "type") ?? str(obj, "setType") ?? str(obj, "kind"))
        let unit = parseUnit(str(obj, "unit")) ?? fallbackUnit
        let pctTm = positiveDouble(obj["percentTM"]) ?? positiveDouble(obj["tmPercent"])
        let pctWork = positiveDouble(obj["percentTrainingWeight"]) ?? positiveDouble(obj["trainingWeightPercent"]) ?? positiveDouble(obj["workingWeightPercent"])
        let pctOneRm = positiveDouble(obj["oneRmPercent"]) ?? positiveDouble(obj["percent1RM"]) ?? positiveDouble(obj["percent"])
        let pct = pctTm ?? pctWork ?? pctOneRm
        let percentBase: PercentBase
        if pctTm != nil { percentBase = .trainingMax }
        else if pctWork != nil { percentBase = .workingWeight }
        else if let raw = str(obj, "percentBase") ?? str(obj, "base") { percentBase = PercentBase.fromCode(raw) }
        else { percentBase = .oneRm }

        let refOneRmKg: Double? = positiveDouble(obj["referenceOneRmKg"])
            ?? positiveDouble(obj["oneRmKg"])
            ?? (positiveDouble(obj["oneRm"]) ?? positiveDouble(obj["trainingMax"]) ?? positiveDouble(obj["trainingWeight"])).map { unit.toKg($0) }

        let weightKg: Double
        if let w = doubleVal(obj["weightKg"]) { weightKg = w }
        else if let w = doubleVal(obj["weightLb"]) { weightKg = WeightUnit.lb.toKg(w) }
        else if let w = doubleVal(obj["weight"]) { weightKg = unit.toKg(w) }
        else { weightKg = 0.0 }

        let reps = intVal(obj["reps"]) ?? parseRepRange(obj["reps"]).0 ?? 0
        return ParsedSet(type: type, weightKg: weightKg, reps: reps, oneRmPercent: pct, referenceOneRmKg: refOneRmKg, percentBase: percentBase)
    }

    private static func parseSetType(_ raw: String?) -> SetType {
        switch raw?.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "WARMUP", "WARM_UP", "WARM UP", "W": return .warmup
        case "DROP", "DROPSET", "DROP_SET", "DROP SET", "D": return .drop
        case "FAILURE", "FAIL", "AMRAP", "F", "TO_FAILURE": return .failure
        default: return .normal
        }
    }

    private static func parseRepRange(_ raw: Any?) -> (Int?, Int?) {
        if let n = intVal(raw) { return (n, n) }
        guard let text = raw as? String else { return (nil, nil) }
        let nums = text.components(separatedBy: CharacterSet.decimalDigits.inverted).compactMap { Int($0) }
        if nums.isEmpty { return (nil, nil) }
        if nums.count == 1 { return (nums[0], nums[0]) }
        return (nums[0], max(nums[0], nums[1]))
    }

    private static func parseUnit(_ raw: String?) -> WeightUnit? {
        switch raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "kg", "kgs", "kilogram", "kilograms": return .kg
        case "lb", "lbs", "pound", "pounds": return .lb
        default: return nil
        }
    }

    private static func inferEquipment(_ name: String) -> Equipment {
        let lower = name.lowercased()
        if lower.contains("barbell") || lower.contains("bb ") { return .barbell }
        if lower.contains("dumbbell") || lower.contains("db ") { return .dumbbell }
        if lower.contains("kettlebell") { return .kettlebell }
        if lower.contains("cable") { return .cable }
        if lower.contains("smith") { return .smith }
        if lower.contains("plate loaded") { return .plateLoaded }
        if lower.contains("machine") { return .machine }
        if lower.contains("band") { return .band }
        if lower.contains("bodyweight") { return .bodyweight }
        return .other
    }

    private static func matchExercise(name: String, in known: [Exercise]) -> Exercise? {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if let exact = known.first(where: { $0.name.lowercased() == clean }) { return exact }
        if let byDisplay = known.first(where: { $0.displayName.lowercased() == clean }) { return byDisplay }
        return known.first(where: { $0.name.lowercased().contains(clean) || clean.contains($0.displayName.lowercased()) })
    }

    private static func deterministicId(_ key: String) -> String {
        var h1: UInt64 = 14695981039346656037
        var h2: UInt64 = 1099511628211
        for b in key.utf8 {
            h1 ^= UInt64(b)
            h1 = h1 &* 1099511628211
            h2 = (h2 &* 31) ^ UInt64(b)
        }
        return String(format: "%016llx-%016llx", h1, h2)
    }

    private static func str(_ obj: [String: Any], _ key: String) -> String? {
        guard let v = obj[key], !(v is NSNull) else { return nil }
        if let s = v as? String { return s }
        if let n = v as? NSNumber { return n.stringValue }
        return nil
    }

    private static func intVal(_ raw: Any?) -> Int? {
        guard let raw = raw else { return nil }
        if let num = raw as? NSNumber, CFGetTypeID(num) != CFBooleanGetTypeID() { return num.intValue }
        if let s = raw as? String { return Int(s.trimmingCharacters(in: .whitespacesAndNewlines)) }
        return nil
    }

    private static func doubleVal(_ raw: Any?) -> Double? {
        guard let raw = raw else { return nil }
        if let num = raw as? NSNumber, CFGetTypeID(num) != CFBooleanGetTypeID() { return num.doubleValue }
        if let s = raw as? String { return Double(s.trimmingCharacters(in: .whitespacesAndNewlines)) }
        return nil
    }

    private static func positiveDouble(_ raw: Any?) -> Double? {
        guard let d = doubleVal(raw), d > 0 else { return nil }
        return d
    }
}
