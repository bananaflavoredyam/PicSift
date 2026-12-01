plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub에서 빌드할 때마다 버전 번호가 1씩 올라가요.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// 개인용 서명 키는 저장소에 넣지 않아요.
// GitHub 빌드에서 Secrets(PICSIFT_KEYSTORE, PICSIFT_KEY_PASSWORD)로 받아요.
// 같은 키로 서명해야 새 버전을 지우지 않고 덮어서 설치할 수 있어요.
val keystorePath: String? = System.getenv("PICSIFT_KEYSTORE_PATH")
val signingPassword: String? = System.getenv("PICSIFT_KEY_PASSWORD")
val hasPersonalKey = !keystorePath.isNullOrBlank() && !signingPassword.isNullOrBlank() && file(keystorePath!!).exists()

android {
    namespace = "com.bananaflavoredyam.picsift"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bananaflavoredyam.picsift"
        minSdk = 30
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
    }

    signingConfigs {
        if (hasPersonalKey) {
            create("personal") {
                storeFile = file(keystorePath!!)
                storePassword = signingPassword
                keyAlias = "picsift"
                keyPassword = signingPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 키가 없으면 서명 없이 빌드만 해요 (코드 확인용, 설치 파일은 올리지 않아요).
            if (hasPersonalKey) signingConfig = signingConfigs.getByName("personal")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    // 사진·동영상 썸네일
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // 동영상 재생 (소리 없이 반복)
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
}
