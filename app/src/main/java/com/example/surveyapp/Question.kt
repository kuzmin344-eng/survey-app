package com.example.surveyapp

import org.json.JSONArray
import org.json.JSONObject

/**
 * Типы вопросов, поддерживаемые опросником.
 */
enum class QuestionType {
    TEXT, CHOICE, SCALE;

    companion object {
        fun fromString(value: String): QuestionType = when (value.lowercase()) {
            "choice" -> CHOICE
            "scale" -> SCALE
            else -> TEXT
        }
    }
}

data class Question(
    val id: String,
    val type: QuestionType,
    val question: String,
    val options: List<String> = emptyList(),
    val min: Int = 1,
    val max: Int = 5
) {
    fun toJson(): JSONObject {
        val obj = JSONObject()
        obj.put("id", id)
        obj.put("type", type.name.lowercase())
        obj.put("question", question)
        if (type == QuestionType.CHOICE) {
            obj.put("options", JSONArray(options))
        }
        if (type == QuestionType.SCALE) {
            obj.put("min", min)
            obj.put("max", max)
        }
        return obj
    }

    companion object {
        fun fromJson(obj: JSONObject): Question {
            val type = QuestionType.fromString(obj.optString("type", "text"))
            val options = mutableListOf<String>()
            obj.optJSONArray("options")?.let { arr ->
                for (i in 0 until arr.length()) options.add(arr.getString(i))
            }
            return Question(
                id = obj.optString("id", "q_${System.currentTimeMillis()}"),
                type = type,
                question = obj.optString("question", ""),
                options = options,
                min = obj.optInt("min", 1),
                max = obj.optInt("max", 5)
            )
        }
    }
}

/** Утилиты для преобразования списка вопросов в/из JSON-строки. */
object QuestionListSerializer {
    fun toJsonString(questions: List<Question>): String {
        val arr = JSONArray()
        questions.forEach { arr.put(it.toJson()) }
        return arr.toString()
    }

    fun fromJsonString(jsonString: String): List<Question> {
        val arr = JSONArray(jsonString)
        val result = mutableListOf<Question>()
        for (i in 0 until arr.length()) {
            result.add(Question.fromJson(arr.getJSONObject(i)))
        }
        return result
    }
}
