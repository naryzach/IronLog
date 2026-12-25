import Foundation

public enum PresetProgram: String, Codable, CaseIterable, Sendable, Identifiable {
    case startingStrength = "starting_strength"
    case gzclp = "gzclp"
    case strongLifts5x5 = "stronglifts_5x5"
    case greyskullLP = "greyskull_lp"
    case texasMethod = "texas_method"
    case madcow5x5 = "madcow_5x5"
    case fiveThreeOneClassic = "531_classic"
    case fiveThreeOneBBB = "531_bbb"
    case fiveThreeOneBeginners = "531_beginners"
    case fiveThreeOneFSL5sPro = "531_5spro_fsl"
    case fiveThreeOne1000Awesome = "531_1000_awesome"
    case nsuns531LP = "nsuns_531_4day"
    case doubleProgressionUL = "double_prog_ul"

    public var id: String { rawValue }

    public var label: String {
        switch self {
        case .startingStrength: return "Starting Strength"
        case .gzclp: return "GZCLP"
        case .strongLifts5x5: return "StrongLifts 5x5"
        case .greyskullLP: return "Greyskull LP (Phrak's)"
        case .texasMethod: return "Texas Method"
        case .madcow5x5: return "Madcow 5x5"
        case .fiveThreeOneClassic: return "Classic (AMRAPs)"
        case .fiveThreeOneBBB: return "Boring But Big (BBB)"
        case .fiveThreeOneBeginners: return "For Beginners"
        case .fiveThreeOneFSL5sPro: return "5s PRO + FSL"
        case .fiveThreeOne1000Awesome: return "1000% Awesome"
        case .nsuns531LP: return "nSuns LP (4-Day)"
        case .doubleProgressionUL: return "Double Progression (Upper/Lower)"
        }
    }

    public var group: String {
        switch self {
        case .startingStrength, .gzclp, .strongLifts5x5, .greyskullLP:
            return "Linear progression"
        case .texasMethod, .madcow5x5:
            return "Weekly progression"
        case .fiveThreeOneClassic, .fiveThreeOneBBB, .fiveThreeOneBeginners, .fiveThreeOneFSL5sPro, .fiveThreeOne1000Awesome, .nsuns531LP:
            return "5/3/1"
        case .doubleProgressionUL:
            return "Hypertrophy progression"
        }
    }

    public var summary: String {
        switch self {
        case .startingStrength:
            return "3x/week A/B full-body barbell progression (+5/10 lb per session)"
        case .gzclp:
            return "4-day T1 (5x3+ → 6x2+ → 10x1+), T2 (3x10 → 3x8 → 3x6), T3 (3x15+) auto-staging"
        case .strongLifts5x5:
            return "3x/week A/B 5x5 linear progression (+5/10 lb per session, 10% deload on 3 stalls)"
        case .greyskullLP:
            return "3x/week 2x5, 1x5+ AMRAP (10% deload immediately if <5 reps on last set)"
        case .texasMethod:
            return "Mon 5x5 @ 90% Fri · Wed recovery · Fri 1x5 @ +5 lb over last Friday"
        case .madcow5x5:
            return "Mon ramped 5x5 · Wed light 4x5 · Fri 4x5 + heavy 1x3 PR + 1x8 backoff"
        case .fiveThreeOneClassic:
            return "4-day main sets (65/75/85 → 70/80/90 → 75/85/95% TM) with PR AMRAPs"
        case .fiveThreeOneBBB:
            return "Main sets + 5x10 supplemental @ 50% TM for hypertrophy"
        case .fiveThreeOneBeginners:
            return "3x/week two-lift days (Squat+Bench Mon/Fri, Deadlift+OHP Wed) + 5x5 FSL"
        case .fiveThreeOneFSL5sPro:
            return "5 reps across all main sets + 5x5 First Set Last (65/70/75% TM)"
        case .fiveThreeOne1000Awesome:
            return "3x/week full-body: 5s PRO main lift + opposing 5x5 @ 85% TM"
        case .nsuns531LP:
            return "9-set %TM pyramid (heavy 1+ AMRAP) + 8-set T2 opposing compound lift"
        case .doubleProgressionUL:
            return "4-day Upper/Lower: hit top reps across sets to earn weight increase"
        }
    }

    public var usesTrainingMax: Bool {
        group == "5/3/1"
    }

    public var usesFiveThreeOneCycle: Bool {
        switch self {
        case .fiveThreeOneClassic, .fiveThreeOneBBB, .fiveThreeOneBeginners, .fiveThreeOneFSL5sPro, .fiveThreeOne1000Awesome:
            return true
        default:
            return false
        }
    }

    public var fullLabel: String {
        group == "5/3/1" ? "5/3/1 · \(label)" : label
    }
}

public enum ExerciseScheme: String, Codable, CaseIterable, Sendable {
    case lp3x5 = "LP_3X5"
    case lp5x5 = "LP_5X5"
    case gslpAmrap = "GSLP_AMRAP"
    case gzclT1 = "GZCL_T1"
    case gzclT2 = "GZCL_T2"
    case gzclT3 = "GZCL_T3"
    case tmMonVolume = "TM_MON_VOLUME"
    case tmWedRecoverySquat = "TM_WED_RECOVERY_SQUAT"
    case tmWedRecoveryPress = "TM_WED_RECOVERY_PRESS"
    case tmFriIntensity = "TM_FRI_INTENSITY"
    case madcowMon = "MADCOW_MON"
    case madcowWed = "MADCOW_WED"
    case madcowFri = "MADCOW_FRI"
    case w531Amrap = "W531_AMRAP"
    case w5315sProFsl = "W531_5S_PRO_FSL"
    case w531AmrapFsl = "W531_AMRAP_FSL"
    case w531BBB = "W531_BBB"
    case w5315sPro = "W531_5S_PRO"
    case w531Oppose5x5 = "W531_OPPOSE_5X5"
    case nsunsT1 = "NSUNS_T1"
    case nsunsT2 = "NSUNS_T2"
    case doubleProgression = "DOUBLE_PROGRESSION"
    case assistance = "ASSISTANCE"

