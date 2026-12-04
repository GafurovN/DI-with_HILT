package uz.ttpu.hiltnotes

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import retrofit2.Retrofit
import uz.ttpu.hiltnotes.data.ApiClient
import uz.ttpu.hiltnotes.data.AppDatabase
import uz.ttpu.hiltnotes.data.DatabaseModule
import uz.ttpu.hiltnotes.data.DownloadClient
import uz.ttpu.hiltnotes.data.GitHubService
import uz.ttpu.hiltnotes.data.NetworkModule
import uz.ttpu.hiltnotes.data.NoteDao

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

    @Provides
    fun noteDao(database: AppDatabase): NoteDao = database.noteDao()
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [NetworkModule::class])
object TestNetworkModule {
    @Provides @Singleton
    fun server(): MockWebServer = MockWebServer().apply { start() }

    @Provides @Singleton @ApiClient
    fun apiClient(): OkHttpClient = NetworkModule.apiClient()

    @Provides @Singleton @DownloadClient
    fun downloadClient(): OkHttpClient = NetworkModule.downloadClient()

    @Provides @Singleton
    fun retrofit(@ApiClient client: OkHttpClient, server: MockWebServer): Retrofit =
        NetworkModule.retrofit(client, server.url("/").toString())

    @Provides @Singleton
    fun service(retrofit: Retrofit): GitHubService = NetworkModule.service(retrofit)
}
