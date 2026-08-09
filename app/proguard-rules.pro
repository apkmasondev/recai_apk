# ==========================================================================
# RecAI - reguly R8/ProGuard dla buildu release
# ==========================================================================
# UWAGA: przed audytem 2026-08-09 ten plik byl pusty. Przy wlaczonym
# isMinifyEnabled = true R8 w trybie "full mode" usuwal cala warstwe sieciowa
# (OpenAiRepository trafial do mapping.txt jako R8$$REMOVED$$CLASS$$) oraz
# obfuskowal nazwy pol DTO, ktore Gson odczytuje refleksyjnie. Efektem byl
# APK release bez dzialajacej transkrypcji i podsumowan.

# --------------------------------------------------------------------------
# Czytelne stack trace z buildow release (bez ujawniania nazw plikow zrodlowych)
# --------------------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Atrybuty wymagane przez Gson i Retrofit do odczytu typow generycznych
# (np. List<ChatChoice>) oraz adnotacji @SerializedName / @Part / @Body.
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes RuntimeVisibleAnnotations
-keepattributes RuntimeVisibleParameterAnnotations

# --------------------------------------------------------------------------
# Modele DTO API OpenAI
# --------------------------------------------------------------------------
# Gson mapuje JSON na pola przez refleksje, wiec nazwy pol MUSZA przetrwac
# obfuskacje. Bez tego "messages"/"choices"/"text" staja sie "a"/"b"/"c"
# i zapytania do api.openai.com zwracaja blad, a odpowiedzi sa puste.
-keep class com.example.recai.data.remote.** { *; }

# Warstwa danych Room - encje sa mapowane na kolumny po nazwach pol.
-keep class com.example.recai.data.local.entity.** { *; }

# --------------------------------------------------------------------------
# Gson
# --------------------------------------------------------------------------
-dontwarn sun.misc.**
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.stream.** { *; }

# Zachowaj pola oznaczone @SerializedName w calym projekcie.
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Gson uzywa Unsafe do tworzenia instancji bez konstruktora bezargumentowego.
-keepclassmembers class * {
    @com.google.gson.annotations.Expose <fields>;
}

# --------------------------------------------------------------------------
# Retrofit / OkHttp / Okio
# --------------------------------------------------------------------------
# Retrofit dostarcza wlasne consumer rules, ale w R8 full mode interfejsy API
# musza byc dodatkowo zachowane wraz z sygnaturami suspend.
-keep,allowobfuscation interface com.example.recai.data.remote.OpenAiApi
-keepclassmembers,allowobfuscation interface com.example.recai.data.remote.OpenAiApi { *; }

-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# --------------------------------------------------------------------------
# Kotlin coroutines
# --------------------------------------------------------------------------
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# --------------------------------------------------------------------------
# Hilt / Dagger
# --------------------------------------------------------------------------
-dontwarn dagger.hilt.**
-keep class dagger.hilt.android.internal.** { *; }

# --------------------------------------------------------------------------
# AndroidX Security (EncryptedSharedPreferences uzywa Tink przez refleksje)
# --------------------------------------------------------------------------
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
-keep class androidx.security.crypto.** { *; }

# --------------------------------------------------------------------------
# Ekrany Compose aplikacji
# --------------------------------------------------------------------------
# Funkcje @Composable wolane wylacznie z lambd NavHost byly usuwane przez R8
# jako "nieosiagalne" - stad brak LibraryScreen/DetailScreen/TagsSettingsScreen
# w APK release. Zachowujemy caly pakiet prezentacji.
-keep class com.example.recai.presentation.** { *; }
-keep class com.example.recai.domain.usecase.** { *; }
