package com.custom.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class CustomKeyboardService : InputMethodService() {

    private enum class Mode { RU, EN, SYMBOLS, CALC, GAME, TRANSLATE }

    private var currentMode = Mode.RU
    private var isShift = false
    private lateinit var rootLayout: LinearLayout
    private lateinit var contentContainer: LinearLayout

    private var calcDisplay = ""
    private val board = Array(9) { "" }
    private var gameStatus = "Твой ход (X)"

    private val quickDict = mapOf(
        "кррр" to "Агент Пи на связи!",
        "к-р-р-р" to "Агент Пи на связи!",
        "перри" to "Perry the Platypus",
        "фуфелшмертц" to "Doofenshmirtz",
        "привет" to "hello", "hello" to "привет",
        "как дела" to "how are you", "how are you" to "как дела",
        "спасибо" to "thank you", "thank you" to "спасибо",
        "да" to "yes", "yes" to "да",
        "нет" to "no", "no" to "нет",
        "хорошо" to "good", "good" to "хорошо"
    )

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#005A5B"))
            setPadding(8, 10, 8, 14)
        }

        rootLayout.addView(buildTopToolbar())

        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(contentContainer)

        renderContent()
        return rootLayout
    }

    private fun buildTopToolbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 8)
        }

        val tools = listOf(
            "Кр-р-р" to { playPlatypusChatter() },
            "Копир" to { copyText() },
            "Встав" to { pasteText() },
            "◀" to { moveCursor(-1) },
            "▶" to { moveCursor(1) },
            "Слово⌫" to { deleteLastWord() },
            "Перевод" to { switchMode(Mode.TRANSLATE) },
            "Кальк" to { switchMode(Mode.CALC) },
            "X/O" to { switchMode(Mode.GAME) }
        )

        for ((label, action) in tools) {
            val btn = createStyledButton(label, 10f).apply {
                setPadding(2, 6, 2, 6)
                setOnClickListener { action() }
            }
            val lp = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                setMargins(2, 0, 2, 0)
            }
            bar.addView(btn, lp)
        }
        return bar
    }

    private fun playPlatypusChatter() {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_SYSTEM, 80)
            val handler = Handler(Looper.getMainLooper())
            for (i in 0..4) {
                handler.postDelayed({
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 45)
                }, (i * 75).toLong())
            }
            handler.postDelayed({ toneGen.release() }, 500)
        } catch (_: Exception) { }
        Toast.makeText(this, "Кр-р-р-р-р!", Toast.LENGTH_SHORT).show()
    }

    private fun switchMode(mode: Mode) {
        currentMode = if (currentMode == mode) Mode.RU else mode
        renderContent()
    }

    private fun renderContent() {
        contentContainer.removeAllViews()
        when (currentMode) {
            Mode.RU -> buildKeyboardRows(
                listOf(
                    listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
                    listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                    listOf("⇧", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "⌫")
                ),
                langLabel = "EN"
            )
            Mode.EN -> buildKeyboardRows(
                listOf(
                    listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                    listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫")
                ),
                langLabel = "RU"
            )
            Mode.SYMBOLS -> buildKeyboardRows(
                listOf(
                    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                    listOf("★", "♛", "⚡", "☢", "☯", "∞", "≈", "≠", "§", "™"),
                    listOf("«", "»", "—", "…", "¿", "¡", "¶", "©", "®", "⌫")
                ),
                langLabel = "АБВ"
            )
            Mode.CALC -> buildCalculator()
            Mode.GAME -> buildTicTacToe()
            Mode.TRANSLATE -> buildTranslator()
        }
    }

    private fun buildKeyboardRows(rows: List<List<String>>, langLabel: String) {
        for (row in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (key in row) {
                val displayKey = if (isShift && key.length == 1) key.uppercase() else key
                val weight = if (key == "⇧" || key == "⌫") 1.4f else 1f
                val btn = createStyledButton(displayKey, 16f).apply {
                    setOnClickListener { handleKeyPress(key) }
                }
                val lp = LinearLayout.LayoutParams(0, dp(46), weight).apply {
                    setMargins(3, 4, 3, 4)
                }
                rowLayout.addView(btn, lp)
            }
            contentContainer.addView(rowLayout)
        }

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val bottomKeys = listOf(
            (if (currentMode == Mode.SYMBOLS) "RU" else "★123") to 1.3f,
            langLabel to 1.2f,
            "ПРОБЕЛ" to 3.5f,
            "." to 1f,
            "⏎" to 1.5f
        )
        for ((label, weight) in bottomKeys) {
            val btn = createStyledButton(label, 14f).apply {
                setOnClickListener {
                    when (label) {
                        "★123" -> switchMode(Mode.SYMBOLS)
                        "RU", "АБВ" -> switchMode(Mode.RU)
                        "EN" -> switchMode(Mode.EN)
                        "ПРОБЕЛ" -> currentInputConnection?.commitText(" ", 1)
                        "." -> currentInputConnection?.commitText(".", 1)
                        "⏎" -> currentInputConnection?.commitText("\n", 1)
                    }
                }
            }
            val lp = LinearLayout.LayoutParams(0, dp(46), weight).apply {
                setMargins(3, 4, 3, 4)
            }
            bottomRow.addView(btn, lp)
        }
        contentContainer.addView(bottomRow)
    }

    private fun handleKeyPress(key: String) {
        val ic = currentInputConnection ?: return
        when (key) {
            "⇧" -> {
                isShift = !isShift
                renderContent()
            }
            "⌫" -> ic.deleteSurroundingText(1, 0)
            else -> {
                val out = if (isShift) key.uppercase() else key
                ic.commitText(out, 1)
                if (isShift) {
                    isShift = false
                    renderContent()
                }
            }
        }
    }

    private fun copyText() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        val textToCopy = if (!selected.isNullOrEmpty()) {
            selected.toString()
        } else {
            ic.getTextBeforeCursor(50, 0)?.toString() ?: ""
        }
        if (textToCopy.isNotEmpty()) {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("agent_p_clip", textToCopy))
            Toast.makeText(this, "Скопировано: $textToCopy", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pasteText() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.getItemAt(0)?.text
        if (!text.isNullOrEmpty()) {
            currentInputConnection?.commitText(text, 1)
        }
    }

    private fun moveCursor(offset: Int) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1000, 0)?.length ?: 0
        val newPos = (before + offset).coerceAtLeast(0)
        ic.setSelection(newPos, newPos)
    }

    private fun deleteLastWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(50, 0)?.toString() ?: return
        val trimmed = before.trimEnd()
        val lastSpace = trimmed.lastIndexOf(' ')
        val charsToDelete = if (lastSpace == -1) before.length else before.length - lastSpace - 1
        if (charsToDelete > 0) {
            ic.deleteSurroundingText(charsToDelete, 0)
        }
    }

    private fun buildCalculator() {
        val displayView = TextView(this).apply {
            text = calcDisplay.ifEmpty { "0" }
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.END
            setPadding(16, 8, 16, 8)
        }
        contentContainer.addView(displayView)

        val rows = listOf(
            listOf("7", "8", "9", "/"),
            listOf("4", "5", "6", "*"),
            listOf("1", "2", "3", "-"),
            listOf("C", "0", "=", "+")
        )for (row in rows) {
val rLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
for (btnText in row) {
val btn = createStyledButton(btnText, 16f).apply {
setOnClickListener {
when (btnText) {
"C" -> calcDisplay = ""
"=" -> calcDisplay = evalSimple(calcDisplay)
else -> calcDisplay += btnText
}
renderContent()
}
}
rLayout.addView(btn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { setMargins(3, 3, 3, 3) })
}
contentContainer.addView(rLayout)
}
val bottomBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
val btnInsert = createStyledButton("Вставить ответ", 14f).apply {
setOnClickListener {
if (calcDisplay.isNotEmpty()) currentInputConnection?.commitText(calcDisplay, 1)
}
}
val btnBack = createStyledButton("Назад", 14f).apply {
setOnClickListener { switchMode(Mode.RU) }
}
bottomBar.addView(btnInsert, LinearLayout.LayoutParams(0, dp(42), 2f).apply { setMargins(3, 4, 3, 4) })
bottomBar.addView(btnBack, LinearLayout.LayoutParams(0, dp(42), 1f).apply { setMargins(3, 4, 3, 4) })
contentContainer.addView(bottomBar)
}
private fun evalSimple(expr: String): String {
return try {
val ops = listOf('+', '-', '', '/')
val op = expr.firstOrNull { it in ops } ?: return expr
val parts = expr.split(op)
if (parts.size != 2) return expr
val a = parts[0].toDouble()
val b = parts[1].toDouble()
val res = when (op) {
'+' -> a + b
'-' -> a - b
'' -> a * b
'/' -> if (b != 0.0) a / b else 0.0
else -> 0.0
}
if (res % 1.0 == 0.0) res.toInt().toString() else String.format("%.2f", res)
} catch (_: Exception) {
"Ошибка"
}
}
private fun buildTicTacToe() {
val statusView = TextView(this).apply {
text = gameStatus
textSize = 15f
setTextColor(Color.WHITE)
gravity = Gravity.CENTER
setPadding(0, 4, 0, 6)
}
contentContainer.addView(statusView)
for (r in 0..2) {
val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
for (c in 0..2) {
val idx = r * 3 + c
val cell = createStyledButton(board[idx], 18f).apply {
setOnClickListener {
if (board[idx].isEmpty() && !gameStatus.contains("Победа") && !gameStatus.contains("Ничья")) {
board[idx] = "X"
if (checkWin("X")) {
gameStatus = "Победа X!"
} else if (board.none { it.isEmpty() }) {
gameStatus = "Ничья!"
} else {
val emptyIdx = board.indices.filter { board[it].isEmpty() }.randomOrNull()
if (emptyIdx != null) {
board[emptyIdx] = "O"
if (checkWin("O")) gameStatus = "Победа O!"
}
}
renderContent()
}
}
}
row.addView(cell, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(4, 3, 4, 3) })
}
contentContainer.addView(row)
}
val ctrlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
val btnReset = createStyledButton("Заново", 14f).apply {
setOnClickListener {
for (i in board.indices) board[i] = ""
gameStatus = "Твой ход (X)"
renderContent()
}
}
val btnBack = createStyledButton("К буквам", 14f).apply {
setOnClickListener { switchMode(Mode.RU) }
}
ctrlRow.addView(btnReset, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(4, 4, 4, 4) })
ctrlRow.addView(btnBack, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(4, 4, 4, 4) })
contentContainer.addView(ctrlRow)
}
private fun checkWin(p: String): Boolean {
val wins = listOf(
listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
listOf(0, 4, 8), listOf(2, 4, 6)
)
return wins.any { line -> line.all { board[it] == p } }
}
private fun buildTranslator() {
val lastText = currentInputConnection?.getTextBeforeCursor(50, 0)?.toString()?.trim() ?: ""
val lower = lastText.lowercase()
val quickResult = quickDict[lower]
val info = TextView(this).apply {
text = if (lastText.isEmpty()) "Наберите слово перед нажатием"
else "Текст: "$lastText"" + (if (quickResult != null) "\nПеревод: $quickResult" else "")
setTextColor(Color.WHITE)
textSize = 14f
gravity = Gravity.CENTER
setPadding(12, 12, 12, 12)
}
contentContainer.addView(info)
val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
if (quickResult != null) {
val btnReplace = createStyledButton("Заменить: $quickResult", 13f).apply {
setOnClickListener {
currentInputConnection?.deleteSurroundingText(lastText.length, 0)
currentInputConnection?.commitText(quickResult, 1)
switchMode(Mode.RU)
}
}
btnRow.addView(btnReplace, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(4, 4, 4, 4) })
}
val btnOnline = createStyledButton("Открыть Яндекс Переводчик", 13f).apply {
setOnClickListener {
val query = Uri.encode(lastText)
val intent = Intent(Intent.ACTION_VIEW, Uri.parse("yandex.ru")).apply {
addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
startActivity(intent)
}
}
btnRow.addView(btnOnline, LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(4, 4, 4, 4) })
contentContainer.addView(btnRow)
val btnBack = createStyledButton("Вернуться к клавиатуре", 14f).apply {
setOnClickListener { switchMode(Mode.RU) }
}
contentContainer.addView(btnBack, LinearLayout.LayoutParams(
LinearLayout.LayoutParams.MATCH_PARENT, dp(42)
).apply { setMargins(4, 6, 4, 4) })
}
private fun createStyledButton(label: String, textSizeSp: Float): Button {
return Button(this).apply {
text = label
isAllCaps = false
setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
setTextColor(Color.parseColor("#2B1400"))
typeface = Typeface.DEFAULT_BOLD
setBackgroundResource(R.drawable.key_bg)
setPadding(0, 0, 0, 0)
}
}
private fun dp(value: Int): Int {
return TypedValue.applyDimension(
TypedValue.COMPLEX_UNIT_DIP,
value.toFloat(),
resources.displayMetrics
).toInt()
}
}
