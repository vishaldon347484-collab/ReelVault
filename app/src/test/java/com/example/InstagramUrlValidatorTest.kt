package com.example

import com.example.data.network.InstagramUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramUrlValidatorTest {

    @Test
    fun parsesReelUrlAndStripsTrackingParams() {
        val raw = "https://www.instagram.com/reel/CGh4a0iASGS/?igsh=abc123&utm_source=ig_web_copy_link"
        val parsed = InstagramUrlValidator.parse(raw)
        assertNotNull(parsed)
        assertEquals("CGh4a0iASGS", parsed?.shortcode)
        assertEquals("reel", parsed?.kindHint)
        assertEquals("https://www.instagram.com/reel/CGh4a0iASGS/", parsed?.canonicalUrl)
    }

    @Test
    fun extractsInstagramLinkFromSharedCaptionText() {
        val shared = "Check this clip! https://instagram.com/p/DB12345_xyz/ really cool"
        val extracted = InstagramUrlValidator.extractFirstInstagramUrl(shared)
        assertNotNull(extracted)
        val parsed = InstagramUrlValidator.parse(shared)
        assertEquals("DB12345_xyz", parsed?.shortcode)
        assertEquals("p", parsed?.kindHint)
    }

    @Test
    fun normalizesReelsPluralPathToReel() {
        val parsed = InstagramUrlValidator.parse("https://m.instagram.com/reels/Cx99AbCdEf1/")
        assertNotNull(parsed)
        assertEquals("reel", parsed?.kindHint)
        assertEquals("https://www.instagram.com/reel/Cx99AbCdEf1/", parsed?.canonicalUrl)
    }

    @Test
    fun rejectsStoryUrlsAndInvalidInputs() {
        val story = "https://www.instagram.com/stories/user/1234567890/"
        assertTrue(InstagramUrlValidator.isStoryUrl(story))
        assertNull(InstagramUrlValidator.parse(story))
        assertNull(InstagramUrlValidator.parse("https://example.com/not-instagram"))
        assertNull(InstagramUrlValidator.parse(""))
    }

    @Test
    fun validatesHttpsApiBaseUrls() {
        assertTrue(InstagramUrlValidator.isValidApiBaseUrl("https://reel-api.example.com/"))
        assertFalse(InstagramUrlValidator.isValidApiBaseUrl("http://insecure.example.com"))
        assertFalse(InstagramUrlValidator.isValidApiBaseUrl("not-a-url"))
        assertEquals(
            "https://reel-api.example.com",
            InstagramUrlValidator.normalizeApiBaseUrl("  https://reel-api.example.com///  ")
        )
    }

    @Test
    fun sanitizesFilenamesSafely() {
        assertEquals("creator_CGh4a0iASGS.mp4", InstagramUrlValidator.sanitizeFilename("creator/CGh4a0iASGS", "mp4"))
        assertEquals("my_audio.m4a", InstagramUrlValidator.sanitizeFilename("my_audio.m4a", "m4a"))
    }

    @Test
    fun parsesProfileUrlsAndAtHandles() {
        assertEquals("natgeo", InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/natgeo/"))
        assertEquals("studio.art_99", InstagramUrlValidator.parseProfileUsername("https://instagram.com/studio.art_99?igsh=xyz123"))
        assertEquals("demo_creator", InstagramUrlValidator.parseProfileUsername("@demo_creator"))
        assertTrue(InstagramUrlValidator.isProfileUrl("https://www.instagram.com/natgeo/"))
        assertEquals("https://www.instagram.com/natgeo/", InstagramUrlValidator.canonicalProfileUrl("natgeo"))
    }

    @Test
    fun rejectsNonProfilePathsInProfileParser() {
        assertNull(InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/p/CGh4a0iASGS/"))
        assertNull(InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/reel/CGh4a0iASGS/"))
        assertNull(InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/stories/user/12345/"))
        assertNull(InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/explore/"))
        assertNull(InstagramUrlValidator.parseProfileUsername("https://www.instagram.com/natgeo/following/"))
        assertFalse(InstagramUrlValidator.isProfileUrl("https://www.instagram.com/reel/CGh4a0iASGS/"))
    }
}
