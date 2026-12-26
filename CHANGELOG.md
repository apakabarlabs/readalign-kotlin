# Changelog

## 0.34.0

### Added
- `Framing.all` lists the silences a recording is heard again in, every lead of the
  shared `framings.yaml` with every tail of it, leads first. `Framing.framed` puts one of
  them around the samples, and `Framing.silence` counts the samples of silence on each
  side for a caller that keeps its own buffer.

## 0.33.0

### Fixed
- `pair` and `align` ask `equivalent` before ruling out a join whose heard side has
  figures. A recogniser that writes "fall for" as `fall4`, or "fortnight" as `4 night`,
  is now matched when the patch vouches for that spelling. Without a patch such a join is
  still refused, and upgrading needs no code changes.

## 0.32.1

### Fixed
- Number readings recognize Unicode whitespace on Android without using a regex flag unsupported by ICU.

## 0.32.0

### Fixed
- `Numerals.figures` preserves circled letters next to numbers by using the same
  word boundaries as the number reader.

## 0.31.0

### Added
- `Numerals.figures` rewrites number words as digits in a phrase. It keeps a standalone
  cardinal one in words and marks ordinals according to the language.

## 0.30.0

### Changed
- `Numerals.values` replaces `isNumber`. It returns the integer readings of a token so
  callers can distinguish different spellings of one number from different numbers.

## 0.29.0

### Added
- `Numerals.isNumber` identifies a number written as a word or in figures, including
  ordinals and percentages. A mixed code such as `B2` remains a code.

## 0.28.0

### Added
- `letterSimilarity(written, said)` says how alike two words are, from 0 to 1, by the
  letters that differ. Pass both through `normalize` first. Accents count: `ñ` and `n` are
  different letters.
- `Numerals.of("spa", romanAndLetterCodes = true)` also matches Roman numerals, in Spanish
  and Polish, and codes made of letters and digits, in Spanish: `XIX` with `diecinueve`,
  `B2` with `be dos`. It is off by default.
- `Numerals.of("pol")` matches Polish numbers and percentages with the words they are read
  as, including years read as ordinals.
- Roman numerals require uppercase. Polish Roman numerals must have at least two letters.

### Changed
- Every version is now published to GitHub Packages, and Maven Central gets the latest one
  once a month. To use 0.28.0 before it is on Maven Central, add the GitHub Packages
  repository as the README shows.

### Fixed
- A Polish number made of tens and units matches its usual reading: `22` is
  `dwadzieścia dwa`.
- Matching Spanish codes keeps `ñ` distinct from `n` and `ü` distinct from `u`.

## 0.27.0

### Fixed
- Serbian numeral matching reads `9-8` as `devet osam` when speech recognition
  joins adjacent numbers with a hyphen. Zero is still spoken, so `9-0` reads
  `devet nula`. No caller changes are needed.

## 0.26.0

### Fixed
- `pair` and `align`, given `numerals`, pair a word printed with hyphens with its parts
  heard as separate words when a heard part is in figures: `twelve-hour` pairs with
  `12 hour`. Before, the figures kept the heard parts from being joined, and the printed
  word was left unpaired. Every heard part has to say its printed part: figures the
  number word, and any other part the same letters, so `twelve-hour` pairs with neither
  `20 hour` nor `12 hours`. Your code needs no change: raise the version.

## 0.25.1

### Changed
- The library reads its bundled rules with kotaml 0.114.0, the YAML parser it depends on,
  in place of 0.113.0, which 0.114.0 deprecates parts of. Gradle picks the newer of two
  kotaml versions, so an app that asked for an older one now runs with 0.114.0. Your code
  needs no change: raise the version and build.

## 0.25.0

### Added
- `Numerals.of(code)` says how a language says a number, from `numbers.yaml`, shared by
  every port; `eng`, `spa` and `srp` are there, and `Numerals.languageCodes` lists them.
  It answers null for a language that is not there.
  Languages are named by their ISO 639-3 codes; `srp` is Serbian in Latin script.