    public var label: String {
        switch self {
        case .lp3x5: return "Linear Progression (3×5)"
        case .lp5x5: return "Linear Progression (5×5)"
        case .gslpAmrap: return "Greyskull AMRAP"
        case .gzclT1: return "GZCL T1 (Heavy)"
        case .gzclT2: return "GZCL T2 (Volume)"
        case .gzclT3: return "GZCL T3 (Assistance)"
        case .tmMonVolume: return "Texas Method · Mon Volume"
        case .tmWedRecoverySquat: return "Texas Method · Wed Light Squat"
        case .tmWedRecoveryPress: return "Texas Method · Wed Alternating Press"
        case .tmFriIntensity: return "Texas Method · Fri PR 1×5"
        case .madcowMon: return "Madcow · Mon Ramped 5×5"
        case .madcowWed: return "Madcow · Wed Light"
        case .madcowFri: return "Madcow · Fri PR Triple"
        case .w531Amrap: return "5/3/1 Main (AMRAP)"
        case .w5315sProFsl: return "5/3/1 5s PRO + FSL"
        case .w531AmrapFsl: return "5/3/1 AMRAP + FSL"
        case .w531BBB: return "5/3/1 Boring But Big (5×10)"
        case .w5315sPro: return "5/3/1 5s PRO"
        case .w531Oppose5x5: return "5/3/1 Opposing 5×5 @ 85%"
        case .nsunsT1: return "nSuns T1 Pyramid"
        case .nsunsT2: return "nSuns T2 Compound"
        case .doubleProgression: return "Double Progression"
        case .assistance: return "Standard / Assistance"
        }
    }

    public var usesTrainingMax: Bool {
        switch self {
        case .w531Amrap, .w5315sProFsl, .w531AmrapFsl, .w531BBB, .w5315sPro, .w531Oppose5x5, .nsunsT1, .nsunsT2:
            return true
        default:
            return false
        }
    }

    public var usesFiveThreeOneCycle: Bool {
        switch self {
        case .w531Amrap, .w5315sProFsl, .w531AmrapFsl, .w531BBB, .w5315sPro, .w531Oppose5x5:
            return true
        default:
            return false
        }
    }
}

public enum StageAdvanceTrigger: String, Codable, CaseIterable, Sendable {
    case onFail = "ON_FAIL"
    case onStall = "ON_STALL"
    case eachSession = "EACH_SESSION"

    public var label: String {
        switch self {
        case .onFail: return "Switch on miss"
        case .onStall: return "Switch on stall"
        case .eachSession: return "Rotate every workout"
        }
    }
}

public struct ProgramStage: Codable, Equatable, Hashable, Identifiable, Sendable {
    public var id: String
    public var label: String
    public var targetSets: Int
    public var reps: Int
    public var repsMax: Int
    public var lastSetAmrap: Bool
    public var setPlan: String?
    public var advanceTrigger: StageAdvanceTrigger
    public var stallSessions: Int
    public var nextStageWeightPercent: Int?

    public init(
        id: String = UUID().uuidString,
        label: String = "",
        targetSets: Int = 5,
        reps: Int = 3,
        repsMax: Int? = nil,
        lastSetAmrap: Bool = false,
        setPlan: String? = nil,
        advanceTrigger: StageAdvanceTrigger = .onFail,
        stallSessions: Int = 3,
        nextStageWeightPercent: Int? = nil
    ) {
        self.id = id
        self.label = label
        self.targetSets = targetSets
        self.reps = reps
        self.repsMax = repsMax ?? reps
        self.lastSetAmrap = lastSetAmrap
        self.setPlan = setPlan
        self.advanceTrigger = advanceTrigger
        self.stallSessions = stallSessions
        self.nextStageWeightPercent = nextStageWeightPercent
    }

    enum CodingKeys: String, CodingKey {
        case id, label, targetSets, reps, repsMax, lastSetAmrap, setPlan, advanceTrigger, stallSessions, nextStageWeightPercent
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        label = try c.decodeIfPresent(String.self, forKey: .label) ?? ""
        targetSets = try c.decodeIfPresent(Int.self, forKey: .targetSets) ?? 5
        reps = try c.decodeIfPresent(Int.self, forKey: .reps) ?? 3
        repsMax = try c.decodeIfPresent(Int.self, forKey: .repsMax) ?? reps
        lastSetAmrap = try c.decodeIfPresent(Bool.self, forKey: .lastSetAmrap) ?? false
        setPlan = try c.decodeIfPresent(String.self, forKey: .setPlan)
        advanceTrigger = try c.decodeIfPresent(StageAdvanceTrigger.self, forKey: .advanceTrigger) ?? .onFail
        stallSessions = try c.decodeIfPresent(Int.self, forKey: .stallSessions) ?? 3
        nextStageWeightPercent = try c.decodeIfPresent(Int.self, forKey: .nextStageWeightPercent)
    }
}

public struct PresetExercise: Codable, Equatable, Hashable, Identifiable, Sendable {
    public var id: String
    public var exerciseId: String
    public var targetSets: Int
    public var repsMin: Int
    public var repsMax: Int
    public var restSeconds: Int
    public var scheme: ExerciseScheme
    public var notes: String
    public var setPlan: String?
    public var stages: [ProgramStage]
    public var finalStageResetPercent: Int?
    public var resetAboveLastStage0Pass: Bool
    public var incrementOnPass: Bool
    public var cycleWeightBumpKg: Double?
    public var useGlobalFiveThreeOneWeek: Bool
    public var scopeToRoutineDay: Bool
    public var autoAdjustTmFromAmrap: Bool

    public var usesTrainingMax: Bool {
        scheme.usesTrainingMax ||
            (SetPlan.decode(setPlan)?.contains { $0.oneRmPercent != nil && $0.percentBase == .trainingMax } ?? false) ||
            stages.contains { SetPlan.decode($0.setPlan)?.contains { $0.oneRmPercent != nil && $0.percentBase == .trainingMax } ?? false }
    }

