import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import javax.xml.parsers.DocumentBuilderFactory

abstract class VerifyManifestPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowlistFile: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @TaskAction
    fun verify() {
        val allowed = allowlistFile.get().asFile.readLines()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(mergedManifest.get().asFile)
        val androidNs = "http://schemas.android.com/apk/res/android"
        val declared = listOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")
            .flatMap { tag ->
                val nodes = doc.getElementsByTagName(tag)
                (0 until nodes.length).map { (nodes.item(it) as org.w3c.dom.Element).getAttributeNS(androidNs, "name") }
            }
            .toSortedSet()
        // AndroidX adds <appId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION to protect its own receivers.
        val selfScoped = "${applicationId.get()}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        val violations = declared.filter { it !in allowed && it != selfScoped }
        if (violations.isNotEmpty()) {
            throw GradleException(
                "Manifest permission guard failed. Not on the current phase allowlist " +
                    "(config/permissions-allowlist.txt): ${violations.joinToString()}",
            )
        }
        logger.lifecycle("Manifest permission guard OK. Declared: ${declared.ifEmpty { setOf("(none)") }.joinToString()}")
    }
}
