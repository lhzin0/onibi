# Changelog

All notable changes to this project will be documented in this file.

The format is simplified version of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/):
- `Additions` - New features
- `Changes` - Behaviour/visual changes
- `Fixes` - Bugfixes
- `Other` - Technical changes/updates

Onibi starts from Rokku 1.9.1. What came before is in [the changelog of Rokku](docs/CHANGELOG-ROKKU.md).

## [Unreleased]

### Changes
- Tapping the notification of the titles that failed opens the list of titles with problems. The log is still one button away
- The rows of the lists of titles, the names under the covers and the chapters in the reader grow along with the font of the device, and the search bar no longer cuts the name of the category
- Errors of a source are told in words in the page of a title, in Browse and in the reader, such as a source that asks for a login or that blocked the access
- Covers of titles out of the library no longer pile up without an end: the ones not seen for the longest time go once they take more than 200 MB
- Screen readers say what only colors and icons showed: if a chapter is read or bookmarked, how its download is, if a filter is on, if a category is open, and the names of the buttons that had none
- The settings are grouped by what they are for, with an icon in each row. The ones of the reader have a page for each way of reading and another for the bars and controls
- The settings of the reader show how the pages fit on the screen, upright and on its side, and change along with each option
- The description of a title opens and closes like a curtain, without the tags going over the chapters
- Holding a title in a source or in the global search tells when it's already in the library, and offers to migrate, instead of removing it right away
- Titles that the library has under another name, such as a translated one, are recognized by their cover and their alternative names when adding them
- Migrating from a list loads the chapters by itself, instead of asking to open the page of the title first
- Migrations also look for a title by its alternative names, for the sources that have it translated
- The buttons to change chapter in the reader, the download button of the chapters listed in Recents and the update button of a category take taps from a larger area, with the same look
- The loading shapes of Material 3 gave way to a thin ring, and the covers in Browse no longer show one over them
- Menus, dialogs and floating bars have a finer edge, without the light outline, and their glass is softer
- A library update waits for the sources that are slow or have a bad moment, instead of skipping all of their titles after three failures. Each title gets up to three tries, with longer and longer pauses and one title at a time, and a source that stops answering gets a last round after a rest of two minutes, once the others are done. A source that blocks the access also gets the pauses. Only then its titles are listed as failing, with the reason of the source
- A migration no longer takes a source as down for the titles that failed together
- Menus grow out of the button that opens them, and pages and tabs come and go without the window behind them blinking through
- "Titles with problems" has a button to update only the titles that failed, which shows how it goes and can be canceled. The ones that work leave the list right away
- The previews of the settings are alive. The ones of the reader turn their pages by themselves and answer to taps in the chosen zones, swipes and the menu, the ones of the appearance scroll as the app would, and the hidden cover can be held to see it
- The options of a row of buttons slide from one to another, and so do the bar of the reader, the progress of a library update in Recents, the arrow of a group and the week of the statistics
- The page below stays solid while going back with a gesture, and the texts of both pages no longer mix
- Rows of settings line up their icons, texts and dividers in every page, and the options with a long explanation show what was chosen too

