plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Nocte's version, one for both editions (native/tools/release.py publishes it as the GitHub release vX.Y.Z, and each TV's
// updater compares it, update/Updater.kt): X.Y.Z, each part 0 to 999, and its code X·1 000 000 + Y·1 000 + Z, so the code
// rises with the name. Raised by hand before a version goes to the household's TV to be validated, never lowered.
// -Pnocte.version=X.Y.Z builds another, for the updater's tests on the emulator (spike.md: Nocte, updates through GitHub)
val nocteVersion: String = providers.gradleProperty("nocte.version").orNull ?: "0.8.1"
val nocteVersionCode: Int = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})""").matchEntire(nocteVersion)?.destructured
    ?.let { (major, minor, patch) -> major.toInt() * 1_000_000 + minor.toInt() * 1_000 + patch.toInt() }
    ?.takeIf { it > 0 }
    ?: throw GradleException("Nocte's version is X.Y.Z, each part 0 to 999, not all zero: $nocteVersion")

/**
 * The household's .env (git-ignored, never in the repo): the release key's place and passwords, and the releases'
 * repository. gradle.ps1 names it (NOCTE_ENV_FILE); else this checkout's, or, in a worktree (its .git a file that names the
 * main checkout's), the main checkout's. Nothing of it is printed.
 */
fun nocteEnvFile(): File? {
    System.getenv("NOCTE_ENV_FILE")?.takeIf { it.isNotBlank() }?.let { named -> return File(named).takeIf { it.isFile } }
    val repo = rootProject.rootDir.parentFile
    File(repo, ".env").takeIf { it.isFile }?.let { return it }
    val git = File(repo, ".git").takeIf { it.isFile } ?: return null
    // "gitdir: <main checkout>/.git/worktrees/<name>"
    val gitdir = File(git.readText().trim().removePrefix("gitdir:").trim())
    return gitdir.parentFile?.parentFile?.parentFile?.let { File(it, ".env") }?.takeIf { it.isFile }
}

val nocteEnv: Map<String, String> = nocteEnvFile()?.readLines().orEmpty()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
    .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

/** A value of the environment or of the .env, null when empty. */
fun nocteValue(name: String): String? = (System.getenv(name) ?: nocteEnv[name])?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Where the updater reads the latest release (update/Updater.kt): NOCTE_RELEASES_REPO, owner/Nocte. The owner is the
 * user's own login, private: it reaches the build's BuildConfig alone, never the repo's source. Without it the updater
 * stays off.
 */
val releasesRepo: String = nocteValue("NOCTE_RELEASES_REPO")?.takeIf { Regex("[A-Za-z0-9-]+/[A-Za-z0-9._-]+").matches(it) } ?: ""

/**
 * Nocte's release key (CLAUDE.md, Workflow), made once on 29 December 2026 outside any repo and the same for ever: every
 * TV's updates must carry the key the installed app carries. Its four values from the .env; null without them.
 */
val releaseKey: List<String>? = listOf("NOCTE_KEYSTORE", "NOCTE_KEYSTORE_PASSWORD", "NOCTE_KEY_ALIAS", "NOCTE_KEY_PASSWORD")
    .map { nocteValue(it) }
    .takeIf { values -> values.all { it != null } && File(values[0]!!).isFile }
    ?.map { it!! }

if (releaseKey == null && gradle.startParameter.taskNames.any { "release" in it.lowercase() || "plain" in it.lowercase() }) {
    logger.warn("Nocte: no release key in the .env (NOCTE_KEYSTORE and its passwords): the release builds are signed " +
        "with the computer's debug key, which no updated TV accepts (native/tools/release.py refuses them)")
}

android {
    namespace = "com.nocte.tv"
    // Coil 3.6 asks for 37 and Compose 1.13 for 37.1 (the portable SDK has platforms/android-37.2)
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        // Nocte (Vesper until 29 December 2026): the shared edition's id; NocteOS, the household's, has its own (os,
        // below). Both share the namespace, com.nocte.tv. The household's TV keeps the app it runs until its supervised
        // move to NocteOS, which installs beside it
        applicationId = "com.nocte.tv"
        // NocteOS's: it runs on one TV, the household's Streamer, which has Android 14. The shared Nocte's is its own (plus,
        // below)
        minSdk = 31
        targetSdk = 36
        versionCode = nocteVersionCode
        versionName = nocteVersion
        buildConfigField("String", "RELEASES_REPO", "\"$releasesRepo\"")
    }

    signingConfigs {
        if (releaseKey != null) create("nocte") {
            storeFile = file(releaseKey[0])
            storePassword = releaseKey[1]
            keyAlias = releaseKey[2]
            keyPassword = releaseKey[3]
        }
    }

    /**
     * The release builds' key: Nocte's own for Nocte's own ids alone (com.nocte.os, com.nocte.tv), so no other app of this
     * code ever carries it; else, or without it in the .env, the computer's debug key. The build type leaves it to the
     * flavours (a build type's key would win over theirs); debug builds keep the debug key.
     */
    fun releaseSigning(id: String) =
        if (releaseKey != null && id.startsWith("com.nocte.")) signingConfigs.getByName("nocte") else signingConfigs.getByName("debug")

    // Two editions of one codebase (Edition.kt; docs/spike.md, the shared Nocte): every part an edition lacks is gated
    // on Edition's switches, constants (BuildConfig.OS, BuildConfig.PLUS) that R8 folds, leaving that part out of it. A
    // third, Jellyfin and Juegos alone, retired on 29 December 2026: the shared Nocte with its sources switched off
    // takes its place
    flavorDimensions += "edition"
    productFlavors {
        // NocteOS: the household's Streamer, its home and its whole TV (Cast's keeper, the apps, the services, music).
        // The Streamer's userland is 32-bit: libass and FFmpeg ship only their armeabi-v7a copies
        create("os") {
            dimension = "edition"
            isDefault = true
            applicationId = "com.nocte.os"
            signingConfig = releaseSigning("com.nocte.os")
            buildConfigField("boolean", "OS", "true")
            buildConfigField("boolean", "PLUS", "false")
            ndk {
                abiFilters += listOf("armeabi-v7a")
            }
            // Its own adb's library, kept whole (apps/AdbTls.kt)
            proguardFiles("proguard-os.pro")
        }
        // The shared Nocte: everything of NocteOS on another Android TV but what NocteOS has as that TV's home or by the
        // computer's grants: an app beside its own launcher (src/plus/AndroidManifest.xml takes out what it lacks), with
        // Música, Directo, the services and the TV's apps. Its TV is unknown: both ARM ABIs, a 64-bit one loading 64-bit
        // cores (games/Cores.kt)
        create("plus") {
            dimension = "edition"
            // Its TV's Android is unknown too: Android 9 on, the oldest the shared Nocte was run on (31 December 2026,
            // docs/spike.md, the shared Nocte: what an older Android leaves out). No library asks for more than 24, so
            // nothing is overridden. Android 8 would want its own ways round (Typeface's weights, the installed app's
            // signers, its long version code) and an image of its own to be seen on
            minSdk = 28
            signingConfig = releaseSigning("com.nocte.tv")
            // Compose's work for a screen reader, only while one reads (system/ScreenReaders.kt)
            proguardFiles("proguard-plus.pro")
            buildConfigField("boolean", "OS", "false")
            buildConfigField("boolean", "PLUS", "true")
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a")
                // Android 9's emulator image runs no ARM code: -Pnocte.x86 adds its ABI for that test alone, never for an
                // APK that is published (native/tools/release.py refuses one)
                if (providers.gradleProperty("nocte.x86").isPresent) abiFilters += "x86"
            }
        }
    }

    buildTypes {
        release {
            // What the TV measures: R8 as the real app would ship, not debuggable
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Installed from the computer over adb, and published as a GitHub release once the household validated it:
            // the flavour's key, Nocte's release key (releaseSigning)
            signingConfig = null
        }
        // The same without R8: nothing on the PC can run the app, so a minified build that misbehaves
        // on the TV has this one to fall back on (tools/tvspike.py install --variant plain)
        create("plain") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        // NewPipe Extractor (youtube/) calls Java APIs newer than Android 12's (Stream.toList, java.nio's files): its
        // README asks for the desugared library with nio below minSdk 33
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Does the shared Nocte ask an old Android for what it has not? `gradle.ps1 lintPlusDebug -Pnocte.api` runs those
    // checks alone, against its minSdk (docs/spike.md, the shared Nocte)
    if (providers.gradleProperty("nocte.api").isPresent) lint {
        checkOnly += listOf("NewApi", "InlinedApi", "UnusedAttribute", "OldTargetApi", "ObsoleteSdkInt", "MissingPermission", "UnspecifiedRegisterReceiverFlag")
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // The screenshots (src/test/.../shots, -Pshots) draw with the app's own fonts, strings and drawables;
        // the other tests need none, and go without them as before
        unitTests.isIncludeAndroidResources = providers.gradleProperty("shots").isPresent
    }

    packaging {
        resources {
            excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/OSGI-INF/MANIFEST.MF")
        }
    }
}

dependencies {
    // Versions as jellyfin-androidtv ships them together (December 2026): Media3 1.11.1 with
    // Jellyfin's FFmpeg decoder 1.9.0+1 and libass's ass-media 0.5.1. The SDK is 1.9.4, the first
    // made for the server's API 12.4.0.
    val media3 = "1.11.1"
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.tv:tv-material:1.1.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")

    implementation("org.jellyfin.sdk:jellyfin-core:1.9.4")
    // The SDK's own logging, named so NocteApp can turn it off in a release build (the SDK brings it at run time only)
    implementation("io.github.oshai:kotlin-logging:8.0.4")

    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    // Live TV's risk check: Pluto TV's stitched HLS (the coordinator's addition, 7 December 2026)
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    // The household's IPTV lists (live/Iptv.kt, roadmap.md step 3): a list's channel may come by DASH, Media3's own module
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1")
    implementation("io.github.peerless2012:ass-media:0.5.1")
    // ass-media's own types (AssRender, AssTrack) at compile time, not only at run time
    implementation("io.github.peerless2012:ass-kt:0.5.1")
    // Juegos: libretro's cores played inside Nocte (native/docs/retroarch.md's recommendation), with Lemuroid's front end.
    // GPL-3.0, as the cores it loads: Nocte is the household's own sideloaded build, never published
    implementation("com.github.Swordfish90:LibretroDroid:0.14.0")
    // A game sent from the phone as a .7z or .zip, opened on the TV (games/Unpack.kt): the household's own PS1 games come
    // as .7z (12 December 2026), which no core reads. Commons Compress 1.28.0 (Apache-2.0) reads 7z, XZ for Java 1.12
    // (BSD Zero Clause) its LZMA and LZMA2; java.util.zip the zips
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.tukaani:xz:1.12")
    // Nocte's own adb connection to the TV it runs on (apps/SelfAdb.kt): Cast's credentials back after a reboot
    // without Google TV (docs/launcher.md). mobile.dev's dadb 2.0.0 (June 2026), Apache-2.0, pure JVM: okio and the
    // Kotlin stdlib, no adb binary, no adb server; it logs nothing unless DADB_LOGGING=true is in the environment
    implementation("dev.mobile:dadb:2.0.0")
    // The same key over wireless debugging when the legacy port is gone after a reboot (apps/AdbTls.kt, docs/launcher.md):
    // ADB's pairing (SPAKE2 over TLS 1.3 and its RFC 5705 exporter) and its TLS connection. libadb-android 3.1.1 (JitPack),
    // App Manager's adb library: GPL-3.0-or-later OR Apache-2.0; its SPAKE2 (spake2-android 2.2.1, LGPL-3.0) BoringSSL's,
    // a 29 KB native library on armeabi-v7a; its HKDF and AES-GCM from BouncyCastle (MIT). Google's Conscrypt as a provider
    // of its own for that connection alone (never installed as the app's default): the exporter pairing needs, without
    // reaching the platform's hidden Conscrypt class. With them the release APK grew by 2.0 MB (Conscrypt's 1.8 MB library)
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    // Found by name alone, never named in Nocte's code: NocteOS's, as its adb is (the shared Nocte has no adb of its own)
    "osImplementation"("org.conscrypt:conscrypt-android:2.10.0")
    // The self-signed certificate around Nocte's adb key that the TLS connection presents (BouncyCastle's PKIX, MIT),
    // the version libadb-android's own BouncyCastle has
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")

    // YouTube inside Nocte (youtube/, trailer/, music/; the household's choice of 8 December 2026): NewPipe Extractor
    // turns a video's id into its streams (GPL-3.0, NewPipe's own library, the most maintained of its kind: v0.27.1 of
    // 10 November 2026 asks YouTube as its visionOS app does, no poToken). Music plays in a MediaSessionService.
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.27.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
    implementation("androidx.media3:media3-session:$media3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")

    // Seeing Nocte on the PC (docs/pc-shots.md): the app's own composables drawn on the JVM by Robolectric's
    // native graphics, with invented titles and painted pictures, captured to PNGs by Roborazzi
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.81.0")
}

// The shared Nocte has no adb of its own (Edition.HOME): libadb-android's SPAKE2, which R8 leaves unreached there, packs no
// library
androidComponents {
    onVariants(selector().withFlavor("edition" to "plus")) { variant ->
        variant.packaging.jniLibs.excludes.add("**/libspake2.so")
    }
}

// The household's one command (CLAUDE.md: gradle.ps1 testDebugUnitTest assembleRelease) tests every edition: AGP names
// each flavor's tests apart (testOsDebugUnitTest, testPlusDebugUnitTest) and makes no task of the build type's alone
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs both editions' JVM tests, NocteOS's and the shared Nocte's."
    dependsOn("testOsDebugUnitTest", "testPlusDebugUnitTest")
}

// The screenshots render whole screens (seconds each): only `-Pshots` runs them, and then only them
// (tools/shots.py, docs/pc-shots.md). Their PNGs go to native/captures/shots, which git ignores; the shared Nocte's
// (testPlusDebugUnitTest, Edition.kt) to native/captures/shots-plus.
// -Pshots.only=inicio,serie picks the suite's screens; -Pshots.screen=<name> with -Pshots.keys="down right*3"
// plays those keys on one screen instead; -Pshots.themes (mono, ember,mono or all) and .settle reach the tests as they are.
// -Pshots.cost with .screen and .keys times what composing costs after each key, piece by piece (shots/PaneCost.kt);
// with .trace=125 it follows the motion frame by frame instead, a key every 125 ms.
// -Pshots.walk=inicio walks its rows faster than they move and checks where the focus lands (shots/FocusWalk.kt).
// -Pshots.cold=1 opens each screen as after a cold start: no page shade baked yet (ShotTest's Options.cold).
val shots = providers.gradleProperty("shots").isPresent
val shotCost = providers.gradleProperty("shots.cost").isPresent
val shotsDir = rootProject.layout.projectDirectory.dir("captures/shots").asFile.absolutePath
val shotsPlusDir = rootProject.layout.projectDirectory.dir("captures/shots-plus").asFile.absolutePath
val shotOptions = listOf("themes", "settle", "screen", "keys", "cold", "trace", "walk")
    .associateWith { providers.gradleProperty("shots.$it").orNull }.filterValues { it != null }
val shotScreens = providers.gradleProperty("shots.only").orNull?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
tasks.withType<Test>().configureEach {
    if (shots) {
        filter {
            when {
                "walk" in shotOptions -> includeTestsMatching("com.nocte.tv.shots.FocusWalk")
                shotCost -> includeTestsMatching("com.nocte.tv.shots.PaneCost")
                "screen" in shotOptions -> includeTestsMatching("com.nocte.tv.shots.Keys")
                shotScreens != null -> shotScreens.forEach { includeTestsMatching("com.nocte.tv.shots.Suite.$it") }
                else -> includeTestsMatching("com.nocte.tv.shots.Suite")
            }
        }
        systemProperty("nocte.shots.dir", if (name.startsWith("testPlus")) shotsPlusDir else shotsDir)
        shotOptions.forEach { (name, value) -> systemProperty("nocte.shots.$name", value!!) }
        systemProperty("roborazzi.test.record", "true")
        // RenderNode-based drawing (Compose's graphics layers), as the device draws
        systemProperty("robolectric.pixelCopyRenderMode", "hardware")
        maxHeapSize = "3g"
        testLogging { events("passed", "failed"); showStandardStreams = true }
        outputs.upToDateWhen { false }
    } else {
        exclude("com/nocte/tv/shots/**")
    }
}
