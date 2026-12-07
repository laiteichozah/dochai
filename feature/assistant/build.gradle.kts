plugins {
    id("dochai.android.library")
    id("dochai.android.compose")
    id("dochai.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.dochai.feature.assistant"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":core:testing"))
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.turbine)
}
