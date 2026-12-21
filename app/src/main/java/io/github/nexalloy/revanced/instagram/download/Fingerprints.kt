package io.github.nexalloy.revanced.instagram.download

import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.revanced.instagram.mediaClass
import io.github.nexalloy.revanced.instagram.pandoGetter
import io.github.nexalloy.revanced.instagram.userClass
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

internal const val REEL_ITEM_CLASS = "com.instagram.model.reels.ReelItem"
internal const val VIDEO_URL_CLASS = "com.instagram.model.mediasize.VideoUrlImpl"
internal const val IMAGE_INFO_CLASS = "com.instagram.model.mediasize.ImageInfo"
internal const val EXTENDED_IMAGE_URL_CLASS = "com.instagram.model.mediasize.ExtendedImageUrl"
internal const val IMAGE_URL_CLASS = "com.instagram.common.typedurl.ImageUrl"
internal const val MEDIA_OPTION_CLASS = "com.instagram.feed.media.mediaoption.MediaOption\$Option"
internal const val QUICKSNAP_VM_CLASS = "com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel"
private const val QUICKSNAP_VIEWER_PACKAGE = "com.instagram.quicksnap.viewer.compose"

private const val CONTEXT = "android.content.Context"
private const val STRING = "java.lang.String"
private const val CHAR_SEQUENCE = "java.lang.CharSequence"
private const val DISMISS_LISTENER = "android.content.DialogInterface\$OnDismissListener"
private const val BITMAP = "android.graphics.Bitmap"
private const val FUNCTION1 = "kotlin.jvm.functions.Function1"

private fun DexKitBridge.alwaysMatches(): List<MethodData> =
    findMethod {
        matcher {
            declaredClass(mediaClass())
            name = "<init>"
        }
    }

private fun DexKitBridge.classNamed(name: String): ClassData? =
    findClass { matcher { className(name) } }.firstOrNull()

val videoUrlConstructorFingerprint = findMethodDirect {
    findMethod {
        matcher {
            declaredClass(VIDEO_URL_CLASS)
            name = "<init>"
        }
    }.single()
}

val videoVersionsGetterMethods = findMethodListDirect {
    alwaysMatches() + findMethod {
        matcher {
            paramCount = 0
            returnType = "java.util.List"
            usingEqStrings("video_versions")
        }
    }.ifEmpty { listOf(pandoGetter(mediaClass(), "video_versions", "java.util.List")) }
}

val carouselMediaGetterMethods = findMethodListDirect {
    alwaysMatches() + findMethod {
        matcher {
            paramCount = 0
            returnType = "java.util.List"
            usingEqStrings("carousel_media")
        }
    }.ifEmpty { listOf(pandoGetter(mediaClass(), "carousel_media", "java.util.List")) }
}

val isVideoMethods = findMethodListDirect {
    val media = mediaClass()
    alwaysMatches() + findMethod {
        matcher {
            returnType = "void"
            usingStrings("asl_session_id", "is_video", "is_carousel")
        }
    }.mapNotNull { wrapper ->
        var lastMediaFlag: MethodData? = null
        var picked: MethodData? = null
        for (insn in wrapper.instructions) {
            val invoked = insn.methodRef
            if (invoked != null && invoked.paramCount == 0 && invoked.returnTypeName == "boolean" &&
                invoked.declaredClassName == media
            ) {
                lastMediaFlag = invoked
            } else if (insn.string == "is_video") {
                picked = lastMediaFlag
                break
            }
        }
        picked
    }.distinctBy { it.descriptor }
}

// 460 inlines the static getter, so read the field by its hash like the other media fields.
val mediaImageInfoGetterMethods = findMethodListDirect {
    val media = mediaClass()
    val static = findMethod {
        matcher {
            paramTypes(media)
            returnType = IMAGE_INFO_CLASS
        }
    }
    val instance = findMethod {
        matcher {
            declaredClass(media)
            paramCount = 0
            returnType = IMAGE_INFO_CLASS
        }
    }
    alwaysMatches() + (static + instance).distinctBy { it.descriptor }
        .ifEmpty { listOf(pandoGetter(media, "image_versions2", IMAGE_INFO_CLASS)) }
}

val mediaScreenImageMethods = findMethodListDirect {
    val media = mediaClass()
    alwaysMatches() + listOf(EXTENDED_IMAGE_URL_CLASS, STRING).flatMap { ret ->
        findMethod {
            matcher {
                paramTypes(CONTEXT, media)
                returnType = ret
            }
        }
    }.filter { Modifier.isStatic(it.modifiers) }
}

