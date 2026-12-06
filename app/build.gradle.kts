import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.dsh.refreshswitch"
    compileSdk = 37


    defaultConfig {
        applicationId = "com.dsh.refreshswitch"
        minSdk = 33
        targetSdk = 36
        versionCode = 4245
        versionName = "4.2.3"
    }

    signingConfigs {
        create("dsh") {
            storeFile = file("D:/android-build/dsh.keystore")
            storePassword = "dsh123456"
            keyAlias = "dsh"
            keyPassword = "dsh123456"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("dsh")
        }
        debug {
            signingConfig = signingConfigs.getByName("dsh")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/*.kotlin_module",
        )
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

dependencies {
    // MIUIX 0.9.5-rc04（含 OS4 柔光玻璃组件 miuix-glass / miuix-material / miuix-icons-symbol）
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-core-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-material-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-nav-android:0.9.5-rc04")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc04")
    // ColorOS 17 UI 套件（ItosEO/COUI-Kit v17.0.0：凝光视效、背景模糊、轮廓光、跟手光与 COUI 组件）
    implementation("io.github.itoseo:coui:17.0.0")
    implementation("io.github.itoseo:coui-icons:17.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    // ===== 纯 AndroidX Compose（本项目只跑 Android，不再依赖 Compose Multiplatform）=====
    implementation("androidx.compose.runtime:runtime:1.13.0")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.ui:ui-graphics:1.13.0")
    implementation("androidx.compose.animation:animation:1.13.0")
    implementation("androidx.compose.material3:material3:1.4.0")
    // MIUIX 原生 popup / 预测性返回需要 androidx.navigationevent 1.2.0
    implementation("androidx.navigationevent:navigationevent-compose:1.2.0")

    // 固定可用的一组 AndroidX 版本（activity 1.13.0 原生接入 navigationevent 1.2.0 预测性返回，lifecycle 2.11.0 满足 miuix-nav）
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.savedstate:savedstate:1.3.0")
    implementation("androidx.core:core-ktx:1.17.0")
}


// ===== 底层重构：MIUIX 的 -android 版对安卓实际映射到 androidx 实现。
// 这里把 JetBrains（Compose Multiplatform）侧的重复实现整组排除，避免它们覆盖 androidx 版本。
configurations.all {
    exclude(group = "org.jetbrains.compose.runtime")
    exclude(group = "org.jetbrains.compose.foundation")
    exclude(group = "org.jetbrains.compose.ui")
    exclude(group = "org.jetbrains.compose.animation")
    exclude(group = "org.jetbrains.compose.material")
    exclude(group = "org.jetbrains.compose.material3")
    exclude(group = "org.jetbrains.compose.components")
    exclude(group = "org.jetbrains.androidx.lifecycle")
    exclude(group = "org.jetbrains.androidx.savedstate")
    resolutionStrategy {
        force(
            "androidx.compose.runtime:runtime:1.13.0",
            "androidx.compose.ui:ui:1.13.0",
            "androidx.compose.foundation:foundation:1.13.0",
            "androidx.compose.animation:animation:1.13.0",
            "androidx.lifecycle:lifecycle-runtime:2.11.0",
            "androidx.lifecycle:lifecycle-runtime-compose:2.11.0",
            "androidx.lifecycle:lifecycle-viewmodel:2.11.0",
            "androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0",
            "androidx.lifecycle:lifecycle-common:2.11.0",
            "androidx.savedstate:savedstate:1.3.0",
        )
    }
}
