plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android { namespace = "com.totallyfreegames.neonlinks" }

dependencies {
    implementation(project(":core"))
}
