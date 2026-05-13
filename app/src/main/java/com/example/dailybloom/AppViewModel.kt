package com.example.dailybloom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel : ViewModel() {
    private val _loginUiState = MutableStateFlow(LoginUiState())
    val loginUiState = _loginUiState.asStateFlow()

    private val _signupUiState = MutableStateFlow(SignupUiState())
    val signupUiState = _signupUiState.asStateFlow()

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user.asStateFlow()

    private val _habits = MutableStateFlow<List<Habit>?>(null)
    val habits: StateFlow<List<Habit>?> = _habits.asStateFlow()

    private val _entries = MutableStateFlow<List<ChecklistEntry>?>(null)
    val entries: StateFlow<List<ChecklistEntry>?> = _entries.asStateFlow()

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _loginUiState.value = LoginUiState(isLoading = true)
            _user.value = apiValidateUser(email, password)

            if (_user.value == null) {
                _loginUiState.value = LoginUiState(errorMessage = "이메일 또는 비밀번호가 올바르지 않습니다.")
            } else {
                _user.value?.let {
                    val userData = apiGetChecklist(it)
                    _habits.value = userData?.first
                    _entries.value = userData?.second
                }
                _loginUiState.value = LoginUiState()
            }
        }
    }

    fun refreshChecklist() {
        viewModelScope.launch {
            _user.value?.let {
                val userData = apiGetChecklist(it)
                _habits.value = userData?.first
                _entries.value = userData?.second
            }
        }
    }

    fun setLoginUiState(state: LoginUiState = LoginUiState()) {
        _loginUiState.value = state
    }

    fun signup(email: String, username: String, password: String) {
        viewModelScope.launch {
            setSignupUiState(SignupUiState(isLoading = true))
            val user = apiRequestSignup(email, username, password)
            setSignupUiState(if (user == null)
                SignupUiState(errorMessage = "회원가입에 실패했습니다.")
            else
                SignupUiState(createdUser = user))
        }
    }

    fun setSignupUiState(state: SignupUiState = SignupUiState()) {
        _signupUiState.value = state
    }

    fun logout() {
        _user.value = null
        _habits.value = null
        _entries.value = null
    }

    fun toggleEntry(entryId: Int, checked: Boolean) {
        viewModelScope.launch {
            _entries.value = _entries.value?.map {
                if (it.id == entryId) it.copy(checked = checked) else it
            }
            if (!apiToggleEntry(entryId, checked)) {
                _entries.value = _entries.value?.map {
                    if (it.id == entryId) it.copy(checked = !checked) else it
                }
            }
        }
    }

    /*
    suspend fun addHabit(name: String, description: String, schedule: List<Int>) {
        val user = _user.value ?: return
        addHabit(user.id, name, description, schedule)
        refreshHabits()
    }

    suspend fun removeHabit(habitId: Int) {
        removeHabit(habitId)
        refreshHabits()
    }
     */
}