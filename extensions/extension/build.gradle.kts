extension {
    name = "extensions/spotify.mpe"
}

android {
    namespace = "app.spicetify.extension.spotify"
    defaultConfig.minSdk = 26
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation("androidx.javascriptengine:javascriptengine:1.0.0")
    compileOnly("io.reactivex.rxjava3:rxjava:3.1.10")
    testImplementation("io.reactivex.rxjava3:rxjava:3.1.10")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
}
