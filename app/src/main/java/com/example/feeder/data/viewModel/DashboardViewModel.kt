package com.example.feeder.data.viewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.feeder.data.response.CountResponse
import com.example.feeder.data.response.PendingConsumerResponse
import com.example.feeder.data.response.TotalConsumerResponse
import com.example.feeder.data.repositories.DashboardRepository
import com.example.feeder.data.repositories.RequestStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class DashboardViewModel(
    private val repository: DashboardRepository
) : ViewModel() {

    private val _countResult =
        MutableStateFlow<RequestStatus<CountResponse>>(RequestStatus.Waiting)
    val countResult: StateFlow<RequestStatus<CountResponse>>
        get() = _countResult

    private val _consumerResult =
        MutableStateFlow<RequestStatus<TotalConsumerResponse>>(RequestStatus.Waiting)
    val consumerResult: StateFlow<RequestStatus<TotalConsumerResponse>> = _consumerResult

    private val _pendingResult =
        MutableStateFlow<RequestStatus<PendingConsumerResponse>>(RequestStatus.Waiting)
    val pendingResult: StateFlow<RequestStatus<PendingConsumerResponse>> = _pendingResult

    fun getConsumerCount(token: String) {
        viewModelScope.launch {
            _countResult.value = RequestStatus.Waiting
            try {
                repository.getConsumerCount(token).collect { result ->
                    _countResult.value = result
                }
            } catch (e: IOException) {
                _countResult.value = RequestStatus.Error("Network Error: ${e.localizedMessage}")
            } catch (e: HttpException) {
                _countResult.value = RequestStatus.Error("Server Error: ${e.code()}")
            } catch (e: Exception) {
                _countResult.value = RequestStatus.Error("Unexpected Error: ${e.localizedMessage}")
            }
        }
    }

    fun getTotalConsumer(token: String) {
        viewModelScope.launch {
            try {
                _consumerResult.value = RequestStatus.Waiting

                val response = repository.getTotalConsumer(token)

                if (response.isSuccessful && response.body() != null) {
                    _consumerResult.value = RequestStatus.Success(response.body()!!)
                } else {
                    _consumerResult.value = RequestStatus.Error("Error ${response.code()}")
                }

            } catch (e: Exception) {
                _consumerResult.value = RequestStatus.Error(e.message ?: "Network error")
            }
        }
    }

    fun getPendingConsumers(token: String) {
        viewModelScope.launch {
            _pendingResult.value = RequestStatus.Waiting

            try {
                val response = repository.getPendingConsumers(token)

                if (response.isSuccessful && response.body() != null) {
                    _pendingResult.value = RequestStatus.Success(response.body()!!)
                } else {
                    _pendingResult.value = RequestStatus.Error("Error ${response.code()}")
                }
            } catch (e: Exception) {
                _pendingResult.value = RequestStatus.Error(e.localizedMessage ?: "Something went wrong")
            }
        }
    }
}
