package io.github.nexalloy.morphe

import org.luckypray.dexkit.DexKitBridge
import java.util.Collections
import java.util.IdentityHashMap

/**
 * All accessors share the same matches and lazily captured operands per bridge.
 * Two bridges opening the same APK still have separate results.
 * Fingerprint conditions must remain stable while that bridge is open.
 */
internal class FingerprintMatchCache(private val capacity: Int = 512) {
    init {
        require(capacity >= 0)
    }

    private class Key(val fingerprint: Fingerprint) {
        override fun equals(other: Any?) = other is Key && fingerprint === other.fingerprint
        override fun hashCode() = System.identityHashCode(fingerprint)
    }

    private class Matches(private val capacity: Int) :
        LinkedHashMap<Key, List<Match>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, List<Match>>) =
            size > capacity
    }

    private val bridges = IdentityHashMap<DexKitBridge, Matches>()

    fun getOrMatch(
        bridge: DexKitBridge,
        fingerprint: Fingerprint,
        findMatches: () -> List<Match>,
    ): List<Match> {
        if (capacity == 0) return findMatches()

        val matches = synchronized(bridges) {
            // Also discard bridges released by DexKitCacheBridge's idle timeout.
            bridges.keys.removeAll { !it.isValid }
            check(bridge.isValid) { "DexKitBridge is closed" }
            bridges.getOrPut(bridge) { Matches(capacity) }
        }

        // Reentrant for parent fingerprints; different bridges match independently.
        return synchronized(matches) {
            check(bridge.isValid) { "DexKitBridge is closed" }
            val key = Key(fingerprint)
            matches[key] ?: Collections.unmodifiableList(ArrayList(findMatches())).also {
                matches[key] = it
            }
        }
    }

    fun clearClosedBridges() {
        synchronized(bridges) {
            bridges.keys.removeAll { !it.isValid }
        }
    }

    companion object {
        val shared = FingerprintMatchCache()
    }
}
