package com.pahebatcher.app.data.repository

import com.pahebatcher.app.data.local.dao.ScanCacheDao
import com.pahebatcher.app.data.local.entity.ScanCacheEntity
import com.pahebatcher.app.domain.model.AnimeInfo
import com.pahebatcher.app.domain.model.EpisodeInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Fake ScanCacheDao for testing that stores entries in memory.
 */
class FakeScanCacheDao : ScanCacheDao {
    private val entries = mutableMapOf<String, ScanCacheEntity>()

    override suspend fun getBySession(session: String): ScanCacheEntity? {
        return entries[session]
    }

    override fun getAll(): kotlinx.coroutines.flow.Flow<List<ScanCacheEntity>> {
        return kotlinx.coroutines.flow.flowOf(entries.values.toList())
    }

    override suspend fun upsert(cache: ScanCacheEntity) {
        entries[cache.session] = cache
    }

    override suspend fun deleteExpired(expiryTime: Long) {
        entries.values.removeAll { it.cachedAt < expiryTime }
    }

    override suspend fun delete(session: String) {
        entries.remove(session)
    }

    override suspend fun deleteAll() {
        entries.clear()
    }

    override suspend fun count(): Int {
        return entries.size
    }
}

class ScanCacheRepositoryTest {

    private lateinit var scanCacheDao: FakeScanCacheDao
    private lateinit var repository: ScanCacheRepository

    @Before
    fun setup() {
        scanCacheDao = FakeScanCacheDao()
        repository = ScanCacheRepository(scanCacheDao)
    }

    @Test
    fun `getCachedScan returns null when cache disabled`() = runBlocking {
        val result = repository.getCachedScan("session1", cacheTtlMinutes = 0)
        assertNull(result)
    }

    @Test
    fun `getCachedScan returns null when no cache exists`() = runBlocking {
        val result = repository.getCachedScan("session1", cacheTtlMinutes = 60)
        assertNull(result)
    }

    @Test
    fun `getCachedScan returns null when cache expired`() = runBlocking {
        val entity = ScanCacheEntity(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            totalEpisodes = 12,
            episodesJson = "[]",
            cachedAt = System.currentTimeMillis() - (7200 * 1000L), // 2 hours ago
            cacheTtlMinutes = 60
        )
        scanCacheDao.upsert(entity)

        val result = repository.getCachedScan("session1", cacheTtlMinutes = 60)
        assertNull(result)
    }

    @Test
    fun `getCachedScan returns AnimeInfo when cache is valid`() = runBlocking {
        val episodesJson = """
            [{"number":1.0,"session":"ep1","title":"Episode 1","fansub":"Sub","audio":"jpn","play_url":"url1"}]
        """.trimIndent()

        val entity = ScanCacheEntity(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = episodesJson,
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60
        )
        scanCacheDao.upsert(entity)

        val result = repository.getCachedScan("session1", cacheTtlMinutes = 60)
        assertNotNull(result)
        assertEquals("session1", result?.session)
        assertEquals("Test Anime", result?.title)
        assertEquals(1, result?.episodes?.size)
    }

