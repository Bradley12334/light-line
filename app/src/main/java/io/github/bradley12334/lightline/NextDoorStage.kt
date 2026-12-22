package io.github.bradley12334.lightline

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.LocalSpatialContainerRecenterManager
import com.pico.spatial.ui.platform.SpatialContainerRecenterListener
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openStage
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import lightline.demo.BoxKind
import lightline.demo.CheckLabel
import lightline.demo.DemoStreet
import lightline.demo.DemoStreetScene
import lightline.demo.LightWedge
import lightline.demo.NextDoorView
import lightline.demo.OpeningPose
import lightline.demo.SceneBox
import lightline.geometry.Prism
import lightline.rules.CheckOutcome
import lightline.rules.CouncilGuide
import lightline.rules.CouncilGuides

const val NEXT_DOOR_STAGE_ID = "NextDoor"

/** The main window's id, as set in AndroidManifest.xml. */
private const val MAIN_WINDOW_ID = "Default"

private const val TAG = "LightLineNextDoor"

/**
 * Going to next door's window and back. PICO calls a space that fills everything round you a Stage, and an app can
 * have one open at a time. The main window is put away while you are there, because it would be in the way.
 */
object NextDoorVisit {
    /** True while the life size view is showing. */
    var inside by mutableStateOf(false)
        private set

    private const val OPEN_WAIT_MS = 10_000L
    private const val AWAY_WAIT_MS = 200L
    private const val AWAY_TRIES = 15

    private var busy = false
    private var puttingAway: Job? = null

    // Not tied to either window, so closing one can't stop the job half way.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun enter(context: Context) {
        if (busy || inside) return
        busy = true
        scope.launch {
            // The time limit is there because PICO may never answer if the Stage can't start.
            val result = withTimeoutOrNull(OPEN_WAIT_MS) { context.openStage(NEXT_DOOR_STAGE_ID, StageStyle.Full) }
            Log.i(TAG, "Opening next door's window: ${if (result == OpenStageResult.Allowed) "allowed" else result}")
            busy = false
        }
    }

    fun leave(context: Context) {
        val app = context.applicationContext
        // Otherwise a late try could put the window away again just as you go back to it.
        puttingAway?.cancel()
        scope.launch {
            // PICO only lets a window be brought back while the Stage is still open, so this comes first.
            Log.i(TAG, "Bringing the main window back: ${app.restoreWindowContainer(MAIN_WINDOW_ID)}")
            closeStage()
        }
    }

    /** Called by the life size view itself, so this is right however it was opened or closed. */
    fun arrived(context: Context) {
        inside = true
        val app = context.applicationContext
        puttingAway = scope.launch {
            // It only works once PICO counts the Stage as open, which can be a moment after this view starts.
            // If it never does, the window stays, showing only the checks panel with its button back.
            var away = false
            for (attempt in 1..AWAY_TRIES) {
                if (!inside || away) break
                away = app.minimizeWindowContainer(MAIN_WINDOW_ID)
                if (!away) delay(AWAY_WAIT_MS)
            }
            Log.i(TAG, "Main window put away: $away")
        }
    }

    fun left(context: Context) {
        inside = false
        puttingAway?.cancel()
        // Covers the headset closing the view instead of our button. It does nothing if the window is already back.
        context.applicationContext.restoreWindowContainer(MAIN_WINDOW_ID)
    }
}

/** How far the panel is from you, how far left, and how high its middle is, in metres. */
private const val PANEL_AHEAD = 1.9f
private const val PANEL_LEFT = 0.62f
private const val PANEL_HEIGHT = 1.27f
private const val PANEL_TURN_DEGREES = 17f

/** The panel is laid out in dp and shown at this many metres to the dp, so its text is easy to read from there. */
private const val PANEL_METRES_PER_DP = 0.0024f
private const val PANEL_WIDTH_DP = 520

/** How far to the right of straight out you look at the start, so the extension is in view without turning. */
private const val START_TURN_DEGREES = 15f

/**
 * Standing at next door's kitchen window at life size.
 *
 * The extension is through the window on the right, and changes as you move the slider. The part past the light line
 * is red, or amber where the council on the dial leaves room for a good reason. The panel floats just outside the glass on the left, clear of the extension.
 */
