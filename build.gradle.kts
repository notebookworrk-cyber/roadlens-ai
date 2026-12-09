// Top-level build file — ROADLENS AI (AGPL-3.0)
// See docs/TECHNICAL_DECISIONS.md for the pinned toolchain versions.
// Bumped 2026-12-09 (CI run #3): Kotlin 2.4.0 + KSP 2.3.9 + AGP 8.12.0 —
// LiteRT 2.3.0 ships Kotlin metadata 2.4.0, which Kotlin 2.0.21 cannot read.
plugins {
    id("com.android.application") version "8.12.0" apply false
    id("org.jetbrains.kotlin.android") version "2.4.0" apply false
    id("com.google.devtools.ksp") version "2.3.9" apply false
}
