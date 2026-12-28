package com.example

import com.example.data.model.ExtractorSource
import com.example.data.model.MediaPostType
import com.example.data.network.InstagramUrlValidator
import com.example.data.network.NativeInstagramParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeInstagramParserTest {

    private val parser = NativeInstagramParser()

    @Test
    fun parsesGraphQlXdtShortcodeVideo() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/reel/DH2aXcbMzcJ/")!!
        val json = """
            {
              "data": {
                "xdt_shortcode_media": {
                  "is_video": true,
                  "product_type": "clips",
                  "video_url": "https://scontent.cdninstagram.com/v/t50/clip.mp4?oh=abc",
                  "display_url": "https://scontent.cdninstagram.com/v/t51/cover.jpg",
                  "video_duration": 18.5,
                  "owner": { "username": "studio_creator", "full_name": "Studio" },
                  "edge_media_to_caption": { "edges": [ { "node": { "text": "Airy clip" } } ] },
                  "dimensions": { "width": 1080, "height": 1920 }
                }
              }
            }
        """.trimIndent()

        val result = parser.parseGraphQlJson(json, parsedUrl, ExtractorSource.BUILTIN_GRAPHQL)
        assertNotNull(result)
        assertEquals(MediaPostType.REEL, result?.mediaType)
        assertTrue(result!!.slides.first().isVideo)
        assertTrue(result.slides.first().url.endsWith("clip.mp4?oh=abc"))
        assertEquals("studio_creator", result.authorHandle)
        assertEquals(18500L, result.slides.first().durationMs)
    }

    @Test
    fun parsesV1VideoVersionsChoosingHighestResolution() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/reel/ABC123xyz/")!!
        val json = """
            {
              "items": [
                {
                  "user": { "username": "reel_maker" },
                  "video_duration": 12.0,
                  "image_versions2": {
                    "candidates": [
                      { "width": 640, "height": 1136, "url": "https://cdn.example.com/thumb_low.jpg" },
                      { "width": 1080, "height": 1920, "url": "https://cdn.example.com/thumb_hd.jpg" }
                    ]
                  },
                  "video_versions": [
                    { "width": 360, "height": 640, "url": "https://cdn.example.com/low.mp4" },
                    { "width": 1080, "height": 1920, "url": "https://cdn.example.com/hd.mp4" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = parser.parseGraphQlJson(json, parsedUrl, ExtractorSource.BUILTIN_GRAPHQL)
        assertNotNull(result)
        assertEquals(MediaPostType.REEL, result?.mediaType)
        assertTrue(result!!.slides.first().isVideo)
        assertEquals("https://cdn.example.com/hd.mp4", result.slides.first().url)
        assertEquals("https://cdn.example.com/thumb_hd.jpg", result.thumbnailUrl)
    }

    @Test
    fun extractsVideoVersionsFromHtmlEvenWithoutOgVideo() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/reel/XYZ987abc/")!!
        val html = """
            <html>
              <head>
                <meta property="og:image" content="https://cdn.example.com/cover.jpg" />
                <meta property="og:description" content="10K likes - creator_name on Instagram: &quot;Hello&quot;" />
              </head>
              <body>
                <script>
                  {"video_versions":[{"type":101,"width":720,"height":1280,"url":"https:\/\/cdn.example.com\/reel.mp4?token=1\u0026sig=2"}]}
                </script>
              </body>
            </html>
        """.trimIndent()

        val result = parser.parseHtmlPayload(html, parsedUrl, ExtractorSource.BUILTIN_HTML)
        assertNotNull(result)
        assertTrue(result!!.slides.first().isVideo)
        assertEquals("https://cdn.example.com/reel.mp4?token=1&sig=2", result.slides.first().url)
        assertEquals("https://cdn.example.com/cover.jpg", result.thumbnailUrl)
        assertEquals(MediaPostType.REEL, result.mediaType)
    }

    @Test
    fun extractsVideoFromEmbedVideoTag() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/reel/EMB12345/")!!
        val embedHtml = """
            <div class="Embed">
              <a class="UsernameText">demo_artist</a>
              <video src="https://cdn.example.com/embed_reel.mp4?a=1&amp;b=2"></video>
              <img class="EmbeddedMediaImage" src="https://cdn.example.com/embed_cover.jpg" />
            </div>
        """.trimIndent()

        val result = parser.parseEmbedPayload(embedHtml, parsedUrl)
        assertNotNull(result)
        assertTrue(result!!.slides.first().isVideo)
        assertEquals("https://cdn.example.com/embed_reel.mp4?a=1&b=2", result.slides.first().url)
        assertEquals("demo_artist", result.authorHandle)
    }

    @Test
    fun parsesMultiImageCarouselFromGraphQlSidecar() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/p/CAR12345/")!!
        val json = """
            {
              "data": {
                "xdt_shortcode_media": {
                  "__typename": "GraphSidecar",
                  "owner": { "username": "photo_studio" },
                  "edge_media_to_caption": { "edges": [ { "node": { "text": "Three shots" } } ] },
                  "edge_sidecar_to_children": {
                    "edges": [
                      { "node": { "is_video": false, "display_url": "https://cdn.example.com/img1.jpg" } },
                      { "node": { "is_video": false, "display_url": "https://cdn.example.com/img2.jpg" } },
                      { "node": { "is_video": true, "display_url": "https://cdn.example.com/vid3_thumb.jpg", "video_url": "https://cdn.example.com/vid3.mp4" } }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val result = parser.parseGraphQlJson(json, parsedUrl, ExtractorSource.BUILTIN_GRAPHQL)
        assertNotNull(result)
        assertEquals(MediaPostType.CAROUSEL, result?.mediaType)
        assertEquals(3, result!!.slides.size)
        assertEquals("https://cdn.example.com/img1.jpg", result.slides[0].url)
        assertEquals(false, result.slides[0].isVideo)
        assertEquals("https://cdn.example.com/img2.jpg", result.slides[1].url)
        assertEquals(false, result.slides[1].isVideo)
        assertEquals("https://cdn.example.com/vid3.mp4", result.slides[2].url)
        assertEquals(true, result.slides[2].isVideo)
    }

    @Test
    fun extractsMultipleImagesFromEmbedSidecarFallback() {
        val parsedUrl = InstagramUrlValidator.parse("https://www.instagram.com/p/EMBIMG99/")!!
        val embedHtml = """
            <div class="Embed">
              <a class="UsernameText">gallery_artist</a>
              <script>
                window.__broken = "edge_sidecar_to_children": [
                  {"display_url":"https:\/\/scontent.cdninstagram.com\/v\/t51\/slide_a.jpg?oh=1\u0026oe=2"},
                  {"display_url":"https:\/\/scontent.cdninstagram.com\/v\/t51\/slide_b.jpg?oh=3\u0026oe=4"},
                  {"display_url":"https:\/\/scontent.cdninstagram.com\/v\/t51\/slide_c.jpg?oh=5\u0026oe=6"}
                ]
              </script>
            </div>
        """.trimIndent()

        val result = parser.parseEmbedPayload(embedHtml, parsedUrl)
        assertNotNull(result)
        assertEquals(MediaPostType.CAROUSEL, result?.mediaType)
        assertEquals(3, result!!.slides.size)
        assertTrue(result.slides.all { !it.isVideo })
        assertEquals("https://scontent.cdninstagram.com/v/t51/slide_a.jpg?oh=1&oe=2", result.slides[0].url)
        assertEquals("https://scontent.cdninstagram.com/v/t51/slide_c.jpg?oh=5&oe=6", result.slides[2].url)
    }
}
