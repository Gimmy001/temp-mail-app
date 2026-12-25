package com.tempmail.app

import android.app.Application
import com.tempmail.app.data.api.MailTmApi
import com.tempmail.app.data.api.MaildropClient
import com.tempmail.app.data.api.TempMailIoClient
import com.tempmail.app.data.api.TempMailPlusClient
import com.tempmail.app.data.local.AccountStorage
import com.tempmail.app.data.local.SharedPrefsAccountStorage
import com.tempmail.app.data.repository.TempMailRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {

    private val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
            if (original.header("Accept") == null) {
                val acceptHeader = if (original.url.host.endsWith("mail.tm")) {
                    "application/ld+json, application/json"
                } else {
                    "application/json"
                }
                builder.header("Accept", acceptHeader)
            }
            chain.proceed(builder.build())
        }
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    },
                )
            }
        }
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(MailTmApi.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val api: MailTmApi = retrofit.create(MailTmApi::class.java)
    private val maildropClient = MaildropClient(okHttpClient, json)
    private val tempMailIoClient = TempMailIoClient(okHttpClient, json)
    private val tempMailPlusClient = TempMailPlusClient(okHttpClient, json)
    val storage: AccountStorage = SharedPrefsAccountStorage(application)
    val repository: TempMailRepository = TempMailRepository(
        api = api,
        storage = storage,
        okHttpClient = okHttpClient,
        maildropClient = maildropClient,
        tempMailIoClient = tempMailIoClient,
        tempMailPlusClient = tempMailPlusClient,
    )
}

class TempMailApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
