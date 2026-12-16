package io.github.nexalloy

import io.github.nexalloy.morphe.FingerprintMatchCache
import io.github.nexalloy.morphe.ResourceFinder
import io.github.nexalloy.morphe.resourceMappings
import jadx.api.JadxArgs
import jadx.api.JadxDecompiler
import jadx.api.security.JadxSecurityFlag
import jadx.api.security.impl.JadxSecurity
import jadx.core.utils.android.AndroidManifestParser
import jadx.core.utils.android.AppAttribute
import org.luckypray.dexkit.DexKitBridge
import java.io.Closeable
import java.io.File
import java.util.EnumSet

class ApkContext(apkPath: String) : Closeable {
    val dexkit: DexKitBridge
    val jadx: JadxDecompiler
    val appVersion: AppVersion

    init {
        dexkit = setupDexKit(apkPath)
        jadx = setupJadx(apkPath)
        appVersion = jadx.getAppVersion()
    }

    companion object {
        val jadxResourceReader = ThreadLocal<JadxResourceReader>()

        init {
            resourceMappings = object : ResourceFinder {
                override operator fun get(type: String, name: String): Int =
                    jadxResourceReader.get()!![type, name]
            }
        }
    }

    fun setupCurrentThread() {
        jadxResourceReader.set(JadxResourceReader(jadx))
    }

    override fun close() {
        try {
            jadx.close()
        } finally {
            try {
                dexkit.close()
            } finally {
                FingerprintMatchCache.shared.clearClosedBridges()
            }
        }
    }

    private fun setupDexKit(apkPath: String): DexKitBridge {
        try {
            System.loadLibrary("dexkit")
        } catch (_: UnsatisfiedLinkError) {
            System.loadLibrary("libdexkit")
        }
        return DexKitBridge.create(apkPath)
    }

    private fun setupJadx(apkPath: String): JadxDecompiler {
        val jadxArgs = JadxArgs().apply {
            setInputFile(File(apkPath))
            security = JadxSecurity(JadxSecurityFlag.none())
        }
        val jadx = JadxDecompiler(jadxArgs)
        jadx.load()
        return jadx
    }

    private fun JadxDecompiler.getAppVersion(): AppVersion {
        val manifest = AndroidManifestParser(
            AndroidManifestParser.getAndroidManifest(resources),
            EnumSet.of(AppAttribute.VERSION_NAME),
            JadxSecurity(JadxSecurityFlag.none())
        )
        // Keep the leading numeric part: "12.45.1-prod.01", "17.76.14.sa.arm64", "2026.11.09.1.Release".
        val versionName = manifest.parse().versionName!!
        return AppVersion(Regex("""\d+(\.\d+)*""").find(versionName)!!.value)
    }
}
