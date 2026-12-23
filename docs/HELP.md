# Onibi help

[Português](HELP.pt-BR.md)

- [Getting started](#start)
- [Storage folder](#storage)
- [Backup and restore](#backups)
- [Moving from Rokku, Yōkai or another fork](#moving)
- [Entries skipped in a library update](#skipped)
- [The warning about large updates and downloads](#bulk)
- [Moving entries to another source](#migration)
- [Local source](#local)
- [Tracking](#tracking)
- [Common problems](#problems)
- [Cloudflare](#cloudflare)

<a id="start"></a>
## Getting started

Onibi comes with no content. It reads from **extensions**, which are separate apps, and from files on your own device.

1. Open **Browse** and pull up the extensions panel.
2. Open the repositories from its menu and add the address of a repository that you trust. Onibi does not recommend or maintain any.
3. Install an extension, trust it when asked, and open its source from **Browse**.
4. Open an entry and add it to the library.

<a id="storage"></a>
## Storage folder

Onibi keeps downloads, backups, covers and the local source in one folder that you choose. A folder created for it, such as `Onibi`, works best. To change it later, use **Settings > Data and storage**.

If you come from Tachiyomi 0.14 or older, choose the folder that you already used for it: the downloads are found if they are inside a folder named `downloads`.

<a id="backups"></a>
## Backup and restore

In **Settings > Data and storage** you can create a backup, restore one and set how often a backup is made by itself. A backup is a `.tachibk` file with the library, categories, chapters read, history, tracking and, if you choose, the settings.

- It does **not** hold downloaded chapters or the extensions themselves.
- Keep a copy outside the device.
- After restoring, install the extensions of the sources that you use and log in to the trackers again.

<a id="moving"></a>
## Moving from Rokku, Yōkai or another fork

Onibi installs beside them and does not touch their data.

1. In the old app, create a backup.
2. In Onibi, open **Settings > Data and storage > Restore backup** and choose that file.
3. Choose the same storage folder if you want Onibi to find the chapters already downloaded.
4. Log in to the trackers again.
5. Remove the old app only after checking that everything arrived.

Backups of Tachiyomi, Mihon, Yōkai and Rokku are accepted.

<a id="skipped"></a>
## Entries skipped in a library update

To spare the sources, an update can skip entries that are completed, that you have not started, that still have unread chapters, or that expect no release on that day. You choose which in **Settings > Library**, under **Smart update**. To update one entry anyway, open it and pull down.

<a id="bulk"></a>
## The warning about large updates and downloads

Asking one source for a lot at once can overload it and get your address blocked by the site. Update fewer entries, download in parts, and wait before you try again.

<a id="migration"></a>
## Moving entries to another source

Use it when a source closes or stops being updated.

1. Open **Browse** and then migration.
2. Choose the old source and the entries.
3. Choose in which sources to search and compare the results.
4. Confirm. Chapters read, categories and tracking go along if you leave them marked.

The new source may number chapters in another way, so check the progress afterwards.

<a id="local"></a>
## Local source

Put your own files in the `local` folder inside the storage folder, with one folder for each entry:

```
local/
  Name of the entry/
    cover.jpg
    Chapter 1/
      001.jpg
      002.jpg
    Chapter 2.cbz
```

Chapters can be folders of images or `.zip`, `.cbz`, `.rar`, `.cbr`, `.7z`, `.cb7`, `.tar`, `.cbt` and `.epub` files. Then open **Local source** in **Browse**.

<a id="tracking"></a>
## Tracking

This version works with AniList, MyAnimeList and MangaUpdates. Links to other services that come in a backup are kept, but not updated.

Log in to a service in **Settings > Tracking**. Then open an entry, tap the tracking button and link it to the same title in the service. From then on, your progress is sent as you read.

MangaUpdates has no login page: enter the user name and password of your account there. They are sent only to MangaUpdates.

Trackers go by the original or English title. When one does not know the name that your source uses, Onibi also looks for the original title in MangaUpdates, for the names in the description and for the author. If nothing comes up, type the original title.

If the login page returns to another app, that app uses the same return address: choose Onibi when Android asks.

<a id="problems"></a>
## Common problems

**A source does not load.** Open it in the WebView from its menu. If the site does not open there either, the problem is in the site. If it opens, update the extension.

**An extension is not updated.** Open the extensions panel and look for a pending update or a warning about trust. An extension signed by another key has to be removed and installed again.

**Library updates do not run by themselves.** Some makers stop apps in the background. In **Settings > Advanced**, turn off battery optimization for Onibi.

**Downloads stop.** Check the free space, the storage folder and the option that allows downloads only on Wi-Fi.

**The app closed by itself.** In **Settings > Advanced**, use **Dump crash logs** and attach the file to an [issue](https://github.com/lhzin0/onibi/issues). Onibi sends nothing by itself.

<a id="cloudflare"></a>
## Cloudflare

Some sites check whether you are a person before opening. Open the source in the WebView, wait for the check or complete it, and go back to the app. If it keeps coming back:

- update Android System WebView and Chrome;
- clear the cookies in **Settings > Advanced**;
- restore the default user agent in **Settings > Advanced**;
- try another network, or turn off the VPN.
