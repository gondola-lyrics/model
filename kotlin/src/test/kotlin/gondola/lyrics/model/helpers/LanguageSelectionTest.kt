package gondola.lyrics.model.helpers

import gondola.lyrics.model.common.Text
import gondola.lyrics.model.common.makeText
import gondola.lyrics.model.common.pickItemByLanguage
import gondola.lyrics.model.document.makeDocumentLineAnnotationRoman
import gondola.lyrics.model.document.makeDocumentLineAnnotationTranslation
import gondola.lyrics.model.document.makeDocumentWordAnnotationRoman
import gondola.lyrics.model.document.makeDocumentWordAnnotationRuby
import gondola.lyrics.model.document.makeDocumentWordAnnotationTranslation
import gondola.lyrics.model.document.makeDocumentWordNormal
import gondola.lyrics.model.document.pickDocumentItemByLanguage
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRuby
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.pickEnrichedItemByLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class LanguageSelectionTest {
    @Test
    fun triesOrderedLanguagePreferencesBeforeFallingBackToAnUntaggedEntry() {
        val defaultItem = makeText(text = "Default")
        val english = makeText(language = "en", text = "English")
        val chinese = makeText(language = "zh-TW", text = "Chinese")
        val items = listOf(defaultItem, english)
        val preferences = listOf("zh", "en")
        val snapshot = items.toList()

        assertSame(english, pickItemByLanguage(items, preferences))
        assertSame(english, pickItemByLanguage(items, listOf("", "zh", "EN")))
        assertSame(chinese, pickItemByLanguage(items + chinese, listOf("zh", "en")))
        assertSame(english, pickItemByLanguage(items + chinese, listOf("en", "zh")))
        assertEquals(snapshot, items)
        assertEquals(listOf("zh", "en"), preferences)

        val genericItems = listOf("default" to null, "english" to "en", "chinese" to "zh-TW")
        assertSame(genericItems[1], pickItemByLanguage(genericItems, listOf("fr", "EN")) { it.second })
        assertSame(genericItems[2], pickItemByLanguage(genericItems, listOf("zh", "en")) { it.second })
        assertSame(genericItems[1], pickItemByLanguage(genericItems, "EN") { it.second })
    }

    @Test
    fun appliesOrderedLanguagePreferencesToEveryTypedWrapperInBothLayers() {
        val preferences = listOf("", "zh", "EN")
        val earlyPreference = listOf("en", "fr")
        val unmatched = listOf("zh", "de")
        fun <T> check(make: (String?) -> T, select: (List<T>, List<String>, Boolean) -> T?, selectSingle: (List<T>, String?) -> T?) {
            val untagged = make(null)
            val regional = make("en-US")
            val exact = make("EN")
            val tied = make("en")
            val french = make("fr")
            val emptyLanguage = make("")
            val items = listOf(untagged, regional, exact, tied, french)

            assertSame(exact, select(items, preferences, false))
            assertSame(exact, select(items, listOf("en"), false))
            assertSame(exact, selectSingle(items, "en"))
            assertSame(regional, select(listOf(regional, french), earlyPreference, false))
            assertSame(untagged, select(items, unmatched, true))
            assertSame(emptyLanguage, select(listOf(exact, emptyLanguage), emptyList(), false))
            assertNull(select(listOf(exact), unmatched, false))
            assertSame(exact, select(listOf(exact), unmatched, true))
            assertNull(select(emptyList(), preferences, true))
            assertSame(untagged, selectSingle(items, null))
            assertEquals(listOf(untagged, regional, exact, tied, french), items)
        }
        check({ makeDocumentLineAnnotationRoman(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeDocumentLineAnnotationTranslation(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeDocumentWordAnnotationRoman(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeDocumentWordAnnotationRuby(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeDocumentWordAnnotationTranslation(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeDocumentWordNormal(language = it) }, ::pickDocumentItemByLanguage) { items, wanted ->
            pickDocumentItemByLanguage(items, wanted)
        }
        check({ makeEnrichedLineAnnotationRoman(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
        check({ makeEnrichedLineAnnotationTranslation(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
        check({ makeEnrichedWordAnnotationRoman(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
        check({ makeEnrichedWordAnnotationRuby(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
        check({ makeEnrichedWordAnnotationTranslation(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
        check({ makeEnrichedWordNormal(language = it) }, ::pickEnrichedItemByLanguage) { items, wanted ->
            pickEnrichedItemByLanguage(items, wanted)
        }
    }

    @Test
    fun preservesSingleLanguageRankingBoundariesAndSourceOrderOnTies() {
        val english = makeText(language = "en", text = "English")
        val extended = makeText(language = "en-US-x-demo", text = "Extended")
        val regional = makeText(language = "en-US", text = "Regional")
        val tied = makeText(language = "EN-us", text = "Tied")
        val items = listOf(english, extended, regional, tied)
        for ((wanted, expected) in listOf("en" to english, "EN-us" to regional, "en-US-x-demo" to extended, "en-US-x-other" to regional)) {
            assertSame(expected, pickItemByLanguage(items, wanted))
            assertSame(expected, pickItemByLanguage(items, listOf(wanted)))
        }
        assertNull(pickItemByLanguage(listOf(makeText(language = "jav", text = "Other")), listOf("ja")))
        assertNull(pickItemByLanguage(listOf(makeText(language = "zh-CN", text = "Other")), listOf("zh-Hans")))
    }

    @Test
    fun appliesDefaultAndExplicitFirstItemFallbackAfterAllPreferencesFail() {
        val english = makeText(language = "en", text = "English")
        val emptyLanguage = makeText(language = "", text = "Default")
        val untagged = makeText(text = "Untagged")
        val items = listOf(english, emptyLanguage, untagged)
        assertSame(emptyLanguage, pickItemByLanguage(items))
        assertSame(emptyLanguage, pickItemByLanguage(items, null))
        assertSame(emptyLanguage, pickItemByLanguage(items, ""))
        for (wanted in listOf(emptyList(), listOf(""), listOf("fr", "de"))) {
            assertSame(emptyLanguage, pickItemByLanguage(items, wanted))
            assertSame(emptyLanguage, pickItemByLanguage(items, wanted, true))
        }
        assertNull(pickItemByLanguage(listOf(english), listOf("fr", "de")))
        assertSame(english, pickItemByLanguage(listOf(english), listOf("fr", "de"), true))
        assertSame(english, pickItemByLanguage(listOf(english), fallback = true))
        assertSame(english, pickItemByLanguage(listOf(english), "fr", true))
        assertNull(pickItemByLanguage(emptyList<Text>(), listOf("en"), true))
    }
}