- `pair` takes `numerals`, and `align` takes it in `SpokenLanguage(weighting, numerals)`.
  With it, a token with figures matches the words that say it, on either side and however
  many words they take: `34` matches `thirty-four`, `1996` matches
  `mil novecientos noventa y seis`, `21st` matches `twenty-first`, `$12` matches
  `twelve dollars`. Two tokens with figures match when they say the same number: `4:30`
  and `4.30`, `1,000` and `1000`.
- `Numerals.reads` and `Numerals.agree` answer the same question for one token, for a
  caller that decides what counts as said.
- `Numerals.isFigure`, `Numerals.isSign` and `Numerals.isPunctuation` tell whether a
  character, given as the `String` a reader sees as one, is a figure, a sign or a mark
  that a token with figures keeps, for a tokenizer that cuts words the way this library
  reads them.

### Changed
- `normalize` keeps figures, a punctuation mark between two of them and a currency sign,
  `%` or `‰` touching them: `34` stays `34`, `2.5` stays `2.5`, `$12` stays `$12` and no
  longer equals `12`. A token with figures is no longer passed over as empty; it matches
  only the same figures, or the words that say it, and never by likeness, so `1983` no
  longer pairs with `1985`.
- `spoken` keeps a currency sign, `%` or `‰` touching figures: `$12,` is `$12`.
- A token with figures matches words heard apart that, joined, are the token written
  together, with or without numerals: `COVID-19` matches `COVID 19`.
- A heard word is asked against as many written words as it has characters, counted
  as every word is compared and no longer as UTF-16 units, so all three ports give the
  same alignment where a word has combining marks or letters outside the Basic
  Multilingual Plane.
- A word that mixes letters and figures matches only the same word, with or without
  numerals: `COVID-19` no longer matches a heard `COVID`, nor `B2` a heard `B`.
- `equivalent` is given words normalised the new way, with figures, signs and marks
  between figures kept, and is not asked about a run joined for a token with figures: a
  patch keyed `covid` for `COVID-19` no longer applies.
- `spoken` keeps combining marks at the end of a word, as the Swift port already did:
  `है` keeps its vowel sign, and a letter outside the Basic Multilingual Plane is no
  longer cut in half.
- `align` takes `language: SpokenLanguage` in place of `weighting`: both the weighting and
  the numerals belong to the language of the passage. A caller that passed
  `weighting = w`, or `w` in fourth place, passes `language = SpokenLanguage(w)`. Without
  numerals, a number heard in figures and printed in words is unmatched, as before, a
  number with a sign no longer matches the same figures without it, and figures heard for
  the same printed figures now match where they were passed over. The Swift and Python
  ports match numbers the same way in 0.25.0 and take `numerals` as an argument of its
  own.

## 0.24.0

### Changed
- `pair` and `align` match any number of written words against one heard word when the
  heard word is exactly those words run together: a recogniser that hears "a nurse at"
  and writes "anurseat", or runs a whole line into one word, no longer leaves the words
  unmatched. The comparison ignores case, punctuation and Latin accents, as every match
  does; it does not forgive a single other letter. Before, more than two written words
  matched one heard word only when the caller's `equivalent` patch table listed them.
- A heard word that is similar to the joined words but not identical still joins at most
  two of them, at the join bar of 0.9 similarity as before, and `equivalent` is still
  asked about runs of at most `vouched_join_span` (six) words.
- No code change is needed to upgrade. Results change where a recogniser ran three or
  more words into one: those words now come back matched instead of missed. The Python
  and Kotlin ports change the same way in 0.24.0.

## 0.23.0

### Changed
- `widened` moves a cut two words share into the middle of the pause it lies in, not
  only a cut inside a sound. A cut on the last quiet frame before the next word, or a
  frame past the end of a pause, played the first sound of the next word with the
  earlier one, or took the quiet opening of a word such as an `r` or `m` from it. A cut
  counts as lying in a pause when it is no further from one than `least_widening`
  (30 ms), and it stays put when the middle is closer than that. The move is bounded by
  the middles of the two words, not by `hold_limit`. Two words whose timestamps leave a
  gap inside one pause
  also meet in its middle, rather than in the middle of the gap: running `widened`
  again over its own output no longer moves those cuts.
