# Doodle payload storage format

New doodles are stored in the **drawbox 2.x** `DrawingSerializer` JSON format
(hex colors, `samples` arrays). Historical `Doodle.rawText` rows were written
by Gson reflection over **drawbox 1.0.3** types (`io.ak1.drawbox.
DrawBoxPayLoad` / `PathWrapper`) and must stay readable forever — existing
installs have these strings in their DB. `feature:note`'s
`LegacyDoodlePayload.decodeDoodlePayload` converts both legacy shapes below
into 2.x `PayLoad`s on load; `LegacyDoodlePayloadTest` pins the formats and
round-trips the conversion through the real 2.x serializer.

## Current format — `DrawBoxPayLoad` object

```json
{
  "bgColor": -4294967296,
  "path": [
    {
      "points": [
        { "packedValue": 4575657222482165760 },
        { "packedValue": 4638707617274265600 }
      ],
      "strokeWidth": 8.0,
      "strokeColor": -72057594037927936,
      "alpha": 1.0
    }
  ]
}
```

## Legacy format — bare `PathWrapper` array

Written by old app versions; `DoodleScreen` falls back to it when the object
shape fails to parse:

```json
[ { "points": [...], "strokeWidth": 8.0, "strokeColor": ..., "alpha": 1.0 } ]
```

## Field encodings (all artifacts of Gson field reflection)

| Field | Kotlin type | Stored as |
|---|---|---|
| `bgColor`, `strokeColor` | `androidx.compose.ui.graphics.Color` (inline) | packed sRGB `ULong`, printed as **signed** decimal long (e.g. `Color.White` → `-4294967296` = `0xFFFFFFFF00000000`) |
| `points[n]` | `Offset` (inline, boxed inside the list) | object `{"packedValue": <long>}` — x/y float bits packed `(x << 32) \| y` (e.g. `Offset(1f, 2f)` → `0x3F800000_40000000` = `4575657222482165760`) |
| `points` | `SnapshotStateList<Offset>` | plain JSON array (Gson's collection adapter) |
| `strokeWidth`, `alpha` | `Float` | JSON number |

A kotlinx.serialization reader needs custom serializers for the Color-as-
signed-long and Offset-as-`{"packedValue"}` encodings; names and numeric
representations must match exactly.