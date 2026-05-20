package com.example.dailybloom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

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

    private val _monthCalendar = MutableStateFlow<Map<Int, DayCompletion>>(emptyMap())
    val monthCalendar: StateFlow<Map<Int, DayCompletion>> = _monthCalendar.asStateFlow()

    private val _growthData = MutableStateFlow<GrowthData?>(null)
    val growthData: StateFlow<GrowthData?> = _growthData.asStateFlow()

    fun fetchGrowthData() {
        val user = _user.value ?: return
        viewModelScope.launch {
            _growthData.value = apiGetGrowthData(user.id)
        }
    }

    private val _reportData = MutableStateFlow<ReportData?>(null)
    val reportData: StateFlow<ReportData?> = _reportData.asStateFlow()

    fun fetchReport(year: Int, month: Int) {
        val user = _user.value ?: return
        viewModelScope.launch {
            _reportData.value = apiGetReport(user.id, year, month)
        }
    }

    fun fetchMonthCalendar(year: Int, month: Int) {
        val user = _user.value ?: return
        viewModelScope.launch {
            val days = apiGetMonthCalendar(user.id, year, month)
            if (days != null) {
                _monthCalendar.value = days.associateBy { it.day }
            }
        }
    }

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
                    loadChatHistory(it.id)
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
        _chatMessages.value = emptyList()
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

    // ── Chat ─────────────────────────────────────────────────────────────────

    private val _chatMessages = MutableStateFlow<List<Message>>(emptyList())
    val chatMessages: StateFlow<List<Message>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private fun parseChatTimestamp(createdAt: String): String = try {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val date = sdf.parse(createdAt.take(19))
        SimpleDateFormat("a h:mm", Locale.KOREAN).format(date!!)
    } catch (e: Exception) {
        ""
    }

    private fun loadChatHistory(userId: Int) {
        viewModelScope.launch {
            val history = apiGetChatMessages(userId) ?: return@launch
            _chatMessages.value = history.map { msg ->
                Message(
                    text = msg.content,
                    isSent = msg.role == "user",
                    timestamp = parseChatTimestamp(msg.createdAt)
                )
            }
        }
    }

    fun sendChatMessage(text: String) {
        val user = _user.value ?: return
        if (text.isBlank() || _isChatLoading.value) return
        _chatMessages.value = _chatMessages.value + Message(text, isSent = true)
        _isChatLoading.value = true
        viewModelScope.launch {
            var firstToken = true
            apiQueryLLM(user.id, text) { token ->
                if (firstToken) {
                    _chatMessages.value = _chatMessages.value + Message(token, isSent = false)
                    _isChatLoading.value = false
                    firstToken = false
                } else {
                    val list = _chatMessages.value.toMutableList()
                    val last = list.last()
                    list[list.lastIndex] = last.copy(text = last.text + token)
                    _chatMessages.value = list
                }
            }
            if (firstToken) {
                _chatMessages.value = _chatMessages.value + Message("죄송해요, 지금은 응답하기 어려워요.", isSent = false)
            }
            _isChatLoading.value = false
        }
    }

    fun clearChat() {
        val user = _user.value ?: return
        _chatMessages.value = emptyList()
        _isChatLoading.value = false
        viewModelScope.launch { apiClearChat(user.id) }
    }

    // ── Habits ────────────────────────────────────────────────────────────────

    fun addHabit(name: String, description: String, schedule: List<Int>) {
        val user = _user.value ?: return
        viewModelScope.launch {
            apiAddHabit(user.id, name, description, schedule)
            refreshChecklist()
        }
    }

    fun editHabit(id: Int, name: String, description: String, schedule: List<Int>) {
        val user = _user.value ?: return
        viewModelScope.launch {
            apiEditHabit(id, user.id, name, description, schedule)
            refreshChecklist()
        }
    }

    fun deleteHabit(habitId: Int) {
        viewModelScope.launch {
            if (apiRemoveHabit(habitId)) refreshChecklist()
        }
    }
}