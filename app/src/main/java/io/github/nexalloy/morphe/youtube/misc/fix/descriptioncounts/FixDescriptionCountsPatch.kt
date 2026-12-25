package io.github.nexalloy.morphe.youtube.misc.fix.descriptioncounts

import app.morphe.extension.youtube.patches.FixDescriptionCountsPatch
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.patch

internal val fixDescriptionCountsPatch = patch {
    dependsOn(elementProtoParserHookPatch)
    hookElement(FixDescriptionCountsPatch::onElementLoaded)
}
