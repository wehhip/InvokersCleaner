package com.invokers.cleaner

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var presetManager: FilterPresetManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        presetManager = FilterPresetManager(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }

        val title = TextView(this).apply {
            text = "Invokers: Оптовый автокликер (Galaxy S25)"
            textSize = 18f
        }

        val btnAccessibility = Button(this).apply {
            text = "1. Включить службу автокликера (Спец. возможности)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val inputName = EditText(this).apply {
            hint = "Название фильтра (например: Мой Фарм)"
        }

        val inputCode = EditText(this).apply {
            hint = "Вставь ссылку с GGNoLuck или JSON-правило"
        }

        val btnPasteImport = Button(this).apply {
            text = "2. Импортировать из буфера обмена"
            setOnClickListener {
                val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = clip.primaryClip?.getItemAt(0)?.text?.toString() ?: inputCode.text.toString()
                if (text.isNotBlank()) {
                    val name = inputName.text.toString().ifBlank { "Пресет GGNoLuck" }
                    val saved = presetManager.importFromClipboardText(name, text)
                    Toast.makeText(this@MainActivity, "Добавлен и активирован: ${saved.name}", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this@MainActivity, "Буфер обмена пуст!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val info = TextView(this).apply {
            text = "\nИнструкция:\n" +
                   "1. Нажми кнопку 1 и включи InvokersCleaner в Спец. возможностях.\n" +
                   "2. Открой игру -> Інвентар -> ПРОДАЖ / РОЗБІР.\n" +
                   "3. Нажми сверху ▶ ОПТОВАЯ ЧИСТКА — бот сам отсортирует 24 слота на Меморій и Золото."
            textSize = 14f
        }

        root.addView(title)
        root.addView(btnAccessibility)
        root.addView(inputName)
        root.addView(inputCode)
        root.addView(btnPasteImport)
        root.addView(info)

        setContentView(root)
    }
}
