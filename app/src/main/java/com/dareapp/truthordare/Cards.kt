package com.dareapp.truthordare

import kotlin.random.Random

object Cards {
    val categories = listOf("Real Life", "Nasty", "Naughty", "Suggestive", "Explicit")

    fun blurb(level: String): String = when (level) {
        "Real Life" -> "Honest, funny, no filter"
        "Nasty" -> "Gross, silly and shameless"
        "Naughty" -> "Flirty and cheeky"
        "Suggestive" -> "Slow burn and innuendo"
        "Explicit" -> "Deep red. No holding back"
        "Custom" -> "Your own cards"
        else -> "Every level shuffled together"
    }

    fun heat(level: String): Int = when (level) {
        "Real Life" -> 1
        "Nasty" -> 2
        "Naughty" -> 3
        "Suggestive" -> 4
        "Explicit" -> 5
        "Custom" -> 3
        else -> 3
    }
}

// Endless card generator. With 2 players the wording is about "your partner";
// with 3+ players it is about the group.
object Gen {
    private fun pick(vararg o: String): String = o[Random.nextInt(o.size)]
    private fun num(vararg o: Int): Int = o[Random.nextInt(o.size)]
    private fun part(): String = pick(
        "neck", "ears", "inner thighs", "lower back", "chest", "stomach", "hips", "collarbone", "butt"
    )
    private fun kissPart(): String = pick("neck", "ear", "cheek", "hand", "collarbone", "shoulder")
    private fun place(): String = pick(
        "in the shower", "in the car", "on the couch", "in a hotel room",
        "against a wall", "in the kitchen", "on the stairs", "on the floor"
    )

