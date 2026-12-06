import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class NetworkIsolationTask : DefaultTask() {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceRoot: DirectoryProperty

    @get:Input
    abstract val projectPath: Property<String>

    @TaskAction
    fun check() {
        if (projectPath.get() == GATEWAY_MODULE) return
        val root = sourceRoot.asFile.orNull ?: return
        if (!root.exists()) return
        val violations = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    val code = line.substringBefore("//")
                    FORBIDDEN.forEach { token ->
                        if (code.contains(token)) {
                            violations += "${file.relativeTo(root.parentFile.parentFile).path}:${index + 1} uses '$token'"
                        }
                    }
                }
            }
        if (violations.isNotEmpty()) {
            throw GradleException(
                "Network isolation violated. Only $GATEWAY_MODULE may use networking APIs:\n" +
                    violations.joinToString("\n") { "  - $it" },
            )
        }
    }

    private companion object {
        const val GATEWAY_MODULE = ":service:setup"
        val FORBIDDEN = listOf(
            "java.net.URL(", "java.net.URL;", "import java.net.URL\n", "java.net.HttpURLConnection",
            "HttpURLConnection", "URLConnection", "java.net.Socket", "java.net.ServerSocket",
            "DatagramSocket", "java.net.http", "javax.net.ssl", "android.net.http",
            "okhttp3", "retrofit2", "io.ktor", "org.apache.http", "android.webkit.WebView",
            "NetworkRequest.Builder", "ConnectivityManager.requestNetwork",
        )
    }
}
