package io.github.bradley12334.lightline

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import kotlin.math.abs
import lightline.demo.BoxKind
import lightline.demo.DemoStreet
import lightline.demo.DemoStreetScene
import lightline.demo.SceneBox

/** The id of the street volume, used to declare it in [mainApp] and to open it from the checks window. */
const val STREET_VOLUME_ID = "Street"

private const val TAG = "LightLineStreet"

/** How much of the volume the street fills, so nothing touches the edges. */
private const val FILL = 0.9f

/**
 * The demo street in 3D: two rows of box houses back to back, the road, next door's windows,
 * and the rear extension, which grows with the depth slider and turns green or red with the checks.
 *
 * The plan (x east, y north) is turned so north points left: the gardens run left to right in front of you,
 * the home being extended is on the right, and next door is the nearest house.
 */
@Composable
fun StreetVolume(modifier: Modifier = Modifier) {
    val scene = remember { StreetScene() }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    SpatialView(
        modifier = modifier.fillMaxSize().onSizeChanged { viewSize = it },
        initial = { content, _ ->
            scene.build()
            scene.owner?.let { content.addEntity(it) }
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

/** Owns the street's entities, mesh and materials for as long as the volume is open. */
private class StreetScene {
    var owner: Entity? = null
    var fittedFor: IntSize? = null

    private var root: Entity? = null
    private var extension: Entity? = null
    private var extensionMaterial: PhysicallyBasedMaterial? = null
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
        root.addChild(extension)

        this.owner = owner
        this.root = root
        this.extension = extension
        this.extensionMaterial = extensionMaterial
        Log.i(TAG, "Street built: ${DemoStreetScene.fixedBoxes.size + 1} boxes")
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
        root.transform().apply {
            scaleVector = Vector3(scale, scale, scale)
            // Sit the ground on the bottom of the view.
            position = Vector3(0f, -height * FILL - bounds.bottom.toFloat() * scale, 0f)
        }
        Log.i(TAG, "Street fitted: view half sizes $halfWidth x $halfHeight x $halfDepth m, scale 1:${(1 / scale).toInt()}")
    }

    /** Sizes the extension and colours it green when every check passes, red when one fails. */
    fun showExtension(depth: Double, storeys: Int) {
        if (shownExtension == depth to storeys) return
        val extension = extension ?: return
        val box = DemoStreetScene.extension(depth, storeys)
        extension.transform().apply {
            position = positionOf(box)
            scaleVector = sizeOf(box)
        }
        val passes = DemoStreet.assess(depth, storeys).passes
        extensionMaterial?.let { paint(it, if (passes) PASS else FAIL) }
        shownExtension = depth to storeys
    }

    fun destroy() {
        owner?.destroy()
        owner = null
        root = null
        extension = null
        extensionMaterial = null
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

    // Plan to 3D: north points left (-X), up is +Y, and east points away from you (-Z).
    // That is a turn, not a mirror, so the street keeps its real layout.
    private fun positionOf(box: SceneBox) = Vector3(
        -(box.centreY - bounds.centreY).toFloat(),
        box.centreHeight.toFloat(),
        -(box.centreX - bounds.centreX).toFloat(),
    )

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
    }

    private companion object {
        val PASS = Color4(0.12f, 0.70f, 0.32f, 1f)
        val FAIL = Color4(0.85f, 0.18f, 0.16f, 1f)
        val ALTERNATE_HOUSE = Color4(0.66f, 0.62f, 0.58f, 1f)
    }
}
