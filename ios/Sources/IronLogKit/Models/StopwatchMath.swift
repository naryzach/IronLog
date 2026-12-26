import Foundation

/// State of a running timed-set stopwatch using monotonic elapsed milliseconds.
public struct StopwatchState: Equatable, Sendable {
    public let workoutId: String
    public let setId: String
    public let startedAtMs: Int64
    public let targetSec: Int
    public let frozenSec: Int?

    public init(
        workoutId: String,
        setId: String,
        startedAtMs: Int64,
        targetSec: Int = 0,
        frozenSec: Int? = nil
    ) {
        self.workoutId = workoutId
        self.setId = setId
        self.startedAtMs = startedAtMs
        self.targetSec = max(0, targetSec)
        self.frozenSec = frozenSec
    }
}

/// Pure arithmetic for timed-set stopwatches (mirrors Android's `StopwatchMath`).
public enum StopwatchMath {
    public static let maxSeconds = 9999

    /// Milliseconds on a clock that nobody can set and that keeps running while the phone sleeps.
    public static func nowMs() -> Int64 {
        Int64(clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW) / 1_000_000)
    }

    public static func elapsedSeconds(startedAtMs: Int64, nowMs: Int64) -> Int {
        let diff = max(Int64(0), nowMs - startedAtMs) / 1000
        return Int(min(Int64(maxSeconds), diff))
    }

    public static func targetAfterMs(targetSec: Int) -> Int64? {
        targetSec > 0 ? Int64(targetSec) * 1000 : nil
    }

    public static func wallStart(startedAtMs: Int64, elapsedNowMs: Int64, wallNowMs: Int64) -> Int64 {
        wallNowMs - max(Int64(0), elapsedNowMs - startedAtMs)
    }

    public static func msToNextTick(startedAtMs: Int64, nowMs: Int64) -> Int64 {
        1000 - (max(Int64(0), nowMs - startedAtMs) % 1000) + 5
    }
}

/// Monotonic rest timer state that survives app backgrounding cleanly.
public struct RestTimerState: Equatable, Sendable {
    public let endDate: Date
    public let totalSeconds: Int

    public init(endDate: Date, totalSeconds: Int) {
        self.endDate = endDate
        self.totalSeconds = max(1, totalSeconds)
    }

    public func remainingSeconds(at now: Date = Date()) -> Int {
        max(0, Int(ceil(endDate.timeIntervalSince(now))))
    }

    public func isExpired(at now: Date = Date()) -> Bool {
        endDate.timeIntervalSince(now) <= 0
    }

    public func adjusted(by deltaSeconds: Int, now: Date = Date()) -> RestTimerState? {
        let newEnd = endDate.addingTimeInterval(Double(deltaSeconds))
        if newEnd.timeIntervalSince(now) <= 0 { return nil }
        let newTotal = max(1, totalSeconds + deltaSeconds)
        return RestTimerState(endDate: newEnd, totalSeconds: max(newTotal, Int(ceil(newEnd.timeIntervalSince(now)))))
    }
}
