plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.qiaozhi94.mixflip2pill"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.qiaozhi94.mixflip2pill"
        minSdk = 35
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // LSPosed 新版接口（libxposed API 101），运行时由框架提供
    compileOnly("io.github.libxposed:api:101.0.1")

    testImplementation("junit:junit:4.13.2")
}