val userClassAnchorMethods = findMethodListDirect {
    alwaysMatches() + findMethod {
        matcher { usingStrings("username_missing_during_update") }
    }
}

val userUsernameGetterMethods = findMethodListDirect {
    val userClassName = userClass()
    val readsFullName = findMethod {
        matcher {
            declaredClass(userClassName)
            returnType = STRING
            paramCount = 0
            usingNumbers(-265713450, "full_name".hashCode())
        }
    }.map { it.descriptor }.toSet()

    alwaysMatches() + findMethod {
        matcher {
            declaredClass(userClassName)
            returnType = STRING
            paramCount = 0
            usingNumbers(-265713450)
        }
    }.sortedBy { it.descriptor in readsFullName }.ifEmpty { listOf(pandoGetter(userClassName, "username", STRING)) }
}

val mediaAuthorGetterMethods = findMethodListDirect {
    alwaysMatches() + pandoGetter(mediaClass(), "user", userClass())
}

val postMenuCreatorVoidMethods = findMethodListDirect {
    val anchor = alwaysMatches()
    val creator = findClass {
        matcher { usingStrings("MediaOptionsOverflowMenuCreator") }
    }.firstOrNull()?.name ?: return@findMethodListDirect anchor

    anchor + findMethod {
        matcher {
            declaredClass(creator)
            returnType = "void"
        }
    }
}

val postOptionClickMethods = findMethodListDirect {
    alwaysMatches() + findMethod {
        matcher {
            returnType = "void"
            paramTypes(MEDIA_OPTION_CLASS)
        }
    } + findMethod {
        matcher {
            returnType = "void"
            usingEqStrings("clips_action_sheet")
        }
    }.filter { it.paramTypeNames.firstOrNull() == MEDIA_OPTION_CLASS }
}

val postMenuAllowlistMethods = findMethodListDirect {
    val option = "L${MEDIA_OPTION_CLASS.replace('.', '/')};"
    alwaysMatches() + findMethod {
        matcher {
            paramTypes("boolean")
            returnType = "java.util.List"
            addUsingField("$option->REPORT:$option")
            addUsingField("$option->HIDE_OPTIONS:$option")
            addUsingField("$option->GEN_AI_INFO:$option")
        }
    }
}

val reelOptionsListBuilderMethods = findMethodListDirect {
    val option = "L${MEDIA_OPTION_CLASS.replace('.', '/')};"
    alwaysMatches() + findMethod {
        matcher {
            returnType = "java.util.ArrayList"
            addUsingField("$option->PLAYBACK_CONTROLS:$option")
            addUsingField("$option->UNSAVE:$option")
        }
    }
}

private const val STORY_OPTIONS_ANCHOR = "[INTERNAL] Pause Playback"

private fun DexKitBridge.storyOptionsOwners(): List<ClassData> =
    findMethod { matcher { usingStrings(STORY_OPTIONS_ANCHOR) } }
        .mapNotNull { it.declaredClass }
        .distinctBy { it.name }

val storyOptionBuilderMethods = findMethodListDirect {
    alwaysMatches() + storyOptionsOwners().flatMap { owner ->
        owner.methods.filter { m ->
            if (m.isConstructor || m.isStaticInitializer) return@filter false
            when (m.returnTypeName) {
                "$CHAR_SEQUENCE[]" -> true
                "java.util.ArrayList" ->
                    Modifier.isStatic(m.modifiers) && m.paramTypeNames.firstOrNull() == owner.name
                else -> false
            }
        }
    }.distinctBy { it.descriptor }
}

val storyOptionClickMethods = findMethodListDirect {
    val byShape = storyOptionsOwners().flatMap { owner ->
        owner.methods.filter { m ->
            val p = m.paramTypeNames
            m.returnTypeName == "void" && Modifier.isStatic(m.modifiers) && p.size >= 2 &&
                p.first() == DISMISS_LISTENER && p.last() == CHAR_SEQUENCE
        }
    }
    val legacy = findMethod {
        matcher {
            returnType = "void"
            usingStrings(STORY_OPTIONS_ANCHOR)
        }
    }.filter { m -> m.paramTypeNames.any { it == CHAR_SEQUENCE } }
    alwaysMatches() + (byShape + legacy).distinctBy { it.descriptor }
}

