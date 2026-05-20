package com.example.dailybloom

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val JSON = "application/json".toMediaType()
private val client: OkHttpClient by lazy { OkHttpClient() }
private val llmClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .readTimeout(3, TimeUnit.MINUTES)
        .build()
}
private val BASE_URL = "https://kcits970.org/"

suspend fun apiRequestSignup(email: String, username: String, password: String): User? =
    withContext(Dispatchers.IO) {
        val body =
            buildJsonBody("email" to email, "username" to username, "password" to password)
        val request = buildPostRequest("$BASE_URL/add-user", body)
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val jsonObject = JSONObject(response.body.string())
                    if (jsonObject.getInt("status") == 0)
                        parseUserFromJSONObject(jsonObject.getJSONObject("user"))
                    else null
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

suspend fun apiValidateUser(email: String, password: String): User? = withContext(Dispatchers.IO) {
    val body = buildJsonBody("email" to email, "password" to password)
    val request = buildPostRequest("$BASE_URL/find-user", body)
    try {
        client.newCall(request).execute().use { response ->
            val jsonObject = JSONObject(response.body.string())
            if (jsonObject.getInt("status") == 0)
                parseUserFromJSONObject(jsonObject.getJSONObject("user"))
            else null
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

suspend fun apiGetAllHabits(user: User): List<Habit>? = withContext(Dispatchers.IO) {
    val body = buildJsonBody("user_id" to user.id)
    val request = buildPostRequest("$BASE_URL/get-all-habits", body)
    try {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val jsonObject = JSONObject(response.body.string())
                if (jsonObject.getInt("status") == 0) {
                    val habitsArray = jsonObject.getJSONArray("habits")
                    (0 until habitsArray.length()).map {
                        parseHabitFromJSONObject(
                            habitsArray.getJSONObject(
                                it
                            )
                        )
                    }
                } else null
            } else null
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

suspend fun apiGetChecklist(user: User): Pair<List<Habit>, List<ChecklistEntry>>? =
    withContext(Dispatchers.IO) {
        val body = buildJsonBody("user_id" to user.id)
        val request = buildPostRequest("$BASE_URL/get-checklist", body)
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val jsonObject = JSONObject(response.body.string())
                    if (jsonObject.getInt("status") == 0) {
                        val habitsArray = jsonObject.getJSONArray("habits")
                        val entriesArray = jsonObject.getJSONArray("entries")
                        Pair(
                            (0 until habitsArray.length()).map {
                                parseHabitFromJSONObject(
                                    habitsArray.getJSONObject(it)
                                )
                            },
                            (0 until entriesArray.length()).map {
                                parseChecklistEntryFromJSONObject(
                                    entriesArray.getJSONObject(it)
                                )
                            }
                        )
                    } else null
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

data class GrowthData(
    val totalCompleted: Int,
    val perfectDays: Int,
    val streakDays: Int
)

suspend fun apiGetGrowthData(userId: Int): GrowthData? = withContext(Dispatchers.IO) {
    val body    = buildJsonBody("user_id" to userId)
    val request = buildPostRequest("$BASE_URL/get-growth-data", body)
    try {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val json = JSONObject(response.body.string())
            if (json.getInt("status") != 0) return@withContext null
            GrowthData(
                totalCompleted = json.getInt("total_completed"),
                perfectDays    = json.getInt("perfect_days"),
                streakDays     = json.getInt("streak_days")
            )
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

data class WeekDayData(val label: String, val total: Int, val completed: Int) {
    val rate: Float get() = if (total == 0) 0f else completed.toFloat() / total
}

data class TrendPoint(val label: String, val rate: Int)

data class HabitStat(
    val habitId: Int,
    val name: String,
    val total: Int,
    val completed: Int,
    val rate: Int
) {
    val failCount: Int get() = total - completed
}

data class ReportData(
    val monthlyRate: Int,
    val totalCompleted: Int,
    val weekData: List<WeekDayData>,
    val trendData: List<TrendPoint>,
    val habitStats: List<HabitStat>
)

suspend fun apiGetReport(userId: Int, year: Int, month: Int): ReportData? =
    withContext(Dispatchers.IO) {
        val body = buildJsonBody("user_id" to userId, "year" to year, "month" to month)
        val request = buildPostRequest("$BASE_URL/get-report", body)
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body.string())
                if (json.getInt("status") != 0) return@withContext null

                val weekArr = json.getJSONArray("week_data")
                val weekData = (0 until weekArr.length()).map {
                    val o = weekArr.getJSONObject(it)
                    WeekDayData(o.getString("label"), o.getInt("total"), o.getInt("completed"))
                }

                val trendArr = json.getJSONArray("trend_data")
                val trendData = (0 until trendArr.length()).map {
                    val o = trendArr.getJSONObject(it)
                    TrendPoint(o.getString("label"), o.getInt("rate"))
                }

                val habitArr = json.getJSONArray("habit_stats")
                val habitStats = (0 until habitArr.length()).map {
                    val o = habitArr.getJSONObject(it)
                    HabitStat(
                        habitId   = o.getInt("habit_id"),
                        name      = o.getString("name"),
                        total     = o.getInt("total"),
                        completed = o.getInt("completed"),
                        rate      = o.getInt("rate")
                    )
                }

                ReportData(
                    monthlyRate    = json.getInt("monthly_rate"),
                    totalCompleted = json.getInt("total_completed"),
                    weekData       = weekData,
                    trendData      = trendData,
                    habitStats     = habitStats
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

data class DayCompletion(
    val date: String,   // "YYYY-MM-DD"
    val total: Int,
    val completed: Int
) {
    val day: Int get() = date.split("-")[2].toInt()
    val completionRate: Int get() = if (total == 0) 0 else (completed * 100 / total)
    val isPerfect: Boolean get() = total > 0 && completed == total
    val hasActivity: Boolean get() = total > 0
}

suspend fun apiGetMonthCalendar(userId: Int, year: Int, month: Int): List<DayCompletion>? =
    withContext(Dispatchers.IO) {
        val body = buildJsonBody("user_id" to userId, "year" to year, "month" to month)
        val request = buildPostRequest("$BASE_URL/get-month-calendar", body)
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body.string())
                    if (json.getInt("status") == 0) {
                        val arr = json.getJSONArray("days")
                        (0 until arr.length()).map {
                            val obj = arr.getJSONObject(it)
                            DayCompletion(
                                date = obj.getString("date"),
                                total = obj.getInt("total"),
                                completed = obj.getInt("completed")
                            )
                        }
                    } else null
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

suspend fun apiAddHabit(userId: Int, name: String, description: String, schedule: List<Int>): Habit? =
    withContext(Dispatchers.IO) {
        val body = buildJsonBody(
            "user_id" to userId,
            "name" to name,
            "description" to description,
            "schedule" to org.json.JSONArray(schedule)
        )
        val request = buildPostRequest("$BASE_URL/add-habit", body)
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body.string())
                    if (json.getInt("status") == 0)
                        parseHabitFromJSONObject(json.getJSONObject("habit"))
                    else null
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

suspend fun apiEditHabit(id: Int, userId: Int, name: String, description: String, schedule: List<Int>): Habit? =
    withContext(Dispatchers.IO) {
        val body = buildJsonBody(
            "id" to id,
            "user_id" to userId,
            "name" to name,
            "description" to description,
            "schedule" to org.json.JSONArray(schedule)
        )
        val request = buildPostRequest("$BASE_URL/edit-habit", body)
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body.string())
                    if (json.getInt("status") == 0)
                        parseHabitFromJSONObject(json.getJSONObject("habit"))
                    else null
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

suspend fun apiRemoveHabit(habitId: Int): Boolean = withContext(Dispatchers.IO) {
    val body = buildJsonBody("id" to habitId)
    val request = buildPostRequest("$BASE_URL/remove-habit", body)
    try {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful)
                JSONObject(response.body.string()).getInt("status") == 0
            else false
        }
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

suspend fun apiToggleEntry(entryId: Int, checked: Boolean): Boolean = withContext(Dispatchers.IO) {
    val body = buildJsonBody("entry_id" to entryId, "checked" to checked)
    val request = buildPostRequest("$BASE_URL/toggle-entry", body)
    try {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val jsonObject = JSONObject(response.body.string())
                jsonObject.getInt("status") == 0
            } else false
        }
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

private fun parseUserFromJSONObject(jsonObject: JSONObject): User {
    return User(
        id = jsonObject.optInt("id"),
        email = jsonObject.optString("email"),
        username = jsonObject.optString("username"),
        createdAt = jsonObject.optString("created_at"),
        isFirstLogin = jsonObject.optBoolean("is_first_login")
    )
}

private fun parseHabitFromJSONObject(jsonObject: JSONObject): Habit {
    return Habit(
        id = jsonObject.optInt("id"),
        userId = jsonObject.optInt("user_id"),
        name = jsonObject.optString("name"),
        description = jsonObject.optString("description"),
        schedule = jsonObject.getJSONArray("schedule").let { arr ->
            (0 until arr.length()).map { arr.getInt(it) }
        },
        createdAt = jsonObject.optString("created_at"),
        deletedAt = jsonObject.optString("deleted_at")
    )
}

private fun parseChecklistEntryFromJSONObject(jsonObject: JSONObject): ChecklistEntry {
    return ChecklistEntry(
        id = jsonObject.optInt("id"),
        checklistId = jsonObject.optInt("checklist_id"),
        habitId = jsonObject.optInt("habit_id"),
        checked = jsonObject.optBoolean("checked"),
        checkedAt = jsonObject.optString("checked_at")
    )
}

suspend fun apiQueryLLM(userId: Int, message: String, onToken: (String) -> Unit) = withContext(Dispatchers.IO) {
    val body = buildJsonBody("user_id" to userId, "message" to message)
    val request = buildPostRequest("$BASE_URL/query-llm", body)
    try {
        llmClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                onToken("서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.")
                return@withContext
            }
            val source = response.body.source()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data: ")) continue
                val payload = line.removePrefix("data: ")
                if (payload == "[DONE]") break
                val token = JSONObject(payload).optString("t")
                if (token.isNotEmpty()) onToken(token)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        onToken("네트워크 오류가 발생했어요. 인터넷 연결을 확인해 주세요.")
    }
}

data class ChatMessageData(val role: String, val content: String, val createdAt: String)

suspend fun apiGetChatMessages(userId: Int): List<ChatMessageData>? = withContext(Dispatchers.IO) {
    val body = buildJsonBody("user_id" to userId)
    val request = buildPostRequest("$BASE_URL/get-chat-messages", body)
    try {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val json = JSONObject(response.body.string())
            if (json.getInt("status") != 0) return@withContext null
            val arr = json.getJSONArray("messages")
            (0 until arr.length()).map {
                val obj = arr.getJSONObject(it)
                ChatMessageData(
                    role = obj.getString("role"),
                    content = obj.getString("content"),
                    createdAt = obj.getString("created_at")
                )
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

suspend fun apiClearChat(userId: Int): Boolean = withContext(Dispatchers.IO) {
    val body = buildJsonBody("user_id" to userId)
    val request = buildPostRequest("$BASE_URL/clear-chat", body)
    try {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext false
            JSONObject(response.body.string()).getInt("status") == 0
        }
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}


private fun buildJsonBody(vararg pairs: Pair<String, Any>): RequestBody {
    val json = JSONObject().apply {
        pairs.forEach { (key, value) -> put(key, value) }
    }.toString()
    return json.toRequestBody(JSON)
}

private fun buildPostRequest(url: String, body: RequestBody): Request {
    return Request.Builder()
        .url(url)
        .post(body)
        .build()
}