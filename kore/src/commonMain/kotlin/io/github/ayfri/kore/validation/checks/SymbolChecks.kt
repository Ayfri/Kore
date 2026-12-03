package io.github.ayfri.kore.validation.checks

import io.github.ayfri.kore.validation.Diagnostic
import io.github.ayfri.kore.validation.DiagnosticLocation
import io.github.ayfri.kore.validation.PackCheck
import io.github.ayfri.kore.validation.PackIndex
import io.github.ayfri.kore.validation.ResourceKinds
import io.github.ayfri.kore.validation.Severity
import io.github.ayfri.kore.validation.utils.ResourceScanner
import io.github.ayfri.kore.validation.utils.Symbol
import io.github.ayfri.kore.validation.utils.SymbolKind
import io.github.ayfri.kore.validation.utils.SymbolScanner
import io.github.ayfri.kore.validation.utils.didYouMean

/**
 * A scoreboard objective, a team or a bossbar the commands use and the pack never creates, which makes the command fail without
 * a word in a function. Each one is reported at its first use. Storages need no declaration and aren't checked. What the functions
 * of the known packs create counts as declared.
 *
 * Nothing is reported for a kind the pack never creates at all, nor for one it creates with a name coming from a macro variable,
 * nor for removing a symbol. A name prefixed with an external namespace (`bs.` or `bs_`), an objective or a team prefixed with a
 * namespace the pack references without owning it (`core.` next to `function core:load`) and a bossbar outside the namespaces of
 * the pack are left alone.
 *
 * ```
 * scoreboard.objectives.add("kills")
 * scoreboard.players.add(self(), "kils", 1) // reported, did you mean `kills`?
 * ```
 *
 * Docs: https://kore.ayfri.com/docs/guides/validation
 */
data object UndeclaredSymbolCheck : PackCheck {
	override val defaultSeverity = Severity.WARNING
	override val id = "undeclared-symbol"

	override fun check(index: PackIndex): List<Diagnostic> {
		val inFunctions = index.functions.flatMap { function ->
			function.logicalLines.flatMap { line ->
				val location = DiagnosticLocation(function.id, ResourceKinds.FUNCTION, line.number)
				SymbolScanner.symbols(line.text).map { it to location }
			}
		}
		val inResources = index.resources.flatMap { resource ->
			val location = DiagnosticLocation(resource.id, resource.kind)
			ResourceScanner.commands(resource).flatMap(SymbolScanner::symbols).map { it to location }
		}
		val symbols = inFunctions + inResources
		val inOtherPacks = index.otherFunctions.flatMap { function -> function.logicalLines.flatMap { SymbolScanner.symbols(it.text) } }

		val declarations = (symbols.map { it.first } + inOtherPacks).filter(Symbol::isDeclaration).groupBy(Symbol::kind)
		/* A kind without any declaration comes from another pack or from commands run by hand, a macro one can be any name. */
		val declared = declarations.filterValues { kind -> kind.none { it.name == null } }
			.mapValues { (_, kind) -> kind.mapNotNullTo(linkedSetOf()) { it.name } }

		val siblings = index.referencedNamespaces() - index.ownNamespaces

		return symbols.filterNot { it.first.isDeclaration }.distinctBy { it.first }.mapNotNull { (symbol, location) ->
			val name = symbol.name ?: return@mapNotNull null
			val names = declared[symbol.kind] ?: return@mapNotNull null
			if (name in names || index.isExternalSymbol(symbol.kind, name, siblings)) return@mapNotNull null

			val label = symbol.kind.name.lowercase()
			Diagnostic(this, location, "uses the $label `$name`, which the pack never creates${didYouMean(name, names)}")
		}
	}

	/** @param siblings the namespaces of the packs this one works with, whose objectives and teams are named `<namespace>.<name>` */
	private fun PackIndex.isExternalSymbol(kind: SymbolKind, name: String, siblings: Set<String>) =
		if (kind == SymbolKind.BOSSBAR) name.substringBefore(':') !in ownNamespaces
		else name.substringBefore('.', "") in siblings || externalNamespaces.any { name.startsWith("$it.") || name.startsWith("${it}_") }

	/** The namespaces of every id the pack calls, uses or points to from a function tag or an advancement. */
	private fun PackIndex.referencedNamespaces(): Set<String> {
		val inTags = functionTags.flatMap { tag -> tag.entries.map { it.id } }
		val inAdvancements = advancements.flatMap { listOfNotNull(it.parent, it.rewardFunction) + it.rewardLoot + it.rewardRecipes }

		return (references.map { it.id } + inTags + inAdvancements).mapTo(mutableSetOf()) { it.removePrefix("#").substringBefore(':', "minecraft") }
	}
}
