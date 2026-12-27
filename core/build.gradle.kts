import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("replayDrive") {
    group = "verification"
    description = "Spielt eine aufgezeichnete Fahrt ab: -Pfahrt=ablage/fahrten/….csv, Ergebnis in core/build/fahrt.csv; -PnurGps ohne Beschleunigung."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("info.meuse24.fakemotor.core.ReplayDriveKt")
    args(rootProject.file(providers.gradleProperty("fahrt").getOrElse("")).path)
    args(layout.buildDirectory.file("fahrt.csv").get().asFile.path)
    args(providers.gradleProperty("nurGps").isPresent.toString())
}

tasks.register<JavaExec>("renderWav") {
    group = "verification"
    description = "Schreibt Hörproben nach core/build/wav."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("info.meuse24.fakemotor.core.RenderWavKt")
    args(layout.buildDirectory.dir("wav").get().asFile.path)
}
