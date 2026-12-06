plugins {
	kotlin("jvm")
}

dependencies {
	implementation(libs.ksp.symbol.processing.api)
}

kotlin {
	jvmToolchain(25)
}
