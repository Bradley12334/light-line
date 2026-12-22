# Rule packs

What Claude Haiku 5.5 read in three council guides on 22 December 2026, kept exactly as it answered. The reader checked every quote word for word against the PDF: 19 rules kept, 0 dropped. The run cost about 1.3 cents at list prices. `logs` holds the prompt and the raw answers.

The files haven't been corrected, so they can be scored later. Claude then compared each rule with the guide's text and found these problems. The app doesn't use these files. It uses the fixed copies in `corrected`.

* **Kirklees, two storey depth and boundary gap (5.8):** Haiku gave these three rules to three storeys as well. The guide only says two storey.
* **Sefton, 7 m from windows to the boundary (3.8):** Haiku gave 7 m for one, two and three storeys. The guide adds 3 m for each extra storey, so 7 m can't be right for all of them. The paragraph is in the section on two storey extensions and its drawing shows 7 m on a two storey one, so the corrected rule is 7 m for two storeys and 10 m for three.
* **Sefton, 12 m from a window to a blank wall (3.8):** the same 3 m for each extra storey was missed here, so three storeys needs 15 m.
* **Sefton, 45° lines (Annex 1):** Haiku marked these as a fail. The guide allows an exception if no harm can be shown, so by the prompt's own rule they are flags.
* **Sefton, up to 3 m past the line for two storeys (Annex 1):** this only applies when next door already has a single storey extension. The condition says so, but the app has to act on it.
* **Reading, 20 m and 28 m back to back (7.1.1):** Haiku marked these as flags. The guide lists them with the light line as reasons an extension is unlikely to be supported, and only leaves room for a good reason on the 4 m depth, so they are fails. This one is a judgement.

## Corrected packs

`corrected` holds the same 19 rules with those problems fixed. Each file starts with a list of what was changed. They also say, in a form the app can act on, which homes a rule is for (`applies_when`), what each distance is between, and how much is added for each extra storey. Haiku's quotes are kept, but put in the order of the guide, because the app shows them. Some rules have quotes added by the review: to prove the extra 3 m, to say what a list is about, or to show where the guide leaves room for a good reason.

The corrected rules pass the same word for word check. To run it again with the PDFs in a folder as `reading.pdf`, `kirklees.pdf` and `sefton.pdf`:

    ./gradlew :reader:run --args="<PDF folder> --check-corrected"

The quotes are short extracts from guides that are the councils' copyright. Each pack links to its guide.