- No code change is needed to upgrade, but most cuts between words with a pause between
  them move. Over 1,199 recordings of a lexical trainer in six languages, 9,828 cuts,
  the cuts closer than 30 ms to speech fell from 1,147 to 77, and no cut moved into
  sound.

## 0.22.0

### Changed
- `SilenceHold.widened` also moves a cut between two words that falls inside a sound when
  the recogniser left a gap between their timestamps, not only when the earlier word's
  end equals the next word's start. A word that begins with a vowel usually gets a start
  timestamp about 0.2 s into the vowel, while the word before ends where the vowel
  begins, so the cut fell inside the vowel and clipped the start of the word. The two
  words now share one cut in the middle of the pause before the vowel. To find that
  pause, a word end inside a sound searches forward and a word start searches backward;
  words whose timestamps overlap are left as they are.
- No code change is needed to upgrade, but cuts can move: across the 154 recorded
  sonnets of the test corpus, 35 of about 17,500 word boundaries moved, 22 of them out
  of sound and none into it.

## 0.21.0

### Changed
- `SilenceHold.speechThreshold` no longer counts anything quieter than 2% of the
  recording's voice level as speech (`quiet_below_voice` in `rules.yaml`). A synthesised
  recording with stretches of exact digital silence set the noise floor at zero, so the
  faint hiss in every pause counted as speech and no pause was found. Recordings of real
  speech keep their thresholds: none of the 154 sonnets of the test corpus falls below 3%.
- `SilenceHold.widened` moves the cut shared by two adjacent words, where the earlier
  word's end timestamp equals the next word's start, into the middle of the nearest
  pause when that cut falls inside a sound. It moves at most `hold_limit` (0.6 s) and no
  further than the middle of either word. In a list read with no gap between timestamps,
  the next word's opening `s` or `f` sounds before its timestamp, and a cut there left
  that sound at the end of the earlier word.
- No code change is needed to upgrade; cuts and detected pauses can move.

## 0.20.0

### Changed
- `SilenceHold.widened` leaves an edge on its mark when it would move by less than
  `least_widening` (30 ms), each edge judged on its own and the distance counted in
  samples. Over six thousand trainer words, edges moved by a few milliseconds lost as
  many words to the recogniser as they won and sounded the same. 0.19.0 was not
  released in this port; the Swift and Python 0.19.0 counted the distance in seconds.

## 0.18.0

### Added
- `SilenceHold.widened` gives each word the quiet on both sides of it. A start goes
  back through the quiet before the word and an end on through the quiet after it,
  stopping where the recording speaks again, at the middle of the gap to the
  neighbouring mark, at the ends of the recording, or at `hold_limit` from its own
  mark. A cut along these edges keeps the opening consonant a recogniser leaves
  outside its mark, so `crime` is no longer heard as `prime`.

## 0.17.2

### Fixed

- The alignment rules ship at `fm/apakabar/readalign/rules.yaml` instead of the
  root of the jar, so an Android app that also depends on another library with a
  `rules.yaml` no longer fails to merge its resources. Nothing changes for code
  that calls the library. A build that worked around the clash with
  `packaging { resources { excludes += "rules.yaml" } }` or `pickFirsts` drops that
  line: with it, one of the libraries was left without its rules.

## 0.17.1

### Changed

- Published to Maven Central as `fm.apakabar:readalign-kotlin`, signed, instead
  of JitPack. The code is the same as 0.17.0.

  Before:

  ```kotlin
  repositories { maven("https://jitpack.io") }
  dependencies { implementation("com.github.apakabarlabs:readalign-kotlin:v0.17.0") }
  ```

  After:

  ```kotlin
  repositories { mavenCentral() }
  dependencies { implementation("fm.apakabar:readalign-kotlin:0.17.1") }
  ```

  Drop the JitPack repository if nothing else comes from it.

## 0.17.0

