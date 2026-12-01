package sk.zelenadomacnostiam.monitor.parser

import org.jsoup.nodes.Document
import sk.zelenadomacnostiam.monitor.data.NewsItem

interface NewsParser {
    fun supports(url: String): Boolean
    fun parse(document: Document): List<NewsItem>
}
