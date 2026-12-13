package com.watchdog.app.launcher

/** What an app is for. Assigned from Android intents and categories, not from names alone. */
enum class Tag { CALL, SMS, CHAT, EMAIL, MAPS, CAMERA, PHOTOS, MUSIC, VIDEO, BROWSER, SOCIAL, NEWS, GAME, CALENDAR }

data class Candidate(val packageName: String, val label: String, val tags: Set<Tag>, val recentOpens: Int)

data class Match(val packageName: String, val label: String, val score: Int)

/**
 * Rule-based intent engine: turns "reply to Ana" into ranked apps. Naming an app wins; otherwise
 * words map to tags; ties go to the app used most recently. English and Portuguese keywords.
 */
object IntentEngine {

    private val keywords: Map<String, Set<Tag>> = buildMap {
        fun put(tags: Set<Tag>, vararg words: String) = words.forEach { this[it] = tags }
        put(setOf(Tag.CALL), "call", "ring", "phone", "dial", "ligar", "liga", "chamada", "telefonar")
        put(setOf(Tag.SMS, Tag.CHAT), "reply", "message", "text", "chat", "answer", "write", "send", "dm",
            "responder", "mensagem", "mensagens", "msg", "conversa", "escrever", "enviar")
        put(setOf(Tag.EMAIL), "email", "mail", "inbox", "e-mail", "correio")
        put(setOf(Tag.MAPS), "map", "maps", "directions", "navigate", "route", "where", "mapa", "direções", "caminho", "rota")
        put(setOf(Tag.CAMERA), "photo", "picture", "camera", "selfie", "scan", "foto", "fotografia", "câmara", "camara", "tirar")
        put(setOf(Tag.PHOTOS), "photos", "gallery", "pictures", "galeria", "fotos")
        put(setOf(Tag.MUSIC), "music", "song", "listen", "playlist", "podcast", "música", "musica", "ouvir", "canção")
        put(setOf(Tag.VIDEO), "video", "watch", "movie", "series", "vídeo", "filme", "ver")
        put(setOf(Tag.BROWSER), "search", "google", "look", "browse", "website", "pesquisar", "procurar", "site")
        put(setOf(Tag.SOCIAL), "post", "feed", "story", "stories", "publicar")
        put(setOf(Tag.NEWS), "news", "notícias", "noticias")
        put(setOf(Tag.GAME), "play", "game", "jogar", "jogo")
        put(setOf(Tag.CALENDAR), "calendar", "meeting", "schedule", "event", "agenda", "reunião", "calendário")
    }

    private fun tokens(s: String): List<String> =
        s.lowercase().split(Regex("[^\\p{L}\\p{N}-]+")).filter { it.isNotEmpty() }

    fun match(text: String, apps: List<Candidate>, limit: Int = 3): List<Match> {
        val words = tokens(text)
        if (words.isEmpty()) return emptyList()
        val wanted = words.flatMap { keywords[it].orEmpty() }.toSet()
        return apps.asSequence()
            .map { app ->
                val labelWords = tokens(app.label).filter { it.length >= 3 }
                val named = labelWords.isNotEmpty() && labelWords.any { lw -> words.any { it == lw || (it.length >= 4 && lw.startsWith(it)) } }
                // Any fitting tag counts once, so usage decides between apps that both fit.
                val fits = app.tags.any { it in wanted }
                Match(app.packageName, app.label, (if (named) 100 else 0) + (if (fits) 10 else 0)) to app.recentOpens
            }
            .filter { it.first.score > 0 }
            .sortedWith(compareByDescending<Pair<Match, Int>> { it.first.score }.thenByDescending { it.second })
            .take(limit)
            .map { it.first }
            .toList()
    }
}
