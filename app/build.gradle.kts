plugins {
    alias(libs.plugins.android.application)
    // kotlin-android NOT applied: AGP 9 enables built-in Kotlin by default and
    // KSP 2.3.x supports it. serialization + compose-compiler are language-level
    // Kotlin compiler plugins and still need explicit application.
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.fabledsword.roundtable"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fabledsword.roundtable"
        minSdk = 26
        targetSdk = 36
        // THREE values, injected by CI, and the split is the point: a label,
        // an ordering key and a channel.
        //
        //   versionName  a LABEL. `YYYY.MM.DD.HHMM` from the COMMIT, so a dev
        //                build and the main build of that same commit read
        //                identically — they are the same code, and printing two
        //                numbers for one thing is a lie the UI tells.
        //   versionCode  the ORDERING KEY, and the value Android itself compares
        //                to decide whether an install is an upgrade. Minutes
        //                since 2020 at BUILD time: it must only ever rise, and
        //                commit time goes DOWN when an older commit is rebuilt.
        //   channel      its own value. It used to be a `-dev` suffix inside the
        //                name, which was safe only because of two properties
        //                nothing at the call site advertised.
        //
        // A workstation build is none of these, and says so. It read "dev"
        // before, which is precisely the conflation being removed: a channel
        // name standing in for a version.
        val versionNameOverride =
            (project.findProperty("ROUNDTABLE_VERSION_NAME") as String?)?.takeIf { it.isNotBlank() }
        val versionCodeOverride =
            (project.findProperty("ROUNDTABLE_VERSION_CODE") as String?)?.toIntOrNull()
        val channelOverride =
            (project.findProperty("ROUNDTABLE_CHANNEL") as String?)?.takeIf { it.isNotBlank() }
        versionCode = versionCodeOverride ?: 1
        versionName = versionNameOverride ?: "local"
        // Blank means "cannot say", which readers must treat as ABSENT rather
        // than as a channel called "". buildConfigField has no way to express a
        // real null here without a platform-typed field, and one spelling of
        // unknown beats two.
        buildConfigField("String", "CHANNEL", "\"${channelOverride ?: ""}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        create("release") {
            val keystorePath: String? = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!keystorePath.isNullOrEmpty()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_STORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Fall back to the debug signing config when no release keystore is
            // provided, so a local `assembleRelease` still runs. Never on CI: a
            // debug-signed release cannot update over an installed one, so it
            // would reach every phone as an update that fails to install. The
            // guard is on the release tasks below, not here, because the CI lint
            // job configures this block too and builds no release.
            signingConfig =
                if (System.getenv("ANDROID_KEYSTORE_PATH").isNullOrEmpty()) {
                    signingConfigs.getByName("debug")
                } else {
                    signingConfigs.getByName("release")
                }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes +=
            setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
            )
    }
}

// Kotlin 2.x: the modern shape is the top-level kotlin { compilerOptions { } }
// block (kotlinOptions inside android {} is gone).
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Annotations on constructor params apply to both param AND generated
        // property/field — silences Kotlin 2.x @Inject deprecation warnings
        // (becomes the default in Kotlin 2.3, KT-73255).
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    config.setFrom(files("$rootDir/config/detekt.yml"))
    buildUponDefaultConfig = true
    parallel = true
}

// detekt 2.0 moved its task types to dev.detekt.gradle and flipped jvmTarget to
// the Property API. Pin to 17 to match compileOptions + kotlin.compilerOptions.
tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    jvmTarget.set("17")
}
tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
    jvmTarget.set("17")
}

// Schemas are exported and committed so a future version can be migrated
// properly rather than dropped. The cache itself is disposable — it can always
// be refetched — but the outbox is not, and that is the half that will
// eventually need a real migration.
//
// Top-level: `ksp {}` is its own extension, not part of `android {}`.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    // Custom Tabs for the native SSO handoff (opens the OIDC flow in the browser).
    implementation(libs.androidx.browser)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // ProcessLifecycleOwner: whether the app is in front of someone (chat/AppVisibility).
    implementation(libs.androidx.lifecycle.process)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.compose.ui.tooling.preview)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.nav.compose)
    implementation(libs.androidx.nav.compose)
    implementation(libs.androidx.datastore.preferences)

    // On-device message store: the read cache and the send outbox are one table
    // — an unsent message is a cached message with a state.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Networking foundation (used from the auth/feed increments onward).
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization.converter)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.datetime)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // Animated WebP. Coil does NOT decode animation without this — the file
    // loads, one frame draws, and it looks like the feature works.
    implementation(libs.coil.gif)

    // WebRTC (org.webrtc.*) prebuilt for full-mesh voice calls (P5) — Stream's
    // maintained fork on Maven Central, version-catalog-pinned so Renovate tracks it.
    implementation(libs.stream.webrtc)

    implementation(libs.timber)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(kotlin("test"))
    // Gradle 9 no longer auto-injects the JUnit Platform launcher; declare it so
    // useJUnitPlatform() can discover tests.
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test> { useJUnitPlatform() }

// A release build on CI must carry the release key (family idea 5103): fail the
// packaging task rather than quietly fall back to the debug signing config.
// Gitea Actions sets CI=true, as GitHub's runner does.
tasks.matching { it.name == "packageRelease" }.configureEach {
    doFirst {
        if (System.getenv("CI") == "true" && System.getenv("ANDROID_KEYSTORE_PATH").isNullOrEmpty()) {
            throw GradleException("Release build on CI without ANDROID_KEYSTORE_PATH: refusing to sign it with the debug key")
        }
    }
}
