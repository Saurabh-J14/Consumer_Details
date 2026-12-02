package com.example.feeder.data.viewModel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.feeder.data.body.AddDtNameBody
import com.example.feeder.data.body.ConsumerBody
import com.example.feeder.data.body.ConsumerListBody
import com.example.feeder.data.response.AddDtNameResponse
import com.example.feeder.data.response.ConsumerResponse
import com.example.feeder.data.repositories.DropdownRepository
import com.example.feeder.data.repositories.RequestStatus
import kotlinx.coroutines.launch

class DropdownViewModel(
    private val repository: DropdownRepository
) : ViewModel() {

    // Substation
    private val _substationList = MutableLiveData<List<String>>()
    val substationList: LiveData<List<String>> = _substationList

    private val _substationErrorMessage = MutableLiveData<String>()
    val substationErrorMessage: LiveData<String> = _substationErrorMessage

    fun fetchSubstations(token: String) {
        viewModelScope.launch {
            try {
                val response = repository.getSubstation("Bearer $token")

                if (response.isSuccessful && response.body()?.resCode == 200) {
                    _substationList.value =
                        response.body()?.resData?.data ?: emptyList()
                } else {
                    _substationErrorMessage.value =
                        response.body()?.resMessage ?: "API Error"
                }
            } catch (e: Exception) {
                _substationErrorMessage.value = e.localizedMessage ?: "Unknown error"
            }
        }
    }

    fun clearSubstationList() {
        _substationList.value = emptyList()
    }

    // Feeder
    private val _feederList = MutableLiveData<List<String>>()
    val feederList: LiveData<List<String>> = _feederList

    private val _feederError = MutableLiveData<String>()
    val feederError: LiveData<String> = _feederError

    fun fetchFeederIds(token: String, substationName: String) {
        viewModelScope.launch {
            try {
                val response = repository.getFeederIds("Bearer $token", substationName)

                if (response.isSuccessful && response.body()?.resCode == 200) {
                    _feederList.value = response.body()?.resData?.data ?: emptyList()
                } else {
                    _feederError.value = response.body()?.resMessage ?: "API Error"
                }
            } catch (e: Exception) {
                _feederError.value = e.localizedMessage ?: "Something went wrong"
            }
        }
    }

    fun clearFeederList() {
        _feederList.value = emptyList()
    }

    // DT Name
    private val _dtNameList = MutableLiveData<List<String>>()
    val dtNameList: LiveData<List<String>> = _dtNameList

    private val _dtNameErrorMessage = MutableLiveData<String>()
    val dtNameErrorMessage: LiveData<String> = _dtNameErrorMessage

    fun fetchDtNames(token: String, feederId: String) {
        viewModelScope.launch {
            try {
                val response = repository.getDtNames("Bearer $token", feederId)

                if (response.isSuccessful && response.body()?.resCode == 200) {
                    _dtNameList.value = response.body()?.resData?.data ?: emptyList()
                } else {
                    _dtNameErrorMessage.value = response.body()?.resMessage ?: "DT API Error"
                }
            } catch (e: Exception) {
                _dtNameErrorMessage.value = e.localizedMessage ?: "Something went wrong"
            }
        }
    }

    fun clearDtNameList() {
        _dtNameList.value = emptyList()
    }

    // Add DT
    private val _addDtResult = MutableLiveData<Result<AddDtNameResponse>>()
    val addDtResult: LiveData<Result<AddDtNameResponse>> = _addDtResult

    fun addDt(token: String, body: AddDtNameBody) {
        viewModelScope.launch {
            try {
                val response = repository.addDtName(token, body)

                if (response.isSuccessful && response.body() != null) {
                    val result = response.body()!!

                    if (result.resCode == 200) {
                        _addDtResult.postValue(Result.success(result))
                    } else {
                        _addDtResult.postValue(
                            Result.failure(Exception(result.resMessage))
                        )
                    }
                } else {
                    _addDtResult.postValue(
                        Result.failure(Exception("Server error"))
                    )
                }
            } catch (e: Exception) {
                _addDtResult.postValue(Result.failure(e))
            }
        }
    }

    // Consumer list (by feeder)
    private val _consumerList = MutableLiveData<List<String>>()
    val consumerList: LiveData<List<String>> = _consumerList

    fun fetchConsumerList(token: String, feederId: String) {
        val body = ConsumerListBody(feederId)
        val authToken = "Bearer $token"

        viewModelScope.launch {
            try {
                val response = repository.getConsumerList(authToken, body)

                if (response.isSuccessful && response.body() != null) {
                    _consumerList.postValue(response.body()!!.resData.data)
                } else {
                    _consumerList.postValue(emptyList())
                }
            } catch (e: Exception) {
                _consumerList.postValue(emptyList())
            }
        }
    }

    // Consumer detail (by consumer number)
    val isLoading = MutableLiveData<Boolean>()
    val errorMessage = MutableLiveData<String>()
    val consumerData = MutableLiveData<ConsumerResponse.ResData.Data>()

    fun fetchConsumer(token: String, consumerNumber: String, dtcName: String) {
        viewModelScope.launch {
            repository.getConsumerFlow(token, ConsumerBody(consumerNumber, dtcName))
                .collect { status ->
                    when (status) {
                        is RequestStatus.Waiting -> isLoading.value = true
                        is RequestStatus.Success -> {
                            isLoading.value = false
                            consumerData.value = status.data
                        }
                        is RequestStatus.Error -> {
                            isLoading.value = false
                            errorMessage.value = status.message
                        }
                    }
                }
        }
    }

    // DT delete
    private val _deleteResult = MutableLiveData<Result<String>>()
    val deleteResult: LiveData<Result<String>> = _deleteResult

    fun deleteDt(token: String, dtName: String) {
        viewModelScope.launch {
            try {
                val response = repository.deleteDt(token, dtName)

                when {
                    response.isSuccessful && response.body()?.resCode == 200 -> {
                        val msg = response.body()?.resData?.data
                            ?: response.body()?.resMessage
                            ?: "Deleted Successfully"

                        _deleteResult.postValue(Result.success(msg))
                    }

                    response.code() == 401 ->
                        _deleteResult.postValue(
                            Result.failure(Exception("Session expired"))
                        )

                    else ->
                        _deleteResult.postValue(
                            Result.failure(
                                Exception(response.body()?.resMessage ?: "Delete failed")
                            )
                        )
                }
            } catch (e: Exception) {
                _deleteResult.postValue(
                    Result.failure(Exception(e.localizedMessage ?: "Network error"))
                )
            }
        }
    }
}
