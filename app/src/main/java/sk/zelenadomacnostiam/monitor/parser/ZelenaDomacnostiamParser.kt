package sk.zelenadomacnostiam.monitor.parser

import org.jsoup.nodes.Document
import sk.zelenadomacnostiam.monitor.data.NewsItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ZelenaDomacnostiamParser : NewsParser {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT)

    override fun supports(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase(Locale.ROOT) }.getOrNull()
        return host == "zelenadomacnostiam.sk" || host == "www.zelenadomacnostiam.sk"
    }

    override fun parse(document: Document): List<NewsItem> =
        document.select("div[data-elementor-type=loop-item]").mapNotNull { card ->
            val link = card.selectFirst("h2 a[href]") ?: return@mapNotNull null
            val title = link.text().trim()
            val dateText = card.selectFirst("time")?.text()?.trim()
                ?: card.selectFirst("[itemprop=datePublished]")?.text()?.trim()
                ?: throw IllegalArgumentException("Aktualita „$title“ nemá dátum.")
            val date = try {
                LocalDate.parse(dateText, dateFormatter)
            } catch (exception: Exception) {
                throw IllegalArgumentException("Neznámy formát dátumu aktuality: $dateText", exception)
            }

            NewsItem(
                title = title,
                url = link.absUrl("href"),
                date = date.format(dateFormatter),
                dateIso = date.toString()
            )
        }.also { items ->
            if (items.isEmpty()) {
                throw IllegalArgumentException("Na stránke sa nenašli žiadne aktuality v očakávanom formáte.")
            }
        }
}
