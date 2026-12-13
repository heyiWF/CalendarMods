import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.calendarmods"
    compileSdk = 37
    val themeOrigin = providers.gradleProperty("themes.baseUrl").getOrElse("")
    require(themeOrigin.isEmpty() || Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._-]+)*").matches(themeOrigin)) {
        "themes.baseUrl must be an HTTPS base URL without a trailing slash"
    }
    defaultConfig {
        buildConfigField("String", "THEME_ORIGIN", "\"$themeOrigin\"")
        applicationId = providers.gradleProperty("calendarmods.applicationId").getOrElse("com.calendarmods")
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = providers.gradleProperty("calendarmods.testRunner")
            .getOrElse("com.calendarmods.CalendarAcceptanceInstrumentation")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = true }
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    // Material 3 Expressive circular wavy progress indicators.
    implementation("androidx.compose.material3:material3:1.5.0-beta01")
    implementation("androidx.compose.ui:ui")
    implementation("cn.6tail:tyme4j:1.5.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
