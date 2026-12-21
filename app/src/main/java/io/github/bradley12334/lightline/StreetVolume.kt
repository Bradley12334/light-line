package io.github.bradley12334.lightline

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlin.math.abs
import lightline.demo.BoxKind
import lightline.demo.CheckLabel
import lightline.demo.CheckMarks
import lightline.demo.CheckOutcome
import lightline.demo.DemoStreet
import lightline.demo.DemoStreetScene
import lightline.demo.DepthDrag
import lightline.demo.DistanceCheck
import lightline.demo.LightWedge
import lightline.demo.SceneBox
import lightline.geometry.Prism
import lightline.rules.Assessment

/** The id of the street volume, used to declare it in [mainApp] and to open it from the checks window. */
const val STREET_VOLUME_ID = "Street"

/** How wide the street volume asks to be. The labels are sized against this. */
const val STREET_VOLUME_WIDTH_METRES = 1.4f

private const val TAG = "LightLineStreet"

/** How much of the volume the street fills, so nothing touches the edges. */
private const val FILL = 0.9f

/**
 * The demo street in 3D: two rows of box houses back to back, the road, next door's windows,
 * and the rear extension, which turns green or red with the checks.
 *
 * Pinch the extension or its white handle and pull to change the depth. Only movement along the garden counts.
 * The light lines from next door's kitchen window are drawn as a wedge: 45 degrees for two storeys, 60 for one.
 * The wedge is red while the extension reaches into it and green when it is clear.
 *
 * The 4 m guide is a frame that turns amber once the extension comes through it. The 20 m back to back minimum is
 * a strip in front of the house behind that turns red once a two storey extension reaches it. Each check has a
 * label floating over it with the live figure.
 *
 * The plan (x east, y north) is turned so north points left: the gardens run left to right in front of you,
 * the home being extended is on the right, and next door is the nearest house.
 */
