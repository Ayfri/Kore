plugins {
	kotlin("multiplatform")
	id("kotlin-conventions")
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
			api(libs.kotest.assertions.core)
			implementation(libs.kotlinx.io)
			implementation(libs.kotlinx.serialization)
		}

		jvmMain {
			dependencies {
				implementation(libs.kotest.framework.engine)
				implementation(libs.kotlin.dotenv)
			}
			kotlin.srcDir(rootDir.resolve("kore-gradle-plugin/src/rcon/kotlin"))
		}
	}
}
