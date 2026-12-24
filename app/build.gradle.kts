plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The release package is signed with a key the build keeps in its secrets.
// Without one the build still runs and produces an unsigned package, so a
// fork can build the app without the maintainer's key.
val releaseStorePath = System.getenv("GSROOT_KEYSTORE")
val releaseStoreFile: File? = releaseStorePath?.let { file(it) }

android {
    namespace = "com.gongshui.timerrootassistant"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.gongshui.timerrootassistant"
        minSdk = 31
        targetSdk = 35
        versionCode = 32
        versionName = "0.9.2"
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = System.getenv("GSROOT_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("GSROOT_KEY_ALIAS")
                keyPassword = System.getenv("GSROOT_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            // The debug package carries the whole Compose and Glasmio runtime
            // and every symbol font; the release package is shrunk, signed and
            // a fraction of the size.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (releaseStoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    sourceSets.getByName("main").jniLibs.srcDir(
        layout.buildDirectory.dir("generated/shizuku-jniLibs").get().asFile
    )
    packaging {
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
    buildFeatures { compose = true }
    androidResources {
        ignoreAssetsPattern = "*.sfc"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

val copyShizukuStarter by tasks.registering(Copy::class) {
    val starterOutput = layout.projectDirectory.file(
        "../adbpairing/build/intermediates/cmake/debug/obj/arm64-v8a/libshizuku.so"
    )
    dependsOn(":adbpairing:externalNativeBuildDebug")
    from(starterOutput)
    into(layout.buildDirectory.dir("generated/shizuku-jniLibs/arm64-v8a"))
    doFirst {
        check(starterOutput.asFile.isFile) {
            "Shizuku starter executable was not produced by the native build"
        }
    }
}

tasks.matching { it.name == "mergeDebugJniLibFolders" }.configureEach {
    dependsOn(copyShizukuStarter)
}

// The release package needs the same starter.  The starter is a native
// helper that the app launches by name; it does not depend on the build type
// of the Kotlin code around it, so one build of it serves both packages.
tasks.matching { it.name == "mergeReleaseJniLibFolders" }.configureEach {
    dependsOn(copyShizukuStarter)
}

// Glasmio packages a catalogue of SF Symbol fonts that this app never
// renders; they are seventy megabytes of payload. Drop them once the asset
// merge has produced them.
val dropUnusedSymbolFonts by tasks.registering {
    val intermediates = layout.buildDirectory.dir("intermediates")
    doLast {
        val root = intermediates.get().asFile
        if (!root.exists()) return@doLast
        root.walkTopDown()
            .filter { it.isDirectory && it.name == "sfcompose" }
            .forEach { it.deleteRecursively() }
    }
}
tasks.matching { it.name == "mergeDebugAssets" || it.name == "mergeReleaseAssets" }.configureEach {
    finalizedBy(dropUnusedSymbolFonts)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.16.0")

    // Liquid glass UI framework. The symbol catalogue is pulled in by
    // glasmio-glass, but GsRoot draws its own vectors, so the 75 MB of
    // packaged symbol fonts are dropped from the asset merge.
    implementation("io.github.neoruaa.glasmio:glasmio-core:0.1.6")
    implementation("io.github.neoruaa.glasmio:glasmio-glass:0.1.6")
    implementation("io.github.neoruaa.glasmio:glasmio-ui:0.1.6")
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.6")

    implementation(project(":api"))
    implementation(project(":provider"))
    implementation(project(":server"))
    implementation(project(":adbpairing"))

    // JVM unit tests for the pure catalogue / shell logic.  They run without a
    // device: gradle :app:testDebugUnitTest.
    testImplementation("junit:junit:4.13.2")
}
