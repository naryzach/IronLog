import Foundation

public enum ExerciseSeed {
    public static func defaultExercises() -> [Exercise] {
        return [
            Exercise(
                id: "bench_press",
                name: "Barbell Bench Press",
                equipment: .barbell,
                trackType: .weightReps,
                primaryMuscles: [.chest],
                secondaryMuscles: [.frontDelts, .triceps],
                instructions: "1. Lie flat on the bench with eyes under the bar.\n2. Grip bar slightly wider than shoulder width.\n3. Lower bar with control to mid-chest.\n4. Press up powerfully to lockout.",
                tips: "Keep shoulder blades retracted and feet planted firmly on the floor.",
                isFavorite: true
            ),
            Exercise(
                id: "squat",
                name: "Barbell Back Squat",
                equipment: .barbell,
                trackType: .weightReps,
                primaryMuscles: [.quads, .glutes],
                secondaryMuscles: [.hamstrings, .lowerBack],
                instructions: "1. Rest bar securely across upper traps.\n2. Set feet shoulder-width with toes slightly flared.\n3. Descend until hip crease is below knee level.\n4. Drive up through midfoot.",
                tips: "Brace your core before every repetition.",
                isFavorite: true
            ),
            Exercise(
                id: "deadlift",
                name: "Conventional Deadlift",
                equipment: .barbell,
                trackType: .weightReps,
                primaryMuscles: [.lowerBack, .hamstrings, .glutes],
                secondaryMuscles: [.traps, .upperBack, .forearms],
                instructions: "1. Stand with bar over mid-foot.\n2. Bend at hips and knees to grip bar.\n3. Pull chest up, flatten back, take slack out.\n4. Drive floor away with legs until standing tall.",
                tips: "Keep the bar in contact with your shins and thighs throughout.",
                isFavorite: true
            ),
            Exercise(
                id: "overhead_press",
                name: "Overhead Press",
                equipment: .barbell,
                trackType: .weightReps,
                primaryMuscles: [.frontDelts, .sideDelts],
                secondaryMuscles: [.triceps, .traps],
                instructions: "1. Grip bar at shoulder width resting on anterior deltoids.\n2. Squeeze glutes and core.\n3. Press overhead in a straight vertical bar path.\n4. Lock out directly above head.",
                tips: "Do not hyperextend lower back.",
                isFavorite: true
            ),
            Exercise(
                id: "barbell_row",
                name: "Barbell Bent-Over Row",
                equipment: .barbell,
                trackType: .weightReps,
                primaryMuscles: [.lats, .upperBack],
                secondaryMuscles: [.biceps, .rearDelts],
                instructions: "1. Hinge at hips with torso at roughly 45 degrees.\n2. Pull bar toward lower ribs/navel.\n3. Squeeze shoulder blades together at top.",
                tips: "Avoid using torso momentum to swing the bar.",
                isFavorite: true
            ),
            Exercise(
                id: "pull_up",
                name: "Pull-Up",
                equipment: .bodyweight,
                trackType: .bodyweightReps,
                primaryMuscles: [.lats],
                secondaryMuscles: [.biceps, .upperBack],
                instructions: "1. Overhand grip slightly wider than shoulders.\n2. Pull elbows down and back toward ribs.\n3. Chin clears bar at the top.",
                tips: "Control the descent to full extension.",
                isFavorite: true
            ),
            Exercise(
                id: "incline_dumbbell_press",
                name: "Incline Dumbbell Press",
                equipment: .dumbbell,
                trackType: .weightReps,
                primaryMuscles: [.chest],
                secondaryMuscles: [.frontDelts, .triceps],
                instructions: "1. Set bench to 30 degrees incline.\n2. Press dumbbells upward together over upper chest.\n3. Lower with control until comfortable stretch in pecs.",
                tips: "Angle elbows at roughly 45 degrees from torso.",
                isFavorite: false
            ),
            Exercise(
                id: "lateral_raise",
                name: "Dumbbell Lateral Raise",
                equipment: .dumbbell,
                trackType: .weightReps,
                primaryMuscles: [.sideDelts],
                secondaryMuscles: [.traps],
                instructions: "1. Stand tall holding dumbbells at sides.\n2. Raise arms out to sides until parallel to floor.\n3. Lower slowly under control.",
                tips: "Lead with elbows and avoid shrugging.",
                isFavorite: false
            ),
            Exercise(
                id: "bicep_curl",
                name: "Dumbbell Bicep Curl",
                equipment: .dumbbell,
                trackType: .weightReps,
                primaryMuscles: [.biceps],
                secondaryMuscles: [.forearms],
                instructions: "1. Hold dumbbells at sides with palms facing forward.\n2. Curl weights up while keeping elbows pinned.\n3. Squeeze at top and lower under control.",
                tips: "Keep wrists straight.",
                isFavorite: false
            ),
            Exercise(
                id: "tricep_pushdown",
                name: "Cable Tricep Pushdown",
                equipment: .cable,
                trackType: .weightReps,
                primaryMuscles: [.triceps],
                secondaryMuscles: [],
                instructions: "1. Grip rope or bar attachment at chest height.\n2. Push down extending elbows fully.\n3. Control the return to starting position.",
                tips: "Keep elbows glued to sides.",
                isFavorite: false
            ),
            Exercise(
                id: "leg_press",
                name: "Leg Press",
                equipment: .machine,
                trackType: .weightReps,
                primaryMuscles: [.quads, .glutes],
                secondaryMuscles: [.hamstrings],
                instructions: "1. Place feet hip-width on sled.\n2. Lower sled until knees reach 90 degrees.\n3. Press sled back up without locking knees.",
                tips: "Do not let lower back round off the pad.",
                isFavorite: false
            ),
            Exercise(
                id: "hanging_leg_raise",
                name: "Hanging Leg Raise",
                equipment: .bodyweight,
                trackType: .bodyweightReps,
                primaryMuscles: [.abs],
                secondaryMuscles: [.obliques],
                instructions: "1. Hang from pull-up bar.\n2. Engage core and raise legs until parallel to ground (or higher).\n3. Lower with control without swinging.",
                tips: "Posterior pelvic tilt engages lower abs.",
                isFavorite: false
            )
        ]
    }

