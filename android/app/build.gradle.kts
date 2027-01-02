plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cat.cellodrone.proves"
    compileSdk = 35

    defaultConfig {
        applicationId = "cat.cellodrone.proves"
        minSdk = 29
        targetSdk = 35
        versionCode = 85
        versionName = "5.4"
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
    implementation("com.google.zxing:core:3.5.3")   // QR de la targeta del repte (només codifica)
    testImplementation("junit:junit:4.13.2")
    if (project.hasProperty("captures")) testImplementation("org.robolectric:robolectric:4.14.1")
    else testImplementation("org.json:json:20240303")   // org.json real per a les proves unitàries
}

tasks.withType<Test>().configureEach {
    System.getenv("CELLODRONE_REFERENCE")?.let { systemProperty("cellodrone.reference", it) }
    if (project.hasProperty("captures")) {
        systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        maxHeapSize = "2g"
    }
    testLogging { showStandardStreams = true }
}
