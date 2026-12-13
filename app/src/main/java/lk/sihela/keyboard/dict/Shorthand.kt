package lk.sihela.keyboard.dict

/**
 * Singlish chat shorthand (mn, ekk, dn, krnna) and the Sinhala word it stands for. Many people
 * type these in English mode; the keyboard offers the Sinhala word as a suggestion next to what
 * was typed, and "Convert to Sinhala" uses it too. Typed letters are looked up in lower case.
 */
object Shorthand {
    val WORDS: Map<String, String> = mapOf(
        "mn" to "මං", "mama" to "මම", "mt" to "මට", "mta" to "මට", "mge" to "මගේ", "mg" to "මගේ",
        "ekk" to "එකක්", "ek" to "එක", "eke" to "එකේ", "ekta" to "එකට", "ekath" to "එකත්", "ekak" to "එකක්",
        "dn" to "දැන්", "dan" to "දැන්", "dnne" to "දන්නේ", "dnn" to "දන්නේ",
        "krnna" to "කරන්න", "krn" to "කරන", "krla" to "කරලා", "krnw" to "කරනවා", "krnwa" to "කරනවා",
        "nm" to "නම්", "ne" to "නේ", "nh" to "නෑ", "na" to "නෑ", "nee" to "නේ",
        "ow" to "ඔව්", "ou" to "ඔව්", "oya" to "ඔයා", "oyt" to "ඔයාට", "oyta" to "ඔයාට", "oyge" to "ඔයාගේ",
        "hri" to "හරි", "hari" to "හරි", "thm" to "තාම", "tma" to "තාම", "thama" to "තාම",
        "kiyl" to "කියලා", "kyla" to "කියලා", "kiyla" to "කියලා", "kiyala" to "කියලා",
        "gdr" to "ගෙදර", "gedara" to "ගෙදර", "ehnm" to "එහෙනම්", "ehenm" to "එහෙනම්", "ehenam" to "එහෙනම්",
        "mko" to "මොකෝ", "mkd" to "මොකද", "mokd" to "මොකද", "mokk" to "මොකක්", "mkk" to "මොකක්",
        "khmd" to "කොහොමද", "kohmd" to "කොහොමද", "kohomd" to "කොහොමද", "kohomada" to "කොහොමද",
        "ane" to "අනේ", "anee" to "අනේ", "aiyo" to "අයියෝ", "aiyoo" to "අයියෝ", "bn" to "බං", "bng" to "බං",
        "mchn" to "මචං", "machan" to "මචං", "ithn" to "ඉතින්", "ithin" to "ඉතින්", "wge" to "වගේ", "wage" to "වගේ",
        "plwn" to "පුළුවන්", "pluwn" to "පුළුවන්", "puluwan" to "පුළුවන්", "blnna" to "බලන්න", "balanna" to "බලන්න",
        "ynna" to "යන්න", "yanna" to "යන්න", "enna" to "එන්න", "kwda" to "කවුද", "kauda" to "කවුද",
        "thyn" to "තියෙන", "thyna" to "තියෙන", "thynwa" to "තියෙනවා", "thiyanawa" to "තියෙනවා",
        "wenne" to "වෙන්නේ", "wda" to "වැඩ", "wade" to "වැඩේ", "hdai" to "හොඳයි", "hodai" to "හොඳයි",
        "sthuthi" to "ස්තූතියි", "isthuthi" to "ස්තූතියි", "epa" to "එපා", "oni" to "ඕනි", "onee" to "ඕනේ",
        "kiwwa" to "කිව්වා", "awa" to "ආවා", "giya" to "ගියා", "hodata" to "හොඳට", "hodta" to "හොඳට",
    )

    /** The Sinhala word [typed] stands for, or null. */
    fun lookup(typed: String): String? = if (typed.length < 2) null else WORDS[typed.lowercase()]
}
