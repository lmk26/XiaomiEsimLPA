import java.util.Properties

plugins {
    id("com.android.application")
}

val keyFile = rootProject.file("signing/remote.p12")
val passwordFile = rootProject.file("signing/password")
val hasKey = keyFile.isFile && passwordFile.isFile
val versions = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}

android {
    namespace = "local.esim.remote"
    compileSdk = 34
    defaultConfig {
        applicationId = "local.esim.remote"
        minSdk = 33
        targetSdk = 33
        versionCode = versions.getProperty("appVersionCode").toInt()
        versionName = versions.getProperty("appVersion")
    }
    sourceSets["main"].java.directories.add("../../zygisk/shared")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    if (hasKey) {
        signingConfigs.create("remote") {
            storeFile = keyFile
            storePassword = providers.fileContents(rootProject.layout.projectDirectory.file("signing/password")).asText.get().trim()
            keyAlias = "remote"
            keyPassword = storePassword
        }
        buildTypes["release"].signingConfig = signingConfigs.getByName("remote")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
