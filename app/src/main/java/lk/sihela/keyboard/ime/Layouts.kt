package lk.sihela.keyboard.ime

/** Special key codes. Printable keys use their character code. */
object Code {
    const val SHIFT = -1
    const val DELETE = -2
    const val ENTER = -3
    const val SYMBOLS = -4     // ?123
    const val ALPHA = -5       // ABC
    const val SYMBOLS2 = -6    // symbols page 2
    const val SYMBOLS3 = -9    // symbols page 3
    const val LANG = -7        // සිං / EN
    const val EMOJI = -8
    const val SPACER = -100    // invisible gap
    const val SPACE = ' '.code
}

class Key(
    val code: Int,
    val label: String = if (code > 0) String(Character.toChars(code)) else "",
    val width: Float = 1f,
    /** Long-press options. The first one is also shown as the small corner hint. */
    val popup: List<String> = emptyList(),
    /** Text committed instead of [code] (for multi-char keys like "රු."). */
    val text: String? = null,
    /** Action fired on long press when there is no [popup] (e.g. comma opens emoji). */
    val longPressCode: Int? = null,
    /** Wijesekara: what the key types with shift (the label types without). */
    val shiftText: String? = null,
) {
    /** A Wijesekara letter key. */
    val isSinhalaLetter: Boolean get() = shiftText != null
    val isChar: Boolean get() = code > 0
    val isFunction: Boolean get() = code < 0 && code != Code.SPACER
}

/** [height] is relative to a normal row; the number row above the letters is a little shorter. */
class Row(val keys: List<Key>, val height: Float = 1f)

enum class LayoutKind {
    ALPHA, SYMBOLS, SYMBOLS2, SYMBOLS3, NUMBER, PHONE, DATETIME;

    /** One of the three numbers-and-symbols pages (?123). */
    val isSymbols: Boolean get() = this == SYMBOLS || this == SYMBOLS2 || this == SYMBOLS3
}

class KeyboardLayout(val kind: LayoutKind, val rows: List<Row>) {
    val units: Float = rows.maxOf { r -> r.keys.sumOf { it.width.toDouble() }.toFloat() }
    val heightUnits: Float = rows.sumOf { it.height.toDouble() }.toFloat()
}

object Layouts {
    const val NUMBER_ROW_HEIGHT = 0.87f
    private val topRowDigits = "1234567890"
    private val accents = mapOf(
        'a' to "àáâäãåāæ", 'e' to "èéêëēę", 'i' to "ìíîïī", 'o' to "òóôöõøōœ",
        'u' to "ùúûüū", 'n' to "ñń", 'c' to "çć", 's' to "ßśš", 'y' to "ýÿ", 'z' to "žźż",
    )

    private fun letterKey(c: Char, row: Int, index: Int): Key {
        val popup = mutableListOf<String>()
        if (row == 0) popup += topRowDigits[index].toString()
        accents[c]?.forEach { popup += it.toString() }
        return Key(c.code, popup = popup)
    }

    private fun bottomRow(code: Int, label: String): Row = Row(
        listOf(
            Key(code, label, width = 1.5f),
            Key(','.code, longPressCode = Code.EMOJI),
            Key(Code.SPACE, "", width = 5f),
            Key('.'.code, popup = listOf("?", "!", "'", "\"", ":", ";", "-", "@", "#", "/", "…")),
            Key(Code.ENTER, width = 1.5f),
        )
    )

    fun alpha(numberRow: Boolean): KeyboardLayout {
        val rows = mutableListOf<Row>()
        if (numberRow) rows += Row(topRowDigits.map { Key(it.code) }, height = NUMBER_ROW_HEIGHT)
        val letters = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        rows += Row(letters[0].mapIndexed { i, c -> letterKey(c, if (numberRow) -1 else 0, i) })
        rows += Row(listOf(Key(Code.SPACER, width = 0.5f)) + letters[1].mapIndexed { i, c -> letterKey(c, 1, i) } +
            Key(Code.SPACER, width = 0.5f))
        rows += Row(listOf(Key(Code.SHIFT, width = 1.5f)) + letters[2].mapIndexed { i, c -> letterKey(c, 2, i) } +
            Key(Code.DELETE, width = 1.5f))
        rows += bottomRow(Code.SYMBOLS, "?123")
        return KeyboardLayout(LayoutKind.ALPHA, rows)
    }

    private fun chars(s: String): List<Key> = s.map { Key(it.code) }

    /** A Wijesekara key: [main] without shift, [shifted] with it, [more] on long press. */
    private fun wk(main: String, shifted: String, vararg more: String) =
        Key(main.codePointAt(0), main, popup = more.toList(), shiftText = shifted)

