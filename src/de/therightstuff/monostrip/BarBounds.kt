package de.therightstuff.monostrip

import java.io.*
import java.util.ArrayDeque
import java.util.regex.*

// Only retain geometry from the two left-hand SystemUI containers.
object BarBounds {
    @JvmRecord data class Edge(val right: Int, val limit: Int)
    @JvmRecord data class Layout(val unlocked: Edge?, val locked: Edge?)
    private data class Parent(val indent: Int, val x: Int, val visible: Boolean)
    private val VIEW = Pattern.compile(
        "^( +)[\\w.$]+\\{\\w+ ([VIG])\\S* \\S+ (\\d+),-?\\d+-(\\d+),-?\\d+ ")
    private val ID = Pattern.compile(" app:id/(\\w+) ")

    @JvmStatic fun read(input: BufferedReader, width: Int): Layout {
        var unlocked: Edge? = null
        var locked: Edge? = null
        val parents = ArrayDeque<Parent>()
        var lock = false
        var limit = 0
        var start = 0
        var right = 0
        while (true) {
            val line = input.readLine() ?: break
            if (parents.isEmpty() && "app:id/status_bar_start_side_container " !in line &&
                "app:id/keyguard_status_bar_contents " !in line) continue
            val view = VIEW.matcher(line)
            if (!view.find()) continue
            val indent = view.end(1)
            while (parents.isNotEmpty() && parents.peek().indent >= indent) parents.pop()
            val id = ID.matcher(line)
            val name = if (id.find()) id.group(1) else ""
            val x = view.group(3).toInt()
            val end = view.group(4).toInt()
            var visible = view.group(2) == "V" && " alpha=0.0 " !in line
            if (name == "status_bar_start_side_container" || name == "keyguard_status_bar_contents") {
                parents.clear()
                if (end <= x || end > width || !visible) continue
                lock = name == "keyguard_status_bar_contents"
                limit = end
                start = x
                right = x
                parents.push(Parent(indent, x, true))
                continue
            }
            val parent = parents.peek() ?: continue
            visible = visible && parent.visible
            parents.push(Parent(indent, parent.x + x, visible))
            if (!lock && name == "status_bar_start_side_content") {
                start = parent.x + x
                right = start
            }
            val label = if (lock) name == "keyguard_carrier_text" || name == "keyguard_status_bar_clock"
                        else name == "clock" || name == "operator_name"
            if (!label) continue
            if (visible && end > x) right = maxOf(right, parent.x + end)
            if (right > limit || start >= limit) continue
            // A hidden clock frees its slot. Missing hierarchy data is unknown, not hidden.
            if (lock) locked = Edge(right, limit)
            else if (name == "clock") unlocked = Edge(right, limit)
        }
        return Layout(unlocked, locked)
    }
}
