import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("dochai.guards")
        alignCoroutines()
        maybeExcludeRobolectricNative()
        extensions.configure<LibraryExtension> {
            compileSdk {
                version = release(DochaiBuild.COMPILE_SDK) { minorApiLevel = DochaiBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = DochaiBuild.MIN_SDK
                consumerProguardFiles("consumer-rules.pro")
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            lint {
                warningsAsErrors = false
                abortOnError = true
                // Production sources are linted; test sources are not (their runtime classpath pulls Robolectric native jars).
                ignoreTestSources = true
                checkReleaseBuilds = true
            }
            testOptions {
                unitTests.isIncludeAndroidResources = true
            }
        }
        dependencies {
            add("testImplementation", libs.lib("junit"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
            add("testImplementation", libs.lib("turbine"))
        }
    }
}
