# Third-party notices

OuiLearn is copyright © 2026 Adil Amarsi and licensed under the GNU General Public License v3.0, with an additional permission for Apple's App Store in [APP-STORE-PERMISSION.md](APP-STORE-PERMISSION.md); each of our source files says so in its notice. The cards, lessons, and texts are licensed CC BY-SA 4.0 instead. [docs/LICENSING.md](https://github.com/anotheropencontributor/OuiLearn/blob/main/docs/LICENSING.md) shows which part is under which licence. OuiLearn uses or is based on the following work.

## Algorithms

- FSRS (Free Spaced Repetition Scheduler) by the open-spaced-repetition project. OuiLearn's scheduler in `core/src/commonMain/kotlin/app/ouilearn/core/srs/Fsrs.kt` is an independent Kotlin implementation that follows the reference implementation [py-fsrs](https://github.com/open-spaced-repetition/py-fsrs) (MIT licence, © open-spaced-repetition) and uses its published FSRS-6 default parameters.

## Sound effects

The interface sounds in `app/src/main/res/raw/` (`sound_correct`, `sound_done`, `sound_goal`) were synthesised for OuiLearn by `tools/make_sounds.py` from plain sine tones; no recordings or third-party samples are used. They are dedicated to the public domain under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). CI checks that every file in `res/raw` is listed in `tools/asset_licenses.tsv`.

## Icons

The launcher shortcut icons in `app/src/main/res/drawable/ic_shortcut_*.xml` draw glyphs from Google's Material Icons (Apache License 2.0, the same set the app uses) on the app's own colour. The interface's icons come from the same set: those in `material-icons-core` from that library, and the others it uses copied unchanged, with their licence notice, into `ui/src/materialIcons` by `tools/copy_icons.py`.

