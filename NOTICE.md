# Third-party notices

OuiLearn is copyright © 2026 Adil Amarsi and licensed under the GNU General Public License v3.0; each of our source files says so in its notice, and [AI-TRAINING.md](AI-TRAINING.md) explains its paragraph on AI. It uses or is based on the following work.

## Algorithms

- **FSRS** (Free Spaced Repetition Scheduler) by the open-spaced-repetition project. OuiLearn's scheduler in `core/src/commonMain/kotlin/app/ouilearn/core/srs/Fsrs.kt` is an independent Kotlin implementation that follows the reference implementation [py-fsrs](https://github.com/open-spaced-repetition/py-fsrs) (MIT licence, © open-spaced-repetition) and uses its published FSRS-6 default parameters.

## Sound effects

The interface sounds in `app/src/main/res/raw/` (`sound_correct`, `sound_done`, `sound_goal`) were synthesised for OuiLearn by `tools/make_sounds.py` from plain sine tones; no recordings or third-party samples are used. They are dedicated to the public domain under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). CI checks that every file in `res/raw` is listed in `tools/asset_licenses.tsv`.

## Icons

The launcher shortcut icons in `app/src/main/res/drawable/ic_shortcut_*.xml` draw glyphs from Google's Material Icons (Apache License 2.0, the same set the app uses through `material-icons-extended`) on the app's own coloured disc.

## Libraries

The bundled libraries are under the Apache License 2.0:

- Kotlin standard library, kotlinx.coroutines and kotlinx.serialization, by JetBrains
- AndroidX: Activity, Core, Compose (UI, Foundation, Material 3), Material Icons, Lifecycle, Navigation, Room, DataStore, WorkManager, by the Android Open Source Project

except for one:

- Protocol Buffers (a repackaged copy inside DataStore, `androidx.datastore:datastore-preferences-external-protobuf`), by Google, under the BSD 3-Clause licence

CI checks that every library in the release APK has a licence compatible with GPL v3 (`tools/check_licenses.py`).

## Reading texts

`reading.json` (built by `tools/build_reading.py` from `tools/reading/`) holds two kinds of text:

