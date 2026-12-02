package com.example.feeder.data.repositories

import com.example.feeder.data.body.AddDtNameBody
import com.example.feeder.data.body.ConsumerBody
import com.example.feeder.data.body.DtNameBody
import com.example.feeder.data.body.FeederIdBody
import com.example.feeder.data.body.ConsumerListBody
import com.example.feeder.data.response.AddDtNameResponse
import com.example.feeder.data.response.ConsumerResponse
import com.example.feeder.data.response.DtDeleteResponse
import com.example.feeder.data.response.DtNameResponse
import com.example.feeder.data.response.FeederResponse
import com.example.feeder.data.response.ListResponse
import com.example.feeder.data.response.SubstationResponse
import com.example.feeder.service.remote.ApiInterface
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.Response

class DropdownRepository(
    private val apiInterface: ApiInterface
) {

    suspend fun getSubstation(token: String): Response<SubstationResponse> =
        apiInterface.getSubstation(token)

    suspend fun getFeederIds(token: String, substationName: String): Response<FeederResponse> =
        apiInterface.getFeederID(token, FeederIdBody(substationName))

    suspend fun getDtNames(token: String, feederId: String): Response<DtNameResponse> =
        apiInterface.getDTName(token, DtNameBody(feederId))

    suspend fun addDtName(token: String, body: AddDtNameBody): Response<AddDtNameResponse> =
        apiInterface.getAddDtName(token, body)

    suspend fun getConsumerList(token: String, body: ConsumerListBody): Response<ListResponse> =
        apiInterface.getList(token, body)

    fun getConsumerFlow(token: String, body: ConsumerBody): Flow<RequestStatus<ConsumerResponse.ResData.Data>> = flow {
        emit(RequestStatus.Waiting)
        try {
            val response = apiInterface.consumerNumber("Bearer $token", body)
            if (response.isSuccessful && response.body() != null) {
                val apiBody = response.body()!!
                if (apiBody.resCode == 200) {
                    val list = apiBody.resData.data
                    if (list.isNotEmpty()) {
                        emit(RequestStatus.Success(list[0]))
                    } else {
                        emit(RequestStatus.Error("No Consumer Found"))
                    }
                } else {
                    emit(RequestStatus.Error(apiBody.resMessage))
                }
            } else {
                emit(RequestStatus.Error(response.message()))
            }
        } catch (e: Exception) {
            emit(RequestStatus.Error(e.localizedMessage ?: "Something went wrong"))
        }
    }

    suspend fun deleteDt(token: String, dtName: String): Response<DtDeleteResponse> =
        apiInterface.deleteDtName("Bearer $token", dtName)
}
