import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The `kotlin-dsl` plugin pins the Kotlin Gradle plugin on this project's buildscript classpath to
// Gradle's embedded Kotlin version, which lags behind the version we run. Align it with the project's
// Kotlin version so this build script compiles against the same API the plugin uses at runtime
// (the `abiValidation` DSL below only exists in the newer API).
buildscript {
  configurations.classpath {
    resolutionStrategy.eachDependency {
      if(requested.group == "org.jetbrains.kotlin" && requested.name.startsWith("kotlin-gradle-plugin")) {
        useVersion(libs.versions.kotlin.get())
      }
    }
  }
}

plugins {
  `kotlin-dsl`
  alias(libs.plugins.conventionsKotlin)
  alias(libs.plugins.conventionsDetekt)
  alias(libs.plugins.conventionsPublishToMavenCentral)
  alias(libs.plugins.dependencyAnalysis)
}

kotlin {
  @OptIn(ExperimentalAbiValidation::class)
  abiValidation()
}

gradlePlugin {
  plugins {
    create("releaseTagVersion") {
      id = "com.eygraber.release-tag-version"
      implementationClass = "com.eygraber.ReleaseTagVersionPlugin"
    }
  }
}

// See https://github.com/gradle/gradle/issues/22466
val additionalPluginClasspath: Configuration by configurations.creating

dependencies {
  compileOnly(libs.buildscript.android)

  implementation(libs.semver)

  testImplementation(gradleTestKit())
  testImplementation(libs.test.junit)
  testImplementation(libs.test.kotest.assertions.core)

  additionalPluginClasspath(libs.buildscript.android)
}

tasks {
  pluginUnderTestMetadata {
    pluginClasspath.from(additionalPluginClasspath)
  }

  // The `kotlin-dsl` plugin adds `-Xuse-fir-lt=false` to every Kotlin compilation, but the Kotlin version
  // this project runs deprecated that argument in 2.4.20. Warnings are errors here, so the deprecation
  // fails the build; drop the argument until `kotlin-dsl` stops passing it.
  withType<KotlinCompile>().configureEach {
    compilerOptions {
      freeCompilerArgs.set(
        freeCompilerArgs.get().filterNot { arg -> arg.substringBefore('=') == "-Xuse-fir-lt" },
      )
    }
  }

  withType<KotlinCompile>().configureEach {
    compilerOptions {
      languageVersion.set(KotlinVersion.KOTLIN_2_3)
      apiVersion.set(KotlinVersion.KOTLIN_2_3)
    }
  }
}
