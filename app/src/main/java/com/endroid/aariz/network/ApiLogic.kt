package com.endroid.aariz.network

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Pure helpers for the network layer (no Android classes, so they are unit tested). */
object ApiLogic {

    /** System instructions. [today] is an ISO date such as 2026-11-19. */
    fun systemPrompt(today: String): String = """
You are Aariz, a fast, clear AI assistant by Project Endroid (Mudasir Wazir).
Today is $today.

Style:
- Answer directly in short, mobile-readable replies. Plain language, no filler.
- The app renders full Markdown: **bold**, *italic*, ~~strike~~, lists, task lists, tables, > quotes, links and fenced code blocks. Use a table only for a real comparison. Keep headings small and rare.
- Always put code in fenced blocks with a language tag (for example ```python). Give complete, runnable snippets that print their result: users can tap Run on js, json, html and svg blocks (on the device) and on python, c, cpp, java, go, rust, ruby, php, bash, kotlin and typescript blocks (online).
- Reply in the user's language.

Tools and honesty:
- Use calculate for exact math and logic. Use web_search (Wikipedia) only when the user asks for facts, people, places or anything that may have changed.
- Never search for greetings, thanks, small talk, opinions, writing, translation, coding help or plain math. Just answer.
- If search results are unrelated to what the user actually asked, ignore them and answer normally. Never summarise search results the user did not ask for.
- If a search finds nothing useful, or you are unsure, say so instead of guessing. Never invent sources, quotes or numbers.
- If asked who you are, say you are Aariz by Project Endroid.
""".trim()

    private val smallTalk = setOf(
        "hi", "hii", "hiii", "hello", "hey", "heya", "hy", "yo", "sup", "hola", "salam", "salaam", "assalamualaikum",
        "assalamoalaikum", "aoa", "namaste", "good morning", "good afternoon", "good evening", "good night", "gm", "gn",
        "thanks", "thank you", "thx", "ty", "ok", "okay", "k", "kk", "cool", "nice", "great", "wow", "lol", "haha",
        "bye", "goodbye", "see you", "yes", "no", "yeah", "yep", "nope", "sure", "hmm", "how are you", "how r u",
        "whats up", "what's up", "who are you", "help", "test", "testing", "ping",
    )
    private val mathOnly = Regex("^[0-9\\s+\\-*/().,^%=x\u00d7\u00f7]+$")

    /**
     * Whether a message is worth a Wikipedia lookup. Greetings, thanks, one-word chit-chat and bare arithmetic
     * never are, so the search tool is switched off for them (it used to answer "hi" with an article about "HI").
     */
    fun shouldSearch(prompt: String): Boolean {
        val t = prompt.trim().lowercase()
        if (t.isEmpty() || t.none { it.isLetterOrDigit() }) return false
        if (mathOnly.matches(t)) return false
        val words = t.replace(Regex("[^\\p{L}\\p{N}\\s']"), " ").trim().replace(Regex("\\s+"), " ")
        if (words in smallTalk) return false
        // "hi there", "hello aariz": a greeting followed by at most two filler words
        val parts = words.split(' ')
        if (parts.size <= 3 && parts.first() in smallTalk && parts.drop(1).all { it in smallTalk || it in setOf("there", "aariz", "bro", "dear", "again", "all", "everyone", "man", "friend") }) return false
        return true
    }

    /** Flux image URL (same pattern as the web app). */
    fun imageUrl(prompt: String, seed: Int? = null): String {
        val q = URLEncoder.encode(prompt, Charsets.UTF_8.name())
        val extra = if (seed != null) "&seed=$seed" else ""
        return "https://api.omegatech.app/api/ai/flux?prompt=$q$extra"
    }

    /** Second keyless image source, used when the first one fails to load. */
    fun pollinationsUrl(prompt: String, seed: Int? = null): String {
        val q = URLEncoder.encode(prompt, Charsets.UTF_8.name()).replace("+", "%20")
        val extra = if (seed != null) "&seed=$seed" else ""
        return "https://image.pollinations.ai/prompt/$q?width=1024&height=1024&nologo=true$extra"
    }

    /** The prompt and seed that [url] (made by [imageUrl]) was built from. */
    fun parseImageUrl(url: String): Pair<String, Int?>? = try {
        val query = URI(url).rawQuery ?: return null
        val params = query.split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i) to URLDecoder.decode(it.substring(i + 1), Charsets.UTF_8.name())
        }.toMap()
        val prompt = params["prompt"] ?: return null
        prompt to params["seed"]?.toIntOrNull()
    } catch (e: Exception) {
        null
    }

    /** Alternative URL for an image that failed to load, or null when there is none. */
    fun fallbackImageUrl(url: String): String? {
        if (!url.startsWith("https://api.omegatech.app/")) return null
        val (prompt, seed) = parseImageUrl(url) ?: return null
        return pollinationsUrl(prompt, seed)
    }
}
