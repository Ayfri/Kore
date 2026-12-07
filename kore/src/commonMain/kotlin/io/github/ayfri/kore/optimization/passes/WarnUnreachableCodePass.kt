package io.github.ayfri.kore.optimization.passes

import io.github.ayfri.kore.DataPack
import io.github.ayfri.kore.optimization.DataPackPass
import io.github.ayfri.kore.optimization.PassResult

/** Does nothing, the `unreachable-code` validation rule reports the commands after a `return` instead. */
@Deprecated("The `unreachable-code` validation rule replaces it and runs by default, remove the pass.")
data object WarnUnreachableCodePass : DataPackPass {
	override val name = "warn-unreachable-code"

	override fun run(dataPack: DataPack) = PassResult.NONE
}
