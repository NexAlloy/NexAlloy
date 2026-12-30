package app.morphe.extension.youtube.patches.captions

/** Access the extension's package-private playback state without copying its selection and translation logic. */
internal object CaptionRuntime {
    fun visibility(manager: PreferredCaptionLanguagePatch.SubtitleManagerInterface) =
        PreferredCaptionLanguagePatch.manualVisibility(manager)

    fun scope(shorts: Boolean?): Any = when (shorts) {
        true -> AutoCaptionsPatch.CaptionScope.SHORTS
        false -> AutoCaptionsPatch.CaptionScope.REGULAR
        null -> AutoCaptionsPatch.CaptionScope.UNKNOWN
    }
}
