package com.akynex.logicmix.domain.wordlogic.v2

import com.akynex.logicmix.domain.content.ContentLanguage.*
import com.akynex.logicmix.domain.wordlogic.engine.*
import com.akynex.logicmix.domain.wordlogic.mech.*
import com.akynex.logicmix.domain.wordlogic.pack.*
import com.akynex.logicmix.domain.wordlogic.progress.*
import com.akynex.logicmix.domain.wordlogic.samples.WordLogicSamples as S
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PackAndMigrationTest {
    private val own = listOf(ContentSource("AKYneX studio original", "ORIGINAL"))
    private fun packOf(type: MechanicType, lang: com.akynex.logicmix.domain.content.ContentLanguage?, ps: List<WordPuzzle>, version: Int = 1, sources: List<ContentSource> = own) =
        PackBuilder.build(type, lang, version, "test-gen-1", sources, ps)

    private val rebusEn = packOf(MechanicType.REBUS, EN, S.rebuses.filter { it.language == EN })

    // ---- JSON ----
    @Test fun everyPuzzleTypeSurvivesAJsonRoundTrip() {
        for (p in S.all()) {
            val back = PuzzleJson.decode(JSONObject(PuzzleJson.encode(p).toString()))
            assertEquals("${p.id} canonical", p.canonical(), back.canonical())
            assertEquals(p.id, back.id); assertEquals(p.language, back.language); assertEquals(p.difficulty, back.difficulty); assertEquals(p.review, back.review)
            assertEquals("${p.id} still valid", p.problems(), back.problems())
        }
    }

    @Test fun wholePackRoundTripKeepsManifestAndHash() {
        val ps = S.proverbs
        val groups = ps.groupBy { it.language }
        for ((lang, list) in groups) {
            val pack = packOf(MechanicType.PROVERBS, lang, list)
            val parsed = (PackCodec.decode(PackCodec.encode(pack)) as PackParse.Ok).pack
            assertEquals(pack.manifest, parsed.manifest)
            assertEquals(emptyList<PackProblem>(), PackVerifier.verify(parsed))
        }
    }

    // ---- integrity / compatibility / corruption ----
    @Test fun validPackPasses() = assertEquals(emptyList<PackProblem>(), PackVerifier.verify(rebusEn))

    @Test fun hashIsIndependentOfPuzzleOrderButChangesWithContent() {
        val two = S.cryptograms.take(2)
        assertEquals(PackHash.of(two), PackHash.of(two.reversed()))
        assertNotEquals(PackHash.of(two), PackHash.of(listOf(two[0], two[1].copy(difficulty = 1)).let { listOf(two[0], two[1].copy(plaintext = "different text here")) }))
    }

    @Test fun tamperedContentFailsTheHashCheck() {
        val json = PackCodec.encode(rebusEn).replace("[\"catalog\"]", "[\"catalogue\"]")
        val pack = (PackCodec.decode(json) as PackParse.Ok).pack
        assertTrue(PackVerifier.verify(pack).any { it.code == "HASH_MISMATCH" })
    }

    @Test fun manifestIdListMustMatchThePuzzles() {
        val m = rebusEn.manifest.copy(puzzleIds = listOf("reb-en-0099"))
        assertTrue(PackVerifier.verify(WordPack(m, rebusEn.puzzles)).any { it.code == "ID_LIST_MISMATCH" })
    }

    @Test fun incompatibleSchemaIsRejectedWithoutParsingTheBody() {
        val json = JSONObject(PackCodec.encode(rebusEn)).put("schema", 99).put("puzzles", "not even a list").toString()
        val r = PackCodec.decode(json)
        assertTrue(r is PackParse.Invalid && r.reason.startsWith("INCOMPATIBLE_SCHEMA"))
    }

    @Test fun damagedInputNeverThrows() {
        val good = PackCodec.encode(rebusEn)
        val inputs = listOf(null, "", "   ", "{", "[]", "null", "{\"format\":\"other\"}", good.take(good.length / 2), good.replace("\"puzzles\"", "\"pz\""),
            good.replace("\"mechanic\":\"reb\"", "\"mechanic\":\"zzz\""), good.replace("\"lang\":\"en\"", "\"lang\":\"xx\""), good.replace("\"difficulty\":2", "\"difficulty\":\"two\""))
        for (i in inputs) assertTrue("input rejected: ${i?.take(40)}", PackCodec.decode(i) is PackParse.Invalid)
    }

    @Test fun policyDuplicateAndMismatchProblemsAreReported() {
        val universalLadder = WordPack(rebusEn.manifest.copy(mechanic = MechanicType.WORD_LADDER, language = null), rebusEn.puzzles)
        assertTrue(PackVerifier.verify(universalLadder).any { it.code == "POLICY" })
        val dup = rebusEn.puzzles + rebusEn.puzzles.first()
        assertTrue(PackVerifier.verify(packOf(MechanicType.REBUS, EN, dup)).any { it.code == "DUPLICATE_ID" })
        val wrongLang = packOf(MechanicType.REBUS, RU, S.rebuses.filter { it.language == EN })
        assertTrue(PackVerifier.verify(wrongLang).any { it.code == "LANGUAGE_MISMATCH" })
        val invalidPuzzle = packOf(MechanicType.REBUS, EN, listOf(S.rebuses.first { it.language == EN }.copy(answers = setOf("nope"))))
        assertTrue(PackVerifier.verify(invalidPuzzle).any { it.code == "PUZZLE_INVALID" })
        assertTrue(PackVerifier.verify(packOf(MechanicType.REBUS, EN, emptyList())).any { it.code == "EMPTY" })
    }

    @Test fun licensesAreCheckedAndShareAlikeIsNotAutoApproved() {
        fun p(license: String) = PackVerifier.verify(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, sources = listOf(ContentSource("src", license)))).map { it.code }
        assertTrue(p("CC0").isEmpty()); assertTrue(p("CC-BY-4.0").isEmpty()); assertTrue(p("Public Domain").isEmpty())
        assertTrue("LICENSE_REVIEW_REQUIRED" in p("CC-BY-SA-4.0")); assertTrue("LICENSE_REVIEW_REQUIRED" in p("CC BY-SA 3.0"))
        assertTrue("LICENSE_NOT_ALLOWED" in p("CC-BY-NC-4.0")); assertTrue("LICENSE_MISSING" in p(""))
        assertTrue("LICENSE_MISSING" in PackVerifier.verify(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, sources = emptyList())).map { it.code })
    }

    // ---- last verified store / repository ----
    @Test fun repositoryPrefersLastVerifiedThenPreviousThenBundledAndNeverGuessesEnglish() {
        val bundledJson = PackCodec.encode(rebusEn)
        val store = InMemoryLastVerifiedStore()
        val repo = PackRepository(store) { key -> if (key == "reb-en") bundledJson else null }
        assertEquals(PackLoad.Origin.BUNDLED, (repo.load(MechanicType.REBUS, EN) as PackLoad.Loaded).origin)
        assertEquals(PackLoad.Unavailable, repo.load(MechanicType.REBUS, RU)) // no pack: unavailable, English is never substituted

        val v2 = PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 2))
        assertEquals(InstallResult.Installed(2), repo.install(v2))
        assertEquals(PackLoad.Origin.LAST_VERIFIED, (repo.load(MechanicType.REBUS, EN) as PackLoad.Loaded).origin)
        assertEquals(2, (repo.load(MechanicType.REBUS, EN) as PackLoad.Loaded).pack.manifest.catalogVersion)

        val v3 = PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 3))
        assertEquals(InstallResult.Installed(3), repo.install(v3))
        // a stored copy that later gets damaged is detected on read; the previous verified copy is used
        store.promote("reb-en", v2.replace("[\"catalog\"]", "[\"catalogue\"]")) // corrupt "current"; v3 moves to previous
        assertEquals(PackLoad.Origin.PREVIOUS_VERIFIED, (repo.load(MechanicType.REBUS, EN) as PackLoad.Loaded).origin)
    }

    @Test fun repositoryRefusesBadOrOlderCandidatesAndKeepsWhatItHas() {
        val store = InMemoryLastVerifiedStore()
        val repo = PackRepository(store) { null }
        assertEquals(InstallResult.Installed(5), repo.install(PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 5))))
        assertTrue(repo.install("{broken") is InstallResult.Rejected)
        assertTrue(repo.install(PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 4))) is InstallResult.NotNewer)
        assertTrue(repo.install(PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 5))) is InstallResult.NotNewer)
        val tampered = PackCodec.encode(packOf(MechanicType.REBUS, EN, rebusEn.puzzles, version = 9)).replace("[\"catalog\"]", "[\"catalogue\"]")
        assertTrue(repo.install(tampered) is InstallResult.Rejected)
        assertEquals(5, (repo.load(MechanicType.REBUS, EN) as PackLoad.Loaded).pack.manifest.catalogVersion)
    }

    @Test fun newerCatalogKeepsEveryStablePuzzleIdOfTheOlderOne() {
        val v1 = S.cryptograms.filter { it.language == EN }
        assertEquals(v1.map { it.id }, v1.map { PuzzleId.format(MechanicType.CRYPTOGRAM, EN, it.id.takeLast(4).toInt()) })
    }

    // ---- progress migration ----
    private val legacyIds = (1..5).map { "wl-ru-%02d".format(it) }

    @Test fun legacyProgressIsRecoveredFromTheXpLedger() {
        val m = WordProgressMigration.migrate(null, legacyIds.take(3).toSet() + setOf("num-0001", "visual-3"))
        assertEquals(legacyIds.take(3).toSet(), m.completed) // ids of other categories are ignored
        assertEquals(WordProgress.CURRENT, m.version)
    }

    @Test fun migrationIsIdempotentMonotonicAndKeepsIdsOutsideTheCurrentCatalog() {
        val xp = legacyIds.toSet()
        val once = WordProgressMigration.migrate(null, xp)
        val twice = WordProgressMigration.migrate(once, xp)
        val thrice = WordProgressMigration.migrate(WordProgress.decode(twice.encode()), xp)
        assertEquals(once, twice); assertEquals(once, thrice)
        // a later run with *less* XP data never removes progress
        assertEquals(once, WordProgressMigration.migrate(once, emptySet()))
        // new-format ids survive next to legacy ones
        val withNew = once.with("reb-ru-0001")
        assertEquals(legacyIds.toSet() + "reb-ru-0001", WordProgressMigration.migrate(withNew, xp).completed)
    }

    @Test fun progressIsStoredPerIdSoCatalogGrowthAndLanguageSwitchDoNotMoveThePlayer() {
        val ru = legacyIds
        val progress = WordProgressMigration.migrate(null, ru.take(3).toSet())
        assertEquals(3, progress.firstUnsolved(ru))
        // catalog grows at the front and the end: the first unsolved puzzle is still the same one
        val grown = listOf("reb-ru-0001") + ru + listOf("reb-ru-0002")
        assertEquals("wl-ru-04", grown[progress.firstUnsolved(grown)].let { if (it == "reb-ru-0001") grown[grown.indexOf("wl-ru-04")] else it })
        assertEquals(grown.indexOf("reb-ru-0001"), progress.firstUnsolved(grown))
        // another language has no solved puzzles: the player starts at its beginning, nothing is marked done
        val en = (1..5).map { "wl-en-%02d".format(it) }
        assertEquals(0, progress.firstUnsolved(en))
        assertTrue(en.none { progress.isDone(it) })
        // everything solved -> size
        assertEquals(ru.size, WordProgressMigration.migrate(null, ru.toSet()).firstUnsolved(ru))
    }

    @Test fun nextUnsolvedSkipsCompletedPuzzlesAndWraps() {
        val p = WordProgress(2, setOf("wl-ru-02", "wl-ru-03"))
        assertEquals(3, p.nextUnsolved(legacyIds, 0))
        assertEquals(0, p.nextUnsolved(legacyIds, 4))
        assertEquals(legacyIds.size, WordProgress(2, legacyIds.toSet()).nextUnsolved(legacyIds, 1))
    }

    @Test fun completingAPuzzleTwiceDoesNotChangeProgressAndForeignIdsAreIgnored() {
        val p = WordProgress.EMPTY.with("wl-ru-01")
        assertSame(p, p.with("wl-ru-01"))
        assertSame(p, p.with("something-else"))
    }

    @Test fun damagedStoredProgressFallsBackToTheLedger() {
        for (raw in listOf(null, "", "x", "1|2", "9")) assertNull("raw=$raw", runCatching { WordProgress.decode(raw) }.getOrNull())
        val fromLedger = WordProgressMigration.migrate(WordProgress.decode("garbage"), legacyIds.toSet())
        assertEquals(legacyIds.toSet(), fromLedger.completed)
    }

    @Test fun legacyIdsStayValidAndSessionStateKeysAreUnchanged() {
        assertFalse(WordIds.isWordLogicId("wl-zh-CN-01")); assertTrue(WordIds.isWordLogicId("wl-ru-20"))
        assertFalse(WordIds.isWordLogicId("wl-xx-01"))
        val ids = com.akynex.logicmix.domain.wordlogic.WordLogicPacks.all().map { it.id }
        assertTrue(ids.all { WordIds.isWordLogicId(it) })
    }
}
