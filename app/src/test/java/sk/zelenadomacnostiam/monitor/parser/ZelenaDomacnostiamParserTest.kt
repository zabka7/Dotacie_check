package sk.zelenadomacnostiam.monitor.parser

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

class ZelenaDomacnostiamParserTest {
    private val parser = ZelenaDomacnostiamParser()

    @Test
    fun parsesDateAndTitleFromElementorNewsCard() {
        val document = Jsoup.parse(
            """<div data-elementor-type="loop-item">
                <time>13.11.2026</time>
                <h2><a href="/clanok/">Nová aktualita</a></h2>
            </div>""",
            "https://zelenadomacnostiam.sk/aktuality/"
        )

        val item = parser.parse(document).single()

        assertEquals("Nová aktualita", item.title)
        assertEquals("13.11.2026", item.date)
        assertEquals("2026-11-13", item.dateIso)
        assertEquals("https://zelenadomacnostiam.sk/clanok/", item.url)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingNewsDate() {
        val document = Jsoup.parse(
            """<div data-elementor-type="loop-item"><h2><a href="/clanok/">Bez dátumu</a></h2></div>"""
        )

        parser.parse(document)
    }
}
