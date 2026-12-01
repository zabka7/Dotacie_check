package sk.zelenadomacnostiam.monitor.parser

class NewsParserRegistry(
    private val parsers: List<NewsParser> = listOf(ZelenaDomacnostiamParser())
) {
    fun parserFor(url: String): NewsParser =
        parsers.firstOrNull { it.supports(url) }
            ?: throw IllegalArgumentException("Pre túto webovú stránku zatiaľ nie je dostupný parser.")
}
