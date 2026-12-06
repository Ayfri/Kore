package io.github.ayfri.kore

import io.github.ayfri.kore.optimization.Optimization
import io.github.ayfri.kore.validation.Validation

/**
* Global configuration options used when serializing and generating
* datapack content.
*
 * Docs: https://kore.ayfri.com/docs/guides/configuration
*
* @property generateCommentOfGeneratedFunctionCall - Whether each generated function starts with a `# Called by <id>` comment per function calling it
* @property generatedFunctionsFolder - The folder where the generated functions are stored. Defaults to "generated_scopes".
* @property optimization - The whole-pack optimization passes run before writing, disabled by default
* @property prettyPrint - Whether to pretty print generated JSON
* @property prettyPrintIndent - String used for indentation when pretty printing
* @property validation - The checks run over the finished pack before writing, enabled by default
*/
data class Configuration(
	var generateCommentOfGeneratedFunctionCall: Boolean = false,
	var generatedFunctionsFolder: String = DataPack.DEFAULT_GENERATED_FUNCTIONS_FOLDER,
	var optimization: Optimization = Optimization(),
	var prettyPrint: Boolean = false,
	var prettyPrintIndent: String = "\t",
	var validation: Validation = Validation(),
) {
	companion object {
		/** Default configuration instance. */
		val DEFAULT = Configuration()
	}
}
