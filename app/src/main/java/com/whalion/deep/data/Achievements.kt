package com.whalion.deep.data

data class Achievement(val id: String, val title: String, val blurb: String, val emoji: String)

object Achievements {
    val all = listOf(
        Achievement("first_dive", "First Breath", "Finish your first daily dive.", "🐋"),
        Achievement("depth_1000", "Sunlit", "Reach 1,000 meters in a single dive.", "☀️"),
        Achievement("depth_3000", "Twilight", "Reach 3,000 meters in a single dive.", "🌗"),
        Achievement("depth_5000", "Midnight", "Reach 5,000 meters in a single dive.", "🌑"),
        Achievement("perfect", "Seven for Seven", "Complete a perfect 7,000 m dive.", "🏆"),
        Achievement("streak_3", "Pod Regular", "Dive three days in a row.", "🔥"),
        Achievement("streak_7", "Tide Rider", "Dive seven days in a row.", "🔥"),
        Achievement("streak_30", "Deep Current", "Dive thirty days in a row.", "🌀"),
        Achievement("gem_first", "One in a Whalion", "Find a hand-picked gem answer.", "💎"),
        Achievement("gem_10", "Gem Collector", "Find ten hand-picked gems.", "👑"),
        Achievement("trap_5", "Too Clever", "Give five technically-valid trap answers.", "🪤"),
        Achievement("answers_100", "Hundred Fathoms", "Give one hundred valid answers.", "📏"),
        Achievement("dives_25", "Seasoned Diver", "Complete twenty-five dives.", "🧭"),
        Achievement("party_1", "Puffer Host", "Finish a Puffer Party.", "🐡"),
        Achievement("atlas_5", "Cartographer", "Map prompts in five genres.", "🗺️"),
        Achievement("fish_10", "Reef Regular", "Log ten Fish-Dex residents.", "🐠"),
    )

    fun evaluate(p: Profile): List<String> {
        val unlocked = p.achievements.toMutableSet()
        fun add(id: String, ok: Boolean) { if (ok) unlocked.add(id) }
        add("first_dive", p.days.isNotEmpty())
        add("depth_1000", p.bestDepth >= 1000)
        add("depth_3000", p.bestDepth >= 3000)
        add("depth_5000", p.bestDepth >= 5000)
        add("perfect", p.days.values.any { it.answered == 7 && it.strikes == 0 })
        add("streak_3", p.streak >= 3)
        add("streak_7", p.streak >= 7)
        add("streak_30", p.streak >= 30)
        add("gem_first", p.gemsFound >= 1)
        add("gem_10", p.gemsFound >= 10)
        add("trap_5", p.trapsFound >= 5)
        add("answers_100", p.validGuesses >= 100)
        add("dives_25", p.days.size + p.unlimitedDives >= 25)
        add("party_1", p.partyPlays >= 1)
        add("atlas_5", p.genreSolved.count { it.value > 0 } >= 5)
        add("fish_10", p.seenCreatures.size >= 10)
        return unlocked.toList()
    }
}

data class Quest(val id: String, val title: String, val blurb: String, val target: Int, val emoji: String)

object Quests {
    private val pool = listOf(
        Quest("dive", "Take the plunge", "Finish today's dive.", 1, "🌊"),
        Quest("answers", "Answer ten prompts", "Any mode counts. Only valid answers count.", 10, "✏️"),
        Quest("gem", "Find a gem", "Land one One in a Whalion answer.", 1, "💎"),
        Quest("big", "One big hit", "Score 300 points on a single prompt.", 1, "🎯"),
        Quest("clean", "Strike-free", "Finish a dive without losing a life.", 1, "🛡️"),
        Quest("unlimited", "Go unlimited", "Start an Unlimited dive.", 1, "♾️"),
        Quest("practice", "Practice a region", "Try a genre practice dive.", 1, "🗺️"),
    )

    fun forDay(day: Int): List<Quest> {
        val start = Math.floorMod(day * 17 + 3, pool.size)
        return (0 until 3).map { pool[(start + it * 3) % pool.size] }
    }

    fun progress(profile: Profile, quest: Quest): Int = profile.questProgress[quest.id] ?: 0
}
