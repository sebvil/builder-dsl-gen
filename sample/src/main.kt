import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.Required

@Builder
data class Bar(@Required val bar: Int, val foo: Foo = Foo(), val baz: Baz? = null)

@Builder
data class Foo(val foo: String? = null)

@Builder
data class Baz(val baz: Boolean = false)

fun main() {
    println("Hello")
}