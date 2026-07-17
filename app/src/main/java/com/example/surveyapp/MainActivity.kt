package com.example.surveyapp

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var questions: MutableList<Question>
    private val inputViews = mutableMapOf<String, () -> String?>()
    private lateinit var formContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        // Перестраиваем форму на случай, если вопросы были изменены в редакторе
        buildUi()
    }

    private fun buildUi() {
        questions = DataStore.loadQuestions(this)
        inputViews.clear()

        val root = ScrollView(this)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, pad, pad, pad)
        }
        root.addView(outer)

        val title = TextView(this).apply {
            text = "Опросник"
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(16))
        }
        outer.addView(title)

        formContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(formContainer)

        if (questions.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Список вопросов пуст. Нажмите \"Редактировать вопросы\", чтобы добавить их."
                setPadding(0, dp(8), 0, dp(8))
            }
            formContainer.addView(empty)
        } else {
            questions.forEach { q -> formContainer.addView(buildQuestionView(q)) }
        }

        val submitBtn = Button(this).apply {
            text = "Сохранить ответ в Excel"
            setPadding(0, dp(16), 0, dp(16))
            setOnClickListener { onSubmit() }
        }
        outer.addView(submitBtn)

        val editBtn = Button(this).apply {
            text = "Редактировать вопросы"
            setOnClickListener {
                startActivity(android.content.Intent(this@MainActivity, EditQuestionsActivity::class.java))
            }
        }
        outer.addView(spacer())
        outer.addView(editBtn)

        setContentView(root)
    }

    private fun buildQuestionView(q: Question): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }

        val label = TextView(this).apply {
            text = q.question
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        container.addView(label)

        when (q.type) {
            QuestionType.TEXT -> {
                val edit = EditText(this).apply {
                    hint = "Ваш ответ"
                }
                container.addView(edit)
                inputViews[q.question] = { edit.text.toString().trim() }
            }
            QuestionType.CHOICE -> {
                val radioGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
                q.options.forEach { option ->
                    val rb = RadioButton(this).apply { text = option }
                    radioGroup.addView(rb)
                }
                container.addView(radioGroup)
                inputViews[q.question] = {
                    val checkedId = radioGroup.checkedRadioButtonId
                    if (checkedId == -1) null
                    else (radioGroup.findViewById<RadioButton>(checkedId)).text.toString()
                }
            }
            QuestionType.SCALE -> {
                val radioGroup = RadioGroup(this).apply {
                    orientation = RadioGroup.HORIZONTAL
                    gravity = Gravity.START
                }
                for (v in q.min..q.max) {
                    val rb = RadioButton(this).apply {
                        text = v.toString()
                        setPadding(dp(4), 0, dp(16), 0)
                    }
                    radioGroup.addView(rb)
                }
                container.addView(radioGroup)
                inputViews[q.question] = {
                    val checkedId = radioGroup.checkedRadioButtonId
                    if (checkedId == -1) null
                    else (radioGroup.findViewById<RadioButton>(checkedId)).text.toString()
                }
            }
        }
        return container
    }

    private fun onSubmit() {
        if (questions.isEmpty()) {
            Toast.makeText(this, "Сначала добавьте хотя бы один вопрос", Toast.LENGTH_SHORT).show()
            return
        }

        val answers = LinkedHashMap<String, String>()
        var hasMissing = false
        questions.forEach { q ->
            val value = inputViews[q.question]?.invoke()
            if (value.isNullOrBlank()) {
                hasMissing = true
            } else {
                answers[q.question] = value
            }
        }

        if (hasMissing) {
            AlertDialog.Builder(this)
                .setTitle("Не все вопросы заполнены")
                .setMessage("Некоторые поля пусты. Сохранить ответ как есть?")
                .setPositiveButton("Сохранить") { _, _ -> saveAndOfferShare(answers) }
                .setNegativeButton("Отмена", null)
                .show()
        } else {
            saveAndOfferShare(answers)
        }
    }

    private fun saveAndOfferShare(answers: LinkedHashMap<String, String>) {
        DataStore.appendResponse(this, answers)
        val allResponses = DataStore.loadResponses(this)
        val xlsxBytes = XlsxWriter.build(allResponses)
        val uri = FileSaver.saveXlsxToDownloads(this, xlsxBytes)

        if (uri == null) {
            Toast.makeText(this, "Не удалось сохранить файл", Toast.LENGTH_LONG).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Ответ сохранён")
            .setMessage("Файл Опросник_результаты.xlsx обновлён в папке Downloads (всего ответов: ${allResponses.length()}).")
            .setPositiveButton("Поделиться") { _, _ ->
                startActivity(FileSaver.buildShareIntent(uri))
            }
            .setNegativeButton("Закрыть", null)
            .show()

        buildUi() // очищаем форму для следующего заполнения
    }

    private fun spacer(): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
