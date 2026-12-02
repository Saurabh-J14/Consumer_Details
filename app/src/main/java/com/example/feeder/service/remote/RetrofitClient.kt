package com.example.feeder.service.remote

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

 object RetrofitClient {
 // private const val BASE_URL = "http://192.168.1.13:2933/"
  const val BASE_URL = "http://103.98.39.74:2942/"

    fun getServices(): ApiInterface {

     val loggingInterceptor = HttpLoggingInterceptor { message ->
      Log.d("API_LOG", message)
     }.apply {
      level = HttpLoggingInterceptor.Level.BODY
     }

      val client: OkHttpClient = OkHttpClient.Builder()
      .addInterceptor(loggingInterceptor)
      .connectTimeout(60, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .build()

     val builder: Retrofit.Builder = Retrofit.Builder()
      .baseUrl(BASE_URL)
      .client(client)
      .addConverterFactory(GsonConverterFactory.create())

     val retrofit: Retrofit = builder.build()
     return retrofit.create(ApiInterface::class.java)
   }

 }