    fun truth(cat: String, pair: Boolean): String {
        val other = if (pair) "your partner" else pick(
            "the person on your left", "the person on your right", "the person across from you"
        )
        return when (cat) {
            "Real Life" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "What's your favourite thing about ${pick("how we met", "our weekends", "our little routines", "our trips together", "the way we laugh")}?",
                    "What's one thing you'd like us to ${pick("do more often", "try this year", "stop doing", "talk about more")}?",
                    "When did you last feel really proud of ${pick("me", "us", "how we handled something")}?",
                    "What's something small I do that you ${pick("love", "secretly notice", "never thank me for")}?"
                ) else when (Random.nextInt(4)) {
                    0 -> "What's the most ${pick("embarrassed", "nervous", "jealous", "proud", "scared")} you've ever been ${pick("at work", "at school", "on a date", "in front of family", "on holiday", "at a wedding")}?"
                    1 -> "What's one thing you'd change about ${pick("your childhood", "your job", "your friendships", "how you handle money", "how you handle arguments", "your daily routine")}?"
                    2 -> "Who's the ${pick("funniest", "most stubborn", "most generous", "most dramatic", "most overconfident")} person you know, and why?"
                    else -> "What's a ${pick("guilty pleasure", "small lie", "regret", "fear", "dream")} you've never told anyone?"
                }
            "Nasty" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "What's the grossest thing I do that you secretly put up with?",
                    "What's the worst smell I've made, and did you say anything?",
                    "What's the weirdest thing you've seen me eat?",
                    "What's the most embarrassing noise I've made in front of you?"
                ) else when (Random.nextInt(3)) {
                    0 -> "Have you ever ${pick("eaten something past its expiry date", "worn the same socks three days in a row", "used someone else's toothbrush", "eaten food that fell on the floor", "farted at the worst possible moment")}? Tell the full story."
                    1 -> "What's the grossest ${pick("mess", "smell", "surprise")} you've ever found ${pick("in a fridge", "in a public toilet", "in a car", "in a kitchen", "in a hostel")}?"
                    else -> "What's the most disgusting thing you've done ${pick("when nobody was watching", "on a dare", "while travelling", "when you were starving")}?"
                }
            "Naughty" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "What's the first thing you noticed about me?",
                    "When did you first want to kiss me?",
                    "What outfit of mine do you secretly love the most?",
                    "Where would you steal a kiss from me if nobody was looking?",
                    "What's the cheekiest thing I've done that made you blush?"
                ) else when (Random.nextInt(4)) {
                    0 -> "What's the most ${pick("reckless", "cheeky", "scandalous", "flirtatious")} thing you've done ${pick("at a party", "on holiday", "at work", "on a first date")}?"
                    1 -> "Who was the last person you flirted with, and how did it go?"
                    2 -> "What's the worst ${pick("text", "voice note", "message")} you've ever sent to the wrong person?"
                    else -> "Have you ever ${pick("lied about where you were", "kissed someone you'd just met", "had a crush on a friend's partner", "snuck out of the house")}? Tell the full story."
                }
            "Suggestive" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "What's the most attractive thing I do without realising it?",
                    "Where do you most like me to kiss you?",
                    "What's your favourite thing I wear to bed?",
                    "What do you want me to say to you more often?",
                    "What's the thing I do that makes you melt every time?"
                ) else when (Random.nextInt(4)) {
                    0 -> "What's your biggest turn-on about ${pick("someone's voice", "someone's hands", "the way someone dresses", "the way someone walks", "confidence")}?"
                    1 -> "Describe your ideal ${pick("kiss", "date night", "slow dance", "night in")} in three words."
                    2 -> "What's the steamiest ${pick("dream", "date", "text", "kiss")} you've ever had?"
                    else -> "What part of ${pick("a partner's body", "someone's outfit", "someone's style")} do you notice first?"
                }
            "Explicit" ->
                if (pair) when (Random.nextInt(7)) {
                    0 -> "What's the hottest thing we've done ${place()}? Describe it in detail."
                    1 -> "What's one thing you want me to do to your ${part()} that I haven't yet?"
                    2 -> "What's a fantasy involving ${pick("a stranger", "a blindfold", "role play", "a public place", "being tied up", "a hotel night away")} that you've never told me about?"
                    3 -> "What's your favourite way for me to ${pick("kiss you", "touch you", "tease you", "undress you", "wake you up", "take control")}?"
                    4 -> "How do you like it best: ${pick("slow and gentle or rough and hungry", "lights on or lights off", "you in control or me in control", "a long tease or quick and urgent")}?"
                    5 -> "On a scale of 1 to 10, how much do you want me right now, and what would you want first?"
                    else -> "What's something you'd like us to try with ${pick("a blindfold", "ice", "massage oil", "a feather", "role play", "a new toy")}? How would you use it?"
                } else when (Random.nextInt(6)) {
                    0 -> "What's the hottest thing you've ever done ${place()}? Describe it in detail."
                    1 -> "What's your favourite way to be ${pick("kissed", "touched", "teased", "undressed", "woken up")} by someone you're into?"
                    2 -> "What's a fantasy involving ${pick("a stranger", "a blindfold", "role play", "a public place", "being tied up", "a hotel night away")} that you've never told anyone here?"
                    3 -> "What's the most turned on you've ever been ${pick("in public", "at work", "at a party", "on a first date")}, and what happened?"
                    4 -> "How do you like it best: ${pick("slow and gentle or rough and hungry", "lights on or lights off", "being in control or handing it over", "a long tease or quick and urgent")}?"
                    else -> "What's the most ${pick("daring", "filthy", "romantic", "embarrassing")} thing that's happened to you in bed?"
                }
            else -> ""
        }
    }

    fun dare(cat: String, pair: Boolean): String {
        val other = if (pair) "your partner" else pick(
            "the person on your left", "the person on your right", "the person across from you"
        )
        val agree = if (pair) "your partner" else "someone who agrees"
        val grp = if (pair) "your partner" else "the group"
        val guesser = if (pair) "your partner" else "someone"
        return when (cat) {
            "Real Life" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "Tell me three things you love about me without pausing.",
                    "Do an impression of me until I laugh.",
                    "Give me a 30-second hug and don't let go first.",
                    "Plan our next date night out loud in 60 seconds.",
                    "Look me in the eyes for ${num(20, 30, 45)} seconds without laughing.",
                    "Write me a two-line poem right now and read it out."
                ) else when (Random.nextInt(4)) {
                    0 -> "For the next ${num(2, 3, 5)} minutes, ${pick("speak only in questions", "talk in a whisper", "end every sentence with 'darling'", "refer to yourself in the third person")}."
                    1 -> "Do ${num(10, 15, 20, 25)} ${pick("squats", "push-ups", "jumping jacks", "sit-ups")} right now."
                    2 -> "Let $grp ${pick("read your last three sent messages aloud", "pick your next profile picture", "choose a nickname you must use all night")}."
                    else -> "Impersonate ${pick("a famous singer", "a cartoon character", "your boss", "your best friend")} until $guesser guesses who it is."
                }
            "Nasty" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "Smell my ${pick("sock", "shirt", "shoe")} and rate it out of 10.",
                    "Drop an ice cube down my shirt, and I'll do the same to you.",
                    "Let me draw on your face with washable marker.",
                    "Taste something weird I mix from the kitchen (check allergies first).",
                    "Burp the alphabet as far as you can, and I'll try to beat you."
                ) else when (Random.nextInt(4)) {
                    0 -> "Sniff your own ${pick("sock", "shirt", "shoe", "breath (cup your hand)")} and describe it in detail."
                    1 -> "Taste a tiny spoonful of ${pick("ketchup and mustard", "hot sauce", "pickle juice", "soy sauce and honey", "lemon juice")} (check allergies first)."
                    2 -> "Hold ${pick("an ice cube in your fist", "an ice cube against your neck")} for ${num(20, 30, 45)} seconds without flinching."
                    else -> "Let $grp draw ${pick("a moustache", "a tattoo", "a silly face")} on your ${pick("face", "arm", "forehead")} with washable marker."
                }
            "Naughty" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "Steal a kiss from me right now, no warning.",
                    "Whisper something cheeky in my ear that makes me blush.",
                    "Slow-dance with me for ${num(20, 30, 45)} seconds.",
                    "Feed me a snack without breaking eye contact.",
                    "Give me a ${num(20, 30)}-second shoulder massage.",
                    "Trace a heart on my back with your finger."
                ) else when (Random.nextInt(3)) {
                    0 -> "Whisper a ${pick("flirty", "outrageous", "dramatic")} compliment to $other."
                    1 -> "${pick("Slow-dance with $agree", "Hold intense eye contact with $agree", "Give $agree a shoulder massage", "Strike your hottest pose and hold it")} for ${num(20, 30, 45)} seconds."
                    else -> "Give your best pick-up line to $other, then rate their reaction."
                }
            "Suggestive" ->
                if (pair && Random.nextInt(2) == 0) pick(
                    "Kiss my neck slowly for ${num(10, 15, 20)} seconds.",
                    "Whisper why you can't take your eyes off me.",
                    "Dance close to me for ${num(20, 30, 45)} seconds.",
                    "Take my hand and kiss each finger.",
                    "Run your fingers through my hair while you tell me what you love about me.",
                    "Hold my face and kiss me slowly, once."
                ) else when (Random.nextInt(4)) {
                    0 -> "Say '${pick("Good evening", "Come here", "I've been waiting for you", "Do you need a hand with that")}' in your most seductive voice."
                    1 -> "Do a ${num(15, 20, 30)}-second ${pick("slow sexy dance", "body roll", "shoulder shimmy")} to a song ${if (pair) "your partner" else "the group"} picks."
                    2 -> "Whisper something sweet and dirty to $agree."
                    else -> "Write a steamy ${pick("two-line poem", "text message", "pick-up line")} about ${if (pair) "your partner" else "someone here"} and read it out."
                }
            "Explicit" ->
                if (pair) when (Random.nextInt(8)) {
                    0 -> "Kiss and tease my ${part()} for ${num(20, 30, 45, 60)} seconds."
                    1 -> "Whisper in my ear, in detail, exactly what you want to do to me tonight."
                    2 -> "Give me a ${num(30, 45, 60)}-second lap dance."
                    3 -> "Take off one item of clothing, then guide my hand to where you want to be touched."
                    4 -> "Describe, step by step, how you'd undress me ${place()}."
                    5 -> "Blindfold me and tease my ${part()} with ${pick("your fingertips", "an ice cube", "a feather", "your lips", "your breath")} for ${num(30, 45, 60)} seconds."
                    6 -> "Tell me, in the dirtiest voice you've got, what you're going to do to me when we're alone."
                    else -> "Use only your mouth to explore my ${part()} for ${num(20, 30, 45)} seconds."
                } else when (Random.nextInt(6)) {
                    0 -> "Whisper the dirtiest thing you can think of to $agree."
                    1 -> "Kiss $agree on the ${kissPart()} for ${num(10, 15, 20)} seconds."
                    2 -> "Give $agree a ${num(20, 30, 45)}-second lap dance with your clothes on."
                    3 -> "Take off one item of clothing, then describe what you'd do next."
                    4 -> "Describe, in detail, how you'd seduce $other, if they agree to hear it."
                    else -> "Slow-dance with $agree, bodies close, for ${num(30, 45, 60)} seconds."
                }
            else -> ""
        }
    }
}

