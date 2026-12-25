package io.github.nexalloy

import io.github.nexalloy.morphe.FingerprintMatchCache
import io.github.nexalloy.morphe.ResourceFinder
import io.github.nexalloy.morphe.resourceMappings
import org.luckypray.dexkit.DexKitBridge
import java.io.Closeable

class ApkContext(apkPath: String) : Closeable {
    val dexkit: DexKitBridge
    private val resources = JadxResourceReader(apkPath)

    // Keep the leading numeric part: "12.45.1-prod.01", "17.76.14.sa.arm64", "2026.11.09.1.Release".
    val appVersion = AppVersion(Regex("""\d+(\.\d+)*""").find(resources.versionName)!!.value)

    init {
        dexkit = setupDexKit(apkPath)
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
        jadxResourceReader.set(resources)
    }

    override fun close() {
        try {
            dexkit.close()
        } finally {
            FingerprintMatchCache.shared.clearClosedBridges()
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
}
