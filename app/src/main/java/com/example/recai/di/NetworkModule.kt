package com.example.recai.di

import com.example.recai.BuildConfig
import com.example.recai.data.remote.OpenAiApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            // Nagranie 13-minutowe to ~25 MB uploadu. Poprzednie 30 s na zapis
            // i odczyt powodowaly SocketTimeoutException na wolniejszym LTE
            // jeszcze zanim Whisper zdazyl cokolwiek przetworzyc.
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .callTimeout(300, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            // Wymuszamy wylacznie szyfrowane polaczenia - api.openai.com
            // obsluguje TLS 1.2+, wiec nie ma powodu dopuszczac cleartext.
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))

        if (BuildConfig.DEBUG) {
            // Logujemy wylacznie linie zadania/odpowiedzi. Poprzednio poziom BODY
            // wypisywal do logcata cala transkrypcje i tresc podsumowania.
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(OPENAI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideOpenAiApi(retrofit: Retrofit): OpenAiApi = retrofit.create(OpenAiApi::class.java)

    private const val OPENAI_BASE_URL = "https://api.openai.com/"
}
