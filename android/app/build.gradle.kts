plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
android {
 namespace = "br.com.fdefreitass.financas"
 compileSdk = 35
 defaultConfig {
  applicationId = "br.com.fdefreitass.financas.alpha"
  minSdk = 26
  targetSdk = 35
  versionCode = (System.getenv("ANDROID_VERSION_CODE") ?: "1").toInt()
  versionName = "0.13.3-alpha"
  buildConfigField("String", "SUPABASE_URL", "\"https://ozehxfxavptuumggrgcg.supabase.co\"")
  buildConfigField("String", "SUPABASE_KEY", "\"sb_publishable_km1x79zd4V6xkHFR17WAcQ_oMD1ec-_\"")
 }
 buildFeatures { compose = true; buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies {
 implementation("androidx.activity:activity-compose:1.10.1")
 implementation("androidx.lifecycle:lifecycle-runtime:2.8.7")
 implementation("androidx.compose.ui:ui:1.7.8")
 implementation("androidx.compose.ui:ui-tooling-preview:1.7.8")
 implementation("androidx.compose.foundation:foundation:1.7.8")
 implementation("androidx.compose.material3:material3:1.3.2")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
 testImplementation("junit:junit:4.13.2")
}
