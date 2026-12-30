plugins {
    id("com.android.application") version "9.5.3"
}

android {
    namespace = "de.therightstuff.monostrip"
    compileSdk = 37
    defaultConfig {
        applicationId = "de.therightstuff.monostrip"
        minSdk = 35
        targetSdk = 35
        val run = providers.gradleProperty("ciRunNumber").orNull?.toInt()
        require(run == null || run > 0)
        versionCode = if (run == null) 13 else Math.addExact(1000, run)
        versionName = if (run == null) "0.13" else "0.$run.0"
    }
    signingConfigs {
        getByName("debug") {
            val legacyKey = rootProject.file("debug.jks")
            if (legacyKey.isFile) {
                storeFile = legacyKey
                keyAlias = "debug"
                storePassword = "android"
                keyPassword = "android"
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "r8.pro")
        }
        for (variant in listOf("overlay", "publisher")) {
            create(variant) {
                initWith(getByName("debug"))
                applicationIdSuffix = ".$variant"
            }
        }
        create("theme") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".themetest"
        }
    }
    // The standalone theme harness must not register the app's services or provider.
    sourceSets {
        getByName("debug").manifest.srcFile("AndroidManifest.xml")
        getByName("release").manifest.srcFile("AndroidManifest.xml")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    debugImplementation("dev.rikka.shizuku:provider:13.1.5")
    releaseImplementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
}

tasks.register<JavaExec>("replayLockPolicy") {
    val tests = tasks.named<Test>("testDebugUnitTest")
    classpath = tests.get().classpath
    mainClass.set("de.therightstuff.monostrip.Replay")
    args(rootProject.file("build/tla/policy.dump"))
}
