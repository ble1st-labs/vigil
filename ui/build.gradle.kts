// :ui – alle Seiten als Pakete ui.<bereich> in einem Modul (E-15), Navigation Compose mit typsicheren Routen.
// Ab M3: ViewModel je Seite (Zustand als StateFlow), BiometricPrompt (Class 3, CryptoObject) in ui.nachweis.
plugins {
    id("vigil.android.lib")
    id("vigil.android.compose")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "de.ble1st.vigil.ui"
}

// Lizenzen: LICENSE und THIRD-PARTY-NOTICES.md aus dem Repo-Wurzelverzeichnis als App-Assets
// bereitstellen (eine einzige Textquelle im Repo); die Seite Lizenzen in den Einstellungen zeigt
// beide unverändert an. AGP 9: Die alte sourceSets-DSL wirft im Library-Modul einen ClassCast;
// deshalb die Sources-API des Variant-Interface (addGeneratedSourceDirectory) – der Task läuft
// automatisch vor dem Asset-Merge, ein preBuild-Anker ist nicht nötig.
abstract class KopiereLizenzenTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val lizenzDateien: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val lizenzVerzeichnis: DirectoryProperty

    @TaskAction
    fun kopieren() {
        val ziel = lizenzVerzeichnis.get().asFile
        ziel.mkdirs()
        lizenzDateien.files.forEach { datei ->
            datei.copyTo(File(ziel, datei.name), overwrite = true)
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.let { assets ->
            val endung = variant.name.replaceFirstChar { it.titlecase() }
            val kopiereLizenzen = tasks.register<KopiereLizenzenTask>("kopiereLizenzen$endung") {
                lizenzDateien.setFrom(
                    rootProject.layout.projectDirectory.file("LICENSE"),
                    rootProject.layout.projectDirectory.file("THIRD-PARTY-NOTICES.md"),
                )
                lizenzVerzeichnis.set(layout.buildDirectory.dir("generated/lizenzen/${variant.name}"))
            }
            assets.addGeneratedSourceDirectory(kopiereLizenzen, KopiereLizenzenTask::lizenzVerzeichnis)
        }
    }
}

// Referenzbilder der Seiten (hell/dunkel) im Repo; tools/pruefen.sh vergleicht sie (verifyRoborazziDebug).
// Aufnehmen: ./gradlew :ui:recordRoborazziDebug
roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

dependencies {
    implementation(project(":kern"))
    implementation(project(":design"))
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(project(":testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
