package io.github.nexalloy

import jadx.api.JadxArgs
import jadx.api.JadxDecompiler
import jadx.api.security.JadxSecurityFlag
import jadx.api.security.impl.JadxSecurity
import jadx.core.dex.nodes.RootNode
import jadx.core.xmlgen.BinaryXMLParser
import jadx.core.xmlgen.ResTableBinaryParser
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Reads the version and resource IDs with jadx's parsers alone. `JadxDecompiler.load()` also builds
 * a class model of every resource, which cost more time than matching the fingerprints.
 */
class JadxResourceReader(private val apkPath: String) {
    // The parsers only need the settings held by the root node, so it is never loaded.
    private val root = RootNode(JadxDecompiler(JadxArgs().apply {
        setInputFile(File(apkPath))
        security = JadxSecurity(JadxSecurityFlag.none())
    }))

    val versionName: String = read("AndroidManifest.xml") { manifest ->
        val xml = BinaryXMLParser(root).parse(manifest).codeStr
        checkNotNull(Regex("""android:versionName="([^"]*)"""").find(xml)) { "No versionName in $apkPath" }
            .groupValues[1]
    }

    /** Parsed on first use: most apps have no fingerprint that looks up a resource. */
    private val ids: Map<Pair<String, String>, Int> by lazy {
        read("resources.arsc") { table ->
            val parser = ResTableBinaryParser(root).apply { decode(table) }
            buildMap {
                parser.resStorage.resources.forEach {
                    putIfAbsent(it.typeName to it.keyName.replace('.', '_'), it.id)
                }
            }
        }
    }

    operator fun get(type: String, name: String): Int =
        ids[type to name] ?: throw NoSuchElementException("No resource $type/$name in $apkPath")

    private fun <T> read(entry: String, block: (InputStream) -> T): T = ZipFile(apkPath).use { zip ->
        val zipEntry = checkNotNull(zip.getEntry(entry)) { "No $entry in $apkPath" }
        zip.getInputStream(zipEntry).buffered().use(block)
    }
}
