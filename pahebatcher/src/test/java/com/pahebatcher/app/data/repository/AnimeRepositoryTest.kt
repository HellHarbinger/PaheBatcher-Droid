package com.pahebatcher.app.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AnimeRepositoryTest {

    private lateinit var httpClient: FakeHttpClient
    private lateinit var repository: AnimeRepository

    @Before
    fun setup() {
        httpClient = FakeHttpClient()
        repository = AnimeRepository(httpClient)
    }

    @Test
    fun `search returns results from successful host`() = runBlocking {
        val searchResponse = """
            {
                "data": [
                    {"session": "s1", "title": "Test Anime", "type": "TV", "year": 2024, "episodes": 12, "score": "8.5"}
                ]
            }
        """.trimIndent()

        httpClient.stubJson("animepahe.com", searchResponse)

        val results = repository.search("animepahe.com", "Test")
        assertEquals(1, results.size)
        assertEquals("s1", results[0]["session"])
    }

    @Test
    fun `search returns empty list when all hosts fail`() = runBlocking {
        // No stubs configured - all hosts return null

        val results = repository.search("animepahe.com", "Test")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `search tries multiple hosts on failure`() = runBlocking {
        val searchResponse = """
            {"data": [{"session": "s1", "title": "Test"}]}
        """.trimIndent()

        // First host fails
        httpClient.stubJson("animepahe.com", null)
        // Second host succeeds
        httpClient.stubJson("animepahe.pw", searchResponse)

        val results = repository.search("animepahe.com", "Test")
        assertEquals(1, results.size)
    }

    @Test
    fun `fetchTitle returns extracted title`() = runBlocking {
        val html = "<html><body><h1>Test Anime Title</h1></body></html>"
        httpClient.stubHtml("/anime/", html)

        val title = repository.fetchTitle("animepahe.com", "session1")
        assertEquals("Test Anime Title", title)
    }

    @Test
    fun `fetchTitle returns Unknown Anime on failure`() = runBlocking {
        // No stubs configured

        val title = repository.fetchTitle("animepahe.com", "session1")
        assertEquals("Unknown Anime", title)
    }

    @Test
    fun `fetchEpisodePage returns primary endpoint data`() = runBlocking {
        val pageData = """{"data": [], "last_page": 1}"""
        httpClient.stubJson("/api?m=release", pageData)

        val result = repository.fetchEpisodePage("animepahe.com", "session1", 1)
        assertEquals(pageData, result)
    }

    @Test
    fun `fetchEpisodePage falls back to alternative endpoint`() = runBlocking {
        val pageData = """{"data": [], "last_page": 1}"""
        // Primary endpoint fails
        httpClient.stubJson("/api?m=release", null)
        // Fallback endpoint succeeds
        httpClient.stubJson("/releases", pageData)

        val result = repository.fetchEpisodePage("animepahe.com", "session1", 1)
        assertEquals(pageData, result)
    }

    @Test
    fun `fetchEpisodePage returns null on failure`() = runBlocking {
        // No stubs configured

        val result = repository.fetchEpisodePage("animepahe.com", "session1", 1)
        assertEquals(null, result)
    }

    @Test
    fun `search encodes query properly`() = runBlocking {
        val searchResponse = """{"data": []}"""
        httpClient.stubJson("animepahe.com", searchResponse)

        repository.search("animepahe.com", "Test Query")

        assertTrue(httpClient.requestedUrls.any { it.contains("q=Test+Query") })
    }

    // -----------------------------------------------------------------------
    // R-1/R-2 — exact-session metadata retention in variant discovery
    // -----------------------------------------------------------------------

    private fun searchRow(
        session: String,
        title: String,
        poster: String = "",
        status: String = "",
    ): String = """
        {"session": "$session", "title": "$title", "type": "TV", "year": 2024,
         "episodes": 12, "score": "8.5", "poster": "$poster", "status": "$status"}
    """.trimIndent()

    @Test
    fun `discovery keeps poster and status of the EXACT session's row`() = runBlocking {
        httpClient.stubJson(
            "m=release",
            """{"data": [], "anime": {"title": "Naruto"}, "last_page": 1}""",
        )
        httpClient.stubJson(
            "m=search",
            """{"data": [${searchRow(
                session = "target-session",
                title = "Naruto",
                poster = "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
                status = "Finished Airing",
            )}]}""",
        )

        val result = repository.discoverVariantsWithTitle("animepahe.com", "target-session")

        assertEquals(
            "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
            result.posterUrl,
        )
        assertEquals("Finished Airing", result.statusRaw)
        assertEquals(listOf("target-session"), result.sessions)
    }

    @Test
    fun `discovery NEVER adopts metadata from a title-matched sibling row`() = runBlocking {
        // The sibling normalizes to the SAME title (it is a legitimate variant
        // session) but it is a DIFFERENT session — its poster/status describe
        // that session, not ours, so they must be discarded.
        httpClient.stubJson(
            "m=release",
            """{"data": [], "anime": {"title": "Naruto"}, "last_page": 1}""",
        )
        httpClient.stubJson(
            "m=search",
            """{"data": [
                ${searchRow(
                    session = "sibling-session",
                    title = "Naruto",
                    poster = "https://i.animepahe.pw/uploads/posters/sibling.webp",
                    status = "Currently Airing",
                )},
                ${searchRow(session = "target-session", title = "Naruto")}
            ]}""",
        )

        val result = repository.discoverVariantsWithTitle("animepahe.com", "target-session")

        assertEquals(
            "the sibling is still a discovered variant session",
            setOf("target-session", "sibling-session"),
            result.sessions.toSet(),
        )
        assertNull("no exact row metadata may leak in", result.posterUrl)
        assertNull("no exact row status may leak in", result.statusRaw)
    }

    @Test
    fun `discovery yields null metadata when the search has no row for the session`() = runBlocking {
        httpClient.stubJson(
            "m=release",
            """{"data": [], "anime": {"title": "Other Show"}, "last_page": 1}""",
        )
        httpClient.stubJson(
            "m=search",
            """{"data": [${searchRow(session = "other", title = "Other Show")}]}""",
        )

        val result = repository.discoverVariantsWithTitle("animepahe.com", "target-session")

        assertNull("no exact row → no poster", result.posterUrl)
        assertNull("no exact row → no status", result.statusRaw)
        // The title-matched row IS a legitimate variant session — it just
        // carries no metadata FOR OUR session (asserted above).
        assertEquals(
            "the target session is always kept",
            setOf("target-session", "other"),
            result.sessions.toSet(),
        )
    }

    @Test
    fun `discovery yields null metadata when the search fails entirely`() = runBlocking {
        // No stubs — every host fails.

        val result = repository.discoverVariantsWithTitle("animepahe.com", "target-session")

        assertNull(result.posterUrl)
        assertNull(result.statusRaw)
        assertEquals(listOf("target-session"), result.sessions)
    }

    // -----------------------------------------------------------------------
    // R-1/R-2 — title-hint path (the live release payload ships no `anime`
    // object anymore, so scan/openListing hand discovery the anime page's
    // own title — DECISIONS 178)
    // -----------------------------------------------------------------------

    @Test
    fun `discovery with a title hint searches WITHOUT reading an episode page`() = runBlocking {
        // ONLY the search is stubbed: if discovery still fetched an episode
        // page (or needed `anime.title`), this test would fail.
        httpClient.stubJson(
            "m=search",
            """{"data": [${searchRow(
                session = "target-session",
                title = "Naruto",
                poster = "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
                status = "Finished Airing",
            )}]}""",
        )

        val result = repository.discoverVariantsWithTitle(
            "animepahe.com",
            "target-session",
            titleHint = "Naruto",
        )

        assertEquals("Finished Airing", result.statusRaw)
        assertEquals(
            "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
            result.posterUrl,
        )
        assertEquals(listOf("target-session"), result.sessions)
        assertTrue(
            "the hint is the search query",
            httpClient.requestedUrls.any { it.contains("m=search") && it.contains("q=Naruto") },
        )
        assertTrue(
            "no episode page may be fetched when the title is known",
            httpClient.requestedUrls.none { it.contains("m=release") },
        )
    }

    @Test
    fun `an Unknown Anime title hint falls back to the release payload path`() = runBlocking {
        // The page fetch failed upstream (`Unknown Anime`), so discovery must
        // keep the original behavior: read the title from the release payload.
        httpClient.stubJson(
            "m=release",
            """{"data": [], "anime": {"title": "Naruto"}, "last_page": 1}""",
        )
        httpClient.stubJson(
            "m=search",
            """{"data": [${searchRow(
                session = "target-session",
                title = "Naruto",
                status = "Finished Airing",
            )}]}""",
        )

        val result = repository.discoverVariantsWithTitle(
            "animepahe.com",
            "target-session",
            titleHint = "Unknown Anime",
        )

        assertEquals("Finished Airing", result.statusRaw)
        assertTrue(
            "the payload title drove the search",
            httpClient.requestedUrls.any { it.contains("m=search") && it.contains("q=Naruto") },
        )
        assertTrue(
            "the release payload was read for its title",
            httpClient.requestedUrls.any { it.contains("m=release") },
        )
    }

    // -----------------------------------------------------------------------
    // R-3 — the anime-page fetch yields title + synopsis from ONE request
    // -----------------------------------------------------------------------

    @Test
    fun `fetchAnimePage extracts title and synopsis from the same HTML`() = runBlocking {
        httpClient.stubHtml(
            "/anime/",
            """
            <html><head>
            <title>Naruto - Watch</title>
            <meta name="description" content="A young ninja's journey.">
            </head><body><h1>Naruto</h1></body></html>
            """.trimIndent(),
        )

        val page = repository.fetchAnimePage("animepahe.com", "sess-1")

        assertEquals("Naruto", page?.title)
        assertEquals("A young ninja's journey.", page?.synopsis)
        assertEquals(
            "exactly ONE request for both fields",
            1,
            httpClient.requestedUrls.count { it.contains("/anime/sess-1") },
        )
    }

    @Test
    fun `fetchAnimePage returns null when the page cannot be fetched`() = runBlocking {
        // No stubs.
        assertNull(repository.fetchAnimePage("animepahe.com", "sess-1"))
    }

    @Test
    fun `fetchAnimePage yields a null synopsis when the page carries none`() = runBlocking {
        httpClient.stubHtml("/anime/", "<html><body><h1>Bare Title</h1></body></html>")

        val page = repository.fetchAnimePage("animepahe.com", "sess-1")

        assertEquals("Bare Title", page?.title)
        assertNull(page?.synopsis)
    }
}
