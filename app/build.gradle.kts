plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}

android {
    namespace = "com.ionicbyte.ibancalculator"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.ionicbyte.ibancalculator"
        minSdk = 24
        targetSdk = 36
        versionCode = 8
        versionName = "4.1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.activity)
    implementation(libs.lifecycle)
    implementation(libs.viewmodel)
    implementation(libs.material)
    implementation(libs.ads)
    implementation(libs.ump)
    implementation("com.android.billingclient:billing:9.2.1")
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.bom))
    androidTestImplementation(libs.uiTest)
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.androidJunit)
}



// WorkManager loads this Room database reflectively before MainActivity starts.
// Debug tests bypass R8, so check the release shrinker's keep report too.
val verifyWorkDatabaseConstructor by tasks.registering {
    dependsOn("minifyReleaseWithR8")
    val seeds = layout.buildDirectory.file("outputs/mapping/release/seeds.txt")
    inputs.file(seeds)
    doLast {
        val constructor = "androidx.work.impl.WorkDatabase_Impl: WorkDatabase_Impl()"
        check(seeds.get().asFile.useLines { lines -> lines.any { it.trim() == constructor } }) {
            "R8 did not report keeping the WorkManager database constructor. Check proguard-rules.pro and test a minified cold start."
        }
    }
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    dependsOn(verifyWorkDatabaseConstructor)
}
