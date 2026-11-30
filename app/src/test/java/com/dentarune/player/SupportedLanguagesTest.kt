package com.dentarune.player

import com.dentarune.player.ui.i18n.AppLanguage
import com.dentarune.player.ui.i18n.PluralCategory
import com.dentarune.player.ui.i18n.stringsForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SupportedLanguagesTest {

    @Test
    fun appLanguage_containsExactly12LtrLanguages_andNoArabicOrRtl() {
        val expectedCodes = listOf(
            "ru", "en", "zh-TW", "ja", "de", "es",
            "fr", "id", "it", "pl", "pt", "ko"
        )
        assertEquals(12, AppLanguage.entries.size)
        assertEquals(expectedCodes, AppLanguage.entries.map { it.code })
        assertFalse("Arabic must not be present in AppLanguage", AppLanguage.entries.any { it.code == "ar" || it.name == "AR" })

        // Legacy saved 'ar' code must safely fall back to English
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("ar-SA"))

        // AppLanguage must not expose isRtl or layoutDirection properties
        val methodNames = AppLanguage::class.java.declaredMethods.map { it.name }
        assertFalse("AppLanguage must not have isRtl()", methodNames.contains("isRtl"))
        assertFalse("AppLanguage must not have getLayoutDirection()", methodNames.contains("getLayoutDirection"))

        // PluralCategory must only have ONE, FEW, MANY, OTHER (no ZERO or TWO)
        assertEquals(
            listOf("ONE", "FEW", "MANY", "OTHER"),
            PluralCategory.entries.map { it.name }
        )

        // All 12 languages must produce valid AppStrings
        for (lang in AppLanguage.entries) {
            val strings = stringsForLanguage(lang)
            assertTrue("appTitle blank for $lang", strings.appTitle.isNotBlank())
        }
    }

    @Test
    fun resourcesAndLocalesConfig_doNotContainArabic() {
        val resDir = File("src/main/res").takeIf { it.exists() } ?: File("app/src/main/res")
        if (resDir.exists()) {
            val valuesArDir = File(resDir, "values-ar")
            assertFalse("res/values-ar directory must not exist", valuesArDir.exists())

            val localesConfigFile = File(resDir, "xml/locales_config.xml")
            if (localesConfigFile.exists()) {
                val xml = localesConfigFile.readText()
                assertFalse("locales_config.xml must not contain ar locale", xml.contains("\"ar\""))
                val localeTags = Regex("""<locale\s+android:name="([^"]+)"""").findAll(xml).map { it.groupValues[1] }.toList()
                assertEquals(12, localeTags.size)
            }
        }
    }
}
