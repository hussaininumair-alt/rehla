// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "Rehla",
    platforms: [
        .iOS(.v17),
        .macOS(.v14),
    ],
    products: [
        // xtool builds the app from the package's single library product.
        .library(name: "Rehla", targets: ["Rehla"]),
    ],
    targets: [
        .target(
            name: "Rehla",
            resources: [
                .copy("Resources/Fonts"),
                .copy("Resources/surahs.json"),
                .copy("Resources/logo_ar.png"),
                .copy("Resources/logo_latin.png"),
            ]
        ),
    ]
)
