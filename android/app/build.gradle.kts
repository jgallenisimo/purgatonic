plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cat.cellodrone.proves"
    compileSdk = 35

    packaging { jniLibs.useLegacyPackaging = true }   // .so comprimides: APK més petit
    defaultConfig {
        ndk { abiFilters += listOf("arm64-v8a") }   // mòbils Android reals (veu: libvosk)
        applicationId = "cat.cellodrone.proves"
        minSdk = 29
        targetSdk = 35
        versionCode = 24
        versionName = "2.4"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Ús personal: se signa amb la clau de depuració per poder instal·lar-la directament.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // Captures de pantalla sense mòbil (Robolectric), només amb -Pcaptures: gradle -Pcaptures testReleaseUnitTest
    if (project.hasProperty("captures")) {
        sourceSets["test"].java.srcDir("src/captures/java")
        testOptions.unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation("com.alphacephei:vosk-android:0.3.75") { exclude(group = "net.java.dev.jna") }   // veu dins el mòbil
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    testImplementation("junit:junit:4.13.2")
    if (project.hasProperty("captures")) testImplementation("org.robolectric:robolectric:4.14.1")
    else testImplementation("org.json:json:20240303")   // org.json real per a les proves unitàries
}

tasks.withType<Test>().configureEach {
    System.getenv("CELLODRONE_REFERENCE")?.let { systemProperty("cellodrone.reference", it) }
    testLogging { showStandardStreams = true }
}
