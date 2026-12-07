import dev.sebvil.builderDslGen.Builder

@Builder
data class Bar(val bar: Int, val foo: Foo = Foo(), val baz: Baz? = null)

@Builder
data class Foo(val foo: String? = null)

@Builder
data class Baz(val baz: Boolean = false)

fun main() {
   println("Hello")
}