plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val releaseSigningCredentialsFile = rootProject.file("release/signing-credentials.txt")
val releaseSigningValues = if (releaseSigningCredentialsFile.isFile) {
    releaseSigningCredentialsFile.readLines().mapNotNull { line ->
        val separator = line.indexOf(':')
        if (separator <= 0) null else line.substring(0, separator).trim() to line.substring(separator + 1).trim()
    }.toMap()
} else emptyMap()
val releaseSigningKeys = listOf("Alias", "Keystore file", "Keystore password", "Key password")
if (releaseSigningValues.isNotEmpty() && releaseSigningKeys.any { releaseSigningValues[it].isNullOrBlank() }) {
    throw GradleException("Local release signing credentials are incomplete.")
}
val releaseKeystore = releaseSigningValues["Keystore file"]?.let { path ->
    rootProject.file(path).takeIf { it.isFile } ?: rootProject.file("release/$path")
}
if (releaseSigningValues.isNotEmpty() && releaseKeystore?.isFile != true) {
    throw GradleException("Local release keystore file is missing.")
}

android {
    namespace = "org.hilalcalendar.app"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "org.hilalcalendar.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 7
        versionName = "1.2.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningValues.isNotEmpty()) {
            create("personalRelease") {
                storeFile = releaseKeystore
                storePassword = releaseSigningValues.getValue("Keystore password")
                keyAlias = releaseSigningValues.getValue("Alias")
                keyPassword = releaseSigningValues.getValue("Key password")
                storeType = "JKS"
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            if (releaseSigningValues.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("personalRelease")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
        resources.excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(project(":domain"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher.android)
    implementation(libs.pdfbox)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
