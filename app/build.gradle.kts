import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.hkym1677.smoothmotion.player"
    compileSdk = 36

    defaultConfig {
        // This app is published by hkym1677, not by the upstream library
        // author. Using the upstream's reverse-domain here would show their
        // identity as the app's package owner on every device it is installed
        // on, and would collide if upstream ever ships an app module too.
        applicationId = "io.github.hkym1677.smoothmotion.player"
        minSdk = 24
        targetSdk = 36
        // Version the app on its own schedule. Tying versionName to the
        // library's version meant our own changes never bumped it, and a
        // released build could not be updated over the top.
        versionCode = 1
        versionName = "0.1.0"
    }

    // Single Activity + ViewBinding; no Compose, no Hilt (docs/TRAPS.md keeps
    // the surface small so the runtime traps stay visible).
    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        // The toolchain and Media3 are pinned on purpose to what the library is
        // tested against (see gradle/libs.versions.toml and docs/TRAPS.md,
        // "Media3 version"). Upstream ci.yml runs ./gradlew check, so without
        // this the version-currency warnings would fail the whole build.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // Do not fail on lint findings we have not triaged yet; the device is
        // what decides. Remove once :app has its own lint baseline.
        warningsAsErrors = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    // Local module dependency: the whole point of building in this fork is to
    // skip JitPack. smoothmotion-ui brings smoothmotion-media3, media3-ui.
    implementation(project(":smoothmotion-ui"))
    implementation(libs.androidx.activity)
}