    public var usesFiveThreeOneCycle: Bool {
        scheme.usesFiveThreeOneCycle || useGlobalFiveThreeOneWeek
    }

    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        targetSets: Int,
        repsMin: Int,
        repsMax: Int,
        restSeconds: Int,
        scheme: ExerciseScheme,
        notes: String = "",
        setPlan: String? = nil,
        stages: [ProgramStage] = [],
        finalStageResetPercent: Int? = nil,
        resetAboveLastStage0Pass: Bool = false,
        incrementOnPass: Bool = true,
        cycleWeightBumpKg: Double? = nil,
        useGlobalFiveThreeOneWeek: Bool = false,
        scopeToRoutineDay: Bool = true,
        autoAdjustTmFromAmrap: Bool = false
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.targetSets = targetSets
        self.repsMin = repsMin
        self.repsMax = repsMax
        self.restSeconds = restSeconds
        self.scheme = scheme
        self.notes = notes
        self.setPlan = setPlan
        self.stages = stages
        self.finalStageResetPercent = finalStageResetPercent
        self.resetAboveLastStage0Pass = resetAboveLastStage0Pass
        self.incrementOnPass = incrementOnPass
        self.cycleWeightBumpKg = cycleWeightBumpKg
        self.useGlobalFiveThreeOneWeek = useGlobalFiveThreeOneWeek
        self.scopeToRoutineDay = scopeToRoutineDay
        self.autoAdjustTmFromAmrap = autoAdjustTmFromAmrap
    }

    enum CodingKeys: String, CodingKey {
        case id, exerciseId, targetSets, repsMin, repsMax, restSeconds, scheme, notes, setPlan, stages
        case finalStageResetPercent, resetAboveLastStage0Pass, incrementOnPass, cycleWeightBumpKg
        case useGlobalFiveThreeOneWeek, scopeToRoutineDay, autoAdjustTmFromAmrap
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        exerciseId = try c.decode(String.self, forKey: .exerciseId)
        targetSets = try c.decodeIfPresent(Int.self, forKey: .targetSets) ?? 3
        repsMin = try c.decodeIfPresent(Int.self, forKey: .repsMin) ?? 5
        repsMax = try c.decodeIfPresent(Int.self, forKey: .repsMax) ?? repsMin
        restSeconds = try c.decodeIfPresent(Int.self, forKey: .restSeconds) ?? 120
        scheme = try c.decodeIfPresent(ExerciseScheme.self, forKey: .scheme) ?? .assistance
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        setPlan = try c.decodeIfPresent(String.self, forKey: .setPlan)
        stages = try c.decodeIfPresent([ProgramStage].self, forKey: .stages) ?? []
        finalStageResetPercent = try c.decodeIfPresent(Int.self, forKey: .finalStageResetPercent)
        resetAboveLastStage0Pass = try c.decodeIfPresent(Bool.self, forKey: .resetAboveLastStage0Pass) ?? false
        incrementOnPass = try c.decodeIfPresent(Bool.self, forKey: .incrementOnPass) ?? true
        cycleWeightBumpKg = try c.decodeIfPresent(Double.self, forKey: .cycleWeightBumpKg)
        useGlobalFiveThreeOneWeek = try c.decodeIfPresent(Bool.self, forKey: .useGlobalFiveThreeOneWeek) ?? false
        scopeToRoutineDay = try c.decodeIfPresent(Bool.self, forKey: .scopeToRoutineDay) ?? true
        autoAdjustTmFromAmrap = try c.decodeIfPresent(Bool.self, forKey: .autoAdjustTmFromAmrap) ?? false
    }
}

public struct PresetDay: Codable, Equatable, Hashable, Identifiable, Sendable {
    public var id: String
    public var name: String
    public var notes: String
    public var exercises: [PresetExercise]

    public init(id: String, name: String, notes: String = "", exercises: [PresetExercise] = []) {
        self.id = id
        self.name = name
        self.notes = notes
        self.exercises = exercises
    }
}

public struct ProgramInfo: Identifiable, Equatable, Sendable {
    public let id: String
    public let label: String
    public let group: String
    public let summary: String
    public let days: [PresetDay]
    public let usesTrainingMax: Bool
    public let usesFiveThreeOneCycle: Bool
    public let isBuiltIn: Bool
    public let isModified: Bool
    public let isRemoved: Bool

    public var fullLabel: String {
        group == "5/3/1" && !label.hasPrefix("5/3/1") ? "5/3/1 · \(label)" : label
    }

    public var builtInPreset: PresetProgram? {
        PresetProgram(rawValue: id)
    }
}

public enum Programs {
    public static let coreLifts: [(id: String, label: String)] = [
        ("barbell_back_squat", "Squat"),
        ("barbell_bench_press", "Bench Press"),
        ("conventional_deadlift", "Deadlift"),
        ("overhead_press", "Overhead Press"),
    ]

    public static let routinePrefix = "preset_"

    public static func encodeDays(_ days: [PresetDay]) -> String {
        let encoder = JSONEncoder()
        guard let data = try? encoder.encode(days), let str = String(data: data, encoding: .utf8) else { return "[]" }
        return str
    }

    public static func decodeDays(_ text: String) -> [PresetDay] {
        guard let data = text.data(using: .utf8),
              let days = try? JSONDecoder().decode([PresetDay].self, from: data) else { return [] }
        return days
    }

    public static func routineId(programId: String, dayId: String) -> String {
        "\(routinePrefix)\(programId)__\(dayId)"
    }

    public static func isPresetRoutine(_ routineId: String?) -> Bool {
        routineId?.hasPrefix(routinePrefix) == true
    }

    public static func toProgramInfo(_ preset: PresetProgram, override: ProgramEntity? = nil) -> ProgramInfo {
        if let ov = override {
            let decoded = decodeDays(ov.daysJson)
            let days = decoded.isEmpty ? daysFor(preset) : decoded
            let usesTm = preset.usesTrainingMax || days.contains { $0.exercises.contains(where: \.usesTrainingMax) }
            let uses531 = preset.usesFiveThreeOneCycle || days.contains { $0.exercises.contains(where: \.usesFiveThreeOneCycle) }
            return ProgramInfo(
                id: preset.id,
                label: ov.name.isEmpty ? preset.label : ov.name,
                group: ov.groupName.isEmpty ? preset.group : ov.groupName,
                summary: ov.summary.isEmpty ? preset.summary : ov.summary,
                days: days,
                usesTrainingMax: usesTm,
                usesFiveThreeOneCycle: uses531,
                isBuiltIn: true,
                isModified: !ov.isRemoved,
                isRemoved: ov.isRemoved
            )
        }
        return ProgramInfo(
            id: preset.id,
            label: preset.label,
            group: preset.group,
            summary: preset.summary,
            days: daysFor(preset),
            usesTrainingMax: preset.usesTrainingMax,
            usesFiveThreeOneCycle: preset.usesFiveThreeOneCycle,
            isBuiltIn: true,
            isModified: false,
            isRemoved: false
        )
    }

    public static func toProgramInfo(_ entity: ProgramEntity) -> ProgramInfo {
        if let builtIn = PresetProgram(rawValue: entity.id) {
            return toProgramInfo(builtIn, override: entity)
        }
        let days = decodeDays(entity.daysJson)
        return ProgramInfo(
            id: entity.id,
            label: entity.name,
            group: entity.groupName.isEmpty ? "Custom" : entity.groupName,
            summary: entity.summary,
            days: days,
            usesTrainingMax: days.contains { $0.exercises.contains(where: \.usesTrainingMax) },
            usesFiveThreeOneCycle: days.contains { $0.exercises.contains(where: \.usesFiveThreeOneCycle) },
            isBuiltIn: false,
            isModified: false,
            isRemoved: entity.isRemoved
        )
    }

    public static func catalog(overrides: [ProgramEntity] = [], includeRemoved: Bool = false) -> [ProgramInfo] {
        let byId = Dictionary(uniqueKeysWithValues: overrides.map { ($0.id, $0) })
        let builtInIds = Set(PresetProgram.allCases.map(\.id))
        let builtIns = PresetProgram.allCases.map { toProgramInfo($0, override: byId[$0.id]) }
            .filter { includeRemoved || !$0.isRemoved }
        let custom = overrides
            .filter { !$0.isBuiltIn && !builtInIds.contains($0.id) && (includeRemoved || !$0.isRemoved) }
            .sorted { $0.name.lowercased() < $1.name.lowercased() }
            .map { toProgramInfo($0) }
        return builtIns + custom
    }

