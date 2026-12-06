plugins {
    id("dochai.android.library")
    id("dochai.android.compose")
}

android {
    namespace = "com.dochai.designsystem"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    api(libs.compose.material.icons.core)
    testImplementation(libs.robolectric)
}