### Fixed
- `Pieces.heard` recovers speech omitted at the beginning of an overlapping piece, but
  only when that speech lies beyond the preceding piece's coverage. It asks the isolated
  head through its last pause and uses the existing short-trim retries for unstable empty
  answers.

## 0.16.0

### Fixed
- `Pieces.joined` retains one distinct word that lies wholly in the gap before a shared
  seam run. It no longer loses a real word heard only by the coming piece, while words
  overlapping the agreement and repeated or partial edge words are still discarded.

## 0.15.2

### Fixed
- Unmatched words before a shared seam run are discarded again. Keeping them in 0.15.0
  preserved real words at isolated seams but preserved far more duplicated edge words
  across the 154-recording corpus.

## 0.15.1

### Fixed
- A non-empty answer is no longer asked again merely because speech precedes its first
  word. The 0.15.0 recovery did not recover the measured missing beginnings and changed
  104 of 154 server readings and 139 of 154 Apple readings for the worse.

## 0.15.0

### Fixed
- `Pieces.joined` retains words that only the coming piece heard before the shared seam
  run. They used to be discarded together with the duplicate run.

## 0.14.0

### Fixed
- `Pieces.heard` recovers a non-empty answer when quiet follows its last word and speech
  then resumes in the same piece. It asks again from two seconds before that word and
  joins the answer only at shared normalised words; without an agreement it keeps the
  original answer.
- Pieces that had no shared audio now overlap by up to two seconds, whether the cut itself
  fell on a pause or on the length limit. A seam that already had a pause-based overlap
  is unchanged.

## 0.13.1

No behavioural changes. This keeps the three ports on the same release number while
the Python package corrects its reported distribution version.

## 0.13.0

### Added
- A work-level equivalence may join up to six printed or recognised words. Longer joins are impossible unless the caller explicitly vouches for the complete normalised phrase; similarity alone keeps the old two-word limit.

## 0.12.2

No runtime behaviour changes.

### Changed
- The documented JitPack coordinate now names the current release.
- CI runs the complete Makefile build, including generated documentation and comment policy checks.
- CI uses the current Node 24-based Gradle setup action.
- Releases are created by a manually dispatched GitHub Actions workflow after the full build passes.

## 0.12.1

### Fixed
- The count in the note about seams that share no ground. It said ten readings of 154 were cut that way and every one of them gained a word; counted rather than guessed, 57 seams of 631 meet edge to edge, in 51 of the readings, and ten of those visibly gain a word. And the floor that was measured lowered every seam under it, 223 of the 631, rather than only the 57 that need it, so what is disproved is that floor and not the idea.

## 0.12.0

`least_overlap`, which 0.11.0 added, is gone again. It was measured and cost more than it saved; use 0.10.0 or this, not 0.11.0.

### Removed
- `least_overlap` from `rules.yaml` and `Rules`, and the floor it put under the overlap between two pieces. Two pieces can again meet edge to edge where no pause offers itself to begin the next at.

  What the floor was for is real: pieces that meet exactly share no ground, the join has nothing to settle them by, and a word invented at the edge of one of them stands. Of 631 seams over 154 readings, 57 are cut that way, in 51 of the readings, and ten of those visibly gain a word on the side that pads its input to a fixed length.

  What it cost is larger, and the floor measured was the wrong one: it lowered the start of every seam under it, 223 of the 631, to mend 57. Moving the start of a piece changes the length of what the model is asked, and this model answers a different length with different words: between two of the three sides, 222 differences with no floor, 225 at two seconds, 248 at half a second. A floor that applies only where the overlap is nothing has not been measured.

## 0.11.0

`Pieces.cuts` never hands back two pieces that meet edge to edge. Nothing you call changes; where the pieces fall does. **Measured worse than 0.10.0 and undone in 0.12.0.**

