plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.miroslavfitness.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.miroslavfitness.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.1.11"
    }
    val releaseStore = System.getenv("MIROSLAV_KEYSTORE_FILE")
    val releasePassword = System.getenv("MIROSLAV_KEYSTORE_PASSWORD")
    signingConfigs {
        if (!releaseStore.isNullOrBlank() && !releasePassword.isNullOrBlank()) {
            create("production") {
                storeFile = file(releaseStore)
                storeType = "PKCS12"
                storePassword = releasePassword
                keyAlias = "miroslav-release"
                keyPassword = releasePassword
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfigs.findByName("production")?.let { signingConfig = it }
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/workoutAssets"))
}
val syncWorkoutAssets by tasks.registering(Sync::class) {
    from(rootProject.file("program.json"))
    from(rootProject.file("assets")) { into("assets") }
    from(rootProject.file("reference")) { into("reference") }
    into(layout.buildDirectory.dir("generated/workoutAssets"))
}
tasks.named("preBuild") { dependsOn(syncWorkoutAssets) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")
    testImplementation("junit:junit:4.13.2")
}