    public static func findProgram(_ programId: String?, overrides: [ProgramEntity] = [], includeRemoved: Bool = false) -> ProgramInfo? {
        guard let id = programId else { return nil }
        return catalog(overrides: overrides, includeRemoved: includeRemoved).first { $0.id == id }
    }

    public static func lookup(routineId: String?, overrides: [ProgramEntity] = []) -> (program: ProgramInfo, day: PresetDay)? {
        guard let routineId = routineId, routineId.hasPrefix(routinePrefix) else { return nil }
        let rest = String(routineId.dropFirst(routinePrefix.count))
        guard let range = rest.range(of: "__") else { return nil }
        let progId = String(rest[..<range.lowerBound])
        let dayId = String(rest[range.upperBound...])
        guard let program = findProgram(progId, overrides: overrides, includeRemoved: true),
              let day = program.days.first(where: { $0.id == dayId }) else { return nil }
        return (program, day)
    }

    /// Generates `Routine` objects for an active program (matching the selected 5/3/1 week when applicable).
    public static func routinesFor(program: ProgramInfo, settings: AppSettings) -> [Routine] {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return program.days.map { day in
            let rId = routineId(programId: program.id, dayId: day.id)
            let items: [RoutineExercise] = day.exercises.enumerated().map { idx, ex in
                let activePlan = effectiveSetPlan(for: ex, settings: settings)
                return RoutineExercise(
                    id: "\(rId)_\(idx)",
                    exerciseId: ex.exerciseId,
                    position: idx,
                    targetSetsCount: ex.targetSets,
                    repsMin: ex.repsMin,
                    repsMax: ex.repsMax,
                    restSeconds: ex.restSeconds,
                    notes: ex.notes,
                    setPlan: activePlan,
                    supersetId: nil
                )
            }
            return Routine(id: rId, name: day.name, notes: day.notes, exercises: items, createdAt: now, updatedAt: now)
        }
    }

    public static func effectiveSetPlan(for ex: PresetExercise, settings: AppSettings) -> String? {
        if let plan = ex.setPlan { return plan }
        if !ex.stages.isEmpty {
            let idx: Int
            if ex.useGlobalFiveThreeOneWeek {
                idx = max(0, min(ex.stages.count - 1, settings.fiveThreeOneWeek - 1))
            } else if ex.scheme == .gzclT1 {
                idx = max(0, min(ex.stages.count - 1, settings.gzclStartT1Stage))
            } else if ex.scheme == .gzclT2 {
                idx = max(0, min(ex.stages.count - 1, settings.gzclStartT2Stage))
            } else {
                idx = 0
            }
            if let stagePlan = ex.stages[idx].setPlan { return stagePlan }
        }
        return nil
    }

    // MARK: - Built-in Program Definitions

    public static func daysFor(_ program: PresetProgram) -> [PresetDay] {
        switch program {
        case .startingStrength:
            return [
                PresetDay(
                    id: "a", name: "Starting Strength · Day A",
                    notes: "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift) when all working reps are completed.",
                    exercises: [
                        PresetExercise(exerciseId: "barbell_back_squat", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .lp3x5, notes: "3x5 linear progression", scopeToRoutineDay: false),
                        PresetExercise(exerciseId: "barbell_bench_press", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .lp3x5, notes: "3x5 linear progression", scopeToRoutineDay: false),
                        PresetExercise(exerciseId: "conventional_deadlift", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .lp3x5, notes: "1x5 heavy working set", scopeToRoutineDay: false),
                    ]
                ),
                PresetDay(
                    id: "b", name: "Starting Strength · Day B",
                    notes: "Alternate A and B 3x/week. Add 5 lb when all working reps are completed.",
                    exercises: [
                        PresetExercise(exerciseId: "barbell_back_squat", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .lp3x5, notes: "3x5 linear progression", scopeToRoutineDay: false),
                        PresetExercise(exerciseId: "overhead_press", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .lp3x5, notes: "3x5 linear progression", scopeToRoutineDay: false),
                        PresetExercise(exerciseId: "barbell_row", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .lp3x5, notes: "3x5 Pendlay / barbell row (or chin-ups)", scopeToRoutineDay: false),
                    ]
                ),
            ]

        case .gzclp:
            return [
                PresetDay(id: "a1", name: "GZCLP · Day A1", notes: "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6. T3: 3x15+.", exercises: [
                    gzclT1("barbell_back_squat", rest: 180),
                    gzclT2("barbell_bench_press", rest: 120),
                    PresetExercise(exerciseId: "lat_pulldown", targetSets: 3, repsMin: 15, repsMax: 15, restSeconds: 90, scheme: .gzclT3, notes: "T3 3x15+ (AMRAP last set)"),
                ]),
                PresetDay(id: "b1", name: "GZCLP · Day B1", notes: "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6. T3: 3x15+.", exercises: [
                    gzclT1("overhead_press", rest: 180),
                    gzclT2("conventional_deadlift", rest: 150),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 3, repsMin: 15, repsMax: 15, restSeconds: 90, scheme: .gzclT3, notes: "T3 3x15+ (AMRAP last set)"),
                ]),
                PresetDay(id: "a2", name: "GZCLP · Day A2", notes: "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6. T3: 3x15+.", exercises: [
                    gzclT1("barbell_bench_press", rest: 180),
                    gzclT2("barbell_back_squat", rest: 150),
                    PresetExercise(exerciseId: "lat_pulldown", targetSets: 3, repsMin: 15, repsMax: 15, restSeconds: 90, scheme: .gzclT3, notes: "T3 3x15+ (AMRAP last set)"),
                ]),
                PresetDay(id: "b2", name: "GZCLP · Day B2", notes: "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6. T3: 3x15+.", exercises: [
                    gzclT1("conventional_deadlift", rest: 210),
                    gzclT2("overhead_press", rest: 120),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 3, repsMin: 15, repsMax: 15, restSeconds: 90, scheme: .gzclT3, notes: "T3 3x15+ (AMRAP last set)"),
                ]),
            ]

