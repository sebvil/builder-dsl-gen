import de.infix.testBalloon.framework.core.testSuite
import dev.sebvil.builderDslGen.Builder
import dev.sebvil.builderDslGen.BuilderRequired
import io.kotest.matchers.shouldBe

val CollectionOfBuildersTest by testSuite {

    test("each block builds an element and appends it to the list") {
        val team = buildTeam {
            member { name = "A" }
            member { name = "B"; age = 3 }
        }
        team.members shouldBe listOf(Member("A", 0), Member("B", 3))
    }

    test("adding built elements directly still works and can be mixed with blocks") {
        val team = buildTeam {
            members.add(Member("X", 1))
            member { name = "Y" }
        }
        team.members shouldBe listOf(Member("X", 1), Member("Y", 0))
    }

    test("sets, plural names and nullable collections") {
        val groups = buildGroups {
            tag { value = "t" }
            category { value = "c" }
            optionalMember { name = "o" }
        }
        buildGroups { optionalMembers = mutableListOf(Member("p")) }.optionalMembers shouldBe listOf(Member("p", 0))
        groups.tags shouldBe setOf(Tag("t"))
        groups.categories shouldBe listOf(Tag("c"))
        groups.optionalMembers shouldBe listOf(Member("o", 0))
        buildGroups { }.optionalMembers shouldBe null
    }

    test("elements with required properties take them as arguments") {
        buildRoster { player("P") { score = 2 } }.players shouldBe listOf(Player("P", 2))
    }

    test("vararg of builder classes") {
        buildVarargTeam { member { name = "V" } }.members.toList() shouldBe listOf(Member("V", 0))
    }

    test("required collection of builders") {
        RequiredTeamBuilder(members = emptyList()).apply { member { name = "R" } }.build().members shouldBe
                listOf(Member("R", 0))
    }
}

@Builder
data class Member(val name: String = "", val age: Int = 0)

@Builder
data class Team(val members: List<Member>)

@Builder
data class Tag(val value: String = "")

@Builder
data class Groups(val tags: Set<Tag>, val categories: List<Tag>, val optionalMembers: List<Member>?)

@Builder
data class Player(@BuilderRequired val name: String, val score: Int = 0)

@Builder
data class Roster(val players: List<Player>)

@Builder
class VarargTeam(vararg val members: Member)

@Builder
data class RequiredTeam(@BuilderRequired val members: List<Member>)
