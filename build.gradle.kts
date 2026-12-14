// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.compose.compiler) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.detekt)
}

detekt {
  buildUponDefaultConfig = true
  allRules = false
  parallel = true
  config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
  baseline = file("$rootDir/config/detekt/baseline.xml")
  source.setFrom(
    files(
      "$rootDir/app/src/main/kotlin",
      "$rootDir/plugin-sdk/src/main/kotlin",
      "$rootDir/plugin-office/src/main/kotlin",
      "$rootDir/plugin-archive/src/main/kotlin",
    )
  )
}
