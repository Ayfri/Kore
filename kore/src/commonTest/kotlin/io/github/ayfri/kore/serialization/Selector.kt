package io.github.ayfri.kore.serialization

import io.github.ayfri.kore.arguments.enums.Gamemode
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrDouble
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrDoubleEnd
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrIntEnd
import io.github.ayfri.kore.arguments.scores.lessThan
import io.github.ayfri.kore.arguments.scores.score
import io.github.ayfri.kore.arguments.selector.*
import io.github.ayfri.kore.arguments.types.literals.*
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.features.predicates.conditions.entityProperties
import io.github.ayfri.kore.features.predicates.predicate
import io.github.ayfri.kore.features.predicates.sub.block
import io.github.ayfri.kore.features.predicates.sub.steppingOn
import io.github.ayfri.kore.generated.Advancements
import io.github.ayfri.kore.generated.Blocks
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.Tags
import io.github.ayfri.kore.utils.nbt
import io.github.ayfri.kore.utils.set
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

fun selectorTests() = dataPack("selector_tests") {
	selector(SelectorType.ALL_ENTITIES) assertsIs "@e"

	allEntities() assertsIs "@e"
	allPlayers() assertsIs "@a"
	randomPlayer() assertsIs "@r"
	nearestEntity() assertsIs "@n"
	nearestPlayer() assertsIs "@p"
	self() assertsIs "@s"

	player("foo") assertsIs "@a[limit=1,name=foo]"

	allEntities {
		advancements {
			Advancements.Story.ENCHANT_ITEM {
				this["bar"] = true
			}
		}
	} assertsIs "@e[advancements={minecraft:story/enchant_item={bar=true}}]"

	allEntities {
		distance = rangeOrDoubleEnd(1.5)
	} assertsIs "@e[distance=..1.5]"

	allEntities {
		dx = 1.0
		dy = 2.0
		dz = 3.0
	} assertsIs "@e[dx=1.0,dy=2.0,dz=3.0]"

	allEntities {
		gamemode = !Gamemode.CREATIVE
	} assertsIs "@e[gamemode=!creative]"

	allEntities {
		gamemode = !Gamemode.CREATIVE
		gamemode = !Gamemode.SURVIVAL
	} assertsIs "@e[gamemode=!creative,gamemode=!survival]"

	allEntities {
		level = rangeOrIntEnd(1)
	} assertsIs "@e[level=..1]"

	allEntities {
		limit = 1
	} assertsIs "@e[limit=1]"

	allEntities(true) assertsIs "@e[limit=1]"
	allEntitiesLimitToOne() assertsIs "@e[limit=1]"

	allEntities {
		name = "foo"
	} assertsIs "@e[name=foo]"

	allEntities {
		name = !"foo"
		name = !"bar"
	} assertsIs "@e[name=!foo,name=!bar]"

	allEntities {
		name = "Big \"Steve\""
		name = !"a,b"
	} assertsIs """@e[name="Big \"Steve\"",name=!"a,b"]"""

	Selector.fromString("""@e[name="Big Steve"]""").nbtData.name assertsIs "Big Steve"
	Selector.fromString("""@e[name="Big Steve"]""").toString() assertsIs """@e[name="Big Steve"]"""

	allEntities {
		nbt = nbt {
			this["foo"] = "bar"
		}
	} assertsIs "@e[nbt={foo:bar}]"

	allEntities {
		nbt = !nbt {
			this["foo"] = "bar"
		}
		nbt = !nbt {
			this["baz"] = "qux"
		}
	} assertsIs "@e[nbt=!{foo:bar},nbt=!{baz:qux}]"

	allEntities {
		predicate = predicate("foo") {
			entityProperties {
				steppingOn {
					block(Blocks.STONE)
				}
			}
		}
	} assertsIs "@e[predicate=selector_tests:foo]"

	allEntities {
		predicate = !predicate("foo") {
			entityProperties {
				steppingOn {
					block(Blocks.STONE)
				}
			}
		}

		predicate = !predicate("bar") {
			entityProperties {
				steppingOn {
					block(Blocks.DIRT)
				}
			}
		}
	} assertsIs "@e[predicate=!selector_tests:foo,predicate=!selector_tests:bar]"

	allEntities {
		scores {
			score("foo", rangeOrInt(1))
			score("bar") greaterThanOrEqualTo 1
			"baz" lessThan 1
		}
	} assertsIs "@e[scores={foo=1,bar=1..,baz=..0}]"

	allEntities {
		sort = Sort.RANDOM
	} assertsIs "@e[sort=random]"

	allEntities {
		tag = "foo"
	} assertsIs "@e[tag=foo]"

	allEntities {
		tag = !"foo"
		tag = !"bar"
	} assertsIs "@e[tag=!foo,tag=!bar]"

	allEntities {
		team = !""
	} assertsIs "@e[team=!]"

	allEntities {
		team = !"test"
		team = !"foo"
	} assertsIs "@e[team=!test,team=!foo]"

	allEntities {
		type = EntityTypes.MARKER
	} assertsIs "@e[type=minecraft:marker]"

	allEntities {
		type = !EntityTypes.MARKER
	} assertsIs "@e[type=!minecraft:marker]"

	allEntities {
		type = !EntityTypes.MARKER
		type = !EntityTypes.PLAYER
	} assertsIs "@e[type=!minecraft:marker,type=!minecraft:player]"

	allEntities {
		type = Tags.EntityType.RAIDERS
	} assertsIs "@e[type=#minecraft:raiders]"

	allEntities {
		type = !Tags.EntityType.RAIDERS
	} assertsIs "@e[type=!#minecraft:raiders]"

	allEntities {
		xRotation = rangeOrDouble(1.5)
		y = 5.0
	} assertsIs "@e[x_rotation=1.5,y=5.0]"
}

