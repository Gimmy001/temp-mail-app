package com.tempmail.app.data.api

import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface MailTmApi {

    @GET("domains")
    suspend fun getDomains(
        @Query("page") page: Int = 1,
    ): HydraCollection<DomainDto>

    @POST("accounts")
    suspend fun createAccount(
        @Body request: AccountCredentialsRequest,
    ): AccountDto

    @POST("token")
    suspend fun createToken(
        @Body request: AccountCredentialsRequest,
    ): TokenResponse

    @DELETE("accounts/{id}")
    suspend fun deleteAccount(
        @Header("Authorization") authorization: String,
        @Path("id") accountId: String,
    ): Response<Unit>

    @GET("messages")
    suspend fun getMessages(
        @Header("Authorization") authorization: String,
        @Query("page") page: Int = 1,
    ): HydraCollection<MessageSummaryDto>

    @GET("messages/{id}")
    suspend fun getMessageDetail(
        @Header("Authorization") authorization: String,
        @Path("id") messageId: String,
    ): MessageDetailDto

    @PATCH("messages/{id}")
    suspend fun updateMessageSeen(
        @Header("Authorization") authorization: String,
        @Path("id") messageId: String,
        @Body body: RequestBody,
    ): Response<Unit>

    @DELETE("messages/{id}")
    suspend fun deleteMessage(
        @Header("Authorization") authorization: String,
        @Path("id") messageId: String,
    ): Response<Unit>

    companion object {
        const val BASE_URL = "https://api.mail.tm/"
    }
}
