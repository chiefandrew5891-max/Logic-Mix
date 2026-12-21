package com.akynex.logicmix.domain.mechanical.light

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class EnvironmentTest {
    private fun first(vararg c: String) = c.map { File(it) }.first { it.exists() }
    private fun asset(e: LightEnvironment) = first("src/main/assets/light_path/${e.asset}", "app/src/main/assets/light_path/${e.asset}", "/root/Logic-Mix/app/src/main/assets/light_path/${e.asset}")
    private fun dir(e: LightEnvironment) = when (e) { LightEnvironment.EMERALD -> "terrain/emerald"; LightEnvironment.AMBER -> "amber_desert"; LightEnvironment.SANCTUARY -> "ancient_sanctuary" }
    private fun docs(e: LightEnvironment) = first("docs/img/mechanical_logic/light_path/${dir(e)}", "../docs/img/mechanical_logic/light_path/${dir(e)}", "/root/Logic-Mix/docs/img/mechanical_logic/light_path/${dir(e)}")
    private fun stem(e: LightEnvironment) = when (e) { LightEnvironment.EMERALD -> "Emerald_Island"; LightEnvironment.AMBER -> "Amber_Desert"; LightEnvironment.SANCTUARY -> "Ancient_Sanctuary" }
    private val models = HashMap<LightEnvironment, EnvironmentModel>()
    private fun model(e: LightEnvironment) = models.getOrPut(e) { EnvironmentModel.parse(asset(e).readText()) }
    private fun scene(e: LightEnvironment, d: Int, s: Long) = EnvironmentScene(model(e), LightGenerator.generate(d, s), e.layout)
    private fun each(body: (LightEnvironment) -> Unit) = LightEnvironment.values().forEach(body)

    @Test fun assetIsTheSuppliedSource() = each { env ->
        assertEquals(File(docs(env), "Light_Path_${stem(env)}.json").readText(), asset(env).readText())
        assertEquals(if (env == LightEnvironment.SANCTUARY) 13 else 10, model(env).meshes.size)
        assertEquals(when (env) { LightEnvironment.EMERALD -> 288; LightEnvironment.AMBER -> 384; LightEnvironment.SANCTUARY -> 585 }, model(env).meshes.values.maxOf { it.faces.size })
    }

    @Test fun terrainReproducesTheReferenceColours() = each { env ->
        val t = LightGenerator.generate(3, 1L).let { LightTask(it.ref, 6, 6, it.levels, it.pedestals, it.rocks, it.source, it.receiver, it.gems, it.canMove) }
        val sc = EnvironmentScene(model(env), t, env.layout)
        val faces = IslandProjection.project(model(env), listOf(sc.terrain), 0.0, 3.0, 3.0)
        val svg = Regex("<polygon[^>]*fill=\"(#\\w+)\"").findAll(File(docs(env), "Light_Path_${stem(env)}_Terrain.svg").readText()).map { it.groupValues[1] }.groupingBy { it }.eachCount()
        val mine = faces.map { "#%06x".format(it.argb and 0xFFFFFF) }.groupingBy { it }.eachCount()
        val matched = mine.entries.sumOf { minOf(it.value, svg[it.key] ?: 0) }
        // rounding of channels may differ by one step on a few faces
        assertTrue("$matched of ${faces.size}", matched >= faces.size * 0.97)
    }

    @Test fun capTopsMatchThePedestalsAndStonesStayInside() = each { env ->
        for (d in 1..5) for (s in 1L..10L) {
            val sc = scene(env, d, s)
            sc.task.pedestals.forEachIndexed { i, p ->
                val top = LightLayout.capTop(p.h)
                val cap = sc.stacks[i].last()
                assertEquals("cap", "stone_cap", cap.meshId)
                assertEquals(top, cap.vertices.maxOf { it.z }, 1e-9)
                assertEquals(0.0, sc.stacks[i].first().vertices.minOf { it.z }, 1e-9)
                for (piece in sc.stacks[i]) for (v in piece.vertices) {
                    assertTrue(Math.hypot(v.x - (p.x + 0.5), v.y - (p.y + 0.5)) <= 0.5)
                }
            }
        }
    }

    @Test fun compositionIsDeterministicByTask() = each { env ->
        val a = scene(env, 4, 5L); val b = scene(env, 4, 5L)
        assertEquals(a.stacks.flatten().map { it.meshId }, b.stacks.flatten().map { it.meshId })
        assertEquals(a.stacks.flatten().flatMap { it.vertices.asList() }, b.stacks.flatten().flatMap { it.vertices.asList() })
        assertEquals(a.decorations.flatMap { it.vertices.asList() }, b.decorations.flatMap { it.vertices.asList() })
    }

    @Test fun decorationsStayOutsideThePlayArea() = each { env ->
        for (d in 1..5) {
            val sc = scene(env, d, 2L)
            assertTrue(sc.decorations.size <= 24)
            for (p in sc.decorations) {
                val x = p.vertices.map { it.x }.average(); val y = p.vertices.map { it.y }.average()
                assertTrue("$x $y", x < 0 || x > sc.task.width || y < 0 || y > sc.task.depth)
            }
        }
    }

    @Test fun holderAndSocketSitOnTheCap() = each { env ->
        val sc = scene(env, 3, 3L)
        val top = LightLayout.capTop(sc.task.pedestals[0].h)
        assertTrue(sc.holder(0, top).isEmpty())
        val h = sc.holder(0, top + 0.2)
        assertEquals(top + 0.2, h.single().vertices.maxOf { it.z }, 1e-9)
        assertEquals(top, h.single().vertices.minOf { it.z }, 1e-9)
        assertEquals(top, sc.socket(0).single().vertices.minOf { it.z }, 0.01)
    }

    @Test fun wholeIslandFitsTheFieldAtEveryAngle() = each { env ->
        val lib = GemLibrary.parse(first("src/main/assets/light_path/gem_models.json", "app/src/main/assets/light_path/gem_models.json", "/root/Logic-Mix/app/src/main/assets/light_path/gem_models.json").readText())
        for (d in 1..5) {
            val sc = scene(env, d, 4L)
            val l = LightLayout(sc.task, lib, sc.bounds)
            val f = l.fit(400.0, 400.0, 10.0)
            for (yaw in 0 until 360 step 7) for (v in sc.bounds) {
                val p = l.screen(v, f, yaw.toDouble())
                assertTrue("d$d yaw$yaw ${p.x} ${p.y}", p.x >= 9.9 && p.x <= 390.1 && p.y >= 9.9 && p.y <= 390.1)
            }
        }
    }

    @Test fun deviceSeatIsBelowItsCentre() {
        val dev = DeviceModel.parse(first("src/main/assets/light_path/sunstar_emitter.json", "app/src/main/assets/light_path/sunstar_emitter.json", "/root/Logic-Mix/app/src/main/assets/light_path/sunstar_emitter.json").readText())
        assertTrue(DeviceProjection.minZ(dev, V3(1.0, 0.0, 0.0)) < 0)
    }

    @Test fun glassKeepsTheCutAndOnlyShadesTheFacets() {
        val lib = GemLibrary.parse(first("src/main/assets/light_path/gem_models.json", "app/src/main/assets/light_path/gem_models.json", "/root/Logic-Mix/app/src/main/assets/light_path/gem_models.json").readText())
        var changed = 0
        for (cut in GemCut.values()) for (pal in 0 until 8) for (yaw in 0 until 360 step 45) {
            val plain = GemProjection.build(lib.mesh(cut), lib.palette(pal), yaw.toDouble(), 0.0, 0.0, 1.0)
            val glass = GemProjection.build(lib.mesh(cut), lib.palette(pal), yaw.toDouble(), 0.0, 0.0, 1.0, glass = true)
            assertEquals(plain.faces.map { it.faceIndex }, glass.faces.map { it.faceIndex })
            assertEquals(plain.faces.map { it.points }, glass.faces.map { it.points })
            changed += plain.faces.indices.count { plain.faces[it].argb != glass.faces[it].argb }
        }
        assertTrue(changed > 0)
    }

    @Test fun shuffleBagNeverRepeatsAndUsesEveryMapPerCycle() {
        for (seed in 0L until 200L) {
            val r = EnvironmentRotation(java.util.Random(seed))
            val seq = List(300) { r.next() }
            for (i in 1 until seq.size) assertNotEquals("seed $seed at $i", seq[i - 1], seq[i])
            seq.chunked(3).filter { it.size == 3 }.forEach { assertEquals(LightEnvironment.values().toSet(), it.toSet()) }
        }
        assertEquals(List(30) { EnvironmentRotation(java.util.Random(7)).let { r -> List(30) { r.next() } } }.distinct().size, 1)
    }

    @Test fun rotationStartsWithADifferentMapThanTheCurrentOne() {
        for (seed in 0L until 100L) assertNotEquals(LightEnvironment.AMBER, EnvironmentRotation(java.util.Random(seed), start = LightEnvironment.AMBER).next())
    }

    @Test fun sanctuaryPedestalVariantsFollowTheHeight() {
        fun variant(h: Int, seed: Long) = LightLayout.capTop(h).let { AncientSanctuaryLayout.stack(seed, 1, 1, it, it, false, 0.92).first().meshId }
        assertEquals("sanctuary_plinth", variant(0, 3L))
        for (seed in 1L..30L) {
            assertTrue(variant(1, seed) in setOf("mask_tower", "pyramid_3"))
            assertTrue(variant(3, seed) in setOf("mask_tower", "pyramid_4"))
        }
    }
}
