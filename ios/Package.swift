// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "IronLog",
    platforms: [
        .iOS(.v16),
        .macOS(.v13)
    ],
    products: [
        .library(
            name: "IronLogKit",
            targets: ["IronLogKit"]
        ),
    ],
    targets: [
        .target(
            name: "IronLogKit",
            dependencies: [],
            path: "Sources/IronLogKit",
            resources: [
                .process("Resources")
            ]
        ),
        .testTarget(
            name: "IronLogKitTests",
            dependencies: ["IronLogKit"],
            path: "Tests/IronLogKitTests"
        )
    ]
)
