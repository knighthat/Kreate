/*
 * Kreate
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package me.knighthat.kreate3

import me.knighthat.kreate3.ui.screen.account.DislikedViewModel
import me.knighthat.kreate3.ui.screen.account.DownloadQueueViewModel
import me.knighthat.kreate3.ui.screen.account.DownloadedViewModel
import me.knighthat.kreate3.ui.screen.account.GroupStatisticsViewModel
import me.knighthat.kreate3.ui.screen.account.HistoryViewModel
import me.knighthat.kreate3.ui.screen.account.LegacyDownloadsViewModel
import me.knighthat.kreate3.ui.screen.account.LikedViewModel
import me.knighthat.kreate3.ui.screen.account.SongStatisticsViewModel
import me.knighthat.kreate3.ui.screen.account.StatisticsViewModel
import me.knighthat.kreate3.ui.screen.detail.EditAlbumViewModel
import me.knighthat.kreate3.ui.screen.detail.EditArtistViewModel
import me.knighthat.kreate3.ui.screen.detail.EditOnlinePlaylistViewModel
import me.knighthat.kreate3.ui.screen.detail.EditPlaylistViewModel
import me.knighthat.kreate3.ui.screen.detail.EditSongViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistSongsViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeMoreViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubePlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.details.AlbumDetailsViewModel
import me.knighthat.kreate3.ui.screen.details.ArtistDetailsViewModel
import me.knighthat.kreate3.ui.screen.details.SongDetailsViewModel
import me.knighthat.kreate3.ui.screen.home.CreatePlaylistViewModel
import me.knighthat.kreate3.ui.screen.home.HomeAlbumsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeArtistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomePlaylistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeSongsViewModel
import me.knighthat.kreate3.ui.screen.recognition.SongRecognitionViewModel
import me.knighthat.kreate3.ui.screen.search.SearchResultsViewModel
import me.knighthat.kreate3.ui.screen.search.SearchViewModel
import me.knighthat.kreate3.ui.screen.settings.SettingsViewModel
import me.knighthat.kreate3.ui.screen.settings.about.OpenSourceLicensesViewModel
import me.knighthat.kreate3.ui.screen.settings.backup.BackupViewModel
import me.knighthat.kreate3.ui.screen.settings.data.DataSettingsViewModel
import me.knighthat.kreate3.ui.screen.settings.network.jellyfin.JellyfinSettingsViewModel
import me.knighthat.kreate3.ui.screen.settings.network.listenbrainz.ListenBrainzSettingsViewModel
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.OpenSubsonicSettingsViewModel
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeAccountViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module


val viewModelModule = module {
    viewModelOf(::HomeSongsViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::DislikedViewModel)
    viewModelOf(::LikedViewModel)
    viewModelOf(::DownloadedViewModel)
    viewModelOf(::DownloadQueueViewModel)
    viewModelOf(::StatisticsViewModel)
    viewModelOf(::SongStatisticsViewModel)
    viewModelOf(::SongDetailsViewModel)
    viewModelOf(::AlbumDetailsViewModel)
    viewModelOf(::ArtistDetailsViewModel)
    viewModelOf(::GroupStatisticsViewModel)
    viewModelOf(::HomeAlbumsViewModel)
    viewModelOf(::HomeArtistsViewModel)
    viewModelOf(::HomePlaylistsViewModel)
    viewModelOf(::CreatePlaylistViewModel)

    viewModelOf(::SearchViewModel)
    viewModelOf(::SearchResultsViewModel)

    viewModelOf(::LocalAlbumDetailViewModel)
    viewModelOf(::LocalArtistDetailViewModel)
    viewModelOf(::LocalPlaylistDetailViewModel)
    viewModelOf(::EditPlaylistViewModel)
    viewModelOf(::EditSongViewModel)
    viewModelOf(::EditOnlinePlaylistViewModel)
    viewModelOf(::EditAlbumViewModel)
    viewModelOf(::EditArtistViewModel)
    viewModelOf(::OpenSubsonicAlbumDetailViewModel)
    viewModelOf(::OpenSubsonicArtistDetailViewModel)
    viewModelOf(::OpenSubsonicArtistSongsViewModel)
    viewModelOf(::OpenSubsonicPlaylistDetailViewModel)
    viewModelOf(::YouTubeAlbumDetailViewModel)
    viewModelOf(::YouTubeArtistDetailViewModel)
    viewModelOf(::YouTubeMoreViewModel)
    viewModelOf(::YouTubeAccountViewModel)
    viewModelOf(::DataSettingsViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::YouTubePlaylistDetailViewModel)

    viewModelOf(::OpenSubsonicSettingsViewModel)
    viewModelOf(::JellyfinSettingsViewModel)
    viewModelOf(::JellyfinAlbumDetailViewModel)
    viewModelOf(::JellyfinArtistDetailViewModel)
    viewModelOf(::JellyfinPlaylistDetailViewModel)
    viewModelOf(::ListenBrainzSettingsViewModel)
    viewModelOf(::BackupViewModel)
    viewModelOf(::LegacyDownloadsViewModel)
    viewModel { OpenSourceLicensesViewModel(androidContext(), R.raw.aboutlibraries) }
    viewModelOf(::SongRecognitionViewModel)
}
