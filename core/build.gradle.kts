import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

val exerciseSource = layout.projectDirectory.dir("../tools/exercise-source")
val appAssets = layout.projectDirectory.dir("../app/src/main/assets")

tasks.register<JavaExec>("generateExerciseLibrary") {
    group = "build"
    description = "Writes the app's exercises.json from tools/exercise-source."
    val asset = appAssets.file("exercises.json")
    inputs.dir(exerciseSource)
    outputs.file(asset)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.example.reel_reps.core.library.GenerateLibraryKt"
    args(exerciseSource.asFile.path, asset.asFile.path)
}

// LibraryAssetTest and RosterTest read these, so a changed asset has to rerun the tests.
tasks.test {
    inputs.files(appAssets.file("exercises.json"), appAssets.file("hevy_aliases.json"))
        .withPropertyName("exerciseAssets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(appAssets.dir("roster"))
        .withPropertyName("rosterAssets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
