package com.naryzach.ironlog.ui.figure

/**
 * All built-in movement templates. A movement (key) can have a side view, a front view, or both; exercises refer to
 * the key and the Demo tab offers the views that exist.
 */
object FigureAnimations {
    /** Every drawable variant, in registration order. */
    val variants: List<FigureAnim> = LegAnims.all + PushAnims.all + PullAnims.all + CoreAnims.all + PowerAnims.all + StretchAnims.all

    private val byKey: Map<String, Map<FigureView, FigureAnim>> =
        variants.groupBy { it.key }.mapValues { (_, list) -> list.associateBy { it.view } }

    /** One animation per key: the side view if there is one, otherwise the front view. */
    val all: Map<String, FigureAnim> = byKey.mapValues { (_, m) -> m[FigureView.SIDE] ?: m.values.first() }

    fun get(key: String?): FigureAnim? = key?.let { all[it] }

    fun get(key: String?, view: FigureView): FigureAnim? = key?.let { byKey[it]?.get(view) }

    /** The views this movement can be shown from, side first. */
    fun views(key: String?): List<FigureView> =
        key?.let { byKey[it]?.keys?.sortedBy { v -> v.ordinal } }.orEmpty()

    fun isStretchAnimation(key: String?): Boolean =
        key != null && StretchAnims.keys.contains(key)
}
