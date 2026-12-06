package com.socialvest.app.domain.learning

import com.socialvest.app.data.model.Course
import com.socialvest.app.data.model.CourseModule

/**
 * Bundled YouTube course catalogue.
 *
 * The project has no admin UI and courses are read-only from the client, so the
 * default catalogue lives in code instead of requiring a manual Firestore seed.
 * Each entry is one public YouTube playlist; the app only embeds/links the
 * videos and never downloads or re-uploads them.
 *
 * Members-only playlists are intentionally left out because their videos cannot
 * be embedded for regular viewers. Enrollments and progress still live in
 * Firestore, so every bundled course is fully enrollable and its completion
 * state survives reinstalls.
 */
object StarterCatalog {

    const val PLAYLIST_ID = "PLkynsxDYXZVyBn3pxYFWMRV5oeOTyjBVc"
    const val PLAYLIST_URL = "https://www.youtube.com/playlist?list=$PLAYLIST_ID"
    const val CHANNEL_ID = "UCswSgqh8pCrDohjvE71KUtw"
    const val CHANNEL_NAME = "Saham dari Nol"
    const val COURSE_ID = "starter-belajar-saham-dari-nol"

    val courses: List<Course> = BundledCourses.courses

    private val modulesByCourse: Map<String, List<CourseModule>> =
        BundledCourses.modulesByCourse

    /** Total number of lessons across every bundled course. */
    val totalModules: Int = modulesByCourse.values.sumOf { it.size }

    /** Distinct channel names in catalogue order. */
    val channelNames: List<String> = courses.map { it.instructorDisplayName }.distinct()

    fun course(courseId: String): Course? = courses.firstOrNull { it.id == courseId }

    /** `null` means "not bundled"; an empty list would mean a course without lessons. */
    fun modules(courseId: String): List<CourseModule>? = modulesByCourse[courseId]

    fun module(courseId: String, moduleId: String): CourseModule? =
        modules(courseId)?.firstOrNull { it.id == moduleId }

    /**
     * Remote (Firestore) courses stay authoritative when ids collide; bundled
     * courses are appended so an empty catalogue still has content.
     */
    fun mergeCourses(remote: List<Course>): List<Course> {
        val remoteIds = remote.map { it.id }.toSet()
        return remote + courses.filter { it.id !in remoteIds }
    }
}