### Fixes
- Changing the name of a category no longer turns off the automatic downloads and updates that are on for all of them
- A category name that can't be used shows why, instead of closing the window along with what was written
- The reader and the search opened from a shortcut or from another app no longer stay behind the opening screen for longer than needed
- The global search is still there after the system closes the app in the background
- The app lock is asked for again when coming back to a title or a source opened from a shortcut
- Tapping the notification of the new chapters with a title open no longer leaves Recents without its search bar
- Closing the WebView stops what its page was doing
- A page that is no longer on the screen of the reader stops being decoded, and pages without a color filter take less of the graphics memory
- A cover that the source sends broken is asked for again only once, instead of over and over
- Data and storage opens right away, and the space that each thing takes shows up after that
- Leaving the page of a title while picking a range of chapters no longer leaves the picking on for the next one
- Sharing a title works also when its cover can't be loaded
- Adding a repository without internet says so, instead of telling that the address is wrong
- The check mark of the selected chapters can be seen in the light themes
- Some texts in Brazilian Portuguese were rewritten, such as "Removed bookmark", which said that the title had left the library
- The errors of the reader and the page between chapters can be read over any background color, and a picture that couldn't be saved says so
- Searching the settings tells when nothing was found, and creating a backup in a folder that is gone tells what's wrong instead of doing nothing
- The buttons to update the app, the names in the bar of the reader and the "Duplicate" label fit and can be read with large fonts and light themes
- Restoring a backup no longer keeps the app from asking for the permission to show notifications, which left a new installation without any of them. It's asked again where it's missing, also when a library update starts, and General tells when they are off
- The notification of the new chapters shows up before the library update ends, instead of after loading every cover, when the system may have already stopped the app
- A library update that finds chapters for many titles no longer uses up the notifications that the system allows, which hid the ones that came after
- An update that the system stops tells what it found right away, instead of waiting for the sources that hang
- A new version of the app no longer puts the next automatic library update off
- The notification of a download that failed stays after the queue ends, and the one of the progress leaves when the downloads are paused
- Saving an image from the reader shows its notification again, with the buttons to share and delete it
- The notification of a restore isn't erased by the next backup
- Tapping the notification of the incognito mode turns it off even with the app closed
- Updating several extensions shows one confirmation for each, for two minutes
- "Skip this version" also stops the automatic download of that version, and the notifications of an app update no longer stay behind or close one another
- Marking as read from a notification goes on when one of the chapters no longer exists
- A new global search looks again in the sources that the last one was still waiting for, and opening a pasted link no longer takes the place of a newer search
- Saved searches bring back their text, and not only their filters
- A source where the whole first page is in the library goes on to the next one, when those titles are hidden, instead of showing no results
- The secure screen changes as soon as it's chosen
- The widget of the updates no longer gets stuck loading
- Choosing Shizuku without having it installed is refused, as it should be
- Canceling a library update in its first moments no longer keeps the next ones from starting until the app is closed
- Updating the library works right away after the app was closed in the middle of an update, which could leave the next ones waiting for minutes
- Automatic updates limited to Wi-Fi wait for it, instead of giving up until the next day. When the system stops one halfway, it goes on from there, instead of always checking the same first titles
- A title that is in more than one category is checked once per update, and not at all when one of them is left out of the updates
- Updating again only the titles that failed no longer says that the whole library couldn't be checked, and the notification of the failures goes away once there are none
- A chapter that the source replaces with another one keeps the page where it was left
- Migrating a title to itself no longer takes it out of the library, and chapters read in another scanlation stay read
- Trackers are asked how far they are before a chapter is sent, so what was read elsewhere is never taken back. What couldn't be sent waits for a connection and is tried again, also when a chapter is marked as read
- Adding a title to a tracker, removing it and changing its status finish even after leaving the page, and a reading date can be removed
- Unfinished downloads are no longer deleted along with the last finished chapter of a title
- Bookmarked chapters keep their downloads when a chapter is marked as read in Recents, and chapters marked as unread meanwhile aren't deleted after closing the reader
- New downloads start even when older ones failed, and changing from one network to another only pauses them. Trying a failed one again asks the source for new addresses
- An extension that is updated while it isn't trusted no longer stays with the old version in the list
- Two pages shown together appear once both are ready, and trying again loads the one that failed. A page that was saved broken is downloaded again
- A chapter that couldn't be opened from the list of the reader says why, and the page bar keeps working
- The time spent on a chapter is no longer counted twice or lost when changing to another one, and saving two pages as one image works in a new folder
- Moving a title to another category can be undone completely: it goes back to all of the categories it was in, and the manual order stays
- Marking many chapters as read or unread can be undone, with the page where each was left. The downloads and the trackers only change after that
- Restoring a backup no longer takes titles out of the library, nor brings back an older reading position, set of categories or edited details: what went further stays, and the rest is added up
- Automatic backups only delete the older ones after the new one is checked, and one that was cut short is thrown away
- Backups keep the saved searches, the manual order of the library, the update interval of a title and private tracking
- Options that mention categories follow them by name when restoring, instead of pointing to other categories
- Restoring keeps the entry that each tracker follows here, and the manual order of the titles that only are here
- Titles no longer land in the wrong category when restoring a backup made after an earlier restore
- An edited title is no longer saved over the original one with each update, and its downloads stay with it
- A title whose name changes in the source takes its downloads along
- Updating the library no longer undoes what was changed while it ran, nor brings back titles removed meanwhile
- Removing a title, cleaning up the downloads, or a new name in the source no longer touch the downloads of another title with the same name in the same source
- Downloads are still found when a source only changes upper and lower case in a name, and when it renames a chapter while "Download with ID" is on
- A library update waits up to three minutes when the phone loses its connection, and no longer lists titles as failing because of that, or because the update was stopped
- Stopping a library update also stops the categories added while it ran, and keeps what was already checked
- Titles that fail to migrate stay on the list, with a message, instead of counting as migrated
- Tapping the heart, or holding the cover, again after removing a title undoes it, instead of deleting its downloads, cover and edits at once
- Migrating only adds to the title it goes to, and no longer marks chapters read there as unread
- Updating all extensions with Shizuku installs them again
- Sharing a backup or the crash log from its notification works again
- Searching the chapters of a title shows them, instead of an empty page, and no longer says that the ones left out are missing
- The text of a search no longer sticks to the edge of its bar, when the back button is apart from it
- Selecting a range of chapters takes the right ones when some are missing or the list is searched
- Rotating the screen during a migration no longer closes the app
- Undoing "mark as read" for many titles waits for the marking to stop, so that none is left behind
- Tapping twice on the heart, on tracking, or on the filters no longer does it twice
- The search of one tracker no longer shows up in another one
- The filters of a source work again after rotating the screen, and "Popular" no longer goes back to the global search
- Touches no longer go through the pages of a migration, and touching outside of the editor of a title no longer throws the text away
- Deleting a second category while the first can still be undone no longer brings the wrong one back
- The lines between the settings start at the text also after scrolling, and their titles are no longer cut
- Some settings in Brazilian Portuguese say what they do, such as the one that deletes the downloads of read chapters
- Scrolling the updates takes less work, as the dates of the rows are only written once
- The pages of the settings stop listening to the options once they are closed, as does the search of the settings
- The search of the settings opens the page that has the option, also for data, storage, security and the pages of the reader
- The page of a title reads its chapters while it's being made, instead of after that
- The filters of the library are only laid out again when their order changes, instead of a few times each time it opens
- Going back to leave the app no longer opens the filters of the library, nor saves Recents as the starting tab
- The filters of the library leave with the bar at the bottom, instead of staying behind on their own, and going back always closes them first
- Menus are no longer cut, without their rounded corners, while they open
- The download icon of the chapters takes the color of the cover also in the rows drawn before it was known
- Lists of sources, the global search and the recommendations show sooner, and the library no longer reads itself again for each new title of theirs
- Saving the categories of titles, dragging a title to another category and reading on from its cover no longer freeze the screen
- Titles of a source that were added to the library from another page get their mark even when they are off screen
- One title without a name no longer keeps the rest of the page of a source from showing
- A page of the reader no longer loads without its progress ring when it takes the place of one that had just loaded
- Dragging the scroll bar of the library no longer reads the database for each title it goes through, when sorted by last read or by date fetched
- Going to another chapter in the reader, or marking one in its list, only changes the rows that need it instead of making the whole list again
- Going back from the reader no longer loads the cover of the title and its colors again, unless the cover was changed
- The colors of the covers in the library are kept from one start of the app to the next, instead of being worked out again
- The shortcuts of the app icon are only made again when they change, instead of each time a chapter is opened
- The page of a title and Recents take less work to refresh with a long download queue
- The app no longer waits for the extensions, the download folder and the colors of the covers to open, they are loaded meanwhile
- Sorting and filtering the library takes less work, and the first list shows up without an extra wait
- The library is no longer read again on each page turned in the reader, only when going back to it
- Finding the background color of a page and its size in the reader takes less memory and no longer holds up the screen
- Recents and Browse take less work to load, and the statistics read the trackers and the history of all titles at once
- Queueing or deleting many chapters, and opening a downloaded one, no longer asks the system about each file name
- Titles with many chapters are saved faster when a new one comes out
- Sorting chapters by number, opening the list of extensions, and making or restoring a backup take less work
- Scrolling the library no longer lays the screen out again on each step, nor asks the disk about the cover of each title that shows up
- Scrolling any list takes less work, above all in titles with many chapters
- The rows of chapters and of Recents, and the covers of the library, no longer make what they keep hidden most of the time
- The page of a title takes less work to open and to take the colors of its cover
- Floating bars no longer keep blurring what's behind them after they leave the screen
- The covers of a source take less work and memory to show up, and so do the ones of the global search and of a migration
- Filtering or sorting the library uses the covers on the screen again, instead of making most of them anew
- The loading circles of the reader and the icons of chapters being downloaded stop once they are out of sight
- Chapters waiting in the download queue no longer keep the app busy, and neither does looking for the next ones to download on each page turned
- The notification of a download is updated at most once per second, instead of twice for each page
- Recents no longer gets slower each time you come back to it
- The library and the page of a title no longer get slower each time the screen is rotated or the theme changes
- Global search no longer goes on reading the database after it's closed, which made the app slower with each search
- The screen of related titles only reads those titles, instead of every title in the database
- Rotating the screen on the page of a title no longer asks the trackers and the source for everything again
- Opening Browse no longer brings the icons of every extension into memory, where they took the place of the covers
- The list of extensions shows what's already known at once, instead of waiting for the network
- Updating the library no longer decodes each new cover only to throw it away
- The recent searches no longer paint the whole background again for each row
- Reading with a custom brightness or a color filter no longer keeps the processor awake, more so each time the reader settings were opened
- The images of the pages left behind in the reader are let go right away, which leaves more memory for the next ones
- Webtoon pages you go back to take up their own height right away, instead of moving the ones being read once they load
- A page still loading in Webtoon no longer takes the height of whichever page was there before it
- The page of an extension no longer closes by itself when another extension is installed, updated or removed
- Removing all the downloads of a title includes the ones of scanlators that are hidden
- The search of the settings opens at once and gets its list ready meanwhile, instead of holding up the screen
- Changing the categories of many titles reads them all at once
- Marking titles as read in the library leaves alone the chapters that already were
- Menus, dialogs and sheets take less memory for the glass behind them while they are open
- The library no longer stutters as its covers arrive: they don't lay the screen out again, and the ones of the next screen are already in memory
- Scrolling the library while the bar at the top hides or shows no longer lays the screen out again on every frame
- The library with covers of different heights uses the ones in memory instead of reading them again
- The list of titles to migrate opens faster, as it no longer reads all of their chapters
- Migrating one title no longer holds up the screen while its chapters and its cover are copied
- Opening the app no longer loads the WebView, which is left for the first time something is asked from the internet
- The widget of updates reads the chapters of each title once, instead of once for each new chapter
- A page that can't be decoded no longer shows an error only because there's a gap set for the hinge
- Titles of the local source open with fewer questions to the system about each file
- Sorting by title without the articles now follows the setting, and the filter of bookmarked titles counts as an active one
- Typing fast in the search of the library no longer shows the results of what was typed before
- Downloaded chapters no longer look like they aren't for a moment while the download folder is checked again, every hour
- Joined pages in the reader free the memory of the original ones right away, and a second page that can't be opened no longer hides the first
- Local titles without a cover take it from the first page of a chapter also when the page has no extension in its name

### Other
- The app says which parts of it Android should compile ahead of time, as its libraries already did
- Versions without debugging only write down detailed logs with verbose logging on
- The top of the screen no longer checks the battery saver on every frame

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