The Obtainium badge in the README, `docs/images/badge-obtainium.png`, comes from Obtainium ([github.com/ImranR98/Obtainium](https://github.com/ImranR98/Obtainium), GPL-3.0), with its empty margin cut off. It is not in the app.

## Fonts

The interface is set in two typefaces under the [SIL Open Font License 1.1](https://openfontlicense.org), which allows bundling them with GPL software:

- Literata by TypeTogether, for French text and headings. Copyright 2017 The Literata Project Authors ([github.com/googlefonts/literata](https://github.com/googlefonts/literata)). Licence: `LICENSES/OFL-1.1-Literata.txt`.
- Inter by Rasmus Andersson, for the rest of the interface. Copyright 2016 The Inter Project Authors ([github.com/rsms/inter](https://github.com/rsms/inter)). Licence: `LICENSES/OFL-1.1-Inter.txt`.

The files in `ui/src/commonMain/composeResources/font/` are built by `tools/build_fonts.py` from the variable fonts in the Google Fonts repository: one static file per weight, cut down to the characters the app uses. Each keeps its copyright and licence notice in its name table.

## Libraries

The bundled libraries are under the Apache License 2.0, apart from the last:

- Kotlin standard library, kotlinx.coroutines, kotlinx.serialization, and kotlinx-datetime, by JetBrains
- Compose Multiplatform resources, which hold the interface strings and fonts, by JetBrains
- AndroidX: Activity, Core, Compose (UI, Foundation, Material 3), Material Icons, Lifecycle, Navigation, Room, DataStore, WorkManager, and Window, by the Android Open Source Project
- Okio, which DataStore reads and writes its file with, by Square
- Protocol Buffers (a repackaged copy inside DataStore, `androidx.datastore:datastore-preferences-external-protobuf`), by Google, under the BSD 3-Clause licence

CI checks that every library in the release APK and in the desktop packages has a licence compatible with GPL v3 (`tools/check_licenses.py`).

The desktop app (`desktop/`) also bundles:

- Compose Multiplatform and Skiko, by JetBrains, under the Apache License 2.0
- Skia, by Google, under the BSD 3-Clause licence, with the libraries Skia builds in under their own permissive licences
- SQLite (inside `androidx.sqlite:sqlite-bundled`), in the public domain
- dbus-java, by hypfvieh and contributors, and the SLF4J API, by QOS.ch, both under the MIT licence, used on Linux for reminders
- on Linux, and in the portable Windows version with a voice, a French voice, built by `desktop/packaging/french-voice/build.sh`:
  - Siwis, a voice for Piper by Michael Hansen and the Open Home Foundation, trained on [The SIWIS French Speech Synthesis Database](https://datashare.ed.ac.uk/handle/10283/2353) by Pierre-Edouard Honnet, Alexandros Lazaridis, Philip N. Garner, and Junichi Yamagishi, under CC BY 4.0. It started from a voice trained on the reader Cori Samuel in the [Hi-Fi Multi-Speaker English TTS Dataset](https://www.openslr.org/109/) by Evelina Bakhturina, Vitaly Lavrukhin, Boris Ginsburg, and Yang Zhang, also under CC BY 4.0
  - Piper, by Michael Hansen and the Open Home Foundation, under the GNU GPL v3 or later, with eSpeak NG (GNU GPL v3 or later), Open JTalk (BSD 3-Clause), JSON for Modern C++ (MIT), and uni-algo (MIT) built in
  - ONNX Runtime, by Microsoft, under the MIT licence, with the libraries it builds in under their own permissive licences. The Windows version is built with the changes [MSYS2](https://github.com/msys2/MINGW-packages) makes for MinGW-w64, under the BSD 3-Clause licence
  - on Windows only, the runtime libraries of MinGW-w64, under permissive licences, and of GCC, under the GNU GPL v3 with the GCC Runtime Library Exception
- a Java runtime made from OpenJDK by `jpackage`, under the GPL v2 with the Classpath Exception

Each desktop package carries the GNU GPL v3 (`LICENSE`) and this file in its app folder, under `resources`, and the Java runtime's own licences in the runtime's `legal` folder. The packages with the French voice keep its licences in `french-voice/licences` beside this file.

The iPhone and iPad app (`ios/`) has Compose Multiplatform, Skiko, Skia, and the same SQLite compiled into it, under the licences above, with the Kotlin/Native runtime, by JetBrains, under the Apache License 2.0. Its About screen credits them.

The Flatpak also brings, built from source by `desktop/packaging/flatpak`:

- eSpeak NG, the speech synthesiser, by the eSpeak NG project and Jonathan Duddington, under the GNU GPL v3 or later
- pcaudiolib, which eSpeak NG plays sound through, by Reece H. Dunn, under the GNU GPL v3 or later

## Reading texts

`reading.json` (built by `tools/build_reading.py` from `tools/reading/`) holds originals, retellings, and texts written for OuiLearn. Each text names its author, work, year, and licence, and the app shows them under it.

- Originals, reproduced word for word from the printed edition named after each one, as transcribed on French Wikisource (fr.wikisource.org), keeping that edition's spelling and punctuation. A cut is marked « […] »; where a declaration or a law is given as a choice of its numbered articles, its entry below names them. All of them are in the public domain: every author died more than 70 years ago, none was declared « mort pour la France » (which extends French copyright), and all were published before 1931, so they are also in the public domain in the United States. Traditional songs have no known author; the songbook they were taken from is named. The English translations beside them, and the notes, glossaries, and questions of every text, were written for OuiLearn and are licensed CC BY-SA 4.0.
  - Louise Labé, *Je vis, je meurs*, Euvres, sonnet VIII (1555). Text: Œuvres de Louise Labé, éd. Charles Boy, Lemerre, 1887. Public domain.
  - Étienne de La Boétie, *Discours de la servitude volontaire*, Discours de la servitude volontaire (1576). Text: Discours de la servitude volontaire, éd. Paul Bonnefon, Bossard, 1922. Public domain.
  - Marie de Gournay, *Égalité des hommes et des femmes*, Égalité des hommes et des femmes (1622). Text: La Fille d'alliance de Montaigne, Marie de Gournay, éd. Mario Schiff, Champion, 1910. Public domain.
  - René Descartes, *Le bon sens*, Discours de la méthode, première partie (1637). Text: Œuvres de Descartes, éd. Victor Cousin, Levrault, 1824. Public domain.
  - Jean de La Fontaine, *La Cigale et la Fourmi*, Fables, livre I, fable 1 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Corbeau et le Renard*, Fables, livre I, fable 2 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Loup et l'Agneau*, Fables, livre I, fable 10 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Lièvre et la Tortue*, Fables, livre VI, fable 10 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Chêne et le Roseau*, Fables, livre I, fable 22 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Jean de La Fontaine, *Le Lion et le Rat*, Fables, livre II, fable 11 (1668). Text: Fables, Bernardin-Béchet, 1874. Public domain.
  - Molière, *Au voleur !*, L'Avare, acte IV, scène 7 (1668). Text: Œuvres complètes de Molière, éd. Charles Louandre, Charpentier, 1910. Public domain.
  - Blaise Pascal, *Le roseau pensant*, Pensées (1670). Text: Pensées, éd. Ernest Havet, Dezobry et E. Magdeleine, 1852. Public domain.
  - Madame de Sévigné, *La chose la plus étonnante*, Lettre à Coulanges, 15 décembre 1670 (1670). Text: Lettres de Madame de Sévigné, éd. Monmerqué, tome II, Hachette, 1862. Public domain.
  - Madame de La Fayette, *Mademoiselle de Chartres*, La Princesse de Clèves, première partie (1678). Text: La Princesse de Clèves, Œuvres complètes, Lepetit, 1820. Public domain.
  - Madame d'Aulnoy, *La Belle aux cheveux d'or*, Les Contes des fées, « La Belle aux cheveux d'or » (1697). Text: Contes de Madame d'Aulnoy, Garnier Frères, 1882. Public domain.
  - Voltaire, *Zadig (l'ermite et la destinée)*, Zadig, ou la Destinée, chapitre 20 (1747). Text: Œuvres complètes de Voltaire, tome 21, Garnier, 1879. Public domain.
  - Montesquieu, *Le pouvoir arrête le pouvoir*, De l'esprit des lois, livre XI, chapitres 4 et 6 (1748). Text: De l'esprit des lois, Nourse, 1772. Public domain.
  - Denis Diderot, *Autorité politique*, Encyclopédie, article « Autorité politique » (1751). Text: L'Encyclopédie, 1re édition, tome 1, 1751. Public domain.
  - Jean-Jacques Rousseau, *Ceci est à moi*, Discours sur l'origine et les fondements de l'inégalité parmi les hommes, seconde partie (1755). Text: Œuvres complètes de J. J. Rousseau, tome 1, P. Dupont, 1823. Public domain.
  - Jeanne-Marie Leprince de Beaumont, *Le souper de la Belle et de la Bête*, La Belle et la Bête (1756). Text: Contes moraux pour l'instruction de la jeunesse, Barba, 1806. Public domain.
  - Voltaire, *Il faut cultiver notre jardin*, Candide, ou l'Optimisme, chapitre 30 (1759). Text: Candide, ou l'Optimisme, Œuvres complètes, tome 21, Garnier, 1879. Public domain.
  - Jean-Jacques Rousseau, *L'homme est né libre*, Du contrat social, livre I, chapitre 1 (1762). Text: Du contrat social, éd. Georges Beaulavon, Société nouvelle de librairie et d'édition, 1903. Public domain.
  - Voltaire, *Prière à Dieu*, Traité sur la tolérance, chapitre XXIII (1763). Text: Traité sur la tolérance, Œuvres complètes, tome 25, Garnier, 1879. Public domain.
  - Voltaire, *L'Ingénu (la lecture à la Bastille)*, L'Ingénu, chapitres 10 et 11 (1767). Text: Œuvres complètes de Voltaire, tome 21, Garnier, 1879. Public domain.
  - Beaumarchais, *La calomnie*, Le Barbier de Séville, acte II, scène 8 (1775). Text: Le Barbier de Séville, Œuvres complètes, éd. Édouard Fournier, Laplace, 1876. Public domain.
  - Louise d'Épinay, *Jolie ou charmante ?*, Les Conversations d'Émilie, deuxième conversation (1781). Text: Les Conversations d'Émilie, Humblot, 1781. Public domain.
  - Beaumarchais, *Le monologue de Figaro*, Le Mariage de Figaro, acte V, scène 3 (1784). Text: Le Mariage de Figaro, Œuvres complètes, éd. Édouard Fournier, Laplace, 1876. Public domain.
  - Olympe de Gouges, *Des maisons ouvertes dans l'hiver*, Remarques patriotiques (1788). Text: Remarques patriotiques, 1788. Public domain.
  - Assemblée nationale constituante, *Déclaration des droits de l'homme et du citoyen*, Déclaration des droits de l'homme et du citoyen, articles 1, 2, 4, 5, 6, 10 et 11 (1789). Text: Déclaration des droits de l'homme, Assemblée nationale, 1789. Public domain.
  - Olympe de Gouges, *Déclaration des droits de la femme et de la citoyenne*, Les Droits de la femme, préambule et articles 1, 6 et 10 (1791). Text: Les Droits de la femme. À la reine, 1791. Public domain.
  - Olympe de Gouges, *Femme, réveille-toi*, Les Droits de la femme, postambule (1791). Text: Les Droits de la femme. À la reine, 1791. Public domain.
  - Madame de Staël, *La morale fondée sur l'intérêt*, De l'Allemagne, troisième partie, chapitre XII (1813). Text: De l'Allemagne, Librairie Stéréotype, 1814. Public domain.
  - Madame de Staël, *L'esprit de conversation*, De l'Allemagne, première partie, chapitre XI (1813). Text: De l'Allemagne, Librairie Stéréotype, 1814. Public domain.
  - Alexis de Tocqueville, *La tyrannie de la majorité*, De la démocratie en Amérique (1835), deuxième partie, chapitre 7 (1835). Text: De la démocratie en Amérique, Pagnerre, 1848. Public domain.
  - Louis-Joseph Papineau, *L'heure n'a pas sonné*, Discours à l'assemblée des électeurs du comté de Montréal, Saint-Laurent, 15 mai 1837 (1837). Text: Les deux Papineau, L.-O. David, Eusèbe Sénécal et Fils, Montréal, 1896. Public domain.
  - Flora Tristan, *Jusqu'à présent, la femme n'a compté pour rien*, Union ouvrière, chapitre 3 (1843). Text: Union ouvrière, 2e édition, 1844. Public domain.
  - Étienne Parent, *La mission de la presse*, La Presse, conférence, 1844 (1844). Text: Répertoire national, vol. 2, J. Huston, Lovell et Gibson, Montréal, 1848. Public domain.
  - George Sand, *Le laboureur*, La Mare au diable, chapitre 2 (1846). Text: La Mare au diable, Quantin, 1889. Public domain.
  - François-René de Chateaubriand, *La grive de Montboissier*, Mémoires d'outre-tombe, première partie, livre III (1848). Text: Mémoires d'outre-tombe, éd. Edmond Biré, Garnier, 1910. Public domain.
  - George Sand, *Tu vas régner, ô peuple !*, Lettres au peuple, I : Hier et aujourd'hui (1848). Text: Questions politiques et sociales, Calmann Lévy, 1879. Public domain.
  - Victor Hugo, *Détruire la misère*, Discours à l'Assemblée législative, 9 juillet 1849 (1849). Text: Actes et paroles, Avant l'exil, Hetzel. Public domain.
  - Victor Hugo, *Demain, dès l'aube…*, Les Contemplations, livre IV, poème 14 (1856). Text: Les Contemplations, Nelson, 1911. Public domain.
  - Comtesse de Ségur, *La poupée de cire*, Les Malheurs de Sophie, chapitre 1 (1858). Text: Les Malheurs de Sophie, Hachette, 1929. Public domain.
  - Marceline Desbordes-Valmore, *Les Roses de Saadi*, Poésies inédites (1860). Text: Poésies inédites, Jules Fick, 1860. Public domain.
  - Marceline Desbordes-Valmore, *Les Séparés*, Poésies inédites (1860). Text: Élégies, Romances, Mélanges, Fragments, Poésies posthumes, Lemerre, 1886. Public domain.
  - Comtesse de Ségur, *À mon petit maître*, Mémoires d'un âne (1860). Text: Mémoires d'un âne, Hachette, 1894. Public domain.
  - Charles Baudelaire, *L'Albatros*, Les Fleurs du mal, 2e édition (1861). Text: Les Fleurs du mal, Poulet-Malassis et de Broise, 1861. Public domain.
  - Victor Hugo, *Les Misérables (préface)*, Les Misérables, préface (1862). Text: Les Misérables, Imprimerie nationale / Ollendorff, 1908. Public domain.
  - Chanson populaire, *Au clair de la lune*, Chansons populaires de France (1865). Text: Chansons populaires de France, Librairie du Petit Journal, 1865. Public domain.
  - Chanson populaire, *À la claire fontaine*, Chansons populaires du Canada, recueillies par Ernest Gagnon (1865). Text: Chansons populaires du Canada, Ernest Gagnon, 1880. Public domain.
  - Paul Verlaine, *Chanson d'automne*, Poèmes saturniens (1866). Text: Poèmes saturniens, Lemerre, 1866. Public domain.
  - Alphonse Daudet, *La Chèvre de M. Seguin*, Lettres de mon moulin, « La Chèvre de M. Seguin » (1869). Text: Lettres de mon moulin, Bibliothèque Charpentier, 1895. Public domain.
  - Charles Baudelaire, *L'Étranger*, Petits Poèmes en prose (1869). Text: Petits Poèmes en prose, Michel Lévy frères, 1869. Public domain.
  - Charles Baudelaire, *Enivrez-vous*, Petits Poèmes en prose (1869). Text: Petits Poèmes en prose, Michel Lévy frères, 1869. Public domain.
  - Arthur Rimbaud, *Ma Bohème*, Poésies (1870). Text: Poésies complètes, Vanier, 1895. Public domain.
  - Arthur Rimbaud, *Le Dormeur du val*, Poésies (1870). Text: Poésies complètes, Vanier, 1895. Public domain.
  - Jules Verne, *Vingt mille lieues sous les mers (le début)*, Vingt mille lieues sous les mers, Ire partie, chapitre 1 (1870). Text: Vingt mille lieues sous les mers, J. Hetzel, 1870. Public domain.
  - Louise Michel, *Je ne veux pas me défendre*, Mémoires, appendice : le procès de 1871 (1871). Text: Mémoires de Louise Michel, écrits par elle-même, Roy, 1886. Public domain.
  - Paul Verlaine, *Il pleure dans mon cœur*, Romances sans paroles, « Ariettes oubliées », III (1874). Text: Romances sans paroles, Vanier, 1902. Public domain.
  - Gustave Flaubert, *Un cœur simple*, Trois Contes, « Un cœur simple », chapitre 1 (1877). Text: Trois Contes, Louis Conard, 1910. Public domain.
  - Ernest Renan, *Qu'est-ce qu'une nation ?*, Qu'est-ce qu'une nation ?, conférence en Sorbonne, 11 mars 1882 (1882). Text: Qu'est-ce qu'une nation ?, Calmann Lévy, 1882. Public domain.
  - Guy de Maupassant, *La Parure*, Contes du jour et de la nuit, « La Parure » (1884). Text: Contes du jour et de la nuit, C. Marpon et E. Flammarion, 1885. Public domain.
  - Laure Conan, *Le métier de confidente*, Angéline de Montbrun, lettre de Mina à Maurice (1884). Text: Angéline de Montbrun, Beauceville, 1919. Public domain.
  - Émile Zola, *Germinal (le début)*, Germinal, Ire partie, chapitre 1 (1885). Text: Germinal, G. Charpentier, 1885. Public domain.
  - Robertine Barry (Françoise), *Quand l'université Laval en fera-t-elle autant ?*, Chroniques du lundi, 14 octobre 1895 (1895). Text: Chroniques du lundi, 1891-1895, Montréal, 1900. Public domain.
  - Edmond Rostand, *La tirade du nez*, Cyrano de Bergerac, acte I, scène 4 (1897). Text: Cyrano de Bergerac, Fasquelle, 1926. Public domain.
  - Émile Zola, *J'accuse…!*, Lettre à M. Félix Faure, président de la République, L'Aurore (1898). Text: L'Aurore, 13 janvier 1898. Public domain.
  - Henri Bergson, *Le Rire*, Le Rire. Essai sur la signification du comique, chapitre I (1900). Text: Le Rire, Félix Alcan, 1938. Public domain.
  - Anna de Noailles, *La Vie profonde*, Le Cœur innombrable (1901). Text: Le Cœur innombrable, Calmann Lévy, 1901. Public domain.
  - Émile Nelligan, *Soir d'hiver*, Émile Nelligan et son œuvre (1903). Text: Émile Nelligan et son œuvre, Beauchemin, 1903. Public domain.
  - Émile Nelligan, *Le Vaisseau d'or*, Émile Nelligan et son œuvre (1903). Text: Émile Nelligan et son œuvre, Beauchemin, 1903. Public domain.
  - Parlement français, *La loi de séparation des Églises et de l'État*, Loi du 9 décembre 1905 concernant la séparation des Églises et de l'État, articles 1 et 2 (1905). Text: Les textes de la politique française en matière ecclésiastique 1905-1908, Nourry, 1909. Public domain.
  - Alain, *Sous la pluie*, Propos sur le bonheur, LXIII (1907). Text: Propos sur le bonheur, Gallimard, 1928. Public domain.
  - Marcel Proust, *Longtemps, je me suis couché de bonne heure*, Du côté de chez Swann, « Combray » (1913). Text: Du côté de chez Swann, Gallimard, 1946. Public domain.
  - Marcel Proust, *La petite madeleine*, Du côté de chez Swann, « Combray » (1913). Text: Du côté de chez Swann, Gallimard, 1946. Public domain.
  - Louis Hémon, *Maria Chapdelaine (le début)*, Maria Chapdelaine, chapitre 1 (1914). Text: Maria Chapdelaine, J.-A. LeFebvre, Montréal, 1916. Public domain.
  - Fadette (Henriette Dessaulles), *Hiver blanc*, Lettres de Fadette, première série (1914). Text: Lettres de Fadette, première série, Imprimerie Populaire, Montréal, 1914. Public domain.
  - Colette, *Sido revient de Paris*, Sido (1930). Text: Sido, Hachette, Le Livre de Poche, 1961. Public domain.
- République française, *La Constitution de la Ve République*, Constitution du 4 octobre 1958, articles 1 à 3 (1958): Constitution du 4 octobre 1958 as amended on 23 July 2008, the official text published on Légifrance. A French official text, reused under Etalab's Licence Ouverte 2.0 (<https://www.etalab.gouv.fr/licence-ouverte-open-licence/>), which lets anyone copy and adapt it provided the source and the date of its version are named. The English translation was written for OuiLearn and is licensed CC BY-SA 4.0.
- The Canadian Charter of Rights and Freedoms, sections 1, 2, 7, 15 (1), and 16 (1), part I of the Constitution Act, 1982, in French and English as published on the Justice Laws Website (laws-lois.justice.gc.ca). Both languages are the law's official wording, so the English is not a OuiLearn translation. Reproduced under Canada's Reproduction of Federal Law Order (SI/97-5), which lets anyone reproduce federal laws without charge or permission, provided the copy is accurate and is not presented as an official version. This copy is not an official version, and it is not covered by OuiLearn's CC BY-SA licence.
- Retellings in simple French, written for OuiLearn (CC BY-SA 4.0, with their English translations). The stories they follow are in the public domain:
  - *Le corbeau et le renard*, after Jean de La Fontaine, Fables, livre I, fable 2 (1668).
  - *La cigale et la fourmi*, after Jean de La Fontaine, Fables, livre I, fable 1 (1668).
  - *La grenouille et le bœuf*, after Jean de La Fontaine, Fables, livre I, fable 3 (1668).
  - *Le lion et le rat*, after Jean de La Fontaine, Fables, livre II, fable 11 (1668).
  - *La poule aux œufs d'or*, after Jean de La Fontaine, Fables, livre V, fable 13 (1668).
  - *La laitière et le pot au lait*, after Jean de La Fontaine, Fables, livre VII, fable 9 (1678).
  - *Le renard et le bouc*, after Jean de La Fontaine, Fables, livre III, fable 5 (1668).
  - *Le loup et la cigogne*, after Jean de La Fontaine, Fables, livre III, fable 9 (1668).
  - *Le Petit Chaperon rouge*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le lièvre et la tortue*, after Jean de La Fontaine, Fables, livre VI, fable 10 (1668).
  - *Le rat de ville et le rat des champs*, after Jean de La Fontaine, Fables, livre I, fable 9 (1668).
  - *Le Chat botté*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le renard et la cigogne*, after Jean de La Fontaine, Fables, livre I, fable 18 (1668).
  - *Le laboureur et ses enfants*, after Jean de La Fontaine, Fables, livre V, fable 9 (1668).
  - *Renart et les anguilles*, after Le Roman de Renart, branche III (1180).
  - *Les souhaits ridicules*, after Charles Perrault, Les Souhaits ridicules (1693).
  - *La Belle au bois dormant*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le meunier, son fils et l'âne*, after Jean de La Fontaine, Fables, livre III, fable 1 (1668).
  - *La chèvre de monsieur Seguin*, after Alphonse Daudet, Lettres de mon moulin (1869).
  - *Le loup et l'agneau*, after Jean de La Fontaine, Fables, livre I, fable 10 (1668).
  - *Le chêne et le roseau*, after Jean de La Fontaine, Fables, livre I, fable 22 (1668).
  - *Cendrillon*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Le loup et le chien*, after Jean de La Fontaine, Fables, livre I, fable 5 (1668).
  - *Les fées*, after Charles Perrault, Histoires ou contes du temps passé (1697).
  - *Rose Latulipe*, after Philippe Aubert de Gaspé fils, L'Influence d'un livre, chapitre 5 (1837).
  - *La chasse-galerie*, after Honoré Beaugrand, La Chasse-galerie (1900).
  - *La Belle et la Bête*, after Jeanne-Marie Leprince de Beaumont, Magasin des enfants (1756).
  - *Les chandeliers de l'évêque*, after Victor Hugo, Les Misérables, première partie, livre II (1862).
  - *Le Tour du monde en quatre-vingts jours*, after Jules Verne, Le Tour du monde en quatre-vingts jours (1872).
  - *La dernière classe*, after Alphonse Daudet, Contes du lundi (1873).
  - *La parure*, after Guy de Maupassant, La Parure, publié dans Le Gaulois (1884).
  - *Trois duels pour un seul jour*, after Alexandre Dumas, Les Trois Mousquetaires, chapitres 4 et 5 (1844).
  - *L'arrestation d'Arsène Lupin*, after Maurice Leblanc, Arsène Lupin, gentleman-cambrioleur (1907).
  - *Le Fantôme de l'Opéra*, after Gaston Leroux, Le Fantôme de l'Opéra (1910).
  - *Micromégas*, after Voltaire, Micromégas, histoire philosophique (1752).
  - *Le chien et le fromage*, after Marie de France, Fables, fable 5 (1180).
  - *Le soleil veut se marier*, after Marie de France, Fables, fable 6 (1180).
  - *La poupée de cire*, after Comtesse de Ségur, Les Malheurs de Sophie, chapitre 1 (1858).
  - *Cadichon au marché*, after Comtesse de Ségur, Mémoires d'un âne, chapitre 1 (1860).
  - *Les petits poissons*, after Comtesse de Ségur, Les Malheurs de Sophie, chapitre 4 (1858).
  - *La Belle aux cheveux d'or*, after Madame d'Aulnoy, Les Contes des fées (1697).
  - *Le Prince Désir*, after Jeanne-Marie Leprince de Beaumont, Magasin des enfants (1756).
  - *La Cité des dames*, after Christine de Pizan, Le Livre de la Cité des dames (1405).
  - *Bisclavret*, after Marie de France, Lais (1170).
  - *L'Oiseau bleu*, after Madame d'Aulnoy, Les Contes des fées (1697).
  - *Ourson*, after Comtesse de Ségur, Nouveaux Contes de fées (1857).
- Texts written for OuiLearn (CC BY-SA 4.0, with their English translations): *Un mot sur le frigo*, *Petites annonces*, *Un texto de Montréal*, *Une carte postale de Bretagne*, *À la cabane à sucre*, *Un courriel au propriétaire*, *Faut-il interdire les voitures en centre-ville ?*, *Le 1er juillet, jour du déménagement*, *Le menu du Café de la Gare*, *Pour venir chez nous*, *La semaine au centre sportif*, *Hugo est malade*, *Le train de 17 h 52*, *Un appartement à visiter*, *Le chandail trop petit*, *Une lettre de candidature*, *L'affiche du local à poubelles*, *Une semaine sans cellulaire*, *Un chat, quatre noms*, *Où est le gâteau ?*, *Le perroquet de madame Gagnon*, *La valise grise*, *Répondre à tous*, *Pendant que vous dormez*, *Une semaine devant la boîte à livres*, *La carotte avait quelque chose à dire*, *Rendez-moi mon « vous »*, *Trop beau pour être vrai*, *Quatrième étage*, *De la file d'attente*, *Une fin de semaine au chalet*, *Dimanche à la boulangerie*, *La galette des rois*, *Le dépanneur*, *Un gros fantôme*, *Un brin de muguet*, *On enlève ses bottes*, *La Fête de la musique*, *L'apéro*, *Le Bonhomme a froid ?*, *Le Petit Nicolas*, *La Soirée du hockey*, *Ciné-cadeau*, *L'épluchette de blé d'Inde*, *Combien de bises ?*, *Une partie de pétanque*, *Samedi matin à l'aréna*, *La Guerre des tuques*, *Astérix*, *Passe-Partout*, *Petit Papa Noël*, *Les mauvaises fleurs*, *La Petite Vie*, *La Saint-Jean*, *Le Petit Prince*, *Vingt secondes de Tour de France*, *La pause de midi*, *Le réveillon*, *La Grande Vadrouille*, *Des chiffres et des lettres*, *Le cinq à sept*, *Quatre heures de philosophie*, *Les Belles-sœurs*, *Juillet ou août ?*.

## In the repository only

These are not part of the app.

- Robolectric (MIT) and JUnit 4 (EPL 1.0) are used to run tests.
- The Gradle wrapper (`gradlew`, `gradlew.bat`, and `gradle/wrapper`), by the Gradle authors, is under the Apache License 2.0.
- [CODE_OF_CONDUCT.md](https://github.com/anotheropencontributor/OuiLearn/blob/main/CODE_OF_CONDUCT.md) is adapted from the [Contributor Covenant](https://www.contributor-covenant.org) 2.1, under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Card content

Everything in `app/src/main/assets/deck/` is licensed under CC BY-SA 4.0 (see the `LICENSE` file in that folder), except the original texts in `reading.json`, which are in the public domain, the French Constitution there, reused under the Licence Ouverte 2.0, and the Canadian Charter text, reproduced under the Reproduction of Federal Law Order (see *Reading texts* above).

- `jokes.json` holds jokes and tongue twisters that are told all over France and Québec and have no known author. The wording, the English, and the explanations were written for OuiLearn.
- `core.json`, `situations.json`, `mistakes.json`, `gender.json`, `lessons.json`, `points.json`, `grammar.json`, `differences.json`, `places.json`, `small_words.json`, `which_tense.json`, and the topic-only cards in `topics.json` were written for OuiLearn. So was `sentences.json`, which `tools/build_sentences.py` makes from the lessons and the common mistakes. The files that keep track of the content, `index.json` and `ids.json`, are OuiLearn's too.
- `frequency.json` is generated by `tools/build_frequency_deck.py` from:
  - Lexique 4.15: word frequencies, lemmas, and genders. Boris New, Christophe Pallier, Gauvain Schalchli, Jessica Bourgin, Manuel Gimenes, and contributors. <http://www.lexique.org>. Licensed CC BY-SA 4.0. New, B., Pallier, C., Schalchli, G., Bourgin, J. & Gimenes, M. (2026). *Lexique 4: a major upgrade of the « Lexique » French Lexical Database.* Behavior Research Methods.
  - English Wiktionary: glosses, example sentences, synonyms, and antonyms, by Wiktionary contributors, licensed CC BY-SA 4.0 and GFDL (used here under CC BY-SA 4.0). Extracted by **Kaikki.org** using wiktextract: Tatu Ylonen (2022), *Wiktextract: Wiktionary as Machine-Readable Structured Data*, Proceedings of LREC 2022. <https://kaikki.org/dictionary/French/>
  - French Wiktionary (Wiktionnaire): many of the synonyms and antonyms in `tools/own_alternatives.tsv`, chosen by hand from its lists, by Wiktionnaire contributors, licensed CC BY-SA 4.0. Extracted by Kaikki.org as above. <https://kaikki.org/frwiktionary/>
  - OuiLearn: many of the example sentences (`tools/own_examples.tsv`, and some from the lessons), and some of the meanings, synonyms, opposites, and labels. Where Wiktionary has the same sentence as `tools/own_examples.tsv`, or nearly the same, `tools/wiktionary_examples.tsv` lists it, and it is credited to Wiktionary as well.

  Changes made: entries were selected and ranked by Lexique frequency, senses tagged obsolete, archaic, rare, or offensive were dropped, glosses were shortened to at most three per word, or replaced by hand with up to four where the first senses were not the useful ones (listed in `tools/frequency_fixes.tsv`), noun genders were taken from Wiktionary headword lines where Lexique does not tell homographs apart, and register and region labels were mapped to OuiLearn's labels.
- `forms.json` is generated by `tools/build_forms.py` from **Lexique 4.15** (above): inflected word forms, their lemmas, parts of speech, and frequencies.

  Changes made: only forms of words in the decks were kept, each pointing to the deck entries it can belong to, ordered by Lexique's frequency for each reading, with the order of some forms set by hand (`tools/forms_kept.tsv` and the tables in the script); readings Lexique files under a word they are no form of were taken out; readings as articles, pronouns, prepositions, conjunctions, and other small grammar words point to `grammar.json` instead.
- `homophones.json` is generated by `tools/build_homophones.py` from **Lexique 4.15** (above): the pronunciations of its word forms. Changes made: for each single word of `frequency.json`, the other words and forms Lexique gives the same pronunciation were kept, leaving out forms of the same word and rare spellings (under 0.05 occurrences per million words for a form of a deck word, under one per million for any other spelling) and spellings that are mostly said another way; a few pronunciations were corrected by hand (`SAID` in the script).
- `vocabulary_check.json` is generated by `tools/build_vocabulary_check.py`: a selection of words from `frequency.json` (above).

The sources of these files are in `tools/` and are not shipped in the app. The files with lessons, topics, reading texts, and corrections to the word list are under CC BY-SA 4.0 too, except the original texts, and each says so at its top. So are:

- `tools/forms_kept.tsv`, the reviewed order of the readings of some forms in `forms.json`
- `tools/deck_lock/`, a copy of the reviewed values of `frequency.json` and `forms.json` and of the feminines in `core.json` and `topics.json`. `tools/lock_deck.py` writes it, so that `tools/check_repo.py` can check every rebuild against it.
