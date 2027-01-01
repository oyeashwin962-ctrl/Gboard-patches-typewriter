package dev.jason.gboardpatches.patches.gboard.features.typewriter

import app.morphe.patcher.patch.resourcePatch
import dev.jason.gboardpatches.patches.gboard.features.featureflags.applyFeatureMarker
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

internal const val TYPEWRITER_FEATURE_MARKER = "dev.jason.gboardpatches.feature.typewriter"

internal val gboardTypewriterFeatureMarkerPatch = resourcePatch(
    description = "Mark the Typewriter Effect feature for the shared settings UI filter.",
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    finalize { applyFeatureMarker(TYPEWRITER_FEATURE_MARKER) }
}
