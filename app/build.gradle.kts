import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Release signing key, from `keystore.properties` (local, never committed) or environment
 * variables (CI). Without one, release builds fall back to the debug key: fine for your own
 * phone, but never publish those.
 */
val releaseKey: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use(::load) }
    fun value(prop: String, env: String) = props.getProperty(prop) ?: System.getenv(env)
    val storeFile = value("storeFile", "SCROLLSTOP_KEYSTORE_FILE") ?: return@run null
    mapOf(
        "storeFile" to storeFile,
        "storePassword" to value("storePassword", "SCROLLSTOP_KEYSTORE_PASSWORD").orEmpty(),
        "keyAlias" to value("keyAlias", "SCROLLSTOP_KEY_ALIAS").orEmpty(),
        "keyPassword" to value("keyPassword", "SCROLLSTOP_KEY_PASSWORD").orEmpty(),
    )
}

android {
    namespace = "com.senior.scrollstop"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.senior.scrollstop"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "1.12"
    }

    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeFile = rootProject.file(releaseKey.getValue("storeFile"))
                storePassword = releaseKey.getValue("storePassword")
                keyAlias = releaseKey.getValue("keyAlias")
                keyPassword = releaseKey.getValue("keyPassword")
            }
        }
    }

    // Two builds from one codebase: "github" (APK from GitHub releases, Premium by licence key)
    // and "play" (AAB for Google Play, Premium sold with Play Billing). Same app ID and key.
    flavorDimensions += "store"
    productFlavors {
        create("github") { dimension = "store" }
        create("play") { dimension = "store" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// Unit tests run on the debug builds of both flavors; release builds share the same code.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enableUnitTest = false }
}

val robolectricAndroid: Configuration by configurations.creating

/** Android 15 image matching Robolectric 4.14.1; tests run against API 35, the target SDK. */
val ROBOLECTRIC_ANDROID = "15-robolectric-12650502-i7"

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Only the Play build talks to Google Play Billing (through the Play Store app).
    "playImplementation"("com.android.billingclient:billing:9.1.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    robolectricAndroid("org.robolectric:android-all-instrumented:$ROBOLECTRIC_ANDROID")
}

/**
 * Robolectric normally downloads its Android image while tests run, outside Gradle (no proxy,
 * no cache). Resolve it through Gradle instead and run Robolectric offline.
 */
tasks.withType<Test>().configureEach {
    // Screenshots look the same in both builds, so render them once.
    if (name.contains("Play")) filter.excludeTestsMatching("*ScreenshotTest")
    val images = robolectricAndroid
    val dir = layout.buildDirectory.dir("robolectric-android").get().asFile
    inputs.files(images)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", dir.absolutePath)
    doFirst {
        dir.mkdirs()
        images.forEach { it.copyTo(File(dir, it.name), overwrite = true) }
    }
}

/**
 * Safety net: fails the build if a release manifest gains any permission or exported component
 * beyond what ScrollStop needs. The Play build may also use Google Play Billing. Runs as part of
 * `./gradlew check`.
 */
val checkPermissions by tasks.registering {
    val allowedPermissions = mapOf(
        "github" to setOf("com.senior.scrollstop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"),
        // Billing, plus network *state* for the telemetry library Billing brings (see src/play/AndroidManifest.xml).
        // INTERNET stays forbidden in both builds.
        "play" to setOf(
            "com.senior.scrollstop.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            "com.android.vending.BILLING",
            "android.permission.ACCESS_NETWORK_STATE",
        ),
    )
    val allowedExported = setOf("com.senior.scrollstop.ui.MainActivity", "com.senior.scrollstop.ui.ImportActivity")
    val manifests = allowedPermissions.keys.associateWith { flavor ->
        val task = "process${flavor.replaceFirstChar { it.uppercase() }}ReleaseMainManifest"
        dependsOn(task)
        layout.buildDirectory.file("intermediates/merged_manifest/${flavor}Release/$task/AndroidManifest.xml")
    }
    manifests.values.forEach { inputs.file(it) }
    doLast {
        val ns = "http://schemas.android.com/apk/res/android"
        manifests.forEach { (flavor, manifest) ->
            val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                .newDocumentBuilder().parse(manifest.get().asFile)

            fun names(tag: String, filter: (org.w3c.dom.Element) -> Boolean = { true }): List<String> {
                val nodes = doc.getElementsByTagName(tag)
                return (0 until nodes.length).map { nodes.item(it) as org.w3c.dom.Element }
                    .filter(filter).map { it.getAttributeNS(ns, "name") }
            }

            val permissions = names("uses-permission") + names("uses-permission-sdk-23")
            val exported = listOf("activity", "activity-alias", "service", "receiver", "provider")
                .flatMap { tag -> names(tag) { it.getAttributeNS(ns, "exported") == "true" } }

            val problems = permissions.filterNot { it in allowedPermissions.getValue(flavor) }.map { "permission $it" } +
                exported.filterNot { it in allowedExported }.map { "exported component $it" }
            check(problems.isEmpty()) {
                "$flavor release manifest has unexpected entries (review before allowing):\n  " + problems.joinToString("\n  ")
            }
            logger.lifecycle("checkPermissions[$flavor]: OK (permissions=$permissions, exported=$exported)")
        }
    }
}
tasks.named("check") { dependsOn(checkPermissions) }
