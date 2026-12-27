package io.github.nexalloy.morphe.shared.layout.theme

import android.graphics.Paint
import android.graphics.drawable.Drawable
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.patch
import java.lang.reflect.Field
import java.lang.reflect.Method

private val colorOverrides = mutableListOf<(Int) -> Int>()
private val drawableColorOverrides = mutableListOf<(Drawable, Int) -> Int>()
private var colorHookInstalled = false

fun lithoColorOverrideHook(override: (Int) -> Int) {
    colorOverrides.add(override)
}

/** Hooks the original color of a Litho background drawable, before the color overrides. */
fun lithoDrawableColorHook(override: (Drawable, Int) -> Int) {
    drawableColorOverrides.add(override)
}

internal fun lithoColorHookPatch(useModernHook: () -> Boolean) = patch {
    // Player controls and seekbar colors share this hook and must apply the overrides only once.
    if (colorHookInstalled) return@patch
    val modern = useModernHook()
    val fingerprint = if (modern) LithoOnBoundsChangeFingerprint else LithoOnBoundsChangeLegacyFingerprint
    val paintField = if (modern) ::lithoPaintField.field else ::lithoPaintLegacyField.field
    // NexAlloy: Morphe runs lithoDrawableColorHook before Litho skips color 0.
    // Paint.setColor runs after that check. LegacyPlayerControlsPatch.getBackgroundColor
    // preserves 0, but a hook that needs to see or replace 0 must run earlier.
    hookBackgroundPaint(fingerprint.method, paintField) { owner, color ->
        val drawable = owner as Drawable
        val originalColor = drawableColorOverrides.fold(color) { current, override ->
            override(drawable, current)
        }
        colorOverrides.fold(originalColor) { current, override -> override(current) }
    }
    colorHookInstalled = true
}

private class PaintScope(
    val owner: Any,
    val paint: Field,
    val transform: (Any, Int) -> Int,
    val topLevelOnly: Boolean
) {
    var settingColor = false
}

private val activePaint = ThreadLocal<PaintScope>()
private var paintHookInstalled = false

// NexAlloy: share one framework hook across Litho and RenderNext. Only the enclosing
// drawing methods need a scope. Unrelated Paint calls can proceed without copying arguments.
internal fun PatchExecutor.hookBackgroundPaint(
    draw: Method,
    paint: Field,
    topLevelOnly: Boolean = false,
    transform: (Any, Int) -> Int
) {
    if (!paintHookInstalled) {
        hook(Paint::class.java.getMethod("setColor", Int::class.javaPrimitiveType)).intercept { chain ->
            val scope = activePaint.get() ?: return@intercept chain.proceed()
            if (scope.settingColor) return@intercept chain.proceed()
            scope.settingColor = scope.topLevelOnly
            try {
                // Borders and drawables can set other paints' colors during the same draw.
                // Field.get ignores the receiver for the static RenderNext paint.
                if (scope.paint.get(scope.owner) !== chain.thisObject) return@intercept chain.proceed()
                val color = chain.getArg(0) as Int
                val replacement = scope.transform(scope.owner, color)
                if (replacement == color) chain.proceed() else chain.proceed(arrayOf(replacement))
            } finally {
                scope.settingColor = false
            }
        }
        paintHookInstalled = true
    }
    hook(draw).intercept { chain ->
        val previous = activePaint.get()
        activePaint.set(PaintScope(chain.thisObject!!, paint, transform, topLevelOnly))
        try {
            chain.proceed()
        } finally {
            if (previous == null) activePaint.remove() else activePaint.set(previous)
        }
    }
}
