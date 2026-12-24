package com.atollixglobal.inkkeys.ime

/**
 * Offline word + emoji suggestions. Plain word lists on the phone —
 * no network, no learning from password fields, nothing leaves the device.
 */
object Suggestions {

    data class Item(val text: String, val isEmoji: Boolean = false)

    val startersEn = listOf("Hello", "Thanks", "Bhai")
    val startersHi = listOf("नमस्ते", "धन्यवाद", "भाई")

    /** Word → emoji. Exact match puts the emoji pill first. */
    private val emojiWords: Map<String, String> = linkedMapOf(
        "love" to "❤️", "heart" to "❤️", "happy" to "😊", "smile" to "😊",
        "laugh" to "😂", "funny" to "😂", "sad" to "😢", "cry" to "😢",
        "angry" to "😠", "wow" to "😮", "cool" to "😎", "sleep" to "😴",
        "think" to "🤔", "fire" to "🔥", "star" to "⭐", "moon" to "🌙",
        "sun" to "☀️", "rain" to "🌧️", "flower" to "🌸", "rose" to "🌹",
        "cat" to "🐱", "dog" to "🐶", "bird" to "🐦", "fish" to "🐟",
        "india" to "🇮🇳", "music" to "🎵", "song" to "🎵", "book" to "📚",
        "coffee" to "☕", "tea" to "🍵", "food" to "🍲", "pizza" to "🍕",
        "cake" to "🎂", "birthday" to "🎂", "party" to "🎉", "gift" to "🎁",
        "thanks" to "🙏", "thank" to "🙏", "please" to "🙏", "ok" to "👍",
        "yes" to "👍", "no" to "👎", "good" to "👍", "great" to "🎉",
        "hello" to "👋", "hi" to "👋", "bye" to "👋", "morning" to "🌅",
        "night" to "🌙", "home" to "🏠", "work" to "💼", "money" to "💰",
        "phone" to "📱", "car" to "🚗", "train" to "🚆", "plane" to "✈️",
        "school" to "🏫", "study" to "📖", "write" to "✍️", "letter" to "✉️",
        "time" to "⏰", "clock" to "🕐", "bell" to "🔔", "key" to "🔑",
        "idea" to "💡", "light" to "💡", "water" to "💧", "tree" to "🌳",
        "cricket" to "🏏", "football" to "⚽", "game" to "🎮", "movie" to "🎬",
        "photo" to "📷", "camera" to "📷", "friend" to "🤝", "family" to "👨‍👩‍👧",
        "baby" to "👶", "king" to "👑", "queen" to "👑", "god" to "🙏",
        "temple" to "🛕", "pray" to "🙏", "peace" to "🕊️", "luck" to "🍀",
        "win" to "🏆", "winner" to "🏆", "best" to "🏆", "new" to "✨",
        "magic" to "✨", "dream" to "💭", "fly" to "🕊️", "fast" to "⚡",
    )

