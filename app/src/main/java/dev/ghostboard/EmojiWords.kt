package dev.ghostboard

/** Word → emoji suggestions, English and Hinglish/Pinglish. */
object EmojiWords {
    private val MAP: Map<String, String> = """
        love ❤️|pyaar ❤️|pyar ❤️|heart ❤️|dil ❤️|happy 😊|khush 😊|smile 😊|sad 😢|dukhi 😢|cry 😭|rona 😭|lol 😂|haha 😂|funny 😂
        angry 😠|gussa 😠|cool 😎|mast 😎|wow 😮|ok 👌|okay 👌|thik 👌|theek 👌|yes 👍|haan 👍|no 👎|nahi 👎|thanks 🙏|thank 🙏
        shukriya 🙏|dhanyavaad 🙏|please 🙏|sorry 😔|party 🎉|congrats 🎉|congratulations 🎉|badhai 🎉|birthday 🎂|cake 🎂
        pizza 🍕|burger 🍔|coffee ☕|chai ☕|tea ☕|food 🍽️|khana 🍲|beer 🍺|wine 🍷|water 💧|paani 💧|pani 💧|fire 🔥|hot 🔥
        sun ☀️|rain 🌧️|baarish 🌧️|snow ❄️|cold 🥶|thand 🥶|night 🌙|raat 🌙|sleep 😴|neend 😴|tired 😩|sick 🤒|bimaar 🤒
        home 🏠|ghar 🏠|car 🚗|gaadi 🚗|bus 🚌|train 🚆|plane ✈️|flight ✈️|travel 🧳|money 💰|paisa 💰|paise 💰|work 💼|kaam 💼
        office 🏢|school 🏫|book 📚|music 🎵|gaana 🎵|movie 🎬|film 🎬|game 🎮|cricket 🏏|football ⚽|gym 💪|strong 💪
        dog 🐶|kutta 🐶|cat 🐱|billi 🐱|baby 👶|flower 🌸|phool 🌸|gift 🎁|tohfa 🎁|star ⭐|kiss 😘|hug 🤗|think 🤔|soch 🤔
        idea 💡|time ⏰|late ⏰|phone 📱|call 📞|mail 📧|ghost 👻|secret 🤫|lock 🔒|key 🔑|india 🇮🇳|bhai 🤝|yaar 🤝|friend 🤝
        dost 🤝|diwali 🪔|holi 🎨|eid 🌙|christmas 🎄|rocket 🚀|win 🏆|winner 🏆|shy 😳|sharam 😳|scared 😨|dar 😨
    """.trimIndent().split('|', '\n').map { it.trim() }.filter { ' ' in it }
        .associate { it.substringBefore(' ') to it.substringAfter(' ') }

    fun forWord(w: String): String? = MAP[w.lowercase()]

    /** Emoji for every word that starts with [q], for emoji search. */
    fun starting(q: String) = MAP.filterKeys { it.startsWith(q.lowercase()) }.values.distinct()
}
