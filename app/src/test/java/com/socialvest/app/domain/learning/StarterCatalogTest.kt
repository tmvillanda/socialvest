package com.socialvest.app.domain.learning

import com.socialvest.app.data.model.AssetCategory
import com.socialvest.app.data.model.Course
import com.socialvest.app.data.model.CourseLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterCatalogTest {

    private val expectedModulesByCourse = linkedMapOf(
        "starter-belajar-saham-dari-nol" to 37,
        "starter-panduan-lengkap-pemula" to 8,
        "starter-investasi-saham-pemula" to 35,
        "starter-laporan-keuangan" to 8,
        "starter-strategi-analisis-saham" to 7,
        "starter-belajar-dari-kasus" to 2,
        "starter-crypto-trading-bootcamp" to 15,
        "starter-market-update" to 16,
        "starter-modul-karir-web3" to 3
    )

    private val starterCourse get() = StarterCatalog.course(StarterCatalog.COURSE_ID)
    private val starterModules get() =
        StarterCatalog.modules(StarterCatalog.COURSE_ID).orEmpty()

    @Test
    fun `catalogue contains every bundled public playlist course`() {
        assertEquals(expectedModulesByCourse.keys.toList(), StarterCatalog.courses.map { it.id })
        assertEquals(9, StarterCatalog.courses.size)
        assertEquals(131, StarterCatalog.totalModules)
        assertEquals(
            listOf("Saham dari Nol", "Akademi Crypto", "Cryptowave"),
            StarterCatalog.channelNames
        )
    }

    @Test
    fun `every bundled course is published and points at a playlist source`() {
        StarterCatalog.courses.forEach { course ->
            assertTrue("not published: ${course.id}", course.isPublished)
            assertTrue(
                "invalid source: ${course.sourceUrl}",
                course.sourceUrl.startsWith("https://www.youtube.com/playlist?list=")
            )
            assertTrue(
                "invalid thumbnail: ${course.thumbnailUrl}",
                course.thumbnailUrl.startsWith("https://i.ytimg.com/vi/")
            )
            assertTrue("blank description: ${course.id}", course.description.isNotBlank())
            assertTrue("blank title: ${course.id}", course.title.isNotBlank())
        }
    }

    @Test
    fun `course ids and sort orders are unique`() {
        val ids = StarterCatalog.courses.map { it.id }
        val sortOrders = StarterCatalog.courses.map { it.sortOrder }

        assertEquals(ids.size, ids.toSet().size)
        assertEquals((1..StarterCatalog.courses.size).toList(), sortOrders)
    }

    @Test
    fun `module counts match the public playlists`() {
        expectedModulesByCourse.forEach { (courseId, expected) ->
            assertEquals(
                "wrong module count for $courseId",
                expected,
                StarterCatalog.modules(courseId)?.size
            )
        }
    }

    @Test
    fun `every course has sequential unique module ids`() {
        StarterCatalog.courses.forEach { course ->
            val modules = requireNotNull(StarterCatalog.modules(course.id)) {
                "missing modules for ${course.id}"
            }
            assertEquals(expectedModulesByCourse.getValue(course.id), modules.size)

            val ids = modules.map { it.id }
            assertEquals("duplicate module ids in ${course.id}", ids.size, ids.toSet().size)

            modules.forEachIndexed { index, module ->
                assertEquals(index + 1L, module.order)
                assertEquals("mod-" + (index + 1).toString().padStart(2, '0'), module.id)
            }
        }
    }

    @Test
    fun `every module has a valid unique youtube id and watch url`() {
        StarterCatalog.courses.forEach { course ->
            val modules = StarterCatalog.modules(course.id).orEmpty()
            val videoIds = modules.map { it.youtubeVideoId }

            assertEquals(
                "duplicate videos in ${course.id}",
                videoIds.size,
                videoIds.toSet().size
            )
            videoIds.forEach { id ->
                assertTrue("invalid youtube id in ${course.id}: $id", YoutubeVideo.isValidId(id))
            }
            modules.forEach { module ->
                assertEquals(
                    YoutubeVideo.watchUrl(module.youtubeVideoId),
                    module.videoUrl
                )
                assertTrue("blank module title in ${course.id}", module.title.isNotBlank())
            }
        }
    }

    @Test
    fun `every module has a positive duration`() {
        StarterCatalog.courses.forEach { course ->
            StarterCatalog.modules(course.id).orEmpty().forEach { module ->
                assertTrue(
                    "non-positive duration in ${course.id}/${module.id}",
                    module.durationSeconds > 0
                )
            }
        }
    }

    @Test
    fun `starter course keeps its first and newest videos`() {
        val value = requireNotNull(starterCourse)

        assertEquals("Belajar Saham dari Nol!", value.title)
        assertEquals(StarterCatalog.CHANNEL_NAME, value.instructorName)
        assertEquals(StarterCatalog.CHANNEL_ID, value.instructorId)
        assertEquals(StarterCatalog.PLAYLIST_URL, value.sourceUrl)
        assertEquals(AssetCategory.STOCK, value.category)
        assertEquals(CourseLevel.BEGINNER, value.level)
        assertEquals(1, value.sortOrder)

        assertEquals(37, starterModules.size)
        assertEquals("uGzToPCX8nU", starterModules.first().youtubeVideoId)
        assertEquals("GYXNoDgeiWk", starterModules.last().youtubeVideoId)
    }

    @Test
    fun `course categories follow their channel`() {
        val stockChannels = setOf("Saham dari Nol")
        val cryptoChannels = setOf("Akademi Crypto", "Cryptowave")

        StarterCatalog.courses.forEach { course ->
            when (course.instructorName) {
                in stockChannels -> assertEquals(AssetCategory.STOCK, course.category)
                in cryptoChannels -> assertEquals(AssetCategory.CRYPTO, course.category)
                else -> error("unexpected channel: ${course.instructorName}")
            }
        }
    }

    @Test
    fun `lookup helpers resolve bundled course module and reject unknown ids`() {
        assertEquals(StarterCatalog.COURSE_ID, starterCourse?.id)
        assertEquals(
            "mod-01",
            StarterCatalog.module(StarterCatalog.COURSE_ID, "mod-01")?.id
        )
        assertEquals(
            "mod-37",
            StarterCatalog.module(StarterCatalog.COURSE_ID, "mod-37")?.id
        )

        assertNull(StarterCatalog.course("missing-course"))
        assertNull(StarterCatalog.modules("missing-course"))
        assertNull(StarterCatalog.module(StarterCatalog.COURSE_ID, "mod-99"))
    }

    @Test
    fun `merge keeps remote courses and appends bundled ones without duplicates`() {
        val remote = listOf(
            Course(id = "remote-a", title = "Remote A"),
            Course(id = "remote-b", title = "Remote B")
        )

        val merged = StarterCatalog.mergeCourses(remote)

        assertEquals(11, merged.size)
        assertEquals(
            listOf("remote-a", "remote-b") + StarterCatalog.courses.map { it.id },
            merged.map { it.id }
        )
    }

    @Test
    fun `merge never duplicates a bundled id already returned by firestore`() {
        val shadow = Course(id = StarterCatalog.COURSE_ID, title = "Shadow copy")
        val merged = StarterCatalog.mergeCourses(listOf(shadow))

        assertEquals(StarterCatalog.courses.size, merged.size)
        assertEquals("Shadow copy", merged.first().title)
        assertFalse(merged.drop(1).any { it.id == StarterCatalog.COURSE_ID })
    }

    @Test
    fun `merge returns the bundled catalogue when firestore is empty`() {
        assertEquals(StarterCatalog.courses, StarterCatalog.mergeCourses(emptyList()))
    }
}
