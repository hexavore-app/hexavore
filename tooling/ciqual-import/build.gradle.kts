import org.gradle.language.base.plugins.LifecycleBasePlugin

plugins {
    // Kotlin/JVM : ce code tourne sur la machine de developpement.
    id("hexavore.jvm.library")
}

dependencies {
    // Pour SearchText seulement : la meme normalisation a l'ecriture et a la lecture.
    implementation(projects.domain)

    // Le pilote embarque son SQLite, qui ecrit la base.
    implementation(libs.sqlite.jdbc)

    // Pour les taches de catalogue seulement : ce SDK n'entre dans aucun APK.
    implementation(libs.anthropic.java)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// L'import, lance a la main quand l'ANSES publie ; la base est versionnee. Les chemins sont
// resolus en configuration (cache de configuration). Le dossier est l'entree, pas ses
// fichiers : les langues vivent dans `ContentLanguage`.

val catalogueDirectory = layout.projectDirectory.dir("../ciqual").asFile
val generatedDatabase = rootProject.layout.projectDirectory.file("core/database/src/main/assets/ciqual.db").asFile

tasks.register<JavaExec>("importCiqual") {
    group = LifecycleBasePlugin.BUILD_GROUP
    description = "Convertit le XML de l'ANSES en core/database/src/main/assets/ciqual.db."

    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("app.hexavore.tooling.ciqual.CiqualImportKt")

    inputs.dir(catalogueDirectory)
    outputs.file(generatedDatabase)

    args(catalogueDirectory.absolutePath, generatedDatabase.absolutePath)
}

// Les tables livrees, entree des tests aussi.
tasks.withType<Test>().configureEach {
    inputs.dir(catalogueDirectory).withPropertyName("catalogue").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Les titres courts : un appel payant, sans entree ni sortie declaree, pour partir quand on
// le lance. La cle vient de la ligne de commande seulement.
//
// ./gradlew generateShortNames -PanthropicApiKey=... [-Planguage=en] [-PcatalogueModel=...]

val catalogueModel = providers.gradleProperty("catalogueModel").getOrElse("claude-opus-5")
val anthropicApiKey = providers.gradleProperty("anthropicApiKey").getOrElse("")
val catalogueLanguage = providers.gradleProperty("language").getOrElse("fr")

tasks.register<JavaExec>("generateShortNames") {
    group = LifecycleBasePlugin.BUILD_GROUP
    description = "Ecrit tooling/ciqual/short-names-<langue>.csv. Demande -PanthropicApiKey=... et depense."

    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("app.hexavore.tooling.ciqual.GenerateShortNamesKt")

    args(
        catalogueDirectory.absolutePath,
        catalogueLanguage,
        catalogueModel,
        anthropicApiKey,
    )
}

// Les teneurs completees, lancees et relues a part.
//
// ./gradlew generateCompletions -PanthropicApiKey=... [-PcatalogueModel=...]

tasks.register<JavaExec>("generateCompletions") {
    group = LifecycleBasePlugin.BUILD_GROUP
    description = "Ecrit tooling/ciqual/completions.csv. Demande -PanthropicApiKey=... et depense."

    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("app.hexavore.tooling.ciqual.GenerateCompletionsKt")

    args(
        catalogueDirectory.absolutePath,
        catalogueModel,
        anthropicApiKey,
    )
}
