# Contributing

Thanks for helping Onibi. Found a bug or have an idea? Open an issue with the template that fits.
For larger changes, please open an issue first, so the approach is agreed on before the work.

## Setup

You need JDK 21, the Android SDK, and basic knowledge of Android and Kotlin. Before a pull request, run:

```bash
./gradlew :app:testStandardDebugUnitTest lintKotlin
```

## Commit messages

Commits follow [Conventional Commits](https://www.conventionalcommits.org/): `type(scope): summary`,
written in English, imperative mood (`fix: stop X from happening`, not `fixed`/`fixes`). The scope
is optional and usually names the area touched (`extensions`, `updater`, `reader`, `lint`, ...).

Types used in this repo:

- `feat` - a new user-facing feature
- `fix` - a bug fix
- `refactor` - a code change that doesn't fix a bug or add a feature
- `perf` - a performance improvement
- `docs` - documentation only (README, CHANGELOG, code comments)
- `style` - formatting-only changes (whitespace, lint autofixes) with no logic change
- `test` - adding or correcting tests
- `build` - build system or dependency changes (Gradle, version catalog, ...)
- `ci` - CI/CD workflow changes (`.github/workflows/`)
- `chore` - everything else (repo maintenance, tooling, translation syncs)

`CHANGELOG.md`'s `[Unreleased]` section is updated by hand alongside the commits it describes,
in the same user-facing, prose style as the rest of the file (not a raw commit log). If you want a
sanity check of what's landed since the last tag, `cliff.toml` configures
[git-cliff](https://git-cliff.org/) to draft one from Conventional Commits -
run `git-cliff --unreleased` locally; it's a manual spot-check tool, not something CI runs.

## Translations

Source strings live in `i18n/src/commonMain/moko-resources/base/` (`strings.xml` and `plurals.xml`),
and each language has its own folder next to it. Pull requests with translations are welcome:
change only the files of your language and leave out what you did not translate.

Many translations come from [Rokku](https://hosted.weblate.org/projects/rokku/) and the projects before it.

## Fixes that belong to the base

If a bug also happens in [Rokku](https://github.com/rokku-app/rokku), it helps everyone to report it there
too. Problems with an extension go to the people who maintain that extension.