    @Test
    fun `saveScanCache saves entity correctly`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            total = 1,
            episodes = listOf(
                EpisodeInfo(1f, "ep1", "Ep 1", "Sub", "jpn", "url1")
            )
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)

        assertEquals(1, scanCacheDao.count())
        val saved = scanCacheDao.getBySession("session1")
        assertNotNull(saved)
        assertEquals("Test Anime", saved?.title)
    }

    @Test
    fun `deleteExpired deletes old entries`() = runBlocking {
        // Add an old entry
        val oldEntity = ScanCacheEntity(
            session = "old",
            title = "Old Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = "[]",
            cachedAt = System.currentTimeMillis() - (7200 * 1000L), // 2 hours ago
            cacheTtlMinutes = 60
        )
        scanCacheDao.upsert(oldEntity)

        // Add a fresh entry
        val freshEntity = ScanCacheEntity(
            session = "fresh",
            title = "Fresh Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = "[]",
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60
        )
        scanCacheDao.upsert(freshEntity)

        assertEquals(2, scanCacheDao.count())

        // Delete entries older than 1 hour
        val expiryTime = System.currentTimeMillis() - (60 * 60L * 1000L)
        scanCacheDao.deleteExpired(expiryTime)

        assertEquals(1, scanCacheDao.count())
        assertNull(scanCacheDao.getBySession("old"))
        assertNotNull(scanCacheDao.getBySession("fresh"))
    }

    @Test
    fun `clearAll deletes all entries`() = runBlocking {
        scanCacheDao.upsert(ScanCacheEntity("s1", "A", "h", 1, "[]", System.currentTimeMillis(), 60))
        scanCacheDao.upsert(ScanCacheEntity("s2", "B", "h", 1, "[]", System.currentTimeMillis(), 60))

        assertEquals(2, scanCacheDao.count())

        repository.clearAll()

        assertEquals(0, scanCacheDao.count())
    }

    @Test
    fun `getCachedScan with invalid JSON returns null`() = runBlocking {
        val entity = ScanCacheEntity(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = "invalid json",
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60
        )
        scanCacheDao.upsert(entity)

        val result = repository.getCachedScan("session1", cacheTtlMinutes = 60)
        assertNull(result)
    }

    // -----------------------------------------------------------------------
    // R-1/R-2/R-3 — artwork & metadata inside the EXISTING payload
    // (DECISIONS 175: no Room schema change, no migration)
    // -----------------------------------------------------------------------

    @Test
    fun `poster status and synopsis round-trip through the payload`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            episodes = listOf(EpisodeInfo(1f, "ep1", "Ep 1", "Sub", "jpn", "url1")),
            posterUrl = "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
            status = com.pahebatcher.app.domain.model.AnimeStatus.FINISHED_AIRING,
            synopsis = "A young ninja's journey.",
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)
        val read = repository.getCachedScan("session1", cacheTtlMinutes = 60)

        assertEquals(
            "https://i.animepahe.pw/uploads/posters/93a/abc.webp",
            read?.posterUrl,
        )
        assertEquals(
            com.pahebatcher.app.domain.model.AnimeStatus.FINISHED_AIRING,
            read?.status,
        )
        assertEquals("A young ninja's journey.", read?.synopsis)
        assertEquals("the episode list still round-trips", 1, read?.episodes?.size)
    }

    @Test
    fun `a legacy payload without metadata keys reads back as null everywhere`() = runBlocking {
        // Exactly what a row written BEFORE this milestone contains: episodes
        // only — no poster_url/status/synopsis keys at all.
        val entity = ScanCacheEntity(
            session = "legacy",
            title = "Legacy Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = """
                {"episodes": [{"number":1.0,"session":"ep1","title":"Ep 1","fansub":"Sub","audio":"jpn","play_url":"u"}]}
            """.trimIndent(),
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60,
        )
        scanCacheDao.upsert(entity)

        val read = repository.getCachedScan("legacy", cacheTtlMinutes = 60)

        assertNotNull("the legacy row itself still loads", read)
        assertNull("legacy poster", read?.posterUrl)
        assertNull("legacy status", read?.status)
        assertNull("legacy synopsis", read?.synopsis)
    }

    @Test
    fun `absent metadata fields are simply not written to the payload`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Bare Anime",
            host = "animepahe.com",
            episodes = listOf(EpisodeInfo(1f, "ep1", "Ep 1", "Sub", "jpn", "url1")),
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)
        val payload = scanCacheDao.getBySession("session1")?.episodesJson ?: ""

        assertTrue("no poster key for a poster-less anime", !payload.contains("poster_url"))
        assertTrue("no status key for an unknown status", !payload.contains("\"status\""))
        assertTrue("no synopsis key for a synopsis-less anime", !payload.contains("synopsis"))
    }

    // A1 — the release `snapshot` frame rides the EXISTING episode payload.

    @Test
    fun `episode snapshot round-trips through the payload`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Test Anime",
            host = "animepahe.com",
            episodes = listOf(
                EpisodeInfo(
                    1f, "ep1", "Ep 1", "Sub", "jpn", "url1",
                    snapshot = "https://i.animepahe.pw/uploads/snapshots/93a/abc.sm.webp",
                ),
                EpisodeInfo(2f, "ep2", "Ep 2", "Sub", "jpn", "url2"),
            ),
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)
        val read = repository.getCachedScan("session1", cacheTtlMinutes = 60)

        assertEquals(
            "https://i.animepahe.pw/uploads/snapshots/93a/abc.sm.webp",
            read?.episodes?.get(0)?.snapshot,
        )
        assertNull(
            "an episode without artwork round-trips as null (numbered fallback)",
            read?.episodes?.get(1)?.snapshot,
        )
    }

    @Test
    fun `a legacy payload without a snapshot key reads back as null`() = runBlocking {
        // Exactly what a row written BEFORE the artwork milestone contains.
        val entity = ScanCacheEntity(
            session = "legacy-snap",
            title = "Legacy Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = """
                {"episodes": [{"number":1.0,"session":"ep1","title":"Ep 1","fansub":"Sub","audio":"jpn","play_url":"u"}]}
            """.trimIndent(),
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60,
        )
        scanCacheDao.upsert(entity)

        val read = repository.getCachedScan("legacy-snap", cacheTtlMinutes = 60)

        assertNotNull("the legacy row itself still loads", read)
        assertNull("legacy snapshot", read?.episodes?.get(0)?.snapshot)
    }

    @Test
    fun `absent snapshot is simply not written to the payload`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Bare Anime",
            host = "animepahe.com",
            episodes = listOf(EpisodeInfo(1f, "ep1", "Ep 1", "Sub", "jpn", "url1")),
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)
        val payload = scanCacheDao.getBySession("session1")?.episodesJson ?: ""

        assertTrue("no snapshot key for an artwork-less episode", !payload.contains("snapshot"))
    }

    @Test
    fun `an unrecognized persisted status name degrades to no status`() = runBlocking {
        // A payload written by a FUTURE build (or hand-edited) with a status
        // this build does not know must render nothing — never a wrong claim.
        val entity = ScanCacheEntity(
            session = "future",
            title = "Future Anime",
            host = "animepahe.com",
            totalEpisodes = 1,
            episodesJson = """
                {"episodes": [], "status": "HIATUS_FOREVER"}
            """.trimIndent(),
            cachedAt = System.currentTimeMillis(),
            cacheTtlMinutes = 60,
        )
        scanCacheDao.upsert(entity)

        val read = repository.getCachedScan("future", cacheTtlMinutes = 60)

        assertNotNull(read)
        assertNull("unknown status → no status", read?.status)
    }

    @Test
    fun `blank poster and synopsis persist as absent, not as empty strings`() = runBlocking {
        val anime = AnimeInfo(
            session = "session1",
            title = "Blank Meta",
            host = "animepahe.com",
            episodes = emptyList(),
            posterUrl = "   ",
            synopsis = "",
        )

        repository.saveScanCache(anime, cacheTtlMinutes = 60)
        val read = repository.getCachedScan("session1", cacheTtlMinutes = 60)

        assertNull("blank poster reads as null", read?.posterUrl)
        assertNull("blank synopsis reads as null", read?.synopsis)
    }
}
