plugins {
    id("dochai.kotlin.jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    // JSON for the per-locale grammar/registry data files and persisted cards. Apache-2.0, no network code.
    api(libs.kotlinx.serialization.json)

    testImplementation(project(":core:testing"))
    testImplementation(kotlin("test"))
}
