plugins {
	kotlin("multiplatform")
	kotlin("plugin.serialization")
	/** No processor of its own: the Kotest plugin requires KSP to discover the JS specs. */
	id("com.google.devtools.ksp")
	alias(libs.plugins.kotest)
	id("kotest-conventions")
	id("kotlin-conventions")
	id("publish-conventions")
}

metadata {
	name = "OOP"
	description = "An OOP form of Kore, experimental and not complete."
}

kotlin {
	jvm()
	js {
		browser()
		nodejs()
	}
	jvmToolchain(25)

	sourceSets {
		commonMain.dependencies {
			api(project(":kore"))
			implementation(libs.kotlinx.serialization)
		}

		commonTest.dependencies {
			implementation(project(":common-tests"))
		}
	}
}
