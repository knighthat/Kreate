# YouTube Music home feed (`FEmusic_home`)

As probed signed out, `WEB_REMIX`, `gl=US`, 2026-11-23 (three requests). `YouTubeProvider.home()`.

- Top-level `background.musicThumbnailRenderer.thumbnail.thumbnails[0]`: one wide picture,
  `…=w1500-h844-l90-rj` (16:9). Use it as is: `resizeArtwork` would cut it square.
  `YouTubePage.background` carries it, first page only.
- Rows (`sectionListRenderer.contents`): "Song mixes" (`musicCarouselShelfRenderer`),
  "Trending community playlists", then a `musicTastebuilderShelfRenderer` with no items.
  Chips (`sectionListRenderer.header.chipCloudRenderer`, "Podcasts" and others) and a
  `continuations` token come with it.
- `moreContentButton` on a row's header is a **"Play all"** `watchEndpoint`, not a page, so
  `YouTubeSection.more` stays `null` for it (only a `browseEndpoint` counts). No row of the
  signed-out feed had a real "See more" link; signed-in feeds untested.
- Rows differ by account and region (the test fixture's first row is "Quick picks", the live one
  was "Song mixes").
