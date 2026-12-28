plugins { id("org.jetbrains.kotlin.jvm") }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
  implementation(project(":game"))
  implementation("com.badlogicgames.gdx:gdx-backend-lwjgl3:1.14.2")
  implementation("com.badlogicgames.gdx:gdx-platform:1.14.2:natives-desktop")
}

// The game in a window, or pictures of it without one: ./gradlew :desktop:play --args="..."  (see Desktop.kt).
tasks.register<JavaExec>("play") {
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jeiel85.retropixelracer.DesktopKt")
  workingDir = rootProject.file("assets")
}
// The classpath on a line, so that tools/shots.sh can start the game without Gradle.
tasks.register("path") { dependsOn("classes"); val cp = sourceSets["main"].runtimeClasspath; val out = layout.buildDirectory.file("classpath.txt"); inputs.files(cp); outputs.file(out); doLast { out.get().asFile.writeText(cp.asPath) } }