### Changed
- The next piece begins one pause earlier than the last ended, as before, and now never less than `least_overlap` earlier. Where no pause offered itself the two pieces met exactly, shared no ground at all, and the join had nothing to settle them by — a recogniser invents a word while it is hearing the last of what it was given, and with nothing in common there was nothing to catch it against. Measured over 154 readings, ten of them were cut that way and every one of those gained a word on the side that pads its input to a fixed length; with the floor the invented word is gone from all ten and two of the readings come back word for word alike with the other side.
- Beginning the next piece earlier can leave more than a piece still to ask, and then there is one more piece than there would have been. The last of them is mostly ground already covered, which the join takes off.

## 0.10.0

Nothing you call has to change. If you turn a recogniser's tokens into words yourself, that is now a call.

### Added
- `spoken` gathers a recogniser's tokens into the words they spell. A recogniser answers in tokens, not in words — `be`, `aut`, `y's` — and where one word ends is the model's convention rather than the caller's. Written out by each side, one returns `beauty's` where another returns `beautys` and a third splits the word in two, and the three readings cannot be held against each other however alike they heard the sound. A token opening with the sentencepiece mark, a space or `|` opens a word; each word is timed from the token it opens with to the one it closes with; marks at either end of a word are the model's punctuation and are left off, while marks inside it stay.

## 0.9.0

`Pieces.joined` drops the second copy of a seam word by the text alone. Nothing you call changes; what comes back does, and `same_moment` is gone from `rules.yaml`.

### Changed
- The overlap is settled by the longest run the two pieces say alike inside it: everything the coming piece says up to the end of that run comes off. Before, a word was a second copy if it was marked within `same_moment` of one already kept and spelled the same. The clock is the one thing two builds of one model do not share: measured on a sonnet, the same word came back 0.20 s apart in two pieces of one recording, just outside the bar, and a different runtime puts it somewhere else again. So one build kept the word twice and another kept it once, from the same recording and the same cut. The words agree where the marks do not.
- The run is looked for anywhere inside the overlap rather than at its edges, because a recogniser drops or invents a word at the edge of what it was given: one piece ended `...by time decease we` where the other heard no `we` at all, and a run pinned to the edges finds nothing and leaves the whole overlap said twice. A run of a single word counts only when it is the whole of what the coming piece says in the overlap.
- Past the run the coming piece is believed and the piece before it is not: they cover the same seconds there, and the one that goes on past them heard them with what follows while the other was hearing the last of what it was given. So a word invented at the edge of a piece now goes rather than standing in the reading.
- A word the reading genuinely says twice at a seam is still kept twice, and pieces that disagree about the overlap still keep what each of them said.

### Removed
- `same_moment` from `rules.yaml` and `Rules`. Nothing reads it now, and a number left behind reads as one the code obeys.

## 0.8.0

Nothing you call has to change. If you hand a piece of a recording to a speech recogniser, there is a new call to hand it over through.

### Added
- `Pieces.heard` asks the recogniser through you, and asks again with less of the tail while nothing comes back. Parakeet answers some pieces of ordinary speech with no words at all, and whether it does turns on where the piece starts and how long it is together rather than on the speech in it: the mel statistics are taken over the piece, so its length moves them, and past some edge the decoder predicts blank at every frame. The lengths to take off and the order to try them are `ask_again_trims` in `rules.yaml`, and `shortest_worth_asking_again` is the length below which nothing heard is simply an answer. What comes back this way is missing whatever was said in the trimmed tail, which the overlap with the next piece covers.

## 0.7.0

Nothing you call has to change. If you cut a recording with `Pieces.cuts` and stitched the answers back together yourself, that part is now a call.

### Added
- `Pieces.joined` turns what each piece came back with into one reading, placed in the seconds of the whole recording. The pieces overlap, so a word at a seam arrives twice, and the second copy goes by time and text together, on `same_moment` in `rules.yaml`: how close two marks of one word have to be for the overlap to have said it once. Left to each caller, this is where two sides that cut a reading identically still end up with different transcripts.
- A piece the recogniser had nothing to say about adds nothing, which is an answer rather than a fault. A transcript missing for a piece, or one too many, raises `UnevenPiecesException` rather than being paired off until the shorter of the two runs out: every word after the missing one would be placed at the wrong moment, and the reading would come back looking whole.