    // 300+ common English words, most useful first (prefix match keeps
    // this order), plus the Hinglish words people actually type.
    private val enWords: List<String> = """
        the and you hello friend thanks please good morning night india
        keyboard typewriter love happy family home work today tomorrow
        bhai dost kaise accha shukriya namaste hai nahi karo kya mein
        time people way day man thing woman life child world school state
        family student group country problem hand part place case week
        company system program question night point government number
        money story fact month lot right study book eye job word business
        issue side kind head house service friend father power hour game
        line end member law car city community name team minute idea body
        back parent face others level office door health person art war
        history party result change morning reason research girl boy moment
        air teacher force education love person process music market sense
        nation plan product morning window culture chance brother sister
        mother village town road shop price water food tea coffee phone
        message call photo video song movie cricket match player team
        win happy birthday congratulations welcome sorry excuse listen
        speak write read learn teach help support share send receive
        open close start stop wait come going gone see look watch hear
        know think feel want need like make take give find tell become
        leave put mean keep let begin seem talk turn show hear play run
        move live bring happen stand lose pay meet include continue set
        learn change lead understand follow watch stop create speak allow
        add spend grow open walk teach offer remember consider appear buy
        serve die send build stay fall cut reach kill remain suggest raise
        pass sell require report decide pull return explain hope develop
        carry break receive agree support hit produce eat cover catch draw
        choose cause point listen realize place close involve seek throw
        little very after thing our just name good sentence man think say
        great where help through much before line right too mean old any
        same tell boy follow came want show also around form three small
        set put end does another large must big even such because turn here
        why ask went men read need land different home us move try kind
        hand picture again change off play spell air away animal house
        point page letter mother answer found study still learn should
        world high every near add food between own below country plant
        last school father keep tree never start city earth eye light
        thought head under story saw left few while along might close
        something seem next hard open example begin life always those both
        paper together got group often run important children side feet
        car mile night walk white sea began grow took river four carry
        state once book hear stop without second later miss idea enough
        eat face watch far indian really almost let above girl sometimes
        mountains cut young talk soon list song being leave family body
        music color stand sun questions fish area mark dog horse birds
        problem complete room knew since ever piece told usually friends
        easy heard order red door sure become top ship across today during
        short better best however low hours black products happened whole
        measure remember early waves reached listen wind rock space covered
        fast several hold himself toward five step morning passed vowel
        true hundred against pattern numeral table north slowly money map
        busy pulled draw voice seen cold cried plan notice south sing war
        ground fall king town unit figure certain field travel wood fire
        upon done english road half ten fly gave box finally wait correct
        oh quickly person became produce fact street inch multiply nothing
        course stay wheel full force blue object decide surface deep moon
        island foot system busy test record boat common gold possible plane
        stead dry wonder laugh thousand ago ran check game shape equate
        hot miss brought heat snow tire bring yes distant fill east paint
        language among grand ball yet wave drop heart present heavy dance
        engine position arm wide sail material size vary settle speak
        weight general ice matter circle pair include divide syllable felt
        perhaps pick sudden count square reason length represent art subject
        region energy hunt probable bed brother egg ride cell believe
        fraction forest sit race window store summer train sleep prove lone
        leg exercise wall catch mount wish sky board joy winter sat written
        wild instrument kept glass grass cow job edge sign visit past soft
        fun bright gas weather month million bear finish happy hope flower
        clothe strange gone jump baby eight village meet root buy raise
        solve metal whether push seven paragraph third shall held hair
        describe cook floor either result burn hill safe cat century consider
        type law bit coast copy phrase silent tall sand soil roll temperature
        finger industry value fight lie beat excite natural view sense ear
        else quite broke case middle kill son lake moment scale loud spring
        observe child straight consonant nation dictionary milk speed method
        organ pay age section dress cloud surprise quiet stone tiny climb
        cool design poor lot experiment bottom key iron single stick flat
        twenty skin smile crease hole trade melody trip office receive row
        mouth exact symbol die least trouble shout except wrote seed tone
        join suggest clean break lady yard rise bad blow oil blood touch
        grew cent mix team wire cost lost brown wear garden equal sent
        choose fell fit flow fair bank collect save control decimal ear
        else quite broke case middle kill son lake moment scale loud
        delhi mumbai kolkata chennai bangalore hyderabad pune jaipur
        lucknow patna ranchi godda jharkhand bihar assam punjab gujarat
        rajasthan kerala karnataka tamil telugu marathi bengali urdu
        rupee paisa bank account payment order delivery address mobile
        recharge internet website application download upload password
        login register offer discount free price cheap costly market
        """.trim().split(Regex("\\s+")).distinct()

    // 50+ common Hindi words.
    private val hiWords: List<String> = """
        नमस्ते धन्यवाद भाई कैसे अच्छा भारत दोस्त घर आज कल शुक्रिया परिवार
        माँ पिता बहन बेटा बेटी गाँव शहर स्कूल काम पैसा समय दिन रात सुबह
        शाम खाना पानी चाय किताब फोन संदेश प्यार खुशी जीवन लोग देश
        राज्य जिला गली बाजार दुकान सड़क गाड़ी रेल हवाई जहाज बारिश
        धूप हवा पेड़ फूल नदी पहाड़ समुद्र आकाश सूरज चाँद तारा
        अच्छा बहुत ठीक सही गलत नया पुराना बड़ा छोटा सुंदर तेज धीरे
        जल्दी अभी बाद में पहले यहाँ वहाँ कहाँ कब क्यों क्या कौन
        मेरा तेरा हमारा तुम्हारा उसका सब कुछ कोई नहीं हाँ
        कृपया माफ कीजिए स्वागत बधाई शुभकामनाएँ जन्मदिन त्योहार
        क्रिकेट खेल गाना फिल्म फोटो वीडियो कंप्यूटर मोबाइल इंटरनेट
        """.trim().split(Regex("\\s+")).distinct()

