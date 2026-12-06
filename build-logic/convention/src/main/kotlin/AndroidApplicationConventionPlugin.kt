import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("dochai.guards")
        alignCoroutines()
        extensions.configure<ApplicationExtension> {
            compileSdk = DochaiBuild.COMPILE_SDK
            defaultConfig {
                minSdk = DochaiBuild.MIN_SDK
                targetSdk = DochaiBuild.TARGET_SDK
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            lint {
                abortOnError = true
                checkReleaseBuilds = true
                warningsAsErrors = false
            }
            testOptions {
                unitTests.isIncludeAndroidResources = true
            }
        }
        dependencies {
            add("testImplementation", libs.lib("junit"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
        }
    }
}
