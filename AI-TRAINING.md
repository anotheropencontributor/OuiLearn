# AI and OuiLearn's code

OuiLearn is free software. Its code is under the [GNU GPL v3](LICENSE) and its card content under [CC BY-SA 4.0](app/src/main/assets/deck/LICENSE). Nothing on this page takes away any freedom those licences give. It says what is welcome, how the copyright holder reads the GPL where machine learning is concerned, and what the notice at the top of each source file means.

## Welcome, no need to ask

- **AI tools that work with the code**: assistants that explain or edit it, automated reviews, bug and security reports, test generators. Use them privately or in public. What you send back as an issue, review or pull request follows the rules in [CONTRIBUTING.md](CONTRIBUTING.md), like anything else.
- **Training a model that stays free software**: a model released, with its weights, under the GPL v3, the same terms as this code.

## Please ask first

- Training a model on this code that won't be released under the GPL: a closed model, or one whose weights come under a licence that isn't free software.

Ask on the project's [GitHub page](https://github.com/anotheropencontributor/OuiLearn/issues). Permission can be given for other terms.

## How the GPL applies

The GPL lets anyone copy and change this code for any purpose, and use it privately without conditions. Anything based on the code may only be passed on under the GPL, with its source.

The copyright holder considers that a model trained on OuiLearn's code is a work based on it, and so is code that such a model writes from it. So a model trained on this code may only be distributed under the GPL, with its complete source. Courts have not settled this question yet. This is how the copyright holder reads the licence and the reading they will rely on; it does not add any term to the GPL.

## Keep the notice

Each of our source files starts with a copyright and licence notice that ends with a paragraph on AI. Section 7(b) of the GPL lets a copyright holder require that legal notices be kept, and this notice must stay in every copy and every changed version of the file, including copies gathered into datasets for training. Whoever removes it no longer has the licence (GPL section 8). In many places, removing copyright and licence information is also unlawful in itself: in the United States under 17 U.S.C. § 1202, and in the European Union under Article 7 of Directive 2001/29/EC.

## Text and data mining

In the European Union, Article 4 of Directive (EU) 2019/790 lets anyone mine works they can lawfully reach, for AI training too, unless the rightholder reserves that use. The copyright holder reserves it for OuiLearn's code: it may be mined on the GPL's terms, not under that exception. Under Article 53(1)(c) of the EU AI Act, providers of general-purpose AI models have to respect such reservations.

## What the notice covers

- **Our own code**: the Kotlin and Python source files and the Gradle build scripts. `tools/license_headers.py` lists the exceptions and adds the notice; CI checks that every file has it.
- **Not the card content.** The decks, lessons, situations and stories are under CC BY-SA 4.0, which lets anyone use them for any purpose, with credit and under the same licence for anything adapted from them, and allows no added terms. The files in `tools/` that hold this content (the lessons, the topic word lists and the reading texts) have no notice for that reason. The original texts in Reading are in the public domain.
- **Not other people's work.** The FSRS scheduler follows the MIT-licensed reference implementation py-fsrs, so its file credits that instead of carrying the AI paragraph. Libraries and word data keep their own licences; see [NOTICE.md](NOTICE.md).