## 0.6.0

Nothing you call has to change. There is a new call for anyone who hands a long recording to a speech recogniser.

### Added
- `Pieces.cuts` says where to cut a recording into the pieces a recogniser is asked one at a time, and `Pieces.pauses` says where it is quiet long enough to cut. A recogniser handed a long reading cuts it into windows of its own, and every runtime cuts differently: one took fifteen-second windows and dropped the last line of a forty-second reading, while another was handed the same reading whole. Cut it here first and every side is asked the same question.
- Four numbers in `rules.yaml` decide it: how long a piece may be, the earliest it may end, how long quiet has to last to count as a pause, and how close two marks of one word have to be for the overlap to say it once.

### Notes
- A reading with hardly any silence in it is cut on length alone. Quiet is measured against the quietest tenth of the recording itself, so where that tenth is already speech, no pause stands out from it.

## 0.5.0

Nothing you call has to change, and the library stops being fourteen megabytes heavier than it needs to be.

### Changed
- Where a word is cut into letters is now decided by the rules this library shares rather than by any table the platform carries. The marks that join one consonant to the next are named in `rules.yaml`, and the letters of eleven writing systems are pinned letter by letter in the cases.

### Removed
- `com.ibm.icu:icu4j`. It was brought in because neither `java.text.BreakIterator` nor the `\X` of `java.util.regex` cuts a word the way the sibling ports do, and each is wrong in a different place. Writing the cut down and sharing it answers that without the fourteen megabytes, which on a phone were paid for a table the operating system already has.

## 0.4.0

First release of this library in Kotlin. Nothing to migrate from.

It answers the same question, and to the same cases, as the Swift and Python libraries: all three read one set of tuned numbers and one set of cases, so they cannot quietly come to disagree. The version starts at 0.4.0 rather than 0.1.0 because those numbers and cases are shared, and a shared change moves every library to the same version in the same release.

### Added

Three calls, for the case where you already hold the text that was read aloud.

- `TranscriptAligner.align` takes the words of that text, the words a speech recogniser returned with the start and end it heard each at, and the length of the recording. It returns one start and one end per word of your text, in seconds, in reading order. A recording nothing was heard in returns nothing rather than a span per word.
- `TranscriptAligner.pair` answers the same question without times: which written word came back as which heard word. Its `threshold` is how alike two words must be to count as the same word; its optional `equivalent` lets you vouch for a pair a particular recogniser always gets wrong, such as `heir` heard as `air`.
- `SilenceHold.held` is the one call that needs the recording. A recogniser marks where a word stops being audible, not where the voice has finished with it, so a passage played to the mark stops a hair short of itself; this carries each mark into the quiet behind it, and never into the word that follows.

Plus `EnglishSyllableWeighting` and `EvenWeighting`, which decide how the recording is shared out among words the recogniser did not return at all, so that a long word does not get the same slice of a pause as `a`.

The alignment tolerates what recognisers do to a text they were not given: a misspelt word keeps its own time, a word written without its diacritics is still the word, a word boundary put in the wrong place is matched across both words at once, a hyphenated compound heard as three words is timed across all three, two written words heard as one share the stretch between them, and a word nobody said is passed over instead of being pushed onto a written word.

### Notes for a reader coming from another port

Two differences are the language's, not the library's.

- Comparing two spellings brings them to one Unicode spelling first. Swift compares its strings by canonical equivalence and needs no such step; Kotlin compares them by code unit, so a port leaving it out would pass its own tests and disagree with its siblings on any word carrying a mark.
- Words are counted in the letters a reader sees rather than in the units the JVM stores a string in, so `İstanbul` does not gain a syllable and `Ångström` does not lose its ring. Where those letters are cut apart is decided by rules this library shares with its siblings rather than by anything the JVM carries: `java.text.BreakIterator` cuts a zero-width joiner away from the word it joins, and the `\X` of `java.util.regex` breaks a Devanagari conjunct in two, so either would have this library read a Persian or Hindi word as something its siblings do not read it as.
