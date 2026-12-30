// O plugin do Android 9 já traz o Kotlin 2.2.10; o do Compose precisa ter a mesma versão.
plugins {
    id("com.android.application") version "9.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
