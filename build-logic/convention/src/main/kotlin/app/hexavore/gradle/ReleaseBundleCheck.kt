package app.hexavore.gradle

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.util.zip.ZipFile
import javax.inject.Inject

/**
 * Ce que la Console relève dans un bundle qui vise Android 15 : les API de bord à bord
 * dépréciées. Le lint ne les voit pas, elles arrivent par des bibliothèques et R8 décide
 * de ce qui en reste.
 */
internal object ReleaseDexRules {
    private val windowColors = Regex("""Window;\.set(StatusBarColor|NavigationBarColor|NavigationBarDividerColor)""")
    private const val CUTOUT_FIELD = "layoutInDisplayCutoutMode:I"

    // 1, c'est SHORT_EDGES. L'espace final écarte `#int 10`.
    private const val SHORT_EDGES = "#int 1 "
    private const val EDGE_TO_EDGE_API = "EdgeToEdgeApi"

    /** Les lignes de `dexdump -d` qui posent problème. La constante précède l'écriture du champ. */
    fun inDex(lines: Sequence<String>): List<String> {
        val found = mutableListOf<String>()
        var previous = ""
        lines.forEach { line ->
            if (windowColors.containsMatchIn(line)) found += line.trim()
            if (CUTOUT_FIELD in line && (SHORT_EDGES in line || SHORT_EDGES in previous)) {
                found += "${previous.trim()} / ${line.trim()}"
            }
            previous = line
        }
        return found
    }

    /** Les classes `EdgeToEdgeApi*` d'androidx.activity appellent ces API, si R8 les garde. */
    fun inMapping(lines: Sequence<String>): List<String> =
        lines.filter { EDGE_TO_EDGE_API in it }.map { it.trim() }.toList()
}

/** Lancée après `bundleRelease`, elle casse le build plutôt que de laisser la Console le dire. */
@DisableCachingByDefault(because = "Un contrôle sans sortie, rejoué à chaque bundle")
abstract class VerifyReleaseBundle : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mapping: RegularFileProperty

    @get:Internal
    abstract val buildTools: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @TaskAction
    fun verify() {
        val dexdump = listOf("dexdump.exe", "dexdump")
            .map { buildTools.get().asFile.resolve(it) }
            .firstOrNull { it.isFile }
            ?: throw GradleException("dexdump introuvable dans ${buildTools.get().asFile}")

        val work = temporaryDir.apply { listFiles()?.forEach { it.deleteRecursively() } }
        val dexFiles = extractDex(bundle.get().asFile, work)
        // Sans dex, ou un dump vide, le contrôle passerait sans rien avoir lu.
        if (dexFiles.isEmpty()) throw GradleException("Aucun dex dans ${bundle.get().asFile}")
        val dump = File(work, "dump.txt")
        dump.outputStream().use { out ->
            dexFiles.forEach { dex ->
                exec.exec {
                    commandLine(dexdump.absolutePath, "-d", dex.absolutePath)
                    standardOutput = out
                }
            }
        }
        if (dump.length() == 0L) throw GradleException("dexdump n'a rien rendu")

        val findings = dump.useLines { ReleaseDexRules.inDex(it) } +
            mapping.get().asFile.useLines { ReleaseDexRules.inMapping(it) }
        if (findings.isNotEmpty()) {
            throw GradleException(
                "Le bundle porte ${findings.size} motif(s) que la Console signale :\n" +
                    findings.take(MAX_SHOWN).joinToString("\n") { "  $it" },
            )
        }
        logger.lifecycle("Bundle vérifié : aucun motif que la Console signale.")
    }

    private fun extractDex(bundle: File, into: File): List<File> = ZipFile(bundle).use { zip ->
        zip.entries().toList()
            .filter { it.name.startsWith("base/dex/") && it.name.endsWith(".dex") }
            .map { entry ->
                File(into, entry.name.substringAfterLast('/')).also { file ->
                    zip.getInputStream(entry).use { input -> file.outputStream().use { input.copyTo(it) } }
                }
            }
    }

    private companion object {
        const val MAX_SHOWN = 20
    }
}

/** `verifyReleaseBundle`, accrochée à `bundleRelease`. La CI ne construit jamais de bundle. */
internal fun Project.configureReleaseBundleCheck() {
    val android = extensions.getByType<ApplicationExtension>()
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()

    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<VerifyReleaseBundle>("verify${name}Bundle") {
            group = "verification"
            description = "Cherche dans le bundle ce que la Console signale."
            bundle.set(variant.artifacts.get(SingleArtifact.BUNDLE))
            mapping.set(variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE))
            buildTools.set(
                components.sdkComponents.sdkDirectory.map {
                    it.dir("build-tools/${android.buildToolsVersion}")
                },
            )
        }
        tasks.matching { it.name == "bundle$name" }.configureEach { finalizedBy(check) }
    }
}
