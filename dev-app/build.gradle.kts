plugins { id("com.android.application") version "9.1.0" }

abstract class SharedExtensionSources : DefaultTask() {
    @get:InputDirectory abstract val inputDirectory: DirectoryProperty
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction fun sync() {
        files.sync {
            from(inputDirectory)
            // Every capability reports installed, so new patches appear here without a separate stub.
            filesMatching("app/spicetify/extension/spotify/settings/InstalledPatches.java") {
                filter { line -> line.replace("return false;", "return true;") }
            }
            into(outputDirectory)
        }
    }
}
val sharedSources = tasks.register<SharedExtensionSources>("sharedSources") {
    inputDirectory.set(layout.projectDirectory.dir("../extensions/extension/src/main/java"))
    outputDirectory.set(layout.buildDirectory.dir("generated/extension"))
}

abstract class SharedExtensionTests : DefaultTask() {
    @get:InputDirectory abstract val inputDirectory: DirectoryProperty
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction fun sync() {
        files.sync {
            from(inputDirectory)
            include(
                "app/spicetify/extension/spotify/addons/BackupRecoveryTest.java",
                "app/spicetify/extension/spotify/addons/InstalledDraftSessionTest.java",
                "app/spicetify/extension/spotify/addons/NetworkResourceTest.java",
                "app/spicetify/extension/spotify/addons/PermissionDependencyTest.java",
                "app/spicetify/extension/spotify/settings/CatalogActionsTest.java",
                "app/spicetify/extension/spotify/settings/AddonInstalledSearchTest.java",
                "app/spicetify/extension/spotify/extensions/UiSlotMountTest.java",
                "app/spicetify/extension/spotify/extensions/NativeComposeSlotStyleTest.java",
                "app/spicetify/extension/spotify/addons/UiSlotContributionTest.java",
                "app/spicetify/extension/spotify/extensions/NativeLyricsTest.java",
                "app/spicetify/extension/spotify/extensions/NativeComponentSlotTest.java",
            )
            into(outputDirectory)
        }
    }
}
val sharedTests = tasks.register<SharedExtensionTests>("sharedTests") {
    inputDirectory.set(layout.projectDirectory.dir("../extensions/extension/src/test/java"))
    outputDirectory.set(layout.buildDirectory.dir("generated/extensionTests"))
}

val qaInstance = providers.gradleProperty("loaderQa").orNull
val qaOffline = providers.gradleProperty("loaderQaOffline").orNull
require(qaOffline == null || (qaOffline == "true" && qaInstance != null)) {
    "loaderQaOffline=true requires a separate loaderQa instance"
}
require(qaInstance == null || qaInstance.matches(Regex("[a-z][a-z0-9]{0,23}"))) {
    "loaderQa must be a lowercase identifier of one to 24 letters or digits"
}

android {
    namespace = "app.spicetify.development"
    compileSdk = 36
    defaultConfig {
        applicationId = if (qaInstance == null) "app.spicetify.development" else "app.spicetify.development.qa.$qaInstance"
        manifestPlaceholders["loaderDevLabel"] = if (qaInstance == null) "Spicetify Development" else "Spicetify QA ($qaInstance)"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "development"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Never take network permission from the default development app or Spotify.
    if (qaOffline == "true") {
        sourceSets.getByName("debug").manifest.srcFile("src/qaOffline/AndroidManifest.xml")
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(sharedSources) { it.outputDirectory }
        variant.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.sources?.java?.addGeneratedSourceDirectory(sharedTests) { it.outputDirectory }
    }
}

dependencies {
    implementation("androidx.javascriptengine:javascriptengine:1.0.0")
    implementation("io.reactivex.rxjava3:rxjava:3.1.10")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
}

// Canonical Maven Central host for Robolectric's separately resolved Android test jars.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}