// The loser's "ultimate dare" once someone reaches the match points.
object Ultimate {
    private val pair = mapOf(
        "Real Life" to listOf(
            "Do 50 squats, then hold a wall sit for 60 seconds.",
            "Run on the spot with high knees for 2 minutes, then do 20 push-ups.",
            "Hold a 90 second plank, then do 30 burpees.",
            "Sprint up and down the stairs or hallway 10 times, then give your winner a 5 minute massage.",
            "Carry your winner across the room on your back, then do 20 lunges while they time you."
        ),
        "Nasty" to listOf(
            "Take a 60 second cold shower without a sound, then do 30 jumping jacks.",
            "Let your winner pour a bowl of ice water over your head, then do 40 squats.",
            "Eat a spoonful of the winner's chosen nasty mix (check allergies first), then do 30 jumping jacks.",
            "Let your winner draw all over your face and torso with washable marker, then do 30 push-ups.",
            "Wear whatever silly outfit your winner picks and dance for 3 minutes."
        ),
        "Naughty" to listOf(
            "Give your winner a 5 minute lap dance, with them choosing the song.",
            "Be your winner's servant for 15 minutes: fetch, fan and feed them.",
            "Carry your winner to the bedroom, then kiss them everywhere they choose for 2 minutes.",
            "Do 30 squats while your winner kisses you every time you stand up.",
            "Do a 3 minute workout of your winner's design, wearing only what they choose."
        ),
        "Suggestive" to listOf(
            "Strip to your underwear and do a 3 minute workout your winner designs.",
            "Give your winner a slow, oiled massage of their choice for 10 minutes.",
            "Be blindfolded and led around the room by your winner, then let them kiss you wherever they choose for 3 minutes.",
            "Slow-dance body to body for a full song, with your winner leading and giving the instructions.",
            "Hold a plank while your winner teases you with a feather or fingertips, and every time you drop, add a minute."
        ),
        "Explicit" to listOf(
            "For the next 15 minutes you belong to your winner: do exactly what they ask, within your agreed limits.",
            "Strip, then please your winner however they command for 10 minutes, with them deciding when it stops.",
            "Be blindfolded or tied up (agree it first) and let your winner tease you for 10 minutes, with no finishing until they say so.",
            "Give your winner a full body massage that ends wherever they want it to end.",
            "Hold a plank while your winner teases you, and every time you drop, they add a minute and you add a layer of clothing less."
        )
    )

