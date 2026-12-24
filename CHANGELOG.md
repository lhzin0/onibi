# Changelog

All notable changes to this project will be documented in this file.

The format is simplified version of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/):
- `Additions` - New features
- `Changes` - Behaviour/visual changes
- `Fixes` - Bugfixes
- `Other` - Technical changes/updates

Onibi starts from Rokku 1.9.1. What came before is in [the changelog of Rokku](docs/CHANGELOG-ROKKU.md).

## [Unreleased]

## [1.0.0]

First version of Onibi, with its own name, icon and app ID. It installs next to Rokku and the other forks and does not touch their data: to bring your library, create a backup there and restore it here.

### Additions
- Added your own color: pick one and the app builds a whole palette around it
- Added the glass effect on every floating bar and panel, from off to strong, with a live preview in the settings
- Added twelve launcher icons
- New chapters of a title are now grouped in Recents, and each one can be read, downloaded or marked from there
- The check of the library in Recents is started by pulling the list down; its button only shows up to stop a check that is running
- Drag the bar of the reader up to turn it into the chapter list
- Added a Credits page (Settings > About) with the projects Onibi comes from
- Added a help page and a privacy page of Onibi
- Trackers that don't know the name of an entry, such as a translated one, are now asked for its original title and its author too
- Restoring a backup can leave out what is of no use: titles out of the library and settings of sources you don't use. The file stays as it is
- The first start offers to create the storage folder with its name filled in, or to use the one that is already on the device
- Untrusted extensions have a section of their own, where all of them can be trusted at once
- Titles that fail in a library update are kept in a list with the reason of each one, from where they can be checked again, migrated or removed. It opens from Recents, Migration, the notification and the advanced settings
- Categories can be locked with a fingerprint or the lock of the device. Their titles stay out of the library, Recents, widgets and notifications until they are opened
- The option for beta updates says that there are none for now

### Changes
- New floating bars, search, panels, dialogs and settings in the whole app
- Recents, Browse, the extensions panel, global search, migration, tracking, categories and downloads were redrawn
- The buttons and the background of the manga page take their color from the cover
- The page bar of the reader is horizontal in every reading mode. The vertical one is still in the settings
- The long strip mode is now called Webtoon
- The filters of the library are chips that show at a glance which ones are on. Reading progress is a single group, and tapping a chip again turns it off
- The sort and filter sheet of chapters, the display options, the filters of the sources, the settings inside the reader, the category shortcut, the editing of titles, the licenses and the errors of the reader were redrawn
- Library updates check up to 8 sources at once and 3 titles of each one, and slow down when a source asks for it. Only the details that are needed are fetched
- Migrating looks for 5 titles at once in up to 4 sources each, leaves alone the ones that are down, and the titles that are ready can be migrated while the others are still being looked for, and goes on from where it was after leaving the app
- The screens of migration were redrawn: the sources are numbered in the order they are searched, and each title shows its old and its new source side by side, with the cover and the chapters of both
- The search of the trackers is only as tall as its results
- The list of extensions opens from what was saved and is only downloaded again after 10 minutes
- Floating sheets slide in and out whole, without turning transparent, and the bottom bar comes back along with them
- The default storage folder of new installs is now called "Onibi"

### Fixes
- Recents opens each of its lists at once, without fading the one before, and scrolls without stutters. The number of chapters of a title no longer changes along the way
- The rows of Recents no longer jump while searching or opening the chapters of a title
- The page of a title opens without leaving the top of the screen black for a moment
- The option of the dialogs that reset the history or remove a tracker is no longer cut when its text is long
- Fixed the buttons of Recents staying out of sight when the page had no titles
- Fixed the library filters keeping "Unread" on after it was turned off, and "Clear filters" leaving the content type on
- Fixed the reader closing when automatic scrolling started
- Fixed the wait before the restore options appear, and sources shown by a number in them
- Fixed titles without Latin letters being migrated to unrelated ones, and the search of a migration never ending when no source was chosen
- Fixed titles being matched to others that only share some words with them when migrating
- The folder picker opens at the folder of the app, instead of the last one used for anything
- Fixed the battery permission showing as not granted right after granting it
- Fixes brought from Rokku:
  - Creating, checking and restoring backups no longer holds the whole library in memory
  - The reader uses a maintained image decoder, ready for devices with 16 KB memory pages. "Custom display profile" was removed with the old one
  - Pages that can't be opened no longer stop the reader from splitting double pages
  - The library and the history load faster with many titles
  - Extension repositories keep the full address of their list and are followed when they move it. The list shows the icon of each one
  - Library updates always let extensions save their own data of each title. Covers and descriptions still only change with "Automatically refresh covers"
  - Going back to an earlier version no longer closes the app because of a newer database. It works from this version on
  - Library updates skip the rest of a source after three of its entries in a row can't be reached, instead of waiting for each one
  - Recents loads faster on large libraries, and its search ignores the case of accented and non-Latin letters
  - The long strip reader no longer piles up progress updates for pages loaded more than once
  - "Add to app" links of extension stores work when the same link is opened again
  - Fixed crashes when installing several extensions with Shizuku, installing one without storage available, and saving the cover of a local title

### Other
- Removed crash reports and usage statistics (Firebase): the app no longer sends anything about you or your device by itself
- Updates are now looked for in the repository of Onibi
- Tracking works with AniList, MyAnimeList and MangaUpdates in this version. Links to other services stay saved, but are not updated
- Removed libraries that nothing used
