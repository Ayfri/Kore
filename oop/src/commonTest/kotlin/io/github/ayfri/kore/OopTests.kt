package io.github.ayfri.kore

import io.github.ayfri.kore.arguments.DisplaySlots
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.colors.BossBarColor
import io.github.ayfri.kore.arguments.colors.Color
import io.github.ayfri.kore.arguments.components.item.customName
import io.github.ayfri.kore.arguments.components.item.damage
import io.github.ayfri.kore.arguments.enums.DataType
import io.github.ayfri.kore.arguments.enums.Gamemode
import io.github.ayfri.kore.arguments.numbers.ranges.rangeOrInt
import io.github.ayfri.kore.arguments.types.literals.uuid
import io.github.ayfri.kore.arguments.types.resources.storage
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.bossbar.registerBossBar
import io.github.ayfri.kore.commands.execute.execute
import io.github.ayfri.kore.commands.say
import io.github.ayfri.kore.data.item.builders.itemStack
import io.github.ayfri.kore.entities.*
import io.github.ayfri.kore.entities.summon.motion
import io.github.ayfri.kore.entities.summon.rotation
import io.github.ayfri.kore.functions.function
import io.github.ayfri.kore.generated.EntityTypes
import io.github.ayfri.kore.generated.Items
import io.github.ayfri.kore.items.summon
import io.github.ayfri.kore.scoreboard.*
import io.github.ayfri.kore.teams.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec

