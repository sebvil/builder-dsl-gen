import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.MetaDefault
import dev.sebvil.builderDslGen.TypeConverter
import io.kotest.matchers.shouldBe

data class Money(val cents: Long, val currency: String)

object MoneyConverter : TypeConverter<String, Money> {
    override fun convert(value: String): Money {
        val [amount, currency] = value.split(" ")
        return Money(amount.toLong(), currency)
    }
}

class RepeatConverter : TypeConverter<Int, List<String>> {
    override fun convert(value: Int): List<String> = List(value) { "x" }
}

enum class Level { LOW, HIGH }

class LevelConverter : TypeConverter<Level, Int> {
    override fun convert(value: Level): Int = value.ordinal + 10
}

class ClassNameConverter : TypeConverter<kotlin.reflect.KClass<*>, String> {
    override fun convert(value: kotlin.reflect.KClass<*>): String = value.simpleName.orEmpty()
}

class SumConverter : TypeConverter<IntArray, Int> {
    override fun convert(value: IntArray): Int = value.sum()
}

@MetaDefault(MoneyConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultMoney(val value: String)

@MetaDefault(RepeatConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultRepeat(val value: Int)

@MetaDefault(LevelConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultLevelScore(val value: Level)

@MetaDefault(ClassNameConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultClassName(val value: kotlin.reflect.KClass<*>)

@MetaDefault(SumConverter::class)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class DefaultSum(val value: IntArray)

@Builder
data class CustomDefaults(
    @DefaultMoney("250 USD") val price: Money,
    @DefaultMoney("5 EUR") val optionalPrice: Money?,
    @DefaultLevelScore(Level.HIGH) val score: Int,
    @DefaultClassName(String::class) val typeName: String,
    @DefaultSum([1, 2, 3]) val total: Int,
)

@Builder
data class CustomDefaultsWithPlainClass(val name: String, @DefaultMoney("1 GBP") val price: Money)

@Builder
data class CustomDefaultsParent(val child: CustomDefaultsWithPlainClass)

val CustomDefaultTest by testSuite {
    test("custom default annotations provide defaults for any type") {
        buildCustomDefaults { } shouldBe CustomDefaults(
            price = Money(250, "USD"),
            optionalPrice = Money(5, "EUR"),
            score = 11,
            typeName = "String",
            total = 6,
        )
    }

    test("defaults can be overridden") {
        buildCustomDefaults {
            price = Money(1, "JPY")
            optionalPrice = null
        }.let {
            it.price shouldBe Money(1, "JPY")
            it.optionalPrice shouldBe null
        }
    }

    test("custom defaults do not make the property required") {
        CustomDefaultsWithPlainClassBuilder().build() shouldBe CustomDefaultsWithPlainClass("", Money(1, "GBP"))
    }

    test("nested builders use custom defaults") {
        buildCustomDefaultsParent { child { } } shouldBe CustomDefaultsParent(
            CustomDefaultsWithPlainClass("", Money(1, "GBP"))
        )
    }

    test("toBuilder keeps the values") {
        buildCustomDefaults { }.toBuilder().build() shouldBe buildCustomDefaults { }
    }
}
