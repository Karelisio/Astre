plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.karelisio.astre"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    // AGP téléchargerait sinon sa version par défaut (36).
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.karelisio.astre"
        minSdk = 33
        targetSdk = 37
        versionName = providers.fileContents(rootProject.layout.projectDirectory.file("VERSION")).asText.get().trim()
        require(Regex("""\d+\.\d+\.\d+""").matches(versionName!!)) { "VERSION doit être de la forme X.Y.Z" }
        versionCode = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toInt() ?: 1
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures.compose = true

    lint.abortOnError = true

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3)
            it.systemProperty(
                "robolectric.dependency.repo.url",
                providers.gradleProperty("robolectric.repo")
                    .getOrElse("https://maven-central.storage-download.googleapis.com/maven2"),
            )
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.systemProperty("roborazzi.test.record", "true")
            // Les heures affichées suivent le fuseau du téléphone.
            it.systemProperty("user.timezone", "Europe/Paris")
            it.outputs.dir(layout.buildDirectory.dir("captures"))
        }
    }
}

/** La section « Sources et licences » du README, lue telle quelle par l'écran « À propos ». */
abstract class SourcesTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val readme: RegularFileProperty

    @get:OutputDirectory
    abstract val folder: DirectoryProperty

    @TaskAction
    fun copy() {
        val section = readme.get().asFile.readText().substringAfter("\n## Sources et licences\n", "").substringBefore("\n## ")
        require(section.isNotBlank()) { "Le README n'a plus de section « Sources et licences »" }
        folder.get().file("sources.md").asFile.writeText(section)
    }
}

val sources = tasks.register<SourcesTask>("sources") { readme = rootProject.layout.projectDirectory.file("README.md") }
androidComponents.onVariants { it.sources.assets?.addGeneratedSourceDirectory(sources, SourcesTask::folder) }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.work)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.compose)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