        case .strongLifts5x5:
            return [
                PresetDay(id: "a", name: "StrongLifts 5x5 · Workout A", notes: "Alternate A and B 3x/week. Add 5 lb on 5x5; steps 5x5 → 3x5 → 3x3 (-10%) on stalls.", exercises: [
                    strongLifts("barbell_back_squat", rest: 180),
                    strongLifts("barbell_bench_press", rest: 180),
                    strongLifts("barbell_row", rest: 150, notes: "5x5 Pendlay / barbell row"),
                ]),
                PresetDay(id: "b", name: "StrongLifts 5x5 · Workout B", notes: "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift).", exercises: [
                    strongLifts("barbell_back_squat", rest: 180),
                    strongLifts("overhead_press", rest: 180),
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .lp5x5, notes: "1x5 heavy working set", scopeToRoutineDay: false),
                ]),
            ]

        case .greyskullLP:
            return [
                PresetDay(id: "a", name: "Greyskull LP · Day A", notes: "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP. Deload 10% if <5 reps.", exercises: [
                    PresetExercise(exerciseId: "overhead_press", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .gslpAmrap, notes: "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay: false),
                    PresetExercise(exerciseId: "chin_up", targetSets: 3, repsMin: 5, repsMax: 8, restSeconds: 120, scheme: .assistance, notes: "2x5, 1x5+ bodyweight / weighted"),
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .gslpAmrap, notes: "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay: false),
                ]),
                PresetDay(id: "b", name: "Greyskull LP · Day B", notes: "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP (1x5+ Deadlift).", exercises: [
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .gslpAmrap, notes: "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay: false),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .gslpAmrap, notes: "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay: false),
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .gslpAmrap, notes: "1x5+ AMRAP", scopeToRoutineDay: false),
                ]),
            ]

        case .texasMethod:
            return [
                PresetDay(id: "mon", name: "Texas Method · Mon (Volume)", notes: "Volume day: 5x5 @ 90% of Friday's working set.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .tmMonVolume, notes: "5x5 @ 90% of last Friday"),
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .tmMonVolume, notes: "5x5 @ 90% of last Friday"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 3, repsMin: 8, repsMax: 8, restSeconds: 120, scheme: .assistance, notes: "Upper back assistance"),
                ]),
                PresetDay(id: "wed", name: "Texas Method · Wed (Recovery)", notes: "Light day: Squat 2x5 @ 80% of Monday, OHP 3x5, Chins & Back Extensions.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 2, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .tmWedRecoverySquat, notes: "2x5 @ 80% of Monday"),
                    PresetExercise(exerciseId: "overhead_press", targetSets: 3, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .tmWedRecoveryPress, notes: "3x5 light/medium press"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .assistance, notes: "3 sets bodyweight / weighted"),
                    PresetExercise(exerciseId: "back_extension", targetSets: 3, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "3x10 posterior chain"),
                ]),
                PresetDay(id: "fri", name: "Texas Method · Fri (Intensity)", notes: "Intensity PR day: 1x5 @ +5 lb (+10 lb Deadlift) over last Friday.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .tmFriIntensity, notes: "1x5 @ last Friday + increment"),
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .tmFriIntensity, notes: "1x5 @ last Friday + increment"),
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 1, repsMin: 5, repsMax: 5, restSeconds: 240, scheme: .tmFriIntensity, notes: "1x5 @ last Friday + increment"),
                ]),
            ]

        case .madcow5x5:
            return [
                PresetDay(id: "mon", name: "Madcow 5x5 · Mon (Volume)", notes: "Ramped 5x5 (50 → 62.5 → 75 → 87.5 → 100%).", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .madcowMon, notes: "5 ramped sets to top 5"),
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: 180, scheme: .madcowMon, notes: "5 ramped sets to top 5"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .madcowMon, notes: "5 ramped sets to top 5"),
                ]),
                PresetDay(id: "wed", name: "Madcow 5x5 · Wed (Light)", notes: "Recovery day: 4x5 ramped Squat, OHP 4x5, Deadlift 4x5.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 4, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .madcowWed, notes: "4x5 light/recovery ramped"),
                    PresetExercise(exerciseId: "overhead_press", targetSets: 4, repsMin: 5, repsMax: 5, restSeconds: 150, scheme: .madcowWed, notes: "4x5 ramped press"),
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 4, repsMin: 5, repsMax: 5, restSeconds: 210, scheme: .madcowWed, notes: "4x5 ramped deadlift"),
                ]),
                PresetDay(id: "fri", name: "Madcow 5x5 · Fri (PR Triple)", notes: "4 ramped sets of 5 + heavy PR triple (102.5%) + 1x8 backoff @ 75%.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 6, repsMin: 3, repsMax: 8, restSeconds: 210, scheme: .madcowFri, notes: "4x5 + 1x3 PR + 1x8 backoff"),
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 6, repsMin: 3, repsMax: 8, restSeconds: 180, scheme: .madcowFri, notes: "4x5 + 1x3 PR + 1x8 backoff"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 6, repsMin: 3, repsMax: 8, restSeconds: 150, scheme: .madcowFri, notes: "4x5 + 1x3 PR + 1x8 backoff"),
                ]),
            ]

        case .fiveThreeOneClassic:
            return [
                PresetDay(id: "ohp", name: "5/3/1 Classic · OHP", notes: "4-week %TM wave + AMRAP final set + push/pull.", exercises: [
                    fiveThreeOne("overhead_press", sets: 3, rMin: 1, rMax: 5, rest: 180, scheme: .w531Amrap, notes: "5/3/1 AMRAP final set"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 5, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "50 reps total"),
                    PresetExercise(exerciseId: "chest_dip", targetSets: 5, repsMin: 10, repsMax: 15, restSeconds: 90, scheme: .assistance, notes: "50 reps total"),
                ]),
                PresetDay(id: "dl", name: "5/3/1 Classic · Deadlift", notes: "4-week %TM wave + AMRAP final set + core/pull.", exercises: [
                    fiveThreeOne("conventional_deadlift", sets: 3, rMin: 1, rMax: 5, rest: 210, scheme: .w531Amrap, notes: "5/3/1 AMRAP final set"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 5, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "50 reps total"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "Assistance pull"),
                ]),
                PresetDay(id: "bench", name: "5/3/1 Classic · Bench", notes: "4-week %TM wave + AMRAP final set + push/pull.", exercises: [
                    fiveThreeOne("barbell_bench_press", sets: 3, rMin: 1, rMax: 5, rest: 180, scheme: .w531Amrap, notes: "5/3/1 AMRAP final set"),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 5, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "5x10 per arm"),
                    PresetExercise(exerciseId: "triceps_pushdown", targetSets: 4, repsMin: 12, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "Arm assistance"),
                ]),
                PresetDay(id: "squat", name: "5/3/1 Classic · Squat", notes: "4-week %TM wave + AMRAP final set + leg/core.", exercises: [
                    fiveThreeOne("barbell_back_squat", sets: 3, rMin: 1, rMax: 5, rest: 210, scheme: .w531Amrap, notes: "5/3/1 AMRAP final set"),
                    PresetExercise(exerciseId: "lying_leg_curl", targetSets: 5, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "50 reps total"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "Core assistance"),
                ]),
            ]

        case .fiveThreeOneBBB:
            return [
                PresetDay(id: "ohp", name: "5/3/1 BBB · OHP", notes: "Main sets + 5x10 @ 50% TM + lats.", exercises: [
                    fiveThreeOne("overhead_press", sets: 8, rMin: 5, rMax: 10, rest: 120, scheme: .w531BBB, notes: "Main 5/3/1 + 5x10 @ 50% TM"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 5, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "Lat supersets"),
                ]),
                PresetDay(id: "dl", name: "5/3/1 BBB · Deadlift", notes: "Main sets + 5x10 @ 50% TM + abs.", exercises: [
                    fiveThreeOne("conventional_deadlift", sets: 8, rMin: 5, rMax: 10, rest: 150, scheme: .w531BBB, notes: "Main 5/3/1 + 5x10 @ 50% TM"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 5, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "5x10-15 abs"),
                ]),
                PresetDay(id: "bench", name: "5/3/1 BBB · Bench", notes: "Main sets + 5x10 @ 50% TM + rows.", exercises: [
                    fiveThreeOne("barbell_bench_press", sets: 8, rMin: 5, rMax: 10, rest: 120, scheme: .w531BBB, notes: "Main 5/3/1 + 5x10 @ 50% TM"),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 5, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "5x10 rows"),
                ]),
                PresetDay(id: "squat", name: "5/3/1 BBB · Squat", notes: "Main sets + 5x10 @ 50% TM + abs.", exercises: [
                    fiveThreeOne("barbell_back_squat", sets: 8, rMin: 5, rMax: 10, rest: 150, scheme: .w531BBB, notes: "Main 5/3/1 + 5x10 @ 50% TM"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 5, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "5x10-15 abs"),
                ]),
            ]

        case .fiveThreeOneBeginners:
            return [
                PresetDay(id: "d1", name: "5/3/1 Beginners · Day 1", notes: "Squat 5/3/1 + 5x5 FSL, Bench 5/3/1 + 5x5 FSL.", exercises: [
                    fiveThreeOne("barbell_back_squat", sets: 8, rMin: 5, rMax: 5, rest: 150, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    fiveThreeOne("barbell_bench_press", sets: 8, rMin: 5, rMax: 5, rest: 120, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "Assistance pull"),
                ]),
                PresetDay(id: "d2", name: "5/3/1 Beginners · Day 2", notes: "Deadlift 5/3/1 + 5x5 FSL, OHP 5/3/1 + 5x5 FSL.", exercises: [
                    fiveThreeOne("conventional_deadlift", sets: 8, rMin: 5, rMax: 5, rest: 150, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    fiveThreeOne("overhead_press", sets: 8, rMin: 5, rMax: 5, rest: 120, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "Core assistance"),
                ]),
                PresetDay(id: "d3", name: "5/3/1 Beginners · Day 3", notes: "Bench 5/3/1 + 5x5 FSL, Squat 5/3/1 + 5x5 FSL.", exercises: [
                    fiveThreeOne("barbell_bench_press", sets: 8, rMin: 5, rMax: 5, rest: 120, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    fiveThreeOne("barbell_back_squat", sets: 8, rMin: 5, rMax: 5, rest: 150, scheme: .w531AmrapFsl, notes: "5/3/1 + 5x5 FSL"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 75, scheme: .assistance, notes: "Assistance pull"),
                ]),
            ]

        case .fiveThreeOneFSL5sPro:
            return [
                PresetDay(id: "ohp", name: "5/3/1 5s PRO + FSL · OHP", notes: "5 reps on all 3 main sets + 5x5 FSL.", exercises: [
                    fiveThreeOne("overhead_press", sets: 8, rMin: 5, rMax: 5, rest: 120, scheme: .w5315sProFsl, notes: "5s PRO + 5x5 FSL"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                    PresetExercise(exerciseId: "chest_dip", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 90, scheme: .assistance, notes: "25-50 reps push"),
                ]),
                PresetDay(id: "dl", name: "5/3/1 5s PRO + FSL · Deadlift", notes: "5 reps on all 3 main sets + 5x5 FSL.", exercises: [
                    fiveThreeOne("conventional_deadlift", sets: 8, rMin: 5, rMax: 5, rest: 150, scheme: .w5315sProFsl, notes: "5s PRO + 5x5 FSL"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "25-50 reps core"),
                ]),
                PresetDay(id: "bench", name: "5/3/1 5s PRO + FSL · Bench", notes: "5 reps on all 3 main sets + 5x5 FSL.", exercises: [
                    fiveThreeOne("barbell_bench_press", sets: 8, rMin: 5, rMax: 5, rest: 120, scheme: .w5315sProFsl, notes: "5s PRO + 5x5 FSL"),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 4, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                    PresetExercise(exerciseId: "triceps_pushdown", targetSets: 4, repsMin: 12, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "25-50 reps push"),
                ]),
                PresetDay(id: "squat", name: "5/3/1 5s PRO + FSL · Squat", notes: "5 reps on all 3 main sets + 5x5 FSL.", exercises: [
                    fiveThreeOne("barbell_back_squat", sets: 8, rMin: 5, rMax: 5, rest: 150, scheme: .w5315sProFsl, notes: "5s PRO + 5x5 FSL"),
                    PresetExercise(exerciseId: "lat_pulldown", targetSets: 4, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "25-50 reps core"),
                ]),
            ]

        case .fiveThreeOne1000Awesome:
            return [
                PresetDay(id: "d1", name: "5/3/1 1000% Awesome · Day 1", notes: "Squat 5s PRO + Bench 5x5 @ 85% TM.", exercises: [
                    fiveThreeOne("barbell_back_squat", sets: 3, rMin: 5, rMax: 5, rest: 180, scheme: .w5315sPro, notes: "5s PRO main lift"),
                    fiveThreeOne("barbell_bench_press", sets: 5, rMin: 5, rMax: 5, rest: 120, scheme: .w531Oppose5x5, notes: "5x5 @ 85% TM"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                ]),
                PresetDay(id: "d2", name: "5/3/1 1000% Awesome · Day 2", notes: "Deadlift 5s PRO + OHP 5x5 @ 85% TM.", exercises: [
                    fiveThreeOne("conventional_deadlift", sets: 3, rMin: 5, rMax: 5, rest: 210, scheme: .w5315sPro, notes: "5s PRO main lift"),
                    fiveThreeOne("overhead_press", sets: 5, rMin: 5, rMax: 5, rest: 120, scheme: .w531Oppose5x5, notes: "5x5 @ 85% TM"),
                    PresetExercise(exerciseId: "barbell_curl", targetSets: 4, repsMin: 10, repsMax: 12, restSeconds: 75, scheme: .assistance, notes: "25-50 reps curl"),
                ]),
                PresetDay(id: "d3", name: "5/3/1 1000% Awesome · Day 3", notes: "Bench 5s PRO + Squat 5x5 @ 85% TM.", exercises: [
                    fiveThreeOne("barbell_bench_press", sets: 3, rMin: 5, rMax: 5, rest: 180, scheme: .w5315sPro, notes: "5s PRO main lift"),
                    fiveThreeOne("barbell_back_squat", sets: 5, rMin: 5, rMax: 5, rest: 150, scheme: .w531Oppose5x5, notes: "5x5 @ 85% TM"),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 4, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "25-50 reps pull"),
                ]),
            ]

        case .nsuns531LP:
            return [
                PresetDay(id: "d1", name: "nSuns 5/3/1 · Day 1 (Bench Vol + OHP)", notes: "High-volume Bench pyramid + 8-set OHP T2.", exercises: [
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 9, repsMin: 3, repsMax: 8, restSeconds: 150, scheme: .nsunsT1, notes: "9-set %TM pyramid", setPlan: nsunsT1Plan, autoAdjustTmFromAmrap: true),
                    PresetExercise(exerciseId: "overhead_press", targetSets: 8, repsMin: 3, repsMax: 8, restSeconds: 120, scheme: .nsunsT2, notes: "8-set T2 (50/60/70% TM)", setPlan: nsunsT2Plan),
                    PresetExercise(exerciseId: "dumbbell_row", targetSets: 4, repsMin: 10, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "Back assistance"),
                ]),
                PresetDay(id: "d2", name: "nSuns 5/3/1 · Day 2 (Squat + RDL)", notes: "Squat 9-set 1+ pyramid + 8-set RDL.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 9, repsMin: 1, repsMax: 5, restSeconds: 180, scheme: .nsunsT1, notes: "9-set %TM pyramid", setPlan: nsunsT1Plan, autoAdjustTmFromAmrap: true),
                    PresetExercise(exerciseId: "romanian_deadlift", targetSets: 8, repsMin: 3, repsMax: 8, restSeconds: 120, scheme: .nsunsT2, notes: "8-set T2 @ % TM", setPlan: nsunsT2Plan),
                    PresetExercise(exerciseId: "hanging_leg_raise", targetSets: 4, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .assistance, notes: "Abs"),
                ]),
                PresetDay(id: "d3", name: "nSuns 5/3/1 · Day 3 (OHP + Close Grip)", notes: "OHP 9-set 1+ pyramid + 8-set Close-Grip Bench.", exercises: [
                    PresetExercise(exerciseId: "overhead_press", targetSets: 9, repsMin: 1, repsMax: 5, restSeconds: 150, scheme: .nsunsT1, notes: "9-set %TM pyramid", setPlan: nsunsT1Plan, autoAdjustTmFromAmrap: true),
                    PresetExercise(exerciseId: "close_grip_bench_press", targetSets: 8, repsMin: 3, repsMax: 8, restSeconds: 120, scheme: .nsunsT2, notes: "8-set T2 @ % TM", setPlan: nsunsT2Plan),
                    PresetExercise(exerciseId: "chin_up", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "Pull assistance"),
                ]),
                PresetDay(id: "d4", name: "nSuns 5/3/1 · Day 4 (Deadlift + Front Squat)", notes: "Deadlift 9-set 1+ pyramid + 8-set Front Squat.", exercises: [
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 9, repsMin: 1, repsMax: 5, restSeconds: 180, scheme: .nsunsT1, notes: "9-set %TM pyramid", setPlan: nsunsT1Plan, autoAdjustTmFromAmrap: true),
                    PresetExercise(exerciseId: "front_squat", targetSets: 8, repsMin: 3, repsMax: 8, restSeconds: 120, scheme: .nsunsT2, notes: "8-set T2 @ % TM", setPlan: nsunsT2Plan),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 4, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .assistance, notes: "Back assistance"),
                ]),
            ]

        case .doubleProgressionUL:
            return [
                PresetDay(id: "upper_a", name: "Double Prog · Upper A", notes: "Hit top reps across all working sets to add weight next time.", exercises: [
                    PresetExercise(exerciseId: "barbell_bench_press", targetSets: 3, repsMin: 6, repsMax: 10, restSeconds: 150, scheme: .doubleProgression, notes: "3x6-10 double progression"),
                    PresetExercise(exerciseId: "barbell_row", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "overhead_press", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "lat_pulldown", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 90, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                    PresetExercise(exerciseId: "lateral_raise", targetSets: 3, repsMin: 12, repsMax: 15, restSeconds: 75, scheme: .doubleProgression, notes: "3x12-15 double progression"),
                ]),
                PresetDay(id: "lower_a", name: "Double Prog · Lower A", notes: "Hit top reps across all working sets to add weight next time.", exercises: [
                    PresetExercise(exerciseId: "barbell_back_squat", targetSets: 3, repsMin: 6, repsMax: 10, restSeconds: 180, scheme: .doubleProgression, notes: "3x6-10 double progression"),
                    PresetExercise(exerciseId: "romanian_deadlift", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 150, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "leg_press", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 120, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                    PresetExercise(exerciseId: "lying_leg_curl", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 90, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                    PresetExercise(exerciseId: "standing_calf_raise", targetSets: 4, repsMin: 12, repsMax: 15, restSeconds: 75, scheme: .doubleProgression, notes: "4x12-15 double progression"),
                ]),
                PresetDay(id: "upper_b", name: "Double Prog · Upper B", notes: "Hit top reps across all working sets to add weight next time.", exercises: [
                    PresetExercise(exerciseId: "incline_dumbbell_press", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "seated_cable_row", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "seated_overhead_press_dumbbell", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "chin_up", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 90, scheme: .doubleProgression, notes: "3x8-12 double progression"),
                    PresetExercise(exerciseId: "dumbbell_curl", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                    PresetExercise(exerciseId: "triceps_pushdown", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 75, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                ]),
                PresetDay(id: "lower_b", name: "Double Prog · Lower B", notes: "Hit top reps across all working sets to add weight next time.", exercises: [
                    PresetExercise(exerciseId: "conventional_deadlift", targetSets: 3, repsMin: 5, repsMax: 8, restSeconds: 180, scheme: .doubleProgression, notes: "3x5-8 double progression"),
                    PresetExercise(exerciseId: "front_squat", targetSets: 3, repsMin: 6, repsMax: 10, restSeconds: 150, scheme: .doubleProgression, notes: "3x6-10 double progression"),
                    PresetExercise(exerciseId: "bulgarian_split_squat", targetSets: 3, repsMin: 8, repsMax: 12, restSeconds: 120, scheme: .doubleProgression, notes: "3x8-12 per leg"),
                    PresetExercise(exerciseId: "seated_leg_curl", targetSets: 3, repsMin: 10, repsMax: 15, restSeconds: 90, scheme: .doubleProgression, notes: "3x10-15 double progression"),
                    PresetExercise(exerciseId: "seated_calf_raise", targetSets: 4, repsMin: 12, repsMax: 15, restSeconds: 75, scheme: .doubleProgression, notes: "4x12-15 double progression"),
                ]),
            ]
        }
    }

    private static let nsunsT1Plan = "N:75%TM:5;N:85%TM:3;F:95%TM:1;N:90%TM:3;N:85%TM:3;N:80%TM:3;N:75%TM:5;N:70%TM:5;F:65%TM:5"
    private static let nsunsT2Plan = "N:50%TM:6;N:60%TM:5;N:70%TM:3;N:70%TM:5;N:70%TM:7;N:70%TM:4;N:70%TM:6;N:70%TM:8"

    private static func gzclT1(_ exerciseId: String, rest: Int) -> PresetExercise {
        PresetExercise(
            exerciseId: exerciseId, targetSets: 5, repsMin: 3, repsMax: 3, restSeconds: rest, scheme: .gzclT1,
            notes: "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)",
            stages: [
                ProgramStage(label: "5×3+", targetSets: 5, reps: 3, repsMax: 3, lastSetAmrap: true, advanceTrigger: .onFail),
                ProgramStage(label: "6×2+", targetSets: 6, reps: 2, repsMax: 2, lastSetAmrap: true, advanceTrigger: .onFail),
                ProgramStage(label: "10×1+", targetSets: 10, reps: 1, repsMax: 1, lastSetAmrap: true, advanceTrigger: .onFail),
            ],
            finalStageResetPercent: 85
        )
    }

    private static func gzclT2(_ exerciseId: String, rest: Int) -> PresetExercise {
        PresetExercise(
            exerciseId: exerciseId, targetSets: 3, repsMin: 10, repsMax: 10, restSeconds: rest, scheme: .gzclT2,
            notes: "T2 3x10 → 3x8 → 3x6 (auto-stages)",
            stages: [
                ProgramStage(label: "3×10", targetSets: 3, reps: 10, repsMax: 10, advanceTrigger: .onFail),
                ProgramStage(label: "3×8", targetSets: 3, reps: 8, repsMax: 8, advanceTrigger: .onFail),
                ProgramStage(label: "3×6", targetSets: 3, reps: 6, repsMax: 6, advanceTrigger: .onFail),
            ],
            resetAboveLastStage0Pass: true
        )
    }

    private static func strongLifts(_ exerciseId: String, rest: Int, notes: String = "5x5 linear progression (steps down on stall)") -> PresetExercise {
        PresetExercise(
            exerciseId: exerciseId, targetSets: 5, repsMin: 5, repsMax: 5, restSeconds: rest, scheme: .lp5x5,
            notes: notes,
            stages: [
                ProgramStage(label: "5×5", targetSets: 5, reps: 5, repsMax: 5, advanceTrigger: .onStall, stallSessions: 3, nextStageWeightPercent: 90),
                ProgramStage(label: "3×5", targetSets: 3, reps: 5, repsMax: 5, advanceTrigger: .onStall, stallSessions: 3, nextStageWeightPercent: 90),
                ProgramStage(label: "3×3", targetSets: 3, reps: 3, repsMax: 3, advanceTrigger: .onStall, stallSessions: 3, nextStageWeightPercent: 90),
            ],
            scopeToRoutineDay: false
        )
    }

    private static func fiveThreeOne(_ exerciseId: String, sets: Int, rMin: Int, rMax: Int, rest: Int, scheme: ExerciseScheme, notes: String) -> PresetExercise {
        let stages: [ProgramStage]
        switch scheme {
        case .w531BBB:
            stages = [
                ProgramStage(label: "Week 1 (5s)", targetSets: 8, reps: 5, repsMax: 10, setPlan: "N:65%TM:5;N:75%TM:5;F:85%TM:5;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 2 (3s)", targetSets: 8, reps: 3, repsMax: 10, setPlan: "N:70%TM:3;N:80%TM:3;F:90%TM:3;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 3 (5/3/1)", targetSets: 8, reps: 1, repsMax: 10, setPlan: "N:75%TM:5;N:85%TM:3;F:95%TM:1;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10;N:50%TM:10", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 4 (Deload)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:40%TM:5;N:50%TM:5;N:60%TM:5", advanceTrigger: .eachSession),
            ]
        case .w5315sProFsl, .w531AmrapFsl:
            let lastType = scheme == .w531AmrapFsl ? "F" : "N"
            stages = [
                ProgramStage(label: "Week 1 (5s + FSL)", targetSets: 8, reps: 5, repsMax: 5, setPlan: "N:65%TM:5;N:75%TM:5;\(lastType):85%TM:5;N:65%TM:5;N:65%TM:5;N:65%TM:5;N:65%TM:5;N:65%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 2 (3s + FSL)", targetSets: 8, reps: 5, repsMax: 5, setPlan: "N:70%TM:5;N:80%TM:5;\(lastType):90%TM:5;N:70%TM:5;N:70%TM:5;N:70%TM:5;N:70%TM:5;N:70%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 3 (5/3/1 + FSL)", targetSets: 8, reps: 5, repsMax: 5, setPlan: "N:75%TM:5;N:85%TM:5;\(lastType):95%TM:5;N:75%TM:5;N:75%TM:5;N:75%TM:5;N:75%TM:5;N:75%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 4 (Deload)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:40%TM:5;N:50%TM:5;N:60%TM:5", advanceTrigger: .eachSession),
            ]
        case .w5315sPro:
            stages = [
                ProgramStage(label: "Week 1 (5s PRO)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:65%TM:5;N:75%TM:5;N:85%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 2 (3s PRO)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:70%TM:5;N:80%TM:5;N:90%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 3 (5/3/1 PRO)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:75%TM:5;N:85%TM:5;N:95%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 4 (Deload)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:40%TM:5;N:50%TM:5;N:60%TM:5", advanceTrigger: .eachSession),
            ]
        case .w531Oppose5x5:
            stages = [
                ProgramStage(label: "5×5 @ 85% TM", targetSets: 5, reps: 5, repsMax: 5, setPlan: "N:85%TM:5;N:85%TM:5;N:85%TM:5;N:85%TM:5;N:85%TM:5", advanceTrigger: .eachSession),
            ]
        default:
            stages = [
                ProgramStage(label: "Week 1 (5s)", targetSets: 3, reps: 5, repsMax: 5, lastSetAmrap: true, setPlan: "N:65%TM:5;N:75%TM:5;F:85%TM:5", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 2 (3s)", targetSets: 3, reps: 3, repsMax: 3, lastSetAmrap: true, setPlan: "N:70%TM:3;N:80%TM:3;F:90%TM:3", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 3 (5/3/1)", targetSets: 3, reps: 1, repsMax: 5, lastSetAmrap: true, setPlan: "N:75%TM:5;N:85%TM:3;F:95%TM:1", advanceTrigger: .eachSession),
                ProgramStage(label: "Week 4 (Deload)", targetSets: 3, reps: 5, repsMax: 5, setPlan: "N:40%TM:5;N:50%TM:5;N:60%TM:5", advanceTrigger: .eachSession),
            ]
        }
        return PresetExercise(
            exerciseId: exerciseId, targetSets: sets, repsMin: rMin, repsMax: rMax, restSeconds: rest, scheme: scheme,
            notes: notes, stages: stages, useGlobalFiveThreeOneWeek: true
        )
    }
}