- Originals, reproduced word for word from the printed edition named after each one, as transcribed on French Wikisource (fr.wikisource.org), keeping that edition's spelling and punctuation. All of them are in the public domain: every author died more than 70 years ago, none was declared « mort pour la France » (which extends French copyright), and all were published before 1930, so they are also in the public domain in the United States. The English translations beside them were written for OuiLearn and are licensed CC BY-SA 4.0.
  - Jean de La Fontaine, *La Cigale et la Fourmi*, Fables, livre I, fable 1 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Corbeau et le Renard*, Fables, livre I, fable 2 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Victor Hugo, *Demain, dès l'aube…*, Les Contemplations, livre IV, poème 14 (1856). Text: Les Contemplations, Nelson, 1911. Public domain.
  - Paul Verlaine, *Il pleure dans mon cœur*, Romances sans paroles, « Ariettes oubliées », III (1874). Text: Romances sans paroles, Vanier, 1902. Public domain.
  - Arthur Rimbaud, *Le Dormeur du val*, Poésies (written in 1870, first published in 1888). Text: Poésies complètes, Vanier, 1895. Public domain.
  - Charles Baudelaire, *L'Albatros*, Les Fleurs du mal, 2e édition (1861). Text: Les Fleurs du mal, Poulet-Malassis et de Broise, 1861. Public domain.
  - Guy de Maupassant, *La Parure (le début)*, La Parure, publié dans Le Gaulois (1884). Text: Contes du jour et de la nuit, Marpon et Flammarion, 1885. Public domain.
  - Marcel Proust, *Longtemps, je me suis couché de bonne heure*, Du côté de chez Swann, « Combray » (1913). Text: Du côté de chez Swann, Gallimard, 1946. Public domain.
  - Jules Verne, *Vingt mille lieues sous les mers (le début)*, Vingt mille lieues sous les mers, Ire partie, chapitre 1 (1870). Text: Vingt mille lieues sous les mers, J. Hetzel, 1870. Public domain.
  - Voltaire, *Il faut cultiver notre jardin*, Candide, ou l'Optimisme, chapitre 30 (1759). Text: Candide, ou l'Optimisme, Garnier, 1877. Public domain.
  - Victor Hugo, *Les Misérables (préface)*, Les Misérables, préface (1862). Text: Les Misérables, Imprimerie nationale / Ollendorff, 1908. Public domain.
  - Blaise Pascal, *Le roseau pensant*, Pensées (1670). Text: Pensées, éd. Ernest Havet, Delagrave, 1852. Public domain.
  - Louis Hémon, *Maria Chapdelaine (le début)*, Maria Chapdelaine, chapitre 1 (1914). Text: Maria Chapdelaine, J.-A. LeFebvre, Montréal, 1916. Public domain.
  - Émile Zola, *Germinal (le début)*, Germinal, Ire partie, chapitre 1 (1885). Text: Germinal, G. Charpentier, 1885. Public domain.
  - Voltaire, *L'Ingénu (la lecture à la Bastille)*, L'Ingénu, chapitre 11 (1767). Text: Œuvres complètes de Voltaire, Garnier, 1879. Public domain.
  - Voltaire, *Zadig (l'ermite et la destinée)*, Zadig, ou la Destinée, chapitre 20 (1747). Text: Œuvres complètes de Voltaire, Garnier, 1879. Public domain.
- The Canadian Charter of Rights and Freedoms, articles 1, 2, 7, 15 (1) and 16 (1), part I of the Constitution Act, 1982, in French and English as published on the Justice Laws Website (laws-lois.justice.gc.ca). Both languages are the law's official wording, so the English is not a OuiLearn translation. Reproduced under Canada's Reproduction of Federal Law Order (SI/97-5), which lets anyone reproduce federal laws without charge or permission, provided the copy is accurate and is not presented as an official version. This copy is not an official version, and it is not covered by OuiLearn's CC BY-SA licence.
- Retellings in simple French, written for OuiLearn (CC BY-SA 4.0, with their English translations). The stories they follow are in the public domain:
  - *Le corbeau et le renard*, after Jean de La Fontaine, Fables, livre I, fable 2 (1668).
  - *La cigale et la fourmi*, after Jean de La Fontaine, Fables, livre I, fable 1 (1668).
  - *Le Petit Chaperon rouge*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le lièvre et la tortue*, after Jean de La Fontaine, Fables, livre VI, fable 10 (1668).
  - *La chèvre de monsieur Seguin*, after Alphonse Daudet, Lettres de mon moulin (1869).
  - *Le loup et l'agneau*, after Jean de La Fontaine, Fables, livre I, fable 10 (1668).
  - *La grenouille et le bœuf*, after Jean de La Fontaine, Fables, livre I, fable 3 (1668).
  - *Le lion et le rat*, after Jean de La Fontaine, Fables, livre II, fable 11 (1668).
  - *Le rat de ville et le rat des champs*, after Jean de La Fontaine, Fables, livre I, fable 9 (1668).
  - *Le Chat botté*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le chêne et le roseau*, after Jean de La Fontaine, Fables, livre I, fable 22 (1668).
  - *Cendrillon*, after Charles Perrault, Histoires ou contes du temps passé (1697).

## Test-only tools

Robolectric (MIT) and JUnit 4 (EPL 1.0) are used to run tests. They are not part of the app.

## Card content

Everything in `app/src/main/assets/deck/` is licensed under CC BY-SA 4.0 (see the `LICENSE` file in that folder), except the original texts in `reading.json`, which are in the public domain, and the Canadian Charter text there, reproduced under the Reproduction of Federal Law Order (see *Reading texts* above).

- `core.json`, `situations.json`, `mistakes.json`, `gender.json`, `lessons.json`, `grammar.json` and the topic-only cards in `topics.json` were written for OuiLearn.
- `frequency.json` is generated by `tools/build_frequency_deck.py` from:
  - **Lexique 4.15**: word frequencies, lemmas and genders. Boris New, Christophe Pallier, Gauvain Schalchli, Jessica Bourgin, Manuel Gimenes and contributors. <http://www.lexique.org>. Licensed CC BY-SA 4.0. New, B., Pallier, C., Schalchli, G., Bourgin, J. & Gimenes, M. (2026). *Lexique 4: a major upgrade of the « Lexique » French Lexical Database.* Behavior Research Methods.
  - **English Wiktionary**: glosses, example sentences, synonyms and antonyms, by Wiktionary contributors, licensed CC BY-SA 4.0 and GFDL (used here under CC BY-SA 4.0). Extracted by **Kaikki.org** using wiktextract: Tatu Ylonen (2022), *Wiktextract: Wiktionary as Machine-Readable Structured Data*, Proceedings of LREC 2022. <https://kaikki.org/dictionary/French/>

  Changes made: entries were selected and ranked by Lexique frequency, senses tagged obsolete, archaic, rare or offensive were dropped, glosses were shortened to at most three per word (a few replaced by hand where the first sense was not the useful one, listed in `tools/frequency_fixes.tsv`), noun genders were taken from Wiktionary headword lines where Lexique does not tell homographs apart, and register and region labels were mapped to OuiLearn's labels.
- `forms.json` is generated by `tools/build_forms.py` from:
  - **Lexique 3.83**: inflected word forms, their lemmas, parts of speech and frequencies. Boris New, Christophe Pallier and contributors. <http://www.lexique.org>. Licensed CC BY-SA 4.0. New, B., Pallier, C., Brysbaert, M. & Ferrand, L. (2004). *Lexique 2: A new French lexical database.* Behavior Research Methods, Instruments, & Computers, 36(3), 516–524. New, B., Brysbaert, M., Véronis, J. & Pallier, C. (2007). *The use of film subtitles to estimate word frequencies.* Applied Psycholinguistics, 28(4), 661–677.

  Changes made: only forms of words in the decks were kept, each pointing to the deck entries it can belong to, ordered by Lexique's film and book frequencies; readings as articles, pronouns, prepositions, conjunctions and other small grammar words point to `grammar.json` instead.
