package com.example.dailybloom

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppViewModel(private val repository: AppRepository = AppRepository()): ViewModel() {

    private val _user = MutableStateFlow(emptyUser)
    val user: StateFlow<User> = _user.asStateFlow()

    suspend fun loadUser(email: String) {
        val fetchedUser = repository.queryUser(email)
        if (fetchedUser != null)
            _user.value = fetchedUser
    }

    suspend fun queryLLM(query: String): String? {
        return repository.queryLLM(query)
    }

    fun clearUser() {
        _user.value = emptyUser
    }
}