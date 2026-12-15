package com.example.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.BuildConfig
import com.example.data.network.CustomCookieJar
import com.example.data.network.DynamicBaseUrlInterceptor
import com.example.data.network.HeadersInterceptor
import com.example.data.network.TokenInterceptor
import com.example.data.remote.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

// region Квалификаторы HTTP-стеков
/**
 * Квалификаторы разделяют два набора HTTP-клиентов:
 * - [BaseOkHttp] / [BaseRetrofit] — для публичных запросов без авторизации.
 * - [AuthOkHttp] / [AuthRetrofit] — для запросов с куками и автообновлением токена.
 *
 * Квалификатор [CookieDataStore] объявлен в CoroutinesModule (тот же пакет).
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseOkHttp

/** Квалификатор OkHttpClient с аутентификацией. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthOkHttp

/** Квалификатор Retrofit для публичных API. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseRetrofit

/** Квалификатор Retrofit для защищённых API. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthRetrofit
// endregion

/**
 * DataStore кук аутентификации (верхнеуровневый делегат — НЕ провайдер).
 *
 * Повреждённый файл пересоздаётся пустыми настройками: пользователь увидит
 * экран входа вместо аварийного завершения приложения.
 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "auth_cookies",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Модуль сетевых зависимостей: два изолированных HTTP-стека (Base и Auth).
 *
 * В оба клиента [DynamicBaseUrlInterceptor] добавлен первым, что позволяет
 * динамически менять адрес сервера без пересоздания клиентов.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    /**
     * Placeholder URL для инициализации Retrofit.
     *
     * Реальный хост подменяется [DynamicBaseUrlInterceptor] перед каждым запросом;
     * этот URL никогда не отправляется на сервер.
     */
    private const val PLACEHOLDER_BASE_URL = "http://localhost/"

    /**
     * Предоставляет конфигурацию JSON-сериализации.
     *
     * @return [Json], игнорирующий неизвестные ключи и кодирующий значения по умолчанию.
     */
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /**
     * Предоставляет хранилище кук строго по квалификатору [CookieDataStore].
     *
     * @param context Контекст приложения.
     * @return DataStore файла `auth_cookies`.
     */
    @Provides
    @Singleton
    @CookieDataStore
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.dataStore

    /**
     * Базовый OkHttpClient без аутентификации.
     *
     * @param dynamicBaseUrlInterceptor Интерсептор динамической подмены URL.
     * @param headersInterceptor Интерсептор общих заголовков.
     * @return [OkHttpClient] для публичных запросов.
     */
    @Provides
    @Singleton
    @BaseOkHttp
    fun provideBaseOkHttpClient(
        dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor,
        headersInterceptor: HeadersInterceptor
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(dynamicBaseUrlInterceptor)
        .addInterceptor(headersInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * OkHttpClient с аутентификацией: куки + автообновление токена.
     *
     * @param cookieJar Хранилище кук аутентификации.
     * @param dynamicBaseUrlInterceptor Интерсептор динамической подмены URL.
     * @param headersInterceptor Интерсептор общих заголовков.
     * @param tokenInterceptor Интерсептор автоматического обновления токена.
     * @return [OkHttpClient] для защищённых запросов.
     */
    @Provides
    @Singleton
    @AuthOkHttp
    fun provideAuthOkHttpClient(
        cookieJar: CustomCookieJar,
        dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor,
        headersInterceptor: HeadersInterceptor,
        tokenInterceptor: TokenInterceptor
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG)
                HttpLoggingInterceptor.Level.BODY
            else
                HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(dynamicBaseUrlInterceptor)
            .addInterceptor(headersInterceptor)
            .addInterceptor(tokenInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Retrofit для публичных API без аутентификации.
     *
     * @param okHttpClient OkHttpClient с настройками для публичных запросов.
     * @param json Конфигурация JSON-сериализации.
     * @return [Retrofit] с базовым стеком.
     */
    @Provides
    @Singleton
    @BaseRetrofit
    fun provideBaseRetrofit(
        @BaseOkHttp okHttpClient: OkHttpClient,
        json: Json
    ): Retrofit = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    /**
     * Retrofit для защищённых API с аутентификацией через куки.
     *
     * @param client OkHttpClient с настройками для защищённых запросов.
     * @param json Конфигурация JSON-сериализации.
     * @return [Retrofit] с защищённым стеком.
     */
    @Provides
    @Singleton
    @AuthRetrofit
    fun provideAuthRetrofit(
        @AuthOkHttp client: OkHttpClient,
        json: Json
    ): Retrofit = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    /**
     * API операций аутентификации (логин, обновление токена, выход).
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [AuthApi].
     */
    @Provides
    @Singleton
    fun provideAuthApi(@AuthRetrofit retrofit: Retrofit): AuthApi =
        retrofit.create(AuthApi::class.java)

    /**
     * API получения данных пользователя.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [PersonApi].
     */
    @Provides
    @Singleton
    fun provideUserApi(@AuthRetrofit retrofit: Retrofit): PersonApi =
        retrofit.create(PersonApi::class.java)

    /**
     * API получения точек выгрузки.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [DstPointApi].
     */
    @Provides
    @Singleton
    fun provideDstPointApi(@AuthRetrofit retrofit: Retrofit): DstPointApi =
        retrofit.create(DstPointApi::class.java)

    /**
     * API получения продуктов.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [ProductApi].
     */
    @Provides
    @Singleton
    fun provideProductApi(@AuthRetrofit retrofit: Retrofit): ProductApi =
        retrofit.create(ProductApi::class.java)

    /**
     * API работы с заявками.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [TaskApi].
     */
    @Provides
    @Singleton
    fun provideTaskApi(@AuthRetrofit retrofit: Retrofit): TaskApi =
        retrofit.create(TaskApi::class.java)

    /**
     * API получения заявок, находящихся в очереди.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [QueueApi].
     */
    @Provides
    @Singleton
    fun provideQueueApi(@AuthRetrofit retrofit: Retrofit): QueueApi =
        retrofit.create(QueueApi::class.java)

    /**
     * API получения бетоновозных телег.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [BucketApi].
     */
    @Provides
    @Singleton
    fun provideBucketApi(@AuthRetrofit retrofit: Retrofit): BucketApi =
        retrofit.create(BucketApi::class.java)

    /**
     * API получения архивов системы.
     *
     * @param retrofit Retrofit с защищённым стеком.
     * @return Реализация [ArchiveApi].
     */
    @Provides
    @Singleton
    fun provideArchiveApi(@AuthRetrofit retrofit: Retrofit): ArchiveApi =
        retrofit.create(ArchiveApi::class.java)
}