import java.util.Base64
import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
// The key that signs every version. It never leaves this computer (android/signing/ is not in git); without it nobody can update the app.
// -Ptrial=a or b: a throwaway copy with its own name and its own key, to try Google's registration without touching the real app's name or key.
val trial = findProperty("trial") as String?
val key = Properties().apply { val f = rootProject.file(if (trial != null) "signing/trial-$trial.properties" else "signing/signing.properties"); require(trial == null || f.exists()) { "No key for trial $trial" }; if (f.exists()) f.inputStream().use { load(it) } }
android {
    namespace = "com.thirtyatrpr.app"
    compileSdk = 36
    // -Psem1: the debugging copy with Semester 1's data. Its own icon and name, installs next to the real app, never updates itself, and can be looked into from a computer.
    val sem1 = hasProperty("sem1"); if (sem1) sourceSets["main"].res.srcDir("src/sem1/res"); if (trial != null) sourceSets["main"].assets.srcDir(rootProject.file("signing/trial-$trial-assets"))   // Google's proof snippet goes here
    defaultConfig { applicationId = "com.thirtyatrpr.app" + (if (trial != null) ".trial$trial" else if (sem1) ".sem1" else if (hasProperty("beside")) ".test" else "");   // -Pbeside: a copy that installs next to the real one
        minSdk = 26; targetSdk = 36; versionCode = (findProperty("code") as String?)?.toInt() ?: 28; versionName = (findProperty("ver") as String?) ?: "3.25"
        // Firebase's messages, how announcements and timetable changes arrive at once. The same public address the website uses, not a secret.
        mapOf("google_app_id" to "1:179913818545:android:d275572cb124092abafd90", "gcm_defaultSenderId" to "179913818545", "project_id" to "thirtyatrpr", "google_api_key" to String(Base64.getDecoder().decode("QUl6YVN5QWtuRDNvVVNEV0RjU0p4QkctSTEzZnpmejhNMjVHMThj"))).forEach { (k, v) -> resValue("string", k, v) }
        manifestPlaceholders["label"] = if (trial != null) "Trial ${trial.uppercase()}" else if (sem1) "THIRTY Sem-1" else "THIRTY@RPR"; manifestPlaceholders["icon"] = if (sem1) "@mipmap/ic_launcher_sem1" else "@mipmap/ic_launcher"; buildConfigField("boolean", "SEM1", "$sem1") }
    // -Ptest makes a finished build that can still be pointed at a local page, to time it; release.sh never does
    buildTypes.all { buildConfigField("boolean", "TEST", "${name == "debug" || hasProperty("test") || sem1}") }
    signingConfigs { if (key.isNotEmpty()) create("ours") { storeFile = rootProject.file(if (trial != null) "signing/trial-$trial.jks" else "signing/thirty.jks"); storePassword = key.getProperty("password"); keyAlias = "thirty"; keyPassword = key.getProperty("password") } }
    buildTypes {
        debug { signingConfigs.findByName("ours")?.let { signingConfig = it } }
        release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"); signingConfig = signingConfigs.findByName("ours") } }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    // Android's own "which Google account" question
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    // Announcements and timetable changes the moment they are made
    implementation("com.google.firebase:firebase-messaging:24.0.3")
}
