plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android { namespace = "com.totallyfreegames.neonplop" }

dependencies {
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2")
}
