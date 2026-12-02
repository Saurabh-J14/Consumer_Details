package com.example.feeder.data.repositories

import com.example.feeder.data.response.CountResponse
import com.example.feeder.data.response.PendingConsumerResponse
import com.example.feeder.data.response.TotalConsumerResponse
import com.example.feeder.service.remote.ApiInterface
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.Response

class DashboardRepository(
    private val apiInterface: ApiInterface
) {

    fun getConsumerCount(token: String): Flow<RequestStatus<CountResponse>> = flow {
        emit(RequestStatus.Waiting)

        try {
            val response = apiInterface.getCountConsumer(token)

            if (response.isSuccessful && response.body() != null) {
                emit(RequestStatus.Success(response.body()!!))
            } else {
                emit(RequestStatus.Error(response.message()))
            }

        } catch (e: Exception) {
            emit(RequestStatus.Error(e.localizedMessage ?: "Something went wrong"))
        }
    }

    suspend fun getTotalConsumer(token: String): Response<TotalConsumerResponse> {
        return apiInterface.getTotalConsumer(token)
    }

    suspend fun getPendingConsumers(token: String): Response<PendingConsumerResponse> {
        return apiInterface.getPendingConsumer(token)
    }
}
