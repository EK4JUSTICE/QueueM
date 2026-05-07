package com.example.queuem.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.queuem.data.model.QueueRequest
import com.example.queuem.data.repository.QueueRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QueueViewModel(
    private val repository: QueueRepository = QueueRepository()
) : ViewModel() {

    val activeRequest: StateFlow<QueueRequest?> = repository.getActiveRequest()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _institutions = kotlinx.coroutines.flow.MutableStateFlow<List<com.example.queuem.ui.theme.Institute.Institution>>(emptyList())
    val institutions: StateFlow<List<com.example.queuem.ui.theme.Institute.Institution>> = _institutions

    private val _services = kotlinx.coroutines.flow.MutableStateFlow<List<com.example.queuem.ui.theme.Service.Service>>(emptyList())
    val services: StateFlow<List<com.example.queuem.ui.theme.Service.Service>> = _services

    init {
        fetchInstitutions()
    }

    fun fetchInstitutions() {
        viewModelScope.launch {
            val result = repository.getInstitutions()
            if (result.isSuccess) {
                _institutions.value = result.getOrDefault(emptyList())
            }
        }
    }

    private var currentInstitutionId: String? = null

    fun fetchServices(institutionId: String) {
        if (currentInstitutionId == institutionId && _services.value.isNotEmpty()) return
        
        currentInstitutionId = institutionId
        _services.value = emptyList()
        viewModelScope.launch {
            val result = repository.getServices(institutionId)
            if (result.isSuccess) {
                _services.value = result.getOrDefault(emptyList())
            }
        }
    }

    fun joinQueue(locationName: String, serviceName: String, currentLocation: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.joinQueue(locationName, serviceName, currentLocation)
            if (result.isSuccess) {
                onSuccess(result.getOrThrow())
            } else {
                onError(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        }
    }

    fun leaveQueue(requestId: String, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.leaveQueue(requestId)
            if (result.isSuccess) {
                onSuccess()
            } else {
                onError(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        }
    }
}
