package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import java.util.ArrayDeque
import kotlin.math.sqrt

/**
 * Honeycomb grid layout data model and algorithms for Bubble Shooter.
 * Manages staggered row coordinates, pixel projections, snapping, cluster matching,
 * and ceiling-anchor avalanche detection.
 */
@Immutable
data class BubbleGrid(
    val cells: Map<HexCoord, Bubble> = emptyMap(),
    val colsEven: Int = 8,
    val colsOdd: Int = 7,
    val ceilingRowOffset: Int = 0,
    val bubbleRadius: Float = 42f,
    val arenaWidth: Float = 1080f,
    val arenaHeight: Float = 1920f
) {
    fun maxColsForRow(row: Int): Int = if (row % 2 == 0) colsEven else colsOdd

    fun isValidCoord(coord: HexCoord): Boolean {
        return coord.row >= 0 && coord.col in 0 until maxColsForRow(coord.row)
    }

    fun rowHeight(): Float = bubbleRadius * sqrt(3f)

    fun ceilingY(): Float = bubbleRadius + ceilingRowOffset * rowHeight()

    /**
     * Converts a honeycomb [HexCoord] to its screen-space center in pixels.
     */
    fun getHexCenter(coord: HexCoord): Offset {
        val visualRow = coord.row + ceilingRowOffset
        val y = bubbleRadius + visualRow * rowHeight()
        val x = if (coord.row % 2 == 0) {
            bubbleRadius + coord.col * 2f * bubbleRadius
        } else {
            2f * bubbleRadius + coord.col * 2f * bubbleRadius
        }
        return Offset(x, y)
    }

    /**
     * Finds the closest unoccupied valid honeycomb slot for an incoming bubble at ([x], [y]).
     */
    fun findClosestEmptySlot(x: Float, y: Float, hitBubble: Bubble?): HexCoord {
        val candidateCoords = mutableListOf<HexCoord>()
        val hitCoord = hitBubble?.coord
        if (hitCoord != null) {
            candidateCoords.addAll(hitCoord.getNeighbors())
        } else {
            val effectiveCol = ((x - bubbleRadius) / (bubbleRadius * 2f))
                .toInt()
                .coerceIn(0, colsEven - 1)
            candidateCoords.add(HexCoord(0, effectiveCol))
            candidateCoords.add(HexCoord(0, (effectiveCol - 1).coerceAtLeast(0)))
            candidateCoords.add(HexCoord(0, (effectiveCol + 1).coerceAtMost(colsEven - 1)))
        }

        var bestCoord: HexCoord? = null
        var minDistSq = Float.MAX_VALUE

        for (coord in candidateCoords) {
            if (isValidCoord(coord) && !cells.containsKey(coord)) {
                val center = getHexCenter(coord)
                val dx = x - center.x
                val dy = y - center.y
                val distSq = dx * dx + dy * dy
                if (distSq < minDistSq) {
                    minDistSq = distSq
                    bestCoord = coord
                }
            }
        }

        if (bestCoord != null) return bestCoord

        // Fallback: search nearest empty cell across nearby rows
        val estimatedRow = (((y - bubbleRadius) / rowHeight()) - ceilingRowOffset)
            .toInt()
            .coerceAtLeast(0)
        for (r in (estimatedRow - 1).coerceAtLeast(0)..(estimatedRow + 2)) {
            for (c in 0 until maxColsForRow(r)) {
                val coord = HexCoord(r, c)
                if (!cells.containsKey(coord)) {
                    val center = getHexCenter(coord)
                    val dx = x - center.x
                    val dy = y - center.y
                    val distSq = dx * dx + dy * dy
                    if (distSq < minDistSq) {
                        minDistSq = distSq
                        bestCoord = coord
                    }
                }
            }
        }

        return bestCoord ?: HexCoord(0, ((x - bubbleRadius) / (bubbleRadius * 2f)).toInt().coerceIn(0, colsEven - 1))
    }

    /**
     * BFS flood-fill from [start] to find all connected bubbles matching [targetColor].
     */
    fun findMatchingCluster(start: HexCoord, targetColor: BubbleColor): Set<HexCoord> {
        val visited = mutableSetOf<HexCoord>()
        val queue = ArrayDeque<HexCoord>()

        queue.add(start)
        visited.add(start)

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for (nbr in curr.getNeighbors()) {
                val nbrBubble = cells[nbr]
                if (nbrBubble != null && nbrBubble.color == targetColor && !visited.contains(nbr)) {
                    visited.add(nbr)
                    queue.add(nbr)
                }
            }
        }
        return visited
    }

    /**
     * BFS from the ceiling (row 0) to find all bubbles that are no longer anchored.
     */
    fun findDisconnectedBubbles(): Set<HexCoord> {
        val ceilingBubbles = cells.keys.filter { it.row == 0 }
        val anchored = mutableSetOf<HexCoord>()
        val queue = ArrayDeque<HexCoord>()

        for (c in ceilingBubbles) {
            anchored.add(c)
            queue.add(c)
        }

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for (nbr in curr.getNeighbors()) {
                if (cells.containsKey(nbr) && !anchored.contains(nbr)) {
                    anchored.add(nbr)
                    queue.add(nbr)
                }
            }
        }

        return cells.keys.filter { !anchored.contains(it) }.toSet()
    }

    fun placeBubble(coord: HexCoord, bubble: Bubble): BubbleGrid {
        val updated = cells.toMutableMap()
        updated[coord] = bubble.copy(coord = coord, isActive = false)
        return copy(cells = updated)
    }

    fun removeCoords(coords: Iterable<HexCoord>): BubbleGrid {
        val updated = cells.toMutableMap()
        coords.forEach { updated.remove(it) }
        return copy(cells = updated)
    }

    fun dropCeiling(): BubbleGrid = copy(ceilingRowOffset = ceilingRowOffset + 1)

    fun withGeometry(width: Float, height: Float): BubbleGrid {
        if (width <= 0f || height <= 0f) return this
        return copy(
            arenaWidth = width,
            arenaHeight = height,
            bubbleRadius = width / (colsEven * 2f)
        )
    }

    fun remainingColors(): List<BubbleColor> = cells.values.map { it.color }.distinct()

    fun isEmpty(): Boolean = cells.isEmpty()

    fun hasReachedDangerLine(dangerY: Float): Boolean {
        return cells.keys.any { coord -> getHexCenter(coord).y + bubbleRadius >= dangerY }
    }

    companion object {
        fun generateLevel(
            level: Int,
            colsEven: Int = 8,
            colsOdd: Int = 7,
            bubbleRadius: Float = 42f,
            arenaWidth: Float = 1080f,
            arenaHeight: Float = 1920f
        ): BubbleGrid {
            val cells = mutableMapOf<HexCoord, Bubble>()
            val rows = when {
                level == 1 -> 5
                level == 2 -> 6
                else -> 7
            }
            val colorsPool = when {
                level == 1 -> listOf(
                    BubbleColor.BLUE,
                    BubbleColor.RED,
                    BubbleColor.YELLOW,
                    BubbleColor.GREEN
                )
                level == 2 -> listOf(
                    BubbleColor.BLUE,
                    BubbleColor.RED,
                    BubbleColor.YELLOW,
                    BubbleColor.GREEN,
                    BubbleColor.PURPLE
                )
                else -> listOf(
                    BubbleColor.BLUE,
                    BubbleColor.RED,
                    BubbleColor.YELLOW,
                    BubbleColor.GREEN,
                    BubbleColor.PURPLE,
                    BubbleColor.GOLDEN_STAR
                )
            }

            var nextId = 1L
            for (r in 0 until rows) {
                val cols = if (r % 2 == 0) colsEven else colsOdd
                for (c in 0 until cols) {
                    val clusterFactor = (c / 2 + r / 2 + level - 1) % colorsPool.size
                    val color = colorsPool[clusterFactor]
                    val coord = HexCoord(r, c)
                    cells[coord] = Bubble(
                        id = nextId++,
                        color = color,
                        coord = coord
                    )
                }
            }

            return BubbleGrid(
                cells = cells,
                colsEven = colsEven,
                colsOdd = colsOdd,
                ceilingRowOffset = 0,
                bubbleRadius = bubbleRadius,
                arenaWidth = arenaWidth,
                arenaHeight = arenaHeight
            )
        }
    }
}
