plugins {
    alias(libs.plugins.android.library)
}

/*
 * THE `documents` EXTENSION (README.md): a paper document scanned with the phone's camera, and the files another app
 * shares to this one, handed to the site's pages. An app turns it on with `DocumentsExtension(DocumentsConfig(...))`.
 */
group = "com.vougadev"

android {
    namespace = "com.vougadev.shell.documents"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":shell"))
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.mlkit.document.scanner)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
