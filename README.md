# Light Line

Light Line is a PICO headset app I'm building for the PICO Space Program 2027 (Native Kotlin track). You put a model of a real street on the table, drag a rear extension onto a house, and see straight away whether it would pass the council's rules on blocking a neighbour's light. The rule lines are drawn in the space as light, and they turn red where the extension crosses them.

A dial switches between three councils: Reading, Kirklees and Sefton. The same extension can pass in one and break the rules in another.

Pick any check and the panel shows the council's own words behind it, with the page they came from.

## What's here so far

* `core` is the rules engine. It is plain Kotlin with no Android or XR code, so it can be tested on any computer.
* `app` is the PICO app, built with the PICO Spatial SDK 6.3.4 for PICO OS 6. It opens one 3D window: the checks panel, with the demo street as box houses right under it. Pick single or two storey, then pull the extension's handle in the street or use the depth slider. Turn the dial to a council and the street changes to its rules. Every check reruns straight away. The light lines from next door's kitchen window are drawn as a wedge in the street. The depth guide is a frame the extension passes through. The distance down the garden is a strip in front of the house behind, or in front of the garden fence for Sefton. A broken rule turns red, or amber where the guide leaves room for a good reason. A label over each one gives the live figure.
* Every check on the panel opens the council's own words. The figure being tested is highlighted in the quote, with the paragraph and the PDF page. The result above it stays live, so you can keep pulling the extension while you read.
* The button on the panel takes you to next door's kitchen window at life size. You stand indoors behind the glass with the extension outside on your right, and the part of it past the light line is red, or amber where the council leaves room for a good reason. Move the depth slider there and watch it change. It shows what the rule measures. It doesn't simulate daylight or shadow.

The rules come from the packs in `rulepacks/corrected`. On the demo street, a terrace, they are:

| | Reading | Kirklees | Sefton |
|---|---|---|---|
| Light line, two storey | 45° from the window's middle | 45° from the window's middle | 45° from the window's nearest edge |
| Light line, single storey | 60° from the window's middle | 45° from the window's middle | 45° from the nearest edge, and up to 3 m past it is allowed |
| Depth | 4 m | 3 m | no figure |
| Down the garden | 20 m back to back, two storey | 21 m between facing windows | 7 m from the windows to the fence, two storey |
| Gap at the side | no figure | 1 m single storey, 1.5 m two storey | no figure |

For Reading, in more detail (paragraph 7.1.1, paraphrased, not quoted):

* A two storey rear extension should stay behind a 45° line drawn from the middle of any habitable room window in the neighbouring home. A single storey one gets a 60° line.
* An extension that goes more than 4 m out from the existing home is flagged. The guide says more may be fine if it is justified, so this is a flag, not a fail.
* The back to back distance between homes should not drop under 20 m for two storeys, or 28 m for three.

Only windows of habitable rooms count, such as living rooms and bedrooms, so the bathroom window is skipped. Kirklees only counts a kitchen if people dine in it, so the window next door is a kitchen diner, which all three councils count.

## How the checks work

* The 45° and 60° tests are done on the plan, because the guide asks for them to be shown on plans.
* The guide doesn't say what the angle is measured from. Light Line measures it from the window wall, so a single storey extension gets more room than a two storey one. That is my reading of the intent, not something the guide states.
* The street assumes that the house behind and the extension have habitable rooms facing each other, and that the garden fence is half way between the houses. Rules about things the street doesn't have, such as a facing blank wall, aren't tested.
* Sefton lets a single storey extension go up to 3 m past its line. Its drawings show the line starting 3 m straight out from the window, so that is how it is measured here.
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

Started on 18 December 2026. Done: the rules engine, the checks panel, the street of box houses in a 3D volume, dragging the extension in the street, the light lines drawn as wedges, the 4 m and 20 m checks drawn in the street, and the life size view from the neighbour's window. The rulebook reader has read the three guides, its misreadings are corrected, the council dial uses the corrected rules, and the app shows the council's own words behind each check.

## Licence

MIT
