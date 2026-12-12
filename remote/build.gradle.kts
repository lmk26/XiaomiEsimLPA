plugins {
    id("com.android.application") version "9.2.1" apply false
}

tasks.register<Zip>("packageRemoteModule") {
    val versions = java.util.Properties().apply {
        file("version.properties").inputStream().use { load(it) }
    }
    val moduleVersion = versions.getProperty("moduleVersion")
    val moduleCode = versions.getProperty("moduleVersionCode").toInt()
    val signedApk = layout.projectDirectory.file("app/build/outputs/apk/release/app-release.apk")
    val overlay = layout.projectDirectory.dir("../module")
    val signingReady = file("signing/remote.p12").isFile && file("signing/password").isFile
    group = "build"
    description = "Build the signed remote APK and the opt-in K40 Magisk ZIP"
    dependsOn(":app:assembleRelease")
    destinationDirectory.set(layout.projectDirectory.dir(".."))
    archiveFileName.set("XiaomiEsimLPA-$moduleVersion.zip")
    duplicatesStrategy = DuplicatesStrategy.FAIL
    inputs.property("signingReady", signingReady)
    inputs.property("moduleVersion", moduleVersion)
    inputs.property("moduleVersionCode", moduleCode)
    includeEmptyDirs = false
    from(overlay) {
        exclude("customize.sh")
        filesMatching("module.prop") {
            filter { line: String ->
                when {
                    line.startsWith("version=") -> "version=$moduleVersion"
                    line.startsWith("versionCode=") -> "versionCode=$moduleCode"
                    else -> line
                }
            }
        }
        filesMatching(listOf("*.prop", "*.sh", "**/*.xml", "**/update-binary", "**/updater-script")) {
            filter(mapOf("eol" to org.apache.tools.ant.filters.FixCrLfFilter.CrLf.newInstance("lf"),
                "fixlast" to false), org.apache.tools.ant.filters.FixCrLfFilter::class.java)
        }
    }
    from("magisk") {
        include("customize.sh", "system/product/etc/permissions/privapp-permissions-esimremote.xml")
    }
    from(signedApk) {
        into("system/product/priv-app/EsimRemote")
        rename { "EsimRemote.apk" }
    }
    doFirst {
        check(signingReady && signedApk.asFile.isFile) { "Missing release key or signed APK. Run remote/build.py." }
        check(overlay.file("zygisk/arm64-v8a.so").asFile.isFile) { "Missing K40 library" }
    }
}
