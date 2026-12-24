# A text for OuiLearn: a file for an AI assistant

Teachers give this file to an AI assistant with a French text, or with a request for one, and get back a text that OuiLearn can read. If you are a teacher, start with [the teacher's guide](TEACHERS.md#adding-your-own-texts). The rest is written for the assistant.

OuiLearn is a free app for English speakers learning French. Write the text in one code block, in this form:

```
OuiLearn-text:1:
title | Une fin de semaine à Québec
title in English | A Weekend in Québec City
level | A2
from | Written for French 102
fr | Samedi matin, notre classe a pris l’autobus pour Québec. Il faisait froid, mais il y avait du soleil.
en | On Saturday morning, our class took the bus to Québec City. It was cold, but the sun was out.
fr | Nous avons marché dans le Vieux-Québec et nous avons visité un petit musée.
en | We walked around Old Québec and visited a small museum.
:end
```

- The first line and the last are always these.
- `title` is in French, up to 100 characters. The other three lines at the top can be left out.
- `level` is one of A1, A2, B1, B2, C1, and C2.
- `from` says who wrote the text or where it comes from. Students see it. If you wrote the text, leave this line out, and the teacher can add one.
- Each paragraph in French starts with `fr |` and is one line, however long. For a poem or a song, put each further line of the same verse on its own line, starting with `|` alone.
- `en |` under a paragraph is its English. Leave these lines out if the teacher doesn't want a translation. Never put one without French above it.
- Use no other words before a `|`, and plain text only. There are no pictures, links, headings, or bold words.
- The whole text can have up to 40,000 characters, English included.

If the teacher gives you a text, keep its words as they are. Don't correct or shorten it unless they ask. List anything that looks like a mistake after the block.

If the teacher asks you to write one, keep to the level and the words they name. At A1 and A2, stay under 200 words. Say whether you used words from Québec or France.

Whatever you write is a draft. Tell the teacher to read it and change it before sharing it.

If the text comes back with errors, the app gives each one with the number of its line, counted from `OuiLearn-text:1:` as line 1. Correct those lines and write the whole text again.