@Composable
fun NextDoorStage() {
    val context = LocalContext.current
    val scene = remember { NextDoorScene() }
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    val panelDensity = remember(density, converter) {
        val metresPerDp = converter.dpToLength(1000.dp, LengthUnit.Meters) / 1000f
        val zoom = if (metresPerDp > 0f) (PANEL_METRES_PER_DP / metresPerDp).coerceIn(0.5f, 4f) else 1.5f
        Log.i(TAG, "Panel: $metresPerDp m per dp, drawn $zoom times bigger")
        Density(density.density * zoom, density.fontScale)
    }

    DisposableEffect(Unit) {
        NextDoorVisit.arrived(context)
        onDispose {
            NextDoorVisit.left(context)
            scene.destroy()
        }
    }

    // PICO measures a Stage from the room, not from you, so the view is moved to wherever your head is. It stays
    // hidden until then, and is moved again if you recentre the headset.
    var recentres by remember { mutableIntStateOf(0) }
    val recentreManager = LocalSpatialContainerRecenterManager.current
    DisposableEffect(recentreManager) {
        val listener = object : SpatialContainerRecenterListener {
            override fun onRecenter() {
                recentres++
            }
        }
        recentreManager.register(listener)
        onDispose { recentreManager.unregister(listener) }
    }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(ready, recentres) {
        if (!ready) return@LaunchedEffect
        openWhereYouAre(scene)
    }

    // No size is set, as in PICO's own Stage sample.
    SpatialView(
        attachments = {
            AttachmentPanel(id = PANEL, alignment = AttachmentPanelComponent.Alignment.CENTER) {
                CompositionLocalProvider(LocalDensity provides panelDensity) {
                    PicoTheme { NextDoorPanel(onBack = { NextDoorVisit.leave(context) }) }
                }
            }
        },
        initial = { content, attachments ->
            scene.build()
            scene.show(StreetState.guide, StreetState.shownDepth, StreetState.storeys)
            scene.panel = attachments.entity(PANEL)
            scene.room?.let { content.addEntity(it) }
            ready = true
        },
        update = { _, _ ->
            // Reading these here makes Compose call update again whenever they change.
            scene.show(StreetState.guide, StreetState.shownDepth, StreetState.storeys)
        },
    )
}

private const val PANEL = "next door panel"

/** How often the headset is asked where your head is, and for how many tries in all, which is 15 seconds. */
private const val HEAD_WAIT_MS = 50L
private const val HEAD_TRIES = 300

/** With no answer after this many tries, 3 seconds, the view is shown anyway and moved to you once there is one. */
private const val SHOW_ANYWAY_TRIES = 60

/** Once readings arrive, how many to wait for a steady one before using the latest. */
private const val SETTLE_TRIES = 30

/**
 * Finds where your head is and opens the view there. It waits until two readings in a row agree, so one from before
 * PICO settles isn't used. The headset may only start answering a moment after the Stage opens.
 */
private suspend fun openWhereYouAre(scene: NextDoorScene) {
    val headset = HMDTrackingProvider()
    // What the SDK holds until the first real reading replaces it.
    val nothingYet = headset.latestData
    try {
        headset.start()
        var last: OpeningPose? = null
        var readings = 0
        for (attempt in 1..HEAD_TRIES) {
            delay(HEAD_WAIT_MS)
            // PICO hides everything here while the app is paused, such as with the headset off. The panel can't be
            // added then, so wait for it to come back.
            while (scene.room?.enabledInHierarchy == false) delay(HEAD_WAIT_MS)
            val latest = headset.latestData
            if (latest !== nothingYet) {
                val now = scene.openingPose(latest.hmdPose) ?: return
                readings++
                // A head at exactly zero is more likely a reading from before tracking settles, so give it longer.
                val steady = latest.hmdPose.position != Vector3.ZERO && last?.isCloseTo(now) == true
                if (steady || readings >= SETTLE_TRIES) {
                    Log.i(TAG, "Opening at $now, ${if (steady) "steady" else "not steady"}, after $attempt tries")
                    scene.openAt(now)
                    return
                }
                last = now
            } else if (attempt == SHOW_ANYWAY_TRIES) {
                Log.i(TAG, "No head position yet. Tracking is ${headset.state}, support is ${headset.supportState}")
                scene.openAt(null)
            }
        }
        Log.i(TAG, "Gave up on the head position. Tracking is ${headset.state}, support is ${headset.supportState}")
        // Readings that only began at the very end still beat none, and the view must never stay hidden.
        scene.openAt(last)
    } finally {
        headset.stop()
    }
}

