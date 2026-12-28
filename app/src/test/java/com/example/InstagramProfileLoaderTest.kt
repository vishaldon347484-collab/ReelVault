package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.network.InstagramProfileLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InstagramProfileLoaderTest {

    private fun createLoader(): InstagramProfileLoader {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return InstagramProfileLoader(PreferencesRepository(context))
    }

    @Test
    fun parsesWebProfileInfoJsonWithCarouselVideoAndPagination() {
        val loader = createLoader()
        val json = """
            {
              "data": {
                "user": {
                  "id": "123456",
                  "username": "lens_studio",
                  "full_name": "Lens Studio",
                  "biography": "Daily reels & photo sets",
                  "profile_pic_url_hd": "https://cdn.example.com/avatar_hd.jpg",
                  "is_verified": true,
                  "is_private": false,
                  "edge_followed_by": { "count": 48200 },
                  "edge_follow": { "count": 310 },
                  "edge_owner_to_timeline_media": {
                    "count": 124,
                    "page_info": {
                      "has_next_page": true,
                      "end_cursor": "CURSOR_NEXT_12"
                    },
                    "edges": [
                      {
                        "node": {
                          "__typename": "GraphSidecar",
                          "shortcode": "SIDECAR1",
                          "is_video": false,
                          "display_url": "https://cdn.example.com/s1_cover.jpg",
                          "edge_media_to_caption": { "edges": [ { "node": { "text": "Carousel post" } } ] },
                          "edge_sidecar_to_children": {
                            "edges": [
                              { "node": { "is_video": false, "display_url": "https://cdn.example.com/s1_a.jpg" } },
                              { "node": { "is_video": false, "display_url": "https://cdn.example.com/s1_b.jpg" } }
                            ]
                          }
                        }
                      },
                      {
                        "node": {
                          "__typename": "GraphVideo",
                          "shortcode": "VIDPOST2",
                          "is_video": true,
                          "display_url": "https://cdn.example.com/v2_thumb.jpg",
                          "video_url": "https://cdn.example.com/v2.mp4",
                          "video_duration": 9.2
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val profile = loader.parseProfileInfoJson(json, "fallback_user")
        assertNotNull(profile)
        assertEquals("lens_studio", profile!!.username)
        assertEquals("Lens Studio", profile.fullName)
        assertEquals("123456", profile.userId)
        assertTrue(profile.isVerified)
        assertFalse(profile.isPrivate)
        assertEquals(48200L, profile.followersCount)
        assertEquals(310L, profile.followingCount)
        assertEquals(124L, profile.postsCount)
        assertTrue(profile.hasNextPage)
        assertEquals("CURSOR_NEXT_12", profile.endCursor)
        assertEquals(2, profile.posts.size)

        val sidecar = profile.posts[0]
        assertTrue(sidecar.isCarousel)
        assertEquals(2, sidecar.carouselCount)
        assertEquals(2, sidecar.directSlides.size)
        assertEquals("https://cdn.example.com/s1_a.jpg", sidecar.directSlides[0].url)

        val video = profile.posts[1]
        assertTrue(video.isVideo)
        assertFalse(video.isCarousel)
        assertEquals(1, video.directSlides.size)
        assertEquals("https://cdn.example.com/v2.mp4", video.directSlides[0].url)
        assertEquals(9200L, video.directSlides[0].durationMs)
    }

    @Test
    fun parsesProfilePostsFromHtmlEmbeddedTimeline() {
        val loader = createLoader()
        val html = """
            <html>
              <head>
                <meta property="og:title" content="Travel Reelz (@travel_reelz) • Instagram photos and videos" />
                <meta property="og:description" content="Explore the world" />
                <meta property="og:image" content="https://cdn.example.com/tr_avatar.jpg" />
              </head>
              <body>
                <script>
                  var payload = {"edge_owner_to_timeline_media":{"count":42,"page_info":{"has_next_page":false,"end_cursor":null},"edges":[{"node":{"__typename":"GraphImage","shortcode":"IMG999","is_video":false,"display_url":"https://cdn.example.com/img999.jpg"}}]}};
                </script>
              </body>
            </html>
        """.trimIndent()

        val profile = loader.parseProfileFromHtml(html, "travel_reelz")
        assertNotNull(profile)
        assertEquals("travel_reelz", profile!!.username)
        assertEquals("Travel Reelz", profile.fullName)
        assertEquals("https://cdn.example.com/tr_avatar.jpg", profile.avatarUrl)
        assertEquals(42L, profile.postsCount)
        assertFalse(profile.hasNextPage)
        assertEquals(1, profile.posts.size)
        assertEquals("IMG999", profile.posts[0].shortcode)
        assertEquals("https://cdn.example.com/img999.jpg", profile.posts[0].directSlides.first().url)
    }

    @Test
    fun parsesProfileEmbedContextJsonFromCrawlerResponse() {
        val loader = createLoader()
        val innerJson = """
            {
              "context": {
                "username": "aishwarya_nayak_2016",
                "full_name": "aishwarya nayak",
                "owner_id": "34268641833",
                "is_verified": false,
                "profile_pic_url": "https://cdn.example.com/avatar_150.jpg",
                "followers_count": 59,
                "posts_count": 14,
                "graphql_media": [
                  {
                    "shortcode_media": {
                      "__typename": "GraphVideo",
                      "shortcode": "Dg2Z68ivt0l",
                      "is_video": true,
                      "display_url": "https://cdn.example.com/thumb_low.jpg",
                      "display_resources": [
                        { "src": "https://cdn.example.com/thumb_640.jpg", "config_width": 640, "config_height": 1138 },
                        { "src": "https://cdn.example.com/thumb_1080.jpg", "config_width": 1080, "config_height": 1920 }
                      ],
                      "edge_media_to_caption": { "edges": [ { "node": { "text": "Morning vibe" } } ] }
                    }
                  },
                  {
                    "shortcode_media": {
                      "__typename": "GraphSidecar",
                      "shortcode": "CAR999",
                      "is_video": false,
                      "display_url": "https://cdn.example.com/car_cover.jpg",
                      "edge_sidecar_to_children": {
                        "edges": [
                          { "node": { "is_video": false, "display_url": "https://cdn.example.com/c1.jpg" } },
                          { "node": { "is_video": false, "display_url": "https://cdn.example.com/c2.jpg" } }
                        ]
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent().replace("\n", "")
        val escapedLiteral = org.json.JSONObject.quote(innerJson)
        val html = """<html><script>{"isProfileEmbed":true,"contextJSON":$escapedLiteral}</script></html>"""

        val profile = loader.parseProfileEmbedHtml(html, "aishwarya_nayak_2016")
        assertNotNull(profile)
        assertEquals("aishwarya_nayak_2016", profile!!.username)
        assertEquals("aishwarya nayak", profile.fullName)
        assertEquals("34268641833", profile.userId)
        assertEquals(59L, profile.followersCount)
        assertEquals(14L, profile.postsCount)
        assertFalse(profile.hasNextPage)
        assertEquals(2, profile.posts.size)

        val videoPost = profile.posts[0]
        assertEquals("Dg2Z68ivt0l", videoPost.shortcode)
        assertTrue(videoPost.isVideo)
        assertEquals("https://www.instagram.com/reel/Dg2Z68ivt0l/", videoPost.postUrl)
        assertEquals("https://cdn.example.com/thumb_1080.jpg", videoPost.thumbnailUrl)
        assertEquals("Morning vibe", videoPost.caption)

        val sidecar = profile.posts[1]
        assertTrue(sidecar.isCarousel)
        assertEquals(2, sidecar.directSlides.size)
        assertEquals("https://cdn.example.com/c1.jpg", sidecar.directSlides[0].url)
    }
}
