pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack — LiveKit (canlı ders) İÇİN ZORUNLU.
        // `io.livekit:livekit-android` Maven Central'da ama BAĞIMLI OLDUĞU WebRTC kütüphanesi
        // JitPack'te yayınlanıyor. Eklenmezse gradle şu hatayı verir ve hata mesajı LiveKit'ten
        // hiç bahsetmez, sebebi görünmez:
        //     Could not resolve all files for configuration ':app:debugRuntimeClasspath'
        // Kaynak: LiveKit Android SDK README ("You'll also need JitPack as one of your repositories").
        //
        // NOT: repositoriesMode FAIL_ON_PROJECT_REPOS olduğu için burası TEK yer —
        // app/build.gradle.kts içine repository yazmak derlemeyi kırar.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "UniversityNet"
include(":app")
 