fun oopTests() = dataPack("oop") {
	val teamBar = registerBossBar("team_bar", name) {
		color = BossBarColor.BLUE
		max = 20
	}

	function("give_item") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}
		val item = Items.DIAMOND_SWORD

		player.giveItem(item) assertsIs "give @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] minecraft:diamond_sword 1"
		lines.size assertsIs 1
	}

	function("execute_at") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}
		val item = itemStack(Items.DIAMOND_SWORD)

		player.executeAt {
			run {
				item.summon(textComponent {
					text = "MY ITEM"
					color = Color.RED
					bold = true
				})
			}
		} assertsIs """execute at @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] run summon minecraft:item 0.0 0.0 0.0 {CustomName:{text:"MY ITEM",bold:1b,color:red},CustomNameVisible:1b,Item:{id:"minecraft:diamond_sword"}}"""
		lines.size assertsIs 1
	}

	function("summon_item_entity_components") {
		val item = itemStack(Items.DIAMOND_SWORD) {
			damage(10)
		}
		item.summon() assertsIs """summon minecraft:item 0.0 0.0 0.0 {Item:{id:"minecraft:diamond_sword",components:{damage:10}}}"""
		lines.size assertsIs 1
	}

	function("summon_item_entity_showcase_tags") {
		val item = itemStack(Items.DIAMOND_SWORD) {
			customName(textComponent("Shop", Color.GOLD))
		}
		item.summon {
			showcase = true
			tags = listOf("display")
		} assertsIs """summon minecraft:item 0.0 0.0 0.0 {CustomName:{text:Shop,color:gold},CustomNameVisible:1b,Invulnerable:1b,NoGravity:1b,Tags:[display],Age:-32768s,PickupDelay:32767s,Item:{id:"minecraft:diamond_sword",components:{custom_name:{text:Shop,color:gold}}}}"""
		lines.size assertsIs 1
	}

	function("summon_item_entity_invulnerable_time") {
		itemStack(Items.DIAMOND_SWORD).summon { invulnerableTime = 60 } assertsIs """summon minecraft:item 0.0 0.0 0.0 {invulnerable_time:60,Item:{id:"minecraft:diamond_sword"}}"""
		lines.size assertsIs 1
	}

	function("summon_item_entity_fields") {
		itemStack(Items.DIAMOND_SWORD).summon {
			age = 10
			glowing = true
			health = 5
			motion(0.0, 0.6, 0.0)
			owner = uuid("00000000-0000-0000-0000-000000000001")
			pickupDelay = 20
			rotation(90f, 0f)
			thrower = uuid("00000000-0000-0000-0000-000000000002")
		} assertsIs """summon minecraft:item 0.0 0.0 0.0 {Glowing:1b,Motion:[0.0d,0.6d,0.0d],Rotation:[90.0f,0.0f],Age:10s,Health:5s,Owner:[I;0,0,0,1],PickupDelay:20s,Thrower:[I;0,0,0,2],Item:{id:"minecraft:diamond_sword"}}"""
		lines.size assertsIs 1
	}

	function("item_stack_roundtrip") {
		val item = itemStack(Items.DIAMOND_SWORD)

		item.toItemArgument().asId() assertsIs "minecraft:diamond_sword"
	}

	function("execute_as") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}

		player.executeAs {
			run {
				it.teleportTo(it)
			}
		} assertsIs "execute as @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] run teleport @s @s"
		lines.size assertsIs 1
	}

	function("entity_factory") {
		entity("MobArena", limitToOne = false) {
			team = "red"
		}.teleportTo(0, 64, 0) assertsIs "teleport @e[name=MobArena,team=red] 0.0 64.0 0.0"

		lines.size assertsIs 1
	}

	function("execute_if_score") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}

		execute {
			ifCondition {
				score(player.asSelector(), "deathCount") greaterThanOrEqualTo 2
			}

			run {
				player.joinTeam("red")
			}
		} assertsIs "execute if score @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] deathCount matches 2.. run team join red @e[gamemode=survival,limit=1,name=Ayfri,type=minecraft:player]"
		lines.size assertsIs 1
	}

	function("switch_team") {
		val switcher = player("Switcher") { team = "red" }
		switcher.joinTeam("blue")
		switcher.leaveAnyTeam()
		lines[0] assertsIs "team join blue @e[limit=1,name=Switcher,type=minecraft:player]"
		lines[1] assertsIs "team leave @e[limit=1,name=Switcher,team=blue,type=minecraft:player]"
		switcher.team assertsIs null
	}

	function("scoreboard_entity") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}

		player.isPlayer assertsIs true
		player.getScoreEntity("test").apply {
			set(10) assertsIs "scoreboard players set @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] test 10"
			add(5) assertsIs "scoreboard players add @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] test 5"
			copyFrom(player.asSelector(), "foodLevel") assertsIs "scoreboard players operation @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] test = @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] foodLevel"
			copyTo(player.asSelector(), "backup") assertsIs "scoreboard players operation @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] backup = @e[gamemode=survival,limit=1,name=Ayfri,team=red,type=minecraft:player] test"
		}
		lines.size assertsIs 4
	}

	function("scoreboard_objectives") {
		scoreboard("other.test") {
			create() assertsIs "scoreboard objectives add other.test dummy"
			setDisplaySlot(DisplaySlots.sidebar) assertsIs "scoreboard objectives setdisplay sidebar other.test"
			setDisplayName("Test") assertsIs """scoreboard objectives modify other.test displayname Test"""
		}
		lines.size assertsIs 3
	}

	function("team_operations") {
		val player = player("Ayfri") {
			gamemode = Gamemode.SURVIVAL
			team = "red"
		}
		val red = team("red")

		red.apply {
			ensureExists() assertsIs "team add red"
			setColor(Color.DARK_RED) assertsIs "team modify red color dark_red"
			setPrefix(textComponent {
				text = "RED "
				color = Color.DARK_RED
				bold = true
			}) assertsIs """team modify red prefix {"type":"text","bold":true,"color":"dark_red","text":"RED "}"""
			addMembers(player)
			teamBar.setPlayers(this) assertsIs "bossbar set oop:team_bar players @a[team=red]"
			clearMembers() assertsIs "team empty red"
		}

		say("Loaded") assertsIs "say Loaded"
		lines.size assertsIs 7
	}

	function("team_conditions") {
		val player = player("Ayfri")
		val red = team("red")

		execute {
			ifCondition {
				hasMembers(red)
				hasPlayer(red, "Ayfri")
				hasPlayer(red, player)
				hasScore(red, "round.points", rangeOrInt(3))
			}

			run {
				say("Team ready")
			}
		} assertsIs "execute if entity @e[team=red] if entity @e[name=Ayfri,team=red,type=minecraft:player] if entity @e[name=Ayfri,team=red,type=minecraft:player] if entity @e[scores={round.points=3},team=red] run say Team ready"

		lines.size assertsIs 1
	}

	function("scoreboard_team") {
		val red = team("red")

		scoreboard("round.points").getScore(red).apply {
			set(10) assertsIs "scoreboard players set @e[team=red] round.points 10"
			add(5) assertsIs "scoreboard players add @e[team=red] round.points 5"
			reset() assertsIs "scoreboard players reset @e[team=red] round.points"
		}

		lines.size assertsIs 3
	}

	function("scoreboard_entity_data_and_count") {
		val counter = player("Counter")
		val tracker = counter.getScoreEntity("team.count")
		val red = team("red")

		tracker.copyMemberCountFrom(red) assertsIs "execute store result score @e[limit=1,name=Counter,type=minecraft:player] team.count run execute if entity @e[team=red]"
		tracker.copyDataFrom(
			counter,
			"Inventory[0].count"
		) assertsIs "execute store result score @e[limit=1,name=Counter,type=minecraft:player] team.count run data get entity @e[limit=1,name=Counter,type=minecraft:player] Inventory[0].count 1"
		tracker.copyDataFrom(
			storage("kore", "oop"),
			"stats.red"
		) assertsIs "execute store result score @e[limit=1,name=Counter,type=minecraft:player] team.count run data get storage oop:kore stats.red 1"
		tracker.copyTo(
			counter,
			"kore.team_count",
			DataType.INT
		) assertsIs "execute store result entity @e[limit=1,name=Counter,type=minecraft:player] kore.team_count int 1 run scoreboard players get @e[limit=1,name=Counter,type=minecraft:player] team.count"
		tracker.copyTo(
			storage("kore", "oop"),
			"stats.cached",
			DataType.INT
		) assertsIs "execute store result storage oop:kore stats.cached int 1 run scoreboard players get @e[limit=1,name=Counter,type=minecraft:player] team.count"

		lines.size assertsIs 5
	}

	function("entity_distance") {
		val zombie = entity(EntityTypes.ZOMBIE)
		val distance = fakePlayer("distance").getScoreEntity("game")

		zombie.distanceTo(entity(EntityTypes.VILLAGER), distance)
		lines.joinToString("\n") assertsIs """
			data modify storage oop:entity_distance from set from entity @e[limit=1,type=minecraft:zombie] Pos
			data modify storage oop:entity_distance to set from entity @e[limit=1,type=minecraft:villager] Pos
			execute store result score #distance game run compute default float {type:"minecraft:length",inputs:[{type:"minecraft:sub",left:{type:"minecraft:storage",path:"from[0]",storage:"oop:entity_distance"},right:{type:"minecraft:storage",path:"to[0]",storage:"oop:entity_distance"}},{type:"minecraft:sub",left:{type:"minecraft:storage",path:"from[1]",storage:"oop:entity_distance"},right:{type:"minecraft:storage",path:"to[1]",storage:"oop:entity_distance"}},{type:"minecraft:sub",left:{type:"minecraft:storage",path:"from[2]",storage:"oop:entity_distance"},right:{type:"minecraft:storage",path:"to[2]",storage:"oop:entity_distance"}}]} 1000
		""".trimIndent()
	}
}

class OopTests : FunSpec({
	test("oop") {
		oopTests()
	}

	test("distanceTo refuses selectors matching several entities and fake players") {
		dataPack("oop") {
			function("entity_distance") {
				val distance = fakePlayer("distance").getScoreEntity("game")

				shouldThrow<IllegalArgumentException> { entity(EntityTypes.ZOMBIE, limitToOne = false).distanceTo(player("Ayfri"), distance) }
				shouldThrow<IllegalArgumentException> { player("Ayfri").distanceTo(fakePlayer("origin"), distance) }
			}
		}
	}
})
