# OuiLearn course routines: a file for an AI assistant

Teachers give this file to an AI assistant with a course outline, and get back a routine that OuiLearn can read. If you are a teacher, start with [the teacher's guide](TEACHERS.md#routines-from-your-course-outline). You don't need to read this file yourself.

The rest is written for the assistant.

## Your task

Write a routine for OuiLearn, a free app for English speakers learning French, from the teacher's course outline. A routine says what a student practises in each week of the course, and on which days.

1. Read the outline. If you can't tell when the course starts, how many weeks it has, or which weeks are off, ask before you write.
2. For each week, choose lessons, texts, topics, and tenses from the lists at the end of this file. Match them to what the outline teaches that week, not to the student's level alone.
3. Write the routine in one code block, in the form below.
4. After the block, list anything in the outline that you found nothing for. The lists give only the main subject of a lesson, so say that you found nothing, not that OuiLearn has nothing. Don't fill the gap with something else: a week with only flashcards is fine.
5. Tell the teacher that this is a draft for them to change, in OuiLearn or by asking you. Name the choices you were least sure of, so they know where to look first.

Use only names from the lists, copied exactly. The app doesn't guess: it leaves out a line with a name it doesn't know, and tells the teacher why. The letters at the start of a name are not its level. The lesson `b1-future` is at A2, for example, so go by the heading it stands under.

Don't put the names of students, or anything about them, in the routine.

## The form

```
OuiLearn-routine:2:
course | French 102, winter
week 1 | 2027-01-11 | Daily life
every day | flashcards
Mon Wed Fri | conjugation | Present | 10
Tue Thu | topic | daily | 10
from Tue | lesson | a2-routine | Describe your day
from Thu | text | mot-sur-le-frigo | Un mot sur le frigo
week 2 | 2027-01-18 | The past with avoir
every day | flashcards
from Tue | lesson | a2-weekend | Tell what you did
:end
```

- The first line and the last are always these. A routine copied from the app can have one more under them, such as `+ weeks | 12`. The app writes it for itself, so leave it out. If the teacher says that the whole class keeps to the same dates, write `+ dates | class` on the line under `:end`. The app then tells students so before they change the dates. It needs version 2.3.0, and older ones skip it.
- `course` gives the course a name, up to 40 characters. Keep the same name in every version, since the app goes by it when a week changes.
- `week` starts a week: its number, the date it starts, and what it is about, up to 40 characters. The date is the Monday, as year-month-day. Leave the date out of every week if the class doesn't follow a calendar: `week 1 | Daily life`. Each student then begins week 1 on the day they choose it, and goes on to the next week at their own pace. A week runs from Monday to Sunday, whichever day the class meets, so its date can be a day or more before the first lesson. The date of the first week is the start of the routine. The teacher can move it in the app later, and every other week moves with it.
- The lines under a week are its steps, one on each line, 12 at most. A week lasts until the next one starts.
- A week with no steps is a week off. Write its line all the same, with its date if the other weeks have one: `week 7 | 2027-02-22 | Reading week`. The app goes by that date to count its days as rest days, so students who take the week off keep their streak.
- Every line has its parts in this order, with `|` between them: when, what, which one, how much.

### When

- `every day` for a step that comes back daily.
- `Mon Wed Fri` for a step that comes back on those days.
- `every day` asks for the step on a holiday too. When one day of a week is off, such as a Monday, name the other days on every line of that week that has it: `Tue Wed Thu Fri Sat Sun | flashcards`. A day without a step is a rest day, and students keep their streak.
- `from Tue` for a lesson or a text. It is asked for from that day until it is done.

### What

- Flashcards: `every day | flashcards`. The student's own daily goal says how many, so there is no number.
- One tense: `Mon Wed | conjugation | Imparfait | 10`. The number is right answers, 5 to 30.
- Words of a topic: `Tue Thu | topic | food | 10`. The number is words, 5 to 20.
- One lesson: `from Tue | lesson | a2-went | Say where you went`.
- One text: `from Thu | text | cabane-a-sucre | À la cabane à sucre`.
- Any text about culture: `Fri | culture | 1`. Texts, 1 or 2. Each student gets one at their level. To choose which, use `text` with one that says “about culture” in the list.
- A text of the teacher's own: `from Thu | my text | Une fin de semaine à Québec`. Use this only for a text the teacher says they have added to OuiLearn, with exactly the title they give. Don't ask about it if they haven't mentioned one.
- Noun genders: `Tue Thu | le or la | 10`. Right answers, 5 to 30.
- Expressions and idioms: `Tue | expressions | 10`. Right answers, 5 to 20.
- Constructions, such as *avoir beau*: `Tue | constructions | 10`. Right answers, 5 to 20.
- Linking words: `Tue | linking words | 10`. Right answers, 5 to 20.
- Small words, such as *y* and *en* or the order of pronouns: `Mon Wed | small words | y-en | 10`. The name in the middle is a group from the list below. Without it, `Mon Wed | small words | 10`, any group counts. Right answers, 5 to 30.
- Choosing the right tense in a story, such as imparfait or passé composé: `Tue Thu | which tense | imparfait-passe-compose | 10`. The name in the middle is a group from the list below. Without it, `Tue Thu | which tense | 10`, any group counts. For the forms of a tense, use `conjugation`. Right answers, 5 to 30.
- Any lesson: `Mon | lessons | 1`. Lessons, 1 or 2. Each student does the next one for their level.
- Any text: `Sat | texts | 1`. Texts, 1 or 2. Each student gets one at their level.
- New cards: `every day | new words`. Flashcards already include them, so this is only for a course that asks for new cards each day. The student's own setting says how many, so there is no number.
- Common mistakes: `Wed | common mistakes | 1`. Rounds, 1 or 2.
- What to say in a situation, which the app calls **What would you say?**: `Wed | situations | 3`. Situations, 1 to 5.

The amounts above suit most classes. The app takes higher ones too, so go over them only if the teacher asks.

Steps for small words, for which tense, and for culture, texts that say “about culture”, and the topics `countries`, `places`, and `everyday-quebec` need OuiLearn 2.3.0 or later. An earlier version can't read a line it doesn't know, so if you use one, tell the teacher after the block that students should update first.

The title after a lesson or a text is there for people to read. The app goes by the name before it.

A lesson or a text that the student has done in an earlier week isn't asked for a second time. To ask for it again, before an exam for example, add `again` at the end: `from Mon | lesson | a2-went | Say where you went | again`.

## What makes a good week

- Keep it small: flashcards every day if there is time for them, one or two things that come back, and one or two lessons and texts in all, never more. If a week of the outline has more in it, choose what matters most and name the rest after the block. Students have homework as well.
- Go by the time the teacher gives, and count the flashcards in it: about 5 minutes a day at the pace called **Light** in the app, and about 15 at **Steady**. Ten right answers take a few minutes more, and so does a lesson or a text. When the time is for the whole week, or students can't practise every day, put the flashcards on two or three days instead of every day. After the block, tell the teacher which pace you counted on.
- Put a lesson on the day of the class that teaches it, or the day after. Put a text a day or two later.
- When the class is on a Saturday or Sunday, write its lesson in that week and once more in the next, `from Mon` and without `again`. A new week starts on Monday, and what wasn't finished then leaves the student's list. The second line brings it back for those who still have it to do, and nobody else sees it, so it doesn't count towards the two lessons and texts of that week.
- Bring a tense back in the weeks after it is taught, with fewer days.
- Give an exam week fewer steps, and nothing new. Leave a holiday without steps, but keep the line of its week.
- Texts have their number of words beside them. At A1 and A2, stay under 200.
- If the outline follows a book, go by the grammar and themes of each unit. OuiLearn has nothing tied to a book.
- Some texts are from Québec or about France, and are marked. Prefer those of the place the course is about.

## If a routine comes back with errors

The app gives each error with the number of its line, counted from `OuiLearn-routine:2:` as line 1. Correct those lines, keep the others as they are, and write the whole routine again. When a single week has changed, write only the first line, the `course` line, that week, and `:end`.