@Composable
private fun NextDoorPanel(onBack: () -> Unit) {
    val storeys = StreetState.storeys
    val shownDepth = StreetState.shownDepth
    val guide = StreetState.guide
    val lightLine = remember(guide, shownDepth, storeys) {
        CheckLabel.lightLine(DemoStreet.assess(guide, shownDepth, storeys))
    }

    Column(
        modifier = Modifier
            .width(PANEL_WIDTH_DP.dp)
            .background(PanelBackground, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Next door's kitchen diner", style = PicoTheme.typography.titleMedium)
            Badge(text = lightLine.text, outcome = lightLine.outcome)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Depth ${String.format(Locale.UK, "%.1f", shownDepth)} m",
                style = PicoTheme.typography.titleMedium,
                modifier = Modifier.width(130.dp),
            )
            DepthSlider(Modifier.weight(1f))
        }
        StoreyPicker(Modifier.width(300.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when (lightLine.outcome) {
                    CheckOutcome.FLAG -> "The amber part is past ${guide.name}'s light line."
                    CheckOutcome.FAIL -> "The red part is past ${guide.name}'s light line."
                    else -> "Clear of ${guide.name}'s light line."
                },
                style = PicoTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onBack, size = ButtonDefaults.Small) { Text(text = "Back to the street", maxLines = 1) }
        }
    }
}

/** Owns the life size view's entities, meshes and materials for as long as it is open. */
private class NextDoorScene {
    /** Never moved, so head positions can be measured against it. */
    var room: Entity? = null
        private set

    /** The view and its panel. Moved to where you are when the view opens, with your feet at its origin. */
    var owner: Entity? = null
        private set

    /** The floating panel. [openAt] puts it in the view. */
    var panel: Entity? = null

    private class DrawnLight(val guide: String, val storeys: Int, val entity: Entity, val glow: UnlitMaterial, val line: UnlitMaterial)

    private var extension: Entity? = null
    private var crossing: Entity? = null

    /** The extension's garden end, for when all of it is past the line. The triangle then sits behind it. */
    private var crossingEnd: Entity? = null
    private var crossingMaterial: UnlitMaterial? = null
    private var lights: List<DrawnLight> = emptyList()
    private var shown: Triple<CouncilGuide, Double, Int>? = null

    fun build() {
        if (owner != null) return
        // Each box is drawn as three pairs of faces, a different shade for each direction. That keeps corners and
        // edges clear without depending on any lighting, which a Stage starts without.
        val faces = Faces.entries.associateWith { meshOf(it.points, it.triangles, "faces ${it.name}") }
        val materials = HashMap<Pair<Color4, Faces>, UnlitMaterial>()

        fun draw(box: SceneBox, colour: Color4): Entity {
            val entity = Entity().apply { setName(box.id) }
            Faces.entries.forEach { side ->
                val material = materials.getOrPut(colour to side) { plain(shade(colour, side.shade)) }
                entity.addChild(Entity().apply { components.set(ModelComponent(faces.getValue(side), material)) })
            }
            entity.place(box)
            return entity
        }

        val room = Entity().apply { setName("next door room") }
        val owner = Entity().apply {
            setName("next door owner")
            enabled = false
        }
        room.addChild(owner)
        // Turned round your feet, so you start off looking a little towards the extension.
        val root = Entity().apply {
            setName("next door")
            transform().eulerAngles = EulerAngles(0f, START_TURN_DEGREES, 0f)
        }
        owner.addChild(root)
        // One flat colour, so you can't tell the sky is a box.
        val sky = plain(streetColour(BoxKind.SKY))
        root.addChild(Entity().apply {
            setName("sky")
            components.set(ModelComponent(MeshResource.createBox(Vector3(1f, 1f, 1f)), sky))
            place(NextDoorView.sky)
        })
        (NextDoorView.outside + NextDoorView.room).forEach { box ->
            val alternate = box.kind == BoxKind.HOUSE && box.id.last().digitToIntOrNull()?.rem(2) == 0
            root.addChild(draw(box, if (alternate) ALTERNATE_HOUSE else streetColour(box.kind)))
        }

        val extension = draw(DemoStreetScene.extension(StreetState.shownDepth, StreetState.storeys), EXTENSION_WALLS)
        root.addChild(extension)

        val crossingMaterial = plain(FAIL)
        val crossing = Entity().apply {
            setName("past the light line")
            components.set(ModelComponent(crossingMesh(), crossingMaterial))
        }
        root.addChild(crossing)
        val crossingEnd = Entity().apply {
            setName("end past the light line")
            components.set(ModelComponent(MeshResource.createBox(Vector3(1f, 1f, 1f)), crossingMaterial))
            enabled = false
        }
        root.addChild(crossingEnd)

        lights = CouncilGuides.all.flatMap { guide -> listOf(1, 2).map { guide to it } }.map { (guide, storeys) ->
            val wedge = LightWedge(DemoStreet.assess(guide, StreetState.shownDepth, storeys).lightLines.single().line)
            val name = "${guide.id} $storeys storey"
            val glow = plain(PASS_LIGHT, opacity = GLOW_CLEAR)
            val line = plain(PASS_LIGHT)
            val entity = Entity().apply { setName("light lines $name") }
            // The lines start under the window. Seen from inside they run away from you to the left and right.
            entity.addChild(Entity().apply { components.set(ModelComponent(meshOf(NextDoorView.glow(wedge), "glow $name"), glow)) })
            NextDoorView.lines(wedge).forEachIndexed { i, prism ->
                entity.addChild(Entity().apply { components.set(ModelComponent(meshOf(prism, "line $name $i"), line)) })
            }
            root.addChild(entity)
            DrawnLight(guide.id, storeys, entity, glow, line)
        }

        this.room = room
        this.owner = owner
        this.extension = extension
        this.crossing = crossing
        this.crossingEnd = crossingEnd
        this.crossingMaterial = crossingMaterial
        Log.i(TAG, "Next door built: ${NextDoorView.outside.size} boxes outside, ${NextDoorView.room.size} in the room")
    }

