package lk.sihela.keyboard.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SinglishTest {
    private fun t(latin: String) = Singlish.toSinhala(latin)

    @Test fun consonantAlone_hasHal() = assertEquals("ක්", t("k"))
    @Test fun inherentVowel() = assertEquals("ක", t("ka"))
    @Test fun vowelSigns() {
        assertEquals("කා", t("kaa"))
        assertEquals("කි", t("ki"))
        assertEquals("කී", t("kii"))
        assertEquals("කු", t("ku"))
        assertEquals("කූ", t("kuu"))
        assertEquals("කෙ", t("ke"))
        assertEquals("කේ", t("kea"))
        assertEquals("කේ", t("kee"))
        assertEquals("කො", t("ko"))
        assertEquals("කෝ", t("koo"))
        assertEquals("කැ", t("kA"))
        assertEquals("කෑ", t("kae"))
        assertEquals("කෛ", t("kai"))
        assertEquals("කැයි", t("kAi"))
        assertEquals("කෞ", t("kau"))
        assertEquals("කෘ", t("kRu"))
    }

    @Test fun independentVowels() {
        assertEquals("අ", t("a"))
        assertEquals("ආ", t("aa"))
        assertEquals("ඇ", t("A"))
        assertEquals("ඉ", t("i"))
        assertEquals("උ", t("u"))
        assertEquals("එ", t("e"))
        assertEquals("ඔ", t("o"))
        assertEquals("අම්මා", t("ammaa"))
    }

    @Test fun dentalVsRetroflex() {
        assertEquals("ත", t("tha"))
        assertEquals("ට", t("ta"))
        assertEquals("ද", t("dha"))
        assertEquals("ඩ", t("da"))
        assertEquals("ඪ", t("Da"))
        assertEquals("ධ", t("dhha"))
        assertEquals("ධ", t("Dha"))
        assertEquals("ථ", t("thha"))
        assertEquals("ථ", t("Tha"))
        assertEquals("ඨ", t("Ta"))
        assertEquals("ඡ", t("chha"))
        assertEquals("ඣ", t("jha"))
        assertEquals("ණ", t("Na"))
        assertEquals("ළ", t("La"))
        assertEquals("ශ", t("sha"))
        assertEquals("ෂ", t("Sha"))
    }

    @Test fun commonWords() {
        assertEquals("කොහොමද", t("kohomadha"))
        assertEquals("මම", t("mama"))
        assertEquals("ගෙදර", t("gedhara"))
        assertEquals("ලස්සන", t("lassana"))
        assertEquals("ලංකාව", t("laxkaava"))
        assertEquals("ස්තූතියි", t("sthuuthiyi"))
        assertEquals("ගෙදර", t("gedhara"))
        assertEquals("අඩේ", t("adee"))
        assertEquals("දයන්න", t("dhayanna"))
        assertEquals("ධර්මය", t("dhharmaya"))
        assertEquals("ඩෙංගු", t("dexgu"))
    }

    @Test fun everydayChatSpelling() {
        assertEquals("නේ", t("nee"))
        assertEquals("නී", t("nii"))
        assertEquals("හරි නේ", t("hari nee"))
        assertEquals("මේ", t("mee"))
        assertEquals("ඒක", t("eeka"))
        assertEquals("ඊයේ", t("iiyee"))
        assertEquals("කෝ", t("koo"))
        // -යි is "yi"; "ai" is ෛ; "Ai" is ඇයි.
        assertEquals("කරයි", t("karayi"))
        assertEquals("ලස්සනයි", t("lassanayi"))
        assertEquals("අයියා", t("ayiyaa"))
        assertEquals("ඇයි", t("Ayi"))
        assertEquals("ඇයි", t("Ai"))
        assertEquals("ඓ", t("ai"))
        assertEquals("කරෛ", t("karai"))
        assertEquals("වෛද්‍ය", t("vaidhya"))
        assertEquals("පක්ෂය", t("pakshaya"))
    }

    @Test fun yansayaAndRakaransaya() {
        assertEquals("ක්‍ය", t("kya"))
        assertEquals("ක්‍ර", t("kra"))
        assertEquals("ක්‍රමය", t("kramaya"))
        assertEquals("ශ්‍රී", t("shrii"))
        assertEquals("සත්‍ය", t("sathya"))
        // no joiner for doubled ය / ර
        assertEquals("අය්යා", t("ayyaa"))
    }

    @Test fun prenasals() {
        assertEquals("ඳ", t("nndha"))
        assertEquals("ඟ", t("nnga"))
        assertEquals("ඹ", t("Ba"))
        assertEquals("කඳ", t("kanndha"))
    }

    @Test fun passThrough() {
        assertEquals("123", t("123"))
        assertEquals("ම, ම", t("ma, ma"))
    }

    @Test fun unknownCapitalFallsBackToLowercase() = assertEquals("කි", t("kI"))

    @Test fun signsNeedALetterBefore() {
        assertEquals("කං", t("kx"))
        assertEquals("අං", t("ax"))
        assertEquals("x", t("x"))
        assertEquals("හරි", t("Hari"))
        assertEquals("දුඃඛ", t("dhuHKa"))
    }

    @Test fun guideHasRows() = assertTrue(Singlish.guide().size > 30)
}