@Composable
fun StreetVolume(modifier: Modifier = Modifier) {
    val scene = remember { StreetScene() }
    val context = LocalContext.current
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    // PICO makes the volume bigger as it moves away, so the labels are sized as a share of its width. That keeps
    // them in step with the street. One unit is a millimetre when the volume is the size it asked for.
    val realMillimetre = LocalPhysicalLengthConverter.current.lengthToDp(0.001f, LengthUnit.Meters)
    val unit = if (viewSize.width == 0) {
        realMillimetre
    } else {
        with(LocalDensity.current) { viewSize.width.toDp() } / (STREET_VOLUME_WIDTH_METRES * 1000)
    }

    SpatialView(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(context, scene) {
                var drag: DepthDrag? = null
                detectSpatialDragGesture(
                    context,
                    targetedToEntity = TargetEntity.any { scene.canDrag(it) },
                    onDragStart = { _, _ ->
                        drag = DepthDrag(StreetState.depth.toDouble())
                        Log.i(TAG, "Drag started at ${StreetState.shownDepth} m")
                    },
                    onDragEnd = { Log.i(TAG, "Drag ended at ${StreetState.shownDepth} m") },
                    onDragCancel = { Log.i(TAG, "Drag cancelled at ${StreetState.shownDepth} m") },
                ) { event ->
                    val moved = event.dragAmount
                    val outward = scene.outwardMetres(Vector3(moved.x, moved.y, moved.z))
                    drag?.let { StreetState.depth = it.moveBy(outward).toFloat() }
                }
            },
        attachments = {
            StreetLabel.entries.forEach { label ->
                AttachmentPanel(id = label, alignment = AttachmentPanelComponent.Alignment.BOTTOM_CENTER) {
                    PicoTheme { CheckLabelPanel(label, unit) }
                }
            }
        },
        initial = { content, attachments ->
            scene.build()
            StreetLabel.entries.forEach { label -> attachments.entity(label)?.let { scene.addLabel(label, it) } }
            scene.owner?.let { content.addEntity(it) }
            // Hand movement arrives in the view's pixels. Converting both ends of it gives metres in the volume.
            scene.pixelsToMetres = { pixels ->
                val from = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                val to = content.convertPosition(pixels, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                Vector3(to.x - from.x, to.y - from.y, to.z - from.z)
            }
        },
        update = { content, _ ->
            // Reading these here makes Compose call update again whenever they change.
            val depth = StreetState.shownDepth
            val storeys = StreetState.storeys
            val size = viewSize

            if (size != IntSize.Zero && scene.fittedFor != size) {
                // The view's top left back corner, in metres from its centre, gives its half sizes.
                val corner = runCatching {
                    content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
                }.getOrNull()
                if (corner != null) {
                    scene.fit(abs(corner.x), abs(corner.y), abs(corner.z))
                    scene.fittedFor = size
                }
            }
            scene.showExtension(depth, storeys)
        },
    )

    DisposableEffect(Unit) { onDispose { scene.destroy() } }
}

/** The labels in the street, one over each check. North is left, so they run back to back, depth, light line. */
private enum class StreetLabel(val x: Double, val y: Double, val words: (Assessment) -> CheckLabel) {
    /** Over next door's roof. */
    LIGHT_LINE(-3.4, -5.0, CheckLabel.Companion::lightLine),

    /** Over the 4 m frame, a little to the garden side so it clears the light line's label. */
    DEPTH(2.0, 5.0, CheckLabel.Companion::depth),

    /** Over the garden, about halfway to the house behind. */
    BACK_TO_BACK(2.0, 16.0, CheckLabel.Companion::backToBack),
    ;

    /** The height of the label's bottom edge, clear of whatever is under it. */
    fun height(storeys: Int): Double = when (this) {
        LIGHT_LINE -> DemoStreetScene.HOUSE_HEIGHT_METRES + 0.8
        DEPTH -> storeys * DemoStreetScene.STOREY_HEIGHT_METRES + 0.8
        BACK_TO_BACK -> 4.4
    }
}

/** One label. It reads the shared depth itself, so it changes as you drag. */
@Composable
private fun CheckLabelPanel(label: StreetLabel, unit: Dp) {
    val depth = StreetState.shownDepth
    val storeys = StreetState.storeys
    val words = remember(depth, storeys) { label.words(DemoStreet.assess(depth, storeys)) }
    val (background, text) = when (words.outcome) {
        CheckOutcome.PASS -> Color(0xFF1E7A45) to Color.White
        CheckOutcome.FLAG -> Color(0xFFFFB627) to Color(0xFF201600)
        CheckOutcome.FAIL -> Color(0xFFC62828) to Color.White
        CheckOutcome.NOT_TESTED -> Color(0xFF4A4F57) to Color.White
    }
    Column(
        modifier = Modifier
            .background(background, RoundedCornerShape(unit * 8))
            .padding(horizontal = unit * 14, vertical = unit * 8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        with(LocalDensity.current) {
            Text(
                text = words.title,
                color = text,
                fontSize = (unit * 28).toSp(),
                lineHeight = (unit * 33).toSp(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = words.detail,
                color = text,
                fontSize = (unit * 22).toSp(),
                lineHeight = (unit * 26).toSp(),
                maxLines = 1,
            )
        }
    }
}

/** Owns the street's entities, mesh and materials for as long as the volume is open. */
private class StreetScene {
    var owner: Entity? = null
    var fittedFor: IntSize? = null
    var pixelsToMetres: ((Vector3) -> Vector3)? = null

    private var root: Entity? = null
    private var extension: Entity? = null
    private var handle: Entity? = null
    private var extensionMaterial: PhysicallyBasedMaterial? = null
    private var wedges: List<DrawnWedge> = emptyList()
    private var marks: Map<String, Entity> = emptyMap()
    private var markMaterials: Map<DistanceCheck, List<UnlitMaterial>> = emptyMap()
    private val labels = HashMap<StreetLabel, Entity>()
    private var scale = 0f
    private var streetPosition = Vector3.ZERO
    private var shownExtension: Pair<Double, Int>? = null
    private var unitBox: MeshResource? = null

    private val bounds = DemoStreetScene.bounds

    fun build() {
        if (owner != null) return
        val box = MeshResource.createBox(Vector3(1f, 1f, 1f))
        unitBox = box
        val materials = HashMap<BoxKind, PhysicallyBasedMaterial>()
        var alternateHouse: PhysicallyBasedMaterial? = null

        // An identity owner, then one root that carries the street's scale and position.
        val owner = Entity().apply { setName("street owner") }
        val root = Entity().apply { setName("street") }
        owner.addChild(root)

        for (sceneBox in DemoStreetScene.fixedBoxes) {
            // Every other house is a shade darker, so the houses in a row don't merge into one block.
            val alternate = sceneBox.kind == BoxKind.HOUSE && sceneBox.id.last().digitToIntOrNull()?.rem(2) == 0
            val material = if (alternate) {
                alternateHouse ?: material(ALTERNATE_HOUSE).also { alternateHouse = it }
            } else {
                materials.getOrPut(sceneBox.kind) { material(colourFor(sceneBox.kind)) }
            }
            root.addChild(boxEntity(sceneBox, box, material))
        }

        val start = DemoStreetScene.extension(StreetState.shownDepth, StreetState.storeys)
        val extensionMaterial = material(colourFor(BoxKind.EXTENSION))
        val extension = boxEntity(start, box, extensionMaterial)
        makeDraggable(extension, Vector3(1f, 1f, 1f))
        root.addChild(extension)

        val handle = boxEntity(DemoStreetScene.handle(StreetState.shownDepth), box, material(colourFor(BoxKind.HANDLE)))
        // The handle is about 1 cm thick in the model, so its grab area is bigger than it looks.
        makeDraggable(handle, Vector3(1.4f, 2.5f, 2.5f))
        root.addChild(handle)

        // One wedge per tested window for each height of extension. Only the ones that apply are shown.
        wedges = STOREYS.flatMap { storeys ->
            DemoStreet.assess(StreetState.shownDepth, storeys).lightLines.map { result ->
                drawWedge(storeys, result.window.label, LightWedge(result)).also { root.addChild(it.entity) }
            }
        }

        // Two storeys has every mark. The ones that don't apply to a single storey are hidden when that is picked.
        markMaterials = DistanceCheck.entries.associateWith { listOf(lightMaterial(opacity = 1f), lightMaterial(opacity = 0.22f)) }
        marks = CheckMarks.forProposal(StreetState.shownDepth, storeys = 2).associate { mark ->
            val material = markMaterials.getValue(mark.check)[if (mark.glow) 1 else 0]
            val entity = Entity().apply {
                setName(mark.box.id)
                components.set(ModelComponent(box, material))
            }
            root.addChild(entity)
            mark.box.id to entity
        }

        this.owner = owner
        this.root = root
        this.extension = extension
        this.handle = handle
        this.extensionMaterial = extensionMaterial
        Log.i(TAG, "Street built: ${DemoStreetScene.fixedBoxes.size + 2} boxes, ${wedges.size} light wedges, ${marks.size} check marks")
    }

    /** Adds a label. It hangs off the owner, not the scaled street, so the text keeps its real size. */
    fun addLabel(label: StreetLabel, entity: Entity) {
        owner?.addChild(entity)
        labels[label] = entity
    }

    private fun placeLabels(storeys: Int) {
        if (scale <= 0f) return
        labels.forEach { (label, entity) ->
            val inStreet = place(label.x, label.y, label.height(storeys))
            entity.transform().position = Vector3(
                streetPosition.x + inStreet.x * scale,
                streetPosition.y + inStreet.y * scale,
                streetPosition.z + inStreet.z * scale,
            )
        }
    }

    /** Scales and centres the street to fill the view, whose half sizes are given in metres. */
    fun fit(halfWidth: Float, halfHeight: Float, halfDepth: Float) {
        val root = root ?: return
        if (halfWidth <= 0f) return
        // If the view reports no depth or height, fall back to the volume's shape.
        val depth = if (halfDepth > 0f) halfDepth else halfWidth * 0.6f
        val height = if (halfHeight > 0f) halfHeight else halfWidth * 0.4f
        // North runs along the view's width and east along its depth.
        val scale = DemoStreetScene.fitScale(
            planWidth = (2 * depth * FILL).toDouble(),
            planLength = (2 * halfWidth * FILL).toDouble(),
            height = (2 * height * FILL).toDouble(),
        ).toFloat()
        this.scale = scale
        // Sit the ground on the bottom of the view.
        streetPosition = Vector3(0f, -height * FILL - bounds.bottom.toFloat() * scale, 0f)
        root.transform().apply {
            scaleVector = Vector3(scale, scale, scale)
            position = streetPosition
        }
        placeLabels(StreetState.storeys)
        Log.i(TAG, "Street fitted: view half sizes $halfWidth x $halfHeight x $halfDepth m, scale 1:${(1 / scale).toInt()}")
    }

    /** True for the parts you can pinch and pull. */
    fun canDrag(entity: Entity): Boolean = entity.id == extension?.id || entity.id == handle?.id

    /** How many real metres a hand movement goes out from the rear wall. Movement any other way is ignored. */
    fun outwardMetres(pixels: Vector3): Double {
        val moved = pixelsToMetres?.invoke(pixels) ?: return 0.0
        // Out from the rear wall is north, which points left (-X).
        return if (scale > 0f) (-moved.x / scale).toDouble() else 0.0
    }

    /**
     * Sizes the extension and colours it green when every check passes, red when one fails.
     * Each wedge gets the result of its own window's light line, so it can be green while another check fails.
     * The 4 m and 20 m marks each show their own check too.
     */
    fun showExtension(depth: Double, storeys: Int) {
        if (shownExtension == depth to storeys) return
        val extension = extension ?: return
        val box = DemoStreetScene.extension(depth, storeys)
        extension.transform().apply {
            position = positionOf(box)
            scaleVector = sizeOf(box)
        }
        handle?.transform()?.position = positionOf(DemoStreetScene.handle(depth))

        val assessment = DemoStreet.assess(depth, storeys)
        extensionMaterial?.let { paint(it, if (assessment.passes) PASS else FAIL) }
        wedges.forEach { wedge ->
            val result = assessment.lightLines.firstOrNull { wedge.storeys == storeys && it.window.label == wedge.window }
            wedge.entity.enabled = result != null
            if (result != null) wedge.materials.forEach { it.setBaseColor(if (result.passes) PASS_LIGHT else FAIL_LIGHT) }
        }

        val current = CheckMarks.forProposal(depth, storeys).associateBy { it.box.id }
        marks.forEach { (id, entity) ->
            val mark = current[id]
            entity.enabled = mark != null
            if (mark != null) {
                entity.transform().apply {
                    position = positionOf(mark.box)
                    scaleVector = sizeOf(mark.box)
                }
            }
        }
        // The guide calls going over 4 m a concern, not a fail, so it shows amber.
        paintMarks(DistanceCheck.DEPTH, if (assessment.depth.flagged) FLAG_LIGHT else PASS_LIGHT)
        paintMarks(DistanceCheck.BACK_TO_BACK, if (assessment.backToBack?.passes == false) FAIL_LIGHT else PASS_LIGHT)
        placeLabels(storeys)
        shownExtension = depth to storeys
    }

    private fun paintMarks(check: DistanceCheck, colour: Color4) {
        markMaterials[check]?.forEach { it.setBaseColor(colour) }
    }

    fun destroy() {
        owner?.destroy()
        owner = null
        root = null
        extension = null
        handle = null
        extensionMaterial = null
        wedges = emptyList()
        marks = emptyMap()
        markMaterials = emptyMap()
        labels.clear()
        pixelsToMetres = null
        scale = 0f
        shownExtension = null
        fittedFor = null
        unitBox = null
    }

    /** The entity's transform, added first if it has none yet. */
    private fun Entity.transform(): TransformComponent =
        components.get<TransformComponent>() ?: TransformComponent().also { components.set(it) }

    private fun boxEntity(sceneBox: SceneBox, mesh: MeshResource, material: PhysicallyBasedMaterial): Entity =
        Entity().apply {
            setName(sceneBox.id)
            components.set(ModelComponent(mesh, material))
            components.set(TransformComponent().apply {
                position = positionOf(sceneBox)
                scaleVector = sizeOf(sceneBox)
            })
        }

    /** Lets the hand pinch this entity. The grab area is a box in the entity's own units, so it scales with it. */
    private fun makeDraggable(entity: Entity, grabSize: Vector3) {
        entity.components.set(CollisionComponent(listOf(ShapeResource.createBox(grabSize)), PhysicsMaterialResource()))
        entity.components.set(InteractableComponent())
        entity.components.set(HoverEffectComponent())
    }

    private class DrawnWedge(val storeys: Int, val window: String, val entity: Entity, val materials: List<UnlitMaterial>)

    private fun drawWedge(storeys: Int, window: String, wedge: LightWedge): DrawnWedge {
        val beam = lightMaterial(opacity = 1f)
        val glow = lightMaterial(opacity = 0.22f)
        val name = "wedge $storeys storey $window"
        val entity = Entity().apply { setName(name) }
        fun add(prism: Prism, part: String, material: UnlitMaterial) = entity.addChild(
            Entity().apply {
                setName("$name $part")
                components.set(ModelComponent(meshOf(prism, "$name $part"), material))
            },
        )
        add(wedge.floor, "floor", glow)
        wedge.sheets.forEachIndexed { i, sheet -> add(sheet, "sheet $i", glow) }
        wedge.beams.forEachIndexed { i, line -> add(line, "line $i", beam) }
        return DrawnWedge(storeys, window, entity, listOf(beam, glow))
    }

    /** A material that shines its own colour whatever the room lighting, see through when [opacity] is under 1. */
    private fun lightMaterial(opacity: Float): UnlitMaterial =
        UnlitMaterial.create(if (opacity < 1f) BlendingMode.TRANSPARENT else BlendingMode.OPAQUE).apply {
            setCullingMode(MaterialCullingMode.NONE)
            if (opacity < 1f) {
                setOpacity(opacity)
                setDepthWrite(false)
            }
        }

    private fun meshOf(prism: Prism, name: String): MeshResource = MeshResource.createWithMeshModel(
        MeshModel(positions = prism.points.map { place(it.x, it.y, it.height) }, triangleIndices = prism.triangles),
        name = name,
    )

    // Plan to 3D: north points left (-X), up is +Y, and east points away from you (-Z).
    // That is a turn, not a mirror, so the street keeps its real layout.
    private fun place(x: Double, y: Double, height: Double) = Vector3(
        -(y - bounds.centreY).toFloat(),
        height.toFloat(),
        -(x - bounds.centreX).toFloat(),
    )

    private fun positionOf(box: SceneBox) = place(box.centreX, box.centreY, box.centreHeight)

    private fun sizeOf(box: SceneBox) = Vector3(box.length.toFloat(), box.height.toFloat(), box.width.toFloat())

    private fun material(colour: Color4): PhysicallyBasedMaterial =
        PhysicallyBasedMaterial.create().also { paint(it, colour) }

    private fun paint(material: PhysicallyBasedMaterial, colour: Color4) {
        material.setBaseColor(colour)
        material.setRoughness(0.85f)
        material.setMetallic(0f)
        // A little glow of the same colour, so the boxes still show if the room lighting is dim.
        material.setEmissiveColor(Color4(colour.red * 0.3f, colour.green * 0.3f, colour.blue * 0.3f, 1f))
    }

    private fun colourFor(kind: BoxKind): Color4 = when (kind) {
        BoxKind.GROUND -> Color4(0.30f, 0.45f, 0.25f, 1f)
        BoxKind.ROAD -> Color4(0.22f, 0.22f, 0.24f, 1f)
        BoxKind.HOUSE -> Color4(0.80f, 0.78f, 0.74f, 1f)
        BoxKind.HOME_BEING_EXTENDED -> Color4(0.93f, 0.86f, 0.66f, 1f)
        BoxKind.HABITABLE_WINDOW -> Color4(1.00f, 0.85f, 0.30f, 1f)
        BoxKind.OTHER_WINDOW -> Color4(0.45f, 0.55f, 0.65f, 1f)
        BoxKind.EXTENSION -> FAIL
        BoxKind.HANDLE -> Color4(0.95f, 0.95f, 0.95f, 1f)
        BoxKind.CHECK_MARK -> PASS_LIGHT
    }

    private companion object {
        /** The heights of extension the checks window offers. */
        val STOREYS = listOf(1, 2)

        val PASS_LIGHT = Color4(0.20f, 1.00f, 0.45f, 1f)
        val FLAG_LIGHT = Color4(1.00f, 0.68f, 0.10f, 1f)
        val FAIL_LIGHT = Color4(1.00f, 0.22f, 0.18f, 1f)
        val PASS = Color4(0.12f, 0.70f, 0.32f, 1f)
        val FAIL = Color4(0.85f, 0.18f, 0.16f, 1f)
        val ALTERNATE_HOUSE = Color4(0.66f, 0.62f, 0.58f, 1f)
    }
}
