package com.example.feeder.service.remote

import com.example.feeder.data.body.AddDtNameBody
import com.example.feeder.data.body.ConsumerBody
import com.example.feeder.data.body.DtNameBody
import com.example.feeder.data.body.FeederIdBody
import com.example.feeder.data.body.ConsumerListBody
import com.example.feeder.data.body.LoginBody
import com.example.feeder.data.response.AddDtNameResponse
import com.example.feeder.data.response.ConsumerResponse
import com.example.feeder.data.response.ConsumerUpdateResponse
import com.example.feeder.data.response.CountResponse
import com.example.feeder.data.response.DtDeleteResponse
import com.example.feeder.data.response.DtNameResponse
import com.example.feeder.data.response.FeederResponse
import com.example.feeder.data.response.ListResponse
import com.example.feeder.data.response.LoginResponse
import com.example.feeder.data.response.PendingConsumerResponse
import com.example.feeder.data.response.SubstationResponse
import com.example.feeder.data.response.TotalConsumerResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Query

interface ApiInterface {


@POST("api/Consumer/Login")
suspend fun loginUser(
    @Header("Authorization") accessToken: String,
    @Body body: LoginBody
): Response<LoginResponse>

    @GET("api/Consumer/GetAllSubstation")
    suspend fun getSubstation(
        @Header("Authorization") token: String
    ): Response<SubstationResponse>

    @POST("api/Consumer/GetFeederIDBySubstationName")
    suspend fun getFeederID(
        @Header("Authorization") token: String,
        @Body body: FeederIdBody
    ): Response<FeederResponse>

    @POST("api/Consumer/GetDTCNAMEByFeederID")
    suspend fun getDTName(
        @Header("Authorization") token: String,
        @Body body: DtNameBody
    ): Response<DtNameResponse>

    @POST("api/Consumer/CreateNewDT")
    suspend fun getAddDtName(
        @Header("Authorization") token: String,
        @Body body: AddDtNameBody
    ): Response<AddDtNameResponse>

    @POST("api/Consumer/GetConsumerListByFeederID")
    suspend fun getList(
        @Header("Authorization") token: String,
        @Body body: ConsumerListBody
    ): Response<ListResponse>

    @POST("api/Consumer/GetConsumerDataByConsumerNumber")
    suspend fun consumerNumber(
        @Header("Authorization") token: String,
        @Body body: ConsumerBody
    ): Response<ConsumerResponse>


    @Multipart
    @PUT("api/Consumer/EditConsumerDetails?")
//    @FormUrlEncoded
    suspend fun updateConsumer(
        @Header("Authorization") token: String,
        @Query("ConsumerNumber") consumerNumber: String,
        @Part("MeterNumber") MeterNumber: RequestBody,
        @Part("FeederId") FeederId: RequestBody,
        @Part("Feeder_Name") Feeder_Name: RequestBody,
        @Part("Substation_Name") Substation_Name: RequestBody,
        @Part("PhaseDesignation") PhaseDesignation: RequestBody,
        @Part("Voltage") Voltage: RequestBody,
        @Part("DTCName") DTCName: RequestBody,
        @Part("DTCCode") DTCCode: RequestBody,
        @Part("Latitude") Latitude: RequestBody,
        @Part("Longitude") Longitude: RequestBody,
        @Part("Location") Location: RequestBody,
        @Part("UserID") UserID: RequestBody,
        @Part("SanctionedLoad") SanctionedLoad: RequestBody,
        @Part("MobileNo") MobileNo: RequestBody,
        @Part("CreatedOn") CreatedOn: RequestBody,
        @Part Image: MultipartBody.Part
    ): Response<ConsumerUpdateResponse>

    @DELETE("api/Consumer/DeleteDTCNAME")
    suspend fun deleteDtName(
        @Header("Authorization") token: String,
        @Query("DTCNAME") dtName: String
    ): Response<DtDeleteResponse>

    @GET("api/Consumer/GetCompletedCount")
    suspend fun getCountConsumer(
        @Header("Authorization")token: String
    ): Response<CountResponse>

    @GET("api/Consumer/TotalConsumer")
    suspend fun getTotalConsumer(
        @Header("Authorization")token: String
    ): Response<TotalConsumerResponse>

    @GET("/api/Consumer/PendingTotalConsumer")
    suspend fun getPendingConsumer(
        @Header("Authorization")token: String
    ): Response<PendingConsumerResponse>

}