    private val group = mapOf(
        "Real Life" to listOf(
            "Do 50 squats, then hold a wall sit for 60 seconds while the group counts.",
            "Run on the spot with high knees for 2 minutes, then do 20 push-ups.",
            "Hold a 90 second plank, then do 30 burpees.",
            "Sprint up and down the stairs or hallway 10 times.",
            "Carry the winner across the room on your back, then do 20 lunges."
        ),
        "Nasty" to listOf(
            "Take a 60 second cold shower without a sound, then do 30 jumping jacks.",
            "Let the winner pour a bowl of ice water over your head, then do 40 squats.",
            "Eat a spoonful of the group's chosen nasty mix (check allergies first), then do 30 jumping jacks.",
            "Let the group draw all over your face and arms with washable marker, then do 30 push-ups.",
            "Wear whatever silly outfit the group picks and dance for 3 minutes."
        ),
        "Naughty" to listOf(
            "Give the winner a 3 minute dance of their choice, with the group choosing the song.",
            "Be the winner's servant for 15 minutes: fetch, fan and feed them.",
            "Do 30 squats while everyone else cheers, and the winner gets to name one more dare.",
            "Carry the winner around the room, then give them a 2 minute shoulder massage.",
            "Do a 3 minute workout the group designs, all while keeping eye contact with the winner."
        ),
        "Suggestive" to listOf(
            "Give the winner a slow 5 minute shoulder and back massage, with the group picking the music.",
            "Do a sensual 3 minute dance for the winner, removing two items of clothing along the way.",
            "Be blindfolded and let the winner feed you and lead you around the room.",
            "Hold a 60 second plank while the group whispers what they'd do to you.",
            "Slow-dance with the winner for a full song, with the winner leading."
        ),
        "Explicit" to listOf(
            "Give the winner a slow lap dance in front of everyone, then whisper your dirtiest line in their ear.",
            "Do 20 push-ups while the winner sits on your back (only if you both agree), then kiss their neck.",
            "Be blindfolded and let the winner feed you and kiss your neck for 2 minutes in front of the group, if you both agree.",
            "Perform a sensual 3 minute dance for the winner, removing two items of clothing along the way.",
            "Hold a 60 second plank while the group whispers the dirtiest things they'd do to you."
        )
    )

    fun pick(level: String, isPair: Boolean): String {
        val src = if (isPair) pair else group
        val list = src[level] ?: src["Real Life"].orEmpty()
        return list.random()
    }
}
