import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

/**
 * Registers the two automated privacy guards from the master prompt:
 *  - checkNetworkIsolation: no networking APIs outside :service:setup (Section 13.4)
 *  - verifyManifestPermissions: merged manifest may only hold allowlisted permissions (Section 13.4)
 * Both are wired into `check`.
 */
class GuardsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val isolation = tasks.register<NetworkIsolationTask>("checkNetworkIsolation") {
            group = "verification"
            description = "Fails if networking APIs are used outside the Network Gateway module."
            sourceRoot.set(layout.projectDirectory.dir("src/main"))
            projectPath.set(target.path)
        }
        pluginManager.withPlugin("base") {
            tasks.named("check") { dependsOn(isolation) }
        }
        pluginManager.withPlugin("java-base") {
            tasks.named("check") { dependsOn(isolation) }
        }

        pluginManager.withPlugin("com.android.application") {
            extensions.getByType(ApplicationAndroidComponentsExtension::class.java).onVariants { variant ->
                val name = variant.name.replaceFirstChar { it.uppercase() }
                val guard = tasks.register<VerifyManifestPermissionsTask>("verify${name}ManifestPermissions") {
                    group = "verification"
                    description = "Fails if the merged $name manifest has a permission outside the current phase allowlist."
                    mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                    allowlistFile.set(rootProject.layout.projectDirectory.file("config/permissions-allowlist.txt"))
                    applicationId.set(variant.applicationId)
                }
                tasks.named("check") { dependsOn(guard) }
            }
        }
    }
}
