package uz.ttpu.hiltnotes.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DownloadClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseUrl

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Serializable
data class GitHubUserDto(val id: Long, val login: String)

interface GitHubService {
    @GET("users") suspend fun users(): List<GitHubUserDto>
}

@Module
@InstallIn(SingletonComponent::class)
object ConfigurationModule {
    @Provides @BaseUrl fun baseUrl(): String = "https://api.github.com/"
    @Provides @IoDispatcher fun dispatcher(): CoroutineDispatcher = Dispatchers.IO
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides @Singleton @ApiClient
    fun apiClient(): OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS).build()
        .also { println("HiltLab: created API OkHttpClient") }

    @Provides @Singleton @DownloadClient
    fun downloadClient(): OkHttpClient = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS).build()
        .also { println("HiltLab: created download OkHttpClient") }

    @Provides @Singleton
    fun retrofit(@ApiClient client: OkHttpClient, @BaseUrl url: String): Retrofit =
        Retrofit.Builder().baseUrl(url).client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build().also { println("HiltLab: created Retrofit") }

    @Provides @Singleton
    fun service(retrofit: Retrofit): GitHubService = retrofit.create(GitHubService::class.java)
        .also { println("HiltLab: created GitHubService") }
}

class DownloadConnection @Inject constructor(@DownloadClient private val client: OkHttpClient) {
    val timeoutMillis: Int get() = client.callTimeoutMillis
}