    /** Works out where to open from a headset reading, or null if the view is closing. */
    fun openingPose(pose: HMDPose): OpeningPose? {
        val room = room ?: return null
        val rotation = room.convertRotationFrom(pose.rotation, null)
        return OpeningPose.from(
            head = room.convertPositionFrom(pose.position, null).toDoubles(),
            ahead = rotation.rotateVector(Vector3(0f, 0f, -1f)).toDoubles(),
            up = rotation.rotateVector(Vector3(0f, 1f, 0f)).toDoubles(),
        )
    }

    private fun Vector3.toDoubles() = doubleArrayOf(x.toDouble(), y.toDouble(), z.toDouble())

    /** Moves the view to you and shows it. With no pose it is left where it was. */
    fun openAt(opening: OpeningPose?) {
        val owner = owner ?: return
        if (opening != null) {
            owner.transform().apply {
                position = Vector3(opening.x.toFloat(), opening.floor.toFloat(), opening.z.toFloat())
                eulerAngles = EulerAngles(0f, opening.turnDegrees.toFloat(), 0f)
            }
        }
        owner.enabled = true
        // Only now, because PICO may never show a panel that was added to something hidden.
        panel?.let { panel ->
            panel.transform().apply {
                position = Vector3(-PANEL_LEFT, PANEL_HEIGHT, -PANEL_AHEAD)
                // Turned a little to face you.
                eulerAngles = EulerAngles(0f, PANEL_TURN_DEGREES, 0f)
            }
            owner.addChild(panel)
        }
        panel = null
    }

    /** Sizes the extension, and shows how much of it is past the light line. */
    fun show(guide: CouncilGuide, depth: Double, storeys: Int) {
        val wanted = Triple(guide, depth, storeys)
        if (owner == null || shown == wanted) return
        extension?.place(DemoStreetScene.extension(depth, storeys))

        val assessment = DemoStreet.assess(guide, depth, storeys)
        val outcome = assessment.lightLines.single().outcome
        val past = NextDoorView.crossing(assessment)
        crossingMaterial?.setBaseColor(solidFor(outcome))
        crossingEnd?.let { entity ->
            val end = past?.end(depth)
            entity.enabled = end != null
            if (end != null) entity.place(end)
        }
        crossing?.let { entity ->
            entity.enabled = past != null
            if (past != null) {
                val corner = past.corner(depth)
                entity.transform().apply {
                    position = at(corner.x, corner.y, 0.0)
                    scaleVector = Vector3(past.drawnAcross.toFloat(), past.drawnHeight.toFloat(), past.drawnOut.toFloat())
                }
            }
        }
        lights.forEach { light ->
            light.entity.enabled = light.guide == guide.id && light.storeys == storeys
            val colour = lightFor(outcome)
            light.line.setBaseColor(colour)
            light.glow.setBaseColor(colour)
            light.glow.setOpacity(if (past == null) GLOW_CLEAR else GLOW_CROSSED)
        }
        shown = wanted
    }

