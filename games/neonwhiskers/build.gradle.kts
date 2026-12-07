plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android { namespace = "com.totallyfreegames.neonwhiskers" }

dependencies {
    implementation(project(":core"))
}
