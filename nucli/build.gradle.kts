plugins { kotlin("multiplatform") version "2.1.21" }

kotlin {
    jvm()
    js(IR) {
        outputModuleName = "nucli"
        browser {
            webpackTask {
                mainOutputFileName = "nucli.js"
                output.library = "PurgatonicNucli"
                output.globalObject = "globalThis"      // també dins de l'AudioWorklet, on no hi ha window
                sourceMaps = false
            }
            testTask { enabled = false }
        }
        binaries.executable()
    }
    sourceSets {
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

/** Munta la web a punt per publicar: web/ + el nucli compilat, a build/lloc. */
tasks.register<Sync>("lloc") {
    from(rootDir.resolve("web"))
    from(tasks.named("jsBrowserProductionWebpack")) { include("nucli.js") }
    into(rootDir.resolve("build/lloc"))
}
