plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android { namespace = "com.totallyfreegames.neonnoodle" }

dependencies {
    implementation(project(":core"))
}
