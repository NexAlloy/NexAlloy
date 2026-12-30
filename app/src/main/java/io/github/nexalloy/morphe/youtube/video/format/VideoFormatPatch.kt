package io.github.nexalloy.morphe.youtube.video.format

import app.morphe.extension.shared.patches.VideoFormat.FormatInterface
import app.morphe.extension.youtube.patches.captions.CaptionOriginalLanguage
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.patch
import java.lang.reflect.Field

private lateinit var width: Field
private lateinit var height: Field
private lateinit var mimeType: Field
private lateinit var itag: Field

private lateinit var audio: Field
private lateinit var audioId: Field
private lateinit var dubbed: Field

internal fun PatchExecutor.installCaptionAudioFields() {
    audio = ::captionFormatAudio.field
    audioId = ::captionFormatAudioId.field
    dubbed = ::captionFormatDubbed.field
}

internal class FormatProxy(private val format: Any) : FormatInterface, CaptionOriginalLanguage.Format {
    override fun patch_getCaptionAudioTrackId() = audio.get(format)?.let { audioId.get(it) as String? }
    override fun patch_isCaptionAudioAutoDubbed() = audio.get(format)?.let(dubbed::getBoolean) ?: false
    override fun patch_getWidth() = width.getInt(format)
    override fun patch_getHeight() = height.getInt(format)
    override fun patch_getMimeType() = mimeType.get(format) as String?
    override fun patch_getItag() = itag.getInt(format)
}

private val adaptiveFormatHooks = mutableListOf<(String, List<FormatInterface>) -> Unit>()
internal fun hookAdaptiveFormat(hook: (String, List<FormatInterface>) -> Unit) { adaptiveFormatHooks += hook }

internal val videoFormatPatch = patch {
    width = ::formatWidthField.field
    height = ::formatHeightField.field
    mimeType = ::formatMimeTypeField.field
    itag = ::formatItagField.field
    val videoId = ::streamingVideoIdField.field
    val formats = ::adaptiveFormatsField.field
    VideoStreamingDataConstructorFingerprint.hookMethod {
        after {
            // These callbacks observe formats; construction does not change the source proto list.
            val id = videoId.get(it.thisObject) as String?
            val adaptive = formats.get(it.args[0]) as List<*>
            if (!id.isNullOrEmpty() && id != "zzzzzzzzzzz" && adaptive.isNotEmpty()) {
                val proxies = adaptive.map { format -> FormatProxy(format!!) }
                adaptiveFormatHooks.forEach { hook -> hook(id, proxies) }
            }
        }
    }
}