val storyOptionIconMethods = findMethodListDirect {
    alwaysMatches() + storyOptionsOwners().flatMap { owner ->
        owner.methods.filter { m ->
            Modifier.isStatic(m.modifiers) && m.returnTypeName == "int" &&
                m.paramTypeNames == listOf(owner.name, CHAR_SEQUENCE)
        }
    }
}

val instantViewerConstructors = findMethodListDirect {
    val media = mediaClass()
    val holdsMedia = HashMap<String, Boolean>()
    fun DexKitBridge.typeHoldsMedia(type: String): Boolean = holdsMedia.getOrPut(type) {
        if (type == media) return@getOrPut true
        if (type.startsWith("java.") || type.startsWith("android") || type.startsWith("kotlin")) {
            return@getOrPut false
        }
        classNamed(type)?.fields?.any { it.typeName == media } == true
    }

    alwaysMatches() + findClass { searchPackages(QUICKSNAP_VIEWER_PACKAGE) }
        .filter { it.name.contains("QuickSnapMediaViewerScreen\$") }
        .flatMap { lambda ->
            lambda.methods.filter { ctor ->
                ctor.isConstructor && ctor.paramTypeNames.any { typeHoldsMedia(it) }
            }
        }
}

val instantLongPressConstructors = findMethodListDirect {
    alwaysMatches() + findClass { searchPackages(QUICKSNAP_VIEWER_PACKAGE) }
        .filter { it.name.contains("handleTapAndLongPress") }
        .filter { c -> c.fields.any { it.typeName == FUNCTION1 } }
        .flatMap { c -> c.methods.filter { it.isConstructor } }
}

val instantCaptureMethods = findMethodListDirect {
    val vm = classNamed(QUICKSNAP_VM_CLASS) ?: return@findMethodListDirect alwaysMatches()
    alwaysMatches() + vm.methods.filter { m ->
        val p = m.paramTypeNames
        Modifier.isStatic(m.modifiers) && p.size >= 3 &&
            p[0] == CONTEXT && p[1] == BITMAP && m.returnTypeName == "java.lang.Object"
    }
}

private const val PANDO_MUSIC_INFO = "com.instagram.api.schemas.ImmutablePandoMusicInfo"
private const val TRACK_DATA = "com.instagram.api.schemas.TrackData"
private const val PANDO_TRACK_DATA = "com.instagram.api.schemas.ImmutablePandoTrackData"

val mediaDashManifestGetterFingerprint = findMethodDirect { pandoGetter(mediaClass(), "video_dash_manifest", STRING) }

val mediaMusicMetadataGetterFingerprint = findMethodDirect { pandoGetter(mediaClass(), "music_metadata", null) }
val mediaClipsMetadataGetterFingerprint = findMethodDirect { pandoGetter(mediaClass(), "clips_metadata", null) }

val musicTrackGetterFingerprint = findMethodDirect { pandoGetter(PANDO_MUSIC_INFO, "music_asset_info", TRACK_DATA) }
val musicConsumptionGetterFingerprint = findMethodDirect { pandoGetter(PANDO_MUSIC_INFO, "music_consumption_info", null) }

// The consumption model was renamed in 457 (MusicConsumptionModel to MusicConsumptionInfoDict), so its
// Pando class is named after whatever the getter returns.
private fun DexKitBridge.pandoMusicConsumption(): String =
    musicConsumptionGetterFingerprint().returnTypeName.let { it.substringBeforeLast('.') + ".ImmutablePando" + it.substringAfterLast('.') }

val trackUrlGetterFingerprint = findMethodDirect { pandoGetter(PANDO_TRACK_DATA, "progressive_download_url", STRING) }
val musicStartGetterFingerprint = findMethodDirect { pandoGetter(pandoMusicConsumption(), "audio_asset_start_time_in_ms", "java.lang.Integer") }
val musicLengthGetterFingerprint = findMethodDirect { pandoGetter(pandoMusicConsumption(), "overlap_duration_in_ms", "java.lang.Integer") }

// Matched by shape: the "ClipsOrganicMoreOptionsHelper_addBottomSheetRowItem" marker string is gone in 457.
val reelMenuRowAdderFingerprint = findMethodDirect {
    findMethod {
        matcher {
            returnType = "void"
            paramTypes(CONTEXT, MEDIA_OPTION_CLASS, null, null, "java.lang.Integer", STRING)
        }
    }.single { !Modifier.isStatic(it.modifiers) }
}

