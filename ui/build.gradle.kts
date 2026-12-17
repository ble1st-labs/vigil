// :ui – alle Seiten als Pakete ui.<bereich> in einem Modul (E-15), Navigation Compose mit typsicheren Routen.
// Ab M3: ViewModel je Seite (Zustand als StateFlow), BiometricPrompt (Class 3, CryptoObject) in ui.nachweis.
plugins {
    id("vigil.android.lib")
    id("vigil.android.compose")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Lizenzen: LICENSE und THIRD-PARTY-NOTICES.md aus dem Repo-Wurzelverzeichnis als App-Assets
// bereitstellen (eine einzige Textquelle im Repo); die Seite Lizenzen in den Einstellungen zeigt
// beide unverändert an. `assets.srcDir` erst nach dem Provider aufloesen (.get()).
val lizenzVerzeichnis = layout.buildDirectory.dir("generated/lizenzen")
val kopiereLizenzen = tasks.register<Copy>("kopiereLizenzen") {
    from(rootProject.rootDir) {
        include("LICENSE", "THIRD-PARTY-NOTICES.md")
    }
    into(lizenzVerzeichnis)
}

android {
    namespace = "de.ble1st.vigil.ui"

    sourceSets.getByName("main") {
        assets.srcDir(lizenzVerzeichnis.get())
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

tasks.named("preBuild") {
    dependsOn(kopiereLizenzen)
}
