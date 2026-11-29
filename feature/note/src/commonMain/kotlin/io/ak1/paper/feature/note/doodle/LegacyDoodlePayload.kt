package io.ak1.paper.feature.note.doodle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.ak1.drawbox.domain.model.DrawingSerializer
import io.ak1.drawbox.domain.model.Element
import io.ak1.drawbox.domain.model.PayLoad
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Reads a stored Doodle.rawText in ANY historical format into a drawbox 2.x
 * [PayLoad]. Existing installs have drawbox 1.x shapes in their DB (written by
 * Gson field reflection — see docs/doodle-payload.md):
 *
 *  - v1 object:     {"bgColor":<signed long>,"path":[<PathWrapper>...]}
 *  - v1 bare array: [<PathWrapper>...]   (oldest installs; no background color)
 *
 * where PathWrapper is {"points":[{"packedValue":<long>}...],"strokeWidth":f,
 * "strokeColor":<signed long>,"alpha":f}. Colors are Compose inline-class
 * packed sRGB ULongs printed as signed decimals; points pack x/y float bits
 * into one long. v2 payloads (written by DrawingSerializer) pass through.
 */
internal fun decodeDoodlePayload(raw: String, fallbackBgColor: Color): PayLoad {
    val root = Json.parseToJsonElement(raw)
    return when {
        root is JsonObject && "elements" in root -> DrawingSerializer.deserialize(raw)
        root is JsonObject -> PayLoad(
            bgColor = colorFromPackedLong(root.getValue("bgColor").jsonPrimitive.long),
            elements = root.getValue("path").jsonArray.map { it.jsonObject.toPathElement() },
        )
        root is JsonArray -> PayLoad(
            bgColor = fallbackBgColor,
            elements = root.map { it.jsonObject.toPathElement() },
        )
        else -> error("Unrecognized doodle payload")
    }
}

private fun JsonObject.toPathElement(): Element.Path {
    val strokeWidth = getValue("strokeWidth").jsonPrimitive.float
    return Element.Path(
        samples = getValue("points").jsonArray.map { point ->
            Element.PathSample(
                position = offsetFromPackedLong(
                    point.jsonObject.getValue("packedValue").jsonPrimitive.long,
                ),
                width = strokeWidth,
            )
        },
        strokeColor = colorFromPackedLong(getValue("strokeColor").jsonPrimitive.long),
        strokeWidth = strokeWidth,
        alpha = getValue("alpha").jsonPrimitive.float,
    )
}

/** Compose Color packs sRGB as ARGB in the upper 32 bits of its ULong value. */
private fun colorFromPackedLong(packed: Long): Color = Color((packed ushr 32).toInt())

/** Offset packs x/y float bits as (x << 32) | y. */
private fun offsetFromPackedLong(packed: Long): Offset = Offset(
    x = Float.fromBits((packed ushr 32).toInt()),
    y = Float.fromBits((packed and 0xFFFFFFFFL).toInt()),
)