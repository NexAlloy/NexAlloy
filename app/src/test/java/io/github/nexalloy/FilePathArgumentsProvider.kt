package io.github.nexalloy

import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.ArgumentsProvider
import org.junit.jupiter.params.support.ParameterDeclarations
import java.nio.file.Files
import java.nio.file.Paths
import java.util.stream.Stream
import kotlin.io.path.Path
import kotlin.io.path.name

class FilePathArgumentsProvider : ArgumentsProvider {
    override fun provideArguments(
        parameters: ParameterDeclarations,
        context: ExtensionContext
    ): Stream<out Arguments> {
        println(Path(".").toAbsolutePath())
        val projectDir = Paths.get(".") //.toAbsolutePath().normalize()
        val testInputPath = projectDir.resolve("binaries")

        if (!Files.exists(testInputPath)) {
            throw IllegalStateException("APKs folder not found: $testInputPath")
        }

        val onlyApp = System.getProperty("fingerprints.app")
        val paths = Files.walk(testInputPath).use { files ->
            files.filter { path ->
                Files.isRegularFile(path) && path.normalize().none { it.name.startsWith(".") }
            }.toList()
        }.filter { onlyApp == null || FingerprintTestReport.testAppFor(it)?.prefix == onlyApp }
        FingerprintTestReport.start(paths)
        check(onlyApp == null || paths.isNotEmpty()) { "No APKs for $onlyApp in $testInputPath" }
        return paths.stream().map { Arguments.of(it) }
    }
}
