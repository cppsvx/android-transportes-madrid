plugins {
    `kotlin-dsl`
}

dependencies {
    testImplementation(libs.junit)
}

gradlePlugin {
    plugins {
        register("buildHygiene") {
            id = "transport.build-hygiene"
            implementationClass = "com.vxmad.transport.buildlogic.BuildHygienePlugin"
        }
    }
}
