import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()
internal fun VersionCatalog.plugin(alias: String) = findPlugin(alias).get().get().pluginId

object DochaiBuild {
    const val COMPILE_SDK = 37

    /** Compose 1.13 requires API 37.1 to compile against; targetSdk (runtime behavior) stays at 37. */
    const val COMPILE_SDK_MINOR = 1
    const val MIN_SDK = 26
    const val TARGET_SDK = 37
}

/** Keeps every kotlinx.coroutines artifact on the catalog version, whatever a transitive dependency asks for. */
internal fun Project.alignCoroutines() {
    val version = libs.findVersion("coroutines").get().requiredVersion
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-coroutines")) {
                useVersion(version)
                because("single coroutines version across the build")
            }
        }
    }
}

/**
 * Hilt 2.61 bundles a Kotlin metadata reader that stops at 2.4, while Kotlin 2.5 writes 2.5 metadata.
 * Forcing kotlin-metadata-jvm to the compiler's version on the annotation-processor classpath lets Hilt read it.
 */
internal fun Project.alignKotlinMetadata() {
    val version = libs.findVersion("kotlin").get().requiredVersion
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
                useVersion(version)
                because("Hilt must read the metadata the Kotlin compiler writes")
            }
        }
    }
}

/**
 * Opt-in for sandboxes where Maven Central throttles the 165 MB Robolectric native runtime
 * (`-Pdochai.excludeRobolectricNative=true`). Compose UI tests and Room tests run without it (verified);
 * only native-graphics screenshot tests need it. Off by default, so normal builds are unchanged.
 */
internal fun Project.maybeExcludeRobolectricNative() {
    if (providers.gradleProperty("dochai.excludeRobolectricNative").orNull == "true") {
        configurations.configureEach { exclude(mapOf("group" to "org.robolectric", "module" to "nativeruntime-dist-compat")) }
    }
}
