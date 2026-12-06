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