    /**
     * The Wijesekara layout (the Sinhala typewriter layout), each key with its shifted letter.
     * Letters it has no key for (ඳ ඟ ඬ ...) are on long press.
     */
    fun wijesekara(numberRow: Boolean): KeyboardLayout {
        val rows = mutableListOf<Row>()
        if (numberRow) rows += Row(topRowDigits.map { Key(it.code) }, height = NUMBER_ROW_HEIGHT)
        rows += Row(
            listOf(
                wk("ු", "ූ"), wk("අ", "උ"), wk("ැ", "ෑ"), wk("ර", "ඍ"), wk("එ", "ඔ"), wk("හ", "ශ"),
                wk("ම", "ඹ"), wk("ස", "ෂ"), wk("ද", "ධ", "ඳ"), wk("ච", "ඡ"), wk("ඤ", "ඥ", "ඦ"),
            )
        )
        rows += Row(
            listOf(
                wk("්", "ෟ"), wk("ි", "ී"), wk("ා", "ෘ"), wk("ෙ", "ෆ"), wk("ට", "ඨ"), wk("ය", "්‍ය"),
                wk("ව", "ළු"), wk("න", "ණ"), wk("ක", "ඛ"), wk("ත", "ථ"), wk("්‍ර", "්‍ර"),
            )
        )
        rows += Row(
            listOf(Key(Code.SHIFT, width = 1.5f)) + listOf(
                wk("ං", "ඞ", "ඃ"), wk("ජ", "ඣ"), wk("ඩ", "ඪ", "ඬ"), wk("ඉ", "ඊ"), wk("බ", "භ"),
                wk("ප", "ඵ"), wk("ල", "ළ"), wk("ග", "ඝ", "ඟ"),
            ) + Key(Code.DELETE, width = 1.5f)
        )
        rows += Row(
            listOf(
                Key(Code.SYMBOLS, "?123", width = 1.5f),
                Key(','.code, longPressCode = Code.EMOJI),
                Key(Code.SPACE, "", width = 6f),
                Key('.'.code, popup = listOf("?", "!", "'", "\"", ":", ";", "-", "@", "#", "/", "…")),
                Key(Code.ENTER, width = 1.5f),
            )
        )
        return KeyboardLayout(LayoutKind.ALPHA, rows)
    }

    /**
     * The numbers-and-symbols pages, laid out like Samsung's keyboard: the digits on top, three
     * rows of symbols, and a page key (1/3, 2/3, 3/3) that turns to the next page.
     */
    private fun symbolPage(kind: LayoutKind, row1: List<Key>, row2: List<Key>, pageKey: Key, row3: List<Key>) =
        KeyboardLayout(
            kind,
            listOf(
                Row(chars(topRowDigits), height = NUMBER_ROW_HEIGHT),
                Row(row1),
                Row(row2),
                Row(listOf(pageKey) + row3 + Key(Code.DELETE, width = 1.5f)),
                bottomRow(Code.ALPHA, "ABC"),
            )
        )

    fun symbols(): KeyboardLayout = symbolPage(
        LayoutKind.SYMBOLS,
        chars("+×÷=/_<>[]"),
        chars("!@#£%^&*()"),
        Key(Code.SYMBOLS2, "1/3", 1.5f),
        chars("-'\":;,?"),
    )

    fun symbols2(): KeyboardLayout = symbolPage(
        LayoutKind.SYMBOLS2,
        chars("`~\\|{}€\$¥₩"),
        chars("°•○●□■♤♡◇♧"),
        Key(Code.SYMBOLS3, "2/3", 1.5f),
        chars("☆▪¤《》¡¿"),
    )

    /** The rest: the rupee, maths, marks and arrows. */
    fun symbols3(): KeyboardLayout = symbolPage(
        LayoutKind.SYMBOLS3,
        chars("√π∆∞±≠≈≤≥‰"),
        listOf(Key('ර'.code, "රු.", text = "රු.")) + chars("₹¢©®™§¶µ…"),
        Key(Code.SYMBOLS, "3/3", 1.5f),
        chars("←→↑↓“”✓"),
    )

    fun number(): KeyboardLayout = KeyboardLayout(
        LayoutKind.NUMBER,
        listOf(
            Row(chars("123") + Key('-'.code)),
            Row(chars("456") + Key('.'.code)),
            Row(chars("789") + Key(Code.DELETE)),
            Row(listOf(Key(Code.ALPHA, "ABC"), Key('0'.code), Key(','.code), Key(Code.ENTER))),
        )
    )

    /** Dates and times: the number pad with / and : instead of - and . */
    fun datetime(): KeyboardLayout = KeyboardLayout(
        LayoutKind.DATETIME,
        listOf(
            Row(chars("123") + Key('/'.code)),
            Row(chars("456") + Key(':'.code)),
            Row(chars("789") + Key(Code.DELETE)),
            Row(listOf(Key(Code.ALPHA, "ABC"), Key('0'.code), Key('-'.code), Key(Code.ENTER))),
        )
    )

    fun phone(): KeyboardLayout = KeyboardLayout(
        LayoutKind.PHONE,
        listOf(
            Row(chars("123") + Key('+'.code)),
            Row(chars("456") + Key(Code.SPACE, "␣")),
            Row(chars("789") + Key(Code.DELETE)),
            Row(listOf(Key('*'.code), Key('0'.code), Key('#'.code), Key(Code.ENTER))),
        )
    )
}
