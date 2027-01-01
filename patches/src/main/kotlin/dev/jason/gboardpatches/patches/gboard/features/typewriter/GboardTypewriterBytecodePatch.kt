package dev.jason.gboardpatches.patches.gboard.features.typewriter

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import dev.jason.gboardpatches.patches.gboard.shared.findMutableMethodOrThrow
import dev.jason.gboardpatches.patches.gboard.shared.gboardPatchesExtensionCarrierPatch
import dev.jason.gboardpatches.patches.gboard.shared.isMethodReference
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeAbiCatalog
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallEmitter
import dev.jason.gboardpatches.patches.gboard.shared.runtimeabi.RuntimeCallId
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

/**
 * Typewriter Effect: key-press clack sound plus a typewriter-style key press
 * animation.
 *
 * The hook is a passive observer injected at the very start of
 * InputView.dispatchTouchEvent, the same entry point the Shift+Backspace patch
 * observes. It never consumes or rewrites the event, so key handling and the
 * voice-typing (microphone) UI — including Gboard's purple glow wave
 * animation — are left completely untouched. The runtime additionally ignores
 * touches in the top toolbar strip where the microphone button lives.
 */
internal val gboardTypewriterBytecodePatch = bytecodePatch(
    description = "Observe keyboard touches for the Typewriter Effect key-press sound and animation.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        findMutableMethodOrThrow(
            classType = INPUT_VIEW_CLASS,
            name = DISPATCH_TOUCH_EVENT_NAME,
            returnType = DISPATCH_TOUCH_EVENT_RETURN,
            parameterTypes = listOf(MOTION_EVENT_TYPE),
        ).applyTypewriterTouchObserver()
    }
}

internal fun MutableMethod.applyTypewriterTouchObserver() {
    val abi = RuntimeAbiCatalog.abi(RuntimeCallId.TYPEWRITER_RUNTIME_ON_TOUCH)
    val instructions = implementation?.instructions
        ?: error("No instructions in $definingClass->$name")
    val existing = instructions.count { it.isMethodReference(abi.reference) }
    if (existing > 0) {
        check(existing == 1 && instructions.first().isMethodReference(abi.reference)) {
            "Malformed typewriter touch observer in $definingClass->$name"
        }
        return
    }
    addInstructions(
        0,
        RuntimeCallEmitter.invoke(RuntimeCallId.TYPEWRITER_RUNTIME_ON_TOUCH, "p0, p1"),
    )
}

private const val INPUT_VIEW_CLASS =
    "Lcom/google/android/libraries/inputmethod/inputview/InputView;"
private const val DISPATCH_TOUCH_EVENT_NAME = "dispatchTouchEvent"
private const val MOTION_EVENT_TYPE = "Landroid/view/MotionEvent;"
private const val DISPATCH_TOUCH_EVENT_RETURN = "Z"
