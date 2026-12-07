package com.example.playlistmaker

import android.app.Application
import com.example.playlistmaker.data.*
import com.example.playlistmaker.db.AppDatabase
import com.example.playlistmaker.domain.MusicRepository
import com.example.playlistmaker.network.ITunesApi
import com.example.playlistmaker.ui.MusicViewModel
import com.google.gson.Gson
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class PlaylistApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@PlaylistApplication)
            modules(
                module {
                    single { Gson() }
                    single { AppDatabase.getInstance(get()) }
                    single {
                        OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(20, TimeUnit.SECONDS)
                            .callTimeout(30, TimeUnit.SECONDS)
                            .build()
                    }
                    single {
                        Retrofit.Builder()
                            .baseUrl("https://itunes.apple.com/")
                            .client(get())
                            .addConverterFactory(GsonConverterFactory.create(get()))
                            .build()
                            .create(ITunesApi::class.java)
                    }
                    single<MusicRepository> { OfflineMusicRepository(get(), get(), get()) }
                    single<UserSettings> { UserPreferences(get(), get()) }
                    viewModel { MusicViewModel(get(), get(), get()) }
                }
            )
        }
    }
}
