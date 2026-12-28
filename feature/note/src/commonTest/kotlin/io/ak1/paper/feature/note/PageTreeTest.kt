package io.ak1.paper.feature.note

import io.ak1.paper.feature.note.workspace.buildPageTree
import io.ak1.paper.feature.note.workspace.flatten
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pins the document page-tree resolution: root-finding, recursion, cycle
 * guards, and expand/collapse flattening. */
class PageTreeTest {

    // r ─┬─ a ── a1
    //    └─ b
    private val parents = mapOf("a" to "r", "b" to "r", "a1" to "a") // r has no parent
    private val children = mapOf(
        "r" to listOf("a", "b"),
        "a" to listOf("a1"),
        "b" to emptyList(),
        "a1" to emptyList(),
    )
    private val titles = mapOf("r" to "Root", "a" to "A", "b" to "B", "a1" to "A1")

    private suspend fun build(hint: String) = buildPageTree(
        hintNoteId = hint,
        parentOf = { parents[it] },
        childrenOf = { children[it].orEmpty() },
        titleOf = { titles[it].orEmpty() },
    )

    @Test
    fun findsTheRootFromADeepLeaf() = runTest {
        val tree = build("a1")
        assertEquals("r", tree.rootId)
        assertEquals(listOf("a", "b"), tree.children["r"])
        assertEquals(listOf("a1"), tree.children["a"])
        assertEquals("A1", tree.titles["a1"])
    }

    @Test
    fun flattenExpandedYieldsEveryRowWithDepths() = runTest {
        val rows = build("r").flatten(setOf("r", "a", "b", "a1"))
        assertEquals(listOf("r", "a", "a1", "b"), rows.map { it.noteId })
        assertEquals(listOf(0, 1, 2, 1), rows.map { it.depth })
        assertTrue(rows.first { it.noteId == "a" }.hasChildren)
        assertFalse(rows.first { it.noteId == "b" }.hasChildren)
    }

    @Test
    fun collapsingABranchHidesItsChildren() = runTest {
        val rows = build("r").flatten(setOf("r", "b", "a1")) // 'a' collapsed
        assertEquals(listOf("r", "a", "b"), rows.map { it.noteId }) // a1 hidden
    }

    @Test
    fun aParentCycleCannotLoopForever() = runTest {
        val cyclic = mapOf("x" to "y", "y" to "x")
        val tree = buildPageTree("x", { cyclic[it] }, { emptyList() }, { "" })
        assertTrue(tree.rootId == "x" || tree.rootId == "y")
    }

    @Test
    fun aChildCycleIsGuarded() = runTest {
        val cyclic = mapOf("r" to listOf("a"), "a" to listOf("r")) // a points back to r
        val tree = buildPageTree("r", { null }, { cyclic[it].orEmpty() }, { "" })
        assertEquals(listOf("a"), tree.children["r"])
        assertEquals(emptyList(), tree.children["a"]) // r already visited
    }

    @Test
    fun blankTitlesFallBackToUntitled() = runTest {
        val tree = buildPageTree(
            "r",
            parentOf = { null },
            childrenOf = { if (it == "r") listOf("a") else emptyList() },
            titleOf = { "" },
        )
        assertTrue(tree.flatten(setOf("r", "a")).all { it.title == "Untitled" })
    }
}
