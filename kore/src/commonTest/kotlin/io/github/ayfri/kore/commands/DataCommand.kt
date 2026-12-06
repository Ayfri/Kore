package io.github.ayfri.kore.commands

import io.github.ayfri.kore.arguments.chatcomponents.scoreComponent
import io.github.ayfri.kore.arguments.chatcomponents.textComponent
import io.github.ayfri.kore.arguments.types.literals.self
import io.github.ayfri.kore.assertions.assertsIs
import io.github.ayfri.kore.assertions.assertsThrows
import io.github.ayfri.kore.dataPack
import io.github.ayfri.kore.functions.Function
import io.github.ayfri.kore.functions.load
import io.github.ayfri.kore.utils.set
import io.kotest.core.spec.style.FunSpec
import kotlinx.serialization.Serializable
import net.benwoodworth.knbt.NbtInt

@Serializable
private data class DataPayload(val a: Int, val b: String)

fun Function.dataTests() {
	data(self()) {
		get("foo") assertsIs "data get entity @s foo"
		get("foo", 1.0) assertsIs "data get entity @s foo 1"

		merge(scoreComponent("foo", self())) assertsIs "data merge entity @s {score:{name:\"@s\",objective:foo}}"
		merge { this["foo"] = "bar" } assertsIs "data merge entity @s {foo:bar}"
		merge(DataPayload(1, "c")) assertsIs "data merge entity @s {a:1,b:c}"
		modify("foo") { set(DataPayload(1, "c")) } assertsIs "data modify entity @s foo set value {a:1,b:c}"

		modify("foo") { append(self(), "bar") } assertsIs "data modify entity @s foo append from entity @s bar"
		modify("foo") { append(self(), "bar", 1) } assertsIs "data modify entity @s foo append string entity @s bar 1"
		modify("foo") {
			append(
				self(),
				"bar",
				0,
				1
			)
		} assertsIs "data modify entity @s foo append string entity @s bar 0 1"
		modify("foo") { append(NbtInt(1)) } assertsIs "data modify entity @s foo append value 1"
		modify("foo") { append(true) } assertsIs "data modify entity @s foo append value true"
		modify("foo") { append(textComponent("bar")) } assertsIs "data modify entity @s foo append value bar"

		modify("foo") { insert(0, self(), "bar") } assertsIs "data modify entity @s foo insert 0 from entity @s bar"
		modify("foo") {
			insert(
				0,
				self(),
				"bar",
				1
			)
		} assertsIs "data modify entity @s foo insert 0 string entity @s bar 1"
		modify("foo") {
			insert(
				0,
				self(),
				"bar",
				0,
				1
			)
		} assertsIs "data modify entity @s foo insert 0 string entity @s bar 0 1"
		modify("foo") { insert(0, NbtInt(1)) } assertsIs "data modify entity @s foo insert 0 value 1"
		modify("foo") { insert(0, true) } assertsIs "data modify entity @s foo insert 0 value true"
		modify("foo") { insert(0, textComponent("bar")) } assertsIs "data modify entity @s foo insert 0 value bar"

		modify("foo") { merge(1) } assertsIs "data modify entity @s foo merge value 1"
		modify("foo") { merge(self(), "bar", 1) } assertsIs "data modify entity @s foo merge string entity @s bar 1"
		modify("foo") {
			merge(
				self(),
				"bar",
				0,
				1
			)
		} assertsIs "data modify entity @s foo merge string entity @s bar 0 1"
		modify("foo") {
			merge(scoreComponent("foo", self()))
		} assertsIs "data modify entity @s foo merge value {score:{name:\"@s\",objective:foo}}"

		modify("foo") { prepend(self(), "bar") } assertsIs "data modify entity @s foo prepend from entity @s bar"
		modify("foo") { prepend(self(), "bar", 1) } assertsIs "data modify entity @s foo prepend string entity @s bar 1"
		modify("foo") {
			prepend(
				self(),
				"bar",
				0,
				1
			)
		} assertsIs "data modify entity @s foo prepend string entity @s bar 0 1"
		modify("foo") { prepend(NbtInt(1)) } assertsIs "data modify entity @s foo prepend value 1"
		modify("foo") { prepend(true) } assertsIs "data modify entity @s foo prepend value true"
		modify("foo") { prepend(textComponent("bar")) } assertsIs "data modify entity @s foo prepend value bar"

		modify("foo") { set(self(), "bar") } assertsIs "data modify entity @s foo set from entity @s bar"
		modify("foo") { set(NbtInt(1)) } assertsIs "data modify entity @s foo set value 1"
		modify("foo") { set(true) } assertsIs "data modify entity @s foo set value true"
		modify("foo") { set(textComponent("bar")) } assertsIs "data modify entity @s foo set value bar"
		modify("foo") { set(self(), "bar", 1) } assertsIs "data modify entity @s foo set string entity @s bar 1"
		modify("foo") { set(self(), "bar", 0, 1) } assertsIs "data modify entity @s foo set string entity @s bar 0 1"
		modify("foo") { set(self(), "bar", -2) } assertsIs "data modify entity @s foo set string entity @s bar -2"

		modify("foo", "bar") assertsIs "data modify entity @s foo set value bar"

		remove("foo") assertsIs "data remove entity @s foo"

		set("foo", "bar") assertsIs "data modify entity @s foo set value bar"

		modify("foo") { set("Big Steve") } assertsIs """data modify entity @s foo set value "Big Steve""""
		modify("foo") { append("Big Steve") } assertsIs """data modify entity @s foo append value "Big Steve""""
		modify("foo") { prepend("1st") } assertsIs """data modify entity @s foo prepend value "1st""""
		modify("foo") { insert(0, "a b") } assertsIs """data modify entity @s foo insert 0 value "a b""""
		modify("foo") { set(5f) } assertsIs "data modify entity @s foo set value 5.0f"
		modify("foo") { append(0.5f) } assertsIs "data modify entity @s foo append value 0.5f"
		modify("foo") { prepend(2f) } assertsIs "data modify entity @s foo prepend value 2.0f"
		modify("foo") { insert(1, 2f) } assertsIs "data modify entity @s foo insert 1 value 2.0f"
	}

	data(self())["foo"] assertsIs "data get entity @s foo"
	data(self())["foo", 2.0] assertsIs "data get entity @s foo 2"
	assertsThrows("data get only scales the value at a path, give a path with the scale.") {
		data(self()).get(scale = 2.0)
	}
}

class DataCommandTests : FunSpec({
	test("data") {
		dataPack("unit_tests") {
			load { dataTests() }
		}
	}
})
