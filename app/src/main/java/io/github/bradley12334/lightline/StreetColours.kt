package io.github.bradley12334.lightline

import com.pico.spatial.core.math.Color4
import lightline.demo.BoxKind
import lightline.rules.CheckOutcome

// The 3D colours, shared by the model street and the life size view.

internal val PASS_LIGHT = Color4(0.20f, 1.00f, 0.45f, 1f)
internal val FLAG_LIGHT = Color4(1.00f, 0.68f, 0.10f, 1f)
internal val FAIL_LIGHT = Color4(1.00f, 0.22f, 0.18f, 1f)
internal val PASS = Color4(0.12f, 0.70f, 0.32f, 1f)
internal val FLAG = Color4(0.95f, 0.60f, 0.10f, 1f)
internal val FAIL = Color4(0.85f, 0.18f, 0.16f, 1f)

/** For things that shine: the light lines and the check marks. */
internal fun lightFor(outcome: CheckOutcome): Color4 = when (outcome) {
    CheckOutcome.PASS, CheckOutcome.NOT_TESTED -> PASS_LIGHT
    CheckOutcome.FLAG -> FLAG_LIGHT
    CheckOutcome.FAIL -> FAIL_LIGHT
}

/** For solid things: the extension and the part of it past the light line. */
internal fun solidFor(outcome: CheckOutcome): Color4 = when (outcome) {
    CheckOutcome.PASS, CheckOutcome.NOT_TESTED -> PASS
    CheckOutcome.FLAG -> FLAG
    CheckOutcome.FAIL -> FAIL
}

/** Every other house, so the houses in a row don't merge into one block. */
internal val ALTERNATE_HOUSE = Color4(0.66f, 0.62f, 0.58f, 1f)

internal fun streetColour(kind: BoxKind): Color4 = when (kind) {
    BoxKind.GROUND -> Color4(0.30f, 0.45f, 0.25f, 1f)
    BoxKind.ROAD -> Color4(0.22f, 0.22f, 0.24f, 1f)
    BoxKind.HOUSE -> Color4(0.80f, 0.78f, 0.74f, 1f)
    BoxKind.HOME_BEING_EXTENDED -> Color4(0.93f, 0.86f, 0.66f, 1f)
    BoxKind.HABITABLE_WINDOW -> Color4(1.00f, 0.85f, 0.30f, 1f)
    BoxKind.OTHER_WINDOW -> Color4(0.45f, 0.55f, 0.65f, 1f)
    BoxKind.EXTENSION -> FAIL
    BoxKind.HANDLE -> Color4(0.95f, 0.95f, 0.95f, 1f)
    BoxKind.CHECK_MARK -> PASS_LIGHT
    BoxKind.ROOM_WALL -> Color4(0.90f, 0.88f, 0.83f, 1f)
    BoxKind.ROOM_FLOOR -> Color4(0.55f, 0.42f, 0.30f, 1f)
    BoxKind.WINDOW_FRAME -> Color4(1.00f, 1.00f, 1.00f, 1f)
    BoxKind.SKY -> Color4(0.62f, 0.80f, 0.95f, 1f)
}
