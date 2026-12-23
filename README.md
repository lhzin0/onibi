<p align="center">
  <img src=".github/readme-images/banner.webp" alt="Onibi, a manga reader for Android" width="100%">
</p>

<p align="center">
  <b>English</b> · <a href="README.pt-BR.md">Português</a>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-3f88ff?style=flat-square&labelColor=0b0e22" alt="License: Apache 2.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3f88ff?style=flat-square&labelColor=0b0e22" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Kotlin-Views%20%2B%20Compose-3f88ff?style=flat-square&labelColor=0b0e22" alt="Kotlin, with Views and Compose">
  <img src="https://img.shields.io/badge/status-in%20development-ffb347?style=flat-square&labelColor=0b0e22" alt="Status: in development">
</p>

**Onibi** (鬼火, the blue ghost fire of Japanese folklore) is a free and open source manga reader for Android. It takes the solid base of [Rokku](https://github.com/rokku-app/rokku), [Yōkai](https://github.com/null2264/yokai), TachiyomiJ2K and Tachiyomi, and gives it a new look: floating glass bars, pages that take the color of each cover, and fewer steps between you and the next chapter.

> [!NOTE]
> Onibi is getting ready for version 1.0.0. There is no public release yet: for now, [build it from the source](#build-it-yourself).

## See it move

<table>
  <tr>
    <th width="33%">Recents</th>
    <th width="33%">Manga page</th>
    <th width="33%">Reader</th>
  </tr>
  <tr>
    <td><img src=".github/readme-images/recents.gif" alt="New chapters of a title open inside the list, then the tab changes to Updates"></td>
    <td><img src=".github/readme-images/manga.gif" alt="The manga page scrolls, with buttons and background in the color of the cover"></td>
    <td><img src=".github/readme-images/reader.gif" alt="The reader bar is dragged up and becomes the chapter list"></td>
  </tr>
  <tr>
    <td>New chapters come grouped by title. Open the group to read, download or mark each one.</td>
    <td>The buttons and the background take their color from the cover.</td>
    <td>Drag the bar up and it turns into the chapter list, without leaving the page.</td>
  </tr>
</table>

## Dark, light, or your own color

<img src=".github/readme-images/dark-light.webp" alt="Recents and the manga page in pure black and in the light theme" width="100%">

<table>
  <tr>
    <td width="33%"><img src=".github/readme-images/themes.gif" alt="The same screen in six themes"></td>
    <td>
      <h3>One look, many moods</h3>
      <ul>
        <li>Pick any color and the app builds a full palette around it.</li>
        <li>Ready-made light and dark themes, plus Material You on Android 12 or newer.</li>
        <li>Pure black for AMOLED screens.</li>
        <li>Glass from off to strong, on every floating bar and panel.</li>
        <li>Twelve launcher icons.</li>
        <li>A live preview shows each choice before you leave the settings.</li>
      </ul>
    </td>
  </tr>
</table>

## What it does

<img src=".github/readme-images/screens.webp" alt="Library, reader and appearance settings" width="100%">

| Find | Read | Keep |
|---|---|---|
| Library with categories, filters and dynamic groups | Paged and webtoon readers, with automatic scrolling | Backups, on demand or on a schedule |
| Recents in three tabs: all, history and updates | Two pages side by side on large screens | Restore that names what is missing and can leave out what you do not use |
| Search in all your sources at once | Chapter list and an end-of-chapter page inside the reader | Notes for each title, saved in the backups |
| Move titles from one source to another, one by one or in bulk | Downloads that resume, and the next chapters ahead of time | Reading statistics with a weekly summary |
| Titles that stop updating stay in a list, ready to migrate or remove | Sort and filter chapters with a tap | Categories locked with your fingerprint |
| Local files, with ComicInfo support | "Continue reading" widget on the home screen | Progress sent to MyAnimeList, AniList and MangaUpdates |

<img src=".github/readme-images/panels.webp" alt="Sort and filter of chapters, display options of the library and the list of titles with problems" width="100%">

Onibi has no content of its own. It opens files on your device and works with extensions from repositories that you choose to add.

## Private by default

No ads, no accounts, no usage statistics and no crash reports. The app talks only to the sources, repositories and trackers that you choose, and to GitHub to look for a new version. Details in [Privacy](docs/PRIVACY.md).

Coming from Rokku, Yōkai, Mihon or Tachiyomi? Your backup works here: see [how to move](docs/HELP.md#moving). For everything else, there is the [help page](docs/HELP.md).

## Build it yourself

You need JDK 21 and the Android SDK (Android Studio brings both).

```bash
./gradlew :app:assembleStandardDebug
```

The APKs go to `app/build/outputs/apk/standard/debug`. The debug app installs next to other versions, with its own data.

> [!NOTE]
> The login to some trackers still goes through the registrations of Rokku, the base project, until Onibi has its own. If both apps are installed, Android asks which one should receive the login: choose Onibi.

## Where it comes from

Onibi exists because each of these projects kept its code open.

```mermaid
flowchart LR
    T["<b>Tachiyomi</b><br/>Javier Tomás · 2015"] --> J["<b>TachiyomiJ2K</b><br/>Jays2Kings · 2019"]
    J --> Y["<b>Yōkai</b><br/>null2264 · 2024"]
    Y --> R["<b>Rokku</b><br/>Thiago Rocha · 2026"]
    R --> O["<b>Onibi</b><br/>2026"]
```

| Project | What Onibi owes to it |
|---|---|
| Tachiyomi, by Javier Tomás and contributors | The reader, the library, the extension system and the trackers. The original repository is no longer online. |
| [TachiyomiJ2K](https://github.com/Jays2Kings/tachiyomiJ2K), by Jays2Kings | The redesigned library, Recents, covers that color the page, and much of the reader. |
| [Yōkai](https://github.com/null2264/yokai), by null2264 | Years of upkeep, extension repositories, and new screens in Compose. |
| [Rokku](https://github.com/rokku-app/rokku), by Thiago Rocha | The direct base: current extensions, downloads that resume, and the update error list. |

It also has code or ideas from [Mihon](https://github.com/mihonapp/mihon), [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY), [TachiyomiEH](https://github.com/NerdNumber9/TachiyomiEH), [Komikku](https://github.com/komikku-app/komikku) and [Neko](https://github.com/nekomangaorg/Neko). The same credits are in the app, in **Settings → About → Credits**, and in [NOTICE](NOTICE).

Onibi is an independent project. None of the projects above maintains or endorses it, so please report problems with Onibi here and not to them.

## Contributing

Bug reports and ideas are welcome in the issues. Before a pull request, read [CONTRIBUTING.md](CONTRIBUTING.md).

## Disclaimer

The developers of this app have no affiliation with the content providers available, and the app hosts no content. The titles, covers and pages in the images above are fictional and were drawn for this page.

## License

```
Copyright 2015 Javier Tomás
Copyright 2024 null2264
Copyright 2026 Thiago Rocha
Copyright 2026 lhzin0

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
