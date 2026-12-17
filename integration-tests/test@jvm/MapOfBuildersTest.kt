import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

val MapOfBuildersTest by testSuite {

    test("each entry block builds a value and puts it under the key") {
        val api = buildApi {
            paths {
                path("/pets") { summary = "pets" }
                path("/owners") { summary = "owners"; deprecated = true }
            }
        }
        api.paths shouldBe mapOf("/pets" to PathItem("pets"), "/owners" to PathItem("owners", true))
    }

    test("several paths blocks accumulate") {
        val api = buildApi {
            paths { path("/pets") { summary = "pets" } }
            paths { path("/owners") { summary = "owners" } }
        }
        api.paths shouldBe mapOf("/pets" to PathItem("pets"), "/owners" to PathItem("owners"))
    }

    test("plain assignment and direct puts still work and can be mixed with blocks") {
        buildOptionalApi { paths = mutableMapOf("/a" to PathItem("a")) }.paths shouldBe mapOf("/a" to PathItem("a"))
        buildApi {
            paths["/x"] = PathItem("x")
            paths { path("/y") { summary = "y" } }
        }.paths shouldBe mapOf("/x" to PathItem("x"), "/y" to PathItem("y"))
    }

    test("a later entry with the same key replaces the earlier one") {
        buildApi {
            paths {
                path("/a") { summary = "1" }
                path("/a") { summary = "2" }
            }
        }.paths shouldBe mapOf("/a" to PathItem("2"))
    }

    test("nullable maps are created on first use") {
        buildOptionalApi { }.paths shouldBe null
        buildOptionalApi { paths { path("/a") { summary = "a" } } }.paths shouldBe mapOf("/a" to PathItem("a"))
        buildOptionalApi { paths = mutableMapOf("/b" to PathItem("b")) }.paths shouldBe mapOf("/b" to PathItem("b"))
    }

    test("values with required properties take them as arguments") {
        buildNamedApi { operations { operation("/pets", "list") { responses = 2 } } }.operations shouldBe
                mapOf("/pets" to NamedOperation("list", 2))
    }

    test("mutable maps") {
        buildMutableApi { paths { path("/a") { summary = "a" } } }.paths shouldBe mapOf("/a" to PathItem("a"))
    }

    test("values that are not builder classes are passed directly") {
        val config = buildConfig {
            headers { header("a", "1") }
            settings { setting(2, listOf("x")) }
        }
        config.headers shouldBe mapOf("a" to "1")
        config.settings shouldBe mapOf(2 to listOf("x"))
    }

    test("required map of builders") {
        RequiredApiBuilder(paths = emptyMap()).apply { paths { path("/r") { summary = "r" } } }.build().paths shouldBe
                mapOf("/r" to PathItem("r"))
    }

    test("toBuilder keeps entries and allows adding more") {
        val api = buildApi { paths { path("/a") { summary = "a" } } }
        api.toBuilder().apply { paths { path("/b") { summary = "b" } } }.build().paths shouldBe
                mapOf("/a" to PathItem("a"), "/b" to PathItem("b"))
    }
}

@Builder
data class PathItem(val summary: String = "", val deprecated: Boolean = false)

@Builder
data class Api(val paths: Map<String, PathItem>)

@Builder
data class OptionalApi(val paths: Map<String, PathItem>?)

@Builder
data class MutableApi(val paths: MutableMap<String, PathItem>)

@Builder
data class NamedOperation(@BuilderRequired val name: String, val responses: Int = 0)

@Builder
data class NamedApi(val operations: Map<String, NamedOperation>)

@Builder
data class Config(val headers: Map<String, String>, val settings: Map<Int, List<String>>)

@Builder
data class RequiredApi(@BuilderRequired val paths: Map<String, PathItem>)
