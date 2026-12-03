// swift-tools-version: 5.10
import PackageDescription

let package = Package(
    name: "OxtopusCore",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(
            name: "OxtopusCore",
            targets: ["OxtopusCore"]
        )
    ],
    targets: [
        .target(
            name: "OxtopusCore",
            path: "Sources/OxtopusCore"
        ),
        .testTarget(
            name: "OxtopusCoreTests",
            dependencies: ["OxtopusCore"],
            path: "Tests/OxtopusCoreTests"
        )
    ]
)
