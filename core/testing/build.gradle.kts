plugins {
    id("dochai.kotlin.jvm")
}

dependencies {
    api(project(":core:domain"))
    api(libs.kotlinx.coroutines.core)
}
