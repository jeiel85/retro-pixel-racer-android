import java.util.Properties
import javax.inject.Inject

plugins { id("com.android.application") }

// The upload key of Play: given by the environment (in CI, .github/workflows/play-release.yml: KEYSTORE_PATH and the rest), or on this computer by .keystore/release-signing.properties (git-ignored). Without either a release build is left unsigned.
val signingFile = rootProject.file(".keystore/release-signing.properties")
val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }
val keyFile = System.getenv("KEYSTORE_PATH")?.let(::file) ?: signing.getProperty("keystorePath")?.let(signingFile::resolveSibling)

android {
  namespace = "com.jeiel85.retropixelracer"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.jeiel85.retropixelracer"
    minSdk = 24
    targetSdk = 36
    versionCode = 9
    versionName = "2.0.2"
  }
  signingConfigs {
    if (keyFile != null) create("upload") {
      storeFile = keyFile
      storePassword = System.getenv("STORE_PASSWORD") ?: signing.getProperty("storePassword")
      keyAlias = System.getenv("KEY_ALIAS") ?: signing.getProperty("keyAlias")
      keyPassword = System.getenv("KEY_PASSWORD") ?: signing.getProperty("keyPassword")
    }
  }
  buildTypes {
    debug { applicationIdSuffix = ".debug" }
    release {
      signingConfig = signingConfigs.findByName("upload")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      ndk.debugSymbolLevel = "SYMBOL_TABLE"
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  // The pictures, sounds, letters and shaders are the same files that the window on a computer uses.
  sourceSets["main"].assets.srcDir(rootProject.file("assets"))
}

dependencies {
  implementation(project(":game"))
  implementation("com.badlogicgames.gdx:gdx-backend-android:1.14.2")
  // Ads (Google's mobile ads SDK) and the one purchase that takes them away (Play billing): see shop/.
  implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
  implementation("com.android.billingclient:billing:9.2.1")
  testImplementation("junit:junit:4.13.2")
}

/** libGDX keeps its native code in a jar for each kind of processor: taken out to where Android looks for it. */
abstract class Natives : DefaultTask() {
  @get:InputFiles abstract val jars: ConfigurableFileCollection
  @get:OutputDirectory abstract val out: DirectoryProperty
  @get:Inject abstract val archives: ArchiveOperations
  @get:Inject abstract val files: FileSystemOperations
  @TaskAction fun take() = files.sync {
    into(out)
    for (jar in jars) from(archives.zipTree(jar)) { include("*.so"); into(Regex("natives-(.+)\\.jar").find(jar.name)!!.groupValues[1]) }
  }.let { }
}
val natives: Configuration by configurations.creating
dependencies { for (abi in listOf("armeabi-v7a", "arm64-v8a", "x86_64")) natives("com.badlogicgames.gdx:gdx-platform:1.14.2:natives-$abi") }
val takeNatives = tasks.register<Natives>("takeNatives") { jars.from(natives) }
androidComponents { onVariants { it.sources.jniLibs?.addGeneratedSourceDirectory(takeNatives, Natives::out) } }

// An unsigned bundle cannot be uploaded: stop early instead of handing one over.
tasks.matching { it.name == "bundleRelease" }.configureEach { val signed = keyFile?.exists() == true; doFirst { if (!signed) throw GradleException("bundleRelease needs a key: KEYSTORE_PATH, or .keystore/release-signing.properties") } }
