package com.metrolist.innertubex.pages

import com.metrolist.innertubex.InnerTube
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageParserTest {
    @Test
    fun homeReadsChipsCarouselsAndSectionContinuation() {
        val page = PageParser.browsePage(json(HOME))

        assertEquals(listOf(BrowseLink("FEmusic_home", "Relax", params = "chip-params")), page.chips)
        assertEquals(PageContinuation("sections-next"), page.continuation)
        val section = page.sections.single()
        assertEquals("Quick picks", section.title)
        assertEquals(BrowseLink("FEmusic_more", "Quick picks"), section.more)

        val song = assertIs<SongItem>(section.items[0])
        assertEquals("song1video", song.id)
        assertEquals(listOf(ArtistRef("Artist One", "UCartist1")), song.artists)
        assertEquals(AlbumRef("Album One", "MPREbalbum1"), song.album)
        assertEquals(225, song.durationSeconds)
        assertTrue(song.explicit)
        assertEquals("MUSIC_VIDEO_TYPE_ATV", song.musicVideoType)
        assertEquals("https://example.invalid/large.jpg", song.thumbnail)

        val album = assertIs<AlbumItem>(section.items[1])
        assertEquals(listOf(ArtistRef("Artist One", "UCartist1")), album.artists)
        assertEquals(2021, album.year)
        assertEquals("OLAK5uy_album1", album.playlistId)

        assertIs<ArtistItem>(section.items[2])
        assertEquals("PLmix", assertIs<PlaylistItem>(section.items[3]).playlistId)
        assertIs<PodcastItem>(section.items[4])
    }

    @Test
    fun moodsAreBrowseLinksWithColor() {
        val mood =
            PageParser
                .browsePage(json(MOODS))
                .sections
                .single()
                .items
                .single()

        assertEquals(BrowseLink("FEmusic_moods_and_genres_category", "Chill", params = "mood-params", color = 4283453520), mood)
    }

    @Test
    fun sectionContinuationReadsNextSections() {
        val page = PageParser.browsePage(json(SECTION_CONTINUATION))

        assertEquals("Quick picks", page.sections.single().title)
        assertEquals(PageContinuation("sections-next-2"), page.continuation)
    }

    @Test
    fun unknownRenderersAreSkipped() {
        val page = PageParser.browsePage(json("""{"contents":{"unknownRenderer":{"items":[1,"x",null]}}}"""))

        assertEquals(emptyList(), page.sections)
        assertNull(page.continuation)
    }

    @Test
    fun parseClockAcceptsOnlyClockDurations() {
        assertEquals(225, PageParser.parseClock("3:45"))
        assertEquals(3723, PageParser.parseClock("1:02:03"))
        assertNull(PageParser.parseClock("52 min"))
        assertNull(PageParser.parseClock("2021"))
    }

    @Test
    fun homeRequestsWebRemixBrowse() =
        runBlocking {
            var body = ""
            val client =
                HttpClient(
                    MockEngine { request ->
                        body = (request.body as TextContent).text
                        respond(HOME, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "synthetic-visitor" }
            try {
                val page = innerTube.home()
                assertTrue(body.contains("\"browseId\":\"FEmusic_home\""))
                assertTrue(body.contains("WEB_REMIX"))
                assertEquals("Quick picks", page.sections.single().title)
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun artistPageFillsItsOwnAlbums() {
        val page = PageParser.artistPage(json(ARTIST), "UCartist1")!!

        assertEquals("Artist One", page.artist.title)
        assertEquals("1M", page.subscriberCountText)
        val albums = page.sections.single().items
        val album = assertIs<AlbumItem>(albums.single())
        assertEquals(listOf(ArtistRef("Artist One", "UCartist1")), album.artists)
        assertEquals(2021, album.year)
    }

    @Test
    fun albumFillsTrackArtistsAlbumAndArtwork() {
        val page = PageParser.albumPage(json(ALBUM), "MPREbalbum1")!!

        assertEquals("Album One", page.album.title)
        assertEquals(listOf(ArtistRef("Artist One", "UCartist1")), page.album.artists)
        assertEquals(2021, page.album.year)
        assertEquals("OLAK5uy_album1", page.album.playlistId)
        assertEquals("Album", page.type)
        assertEquals("About the album", page.description)
        val track = page.songs.single()
        assertEquals(listOf(ArtistRef("Artist One", "UCartist1")), track.artists)
        assertEquals(AlbumRef("Album One", "MPREbalbum1"), track.album)
        assertEquals("https://example.invalid/album.jpg", track.thumbnail)
        assertEquals(190, track.durationSeconds)
        assertEquals("Other versions", page.sections.single().title)
    }

    @Test
    fun playlistReadsHeaderEntriesAndContinuation() {
        val page = PageParser.playlistPage(json(PLAYLIST), "VLPLlist")!!

        assertEquals("My list", page.playlist.title)
        assertEquals(ArtistRef("Owner", "UCowner"), page.playlist.author)
        assertEquals("2 songs", page.countText)
        assertEquals(PageContinuation("playlist-next"), page.items.continuation)
        val song = assertIs<SongItem>(page.items.items.single())
        assertEquals("set-1", song.playlistSetVideoId)
        assertEquals(listOf(ArtistRef("Unlinked Artist", null)), song.artists)
    }

    @Test
    fun podcastKeepsLocalizedTextAsIs() {
        val page = PageParser.podcastPage(json(PODCAST), "MPSPPLshow")!!

        assertEquals(ArtistRef("Host", "UChost"), page.podcast.author)
        assertEquals(PageContinuation("shelf-next"), page.episodes.continuation)
        val episode = page.episodes.items.single()
        assertEquals("episode1", episode.id)
        assertEquals("MPSPPLshow", episode.podcastId)
        assertEquals("52 min", episode.durationText)
        assertNull(episode.durationSeconds)
        assertEquals("3 days ago", episode.subtitle)
        assertEquals("set-ep", episode.playlistSetVideoId)
    }

    @Test
    fun pagesWithoutHeaderAreNull() {
        assertNull(PageParser.albumPage(json("{}"), "MPREbmissing"))
        assertNull(PageParser.playlistPage(json("{}"), "VLmissing"))
    }

    @Test
    fun itemContinuationsInBothFormats() {
        val legacy = PageParser.itemsPage(json(SHELF_CONTINUATION))
        assertEquals(listOf("song1video"), legacy.items.map { it.id })
        assertEquals(PageContinuation("legacy-next"), legacy.continuation)

        val appended = PageParser.itemsPage(json(APPEND_CONTINUATION))
        assertEquals(listOf("song1video"), appended.items.map { it.id })
        assertEquals(PageContinuation("append-next"), appended.continuation)

        assertEquals(emptyList(), PageParser.itemsPage(json("{}")).items)
    }

    @Test
    fun continuationFlowFollowsTokensAndStopsOnRepeat() =
        runBlocking {
            val requested = mutableListOf<String>()
            val pages =
                continuationFlow(ItemsPage(listOf(1), PageContinuation("a", "visitor-a"))) { cursor ->
                    requested += cursor.token
                    if (cursor.token ==
                        "a"
                    ) {
                        ItemsPage(listOf(2), PageContinuation("b"))
                    } else {
                        ItemsPage(listOf(3), PageContinuation("a", "visitor-b"))
                    }
                }.toList()

            assertEquals(listOf(listOf(1), listOf(2), listOf(3)), pages)
            assertEquals(listOf("a", "b"), requested)
            assertEquals(
                1,
                continuationFlow(ItemsPage(listOf(1), PageContinuation("a")), maxPages = 1) { error("not called") }.toList().size,
            )
        }

    @Test
    fun searchReadsTopResultAndFilteredContinuation() {
        val unfiltered = PageParser.searchPage(json(SEARCH))
        assertEquals("Top result", unfiltered.sections[0].title)
        assertEquals("UCartist1", unfiltered.sections[0].items[0].id)
        assertNull(unfiltered.continuation)

        val rows = unfiltered.sections[1]
        assertNull(rows.title)
        assertEquals(listOf("song1video", "labelled"), rows.items.map { it.id })
        assertEquals(emptyList(), (rows.items[1] as SongItem).artists)
        assertEquals(338, (rows.items[1] as SongItem).durationSeconds)

        val filtered = PageParser.searchPage(json(FILTERED_SEARCH))
        assertEquals(PageContinuation("search-next"), filtered.continuation)
        assertEquals(listOf("song1video"), filtered.items.map { it.id })
    }

    @Test
    fun watchQueueReadsSongsSelectionTabsAndContinuation() {
        val queue = PageParser.watchQueue(json(NEXT))

        assertEquals(listOf("queue1", "queue2"), queue.items.items.map { it.id })
        assertEquals(1, queue.currentIndex)
        assertEquals(PageContinuation("radio-next"), queue.items.continuation)
        assertEquals("MPLYlyrics", queue.lyricsBrowseId)
        assertEquals("MPTRtrelated", queue.relatedBrowseId)
        val second = queue.items.items[1]
        assertEquals(listOf(ArtistRef("Byline Artist", null)), second.artists)
        assertEquals(AlbumRef("Byline Album", "MPREbbyline"), second.album)
        assertEquals(3723, second.durationSeconds)

        val podcastQueue = NEXT.replace(ARTIST_ENDPOINT, browse("MPSPshow", "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE"))
        assertEquals(
            listOf("queue1", "queue2"),
            PageParser
                .watchQueue(json(podcastQueue))
                .items.items
                .map { it.id },
        )
    }

    @Test
    fun searchKeepsContinuationWhenAllRowsAreUnknown() {
        val filtered = FILTERED_SEARCH.replace(SONG_ROW, "{\"unknownRenderer\":{}}")
        val page = PageParser.searchPage(json(filtered))

        assertTrue(page.sections.isEmpty())
        assertEquals(PageContinuation("search-next"), page.continuation)
        // Two empty shelves still have ambiguous continuation sources.
        val ambiguous = """{"contents":[${json(filtered)},${json(filtered)}]}"""
        assertNull(PageParser.searchPage(json(ambiguous)).continuation)
    }

    @Test
    fun emptyBrowseShelvesAndItemPagesKeepTheirContinuation() {
        val emptyShelf = FILTERED_SEARCH.replace(SONG_ROW, "{\"unknownRenderer\":{}}")
        val page = PageParser.browsePage(json(emptyShelf))
        assertTrue(
            page.sections
                .single()
                .items
                .isEmpty(),
        )
        assertEquals(PageContinuation("search-next"), page.sections.single().continuation)

        val emptyAppend = PageParser.itemsPage(json(APPEND_CONTINUATION.replace(SONG_ROW, "{\"unknownRenderer\":{}}")))
        assertTrue(emptyAppend.items.isEmpty())
        assertEquals(PageContinuation("append-next"), emptyAppend.continuation)
    }

    @Test
    fun queueSelectionKeepsDuplicateOccurrenceAfterSkippedRows() {
        val duplicate = NEXT.replace("queue2", "queue1")
        val queue = PageParser.watchQueue(json(duplicate))

        assertEquals(listOf("queue1", "queue1"), queue.items.items.map { it.id })
        assertEquals(1, queue.currentIndex)
        assertNull(PageParser.watchQueue(json(duplicate.replace("\"selected\":true", "\"selected\":false"))).currentIndex)
        // A selected renderer without a title is skipped, including when its ID matches another row.
        val unplayable = duplicate.replace("\"text\":\"Second\"", "\"text\":\"\"")
        assertNull(PageParser.watchQueue(json(unplayable)).currentIndex)
    }

    @Test
    fun episodeVideoTypeClassifiesResponsiveAndTwoRowItems() {
        val episode = SONG_ROW.replace("MUSIC_VIDEO_TYPE_ATV", "MUSIC_VIDEO_TYPE_PODCAST_EPISODE")
        val responsive = PageParser.itemsPage(json(SHELF_CONTINUATION.replace(SONG_ROW, episode)))
        assertIs<EpisodeItem>(responsive.items.single())

        val twoRow = """{"musicTwoRowItemRenderer":{
          "title":{"runs":[{"text":"Episode"}]},
          "navigationEndpoint":${browse("UCauthor", "MUSIC_PAGE_TYPE_ARTIST")},
          "overlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{
            "playNavigationEndpoint":{"watchEndpoint":{"videoId":"episode","watchEndpointMusicSupportedConfigs":{
              "watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}}
          }}}}
        }}"""
        val result = PageParser.itemsPage(json(SHELF_CONTINUATION.replace(SONG_ROW, twoRow)))
        assertEquals("episode", assertIs<EpisodeItem>(result.items.single()).id)
    }

    @Test
    fun albumKeepsTrackShelfContinuationAndResponseVisitor() {
        val album =
            ALBUM.replace(
                "\"musicShelfRenderer\":{",
                "\"musicShelfRenderer\":{\"continuations\":[{\"nextContinuationData\":{\"continuation\":\"album-next\"}}],",
            )
        val root = json(album) + ("responseContext" to json("""{"visitorData":"album-visitor"}"""))
        val page = PageParser.albumPage(JsonObject(root), "MPREbalbum1")!!

        assertEquals(PageContinuation("album-next", "album-visitor"), page.songsContinuation)
        assertEquals(listOf("track1"), page.songs.map { it.id })
    }

    @Test
    fun reloadContinuationsAreNotForwardPageTokens() {
        val reload = SHELF_CONTINUATION.replace("nextContinuationData", "reloadContinuationData")
        assertNull(PageParser.itemsPage(json(reload)).continuation)
        val mixed =
            reload.replace(
                "\"continuations\":[",
                "\"continuations\":[{\"nextContinuationData\":{\"continuation\":\"forward\"}},",
            )
        assertEquals(PageContinuation("forward"), PageParser.itemsPage(json(mixed)).continuation)
        val queue = NEXT.replace("nextRadioContinuationData", "reloadContinuationData")
        assertNull(PageParser.watchQueue(json(queue)).items.continuation)
    }

    @Test
    fun watchQueueIgnoresUnselectableTabs() {
        val queue = PageParser.watchQueue(json(NEXT.replace("{\"endpoint\"", "{\"unselectable\":true,\"endpoint\"")))

        assertNull(queue.lyricsBrowseId)
        assertNull(queue.relatedBrowseId)
    }

    @Test
    fun lyricsReadsText() {
        val lyrics =
            PageParser.lyrics(
                json(
                    """
                    {"contents":{"sectionListRenderer":{"contents":[{"musicDescriptionShelfRenderer":{
                      "description":{"runs":[{"text":"First line\nSecond line"}]}
                    }}]}}}
                    """.trimIndent(),
                ),
            )!!

        assertEquals(Lyrics("First line\nSecond line"), lyrics)
        assertNull(PageParser.lyrics(json("""{"contents":{"messageRenderer":{}}}""")))
    }

    @Test
    fun syncedLyricsReadsTimedLines() {
        val lyrics =
            PageParser.syncedLyrics(
                json(
                    """
                    {"contents":{"elementRenderer":{"newElement":{"type":{"componentType":{"model":{"timedLyricsModel":{"lyricsData":{
                      "timedLyricsData":[
                        {"lyricLine":"First line","cueRange":{"startTimeMilliseconds":"1200","endTimeMilliseconds":"3400"}},
                        {"lyricLine":"Second line","cueRange":{"startTimeMilliseconds":"3400","endTimeMilliseconds":"5000"}}
                      ]
                    }}}}}}}}}
                    """.trimIndent(),
                ),
            )!!

        assertEquals(listOf(LyricLine("First line", 1200, 3400), LyricLine("Second line", 3400, 5000)), lyrics.lines)
        assertNull(PageParser.syncedLyrics(json("""{"contents":{"messageRenderer":{}}}""")))
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private companion object {
        const val THUMBNAILS =
            """{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.invalid/small.jpg"},{"url":"https://example.invalid/large.jpg"}]}}}"""

        fun browse(
            id: String,
            pageType: String,
        ) =
            """{"browseEndpoint":{"browseId":"$id","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"$pageType"}}}}"""

        val ARTIST_ENDPOINT = browse("UCartist1", "MUSIC_PAGE_TYPE_ARTIST")

        val ALBUM_ENDPOINT = browse("MPREbalbum1", "MUSIC_PAGE_TYPE_ALBUM")

        val SONG_ROW =
            """
            {"musicResponsiveListItemRenderer":{
              "thumbnail":$THUMBNAILS,
              "badges":[{"musicInlineBadgeRenderer":{"icon":{"iconType":"MUSIC_EXPLICIT_BADGE"}}}],
              "flexColumns":[
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song One","navigationEndpoint":{"watchEndpoint":{"videoId":"song1video","watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_ATV"}}}}}]}}},
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist One","navigationEndpoint":$ARTIST_ENDPOINT}]}}},
                {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Album One","navigationEndpoint":$ALBUM_ENDPOINT}]}}}
              ],
              "fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"runs":[{"text":"3:45"}]}}}],
              "playlistItemData":{"videoId":"song1video"}
            }}
            """.trimIndent()

        val HOME =
            """
            {"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{
              "header":{"chipCloudRenderer":{"chips":[{"chipCloudChipRenderer":{"text":{"runs":[{"text":"Relax"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"FEmusic_home","params":"chip-params"}}}}]}},
              "contents":[{"musicCarouselShelfRenderer":{
                "header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Quick picks"}]},"moreContentButton":{"buttonRenderer":{"navigationEndpoint":{"browseEndpoint":{"browseId":"FEmusic_more"}}}}}},
                "contents":[
                  $SONG_ROW,
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Album One"}]},"thumbnailRenderer":$THUMBNAILS,
                    "subtitle":{"runs":[{"text":"Album"},{"text":" • "},{"text":"Artist One","navigationEndpoint":$ARTIST_ENDPOINT},{"text":" • "},{"text":"2021"}]},
                    "navigationEndpoint":$ALBUM_ENDPOINT,
                    "thumbnailOverlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchPlaylistEndpoint":{"playlistId":"OLAK5uy_album1"}}}}}}}},
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Artist One"}]},"navigationEndpoint":$ARTIST_ENDPOINT}},
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Mix"}]},"navigationEndpoint":${browse(
                "VLPLmix",
                "MUSIC_PAGE_TYPE_PLAYLIST",
            )}}},
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Show"}]},"navigationEndpoint":${browse(
                "MPSPPLshow",
                "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE",
            )}}}
                ]}}],
              "continuations":[{"nextContinuationData":{"continuation":"sections-next"}}]
            }}}}]}}}
            """.trimIndent()

        val MOODS =
            """
            {"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"gridRenderer":{"header":{"gridHeaderRenderer":{"title":{"runs":[{"text":"Moods"}]}}},"items":[
                {"musicNavigationButtonRenderer":{"buttonText":{"runs":[{"text":"Chill"}]},"solid":{"leftStripeColor":4283453520},
                  "clickCommand":{"browseEndpoint":{"browseId":"FEmusic_moods_and_genres_category","params":"mood-params"}}}}
              ]}}
            ]}}}}]}}}
            """.trimIndent()

        val SECTION_CONTINUATION =
            """
            {"continuationContents":{"sectionListContinuation":{
              "contents":[{"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Quick picks"}]}}},"contents":[$SONG_ROW]}}],
              "continuations":[{"nextContinuationData":{"continuation":"sections-next-2"}}]
            }}}
            """.trimIndent()

        val ARTIST =
            """
            {"header":{"musicImmersiveHeaderRenderer":{"title":{"runs":[{"text":"Artist One"}]},
              "subscriptionButton":{"subscribeButtonRenderer":{"subscriberCountText":{"runs":[{"text":"1M"}]}}}}},
             "contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Albums"}]}}},
                "contents":[{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Album One"}]},
                  "subtitle":{"runs":[{"text":"Album"},{"text":" • "},{"text":"2021"}]},
                  "navigationEndpoint":$ALBUM_ENDPOINT}}]}}
            ]}}}}]}}}
            """.trimIndent()

        val ALBUM =
            """
            {"contents":{"twoColumnBrowseResultsRenderer":{
              "tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[{"musicResponsiveHeaderRenderer":{
                "title":{"runs":[{"text":"Album One"}]},
                "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.invalid/album.jpg"}]}}},
                "straplineTextOne":{"runs":[{"text":"Artist One","navigationEndpoint":$ARTIST_ENDPOINT}]},
                "subtitle":{"runs":[{"text":"Album"},{"text":" • "},{"text":"2021"}]},
                "description":{"musicDescriptionShelfRenderer":{"description":{"runs":[{"text":"About the album"}]}}},
                "buttons":[{"musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchEndpoint":{"videoId":"track1","playlistId":"OLAK5uy_album1"}}}}]
              }}]}}}}],
              "secondaryContents":{"sectionListRenderer":{"contents":[
                {"musicShelfRenderer":{"contents":[{"musicResponsiveListItemRenderer":{
                  "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Track One"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{}}}],
                  "fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"runs":[{"text":"3:10"}]}}}],
                  "playlistItemData":{"videoId":"track1"}}}]}},
                {"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Other versions"}]}}},
                  "contents":[{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Deluxe"}]},"navigationEndpoint":${browse(
                "MPREbdeluxe",
                "MUSIC_PAGE_TYPE_ALBUM",
            )}}}]}}
              ]}}
            }}}
            """.trimIndent()

        val PLAYLIST =
            """
            {"contents":{"twoColumnBrowseResultsRenderer":{
              "tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[{"musicEditablePlaylistDetailHeaderRenderer":{"header":{"musicResponsiveHeaderRenderer":{
                "title":{"runs":[{"text":"My list"}]},
                "straplineTextOne":{"runs":[{"text":"Owner","navigationEndpoint":${browse("UCowner", "MUSIC_PAGE_TYPE_USER_CHANNEL")}}]},
                "secondSubtitle":{"runs":[{"text":"2 songs"}]}
              }}}}]}}}}],
              "secondaryContents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"contents":[
                {"musicResponsiveListItemRenderer":{
                  "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Listed"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Unlinked Artist"}]}}}],
                  "playlistItemData":{"videoId":"listed1","playlistSetVideoId":"set-1"}}},
                {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"playlist-next"}}}}
              ]}}]}}
            }}}
            """.trimIndent()

        val PODCAST =
            """
            {"contents":{"twoColumnBrowseResultsRenderer":{
              "tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[{"musicResponsiveHeaderRenderer":{
                "title":{"runs":[{"text":"Show"}]},
                "straplineTextOne":{"runs":[{"text":"Host","navigationEndpoint":${browse("UChost", "MUSIC_PAGE_TYPE_USER_CHANNEL")}}]}
              }}]}}}}],
              "secondaryContents":{"sectionListRenderer":{"contents":[{"musicShelfRenderer":{
                "contents":[{"musicMultiRowListItemRenderer":{
                  "title":{"runs":[{"text":"Episode One"}]},
                  "subtitle":{"runs":[{"text":"3 days ago"}]},
                  "playbackProgress":{"musicPlaybackProgressRenderer":{"durationText":{"runs":[{"text":"52 min"}]}}},
                  "onTap":{"watchEndpoint":{"videoId":"episode1","playlistSetVideoId":"set-ep"}}}}],
                "continuations":[{"nextContinuationData":{"continuation":"shelf-next"}}]
              }}]}}
            }}}
            """.trimIndent()

        val SHELF_CONTINUATION =
            """{"continuationContents":{"musicShelfContinuation":{"contents":[$SONG_ROW],"continuations":[{"nextContinuationData":{"continuation":"legacy-next"}}]}}}"""

        val APPEND_CONTINUATION =
            """
            {"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[
              $SONG_ROW,
              {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"append-next"}}}}
            ]}}]}
            """.trimIndent()

        val SEARCH =
            """
            {"contents":{"tabbedSearchResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"musicCardShelfRenderer":{"header":{"musicCardShelfHeaderBasicRenderer":{"title":{"runs":[{"text":"Top result"}]}}},
                "title":{"runs":[{"text":"Artist One","navigationEndpoint":$ARTIST_ENDPOINT}]},
                "contents":[$SONG_ROW]}},
              {"itemSectionRenderer":{"contents":[$SONG_ROW]}},
              {"itemSectionRenderer":{"contents":[{"musicResponsiveListItemRenderer":{
                "flexColumns":[
                  {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Labelled","navigationEndpoint":{"watchEndpoint":{"videoId":"labelled"}}}]}}},
                  {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"},{"text":" • "},{"text":"5:38"}]}}}
                ]}}]}}
            ]}}}}]}}}
            """.trimIndent()

        val FILTERED_SEARCH =
            """
            {"contents":{"tabbedSearchResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"musicShelfRenderer":{"contents":[$SONG_ROW],"continuations":[{"nextContinuationData":{"continuation":"search-next"}}]}}
            ]}}}}]}}}
            """.trimIndent()

        val NEXT =
            """
            {"contents":{"singleColumnMusicWatchNextResultsRenderer":{"tabbedRenderer":{"watchNextTabbedResultsRenderer":{"tabs":[
              {"tabRenderer":{"content":{"musicQueueRenderer":{"content":{"playlistPanelRenderer":{
                "contents":[
                  {"playlistPanelVideoRenderer":{"videoId":"queue1","title":{"runs":[{"text":"First"}]},
                    "longBylineText":{"runs":[{"text":"Artist One","navigationEndpoint":$ARTIST_ENDPOINT}]},"lengthText":{"runs":[{"text":"3:45"}]}}},
                  {"unplayableRenderer":{}},
                  {"playlistPanelVideoWrapperRenderer":{"primaryRenderer":{"playlistPanelVideoRenderer":{"videoId":"queue2","selected":true,
                    "title":{"runs":[{"text":"Second"}]},
                    "longBylineText":{"runs":[{"text":"Byline Artist"},{"text":" • "},{"text":"Byline Album","navigationEndpoint":${browse(
                "MPREbbyline",
                "MUSIC_PAGE_TYPE_ALBUM",
            )}},{"text":" • "},{"text":"2020"}]},
                    "lengthText":{"runs":[{"text":"1:02:03"}]}}}}}
                ],
                "continuations":[{"nextRadioContinuationData":{"continuation":"radio-next"}}]
              }}}}}},
              {"tabRenderer":{"endpoint":{"browseEndpoint":{"browseId":"MPLYlyrics"}}}},
              {"tabRenderer":{"endpoint":{"browseEndpoint":{"browseId":"MPTRtrelated"}}}}
            ]}}}}}
            """.trimIndent()
    }
}
