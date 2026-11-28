package io.ak1.paper.feature.note

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.google.gson.GsonBuilder
import io.ak1.drawbox.DrawBoxPayLoad
import io.ak1.drawbox.PathWrapper
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the exact on-disk JSON that DoodleScreen writes into Doodle.rawText via
 * Gson reflection over drawbox 1.0.3 types. The Phase-4 migration to drawbox
 * 2.x / kotlinx.serialization must keep reading BOTH shapes below, or ship a
 * converter — existing installs have these strings in their Room DB.
 *
 * Shape notes (all from Gson field reflection):
 * - Color is an inline class: serialized as its packed sRGB ULong, written as
 *   a SIGNED decimal long ("bgColor"/"strokeColor").
 * - Offset inside List<Offset> is boxed: each point is {"packedValue": <long>}
 *   (x/y floats packed into one long).
 * - PathWrapper.points is a SnapshotStateList, but Gson's collection adapter
 *   handles it as a plain list of elements.
 */
class DoodlePayloadFormatTest {

    private val gson = GsonBuilder().create()

    private fun samplePayload(): DrawBoxPayLoad {
        val path = PathWrapper(
            points = mutableStateListOf(Offset(1f, 2f), Offset(3.5f, 4.25f)),
            strokeWidth = 8f,
            strokeColor = Color.Black,
            alpha = 1f,
        )
        return DrawBoxPayLoad(Color.White, arrayListOf(path))
    }

    @Test
    fun currentFormat_payloadObject() {
        assertEquals(
            """{"bgColor":-4294967296,"path":[{"points":[{"packedValue":4575657222482165760},""" +
                """{"packedValue":4638707617274265600}],"strokeWidth":8.0,""" +
                """"strokeColor":-72057594037927936,"alpha":1.0}]}""",
            gson.toJson(samplePayload()),
        )
    }

    @Test
    fun legacyFormat_barePathList() {
        assertEquals(
            """[{"points":[{"packedValue":4575657222482165760},""" +
                """{"packedValue":4638707617274265600}],"strokeWidth":8.0,""" +
                """"strokeColor":-72057594037927936,"alpha":1.0}]""",
            gson.toJson(samplePayload().path),
        )
    }

    @Test
    fun roundTrip_readsOwnOutput() {
        val json = gson.toJson(samplePayload())
        val decoded = gson.fromJson(json, DrawBoxPayLoad::class.java)
        assertEquals(samplePayload().bgColor, decoded.bgColor)
        assertEquals(samplePayload().path.single().points.toList(), decoded.path.single().points.toList())
    }
}