package com.example.dailybloom

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private val JSON = "application/json".toMediaType()
private val client: OkHttpClient by lazy { OkHttpClient() }
private val BASE_URL = "http://192.168.55.97:8080"
/*
IMPORTANT NOTE:
The ip portion of BASE_URL should be 10.0.2.2 if you are using the emulator.
Otherwise, make sure that your device is connected under the same network as the host, and use the host's local ip.
Please be cautious to not commit code containing your local ip.
 */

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

// the LLM api needs some adjustments, keep in mind that this design isn't very good.
suspend fun apiQueryLLM(query: String): String = withContext(Dispatchers.IO) {
    val body = buildJsonBody("query" to query)
    val request = buildPostRequest("$BASE_URL/query-llm", body)
    try {
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val jsonObject = JSONObject(response.body.string())
                jsonObject.optString("message")
            } else ""
        }
    } catch (e: Exception) {
        e.printStackTrace()
        ""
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