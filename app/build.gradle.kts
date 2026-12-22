import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// O OneDrive deixa os arquivos gerados como somente leitura e o Gradle falha ao limpá-los
// ("Unable to delete directory"). Por isso a pasta build fica fora da área sincronizada.
if ("OneDrive" in rootDir.path) {
    val userHome = providers.systemProperty("user.home").get()
    layout.buildDirectory = file("$userHome/.guarafood-build/app")
}

// Firebase: basta colocar o google-services.json nesta pasta (app/) para ativar login, banco de dados, funções e avisos reais.
// Sem o arquivo, o projeto compila igual e o app usa lojas fictícias, com o login indisponível.
val googleServicesJson: String? =
    providers.fileContents(layout.projectDirectory.file("google-services.json")).asText.orNull
val firebaseEnabled = googleServicesJson != null
if (firebaseEnabled) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    // A versão "local" não usa o google-services.json: a configuração dela está em src/local/res/values/firebase.xml.
    tasks.matching { it.name == "processLocalGoogleServices" }.configureEach { enabled = false }
}

android {
    namespace = "com.guarafood.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.guarafood.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("boolean", "FIREBASE_ENABLED", "$firebaseEnabled")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId(googleServicesJson, "com.guarafood.app")}\"")
        buildConfigField("String", "EMULATOR_HOST", "\"\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
        // "GuaraFood Teste": usa os emuladores do Firebase no PC, abertos por testar-no-pc.ps1. Fica ao lado do app real.
        create("local") {
            initWith(getByName("debug"))
            matchingFallbacks += "debug"
            applicationIdSuffix = ".teste"
            buildConfigField("boolean", "FIREBASE_ENABLED", "true")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"") // o emulador só tem login por e-mail
            buildConfigField("String", "EMULATOR_HOST", "\"127.0.0.1\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        // Permite testar código que registra avisos no Log do Android.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.messaging)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.play.services)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

/** ID do cliente OAuth "Web" (client_type 3), exigido pelo login com Google. Vazio se ele não estiver ativado. */
fun googleWebClientId(json: String?, packageName: String): String {
    if (json == null) return ""
    val root = JsonSlurper().parseText(json) as Map<*, *>
    val client = (root["client"] as List<*>).map { it as Map<*, *> }.find { client ->
        val info = client["client_info"] as? Map<*, *>
        (info?.get("android_client_info") as? Map<*, *>)?.get("package_name") == packageName
    }
    return (client?.get("oauth_client") as? List<*>).orEmpty()
        .map { it as Map<*, *> }
        .find { it["client_type"].toString() == "3" }
        ?.get("client_id")?.toString().orEmpty()
}
