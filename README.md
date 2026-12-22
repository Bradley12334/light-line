# Light Line

Light Line is a PICO headset app I'm building for the PICO Space Program 2027 (Native Kotlin track). You put a model of a real street on the table, drag a rear extension onto a house, and see straight away whether it would pass the council's rules on blocking a neighbour's light. The rule lines are drawn in the space as light, and they turn red where the extension crosses them.

It starts with one council: Reading Borough Council's Design Guide to House Extensions (adopted March 2021).

## What's here so far

* `core` is the rules engine. It is plain Kotlin with no Android or XR code, so it can be tested on any computer.
* `app` is the PICO app, built with the PICO Spatial SDK 6.3.4 for PICO OS 6. It opens one 3D window: the checks panel, with the demo street as box houses right under it. Pick single or two storey, then pull the extension's handle in the street or use the depth slider. Every check reruns straight away. The light lines from next door's kitchen window are drawn as a wedge in the street, 45° for two storeys and 60° for one, and it turns red when the extension reaches into it. The 4 m guide is a frame the extension passes through, which turns amber because it is a flag and not a fail. The 20 m back to back minimum is a strip of garden in front of the house behind, which turns red when a two storey extension reaches it. A label over each one gives the live figure.
* The button on the panel takes you to next door's kitchen window at life size. You stand indoors behind the glass with the extension outside on your right, and the part of it past the light line is red. Move the depth slider there and watch it change. It shows what the rule measures. It doesn't simulate daylight or shadow.

The rules engine checks a proposed rear extension against these tests from paragraph 7.1.1 of the guide (paraphrased, not quoted):

* A two storey rear extension should stay behind a 45° line drawn from the middle of any habitable room window in the neighbouring home. A single storey one gets a 60° line.
* An extension that goes more than 4 m out from the existing home is flagged. The guide says more may be fine if it is justified, so this is a flag, not a fail.
* The back to back distance between homes should not drop under 20 m for two storeys, or 28 m for three.

Habitable rooms are kitchens, living rooms, dining rooms and bedrooms. Bathrooms and utility rooms don't count, so their windows are skipped.

## How the checks work

* The 45° and 60° tests are done on the plan, because the guide asks for them to be shown on plans.
* The guide doesn't say what the angle is measured from. Light Line measures it from the window wall, so a single storey extension gets more room than a two storey one. That is my reading of the intent, not something the guide states.
* No open data has the positions of the windows next door, so the user places them. The result is a screening check, not a planning decision.
* For each window it works out how far the extension reaches past the line, measured straight out from the window. For a normal rear extension, that is how much depth would need to come off to pass.

## The rulebook reader

`reader` is a command line tool that turns a council's design guide into a rule pack. It runs on a computer, not in the headset.

1. It takes the words out of the PDF, page by page.
2. Claude Haiku 5.5 lists the guide's figures for rear extensions: light line angles, depths and distances. Each one comes with the quote that proves it.
3. Plain Kotlin code in `core` looks for every quote in the PDF. If one word, number or punctuation mark differs, the rule is dropped. It is also dropped if its figure isn't in the quote. Only layout is ignored, such as line breaks, spacing and the style of quote marks and dashes.

This proves the words and figures come from the guide. It doesn't prove the model understood them, so each rule still needs a person to read it beside its quote.

The first three guides are Reading (March 2021), Kirklees (June 2021) and Sefton (May 2023). The PDFs are the councils' copyright, so they aren't in this repo. Rule packs keep only short quotes, with the page and a link.

On a Mac this downloads the guides, asks for an Anthropic API key, and saves the packs. A run can't spend more than 10 cents.

    curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/read-guides.sh | bash

## Build and test

You need Java 17 or newer. Android Studio comes with one.

    ./gradlew :core:test           # the rules tests
    ./gradlew :reader:test         # the rulebook reader's tests, which never call the API
    ./gradlew :app:assembleDebug   # the PICO app

To run the app, open the project in Android Studio with the PICO Spatial plugin and start a PICO emulator.

On a Mac there are two scripts in `tools/mac`. `check.sh` reports whether the Mac can run the PICO emulator (chip, memory, free disk). `gate.sh` installs the PICO CLI, starts a PICO emulator on the 6.3 line, builds the app and opens it in the emulator. Install Android Studio and open it once first.

    curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/check.sh | bash
    curl -fsSL https://raw.githubusercontent.com/Bradley12334/light-line/main/tools/mac/gate.sh | bash

To set the emulator's graphics quality at the same time, add a branch and `low`, `medium` or `high` after `bash`, for example `bash -s main low`. Low is the lightest to run.

The build setup follows PICO's official Spatial SDK samples (Apache License 2.0).

## Status

Started on 18 December 2026. Done: the rules engine, the checks panel, the street of box houses in a 3D volume, dragging the extension in the street, the light lines drawn as wedges, the 4 m and 20 m checks drawn in the street, and the life size view from the neighbour's window. The rulebook reader is built. Next: read the three guides with it, then use the rule packs in the app.

## Licence

MIT
