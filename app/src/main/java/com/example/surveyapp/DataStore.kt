package com.example.surveyapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Отвечает за хранение списка вопросов (редактируемых пользователем)
 * и уже собранных ответов (для последующей выгрузки в Excel).
 */
object DataStore {

    private const val PREFS_NAME = "survey_prefs"
    private const val KEY_QUESTIONS = "questions_json"
    private const val RESPONSES_FILE = "responses.json"

    fun loadQuestions(context: Context): MutableList<Question> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_QUESTIONS, null)
        return if (saved != null) {
            QuestionListSerializer.fromJsonString(saved).toMutableList()
        } else {
            // Первый запуск — загружаем вопросы по умолчанию из assets
            val defaultJson = context.assets.open("questions.json").bufferedReader().use { it.readText() }
            val questions = QuestionListSerializer.fromJsonString(defaultJson).toMutableList()
            saveQuestions(context, questions)
            questions
        }
    }

    fun saveQuestions(context: Context, questions: List<Question>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_QUESTIONS, QuestionListSerializer.toJsonString(questions)).apply()
    }

    private fun responsesFile(context: Context): File = File(context.filesDir, RESPONSES_FILE)

    /** Каждый ответ — это JSONObject { "_timestamp": "...", "<questionText>": "<answer>", ... } */
    fun loadResponses(context: Context): JSONArray {
        val file = responsesFile(context)
        if (!file.exists()) return JSONArray()
        return try {
            JSONArray(file.readText())
        } catch (e: Exception) {
            JSONArray()
        }
    }

    fun appendResponse(context: Context, answers: LinkedHashMap<String, String>) {
        val responses = loadResponses(context)
        val obj = JSONObject()
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        obj.put("_timestamp", sdf.format(java.util.Date()))
        answers.forEach { (question, answer) -> obj.put(question, answer) }
        responses.put(obj)
        responsesFile(context).writeText(responses.toString())
    }

    fun clearResponses(context: Context) {
        val file = responsesFile(context)
        if (file.exists()) file.delete()
    }
}