    /** Hindi word → emoji (exact or prefix, same rule as English). */
    private val emojiWordsHi: Map<String, String> = linkedMapOf(
        "प्यार" to "❤️", "खुशी" to "😊", "धन्यवाद" to "🙏", "शुक्रिया" to "🙏",
        "भाई" to "🤝", "दोस्त" to "🤝", "घर" to "🏠", "भारत" to "🇮🇳",
        "चाय" to "🍵", "खाना" to "🍲", "गाना" to "🎵", "फूल" to "🌸",
        "बारिश" to "🌧️", "सूरज" to "☀️", "चाँद" to "🌙", "आग" to "🔥",
        "पैसा" to "💰", "फोन" to "📱", "किताब" to "📚", "क्रिकेट" to "🏏",
        "जन्मदिन" to "🎂", "बधाई" to "🎉", "नमस्ते" to "🙏", "माँ" to "❤️",
    )

    /**
     * Emoji for the word being typed: exact match first, otherwise a
     * prefix of at least 2 letters ("lov" already offers ❤️, the user
     * should not have to finish "love" to see it). The shortest
     * matching word wins so "thank" beats "thanks" for "than".
     */
    private fun emojiFor(word: String, hindi: Boolean): String? {
        val map = if (hindi) emojiWordsHi else emojiWords
        val needle = if (hindi) word else word.lowercase()
        map[needle]?.let { return it }
        if (needle.length < 2) return null
        return map.entries
            .filter { it.key.startsWith(needle) }
            .minByOrNull { it.key.length }
            ?.value
    }

    /**
     * Up to 3 pills for the word being typed.
     * Empty word → starter pills. Emoji word (exact or prefix) → emoji
     * pill first, then dictionary completions (exact word excluded).
     */
    fun suggest(word: String, hindi: Boolean): List<Item> {
        if (word.isEmpty()) {
            return (if (hindi) startersHi else startersEn).map { Item(it) }
        }
        val out = mutableListOf<Item>()
        emojiFor(word, hindi)?.let { out += Item(it, isEmoji = true) }
        val dict = if (hindi) hiWords else enWords
        val needle = if (hindi) word else word.lowercase()
        val capitalise = !hindi && word.firstOrNull()?.isUpperCase() == true
        for (candidate in dict) {
            if (out.size >= 3) break
            if (candidate == needle) continue
            if (candidate.startsWith(needle)) {
                val text = if (capitalise) {
                    candidate.replaceFirstChar { it.uppercaseChar() }
                } else {
                    candidate
                }
                if (out.none { it.text == text }) out += Item(text)
            }
        }
        return out
    }

    /**
     * Next-letter probabilities for the word being typed, from the same
     * offline dictionary: for every dictionary word that starts with
     * [word], count the letter that comes next. The keyboard uses this
     * to give likely next letters a slightly bigger invisible hitbox
     * (up to +16%), so borderline taps on round keys land on the letter
     * the language expects. Tap Map learns the hand; this learns the
     * language — together they resolve the tap.
     *
     * Returns lowercase letter → boost in 0..0.16. Empty when the word
     * is empty or nothing in the dictionary continues it.
     */
    fun nextLetterBoost(word: String, hindi: Boolean): Map<Char, Float> {
        if (word.isEmpty()) return emptyMap()
        val dict = if (hindi) hiWords else enWords
        val needle = if (hindi) word else word.lowercase()
        val counts = mutableMapOf<Char, Int>()
        var total = 0
        for (candidate in dict) {
            if (candidate.length > needle.length && candidate.startsWith(needle)) {
                val next = candidate[needle.length].lowercaseChar()
                counts[next] = (counts[next] ?: 0) + 1
                total++
            }
        }
        if (total == 0) return emptyMap()
        return counts.mapValues { (_, count) -> 0.16f * count / total }
    }
}
