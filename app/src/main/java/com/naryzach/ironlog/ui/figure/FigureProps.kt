package com.naryzach.ironlog.ui.figure

import kotlin.math.sqrt

/** Scenery and equipment drawn with the figure. */
sealed interface Prop {
    fun draw(j: Joints, out: MutableList<Prim>)

    /** A barbell plate seen end-on, centred on the hands (side view of a barbell). */
    data class PlateAtHands(val r: Float = 5.2f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val c = Pt((j.wristL.x + j.wristR.x) / 2, (j.wristL.y + j.wristR.y) / 2)
            out.add(Prim.Dot(c, r, Role.PROP))
            out.add(Prim.Dot(c, r * 0.28f, Role.PROP_SOFT))
        }
    }

    enum class Anchor { SHOULDER, PELVIS, NECK, HEAD }

    /** A plate end-on at a fixed offset from a body point (a bar across the back or shoulders in side view). */
    data class PlateAt(val anchor: Anchor, val dx: Float, val dy: Float, val r: Float = 5.2f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val base = when (anchor) {
                Anchor.SHOULDER -> j.shoulderL; Anchor.PELVIS -> j.pelvis; Anchor.NECK -> j.neck; Anchor.HEAD -> j.head
            }
            val c = Pt(base.x + dx, base.y + dy)
            out.add(Prim.Dot(c, r, Role.PROP))
            out.add(Prim.Dot(c, r * 0.28f, Role.PROP_SOFT))
        }
    }

    /** Dumbbells: a short bar in front view, an end-on hex in side view. */
    data class Dumbbells(val front: Boolean = false) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            for (w in listOf(j.wristR, j.wristL)) {
                if (front) {
                    out.add(Prim.Seg(Pt(w.x - 3.4f, w.y), Pt(w.x + 3.4f, w.y), 4.4f, Role.PROP))
                } else {
                    out.add(Prim.Dot(w, 3.9f, Role.PROP))
                    out.add(Prim.Dot(w, 1.1f, Role.PROP_SOFT))
                }
            }
        }
    }

    /** One dumbbell held in a single hand (the left one, or the right with [right]) for single-arm movements. */
    data class Dumbbell(val front: Boolean = false, val right: Boolean = false) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val w = if (right) j.wristR else j.wristL
            if (front) out.add(Prim.Seg(Pt(w.x - 3.4f, w.y), Pt(w.x + 3.4f, w.y), 4.4f, Role.PROP))
            else { out.add(Prim.Dot(w, 3.9f, Role.PROP)); out.add(Prim.Dot(w, 1.1f, Role.PROP_SOFT)) }
        }
    }

    data object Kettlebell : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val c = Pt(j.wristL.x + 1.5f, j.wristL.y + 3.5f)
            out.add(Prim.Dot(j.wristL, 3.2f, Role.PROP, filled = false, stroke = 1.6f))
            out.add(Prim.Dot(c, 5.4f, Role.PROP))
        }
    }

    /** A kettlebell hanging below the hands (front view or racked), handle at the wrist, bell below. */
    data class KettlebellHeld(val bellBelow: Float = 4.2f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val w = Pt((j.wristL.x + j.wristR.x) / 2, (j.wristL.y + j.wristR.y) / 2)
            out.add(Prim.Dot(w, 3.0f, Role.PROP, filled = false, stroke = 1.5f))
            out.add(Prim.Dot(Pt(w.x, w.y + bellBelow), 5f, Role.PROP))
        }
    }

    /** A dumbbell held upright by its top end against the chest (goblet), centred between the hands. */
    data class GobletBell(val length: Float = 11f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val m = Pt((j.wristL.x + j.wristR.x) / 2, (j.wristL.y + j.wristR.y) / 2)
            val top = m.y - 1f
            val bottom = top + length
            out.add(Prim.Seg(Pt(m.x, top), Pt(m.x, bottom), 1.8f, Role.PROP))           // handle
            out.add(Prim.Seg(Pt(m.x - 3f, top + 1f), Pt(m.x + 3f, top + 1f), 4.2f, Role.PROP))     // top head
            out.add(Prim.Seg(Pt(m.x - 3f, bottom - 1f), Pt(m.x + 3f, bottom - 1f), 4.2f, Role.PROP)) // bottom head
        }
    }

    /** Machine knee pads for seated hip abduction / adduction (front view): on the outside or inside of each knee. */
    data class KneePads(val outside: Boolean) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val off = if (outside) 5.2f else -5.2f
            out.add(Prim.Seg(Pt(j.kneeL.x - off, j.kneeL.y - 7f), Pt(j.kneeL.x - off, j.kneeL.y + 7f), 3.4f, Role.PROP))
            out.add(Prim.Seg(Pt(j.kneeR.x + off, j.kneeR.y - 7f), Pt(j.kneeR.x + off, j.kneeR.y + 7f), 3.4f, Role.PROP))
        }
    }

    /** A medicine ball / sandbag held between the hands. */
    data class Ball(val r: Float = 5.6f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val c = Pt((j.wristL.x + j.wristR.x) / 2, (j.wristL.y + j.wristR.y) / 2)
            out.add(Prim.Dot(c, r, Role.PROP))
            out.add(Prim.Dot(c, r * 0.55f, Role.PROP_SOFT, filled = false, stroke = 0.9f))
        }
    }

    enum class BarAnchor { HANDS, SHOULDERS, HIPS }

    /**
     * A barbell seen from the front: a bar along the line of the hands (or across the shoulders / hips) with a plate
     * on each end. [ext] is how far the bar sticks out past the hands.
     */
    data class BarFront(val anchor: BarAnchor = BarAnchor.HANDS, val ext: Float = 13f, val plate: Float = 11f) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val (a, b) = when (anchor) {
                BarAnchor.HANDS -> j.wristL to j.wristR
                BarAnchor.SHOULDERS -> j.shoulderL to j.shoulderR
                BarAnchor.HIPS -> j.hipL to j.hipR
            }
            var dx = b.x - a.x; var dy = b.y - a.y
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            dx /= len; dy /= len
            val left = Pt(a.x - dx * ext, a.y - dy * ext)
            val right = Pt(b.x + dx * ext, b.y + dy * ext)
            out.add(Prim.Seg(left, right, 1.7f, Role.PROP))
            // plates: perpendicular to the bar
            for ((end, sign) in listOf(left to -1f, right to 1f)) {
                val inner = Pt(end.x - dx * sign * 1.6f, end.y - dy * sign * 1.6f)
                for (c in listOf(end, inner)) {
                    out.add(Prim.Seg(Pt(c.x + dy * plate / 2, c.y - dx * plate / 2), Pt(c.x - dy * plate / 2, c.y + dx * plate / 2), 2.1f, Role.PROP))
                }
            }
        }
    }

    /** A straight bar between the hands (pull-up / pulldown / row bars) with an optional cable up to a pulley. */
    data class HandBar(val ext: Float = 3f, val cableTo: Pt? = null) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            var dx = j.wristR.x - j.wristL.x; var dy = j.wristR.y - j.wristL.y
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            dx /= len; dy /= len
            out.add(Prim.Seg(Pt(j.wristL.x - dx * ext, j.wristL.y - dy * ext), Pt(j.wristR.x + dx * ext, j.wristR.y + dy * ext), 2f, Role.PROP))
            if (cableTo != null) {
                val m = Pt((j.wristL.x + j.wristR.x) / 2, (j.wristL.y + j.wristR.y) / 2)
                out.add(Prim.Seg(m, cableTo, 0.9f, Role.PROP))
                out.add(Prim.Dot(cableTo, 1.8f, Role.PROP))
            }
        }
    }

    /** Fixed scenery line (bench, bar, seat, wall...). */
    data class Line(val a: Pt, val b: Pt, val width: Float = 3f, val role: Role = Role.PROP_SOFT) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) { out.add(Prim.Seg(a, b, width, role)) }
    }

    data class Circle(val c: Pt, val r: Float, val role: Role = Role.PROP_SOFT, val filled: Boolean = true) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) { out.add(Prim.Dot(c, r, role, filled)) }
    }

    /** A filled box (plyo box, step, platform). */
    data class Box(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val role: Role = Role.PROP_SOFT) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            out.add(Prim.Poly(listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1)), role))
        }
    }

    /** A thin cable from the hands to a fixed pulley. */
    data class Cable(val anchorL: Pt, val anchorR: Pt? = null) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            out.add(Prim.Seg(j.wristL, anchorL, 0.9f, Role.PROP))
            out.add(Prim.Dot(anchorL, 1.8f, Role.PROP))
            if (anchorR != null) {
                out.add(Prim.Seg(j.wristR, anchorR, 0.9f, Role.PROP))
                out.add(Prim.Dot(anchorR, 1.8f, Role.PROP))
            }
        }
    }

    /** A cable from a fixed pulley to one foot (kickbacks, cable leg work). */
    data class CableToFoot(val anchor: Pt) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            out.add(Prim.Seg(j.ankleR, anchor, 0.9f, Role.PROP))
            out.add(Prim.Dot(anchor, 1.8f, Role.PROP))
        }
    }

    /** A pad / platform across the lower leg or feet, perpendicular to the leg, following the pose. */
    data class PadAtAnkle(val length: Float = 12f, val along: Float = 3f, val width: Float = 3.2f, val role: Role = Role.PROP) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            val dx = j.ankleL.x - j.kneeL.x; val dy = j.ankleL.y - j.kneeL.y
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val ux = dx / len; val uy = dy / len
            val c = Pt(j.ankleL.x + ux * along, j.ankleL.y + uy * along)
            out.add(Prim.Seg(Pt(c.x - uy * length / 2, c.y + ux * length / 2), Pt(c.x + uy * length / 2, c.y - ux * length / 2), width, role))
        }
    }

    /** A stretch band between a fixed point and the hands. */
    data class Band(val anchor: Pt) : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            out.add(Prim.Seg(j.wristL, anchor, 1.3f, Role.ACCENT))
        }
    }

    /** A stretch band held between both hands (pull-aparts, face pulls): a line from hand to hand. */
    data object BandBetweenHands : Prop {
        override fun draw(j: Joints, out: MutableList<Prim>) {
            out.add(Prim.Seg(j.wristL, j.wristR, 1.3f, Role.ACCENT))
        }
    }
}
