# readalign-kotlin

[![Tests](https://github.com/apakabarlabs/readalign-kotlin/actions/workflows/tests.yml/badge.svg)](https://github.com/apakabarlabs/readalign-kotlin/actions/workflows/tests.yml)
[![Documentation](https://github.com/apakabarlabs/readalign-kotlin/actions/workflows/documentation.yml/badge.svg)](https://apakabarlabs.github.io/readalign-kotlin/)

Lines a speech recogniser's output up against the text that was read, and says when each word of that text was spoken.

This is not transcription. The words are known in advance; the recogniser is only asked where they are, and it will get some of them wrong. So words are matched by how alike they look on paper rather than by equality, and a word left unmatched has its time interpolated from the words around it.

This is a Kotlin/JVM port of [readalign-swift](https://github.com/apakabarlabs/readalign-swift). The tuned numbers and the cases all three libraries are held to are synced from its `make sync-yaml`, and a test holds the copies against that repository, so the ports cannot quietly drift apart.

## What it handles

- **A misheard word.** `stowage` comes back as `stoage`, `harbour` as `harbor`. Matched on similarity, so the word keeps its own time.
- **A word the recogniser wrote without its diacritics.** `čaša` comes back as `casa`, `łódź` as `lodz`. Likeness is measured with the marks lifted, or a short word in a language that uses them would not be found at all.
- **A word boundary in the wrong place.** `shouldst owe` comes back as `should stow`: the same sound, the gap moved one consonant cluster. Matched as a pair, on a stricter bar than a single word.
- **One written word heard as several**, and **several written words heard as one**.
- **A word nobody said.** A gap costs less than a bad pair, so a false start or an `um` is passed over instead of being pushed into a neighbouring word.
- **A run of words the recogniser dropped.** Their time is shared across the gap they left, by speech weight.

## Use

```kotlin
import fm.apakabar.readalign.RecognizedWord
import fm.apakabar.readalign.TranscriptAligner

val spans = TranscriptAligner.align(
    expected = listOf("From", "fairest", "creatures", "we", "desire", "increase"),
    heard = listOf(
        RecognizedWord("from", 0.00, 0.32),
        RecognizedWord("farest", 0.32, 0.81),
        RecognizedWord("creatures", 0.81, 1.44),
        RecognizedWord("we", 1.44, 1.60),
        RecognizedWord("desire", 1.60, 2.08),
        RecognizedWord("increase", 2.08, 2.72),
    ),
    duration = 3.0,
)

check(spans[1].start == 0.32)
check(spans[1].end == 0.81)
```

One span per expected word, in seconds, in reading order. What a word is on the page — which line it sits in, which of its letters get painted — stays with the caller.

A recording nothing was heard in comes back empty rather than with a span per word, because every span would be a guess dressed as a measurement:

```kotlin
import fm.apakabar.readalign.TranscriptAligner

check(
    TranscriptAligner.align(
        expected = listOf("From", "fairest"),
        heard = emptyList(),
        duration = 3.0,
    ).isEmpty(),
)
```

Words go in **as they are printed**, hyphens and elision marks and all: the parts of a hyphenated compound are counted before the marks are taken off, and a compound heard as three words cannot be matched without that count.

To ask only which word came back as which, without times:

```kotlin
import fm.apakabar.readalign.TranscriptAligner

val matches = TranscriptAligner.pair(
    expected = listOf("hearts", "shouldst", "owe"),
    heard = listOf("hearts", "should", "stow"),
    threshold = 0.6,
)

val movedBoundary = matches.any { it.expected == 1 until 3 && it.heard == 1 until 3 }
check(movedBoundary)
```

### Recogniser patches

`pair` and `align` both take an optional `equivalent`, called as `(written, heard, the written word before it)`. It is for pairs a particular recogniser reliably gets wrong in a way likeness cannot carry, and it is asked with either side joined up as well. Homophones are the common case: read aloud, `queue` comes back written `cue` and `rustle` comes back `Russell`, and those readings are good however little the spellings share.

```kotlin
import fm.apakabar.readalign.TranscriptAligner

val matches = TranscriptAligner.pair(
    expected = listOf("the", "heir"),
    heard = listOf("the", "air"),
    threshold = 0.6,
    equivalent = { written, heard, _ -> written == "heir" && heard == "air" },
)

check(matches.any { it.expected == 1 until 2 })
```

### Holding a word open through the silence after it

A recogniser marks where a word stops being audible, not where the voice has finished with it, so a passage played to the mark stops a hair short of itself. Give it the samples and the marks come back carried to the quiet:

```kotlin
import fm.apakabar.readalign.SilenceHold
import fm.apakabar.readalign.WordSpan

val samples =
    (FloatArray(1500) { 0.5f } + FloatArray(1000) { 0.0f } +
        FloatArray(2000) { 0.5f } + FloatArray(1000) { 0.0f })

val spans = SilenceHold.held(
    listOf(WordSpan(0.05, 0.10)),
    samples = samples,
    sampleRate = 10000.0,
)

check(spans[0].end > 0.10)
```

### Cutting one word out with the quiet around it

A recogniser also marks a word from where it is sure of it, which is past the consonant the word opens with: the burst of a `c` or a `ch` is quieter than the voice and comes before the vowel. Cut at the marks, `crime` is heard as `prime`. `SilenceHold.widened` moves each start back through the quiet before the word and each end on through the quiet after it, stopping where the recording speaks again. Neither edge passes the middle of the gap to the neighbouring mark, the ends of the recording, or `hold_limit` from its own mark, and an edge with no quiet before any of those stays where it was. So does an edge that would move by less than `least_widening`: a few milliseconds change nothing a listener hears, but they change what a recogniser answers about the cut. Two words marked edge to edge share that edge, and where it falls inside a sound it goes first to the middle of the nearest pause within `hold_limit`: read as a list in one breath, the next word's opening `s` or `f` sounds before its mark, and a cut at the mark ends the earlier word on it. The edge goes no further than the middle of either word, so a short word keeps the pause after it.

```kotlin
import fm.apakabar.readalign.SilenceHold
import fm.apakabar.readalign.WordSpan

val samples =
    (FloatArray(2000) { 0.001f } + FloatArray(500) { 0.003f } +
        FloatArray(1500) { 0.5f } + FloatArray(2000) { 0.001f })

val spans = SilenceHold.widened(
    listOf(WordSpan(0.25, 0.40)),
    samples = samples,
    sampleRate = 10000.0,
)

check(spans[0].start < 0.20)
```

### Hearing one recording in several framings

What a recogniser answers for one and the same speech turns on the silence around it, and a speaker starts and stops a recording wherever they please. `Framing.all` lists every lead silence of the shared `framings.yaml` with every tail silence of it, leads first, and `framed` puts one of them around the samples, each side counted to the nearest whole sample. `silence` gives those two counts to a caller that keeps its samples in a buffer of its own. Hearing a recording in all of them, and reading what it was heard as over all of them, answers for the speech rather than for one framing of it.

```kotlin
import fm.apakabar.readalign.Framing

val framings = Framing.all
val framed = framings[1].framed(floatArrayOf(0.5f, -0.5f), sampleRate = 10.0)

check(framings.size == 16)
check(framed.toList() == listOf(0.5f, -0.5f, 0f, 0f))
```

### Other languages

Time is shared out among unmatched words by a `SpeechWeighting`. `EnglishSyllableWeighting` counts vowel groups less a silent final `e`; `EvenWeighting` gives every word the same share, which is what a language it cannot count should use until someone writes one for it. Anything implementing the interface will do.

A weight that is not a finite number is read as one rather than trusted: a comparison against such a value is false whichever way round it is put, and it would otherwise travel through into every span.

```kotlin
import fm.apakabar.readalign.EvenWeighting
import fm.apakabar.readalign.RecognizedWord
import fm.apakabar.readalign.SpokenLanguage
import fm.apakabar.readalign.TranscriptAligner

val spans = TranscriptAligner.align(
    expected = listOf("kuća", "čaša", "šuma"),
    heard = listOf(
        RecognizedWord("kuca", 0.0, 0.8),
        RecognizedWord("casa", 1.0, 1.8),
        RecognizedWord("suma", 2.0, 2.8),
    ),
    duration = 4.0,
    language = SpokenLanguage(weighting = EvenWeighting()),
)

check(spans[1].start == 1.0)
```

### Numbers

Use `figures(text)` for a second spelling of the same phrase.
It rewrites “one day in two thousand and eighteen” as “one day in 2018”.
A standalone cardinal one stays unchanged because it can also be an article or pronoun.

Use `values` to get the integer readings of a single token before comparing similar spellings.
For words this covers 0 through 99 and the numbers and scales listed in the language table.
For figures, `14%` gives 14 and a decimal fraction gives an empty set.
For English it recognizes `fourteen`, `twenty-third`, `14` and `14%`.
A code such as `B2` is excluded even with letter readings enabled.
Use `agree` to compare the actual readings of two tokens.

A recogniser writes most numbers it hears in figures, and a text prints them in words. Given the language, a token with figures matches the words that say it, however many there are:

```kotlin
import fm.apakabar.readalign.Numerals
import fm.apakabar.readalign.TranscriptAligner

val matches = TranscriptAligner.pair(
    expected = listOf("Nací", "en", "mil", "novecientos", "noventa", "y", "seis"),
    heard = listOf("Nací", "en", "1996"),
    threshold = TranscriptAligner.matchThreshold,
    numerals = Numerals.of("spa"),
)

check(matches.last().expected == 2 until 7)
```

`align` takes the same through `SpokenLanguage(weighting, numerals)`. How each language says a number is `numbers.yaml`, synced from the Swift library, whose README describes it under "Numbers". `Numerals.of` answers null for a language that is not there.

## Install

Every version is published to GitHub Packages. Maven Central gets the latest version once
a month, so a new version may not be there yet.

In `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://maven.pkg.github.com/apakabarlabs/readalign-kotlin") {
            credentials {
                username = providers.gradleProperty("gpr.user")
                    .orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                password = providers.gradleProperty("gpr.key")
                    .orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
            }
            content { includeModule("fm.apakabar", "readalign-kotlin") }
        }
    }
}
```

In the module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("fm.apakabar:readalign-kotlin:0.33.0")
}
```

GitHub Packages asks for a token even for a public package:

- On your machine, create a
  [personal access token (classic)](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens)
  with the `read:packages` scope, and set `gpr.user` to your GitHub login and `gpr.key` to
  the token in `~/.gradle/gradle.properties`.
- In GitHub Actions, give the job `packages: read` and pass `${{ github.token }}` to the
  Gradle step as `GITHUB_TOKEN`.

A version that is on Maven Central needs only `mavenCentral()` and no token.

The API is not settled before 1.0 and may change between minor versions.

## Documentation

The [Dokka API reference](https://apakabarlabs.github.io/readalign-kotlin/) is generated from the public Kotlin API and deployed by GitHub Actions.

## Develop

```bash
make test
make lint
make docs
make build
make -C ../readalign-swift sync-yaml   # after the rules or cases change there
```

Every version is published to GitHub Packages by the [Release workflow](https://github.com/apakabarlabs/readalign-kotlin/actions/workflows/release.yml).
Once a month the [Maven Central workflow](https://github.com/apakabarlabs/readalign-kotlin/actions/workflows/maven-central.yml)
publishes a released version there, built from its tag.

## Lines of Code

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/apakabarlabs/readalign-kotlin/main/.github/loc-history-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="https://raw.githubusercontent.com/apakabarlabs/readalign-kotlin/main/.github/loc-history-light.svg">
  <img alt="Lines of Code graph" src="https://raw.githubusercontent.com/apakabarlabs/readalign-kotlin/main/.github/loc-history-light.svg">
</picture>
