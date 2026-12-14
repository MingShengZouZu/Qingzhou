import java.util.Properties

plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.smbbrowser.plugin.office"
  compileSdk = 36

  defaultConfig {
    minSdk = 26
  }

  buildTypes {
    debug {
      enableUnitTestCoverage = true
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  testOptions {
    unitTests.all {
      it.jvmArgs("-Dfile.encoding=UTF-8")
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  compileOnly(project(":plugin-sdk"))
  testImplementation(project(":plugin-sdk"))
  testImplementation(libs.junit)
}

tasks.register("buildDexPlugin") {
  dependsOn("bundleLibRuntimeToJarRelease")
  doLast {
    val sdkPath = System.getenv("ANDROID_HOME")
      ?: rootProject.file("local.properties").takeIf { it.isFile }?.readLines()
        ?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter("sdk.dir=")?.replace("\\\\", "\\")?.replace("\\:", ":")
      ?: error("ANDROID_HOME not found")
    val sdkDir = file(sdkPath)
    val d8Jar = sdkDir.resolve("build-tools/36.0.0/lib/d8.jar").takeIf { it.isFile }
      ?: sdkDir.resolve("build-tools/35.0.0/lib/d8.jar")
    val javaExe = file(System.getProperty("java.home")).resolve("bin/java.exe").takeIf { it.isFile }
      ?: file(System.getProperty("java.home")).resolve("bin/java")
    val androidJar = sdkDir.resolve("platforms/android-36/android.jar")
    val classesJar = layout.buildDirectory.file("intermediates/runtime_library_classes_jar/release/bundleLibRuntimeToJarRelease/classes.jar").get().asFile
    val outDir = layout.buildDirectory.dir("outputs/plugin").get().asFile.apply { mkdirs() }
    val outJar = outDir.resolve("Qingzhou-plugin-office.dex.jar")
    if (outJar.exists()) outJar.delete()

    val pb = ProcessBuilder(
      javaExe.absolutePath,
      "-Xmx1024m",
      "-cp", d8Jar.absolutePath,
      "com.android.tools.r8.D8",
      "--release",
      "--min-api", "26",
      "--lib", androidJar.absolutePath,
      "--output", outJar.absolutePath,
      classesJar.absolutePath,
    ).redirectErrorStream(true)
    val proc = pb.start()
    val output = proc.inputStream.bufferedReader().readText()
    val code = proc.waitFor()
    if (output.isNotBlank()) println(output)
    if (code != 0) error("d8 failed with exit code $code")

    // Embed static plugin metadata manifest (allows host to identify plugin before DexClassLoader)
    val manifestDir = layout.buildDirectory.dir("tmp/plugin-manifest").get().asFile.apply { mkdirs() }
    val manifestFile = manifestDir.resolve("MANIFEST.MF")
    manifestFile.writeText(
      "Manifest-Version: 1.0\r\n" +
        "Qingzhou-Plugin-Id: office\r\n" +
        "Qingzhou-Plugin-Impl: com.smbbrowser.plugin.office.OfficePluginServiceImpl\r\n\r\n",
      Charsets.UTF_8,
    )
    val jarExe = file(System.getProperty("java.home")).resolve("bin/jar.exe").takeIf { it.isFile }
      ?: file(System.getProperty("java.home")).resolve("bin/jar")
    val jarProc = ProcessBuilder(jarExe.absolutePath, "ufm", outJar.absolutePath, manifestFile.absolutePath)
      .redirectErrorStream(true).start()
    val jarOut = jarProc.inputStream.bufferedReader().readText()
    if (jarProc.waitFor() != 0) error("jar manifest update failed: $jarOut")

    // Sign plugin JAR with the official release keystore when available
    val ksPropsFile = rootProject.file("keystore.properties")
    if (ksPropsFile.isFile) {
      val props = Properties().apply { ksPropsFile.inputStream().use { load(it) } }
      val storeFile = props.getProperty("storeFile")?.let { rootProject.file(it) }
      if (storeFile != null && storeFile.isFile) {
        val jarsignerExe = file(System.getProperty("java.home")).resolve("bin/jarsigner.exe").takeIf { it.isFile }
          ?: file(System.getProperty("java.home")).resolve("bin/jarsigner")
        val signProc = ProcessBuilder(
          jarsignerExe.absolutePath,
          "-keystore", storeFile.absolutePath,
          "-storepass", props.getProperty("storePassword"),
          "-keypass", props.getProperty("keyPassword"),
          "-digestalg", "SHA-256",
          outJar.absolutePath,
          props.getProperty("keyAlias"),
        ).redirectErrorStream(true).start()
        val signOut = signProc.inputStream.bufferedReader().readText()
        if (signProc.waitFor() != 0) error("jarsigner failed: $signOut")
        println("Signed Office DEX plugin with official release certificate.")
      }
    }
    println("Built Office DEX plugin: ${outJar.absolutePath} (${outJar.length() / 1024} KB)")
  }
}
