import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    // Kotlin/JVM sans plugin Android : android.* n'est pas sur le classpath.
    id("hexavore.jvm.library")
}

dependencies {
    // Et rien d'autre : chaque ajout se justifie en revue.
    implementation(libs.kotlinx.coroutines.core)

    // Les faux des ports, hors du classpath de production.
    testImplementation(projects.core.testing)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Couverture : un plancher un peu sous l'atteint. Le relever, ne jamais le baisser.

kover {
    reports {
        variant("hexavore") {
            verify {
                rule { minBound(95) }
            }
        }
    }
}

// Purete du domaine : cette tache explique l'interdit avant que le compilateur dise
// "unresolved reference". La regle detekt AndroidImportInDomain porte le meme message.

abstract class VerifyDomainPurity : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val forbidden = listOf("import android.", "import androidx.", "import com.android.", "import dalvik.")

        val offenders =
            sources.files
                .filter { it.isFile }
                .flatMap { file ->
                    file
                        .readLines()
                        .mapIndexed { index, line -> (index + 1) to line.trim() }
                        .filter { (_, line) -> forbidden.any { line.startsWith(it) } }
                        .map { (lineNumber, line) -> "  ${file.name}:$lineNumber   $line" }
                }

        if (offenders.isNotEmpty()) {
            error(
                buildString {
                    appendLine("Import d'une API Android dans :domain :")
                    offenders.forEach { appendLine(it) }
                    appendLine()
                    appendLine("Pourquoi c'est interdit :")
                    appendLine("  :domain est du Kotlin pur. Cette purete achete trois choses.")
                    appendLine("  1. Les regles metier se testent en JVM, en quelques millisecondes,")
                    appendLine("     sans emulateur. C'est ce qui rend une couverture de 90 % tenable.")
                    appendLine("  2. Aucun type Room ni DTO Retrofit ne peut remonter jusqu'au metier :")
                    appendLine("     le jour ou la source de donnees change, le domaine ne bouge pas.")
                    appendLine("  3. La logique reste portable.")
                    appendLine()
                    appendLine("Quoi faire a la place :")
                    appendLine("  Le code qui a besoin d'Android appartient a un adaptateur. Declarer")
                    appendLine("  dans :domain le port dont le metier a besoin (une interface), et")
                    appendLine("  l'implementer dans le module Android concerne.")
                    appendLine()
                    append("Voir docs/architecture.md.")
                },
            )
        }

        report.get().asFile.apply {
            parentFile.mkdirs()
            writeText("${sources.files.size} fichier(s) verifie(s), aucun import Android.\n")
        }
    }
}

val verifyDomainPurity =
    tasks.register<VerifyDomainPurity>("verifyDomainPurity") {
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        description = "Echoue si un fichier de :domain importe une API Android."
        sources.from(fileTree("src") { include("**/*.kt") })
        report.set(layout.buildDirectory.file("reports/domain-purity/result.txt"))
    }

// Avant la compilation, pour que l'explication passe en premier.
tasks.withType<KotlinCompile>().configureEach {
    dependsOn(verifyDomainPurity)
}

tasks.named("check") {
    dependsOn(verifyDomainPurity)
    dependsOn("koverVerifyHexavore")
}
