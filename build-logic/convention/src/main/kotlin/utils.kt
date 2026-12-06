import com.google.devtools.ksp.gradle.KspAATask
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import java.security.MessageDigest

/** The tasks reading the common sources of a module: every compilation, KSP run and sources jar. */
fun Task.readsCommonSources() =
	name.startsWith("compileKotlin") || name == "compileCommonMainKotlinMetadata" || name.startsWith("ksp") ||
		name.contains("SourcesJar", ignoreCase = true)

/**
 * Runs the `kore-ksp` processors on the common sources. KSP doesn't register its common metadata output as a source dir, unlike its
 * per-target output, and that folder isn't a tracked task output, so every task reading the common sources waits for the KSP task.
 */
fun Project.koreKsp() {
	val kspTask = "kspCommonMainKotlinMetadata"
	extensions.configure<KotlinMultiplatformExtension> {
		sourceSets.named("commonMain") { kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin")) }
	}
	dependencies.add("kspCommonMainMetadata", dependencies.project(":kore-ksp"))
	tasks.matching { it.name != kspTask && it.readsCommonSources() }.configureEach { dependsOn(kspTask) }
}

/** A package, an annotation, the supertypes closing a constructor or a class-like declaration: the lines a class hierarchy is read from. */
private val declarationLine = Regex("""^\s*(?:package\s|@|\)\s*:)|(?:^|\s)(?:class|interface|object|typealias)\s+[\w`]""")

/**
 * Hashes the declaration lines of [sources] together with the identity of the [processors] reading them, so the result survives any
 * edit of a function or property body. A top-level annotation brings the line it marks along, the signature of an annotated function.
 * It misses a supertype or a parameter wrapped onto a line of its own, and a supertype whose import changes.
 */
fun declarationDigest(sources: Iterable<File>, processors: Iterable<File>): String {
	val digest = MessageDigest.getInstance("SHA-256")
	processors.sortedBy { it.path }.forEach { digest.update("${it.path}:${it.length()}:${it.lastModified()}".toByteArray()) }
	sources.sortedBy { it.path }.parallelStream().map { file ->
		buildString {
			append(file.path)
			var annotated = false
			file.forEachLine { line ->
				if (annotated || declarationLine.containsMatchIn(line)) append(line)
				annotated = line.startsWith("@")
			}
		}
	}.forEachOrdered { digest.update(it.toByteArray()) }
	return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Skips the KSP task [taskName] while [declarationDigest] is unchanged, for processors that read declarations and never a body: KSP
 * rebuilds its analysis session of the whole module for any edited file. When the textual scan misses a change, the code generated
 * from the stale output stops compiling, and `-Pkore.ksp` forces the run.
 */
fun Project.skipKspUntilDeclarationsChange(taskName: String) {
	tasks.withType<KspAATask>().matching { it.name == taskName }.configureEach {
		val digestFile = layout.buildDirectory.file("kspDeclarations/$name.sha256")
		val forced = providers.gradleProperty("kore.ksp").isPresent
		val generated = kspConfig.outputBaseDir.asFileTree
		val processors = kspConfig.processorClasspath
		val sources = (kspConfig.sourceRoots + kspConfig.commonSourceRoots).asFileTree.matching { include("**/*.kt") }

		outputs.file(digestFile).withPropertyName("declarationDigest")
		onlyIf("a declaration changed since its last run") {
			val previous = digestFile.get().asFile
			forced || generated.isEmpty || !previous.exists() || previous.readText() != declarationDigest(sources, processors)
		}
		doLast {
			digestFile.get().asFile.writeText(declarationDigest(sources, processors))
		}
	}
}

/** The name and description a published module writes in its POM, set through the `metadata { }` block of `publish-conventions`. */
interface ModuleMetadata {
	val description: Property<String>
	val name: Property<String>
}
