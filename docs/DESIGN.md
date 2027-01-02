# Design

This page says what OuiLearn is for, how each part of it behaves, and why. [FEATURES.md](FEATURES.md) has the code behind each part, and [ARCHITECTURE.md](ARCHITECTURE.md) maps the modules.

| Subject | Sections |
| --- | --- |
| Studying | [Scheduling](#scheduling), [daily limits](#daily-limits-and-extra-cards), [after a break](#after-a-break), [marks](#cards-marked-i-know-it-or-not-sure), [directions](#card-directions), [levels](#levels), [answer checking](#answer-checking) |
| Cards | [Where the content comes from](#where-the-content-comes-from), [homograph genders](#homograph-genders), [regional forms](#regional-forms), [explicit meanings](#explicit-meanings), [making a card](#making-a-card), [cards from a list](#cards-from-a-list), [personal notes](#personal-notes) |
| Pages | [Today](#today), [topics](#topic-focus), [the trainers](#a-trainers-first-page), [lessons](#lessons), [reading](#reading), [tapping a word](#tapping-a-word-and-the-underline), [finding something](#finding-something), [progress](#progress-and-the-picture-to-share), [routines](#sharing-a-routine), [the first two weeks](#a-plan-for-the-first-two-weeks), [setup](#setup-and-the-tour), [rating the app](#rating-the-app), [looking for an update](#the-reminder-to-look-for-an-update) |
| Look and movement | [Appearance](#appearance), [tabs and motion](#tabs-and-motion), [wide screens and keyboards](#wide-screens-and-keyboards), [moving between screens](#moving-between-screens-vibration-and-sound) |
| Underneath | [No server](#no-server), [backups](#backups), [updates and progress](#updates-and-progress), [every platform](#one-program-on-every-platform), [reproducible builds](#reproducible-builds) |

## What the app is for

OuiLearn helps people learn French and keep it. That means words, but also the expressions, grammar constructions (*avoir beau*, *quitte à*), linking words, and idioms that make French sound natural. The original brief came from a B2 learner aiming for C1–C2, so depth at the top end matters. The app also works for someone starting from zero, and for intermediate learners who skipped "obvious" words along the way.

Spaced repetition is at the centre of the app. Lessons, reading, situations, and looking a word up from another app are there so the learner meets words in context. Each of them lets the learner add a word to the same FSRS queue with one tap. No feature should add a second review queue, a second score, or another idea of what "knowing a word" means.

The links go both ways. Lessons are suggested from the words the learner already knows, the underline shows which words in a text they haven't learned yet, and a word's page lists where they will meet it. A lesson or a mistake ends with links to the trainers that practise the same point.

Requirements that shape everything else:

- Spaced repetition, with cards that can be marked **I know it**, **Not sure**, or **Ignored**.
- France and Québec French together, with the learner's region first and the other visible.
- Rich cards: translations, examples, synonyms, opposites, and register (soutenu, courant, familier…).
- Both directions (French → English and English → French), and a choice between flipping and typing.
- Progress survives app updates and can be moved to another device. Backups can be encrypted.
- Free software (GPL-3.0), with free data only, credited properly, and suitable for F-Droid.
- No servers. The app works fully offline.
- Plain, specific wording in the app, and code comments only where they explain why.

## How each part works

### Scheduling

FSRS-6 is the scheduler used by modern Anki. It is well documented and openly licensed (the reference implementation, py-fsrs, is MIT). It predicts recall better than SM-2 and lets the learner pick a target retention instead of tuning ease factors. The port lives in `core/srs/Fsrs.kt` and uses the published default weights. `FsrsReferenceTest` checks it review by review against results from py-fsrs. Per-user weights are not trained, since that needs a few thousand reviews per learner. Time between reviews counts in study days by default, as in Anki, since a learner who reviews late at night and again the next morning has slept in between.

### Daily limits and extra cards

New cards a day and the maximum of reviews keep the workload steady. Every new card adds reviews for weeks, and a learner who starts too many stops coming back. So the limits hold by themselves, and the day's cards have an end. A learner with time left can still go on, a few cards at a time: each tap adds five new words, or twenty of the reviews the maximum held back. They come from the same queue in the same order. Nothing is stored, and the next day starts from the usual limits. The button says what it adds and that new words mean more reviews later. New cards never continue on their own, and they stay paused while reviews are held back.

When the reviews go past the daily maximum, new words pause by themselves. The pause works, but someone who gets there again and again has new words one week and none the next. So the app asks once whether they want half as many a day. It asks instead of changing the number, because some learners like a full day and don't mind the pauses. The question comes when the learner is back on Today after some cards, never before the first one, since whoever opens the app has come to study. It doesn't come right after a few days away. Those make a pile too, and it goes away without a lower number.

### After a break

Someone who comes back after two weeks finds a pile of reviews, and may leave again at the sight of it. So Today says **Good to see you again** and offers as many cards as the daily goal, with **Study all** under it for those who want everything. The cards most likely to be remembered come first. They are the quickest to answer and gain the most from a review now, and the ones already forgotten lose little by waiting. The streak that ended isn't mentioned.

New words wait until the pile is down to the daily goal, since each one would add to it. That changes what some learners are used to, so anyone who had the app before is asked first, on the day it would matter.

When the pile is several times the daily goal, the app asks once whether to spread it over the coming days, and says how many a day that makes and for about how long. It asks because both answers are good ones. Some want to know that everything is there, and others want a day that ends. The share is larger than the daily goal, since reviews that are done come back too: at the goal alone, a pile of a few hundred takes months. Spreading only holds cards back from the day, as the daily maximum does. Rescheduling them would put dates in their history that no answer gave them. The learner can stop at any time, and nothing has to be put right then.

A large pile can take months to clear, and someone who only reviews old words for that long stops learning. So after two weeks the app asks whether a few new words a day should come back. It asks instead of deciding, and **Not yet** is as good an answer. On any day, waiting or not, new words are one tap away beside **Study**.

A session never ends on a bare countdown. When the only cards left are in a learning step of a few minutes, the screen says so. It offers to go through them now, to take a few more cards while they wait, or to stop. Today counts only the cards that can be answered at once.

### Cards marked I know it or Not sure

The flags change the memory model instead of hiding cards. The app stores **I know it** as mastered and **Not sure** as shaky, the words used here. Marking a card mastered sets its stability to at least 180 days, so it comes back rarely but still comes back (this can be turned off in Settings). Marking it shaky sets stability to 3 days and makes it due in one to three days, so sorting a hundred words doesn't bring a hundred back the next morning. A card marked mastered before it was ever answered comes back after six to eighteen months, each at its own time. With a desired retention under 90%, the longest wait is the learner's own interval where that is longer, and above 90% they come back sooner. Someone who marks a whole level in one evening would otherwise have all of it back in the same three weeks, half a year later. At a stability of 180 days, a word that is really known is still likely to be remembered after eighteen months. The shaky flag clears itself once the card's stability passes 21 days. The mastered flag clears itself when the card is forgotten (rated Again), since a forgotten word isn't mastered and shouldn't be hidden when mastered words are switched off. In the word list a small figure stands before a mark, because **I know it** and **Known** would otherwise look like two names for one thing: the first is what the learner said, the second what the reviews show.

### Card directions

Each entry has a recognition card (French → English) and a production card (English → French). They are scheduled separately because recognising a word and producing it are different skills. By default the production card is held back until the recognition card has been seen on an earlier day, so a new word is never asked both ways on the same day. Later on, if both directions of a word are due, a session asks only one of them and leaves the other for the next day. Seeing « chat » → cat just before cat → ? would give the answer away and inflate the second result. An answer counts for the whole day even when **Card direction** is changed after it. Otherwise the words of the morning would all come again the other way round, with their answers still fresh.

The ⇄ button in Study asks one direction for a session, for someone who wants to work on saying things in French, say. It holds the cards that are due in that direction and nothing more, because reviewing cards ahead of time to fill a session would weaken the schedule. Free practice below it is for anyone who wants more. It saves nothing, so the ten minutes it keeps between a word's two directions are enough there, where a review waits for the next day. The setting stays as it is, and nobody gets English → French cards from the button after turning them off. On the first day there are none, since every word is still to be seen in French, so the menu says when they start and which setting changes it.

A third direction, listening, is off by default. It plays the French and asks for the meaning, or for what was heard when the learner types. It is a card of the same entry in the same queue, not a separate listening mode. It only starts once another direction of the word has started on an earlier day, because hearing a word is practice for a word already met, not a way to meet it.

Some words can't be answered from the word alone: *avec* on a card for “with it” reads as “with”, and *clin* means nothing outside *un clin d'œil*. The front of those French to English cards has the card's own example under the word, with a line that says to read it in context. About 360 cards have it. On the others a sentence would give the answer away, so they keep the word by itself. The sentence is French only, and its words don't open anything until the answer is shown.

When another common word sounds the same (*vert*, *verre*, *vers*), the card says so and shows the part of speech, and typing the other word counts as hearing right. It does the same when another card or a small grammar word has the same spelling (*avoir* the verb and the noun, *ton* the tone and “your”), so the learner knows which is asked. Typing asks for the article only when it is spoken. Listening cards are made for every entry when the setting is turned on. Turning it off keeps them and their progress, so switching back loses nothing.

### Where the content comes from

- Core deck: hand-written. Constructions, idioms, register ladders, and regional pairs are where open dictionaries are weakest and where an advanced learner gains the most.
- Frequency deck: about 19,700 cards for the 20,000 most frequent lemmas of Lexique 4.15, with glosses and synonyms from English Wiktionary via Kaikki.org, and examples from Wiktionary or written for the app. A word whose noun and adjective mean the same thing has one card. Generated by `tools/build_frequency_deck.py`, so it can be rebuilt when either source updates.
- Topic decks: short themed lists (work, health, travel…). A topic links to words that already exist in the other decks and adds only what is missing, mostly collocations and set phrases. A word that appears in a topic is not learned twice.
- Modern French: two topics cover current slang and texting abbreviations. These cards have a register and a note on how casual, dated, or regional each one is, so a learner can recognise *avoir le seum* and know where not to say it.
- Only CC BY-SA or more permissive data is bundled. Each source is credited in `NOTICE.md` and in the app's About screen, with a description of what was changed. [LICENSING.md](LICENSING.md) shows which part comes from where.

### One way to write a card

A learner sees thousands of cards, and soon reads their form as well as their words. If one card puts *informal* before the meaning and the next one after it, or parts two senses with a comma here and a semicolon there, the difference looks as if it meant something. So each habit has one rule, listed in [CONTENT.md](CONTENT.md#one-way-to-write-a-card).

- Wordings of one sense share a line, because a card that lists "victory" and "win" as two meanings says that the word has two.
- A label comes first, so that nobody learns "to die" and finds out afterwards that the word is slang. It isn't repeated when the tag under the word says it.
- *Dated* is the only word for old words. *Old* beside "old man" or "old ship" reads as part of the meaning.
- The British and the American word are marked where they stand together. Alone, each follows the English the learner chose.
- A preposition stands last where the English needs none, because the conjugation drills and the search for words of the same meaning read what stands first as a phrase of its own.
- A phrase that ends on *de* or *à* can't be said as it stands. The trainer for constructions asks what goes in the gap, and the one for expressions asks for the whole phrase, so the type follows from the title.
- The full form of an abbreviation isn't a meaning. As one, it would be taken as an English answer.

Some differences are kept. Proverbs keep each English version whole. A title keeps both forms where people say both (*sain et sauf / saine et sauve*).

### Small words with a card

Small words are learned in sentences, so most of them have a page and no card. A beginner still has to know *je*, *avec*, and *où* before any sentence makes sense, and lessons alone don't bring a word back when it's due. So 32 of them have a card at A1. *Le*, *de*, *à*, *y*, and *en* have none: what they do depends on the words around them, and a card with "of, from" on it would teach little.

A tap in a text still opens the grammar word, because its meaning has every use (*qui* is *who* in a question and *that* in *le train qui part*), and the card has only the first one. The button there adds the card.

The cards came in 2.3.0. A learner who was at A2 or above by then would have found thirty words to sort that they had read for months, so theirs were marked **I know it** by the update. Beginners get them as new cards, spread over the first weeks. So does anyone who starts with 2.3.0 or later, whatever level they pick, since nobody knows yet what they have read.

### Homograph genders

Lexique marks words like *poêle* or *poste* as epicene because it does not separate homographs. Showing "m/f" for *la banque* would teach the wrong thing. So the frequency builder takes the gender from Wiktionary's headword line, picks the entry with the most senses as the main one, and adds a note for the other meaning (*la poêle* is a pan, *le poêle* a stove). A short override list in the builder handles the few words where that guess is wrong.

### Levels

The setup asks for a level, but all levels stay enabled. The level decides the order of new cards: cards at or above the learner's level come first, easier ones later. Within a level, the cards come in an order chosen by hand, with an expression or idiom from the core deck after every four words. A beginner's first cards are a few phrases to use at once, such as « bonjour », « oui », and « merci », and the first numbers. Their first words have people, food, and places among the verbs, because nobody can say much with *être* and *pouvoir* alone.

The order used to be by frequency. Lexique counts film subtitles, so words from crime films came early in a level, and words for the kitchen or the office late. The first words of a level are also what a learner judges it by. Frequency is still there as **Most common words first**, for someone who watches a lot of films or trusts the numbers more, and so is a random order. The learner can also change how often expressions come. Learners who had the frequency order moved to the chosen one, since they had never been asked to pick it. The words they had started stayed as they were, and only the next new ones changed.

Above A1, the learner can sort the easier words quickly: learn it, not sure, I know it, or don't show again. A B2 learner can still have gaps in A2 vocabulary, and hiding easier cards would leave those gaps open. The words just below the learner's level come up first there, since someone who knows them knows « bonjour » too. Among those, the rarest come first, with each topic shared out over the level. Rarity goes by film subtitles, which seldom name a nationality, a school subject, or an ordinal, so without that a B2 learner began with « slovaque », « salvadorien », and « nigérien ».

A few easier words also come with the new cards each day. They take about a third of them at most: at three or eight new cards a day, five easier words left little room for the level the learner chose. The share holds over three days, so that it works for two cards a day. A single card a day is always of their level. They give way to words the learner asked for or put in a list, since someone who types up this week's class list wants those first. Someone who had the app before keeps their number until they change how many new cards they want, and a number set by hand stays as it is, whatever the pace, also when it was set before this rule.

The level doesn't have to be right for good. Once the learner has started most of the words of their level, Today and the Lessons tab offer to move up. A learner who knows the easier words at once is offered to mark the rest of that level as known. Each offer is made once, and nothing changes until the learner says yes. Moving up keeps all progress: the words already started stay in review, and those not met yet still come up.

That offer comes early, at four words in five started, so that new cards don't run dry. Finishing is another moment, and it goes by words known, as on Progress. The page says that most of the words are done, since it comes at 98 %: the last few may not have come up yet. Words the learner ignored don't count, or someone who set aside a few dozen could never finish. It has a page of its own, because months of work deserve more than a line. The page comes after the cards and is told once. It asks about the next level only if the learner hasn't moved up yet, and staying is as good an answer as moving: Progress keeps the way up open. There is no confetti, since the end of the session just had it. The stairs show what was done and what is left, and the ball only moves when the learner does.

A finished level stays finished when an update adds words to it. Nobody should lose what they finished because the app grew.

### Today

Today answers three questions in order: what to study, what to do after that, and what else there is. Cards come first, because reviews that wait are the ones that get lost. The panel that starts them is the only coloured one and has the page's only filled button. It says how many cards are ready, about how long they take, and how far the goal is. The time comes from the learner's own answers, so there is none until three days have some.

**Next for you** names one thing, not a list, so nobody has to choose before they start. Something they were writing when the app closed comes first, then an unfinished text or lesson, under the heading **Not finished yet** instead, since both headings would say the same thing twice. Otherwise it is the lesson or text that fits. **Something else** offers three others, and the one picked stays until the study day ends. Something that has been read or done leaves the page at once, and so does a trainer after a round. A text that the routine has waiting for a later day isn't offered before it. A beginner at A1 is offered lessons alone until three lessons or texts are done. Before that, a text of a hundred words has too few they can know.

At A1 and A2, the text is the one with the largest share of words the learner knows, and Reading starts with the same one. A beginner's texts are all about as easy to read for someone who knows their words, so what makes one harder is the words. The page says how many they know, since that is why it is this text. It doesn't say how many the text has. For weeks a beginner knows about a third of them, and since small words aren't counted, they can read more than that share says. The words choose the text only once the learner knows a fifth of them. Someone who starts at A2 knows many words that no card has asked, so until then the count would say more about the app than about them, and the texts keep their usual order. From B1, any text of the level has enough known words, and variety matters more.

**Your routine** stands right under the cards, for everyone, since a plan nobody sees isn't followed. Until it has steps of its own, one line says that it is only flashcards, with **Add** beside it. Steps left today take the place of **Next for you**: the learner has already chosen what comes next. Only a question the app has to ask goes before them.

A window or tablet with room for three cards has the routine as the third, so its place no longer costs the tiles any height. It has the week from Progress, with a tick on each day that was done. The day's steps come first, and the week goes when both don't fit, since the steps are what is left to do. Each step has a line there, or two for a long title, since a finger's row has the height for them anyway. With a mouse the lines stand closer together, as in any list to tick off, and three of them fit under the week. From three on, a long title is cut off there, to leave the week its place. With more than the card lists, a line says how many more there are. **Next for you** stays there too, and shows the first step left. If it had a suggestion of its own, a day would seem to ask for two lessons. It never shows the routine's flashcards, which **Study** beside it already has, and the routine's card doesn't count them again for the same reason. Once the routine's lesson is done, on any device, **Next for you** has a text or some practice instead of another lesson, and that practice isn't one the routine had already. Someone who wants one more finds it under **Something else**. When a new week of the routine has started, **Next for you** offers that week, because its button is the one people press first, and it would start a step of the week before.

The practice tiles are the learner's to arrange, since they know best which exercises they come back to. On a tablet they grow into the room the day's cards and the next step leave, so the page fills the screen. On one held upright they stand two to a row as soon as that room has the height for it, because four across would be tall and mostly empty. On a computer they grow too, but to a quarter of the window's height at most, because taller ones would be mostly empty. Tiles there are wide and low, so the icon stands to the right of the text, which can then be larger. If a name doesn’t fit beside it, all the names get a little smaller, and only when that isn’t enough does every icon go above its text, as on a phone. Where a large window has room for at least two rows under them, the tiles stay low and expressions at the learner's level take that room, unless words that keep slipping are listed there. Tiles left over at the end share the last row, and a wide window has a column less where one would stand alone, so no gap is left beside them. The topics and the tenses in Conjugation don't leave a tile beside an empty half either.

A tall phone can have room left under the tiles, for instance with only two of them. One more row stands there then, with the lesson that fits, or a text or some practice if the page or the routine already has a lesson. It comes last because it matters least, and nothing else on the page moves for it. It only shows where the page holds it whole without scrolling. That is decided when the learner comes to the page, so the row doesn't appear while they are reading. A learner who would rather have something else there can add a tile, which takes its place.

A tile held for a moment, or **Edit**, lets the tiles be dragged, taken off, or added, also with a keyboard and a screen reader. That ends with **Done**, a tap beside the tiles or on the tab, and when another page opens, so Today is always ready to use when the learner comes back. Turning the phone or a look at another app doesn't end it. Every change is saved as it is made, so nothing is lost. Until a learner changes them, they follow their level. Every exercise under **Practice** in Learn can be a tile. **Small words**, **Which tense?**, **Listen to a text**, and **What would you say?** only become one when the learner adds them.

A new learner sees less. For the first six study days, or until they have done ten things, the tiles are easy ones: a very short text, **Le or la?**, Topics, and Conjugation. A small phone shows only the first two. If **Next for you** is a text already, a phone offers Expressions instead of a second one. A wide window has the start of the text in place of its tile, with Expressions as the fourth tile. In two columns the tiles stand beside the text and end level with it, and without the text they are one row of four.

From the second day the learner's words so far come below. On the first day there are none, and a maximised window has expressions at the learner's level in their place, so the page doesn't end halfway down with nothing under it. They wait until the short text shows whole, since that is what the learner is meant to read. These tiles can be edited like any others from the first day, and a learner who changes them keeps them.

Once the day's cards are done, the panel turns grey and lists words that keep slipping, with a button to practise them. **Learn 5 more** stays beside it, for anyone who has time left. Eight new cards answered once are eight reviews, short of a goal of fifteen. So while cards in their first steps are all that is left and the goal isn't met, **Study them now** comes before new words.

The page fits on a phone of regular size without scrolling. On a small phone or with large text it scrolls, and a fade at the bottom shows that there is more.

To leave room for that and for the routine, a phone puts the words **Next for you** in the panel's first line, unless that makes the line too long, and leaves out the line about the text or lesson. The panel's two buttons share a line and fill it, the first with the room the second leaves, as in the study panel above. Where they are too long for that, **Back to the lesson** becomes **Continue**, and if even that doesn't help, they stand one under the other, each as wide as the panel.

What a phone still has left goes first to where the page is tightest: between the panels, under the title, and around the routine's button. After that the other gaps and the tiles grow, each up to a limit. Where the page only just fits, its panels stand close together. The page measures this itself, since the bars at the top and bottom of the screen differ from phone to phone. If its content changes, the gaps move to their new size on a spring.

### Topic focus

Focused topics feed the daily new cards, in one of two ways the learner picks when putting a topic in focus:

- **Mix it in** is the default. Within each level, the topic's words come before others, so focusing on *Health* does not push C1 medical terms ahead of everyday A2 words.
- **This topic first** is for someone who needs that vocabulary now, for a new job or a hospital stay. The day's new cards come from the topic, easiest first, after any words the learner added on purpose. This goes on until all the topic's words at the learner's levels have been started. Then everything else carries on, without the learner having to switch anything back. Several first topics take turns.

At A1, *bonjour*, *oui*, *merci*, and eight more words come in turn with the topic's words, in both ways. A beginner who starts with a hundred names of countries still needs to greet someone in the first days.

A topic can also be practised on its own. Such a session gets up to 10 new cards even if the daily allowance is used up, because the learner asked for it explicitly. Turning off **Topic practice counts as reviews** (in Settings, or on the topic's page) makes topic practice a free run instead. It takes up to 20 of the topic's words in any state and grades them in memory only, with Again bringing a card back a few cards later. The learner can then drill a topic before a trip without changing when anything comes up.

The topics are tiles, two to a row on a phone, because a learner looks for a theme by its picture and name and not by reading a list. Each shows how many of its words are started. What can be done with a topic is on its own page, so the list has one thing to tap.

### Common mistakes

Mistakes English speakers make (*je suis 20 ans*, *actuellement*, *depuis* with the wrong tense) don't fit flashcards well, because the fix is a rule, not a word. So each one gets a short explanation with wrong and right examples, and a few drills. The mistakes themselves have no schedule. When a drill is missed and **Sentences as cards** is on, the right versions of that mistake's examples join the new cards as sentence cards (see the lessons below). The fix is then reviewed in the one FSRS queue.

### A trainer's first page

Conjugation, Small words, Which tense?, Le or la, and the three phrase trainers open on the same page, and Common mistakes has its card over the list of mistakes. One blue card says what will be asked, with **Start** and **Change**, so a learner who knows what they want is one tap from the first question. The card has the last result and its date. In Conjugation, Small words, and Which tense? it says **Recommended for A2**, or another level, for as long as the tenses or groups follow the learner's level, since nobody chose those. That stands over the title, as the first line does on the cards for the next lesson and the next text. In Small words and Which tense? the title is **10 questions from**, and up to four groups follow it, each on a ground of its own, since names such as *À or de* and *Ce qui or ce que* run into each other in one line. More than that are only counted. Whether the answers are typed is left to **Change**. **Change** has an outline. The two buttons that add the trainer to Today and the routine stand under the card and not in it, since they start nothing. They share one line, with "Add to" said once. In Small words that line stands under the blue card, beside the second sentence of the day, because the card would be as tall as the two sentences and half empty. It has no line for a choice of their own, which they know they made. Every option is behind **Change**, where it doesn't have to be read past each time.

Below the card are single choices to start at once: one tense, one kind of question, or endings only. Le or la has only three, so the one on the card isn't there a second time. A tile starts with its name, which is what a learner looks for on a page of sixteen. A tense has an example and its meaning under the name, because *je parlais* says more to a beginner than *imparfait*. Starting one of these leaves the learner's own choice and its last result as they were.

The rest of the page is French worth reading: a verb written out in full, an ending with its exceptions, or an expression at their level. It changes every day. Up to A2 the verb is one from the learner's own cards, or a common one while they have none. From B1 it is an irregular verb near their level, such as *résoudre* or *craindre*. They know *devoir* and *tenir* from the levels before, and they can work out the forms of a regular verb, or of *remettre* from *mettre*. A wide window has room for three expressions, and a maximised one for eight. The endings are the ones many nouns have, because a rule that covers a handful of words is not worth a day. Each comes with exceptions at the learner's level or the one below, six at most. From B1 an ending needs two of those: at B2 everyone knows that *-elle* is feminine, and *le violoncelle* alone doesn't change that, but *-té* still misleads with *le comité* and *le traité*. The nouns that follow the ending are near the level as well from B1, since *la famille* and *la ville* are no news there. The rounds go by the level in the same way, and so do the mix of common mistakes and **What would you say?**, since a question a learner has answered right for years teaches nothing. A noun they missed comes back whatever its level, and every ending, mistake, and situation can still be opened from its list. What the verb's endings change is in colour, and in a compound tense that is the auxiliary and the agreement.

At B1 and B2, a question from the level below or above comes up now and then. What a learner knows doesn't stop at a level's edge, and those two levels take the longest: a round of only B2 has nothing they are sure of and nothing that shows what comes next. A beginner has enough that is new, and from C1 there is little left above. It is one question in ten, and three once the level is done, when more of the same teaches less. A label over the question says so in words, since a hard question without one looks like something the learner should know. It is grey like the other tags, because neither kind is good or bad. After a miss, the answer names the level again. A harder question never comes straight after a miss, and it is chosen and not typed at first, since the point is to meet it. It counts for points and in the score like any other, so the score stays the number of right answers. Whoever ticks the levels, the tenses, or one group has said what they want, and gets only that. Settings has a switch for the rest.

### Small words

*En* or *au*, *y* or *en*, and *qui* or *que* are choices, and a card can't ask for one. The card for *qui* says "who", which doesn't help with *la fille qui parle* and *la fille que je connais*. So they are practised in sentences, in one trainer, where a learner ticks the groups they mix up. One trainer for each pair would have filled the page of practice with a dozen names a beginner doesn't know yet.

A question is a sentence with a gap, and the English settles what the French leaves open. The choices are the words of the group, always in the same order, since what has to be learned is how they differ and not where they stand. Where two of them are right in careful or everyday French, both count. The reason names the word that decides: that *Sénégal* is masculine, or that *parler* takes à. After a wrong word a second line is about that word, because the learner had a reason for it: *y* with *penser* is right, and *en penser* is to have an opinion. The line says what the word would mean there, or when it is right. A rule alone would leave the learner to work out what was wrong with their own answer. The line is left out where the reason says it all, as with *cet* before the h of *hangar*.

The first page shows each group with a few words of French, like the tenses in Conjugation, since *Le or lui* says little to someone who hasn't met them. Four show on a phone, with those ticked at the learner's level first, and the rest are a tap away. A wide window has all sixteen, four to a row under the card, and a button on each opens its rule. A phone has no room for that button beside the words, so there the rules are a list of their own. A rule is a few short lines, each with an example, because a paragraph on nine uses of *ce* would be read by nobody. The words to choose from are flat rectangles and not the round buttons of other questions, because *en* in a round button is a circle.

Four groups are ticked at first, the ones that matter most at the learner's level, and the ticks follow the level until the learner changes them. With every group up to the level, ten questions would hold about one of each, and nobody learns a rule from one question. The trainer doesn't note which groups go badly, since FSRS is the one place that remembers what a learner knows. A lesson opens the trainer on what it has just taught, and a routine on the group it names. Neither changes the ticks, since the learner didn't choose those questions as their own practice.

From B1 the word is typed. Picking *en* from two choices is right half the time, and by then the learner has to find the word without a list. A typed word outside the choices counts as a mistake when it is wrong in the sentence, and the answer says why, as for *qui* in *Tout ce qui brille n'est pas or*. The learner knew what was asked, and another try would only hide the gap in what they know. Some words outside the choices are good French there, such as *le* for *du* in *Je mange du pain*, and for a rarer word such as *chez* the app can't tell. Those aren't counted: the page shows the choices and lets the learner try again. That reply stands under the field and starts with the word that was typed, since above the field it read like a part of the question.

The order of pronouns has tiles instead of a gap, since the words are easy and their places aren't. In *donne-le-moi* each word is a tile of its own, and so is each hyphen, since where it goes is part of the rule. *Ne me le donne pas* has none, so its tiles offer one that stays behind. The first word has a small letter, or the sentence would start itself.

The wrong tile often makes good French with another meaning: *Allez-y* for *Allez-vous-en*. The rule on the order says nothing about that, so a learner who used the tile also reads what it would mean. **Check** works with any number of tiles, here and in lessons. A sentence can look whole with a tile missing (*Allez-y avant la nuit*), and a button that stays grey gives no reason.

A tile can be dragged as well as tapped, since one word in the wrong place used to mean taking out all those after it. Tapping is still the quickest way to build a sentence. A finger drags a tile sideways at once. Up and down belong to the page where it scrolls, so there the tile is held for a moment first. A swipe never leaves a round, so dragging sideways takes nothing away from the page. Once the sentence is long enough, the line under the buttons says that tiles can be dragged, because that is when a learner looks at the order.

### Which tense?

Conjugation asks for *je faisais*, and says that it wants the imparfait. A learner who can do that may still not know whether a story needs *je faisais* or *j'ai fait*, and that is what English doesn't help with. So choosing the tense has a trainer of its own, with a link both ways. One trainer for the forms and the choice would have to ask two things at once, and a miss wouldn't say which of them went wrong.

The questions are stories and not single sentences, because a tense depends on what is around it. *Il pleuvait* and *il a plu* are both good French, and only the rest tells whether the rain is a description or an event. A story is asked to its end, so a round has about 10 questions and not exactly 10. The English stays away until the last gap, since *it was raining* would give the answer.

Often a second tense is right as well, and says something else: *je vais t'appeler* is a plan already made, and *je t'appellerai* sounds more like a promise. Calling it wrong would teach a rule that French doesn't have. So both count, and the answer says what each one means. The one the story keeps is the usual one, and the page says so. Some questions turn this round, with sentences that are all right and one meaning to find, since telling two right tenses apart is the harder skill.

The words that point to a tense, such as *depuis* or *tout à coup*, are underlined after the answer. Marked before it, they would be the only thing a learner looks at, and *depuis* also goes with the imparfait. The line about them says what they usually go with, because none of them decides alone.

A reason follows every answer, right or wrong, since half of the right ones among two or three choices are luck. After a miss, a second line says what the tense chosen would mean. The verbs still to come stand in brackets and have no underline, which is what marks a hint.

The groups that matter most at the learner's level are ticked at first. The conditionnel passé and the subjonctif passé never are, since both ask for a compound form on top of the choice, and many courses leave them until late. They are listed with the others, for those who want them and for teachers.

Up to A2 the form is chosen from a list, because a beginner is still learning the forms. At B1 and B2 it is typed once a group goes well, and from C1 always. *Avant de partir* or *avant que tu partes* stays a choice, since what is asked there is the turn of phrase. A right tense with a wrong ending is still a miss, but the page says that the tense was right and leads to its forms.

The trainer keeps the last 20 answers of each group. They decide what comes up more often and when typing starts. They aren't shown, and say nothing about what the learner knows: FSRS is the one place for that.

**Compare the tenses** is a page of Grammar and not part of the trainer, since it is read and not answered. One story has every tense, because ten sentences about ten things show the forms and not how the tenses differ. The timeline holds only the tenses that have a place on it. What lasts has a bar of its own beside the line, since the bus passed while it was raining, and two things drawn on the same spot can't be told apart. *Quand j'aurai fini* reads like the past in English, *when I've finished*, so the line says where the future begins and which of the two comes first. *Si* and the subjonctif are about whether something is real or wished for, not when, so they stand under it.

### Conjugation practice

Conjugation is drilled on its own screen, with no schedule, for the same reason as Common mistakes. An ending is a pattern to repeat until it is automatic, and a card per form would flood the review queue.

Someone new to a tense chooses the form from three before they have to type it. Recognising *je mange* among *je manges* and *je mangeais* teaches what to look at, and typing an ending never seen teaches little. The wrong forms are real ones of the same verb, for another person or in a tense that is easily mixed up with it (one they practise, if there is one), because an invented form could stay in the memory. They stand without a subject, since « nous mangez » isn't French either. After ten right answers in a tense the learner types, except for verbs they haven't started, and after twenty they type them all. The English side is always typed, as it is the easier one. A button under the choices goes over to typing at any time, for the rest of the round, and **Change** has the choice for good. It is on for new learners up to A2. From B1 they type, unless they chose otherwise. Those who had the app before go on typing.

The drill keeps no memory of which forms a learner knows, so it adds no second notion of knowing a word. It counts the right answers in each tense only to know when to stop offering forms. What it does remember is a missed form, which comes back once a few questions later, or before the end of a round. A round has 10 questions for someone new, since an end in sight is easier to start on. Those who practised when it had no end keep that, and anyone can choose. A form the learner wants to keep goes to FSRS through **Make a card**, and the verb itself through **Add to my cards**, so anything worth remembering ends up in the one queue.

Endings must be typed exactly, since they are what is being trained. But every subject and agreement French allows is accepted, so a learner who writes *elle est allée* for *il est allé* is not marked wrong. Translate has only one verb form or one English sentence to go by, so any meaning on the verb's card counts, and into French, so does any other verb whose card has that meaning.

### Phrase trainers

Expressions, constructions, and linking words each have a trainer, built like Conjugation: the first page, rounds at the learner's levels, then the results. Like Conjugation, they remember how the last round went and nothing about each phrase, so FSRS stays the one notion of knowing a phrase. A missed phrase comes back at the end of the round, and the results offer to study it, which puts its card in the queue.

The questions go beyond what a card asks. A gap in a real example, typed if the learner wants, trains the form a construction needs in a sentence (*j'ai beau*, *elle a beau*). For linking words, the question that matters most is what job the word does. Wrong choices are never phrases that could also be right, so a learner is never marked wrong for knowing a synonym. Where possible they are the same kind of phrase as the answer, so grammar alone doesn't give it away. A typed gap takes the card's synonyms where they fit the sentence. Some meanings quote the phrase to say how it is used, such as "(acheter, vendre en gros) in bulk", and a question leaves the phrase out of them until it is answered. The defaults follow the learner's level. From B1, gaps are typed, since the aim there is to produce the phrase. From B2, the question on what a linking word does is left unticked, since gaps ask the same thing in context.

Idioms are filed with expressions. The decks couldn't keep a clear line between the two: *avoir le trac* reads as an expression, *tant bien que mal* as an idiom, and *poser un lapin* as both. A learner also studies both the same way. So there is one type, Expressions, which the settings and Browse say include idioms.

Every expression has at least one family, and Browse and the trainer can list one family alone. A family is something the expression mentions (animals, the body, food), something it is about (feelings, time, work and money), or another group, such as proverbs. An expression can be in several: *avoir le cafard* is under animals and under feelings, since a learner may remember either. Those with no image and no clear subject are under other everyday expressions, so that no filter leaves any out without saying so.

Constructions have families of their own, by what they do: say what someone must do, compare, set a condition. *Avoir beau* mentions nothing and is about nothing in particular, so the families of the expressions would tell a learner little.

A family picked in the trainer lasts for the visit. Kept with the trainer's other choices, it would hide the rest of the expressions the next time someone practises. A family often has few expressions at one level, so a round takes in the nearest levels until there are enough, and says which. Its wrong choices come from the same family, as a single animal among four choices would give the answer away.

A tag such as "feelings" or "time phrases" is also an everyday word. Those families are left out of Browse's search text, where a search for "time" would bring dozens of cards. The names of the others, such as "animal idioms", are searched, and find their cards after every card that has the words typed in its own text.

In Browse the expressions have a place of their own. There are about twenty words for each of them, so in one list, or in one group of search results, they were never seen: the word *pomme* filled the page before *tomber dans les pommes*. The word list shows all, words, or expressions, with how many there are of each, and the search has a group for each. Set phrases, constructions, and linking words are the kinds of expression. Any card that isn't a single word belongs there, so nothing falls between the two.

### Lessons

Learn has three sections: **Practice**, which holds the trainers and a way to listen to texts, then **Lessons** and **Reading**. Practice comes first because it is there to come back to on any day, and it shows at a glance how much there is. The next lesson doesn't need that place, since Today suggests it, unless a text was left half read. Learn opens again on the section it was left on, also after the app was closed, so someone who only follows the lessons finds them there. Each section starts with one card for what to do next, with the page's only filled button. In Practice it is what the routine still asks for today, since Today suggests that too, and someone in a class expects the week's work there. With no such step it is practice on the last lesson. In Lessons it is the lesson picked for the learner. Finished lessons fold away, so a level gets shorter as the learner goes through it.

Each lesson has a level and is built around something the learner wants to be able to say, such as ordering at a café, telling a story in the past, or pushing back politely in a meeting, rather than around a grammar heading. Grammar appears inside the lesson that needs it, with examples first. Points that no situation covers well get a lesson of their own, still built from examples rather than tables: articles, object and relative pronouns, the passive, and the futur antérieur, for example. They stand among the others, just before the lessons whose sentences need them. Each lesson has key phrases, a few sections of examples, a short conversation, and exercises of four kinds, so the learner reads, recognises, builds, and finally produces the sentence. Every answer comes with an explanation, as in Common mistakes.

Once a lesson is passed, its key sentences can join the new cards (on by default), like the right examples of a missed Common mistake. They are cards of their own type in the one FSRS queue, kept out of Browse, the word counts, and the new-card filters. Grammar gets reviewed the way words are, without a second review system. Sentences take at most a third of a day's new cards, so passing three lessons in an evening doesn't push words out for a week. The other two thirds are shared as on any day, between words not met yet and words coming back in their other direction. Sentences take more only when there are no words left. A long list of words the learner asked for doesn't hold them back, since a sentence helps most soon after its lesson. Turning the setting off stops new ones and keeps the ones already started.

A typed sentence is checked word by word, against the lesson's other accepted translations too. When it is wrong, the words that differ are underlined. A lesson counts as done from two stars, so a round of mostly wrong answers doesn't tick it off. A missed exercise comes back once at the end of the round, in a new order. A learner who has no idea can ask for the answer to a typed question instead of typing something wrong on purpose. That counts as a miss like any other.

Multiple-choice answers in lessons, reading questions, and Common mistakes are shuffled each time they are shown. The hand-written exercises list the answer first, and a learner who notices that stops reading the choices.

The order of the course follows what each lesson's sentences need. A tense or a pronoun is taught before a lesson asks for it, and a level takes turns between situations, grammar, and expressions, so three grammar lessons never stand in a row, except the ones on the passé composé and the reflexive verbs that open A2. The levels follow what French courses usually expect: the passé composé, the imparfait, and the future at A2; the subjunctive, the passive, « dont », and reported speech at B1; the past conditional and the past subjunctive at B2. The passé simple is taught at B2 for reading, before the older texts of C1.

Lessons are suggested, not locked. The suggestion uses the level from setup, the order of the course, and how many of the lesson's words the learner already knows from their cards. The lessons and the flashcards feed each other: a lesson can move its words to the front of the new cards, and words learned in reviews bring the matching lessons forward. They pass about a third of the level at most. With more, a level's grammar would crowd together at the front, since its example words are easy ones, and the turns between grammar and situations would be lost. At A1 the words already started don't count, and the lessons come in the order of the library. The commonest words of the cards are mostly verbs, which would put giving orders before ordering a coffee.

A lesson is suggested once the lessons it builds on are done. Those below the learner's level don't hold it back: someone who starts at A2 has said that they know A1, and the passé composé is the first thing they need. At the end of a level the suggestions carry on into the next one. Someone who has done a quarter or more of the level below gets the rest of it first. Someone who started above it doesn't, because they'd go from the last lesson of A2 back to saying hello.

A passed lesson ends with practice on the same point, where a trainer has it, and the lesson to do next, so what was just explained gets used before the next idea. After a weak result the main button is a round of what was missed, while the reasons are still fresh. It doesn't count for the lesson, since the answers have just been on the page. The lesson again, with new sentences, is next to it, and only that can pass it. It isn't the main button because it picks four of the lesson's own questions by chance, about half of them, so much of what was missed wouldn't come up. The end page also leads to the situations, mistakes, and texts that go with the lesson, and a lesson's own page shows them once it is done. Every lesson stays open, for the same reason levels are not a filter. Someone who opens lessons far from the ones suggested, to follow a course for instance, is led on in the library's order instead of back to their own level.

Stars, points, and the streak badge are on by default. The badge stands beside the verdict, since over the question it would push the answers down. They show how a lesson went, and one switch on the Lessons tab or in Settings turns them off. Scores are kept in the database with the rest of the progress, and are in backups like everything else.

### Reading

An A2 learner can't read a fable in seventeenth-century verse, so Reading has three kinds of text:

- from A1 to B2, stories retold in simple French in our own words (the stories themselves are in the public domain)
- texts written for the app: everyday ones from A1 to B1, such as a note on the fridge or a text message from Montréal, and from B2, the French of today that classics don't have, such as office emails, a radio interview, or a restaurant review
- from B2, the originals, with a glossary for the old words, and at B1 a few songs and very short pieces

Authentic texts are preferred, even though that puts most of them at the higher levels. They range from fables, songs, and poems to plays, stories, and novels. There is also philosophy, politics, and law from France, Québec, and Canada, from Montaigne's friend La Boétie to Papineau. The originals are in the public domain, with two exceptions: the French Constitution, reused under the Licence Ouverte, and the Canadian Charter, which Canada lets anyone reproduce. So they can all ship with the app, and each one says where it comes from. Québec's own laws are left out because reproducing them needs a licence.

Each text has a short note on why it matters and what was argued about it. Where an author's record includes antisemitism or something similar, the note ends with one plain sentence after `Author controversy:`. The sentence is the same on each of their texts and gives no verdict, so the learner meets these texts as they are known in France and Québec. Texts with explicit content are left out.

Long texts, such as a whole short story by Maupassant, are read a page at a time, with questions after each page and the place kept, because a learner reads in short sittings. The library starts with one text to go on with: the one the learner left half read last, or the next at their level. The search, the level, and the filters share one row above it, so the first text shows without scrolling, and the right one of more than a hundred is still easy to find. A tick marks a read text and a ring one left halfway. An unread text carries no mark, since a grey tick looks like something is missing. Within a level, the suggested order starts with the texts written or retold for learners, then the originals, each shortest first, and the long reads last. Today offers one text at the learner's level each day.

Originals are copied word for word from a named printed edition (as transcribed on Wikisource). A tapped word goes into the same FSRS queue as everything else. A short text ends with two or three comprehension questions, each with the line that answers it, so reading is checked as well as done. The questions keep no score.

A learner can also bring a text: a song, a message from a friend, or the page a class is reading. It stands in the library under a heading of its own and works like the others, with the same tap on a word, the same voice, and the same queue of cards. What the app says about its own texts it can't say about these, so each one is marked as not checked, and none is suggested, counted in a level, or quoted on a word's page. It is private like a note: it stays on the device until the learner sends it, and there is no button to report it.

Texts travel as lines anyone can read and write, not as a code, because people write them by hand or with other programs. That means mistakes. So nothing is refused as a whole: the page names each line that can't be used, says why in plain words, and shows what the rest will look like. The errors can be copied to send back to whoever wrote it.

Any text can be listened to. The voice reads one paragraph at a time and the page follows it, so a learner can read along, look away, or go back to a sentence they missed. The controls stay under the text and leave the words alone. While the voice reads, a tap picks the paragraph to go on from. Pausing brings back the meanings, because hearing a paragraph and then looking up a word in it is what a learner does most. The speed is set apart from that of words, because a voice that is right for a word is often too fast for a page. A new learner at A1 or A2 starts slower, and the speed rises with their level until they pick one, which then stays. It follows the learner's level and not the text's, so the voice doesn't change from one text to the next. Hearing a text to its end counts as reading it.

The end of a study session can suggest a text, because words just reviewed are easiest to recognise in a story the same day. The text has to be unread, at the learner's level, and hold at least two of the session's words. Words that more than half the texts of that level have don't count. The two texts with the most of them take turns by the day, so one that is left unread doesn't come back each evening. When nothing fits, nothing is suggested, and the line never takes the place of the main button.

### Tapping a word, and the underline

Every word in a lesson, a story, or a situation that is in the decks can be tapped, and so can the words of an example, of the French quoted in a note, and of a synonym that has no page of its own, on a word's page and on an answered study card. In a trainer, a drill, or a lesson's questions, the finished sentence can be tapped once the question is answered. Before that, a tap would give the answer away. A look at a word counts as nothing: the question and its answer are still there afterwards.

The sheet starts with what the word means in this sentence, then shows the rest of what a card shows (level, region, register, gender, part of speech, and an example) and one action, **Add to my cards**. That is the same "learn it" as when sorting easier words. A word added this way is always studied, even when the learner's settings would otherwise leave it out, for instance a topic they haven't focused on, the other region, or a level or card type they turned off. They asked for that word, and the sheet tells them it comes first among their new cards.

The dashed underline is on by default, and one switch turns it off in Settings or in the feature info sheets. It marks only the words at or above the learner's level that they haven't learned yet. Underlining every unknown A1 word for a beginner, or every known word for anyone, would be noise. The line is dashed, under the baseline, and in the accent colour, so it doesn't look like a link or a spelling mistake.

The app recognises a word in its other forms too, irregular verbs included. Where one spelling could be two words, the app goes by the words around it. For a participle that is also an adjective, such as « déplacé » (moved, or uncalled for), the sheet offers the other reading as well. An everyday word spelled like a rarer noun (« il est », « son livre ») is only taken as the noun after a determiner. A word used only in France or only in Québec never takes the spelling of a general word, because a wrong meaning is worse than none.

### Conjugations on a verb's page

The conjugations stand right under the buttons, above the synonyms. The page of a common verb goes on for several screens of examples, expressions, and texts, and a learner who opens it to check a form shouldn't have to scroll past them all. Folded, they take one row, so the synonyms stay on the first screen. That row names the auxiliary and the past participle, so the page has no separate line for an unusual passé composé, as a study card does.

### Expressions on a word's page

A word is often learned for what it is said with: « besoin » matters mostly in « avoir besoin de ». So its page shows the constructions first, then the expressions, below its own examples. A very common verb is in so many that they say little about it, so « faire » shows only those with no other word to look up. An expression mostly used in the other region shows with its label, unless the learner has turned the other region's words off.

### Info buttons

Features that have settings or need a sentence of explanation get a small (i) next to their title. It explains what the feature is for in a short paragraph and has the feature's switches.

### Picking easier words from a list

Sorting easier words one by one works well for a few dozen, but a B2 learner can have hundreds below their level. **Pick from a list** shows them all at once, with search and level filters, so the learner can tick the ones they know (or want) and act on them together. Each level starts with its most useful words, as new cards do. By frequency, the cards that have none came first, in alphabetical order, and most adjectives at the top of B1 were nationalities. Today has one row for them, **Easier words**, which opens the one-by-one sorting. The list is a button at the top of that screen, and both share one Undo. A screen reader hears a word's meaning and level with its box, so nobody has to open a word to know which one they tick.

### Making a card

A learner who meets a word wants it in their cards before they forget it. So the form asks for the French and the English, and keeps the rest under **More details**. The gender stays in sight for a noun, because without it the app can't ask le or la. Someone who types « une valise » has already given it, and finds it picked. A wide window has room for the whole form, so the rest stands in a second column, already open.

What is written on the form is kept from the first letter. A question before it is discarded would only reach someone who presses Close, and most cards are lost another way: a phone closes the app while its owner looks a word up elsewhere, or a computer restarts. With a draft nothing is lost by leaving, so the form closes at once, with a message to throw the draft away. Only the page for a list, which the form of a new card leads to, opens without that message: **Discard** over it would read as being about the list. Texts, lists, and pasted routines work the same way. If the app was closed over a page, Today says so, because the learner may not remember where they were. Someone who closed the page themselves knows, so Today leaves them alone. The draft is never saved as a card by itself. A card half filled in would turn up in the reviews.

### Appearance

The look aims to be quiet and easy to read, closer to a notebook than a dashboard. Two typefaces come with the app, so it looks the same on every phone and on the desktop: Literata for French and headings, and Inter for everything read quickly. There are five text styles (a large heading, a title, a strong line, body text, and small text) and one accent colour. Spacing and corners come from a short shared list in `ui/theme/Tokens.kt`.

Related things sit together in panels on a slightly darker ground, with no outlines or shadows. **Higher contrast** gives every panel and every pale filled button an outline. Lists are rows with a chevron and a thin line between them. The choice between reviews and new cards is made on the study screen, in its ⋮ menu on a phone and as a switch on wider screens. Icons are plain, with no tinted discs, and there are no decorative illustrations or emoji outside the picture of progress to share. Charts use colour only to tell stages apart, and say what they show to screen readers. The colour of a word deepens as it settles.

Space is measured by what is seen. A line of text has room of its own over its capitals, so a panel that starts with text and ends in a button, a bar, or a tag has 12 dp at the top and 16 at the bottom (`TitledMargins`). A headline has more room over its capitals, so a panel or tile that starts with one takes that off (`headlineMargins`), and a text button at the foot counts from its words. A chip is drawn 40 dp high and keeps 48 dp to touch, so chips on several lines are 8 dp apart both ways (`ChipRows`). In cards side by side, the tags are level at the foot.

A long list shows its first rows, with a button for the rest. That button is about as tall as a row, so it comes only when it hides at least three of them. At the end of a round, the page fills with the words that were missed before it offers more. On a phone on its side, the buttons stand beside those words, not under them.

One deep panel on a page says what to do next, and its button is the filled one. The paler blue is for what is chosen or open. Red marks what went wrong. **Again** is pressed many times a day, so in the dark its red is mixed with grey.

Any area that scrolls shows a soft fade at the bottom while there is more below, so nothing is missed on a small phone. On a phone or a tablet a down arrow stands on it, and there is no scroll bar on any page. On a computer the scroll bar does that job: it shows for a moment when a page opens, while the page scrolls, and when the mouse comes near it. With **Higher contrast** it stays.

The cue stays hidden when the content fits or is only a little too tall. The arrow steps aside while a page's Start button is under it, and the fade stays. Today shows the fade alone. It ends in the page's own colour just above the floating tabs, so that it is seen in full, and it shows as soon as anything is hidden under them. `check_repo.py` fails if a scrolling screen or dialog doesn't use the shared `ScrollCueBox` or `LazyScrollCueBox`, unless a `// scroll-cue:` comment says why it needs none.

Everything that affects reading can be adjusted: theme, pure black, higher contrast, app text size, card text size, and font.

Animations show what has changed: a new card arriving, the answer opening, or the goal bar filling after a session, so the progress just made is visible. An answer opens from its first line, because that is the one waited for. A list keeps still while someone types, since rows that slide past each other can't be read. A screen settles in from top to bottom the first time it opens, and charts grow in. A check mark and a small celebration mark a finished session or daily goal. Most animations last under half a second, and the goal bar and charts take a little longer. They follow the animation speed setting. One setting switches them off, and so does the system's own (Android's animation setting, Reduce Motion on an iPhone or iPad, and what Windows, macOS, and GNOME have for it).

Besides the wallpaper's colours, there are nine colour sets: the original blue, three calm ones (Lavender, Pistachio, Café au lait), and five brighter ones (Maple, Riviera, Raspberry, Sunflower, Tricolore). Each is generated from one seed colour by the same rules as Material 3's own schemes. So every set has the same contrast in light, dark, and pure black, and none of them changes the layout. The label for a feminine noun is amber in every set and the masculine one takes the set's own colour, so the two never look alike. Maple, Café au lait, and Sunflower are warm themselves, and have a stronger amber.

### Tabs and motion

The app follows Material 3 Expressive where it helps, and keeps its own type, colours, and quiet panels. Motion comes from Material's expressive springs, which settle like real objects and can be interrupted without a jolt. Small things (a switch, the tab indicator, a chevron, a pressed button, the next question) use the quick spring with its slight settle. Anything that moves a whole page, a panel, or the height of a section uses a spring of the same speed with no overshoot, since a page that overshoots shows a gap at its edge. The app's springs are passed to Material's own components too, so the Animations switch and Animation speed reach switches, sheets, and indicators as well.

On a phone, the five tabs are icons with their names in a pill that floats above the bottom edge, with the page running on under it. The names share one size. **Small tabs** leaves the icons alone in a slimmer pill, each still a 48 dp target. So does a text size at which the longest name no longer fits, since cut names help nobody. A tab without its name shows it on a long press, or on hover with a mouse. The open tab sits on a soft indicator that travels to the next one, its leading edge a little ahead of the other, so it stretches as it goes.

The pill slides away while a page scrolls down and comes back on a scroll up or at the end of the page, so long pages get the whole screen. **Hide tabs while scrolling** turns that off, and it never happens while TalkBack or a keyboard is in use, since both need the tabs in reach. It also slides away as another page opens over the tab, together with that page, and comes back up on the way back.

One shared 20 dp chevron ends a row that opens another page, and it nudges towards that page while the row is pressed. Filled, tonal, and outlined buttons tighten their corners a step while pressed, and answers in the drills blend to their colour instead of switching.

A chosen level, language, or filter has an outline as well as its colour. A level has a tick too where there is room, but not among the filters. They would grow with a tick and change places under the finger, and a tick on the levels alone would look as if the others weren't chosen. On a phone the buttons at the foot of a panel are as wide as the panel together, so they don't stand in one corner of it. On a wide screen they keep their own widths. A menu that picks one choice, such as a list's order, is a rounded panel (`ChoiceMenu`) with the choice in use filled in the same colour as a chosen filter and ticked. Every other menu has the same round corners.

Material's spiky and bubbly shapes, its expressive fonts, its wavy progress bars, and its shape-shifting loading indicator are left out, because they would draw the eye away from the French.

### Wide screens and keyboards

A tablet should not look like a stretched phone. On a wide screen the tabs move to a rail down the side, with their names. From about a laptop's width they become a sidebar that also holds search and the day's progress, as in desktop apps. In a computer's window larger than a laptop's, the pages are drawn larger as well, by half at most: with more columns alone, a maximised window had small text and empty room under it. The rest of the room goes to the layout. A page that fills a maximised window does it with more columns, larger panels, or an overview, and lines of text keep to a readable width. On an ultra-wide screen the page stands in the middle. Screens that ask one thing at a time (setup, studying, the drills, and the trainers) keep to a narrower column, so answers stay the size of a phone's rather than stretching across the screen.

Today puts the study panel and the next step side by side, and the routine beside them where three cards have room. Under them, what was left unfinished and the words that keep slipping stand beside the practice tiles, and both columns end at the same height. One or two slipping words would leave most of a column empty, so they go under the tiles, unless the routine shares the column, which it does only without a card at the top, or the window is too low for them there. Under the three cards the tiles are a little lower, and only the words that fit are listed, so that the page keeps to a window of the usual size. A tablet held upright has them one under the other, with the tiles two to a row where there is room, so the page doesn't stop halfway down. The search, the word list, Grammar, Situations, Topics, and Look up show what is chosen beside the list, so the list stays in view.

#### Windows on a computer

A sheet that slides up from the bottom suits a thumb. On a computer it is far from the pointer, as wide as a phone in the middle of a large screen, and has a handle that nobody drags with a mouse. So an explanation, a filter, or a short task such as adding a step opens in a window over the page, with a title and a ✕. It is as large as what it shows, and the page stays in sight around it.

A click beside a window closes it, as it does a menu. It would be a costly slip with a pasted routine or a report half written, so once something is typed, only ✕, Esc, or a button closes the window. Writing a card or a text stays a page of its own, because it takes longer and needs the room.

The explanation of a tapped word would cover the sentence it explains if it stood in the middle, so it opens beside the text. A click on another word there shows that word in the same window, since a learner who looks up one often looks up the next. A click on the open word closes it, like one anywhere else on the page.

#### The overview beside a page

A page that is read (a text, a lesson, a situation, a common mistake, or a word's own page) gets an overview in a panel beside it once the page is wide enough. The panel holds what would otherwise sit above or below the text, such as a text's title, its place among its pages, its note, and its glossary, or a lesson's aim, outline, and words. The panel stands on the tabs' side, as a book's contents do, and keeps its place while the text scrolls. It is spaced on one rhythm: 24 dp between its sections, 8 dp from a heading to what it heads, and 16 dp before a button or a progress bar.

A button in the top bar, over the panel, sets it aside for the visit. The text then comes to the middle unchanged, and the end of the page keeps what belongs there: the glossary, the practice button, the links, and a word's note and progress.

#### Studying

Studying keeps its card in the middle of the page, where a flashcard is expected, and uses the room beside it. Once the page has room for a panel at the card's side, the session's overview stands in the bottom right corner. It holds the cards left, the choice between all the day's cards, its reviews, and its new cards, and the daily goal with the streak. An arrow at the panel's top folds it down to the goal's bar, level with the answer buttons, and the app remembers the fold.

The top bar has no button for this panel, and runs the whole width of the page, so Close is at its edge. The answer buttons stand on the page under the card, with the same margin above them as below, and a card longer than the page fades out before it reaches them. Opening and folding the panel, and the switch and the title that change places with it, move on the theme's springs.

On a phone the card has one line above it, with how far the session is, Undo, and the ⋮ menu. The choice between all cards, reviews, and new cards is made once a session at most, so it is in the menu with the other things a learner seldom changes. Typing the answers is switched more often, so its button stands where the thumb already is, beside **Show answer**, and beside **Check** while typing. Until the answer opens, the word stands down the page, where the eyes rest, and it moves up to make room. A word never studied before is labelled, since a learner answers a new word differently from one they should know. The label stands in one row with the word's other tags, under the word and in the same order on every page, so the eye finds each of them in its place. A tag that would give the answer away, such as the gender, waits for the answer. The page a session ends on lists the new words and the ones that slipped, because those are what the learner can still do something about. **Practise these** goes through the slipped ones again without saving a review.

A word that slipped is often one that is easily taken for another, and the end of the session is when a learner has the time to read why. So the line that tells the two apart stands under it, with a link to the other word. A word nobody mixes up can still have a common mistake about it, and then the link leads to that. It is one note a word at most, and only for a word that was missed: a note under every word would be a page to work through at the moment someone has finished. It is written like the rest of the list, without red or a warning sign, since missing a word is an ordinary part of the session.

#### Questions and answers

A trainer, a drill, and a lesson's questions follow the same plan, since each shows one question at a time. The question keeps to the middle of the page, and the corner panel holds the round. For a round with an end, that is the question's number and a bar. For one without, it is the running score and the way back to the setup. A narrow page has the same in its top bar, between the cross that leaves the round and a ⋮ menu for the rest. The question is centred, with a small line that says what to do over the French or the English in large letters. The size steps down for a sentence, so a long one still fits above the keyboard.

The answer comes in one place too. A panel at the foot of the page says right or not quite, with a tick or a cross, and gives the right answer first, then the reason, then what the learner typed. A miss stands on a plain grey panel, with red only on the small cross, because getting a word wrong is part of learning it. The colour goes to the right answer. In a sentence with a gap, the question is filled in too, and has the size and the room for both from the start, so nothing moves under the finger. A trainer with one right answer reads it aloud as the panel opens, and not before, since hearing it would give it away. With **Play automatically** on **Never** it stays silent. With **Higher contrast** the right answer has a thick outline and a wrong one a dashed line, so neither depends on colour. The choices nobody picked lose the look of a button. In a wide window the panel comes right under the answers instead, since the foot of a tall window is far from the question the learner has just read.

After a wrong answer in Common mistakes, a link opens the page that explains the mistake, and in Conjugation the lesson on the tense. Back returns to the same question. **Next** is the last thing on it, so it stays under the thumb from question to question. When the text is long it scrolls, and **Next** stays. Up to two smaller buttons, such as **Add to my cards** and **Open full entry**, share the line above it, or stand one above the other when their names don't fit. The rest are in the panel's ⋮ menu. A round ends on what was missed, since a score alone doesn't say what to look at again, and every trainer, drill, and lesson offers to practise just that. The button looks and works the same in all of them. That extra round leaves the trainer's last result and the lesson's score as they were.

After a lesson or a round of Common mistakes, each missed sentence stands on a yellow panel of its own, whole, with the right word in colour, the reason, and what was answered. A missed reply has the line it answers over it. A sentence put right at the end of the round comes after the others and says so. When nothing was missed, the yellow panel holds the sentences that joined the learner's cards. The page scrolls under its buttons, so the next step is always in reach. Where the buttons would take half the page or more, as in landscape or at a large text size, they scroll with the rest instead. A round in a wide window has them in two columns.

#### A phone that folds

A phone that folds can stand on a table half open, or be held like a book. A page laid out over the bend then has a button or a line of text in it, and the half that lies on the table is where the hands are. So the page splits there: what is read stands on the upper or the left half, and what is pressed on the other. Nothing changes sides as an answer opens, and no control lies on the fold.

A word on its own has half of the screen then, and is read from further away than a phone in the hand, so it is drawn larger. A text and a question keep their size, since a larger one would only show fewer lines.

A page is split only where that helps. Today, Settings, and a list are scrolled and tapped all over, so they stay whole. So does every page at a text size that a half has no room for. A page that has two columns anyway, such as Progress, keeps them, and they meet at the fold. Folding or opening the phone keeps what was typed, the answer that was open, and the place in a text.

#### Titles, text size, and keys

On a wide layout a page's title stands over the start of what the page shows, and its buttons over the end, so a title is never far from its page on a large screen. A page that asks one thing at a time has Back and its buttons at the edges of the window instead, away from the question in the middle. The empty page at the column's sides scrolls the page too, and with a mouse the scrollbar stands at the page's far edge, not at the column's. A bar of actions at the foot of such a page, as for the words ticked in Pick easier words, is a rounded panel at the foot of the column.

On a computer the setting is **App size**, and it enlarges the whole page. Letters that grow alone leave small icons in large tiles, and a window has the room that a phone lacks. Where the window gets too small for that, only the text grows on.

The tabs' names follow **App text size**, and the sidebar widens for them rather than cutting them short. A switch lets the tabs keep their size instead, as a browser's own bars do when a page is zoomed. A zoom or a pinch on a page shows the setting's name and value in a small card at the top for a moment. With bigger text, the page takes more of the window. First the text's column grows with its letters, so a line keeps its count of words, and then the panel takes the room that is left. The rail slides away under a screen opened from a tab and comes back with the tab, as the screen itself does.

With a keyboard attached, the common actions have keys: search, the five tabs, showing the answer, the four grades, and undo. Page Up, Page Down, Home, and End scroll a page as they would in a browser. The arrows move a frame from tile to tile, as people who play games or use a television expect, and nothing shows until one is pressed. They scroll a lesson or a text instead, since the next button there can be pages away. The list of shortcuts leaves them out, because they do what anyone tries first. Buttons only show their key then, so a touch screen without a keyboard stays uncluttered.

### Moving between screens, vibration, and sound

Screens move the way they are arranged. A screen you open slides in from the right on a spring and slides back out when you leave. The tabs, setup steps, and tour pages slide a little towards the side they sit on and fade, whichever page is open in the tab, and so does Today when setup is done. So do the steps of one page: a trainer and its choices, a step for the routine and what it is chosen from, and a pasted message and its routine. The same layout makes sideways swipes predictable. On a tab, a swipe moves to the next tab, and the Learn tab's own three tabs come first. On a page you came to from somewhere, a swipe to the right goes back. Once a question is answered, a swipe to the left is the same as Next. A swipe never answers or grades anything and never leaves a round of exercises half done. Swiping can be turned off.

A word leads to its synonyms and opposites, to the expressions it is in, to the words in its examples, and from there to more words, often round in a circle. Back always goes back one page, to the place where that page was left, however many are open and whichever way the learner goes back. A word opened a second time is a new step, as in a browser, so Back never skips a page the learner remembers. From the third word or grammar point in a row, a cross in the top bar leaves them all for the page the row began on. A link to the page already open does nothing. A row keeps 40 pages, because each takes memory. Past that, the next page takes the place of the one in front, and the page the row began on always stays.

A study card leads to other words only once it has been answered. Before that, a word's page would give the answer away, or take the learner off before they had tried. After it, a synonym they don't know is a question that comes up right there. Back returns to the card with its answer still showing, still to be graded.

Every synonym and opposite leads somewhere, because one that does nothing when tapped looks broken. A word worth learning opens its card. A phrase such as « je suis ravi pour toi » gets no card, since the learner would only review words they have already, so its words open instead. A word too rare to study has a card that comes up only when it is asked for.

A noun's synonyms and opposites are written as their own cards are, with the article. « Petit » under « un grand » would read as the adjective, although it opens the noun. A few have another article than their card, because the card's names something else: « une compagnie » as the opposite of « la solitude » would be a business. On an adjective's page they stand alone, even where the only card is a noun's: « cinglé » says the same as « dingue », and « un cinglé » doesn't.

On a wide window the word opened from a list stands beside it, and what it links to opens there too, so the list isn't lost to the first synonym. The same rules hold in that pane, with an arrow of its own. The word picked in the list is where the row begins, so that is where the cross leads, and picking it again does the same. Lessons, texts, and practice open over the list, since they need the room.

A number that counts words opens those words. In Progress, the words known open the list of them, and each level opens what the learner has begun of it, so the list holds as many as the numbers beside it say.

Vibration and sound mark only what the learner did: a right or wrong answer, a grade, a word sorted, a tab changed (vibration only), a finished lesson, and the daily goal. The sounds are three short, soft mallet notes made for the app, rising for a right answer and resolving for a finished lesson or goal. There is no sound for a wrong answer or for moving around the app. Sounds are on by default and can be turned off in Settings. They have their own volume and stay silent when the phone is on silent or vibrate. Confetti is kept for the daily goal, a new best streak, and a lesson finished with stars, and it has its own switch.

A short message at the foot, such as "Now in use" with **Undo**, belongs to the page where it comes up, and is over once the learner goes to another. It used to come up afresh on each page, so three quick steps showed it three times. Some changes close their own page, such as deleting a note, or open another, such as adding a week, and then the message belongs on both. There is one message at a time. The newest is about what the learner just did, and one that waited its turn would come too late to be of use.

**Undo** takes back what its message names and nothing else. Where a later change can be kept apart, it stays. Where it can't, as with a step's days in the routine that the step was just added to, the message goes as soon as that change is made.

### Looking up a word from another app

Selecting a word in any app and choosing OuiLearn (or sharing it) opens the app's own search with the word filled in. Back returns to the reading. If the word isn't in the decks, the same screen offers to make it a card, already filled in. Nothing leaves the phone, because the search runs on the bundled decks.

### Interface language

The interface is in English, France French, or Québec French. The language is picked on the first page of setup, or in Settings. That page starts with Bienvenue in every language and names the choice in both, as the interface language. The three are offered by name, with the one that matches the device selected, and that choice keeps following the device. The theme and the English spelling follow the device too. A line under the button says so, and that these and the colours can be changed in Settings. Changing the language redraws the app in place, without restarting the screen, and the first page of setup keeps every button where it was.

Card meanings and explanations stay in English in every interface language, on purpose. The app is for English speakers, and a gloss in French would teach nothing at the levels where it matters. Topic and situation titles have French versions because they are part of the navigation. Another interface language needs its strings and one line of code ([MAINTAINING.md](../MAINTAINING.md#adding-an-interface-language)).

### Explicit meanings

Some everyday words also have a sexual or vulgar meaning. A learner needs to know that there is one, or they may say something they don't mean. They may also be 13, or using the app in class. So the card of such a word says that it can be vulgar without saying how, and one switch in Settings spells it out everywhere. Many more words have an explicit meaning that nobody would stumble into (*la cerise*). They have no notice, since one on every other card would soon go unread. The switch is off until the learner turns it on, for people who had the app before as well.

The notice on the card leads to that switch, because someone who reads it is likely to wonder what the meaning is. It doesn't during a study session, where a page over the card would take the learner away from the question.

An explicit meaning typed as an answer is right even with the switch off. The learner knows the word, and marking it wrong would be false. It has to be a meaning of the word itself: *caisse* doesn't mean what *lâcher une caisse* does. A near miss of one stays wrong, because many of these words are a letter away from an ordinary one, and a learner who typed the ordinary one would be told they were close.

### Finding something

Learn is for what to do next, and Browse is for finding something. Its first page starts with the learner's own words and notes, since those are what they look for most, and then has the ways to look something up: topics, expressions, grammar, situations, level, and the whole list. All of it shows at once on an ordinary phone, so the learner sees every way before choosing one. The ways are tiles with an icon and a name, like the topics, because a line under each would say little more than its name and push the last ones off the screen. The learner's own words and notes take low tiles above them. The word counts stand two or three to a row. One alone is drawn like **My notes** under it, with the number in brackets, since a number stretched across the page looks like a figure with nothing beside it to compare. On a large window the topics show on the page, and on a tablet held upright, where half of the page would be empty without them. **My notes** takes the place of their tile there, so the rows stay full, and a learner with no words yet has no column with the notes alone.

Browse opens on its first page, at the top, each time the learner comes to it from another tab. Someone who comes back is usually after something else, and would first have to close the word list or whatever else was left open, or scroll back up to the search. The other tabs have no pages of that kind on a phone, where the tabs go away as a page opens. Back from a word or a lesson still returns to the same place in the page it was opened from, since that is the same visit.

The words looked up lately are a list of their own, called **History**, not a kind of card, since looking a word up says nothing about wanting to learn it. A week covers going back to a word from the last lesson or text without turning into a record of everything someone read. The list says something about the person using the device, so it stays there, outside every backup, and clearing it takes one tap. Opening a word from the list doesn't move it to the top: the list would change under someone who is going through it.

One search covers the whole app. A learner who types « imparfait » may want the lesson, the practice, or the word, and shouldn't have to know which part of the app has it. Words come first, because a search is most often for a word. A situation can be described instead of named, since its name says what to say, such as Saying hello, and the learner may only know that they are about to walk into a shop. A setting is found by its folder, last on the page, for someone who types "dark mode" where they look for everything else. The single settings stay in the search of Settings, or they would crowd out the words.

Someone who looks up a word in English types it as they would say it: "bought", "children", or all of "I love you". A dictionary form is something learners know from French class, not from their own language, so the search undoes the English ending itself. It does so with a few rules and a table of irregular verbs, which are quick enough to run at every letter and work offline. A word that means exactly what was typed still comes first ("left" is *gauche* before *quitter*). A whole sentence leads to the sentence in French, since its words one by one rarely add up to what a French speaker says.

Each point of grammar has a page, although the lessons are named after what they teach to say. Someone who has met object pronouns in a class or a book looks for them by that name, in French or in English. The page only gathers what is there already: the lessons, the common mistakes, the practice, and sentences from the texts. Its round of questions is made of the ones written for those lessons and mistakes. It keeps no score, because a lesson's stars stand for a whole lesson, and a second measure of the same questions would only confuse.

### Beside a class

Many learners have a teacher as well, or a course book, so the parts of the app a class would use are easy to reach by name, and every lesson is open. There is nothing in the app just for teachers, though, and a routine never calls itself homework. Most people learn on their own, and a page about classes would only be in their way. What a teacher needs to know is in [TEACHERS.md](TEACHERS.md), which About links to.

### Setup and the tour

Setup asks only what the first word needs, then teaches it:

1. The interface language and the French to learn. **I have a backup** brings back earlier progress and skips the rest. If the settings were lost and the progress wasn't, the page says so, and a restore asks before it replaces anything. The level then leads to the last page, without a first word and without the tour, since this learner has had both.
2. The level, in five plain descriptions. **Not sure? Check with a few words** shows up to three pages of six words, from the easiest up. The learner picks the ones they could use in a sentence. The first two are « bonjour » and « merci », which don't count, so that a beginner doesn't start with six strange words. The suggestion is the first level where they know fewer than two words in three, and the check stops once that is clear.
3. One word: « oui » for a beginner, and a word of their own level for anyone else, chosen by hand to be useful and polite. A tip on the front says to try to recall the meaning first. A tip on the back says what the four answers do. Under the word are only its meaning and one example; the rest of a card's back comes with the next cards. The answer is saved as a real review, so Study then starts a beginner with « bonjour ».
4. How much to study a day, and whether to have a reminder. The device asks about notifications only when the reminder is turned on.

A first word says more about how the app works than a page about it would, and it leaves the learner with something done. **Skip** is on every page until then. It opens Today with what was chosen so far and defaults for the rest: a beginner's level and a steady pace, with no reminder. Nothing is saved before the first answer or **Skip**, so someone who closes the app halfway starts again from the first page. Everything setup asks can be changed in Settings, and what it doesn't ask is there too: topics, what goes on the cards, answer style, sounds, and the look.

A tour of six pages follows the tabs in order: Today (with how to grade), Learn, Browse and marking cards, Progress and the routine, and Settings. On the desktop, a seventh covers the keyboard and mouse. It shows once over Today when setup is done, also after **Skip**, so it never stands before the first word. Someone who restores a backup or comes from an earlier version knows the app and isn't shown it. It opens again from Settings, under **Help and about**. Every page but the last has a **Skip** button. Each page names its tab and shows the tab's icon, so a learner sees which one it is about.

### After an update that moves things

People who used the app before 2.0.0 see a page once, **A few things have moved**, the first time they open Today themselves. It names what changed place, with a button to each. It also says that Progress counts words known, which can be fewer than before, gives both numbers when they differ, and says that nothing was removed. Someone who opened the app from the reminder, the widget, a shortcut, or a shared word gets what they opened it for first, and the page waits. It can be read again in Settings, under **Help and about**.

### Rating the app

A copy from Google Play or the Microsoft Store can be rated there, and a learner who has had a week with the app is told so once. It is a card above the list in Settings and not a question over a page, because nothing should come between a learner and their cards. The card doesn't ask whether they like the app. It says where a rating can be left, and closing it is as good an answer as opening the store. The row under **Help and about** stays for later.

### Starting with the computer

On a computer, reminders only come while OuiLearn is open, so someone who counts on them has to remember to open it. OuiLearn can therefore start at a login. It is off until the learner asks for it, since a program that adds itself there is a nuisance, and it opens without a window, since the learner asked for reminders and not for a page. The computer's own list of such programs is the only record of the choice. A second one in the app's settings would be wrong as soon as the learner changed it in the system's settings.

### The reminder to look for an update

A store updates its own copies. Someone who downloaded the file from GitHub hears of a new version only if they go and look, and the app can't look for them, since it doesn't connect to the internet. So once a month it says how long ago it was last updated and where the latest version is. It doesn't say that there is a newer one, because it can't know.

It waits until the learner has studied a card that day, and it gives way to anything else Today asks. Someone who only reads or does lessons would then never see it, so after a month of waiting it shows without a card. Closing it is enough for a month, and a switch in Settings turns it off for good. Where the system doesn't say clearly how the app was installed, nothing shows. A missing reminder costs little, while one in a copy from a store would send people to a file that they don't need and that may not install over theirs.

### Answer checking

Typed answers are compared after normalising case, punctuation, and whitespace. Before that, characters that look alike are made the same (`plainCharacters`), and searches in Browse go through the same step:

- An accent that comes as a separate mark joins its letter, as in text copied from a PDF on a Mac.
- Every kind of apostrophe and space becomes a plain one.
- Characters that show nothing, such as a zero-width space left by pasting, don't count.
- In an English answer, "&" is "and".

A missing accent is accepted with a warning (unless strict accents are on), except where it makes another word, such as *ou* for *où* or *sur* for *sûr*, or one of a lesson exercise's wrong choices, such as *fut* for *fût*. A hyphen counts in the same way where the choices differ by it (*dit il* for *dit-il*). *Oe* for *œ* is accepted with the same warning even with strict accents, since that is how most keyboards type it. « A bientôt » for « À bientôt » has the warning too: many French people leave the accent off a capital, and the French keyboard of Windows has no key for « À ». In lower case, « a » is another word. Where the warning is about a word that means something else without its accent, as « sale » does for « salé », a line says what. A space after an apostrophe is ignored. The same rules hold in Conjugation, the phrase trainers, lessons, and Common mistakes (`AnswerChecker.accentVerdict`), and **Strict accents** covers them all.

Spellings from the 1990 reform (*boite*, *connaitre*, *évènement*, *je cèderai*, *aigüe*) are right with or without strict accents, either way round. The circumflex still counts where it tells words apart (*dû*, *mûr*, *sûr*, *jeûne*, *il croît*, but *sure* and *mures*, as the reform keeps it in the masculine singular only), and in the passé simple and imperfect subjunctive (*vous vîtes*, *nous vînmes*, *qu'il fût*). The words the reform joins are right with or without their hyphen (*weekend*, *piquenique*, *portemonnaie*), also in the plural (*plates-formes*, *plateformes*), a number may have a hyphen between all its words (*vingt-et-un*, *deux-cents*), and any other hyphen is part of the spelling (*grand-mère*), so an answer that only lacks its hyphens is close. The deck words it spells another way are right either way too (*ognon*, *nénufar*, *assoir*, *exéma*, *révolver*, *interpeler*).

In the conjugation trainer, the verbs in -eler and -eter that double their consonant may take a grave accent instead (*il étiquète*, *elle ruissèlera*). That covers all of them except *appeler*, *jeter*, and their families. A noun such as *une étiquette* has one spelling. The lists are in `ReformSpelling` and hold only words that are in the decks. They leave out the participles *dissout* and *absout*, which are also the third person of the present.

A wrong article is called out as a gender mistake. A variant or synonym the card lists counts as correct with a note. Another card's word with the same English also counts, but the note says it is another word: « temps » and « fois » are both "time", and a learner told that either works would say « deux temps ». The brackets of a meaning say which sense a card has, so « printemps », "spring (season)", is wrong for « ressort », "spring (coil)". Where only one of the two cards says which sense it means, the other word is a near miss. Where neither does, the learner can't tell which word is meant, and both are right.

For pairs learners often mix up, a line says what tells them apart. The answer is then a near miss if the two share an English meaning, as « an » and « année » do, and wrong if they don't, as with « prêter » for « emprunter ». Any other French word from the decks is shown with its meaning, so a wrong answer teaches something too.

A one- or two-letter typo is reported as close, and so are two letters the other way round (*maiosn*), unless it is another word in the decks (*poison* for *poisson*) or the card's opposite (*invisiblement* for *visiblement*). The learner always grades the card, so a lenient checker never hides a mistake.

A question is right whichever way French asks it: « Tu as des enfants ? », « Est-ce que tu as des enfants ? », or « As-tu des enfants ? ». The app teaches all three, and the English doesn't say which one is meant.

- An order French doesn't have is wrong, such as « Tu où es ? », « Est-ce que tu es où ? », « Où la gare est ? », or « Qui viens-tu avec ? », since a learner who puts one together needs to know. So is an order that asks something else: « Paul aime qui ? » is no other way to say « Qui aime Paul ? ».
- The words have to agree in their new order too, as « quelle robe as-tu choisie ? » and « tu as choisi quelle robe ? » do.
- A hyphen or an apostrophe left out (« est ce que », « as tu », « est-ce que il ») is a near miss, and the answer shows the learner's own question put right.
- « S'il te plaît » or « svp » for « s'il vous plaît » is another way to say it, for the same reason.
- In dictation none of this counts: only the words that were heard are right.
- An answer without « ne » stays wrong. People leave it out when they speak, but the cards teach the full form.

In English, a construction is right without the small word it ends in ("to decide" for "to decide to"), and a compound with or without its space. The other number ("dogs" for "dog"), an -ing form, or the verb for a noun is a near miss. An English word that is another card's meaning is wrong even when it is a letter away, since a learner who types "house" for "horse" didn't mistype. Half a proverb is wrong. Several answers typed at once are right when each one is, with a comma, a slash, or an "or" between them, and the same holds in French.

### Regional forms

A card is one word, and shows the same word to everyone. *Week-end* and *fin de semaine* are two words, so they are two cards, each labelled with its region and linked to the other on its page. When an update gives a word to the region the learner doesn't study, a word they have started stays in their reviews as if they had included it, because a word that stopped by itself would be forgotten without their knowing. The learner's own region comes first in new cards, and two words for one thing don't start on the same day, nor one while the other is in its first steps, since a pair met together is hard to keep apart. Once the first is only reviewed, the other can come. *Oignon* and *ognon* are one word with two spellings, and so one card.

One word can also mean different things: *dîner* is the evening meal in France and lunch in Québec. The card is the same for everyone, and its meanings are put in order for the learner (`RegionalMeanings`). A meaning only the other region has comes last. For Québec, its own come before those both share, except the card's first: *chaud* is still "warm" before it is "drunk", and *partir* "to leave" before "to start (a car)". Without that, a question, which shows two meanings, often had neither of Québec's. The deck has France's meanings where they matter already, so for France only Québec's move: *buffet* asks for the sideboard and the food, and not for "(informal) belly". The first meaning is what a list shows and what a card asks for, so a side meaning there would teach the word badly. Someone who hasn't chosen a region keeps the order of the deck. The deck itself is the same for both, so changing the region in Settings changes no progress.

Times follow the interface language when that is French, whatever the clock of the device, since « 7:00 p.m. » in the middle of French is a mistake the app teaches people to avoid. In Québec they are written as the OQLF asks, « 19 h » and « 19 h 30 ».

Before 2.1.0, an update that gave a word to the other region did stop it. Today tells the learner once which of their cards that happened to and offers to keep them. It asks, because the words may have been paused for months, and thirty of them back in the reviews at once is for the learner to decide. It names only words that an update moved, since they knew what they were doing when they paused a card themselves.

### Two cards for one word

A learner makes a card for a word that OuiLearn lacks, and a later update brings that word. Then it is asked twice, on two schedules. The page of either card offers to make them one. The built-in card goes on with the progress, because its gender, examples, and meanings are checked and updates improve it. What the learner wrote on their own is kept in the note.

Many will notice the second card only when it comes up as a new word, and answer it before they join the two. So the joined card doesn't simply go on with the answer given last, which would make a word known for months start again. The card remembered longer goes on, as if it had been given the later answers too. A word forgotten on either card comes back soon.

The app never joins them by itself. The learner may want both, and only they know what their card was for. So the offer is a quiet panel on the two pages, never on Today or during study, and leaving it alone changes nothing. It stands there only when the French is the same and one card's English is right on the other: « poêle » as "stove" gets no offer to join the frying pan.

### Tu and vous in a title

A phrase with a tu form and a vous form is one card with both in its title, « ça te dit ? / ça vous dit ? ». Under **Synonyms**, the other form would look like a different phrase, and an answer with it would be marked as a synonym. In the title both are simply right, the list shows them at a glance, and a tap on either in a text opens the card. Two cards would teach the same thing twice. The titles are longer, and some take two lines on a phone.

### Cards from a list

A class or a textbook hands out its words as a list, and typing thirty cards one by one is work that has nothing to do with French. So a list can be pasted or opened as a file, and each line gives a card.

A word that has a card in OuiLearn gets that card. It has the gender, the examples, and the checked meanings that a line of a list lacks, and two cards for one word would be asked twice. When the list gives a different meaning from the card, the learner sees both and can make a card of their own, since a teacher may want a sense the card doesn't have. The app never corrects a spelling by itself. It offers the nearest card and asks.

Nothing is added before the learner has seen what each line gives, and Undo takes the whole list back, because a list read the wrong way round would otherwise put a hundred bad cards in the queue. The list then waits as a draft with its answers, since most often one line of it is to be put right. The words come before other new words, easier ones too, at the usual number a day. While new words are paused for reviews, the page says that the list waits as well. A list isn't a deck of its own: its words are in the one queue, and the note that keeps the list can practise them apart.

### Personal notes

Any card, bundled or custom, can hold a note of the learner's own, shown on the back of the card. A learner also writes things that belong to no single word: a rule from a class, a question to ask, a sentence they heard. Those are free notes, and both kinds are in one list, since a learner looks for what they wrote and not for where they wrote it.

The app is often used beside a class or a book, so a note opens next to the page it is about and stays open on the next one. The words in it work as they do everywhere else: put the cursor on one to see what it means and add it to the cards. Nothing opens over the text while it is written, and lines in English are left alone.

A note is the one thing in the app that can't be made again by studying. It is saved with every letter, there is no Save button to forget, and whatever empties or deletes one can be undone. Updates of the decks and lessons never touch notes, and restoring a backup adds to them.

Yellow is the colour of what the learner keeps: notes, the sentences they missed, and a verb or a phrase worth remembering. It is never a button or a warning.

### Progress and the picture to share

Progress answers one question first: how many French words do I know? A word being learned already counts for something, so it shows on the bar in a paler colour. The words that keep slipping come next, with a way to practise them, since that is the one part of the page a learner can act on. Charts and the calendar interest some learners a lot and others not at all, so they have a page of their own.

In the routine, a circle is a day and a square is a step. The week stands right above the steps of today, and with one shape for both, the days would look like more things to do.

The app is a supplement to other ways of learning and doesn't assess anyone. So the picture a learner can share says what they did and never how well: new words, lessons, and texts, with no level, score, streak, or comparison. A quiet week shows the words the learner is keeping. The picture is the one decorated thing in the app, since it is meant for other people to look at. Nothing in the app suggests sharing it.

A routine in weeks has a picture of its own, since someone in a class may want to show that and not everything else they do. It says how far they are in the plan by lessons and texts, which are done or not, and leaves out amounts of practice and days, which the app doesn't keep for each routine. "9 of 24 lessons" is a place in a plan and not a mark, and the learner can take the 24 off. One week shows only what was done in it. A number of missing lessons there would read as a debt, to someone who joined late most of all.

It goes by the week in use and not by the date, so it is as true for someone ahead of the class as for someone behind it. The row to it has an icon of a picture and stands in the page, because the share icon at the top already sends the routine itself.

### Sharing a routine

A routine can go from one learner to another, or to a second device, as a message with a code at its end. The message says in words what the routine asks for, so it is of use to someone without the app, and any app that sends text can carry it. The code holds the name, steps, and days alone. A text of the sender's own that the routine names goes along in full under it, since nobody could read it otherwise. Nothing comes back to whoever sent it, and the app says what the message holds before it is sent.

A routine that arrives is shown before it changes anything. Using it leaves the level, the daily goal, new cards a day, the goals, and the streak as they were, and the routine it replaces is kept to go back to. The exception is a routine with the same name as one in use or saved, which is nearly always a newer copy from the same person. A teacher who sends one each week would otherwise fill the list with old ones, so it takes the other's place, and the page offers to keep both.

An older version can't show a step it doesn't know, and an update doesn't bring back what was left out. So the message names the version it needs, where the reader still has it in hand. It also says where to get the app, since a routine is often sent to someone who has never heard of it.

### Adding a step

A new step is set up first and added with **Save**. It used to be in the routine as soon as it was tapped, so a tap out of curiosity left a step behind to take out again, and Today asked for it at once. A step that is there already changes as it is touched, like a setting, since there is nothing to back out of and **Undo** brings back one that was taken out. With several routines in use, the page of a new step says which one it goes into, before it is added and not after.

### Routines in weeks

A course book or a class moves on every week, so a routine can have several weeks. The learner picks each new week, and the app only says when one has started. A plan that changed by itself could take away a lesson they were in the middle of. Today makes the offer with a button, because the steps of a week that is over look like the ones to do. It leaves out **Start** on them then, so the new week is the plainest thing to choose. A week left early keeps a count of what wasn't finished, in the list of weeks and not on Today, where it would read as a debt.

These routines are written in plain lines and not in a code, because people write them outside the app and correct them there. A slip in one line would otherwise lose the whole plan. The app names each line it can't use and keeps the rest. It offers names that come close and never picks one, since a wrong lesson would look right to whoever reads the plan.

A class falls behind, or a week turns out to be too full, so the weeks can be moved, added, and removed in the app. The dates belong to the places and not to the weeks: whoever puts a week in wants the rest of the term a week later. A holiday is the exception, since the calendar sets it and not the class. Dragging is part of **Edit** and not of the list itself, where a slip of the thumb would change the dates of a whole term. The menu does the same for anyone who can't drag or would rather not.

The start of a routine is a line in words, *Starts Monday 11 January*, because a date beside a number of weeks doesn't say whether it is still to come. The same line opens the dates. Only Mondays can be chosen, since a message has no other start, and a list of four or five is quicker to read than a calendar with six days in seven crossed out. A new start moves holidays too. The app can't know which weeks off are fixed by the calendar when a whole term moves to another year, so it says to check them.

Before its first day, the week can be used all the same. Someone who is early may want to practise, and whoever doesn't can keep the routine they have. Today offers it on the first day, because a student who saved it weeks ago has no reason to look for it. The offer stands in the routine card and not in a window, since it can wait. It stays until the course is over, because it names the week the class is in and never how many were missed.

A class keeps one schedule and a learner alone keeps their own, and the app can't tell which it has. So whoever comes late chooses, with the dates of the class first. A teacher can mark the dates as those of a class. That is a warning and not a lock: a student who was ill, or repeats the course, has good reasons to move them, and a lock on their own device would only make them copy the routine under another name.

Removing a week doesn't ask first, because **Undo** brings it back with everything in it. A learner who is in that week keeps its steps. The plan can lose a week, but what someone is doing today doesn't disappear under them.

A week off is a rest the plan asked for, so its days don't end the streak. They don't add to it either, since the streak counts the days that were practised. Whoever goes on to the next week early has chosen to practise, and those days count.

The pages say routine and week, never course or class. Someone who learns alone can plan a month with them.

### Several routines at once

Someone who takes two courses, or a course and a plan of their own, had to choose one or copy steps by hand from one to the other. Up to five can now be in use, which is room for four courses and what someone wants for themselves. A limit stays because the day has to be finished: every routine adds steps to it, and the page says how many before the learner adds one more.

The day stays one list. A tab or a card for each routine would show three lists, each with its own ticks, and the learner would have to add them up. What two of them ask for is done once, with the larger amount: 15 right answers are 15, whoever asked for them. Adding them up would punish someone for having two teachers who agree. The line under a step says whose it is, because a student may want to finish what is due tomorrow first. The first steps on the card come from different routines, and the card has a line for each routine that still asks for something, so none is out of sight because it is second.

There is one streak and one daily goal, as there is one learner. A day counts once everything asked for that day is done. A week off in one class doesn't make a rest day while the other has steps, but it asks for nothing, so the day is easier. The first routine holds the goals and the reminder, and changing which is first changes neither.

The two buttons name what happens to the routine someone has, *beside* or *instead of*, because **Use this routine** alone would leave them guessing. Beside is the plain choice, since nothing is lost by it. The page says how many steps the fullest day would then have, before the choice and as a number, not as a warning. Someone who has only flashcards has nothing to put it beside, so the page asks nothing.

Together they are called **Active routines** on every page. **Your routine** is the name of a routine that was never given one, so **Your routines** over it looked like the same thing twice. With one in use, its own name is the heading. Several that were never named have a number behind it, since two lines with the same words can't be told apart. Nobody is asked for a name before they want one. **My routines** is the page for all of them, the saved ones too.

When a class is over while another goes on, Today offers to put it away. With one routine in use there is nothing to go on with, so its card says only that the last week is over.

### A plan for the first two weeks

Today starts with the flashcards, and it is easy to stop there. So the app has a plan for two weeks that adds one thing on most days, taken from the lessons, texts, and exercises of the learner's level. It is a routine like any other, with the same pages, and it can be changed or left at any time. It starts on the day it is chosen, since a new learner shouldn't have to wait for a Monday.

The app asks about it once, in a dialog over Today:

- Not on the first two study days. There is enough to find out then. By the third, cards have come back, and the learner has come back too, so there is a habit to add something to.
- When the day's cards are done, on Today. Nothing is interrupted, and there is time for the question. Someone who doesn't get through the cards needs no more to do.
- Not after nine days of study or ten lessons and texts. By then the learner has a way of their own.
- Never when they have a routine of their own, or have had the plan open.

No is final. The plan stays on Progress for as long as someone is new, and always in **My routines**, so nothing is lost by saying it. Someone who picked the wrong level at first finds it there again for the right one.

### No server

Feedback and card corrections open a pre-filled GitHub issue in the browser. There is no account, sync service, or analytics. The Android app doesn't request the INTERNET permission.

### Backups

A backup without a password is gzipped JSON. With **Compress backups** off, it is plain JSON, readable in any text editor, which is also what a version before 1.1.0 can restore. With a password, the JSON is gzip-compressed and then encrypted with AES-256-GCM, using a key derived with PBKDF2-HMAC-SHA256 (600,000 iterations, random salt). A restored backup has its numbers checked, so a damaged or hand-edited file can't leave the app with settings it can't use.

Android's own backup and device-to-device transfer also include the database, settings, lesson scores, and missed genders, so switching phones with the system tools keeps progress. The backup file is for everything else: other ROMs, installs without Google backup, keeping a copy, and moving to a computer, an iPhone, or an iPad.

The backup is the one form of progress every platform shares, so its format only grows. New fields come with a default and older versions skip them, and a backup from any version must restore in every later one. [DATA.md](DATA.md) has the format and the rules.

A restore can turn out to be the wrong one: an old file, or someone else's. The question before it therefore says when the backup was made and how many words were started in it and on this device. The file is read for that, so a wrong password or a damaged file is known before the learner has to agree to anything. The app also saves what it replaces by itself, where a request to export a backup first was easy to pass over. It doesn't restore without that copy unless the learner says so, since a full device mustn't keep them from their backup either. A reset gets no copy. It is how someone clears a shared computer, and a copy left behind would undo that. It offers an export instead.

A backup opens with a double-click on a computer and a tap on an iPhone, and that never restores over progress by itself: a click is too little to replace it. Android's Files app can't offer this. It gives an app the address of a file, its type, and often nothing of its name. Backups have no type that Android knows, so OuiLearn would have to ask for every file of an unknown type, and would then be offered for files it can't read.

A damaged database is moved aside, never deleted, and only when the learner has chosen to go on without it. Someone may be able to save something from it, and a file that can't be read today may be readable tomorrow, on a drive that was badly connected for example. So the app doesn't start afresh by itself: a new, empty app would look as if everything were gone. The page says what happened and leads on.

Small damage leaves nearly everything readable, while a backup lacks all that was done since. So the page offers both, and says what can still be read, what is missing, and when the last automatic backup was made. The learner chooses, since only they know how old their own backups are. The two aren't joined by themselves: restoring a backup later replaces the cards and joins the notes, as it always does.

### Updates and progress

Content and progress are separate. Decks are versioned JSON shipped in the app. Progress (card state and review history) lives in the database and refers to cards by stable ids. A deck update upserts entries. It only deletes an entry if the entry was removed from the deck and the learner never studied, flagged, prioritised, or wrote a note on it. Database structure changes ship as Room migrations, never as a destructive rebuild. Schemas are exported to `data/schemas`, and CI fails if they are not committed. Tests check that both deck updates and every migration keep progress.

IDs are permanent. Every ID that has been in the content is recorded. An ID that leaves is either renamed to its replacement, so the app moves the learner's progress there, or retired and never used again. [DATA.md](DATA.md) has the rules and the tests that hold every release to them.

### One program on every platform

The Android app, the desktop app, and the iPhone and iPad app are the same program. What isn't about one platform lives in Kotlin Multiplatform modules that all three build: `core` (scheduling, answer checking, content, the backup format, and IDs), `data` (the database, settings, and backups), and `ui` (the screens). So every platform schedules a card, checks an answer, and reads a backup with the same code. A backup made on one restores on any other, and a fix reaches them all. The Python tools only generate content and never ship. [PORTING.md](PORTING.md) describes the split.

### Reproducible builds

Release builds leave out VCS info and Google's dependency metadata block, use a pinned Gradle wrapper with a checksum, and do not embed timestamps. One keep rule stops R8 from optimising a coroutines helper differently from one build to the next. The two small native libraries that come with Compose and DataStore are packaged without stripping. Gradle only strips them when an Android NDK is installed, which would make the APK depend on the build machine. Signing details come from a local file or environment variables and are never committed. The repository carries the fastlane metadata that F-Droid reads, and the app has no proprietary library.
