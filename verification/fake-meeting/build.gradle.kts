plugins { id("com.android.application") }

android {
    namespace = "com.hiromishikata.meetingvoiceinput.fakemeeting"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.hiromishikata.meetingvoiceinput.fakemeeting"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    lint { abortOnError = true }
}

dependencies {
    implementation("androidx.annotation:annotation:1.11.0")
    testImplementation("junit:junit:4.13.2")
}
