# Light Line

Light Line is a PICO headset app I'm building for the PICO Space Program 2027 (Native Kotlin track). You put a model of a real street on the table, drag a rear extension onto a house, and see straight away whether it would pass the council's rules on blocking a neighbour's light. The rule lines are drawn in the space as light, and they turn red where the extension crosses them.

It starts with one council: Reading Borough Council's Design Guide to House Extensions (adopted March 2021).

## What's here so far

`core` is the rules engine. It is plain Kotlin with no Android or XR code, so it can be tested on any computer. The headset app will be built on top of it.

It checks a proposed rear extension against these tests from paragraph 7.1.1 of the guide (paraphrased, not quoted):

* A two storey rear extension should stay behind a 45° line drawn from the middle of any habitable room window in the neighbouring home. A single storey one gets a 60° line.
* An extension that goes more than 4 m out from the existing home is flagged. The guide says more may be fine if it is justified, so this is a flag, not a fail.
* The back to back distance between homes should not drop under 20 m for two storeys, or 28 m for three.

Habitable rooms are kitchens, living rooms, dining rooms and bedrooms. Bathrooms and utility rooms don't count, so their windows are skipped.

## How the checks work

* The 45° and 60° tests are done on the plan, because the guide asks for them to be shown on plans.
* The guide doesn't say what the angle is measured from. Light Line measures it from the window wall, so a single storey extension gets more room than a two storey one. That is my reading of the intent, not something the guide states.
* No open data has the positions of the windows next door, so the user places them. The result is a screening check, not a planning decision.
* For each window it works out how far the extension reaches past the line, measured straight out from the window. For a normal rear extension, that is how much depth would need to come off to pass.

## Run the tests

You need Java installed. Gradle downloads everything else, including Java 17 for the build if you don't have it.

    ./gradlew test

## Status

Started on 18 December 2026. Next is the headset app itself: the street model, the extension you can drag, and the lines drawn in the space.

## Licence

MIT