    fun destroy() {
        room?.destroy()
        room = null
        owner = null
        panel = null
        extension = null
        crossing = null
        crossingEnd = null
        crossingMaterial = null
        lights = emptyList()
        shown = null
    }

    private fun Entity.transform(): TransformComponent =
        components.get<TransformComponent>() ?: TransformComponent().also { components.set(it) }

    private fun Entity.place(box: SceneBox) {
        transform().apply {
            position = at(box.centreX, box.centreY, box.centreHeight)
            scaleVector = Vector3(box.width.toFloat(), box.height.toFloat(), box.length.toFloat())
        }
    }

    /** Plan to life size space, before the turn: you are the origin, east is right (+X) and north is ahead (-Z). */
    private fun at(x: Double, y: Double, height: Double) = Vector3(
        (x - NextDoorView.standing.x).toFloat(),
        height.toFloat(),
        -(y - NextDoorView.standing.y).toFloat(),
    )

    private fun meshOf(prism: Prism, name: String): MeshResource =
        meshOf(prism.points.map { at(it.x, it.y, it.height) }, prism.triangles, name)

    /** One metre each way from its own corner. Its transform sets the real size and place. */
    private fun crossingMesh(): MeshResource = NextDoorView.unitCrossing.let { unit ->
        val points = unit.points.map { Vector3(it.x.toFloat(), it.height.toFloat(), -it.y.toFloat()) }
        meshOf(points, unit.triangles, "past the light line")
    }

    private fun meshOf(points: List<Vector3>, triangles: List<Int>, name: String): MeshResource =
        MeshResource.createWithMeshModel(MeshModel(positions = points, triangleIndices = triangles), name = name)

    private fun plain(colour: Color4, opacity: Float = 1f): UnlitMaterial =
        UnlitMaterial.create(if (opacity < 1f) BlendingMode.TRANSPARENT else BlendingMode.OPAQUE).apply {
            setBaseColor(colour)
            setCullingMode(MaterialCullingMode.NONE)
            // Otherwise PICO dulls the colours, and they stop matching the panel.
            setApplyToneMapping(false)
            if (opacity < 1f) {
                setOpacity(opacity)
                setDepthWrite(false)
            }
        }

    private fun shade(colour: Color4, by: Float) = Color4(colour.red * by, colour.green * by, colour.blue * by, 1f)

    /** Opposite faces of a one metre box, two at a time. */
    private enum class Faces(val shade: Float, private val across: Vector3, private val up: Vector3, private val out: Vector3) {
        TOP_AND_BOTTOM(1f, Vector3(1f, 0f, 0f), Vector3(0f, 0f, 1f), Vector3(0f, 1f, 0f)),
        NORTH_AND_SOUTH(0.88f, Vector3(1f, 0f, 0f), Vector3(0f, 1f, 0f), Vector3(0f, 0f, 1f)),
        EAST_AND_WEST(0.74f, Vector3(0f, 0f, 1f), Vector3(0f, 1f, 0f), Vector3(1f, 0f, 0f)),
        ;

        val points: List<Vector3>
            get() = listOf(-0.5f, 0.5f).flatMap { o ->
                listOf(-0.5f to -0.5f, 0.5f to -0.5f, 0.5f to 0.5f, -0.5f to 0.5f).map { (a, u) ->
                    Vector3(
                        across.x * a + up.x * u + out.x * o,
                        across.y * a + up.y * u + out.y * o,
                        across.z * a + up.z * u + out.z * o,
                    )
                }
            }

        val triangles: List<Int> get() = listOf(0, 1, 2, 0, 2, 3, 4, 5, 6, 4, 6, 7)
    }

    private companion object {
        /** Red over green grass turns brown unless it is strong, so the crossed glow is more solid. */
        const val GLOW_CLEAR = 0.35f
        const val GLOW_CROSSED = 0.7f

        val EXTENSION_WALLS = Color4(0.95f, 0.92f, 0.84f, 1f)
    }
}
