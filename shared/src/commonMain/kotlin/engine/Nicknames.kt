package engine

import kotlin.random.Random

private val ADJECTIVES = listOf(
    "Blue", "Red", "Green", "Quick", "Calm", "Brave", "Bright", "Happy",
    "Quiet", "Lucky", "Gentle", "Clever", "Sunny", "Swift", "Proud", "Wise",
)
private val ANIMALS = listOf(
    "Fox", "Owl", "Bear", "Wolf", "Hawk", "Seal", "Lynx", "Otter",
    "Panda", "Tiger", "Whale", "Eagle", "Koala", "Moose", "Heron", "Falcon",
)

fun randomNickname(taken: Set<String>): String {
    repeat(100) {
        val name = "${ADJECTIVES.random()} ${ANIMALS.random()} ${Random.nextInt(1, 100)}"
        if (name !in taken) return name
    }
    return "Guest ${Random.nextInt(1000, 10000)}"
}
