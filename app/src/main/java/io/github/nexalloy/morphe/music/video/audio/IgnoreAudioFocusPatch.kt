/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7298
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.video.audio

import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.shared.misc.audio.focus.ignoreAudioFocusPatch

val ignoreAudioFocusPatch = ignoreAudioFocusPatch(PreferenceScreen.AUDIO)