fun selectorDeserializationTests() = listOf(
	"@e",
	"@a[limit=1,name=foo]",
	"@e[advancements={minecraft:story/enchant_item={bar=true}}]",
	"@e[advancements={minecraft:story/enchant_item=true,selector_tests:foo=false}]",
	"@e[distance=..1.5]",
	"@e[distance=1..5]",
	"@e[dx=1.0,dy=2.0,dz=3.0]",
	"@e[gamemode=!creative,gamemode=!survival]",
	"@e[level=..1]",
	"@e[level=2..]",
	"@e[limit=1]",
	"@e[name=!foo,name=!bar]",
	"@e[nbt={foo:bar}]",
	"@e[nbt=!{foo:\"a,b\"},nbt=!{baz:qux}]",
	"@e[predicate=!selector_tests:foo,predicate=!selector_tests:bar]",
	"@e[scores={foo=1,bar=1..,baz=..0}]",
	"@e[sort=random]",
	"@e[tag=!foo,tag=!bar]",
	"@e[team=!]",
	"@e[type=!minecraft:marker,type=!minecraft:player]",
	"@e[type=#minecraft:raiders]",
	"@e[x=1.0,y=2.0,z=3.0]",
	"@e[x_rotation=1.5,y_rotation=..1.5]",
).forEach { Selector.fromString(it).toString() assertsIs it }

class SelectorSerializationTests : FunSpec({
	test("selector") {
		selectorTests()
	}

	test("selector deserialization") {
		selectorDeserializationTests()
	}

	test("selector options are equal when their type, value and inversion match") {
		(StringOption("foo") == StringOption("foo")) assertsIs true
		(StringOption("foo").hashCode() == StringOption("foo").hashCode()) assertsIs true
		(StringOption("!foo") == StringOption("foo", invert = true)) assertsIs true
		(StringOption("foo") == StringOption("foo", invert = true)) assertsIs false
		(GamemodeOption(Gamemode.CREATIVE) == GamemodeOption(Gamemode.CREATIVE)) assertsIs true
		(GamemodeOption(Gamemode.CREATIVE) == GamemodeOption(Gamemode.SURVIVAL)) assertsIs false
		(Selector.fromString("@e[tag=!foo,type=#minecraft:raiders]") == Selector.fromString("@e[tag=!foo,type=#minecraft:raiders]")) assertsIs true
	}

	test("selector arguments render sorted by name, empty when unset") {
		SelectorArguments().asString() assertsIs ""
		SelectorArguments(z = 3.0, limit = 1, sort = Sort.NEAREST).asString() assertsIs "limit=1,sort=nearest,z=3.0"
	}

	test("round doubles keep their decimals and ranges drop them on every platform") {
		SelectorArguments(dx = 1.0, dy = -2.0, dz = 0.0, x = 100.0, y = 64.0, z = -3.0).asString() shouldBe
			"dx=1.0,dy=-2.0,dz=0.0,x=100.0,y=64.0,z=-3.0"
		SelectorArguments(xRotation = rangeOrDouble(5.0), yRotation = rangeOrDouble(1.0, 10.0)).asString() shouldBe
			"x_rotation=5.0,y_rotation=1..10"
		SelectorArguments(distance = rangeOrDouble(1.0, 10.0)).asString() shouldBe "distance=1..10"
		SelectorArguments(distance = rangeOrDouble(5.0)).asString() shouldBe "distance=5.0"
		allEntities { dx = 1.0 }.asString() shouldBe "@e[dx=1.0]"
	}
})
