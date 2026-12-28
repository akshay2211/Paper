package io.ak1.paper.feature.note

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.ak1.drawbox.domain.model.DrawingSerializer
import io.ak1.drawbox.domain.model.Element
import io.ak1.drawbox.domain.model.PayLoad
import io.ak1.paper.feature.note.doodle.decodeDoodlePayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Existing installs store doodles in the drawbox 1.x Gson format (shapes
 * pinned in docs/doodle-payload.md, captured from the real serializer before
 * the 2.x migration). These strings are frozen — they are what's in users'
 * databases. decodeDoodlePayload must keep reading them forever (or until a
 * DB-level migration rewrites them).
 */
class LegacyDoodlePayloadTest {

    // Color.White bg; one path: points (1,2) and (3.5,4.25), width 8, Color.Black, alpha 1.
    private val v1Object =
        """{"bgColor":-4294967296,"path":[{"points":[{"packedValue":4575657222482165760},""" +
            """{"packedValue":4638707617274265600}],"strokeWidth":8.0,""" +
            """"strokeColor":-72057594037927936,"alpha":1.0}]}"""

    // Oldest installs: bare PathWrapper array, no background color.
    private val v1BareArray =
        """[{"points":[{"packedValue":4575657222482165760},""" +
            """{"packedValue":4638707617274265600}],"strokeWidth":8.0,""" +
            """"strokeColor":-72057594037927936,"alpha":1.0}]"""

    @Test
    fun readsV1ObjectFormat() {
        val payload = decodeDoodlePayload(v1Object, fallbackBgColor = Color.Red)

        assertEquals(Color.White, payload.bgColor)
        val path = payload.elements.single() as Element.Path
        assertEquals(Color.Black, path.strokeColor)
        assertEquals(8f, path.strokeWidth)
        assertEquals(1f, path.alpha)
        assertEquals(listOf(Offset(1f, 2f), Offset(3.5f, 4.25f)), path.samples.map { it.position })
        assertEquals(listOf(8f, 8f), path.samples.map { it.width })
    }

    @Test
    fun readsV1BareArrayWithFallbackBackground() {
        val payload = decodeDoodlePayload(v1BareArray, fallbackBgColor = Color.Red)

        assertEquals(Color.Red, payload.bgColor)
        val path = payload.elements.single() as Element.Path
        assertEquals(listOf(Offset(1f, 2f), Offset(3.5f, 4.25f)), path.samples.map { it.position })
    }

    @Test
    fun migratedPayloadSurvivesV2RoundTrip() {
        val migrated = decodeDoodlePayload(v1Object, fallbackBgColor = Color.Red)

        val roundTripped = DrawingSerializer.deserialize(DrawingSerializer.serialize(migrated))

        assertEquals(migrated.bgColor, roundTripped.bgColor)
        val original = migrated.elements.single() as Element.Path
        val decoded = roundTripped.elements.single() as Element.Path
        assertEquals(original.samples.map { it.position }, decoded.samples.map { it.position })
        assertEquals(original.strokeColor, decoded.strokeColor)
        assertEquals(original.strokeWidth, decoded.strokeWidth)
    }

    @Test
    fun v2PayloadsPassThroughUntouched() {
        val v2 = DrawingSerializer.serialize(
            PayLoad(
                bgColor = Color.Blue,
                elements = listOf(
                    Element.Path(
                        samples = listOf(Element.PathSample(Offset(9f, 9f), width = 4f)),
                        strokeColor = Color.Green,
                        strokeWidth = 4f,
                        alpha = 0.5f,
                    ),
                ),
            ),
        )

        val decoded = decodeDoodlePayload(v2, fallbackBgColor = Color.Red)

        assertEquals(Color.Blue, decoded.bgColor)
        assertTrue(decoded.elements.single() is Element.Path)
    }
}
