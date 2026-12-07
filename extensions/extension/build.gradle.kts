extension {
    name = "extensions/spotify.mpe"
}

android {
    namespace = "app.spicetify.extension.spotify"
    defaultConfig.minSdk = 24
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation("androidx.javascriptengine:javascriptengine:1.0.0")
    compileOnly("io.reactivex.rxjava3:rxjava:3.1.10")
    testImplementation("io.reactivex.rxjava3:rxjava:3.1.10")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
}

// Canonical Maven Central host for Robolectric's separately resolved Android test jars.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}
