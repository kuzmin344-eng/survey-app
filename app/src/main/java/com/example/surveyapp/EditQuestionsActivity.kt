package com.example.surveyapp

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class EditQuestionsActivity : AppCompatActivity() {

    private lateinit var questions: MutableList<Question>
    private lateinit var listContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        questions = DataStore.loadQuestions(this)
        buildUi()
    }

    private fun buildUi() {
        val root = ScrollView(this)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, pad, pad, pad)
        }
        root.addView(outer)

        val title = TextView(this).apply {
            text = "Вопросы опросника"
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(16))
        }
        outer.addView(title)

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(listContainer)
        refreshList()

        val addBtn = Button(this).apply {
            text = "+ Добавить вопрос"
            setOnClickListener { showAddQuestionDialog() }
        }
        outer.addView(addBtn)

        val doneBtn = Button(this).apply {
            text = "Готово"
            setOnClickListener { finish() }
        }
        outer.addView(doneBtn)

        setContentView(root)
    }

    private fun refreshList() {
        listContainer.removeAllViews()
        if (questions.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "Вопросов пока нет"
                setPadding(0, dp(8), 0, dp(8))
            })
        }
        questions.forEachIndexed { index, q ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8), 0, dp(8))
            }
            val label = TextView(this).apply {
                text = "${index + 1}. ${q.question}  [${typeLabel(q.type)}]"
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val deleteBtn = Button(this).apply {
                text = "Удалить"
                setOnClickListener {
                    questions.removeAt(index)
                    DataStore.saveQuestions(this@EditQuestionsActivity, questions)
                    refreshList()
                }
            }
            row.addView(label)
            row.addView(deleteBtn)
            listContainer.addView(row)
        }
    }

    private fun typeLabel(type: QuestionType): String = when (type) {
        QuestionType.TEXT -> "текст"
        QuestionType.CHOICE -> "выбор"
        QuestionType.SCALE -> "шкала"
    }

    private fun showAddQuestionDialog() {
        val dialogView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, pad, pad, pad)
        }

        val questionInput = EditText(this).apply { hint = "Текст вопроса" }
        dialogView.addView(questionInput)

        val typeSpinner = Spinner(this)
        val typeAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            arrayOf("Текст (свободный ответ)", "Выбор из вариантов", "Шкала (например 1-5)"))
        typeSpinner.adapter = typeAdapter
        dialogView.addView(typeSpinner)

        val optionsInput = EditText(this).apply {
            hint = "Варианты через запятую (для типа \"Выбор\")"
        }
        dialogView.addView(optionsInput)

        val scaleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val minInput = EditText(this).apply {
            hint = "Мин."
            setText("1")
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val maxInput = EditText(this).apply {
            hint = "Макс."
            setText("5")
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        scaleRow.addView(minInput)
        scaleRow.addView(maxInput)
        dialogView.addView(scaleRow)

        AlertDialog.Builder(this)
            .setTitle("Новый вопрос")
            .setView(dialogView)
            .setPositiveButton("Добавить") { _, _ ->
                val text = questionInput.text.toString().trim()
                if (text.isEmpty()) {
                    Toast.makeText(this, "Введите текст вопроса", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val type = when (typeSpinner.selectedItemPosition) {
                    1 -> QuestionType.CHOICE
                    2 -> QuestionType.SCALE
                    else -> QuestionType.TEXT
                }
                val options = optionsInput.text.toString()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val min = minInput.text.toString().toIntOrNull() ?: 1
                val max = maxInput.text.toString().toIntOrNull() ?: 5

                val newQuestion = Question(
                    id = "q_${System.currentTimeMillis()}",
                    type = type,
                    question = text,
                    options = options,
                    min = min,
                    max = max
                )
                questions.add(newQuestion)
                DataStore.saveQuestions(this, questions)
                refreshList()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