    public static func defaultRoutines() -> [Routine] {
        return [
            Routine(
                id: "push_pull_legs_push",
                name: "Push Day",
                notes: "Chest, Shoulders & Triceps focus",
                exercises: [
                    RoutineExercise(exerciseId: "bench_press", position: 0, targetSets: [
                        RoutineSet(position: 0, targetReps: 8),
                        RoutineSet(position: 1, targetReps: 8),
                        RoutineSet(position: 2, targetReps: 8)
                    ]),
                    RoutineExercise(exerciseId: "incline_dumbbell_press", position: 1, targetSets: [
                        RoutineSet(position: 0, targetReps: 10),
                        RoutineSet(position: 1, targetReps: 10),
                        RoutineSet(position: 2, targetReps: 10)
                    ]),
                    RoutineExercise(exerciseId: "overhead_press", position: 2, targetSets: [
                        RoutineSet(position: 0, targetReps: 8),
                        RoutineSet(position: 1, targetReps: 8)
                    ]),
                    RoutineExercise(exerciseId: "lateral_raise", position: 3, targetSets: [
                        RoutineSet(position: 0, targetReps: 12),
                        RoutineSet(position: 1, targetReps: 12),
                        RoutineSet(position: 2, targetReps: 12)
                    ]),
                    RoutineExercise(exerciseId: "tricep_pushdown", position: 4, targetSets: [
                        RoutineSet(position: 0, targetReps: 12),
                        RoutineSet(position: 1, targetReps: 12)
                    ])
                ]
            ),
            Routine(
                id: "push_pull_legs_pull",
                name: "Pull Day",
                notes: "Back & Biceps focus",
                exercises: [
                    RoutineExercise(exerciseId: "deadlift", position: 0, targetSets: [
                        RoutineSet(position: 0, targetReps: 5),
                        RoutineSet(position: 1, targetReps: 5),
                        RoutineSet(position: 2, targetReps: 5)
                    ]),
                    RoutineExercise(exerciseId: "pull_up", position: 1, targetSets: [
                        RoutineSet(position: 0, targetReps: 8),
                        RoutineSet(position: 1, targetReps: 8),
                        RoutineSet(position: 2, targetReps: 8)
                    ]),
                    RoutineExercise(exerciseId: "barbell_row", position: 2, targetSets: [
                        RoutineSet(position: 0, targetReps: 10),
                        RoutineSet(position: 1, targetReps: 10),
                        RoutineSet(position: 2, targetReps: 10)
                    ]),
                    RoutineExercise(exerciseId: "bicep_curl", position: 3, targetSets: [
                        RoutineSet(position: 0, targetReps: 12),
                        RoutineSet(position: 1, targetReps: 12),
                        RoutineSet(position: 2, targetReps: 12)
                    ])
                ]
            ),
            Routine(
                id: "push_pull_legs_legs",
                name: "Leg Day",
                notes: "Quads, Hamstrings & Core focus",
                exercises: [
                    RoutineExercise(exerciseId: "squat", position: 0, targetSets: [
                        RoutineSet(position: 0, targetReps: 6),
                        RoutineSet(position: 1, targetReps: 6),
                        RoutineSet(position: 2, targetReps: 6)
                    ]),
                    RoutineExercise(exerciseId: "leg_press", position: 1, targetSets: [
                        RoutineSet(position: 0, targetReps: 10),
                        RoutineSet(position: 1, targetReps: 10),
                        RoutineSet(position: 2, targetReps: 10)
                    ]),
                    RoutineExercise(exerciseId: "hanging_leg_raise", position: 2, targetSets: [
                        RoutineSet(position: 0, targetReps: 15),
                        RoutineSet(position: 1, targetReps: 15)
                    ])
                ]
            )
        ]
    }
}
