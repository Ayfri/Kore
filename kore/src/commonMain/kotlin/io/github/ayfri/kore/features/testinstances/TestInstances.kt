package io.github.ayfri.kore.features.testinstances

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.arguments.StructureRotation
import io.github.ayfri.kore.features.testinstances.enums.TestType
import io.github.ayfri.kore.generated.arguments.types.DimensionArgument
import io.github.ayfri.kore.generated.arguments.types.TestEnvironmentArgument
import io.github.ayfri.kore.generated.arguments.types.TestInstanceArgument
import io.github.ayfri.kore.generated.arguments.worldgen.types.StructureArgument
import io.github.ayfri.kore.register

/**
 * DSL entry point for creating test instances.
 */
fun DataPack.testInstances(init: TestInstancesBuilder.() -> Unit) {
	TestInstancesBuilder(this).apply(init)
}

/**
 * Builder reference for external use.
 */
val DataPack.testInstancesBuilder get() = TestInstancesBuilder(this)

/**
 * Builder class for creating test instances using DSL syntax.
 */
data class TestInstancesBuilder(private val dataPack: DataPack) {

	/**
	 * Creates a test instance using DSL configuration.
	 *
	 * @param fileName The name of the test instance file
	 * @param init Configuration block for the test instance
	 * @return TestInstanceArgument representing the created test instance
	 */
	fun testInstance(
		fileName: String = "test_instance",
		init: TestInstanceDSLBuilder.() -> Unit
	): TestInstanceArgument {
		val builder = TestInstanceDSLBuilder().apply(init)
		return dataPack.register(dataPack.testInstances, TestInstanceFeature(fileName, builder.build()), TestInstanceArgument.Companion::invoke)
	}
}

/**
 * DSL builder for configuring test instance properties.
 */
class TestInstanceDSLBuilder {
	var dimension: DimensionArgument? = null
	var environment: TestEnvironmentArgument? = null
	var function: String? = null
	var manualOnly: Boolean? = null
	var maxAttempts: Int? = null
	var maxTicks: Int = 100
	var padding: Int? = null
	var required: Boolean? = null
	var requiredSuccesses: Int? = null
	var rotation: StructureRotation? = null
	var setupTicks: Int? = null
	var skyAccess: Boolean? = null
	var structure: StructureArgument? = null
	var type: TestType = TestType.BLOCK_BASED

	fun blockBased() {
		type = TestType.BLOCK_BASED
	}

	fun clockwise90() = rotation(StructureRotation.CLOCKWISE_90)

	fun counterclockwise90() = rotation(StructureRotation.COUNTERCLOCKWISE_90)

	fun environment(env: TestEnvironmentArgument) {
		environment = env
	}

	/** Java Function to execute. */
	fun function(fullyQualifiedName: String) {
		function = fullyQualifiedName
	}

	fun functionBased() {
		type = TestType.FUNCTION
	}

	fun noRotation() = rotation(StructureRotation.NONE)

	fun rotate180() = rotation(StructureRotation.ROT_180)

	fun rotation(rot: StructureRotation) {
		rotation = rot
	}

	fun structure(struct: StructureArgument) {
		structure = struct
	}

	fun type(testType: TestType) {
		type = testType
	}

	internal fun build(): TestInstance {
		requireNotNull(environment) { "Environment must be specified" }
		requireNotNull(structure) { "Structure must be specified" }

		return TestInstance(
			dimension = dimension,
			environment = environment!!,
			function = function,
			manualOnly = manualOnly,
			maxAttempts = maxAttempts,
			maxTicks = maxTicks,
			padding = padding,
			required = required,
			requiredSuccesses = requiredSuccesses,
			rotation = rotation,
			setupTicks = setupTicks,
			skyAccess = skyAccess,
			structure = structure!!,
			type = type
		)
	}
}
