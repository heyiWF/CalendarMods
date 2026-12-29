import java.security.KeyFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Only explicit direct builds compile the signer or read any credentials.
val directWeather = providers.gradleProperty("qweather.direct").orNull == "true"
val weatherSource = if (directWeather) "direct" else "proxy"
val qweatherProperties = Properties()
val qweatherFile = rootProject.file(providers.gradleProperty("qweather.file").getOrElse("qweather.properties"))
if (directWeather && qweatherFile.isFile) {
    qweatherFile.inputStream().use(qweatherProperties::load)
    // Only opt-in builds read the signing key. No token is minted at build time.
    val keyFile = qweatherProperties.getProperty("privateKeyFile", "").trim()
    val raw = if (keyFile.isNotEmpty()) qweatherFile.parentFile.resolve(keyFile).readText()
              else qweatherProperties.getProperty("privateKeyBase64", "")
    if (keyFile.isNotEmpty() || (raw.isNotBlank() && !raw.startsWith("replace-"))) {
        val encoded = raw.replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "")
            .filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/')
        val key = Base64.getDecoder().decode(encoded)
        KeyFactory.getInstance("Ed25519").generatePrivate(PKCS8EncodedKeySpec(key))
        qweatherProperties.setProperty("privateKeyBase64", Base64.getEncoder().encodeToString(key))
    }
}

fun qweatherValue(key: String, fallback: String): String =
    qweatherProperties.getProperty(key, fallback)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

android {
    sourceSets.getByName("main").java.directories.add("src/$weatherSource/java")
    sourceSets.getByName("test").java.directories.add("src/$weatherSource-test/java")

    namespace = "com.calendarmods"
    compileSdk = 37
    val themeOrigin = providers.gradleProperty("themes.baseUrl").getOrElse("")
    require(themeOrigin.isEmpty() || Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._-]+)*").matches(themeOrigin)) {
        "themes.baseUrl must be an HTTPS base URL without a trailing slash"
    }
    defaultConfig {
        if (directWeather) {
            buildConfigField("String", "QWEATHER_API_HOST", "\"${qweatherValue("apiHost", "")}\"")
            buildConfigField("String", "QWEATHER_CREDENTIAL_ID", "\"${qweatherValue("credentialId", "")}\"")
            buildConfigField("String", "QWEATHER_DEVELOPER_ID", "\"${qweatherValue("developerId", "")}\"")
            buildConfigField("String", "QWEATHER_PROJECT_ID", "\"${qweatherValue("projectId", "")}\"")
            buildConfigField("String", "QWEATHER_PRIVATE_KEY_BASE64", "\"${qweatherValue("privateKeyBase64", "")}\"")
        }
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
    if (directWeather) implementation("net.i2p.crypto:eddsa:0.3.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    // Material 3 Expressive circular wavy progress indicators.
    implementation("androidx.compose.material3:material3:1.5.0-beta01")
    implementation("androidx.compose.ui:ui")
    implementation("cn.6tail:tyme4j:1.5.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
