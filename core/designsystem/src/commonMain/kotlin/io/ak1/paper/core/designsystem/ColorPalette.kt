package io.ak1.paper.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Material color swatches (10 tones per family), vendored from io.ak1:rang-vikalp
 * (Apache-2.0, same author) so multiplatform modules don't need the Android-focused
 * artifact just for the palette.
 */

private val red = listOf(
    Color(0xFFFFEBEE),
    Color(0xFFFFCDD2),
    Color(0xFFEF9A9A),
    Color(0xFFE57373),
    Color(0xFFEF5350),
    Color(0xFFF44336),
    Color(0xFFE53935),
    Color(0xFFD32F2F),
    Color(0xFFC62828),
    Color(0xFFB71C1C)
)
private val pink = listOf(
    Color(0xFFFCE4EC),
    Color(0xFFF8BBD0),
    Color(0xFFF48FB1),
    Color(0xFFF06292),
    Color(0xFFEC407A),
    Color(0xFFE91E63),
    Color(0xFFD81B60),
    Color(0xFFC2185B),
    Color(0xFFAD1457),
    Color(0xFF880E4F)
)
private val purple = listOf(
    Color(0xFFF3E5F5),
    Color(0xFFE1BEE7),
    Color(0xFFCE93D8),
    Color(0xFFBA68C8),
    Color(0xFFAB47BC),
    Color(0xFF9C27B0),
    Color(0xFF8E24AA),
    Color(0xFF7B1FA2),
    Color(0xFF6A1B9A),
    Color(0xFF4A148C)
)
private val deepPurple = listOf(
    Color(0xFFEDE7F6),
    Color(0xFFD1C4E9),
    Color(0xFFB39DDB),
    Color(0xFF9575CD),
    Color(0xFF7E57C2),
    Color(0xFF673AB7),
    Color(0xFF5E35B1),
    Color(0xFF512DA8),
    Color(0xFF4527A0),
    Color(0xFF311B92)
)
private val indigo = listOf(
    Color(0xFFE8EAF6),
    Color(0xFFC5CAE9),
    Color(0xFF9FA8DA),
    Color(0xFF7986CB),
    Color(0xFF5C6BC0),
    Color(0xFF3F51B5),
    Color(0xFF3949AB),
    Color(0xFF303F9F),
    Color(0xFF283593),
    Color(0xFF1A237E)
)
private val blue = listOf(
    Color(0xFFE3F2FD),
    Color(0xFFBBDEFB),
    Color(0xFF90CAF9),
    Color(0xFF64B5F6),
    Color(0xFF42A5F5),
    Color(0xFF2196F3),
    Color(0xFF1E88E5),
    Color(0xFF1976D2),
    Color(0xFF1565C0),
    Color(0xFF0D47A1)
)
private val lightBlue = listOf(
    Color(0xFFE1F5FE),
    Color(0xFFB3E5FC),
    Color(0xFF81D4FA),
    Color(0xFF4FC3F7),
    Color(0xFF29B6F6),
    Color(0xFF03A9F4),
    Color(0xFF039BE5),
    Color(0xFF0288D1),
    Color(0xFF0277BD),
    Color(0xFF01579B)
)
private val cyan = listOf(
    Color(0xFFE0F7FA),
    Color(0xFFB2EBF2),
    Color(0xFF80DEEA),
    Color(0xFF4DD0E1),
    Color(0xFF26C6DA),
    Color(0xFF00BCD4),
    Color(0xFF00ACC1),
    Color(0xFF0097A7),
    Color(0xFF00838F),
    Color(0xFF006064)
)
private val teal = listOf(
    Color(0xFFE0F2F1),
    Color(0xFFB2DFDB),
    Color(0xFF80CBC4),
    Color(0xFF4DB6AC),
    Color(0xFF26A69A),
    Color(0xFF009688),
    Color(0xFF00897B),
    Color(0xFF00796B),
    Color(0xFF00695C),
    Color(0xFF004D40)
)
private val green = listOf(
    Color(0xFFE8F5E9),
    Color(0xFFC8E6C9),
    Color(0xFFA5D6A7),
    Color(0xFF81C784),
    Color(0xFF66BB6A),
    Color(0xFF4CAF50),
    Color(0xFF43A047),
    Color(0xFF388E3C),
    Color(0xFF2E7D32),
    Color(0xFF1B5E20)
)
private val lightGreen = listOf(
    Color(0xFFF1F8E9),
    Color(0xFFDCEDC8),
    Color(0xFFC5E1A5),
    Color(0xFFAED581),
    Color(0xFF9CCC65),
    Color(0xFF8BC34A),
    Color(0xFF7CB342),
    Color(0xFF689F38),
    Color(0xFF558B2F),
    Color(0xFF33691E)
)
private val lime = listOf(
    Color(0xFFF9FBE7),
    Color(0xFFF0F4C3),
    Color(0xFFE6EE9C),
    Color(0xFFDCE775),
    Color(0xFFD4E157),
    Color(0xFFCDDC39),
    Color(0xFFC0CA33),
    Color(0xFFAFB42B),
    Color(0xFF9E9D24),
    Color(0xFF827717)
)
private val yellow = listOf(
    Color(0xFFFFFDE7),
    Color(0xFFFFF9C4),
    Color(0xFFFFF59D),
    Color(0xFFFFF176),
    Color(0xFFFFEE58),
    Color(0xFFFFEB3B),
    Color(0xFFFDD835),
    Color(0xFFFBC02D),
    Color(0xFFF9A825),
    Color(0xFFF57F17)
)
private val amber = listOf(
    Color(0xFFFFF8E1),
    Color(0xFFFFECB3),
    Color(0xFFFFE082),
    Color(0xFFFFD54F),
    Color(0xFFFFCA28),
    Color(0xFFFFC107),
    Color(0xFFFFB300),
    Color(0xFFFFA000),
    Color(0xFFFF8F00),
    Color(0xFFFF6F00)
)
private val orange = listOf(
    Color(0xFFFFF3E0),
    Color(0xFFFFE0B2),
    Color(0xFFFFCC80),
    Color(0xFFFFB74D),
    Color(0xFFFFA726),
    Color(0xFFFF9800),
    Color(0xFFFB8C00),
    Color(0xFFF57C00),
    Color(0xFFEF6C00),
    Color(0xFFE65100)
)
private val deepOrange = listOf(
    Color(0xFFFBE9E7),
    Color(0xFFFFCCBC),
    Color(0xFFFFAB91),
    Color(0xFFFF8A65),
    Color(0xFFFF7043),
    Color(0xFFFF5722),
    Color(0xFFF4511E),
    Color(0xFFE64A19),
    Color(0xFFD84315),
    Color(0xFFBF360C)
)
private val brown = listOf(
    Color(0xFFEFEBE9),
    Color(0xFFD7CCC8),
    Color(0xFFBCAAA4),
    Color(0xFFA1887F),
    Color(0xFF8D6E63),
    Color(0xFF795548),
    Color(0xFF6D4C41),
    Color(0xFF5D4037),
    Color(0xFF4E342E),
    Color(0xFF3E2723)
)
private val grey = listOf(
    Color(0xFFFAFAFA),
    Color(0xFFF5F5F5),
    Color(0xFFEEEEEE),
    Color(0xFFE0E0E0),
    Color(0xFFBDBDBD),
    Color(0xFF9E9E9E),
    Color(0xFF757575),
    Color(0xFF616161),
    Color(0xFF424242),
    Color(0xFF212121)
)
private val blueGrey = listOf(
    Color(0xFFECEFF1),
    Color(0xFFCFD8DC),
    Color(0xFFB0BEC5),
    Color(0xFF90A4AE),
    Color(0xFF78909C),
    Color(0xFF607D8B),
    Color(0xFF546E7A),
    Color(0xFF455A64),
    Color(0xFF37474F),
    Color(0xFF263238)
)


val colorArray = listOf(
    red,
    pink,
    purple,
    deepPurple,
    indigo,
    blue,
    lightBlue,
    cyan,
    teal,
    green,
    lightGreen,
    lime,
    yellow,
    amber,
    orange,
    deepOrange,
    brown,
    grey,
    blueGrey
)

/**
 * Warm, coral-adjacent accent families for the per-session home accent. Keeps
 * the "random accent each session" character while staying in the warm-paper
 * theme's family (no cold blues/greens clashing with the cream + coral).
 */
val warmAccentColors = listOf(
    deepOrange,
    orange,
    amber,
    red,
)



