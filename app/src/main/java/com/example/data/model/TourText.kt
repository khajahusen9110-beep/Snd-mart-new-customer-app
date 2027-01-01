package com.example.data.model

/** First-visit tour text in English and Kannada. {0}, {1} ... are filled in by [t]. */
object TourText {
    private val en = mapOf(
        "tourSkip" to "Skip", "tourNext" to "Next", "tourStart" to "Start shopping",
        "tourWelcomeT" to "Welcome to Myzaar",
        "tourWelcomeB" to "Fresh groceries and hot food from local hotels, delivered to your door in Sindhanur.",
        "tourHelperT" to "New: Quick Helper",
        "tourHelperB" to "Need a hand for a short while? Book a nearby helper for 30, 60 or 90 minutes and pay only for the time you use.",
        "tourTryHelper" to "Try Quick Helper",
        "tourWaT" to "Help on WhatsApp",
        "tourWaB" to "Track your order, report a problem or talk to our team in a WhatsApp chat.",
        "tourRewardsT" to "Rewards and savings",
        "tourRewardsB" to "Scratch cards, cashback in your wallet and Refer & Earn: the more you order, the more you save.",
        // Food and Stores hidden: the tour is about Property and Second-hand only
        "mkWelcomeT" to "Rent, buy or sell near you",
        "mkWelcomeB" to "Homes for rent, plots, PG rooms, bikes, mobiles and more in your town. Posting is free.",
        "mkPostT" to "Post an ad in 3 steps",
        "mkPostB" to "Pick the type, add the price, add 2 photos. Buyers call or chat with you.",
        "mkSafeT" to "Safe and checked",
        "mkSafeB" to "Every seller logs in with a phone number, property posts are checked before they show, and anyone can report a post.",
        "mkStart" to "Start"
    )
    private val kn = mapOf(
        "tourSkip" to "ಬಿಟ್ಟುಬಿಡಿ", "tourNext" to "ಮುಂದೆ", "tourStart" to "ಶಾಪಿಂಗ್ ಶುರು ಮಾಡಿ",
        "tourWelcomeT" to "Myzaar ಗೆ ಸ್ವಾಗತ",
        "tourWelcomeB" to "ಸಿಂಧನೂರಿನಲ್ಲಿ ತಾಜಾ ದಿನಸಿ ಮತ್ತು ಸ್ಥಳೀಯ ಹೋಟೆಲ್‌ಗಳ ಬಿಸಿ ಊಟ ನಿಮ್ಮ ಮನೆ ಬಾಗಿಲಿಗೆ ತಲುಪುತ್ತದೆ.",
        "tourHelperT" to "ಹೊಸದು: ಕ್ವಿಕ್ ಹೆಲ್ಪರ್",
        "tourHelperB" to "ಸ್ವಲ್ಪ ಹೊತ್ತು ಸಹಾಯ ಬೇಕೇ? 30, 60 ಅಥವಾ 90 ನಿಮಿಷಗಳಿಗೆ ಹತ್ತಿರದ ಸಹಾಯಕರನ್ನು ಬುಕ್ ಮಾಡಿ, ಬಳಸಿದ ಸಮಯಕ್ಕೆ ಮಾತ್ರ ಪಾವತಿಸಿ.",
        "tourTryHelper" to "ಕ್ವಿಕ್ ಹೆಲ್ಪರ್ ನೋಡಿ",
        "tourWaT" to "WhatsApp ನಲ್ಲಿ ಸಹಾಯ",
        "tourWaB" to "ಆರ್ಡರ್ ಟ್ರ್ಯಾಕ್ ಮಾಡಿ, ಸಮಸ್ಯೆ ತಿಳಿಸಿ ಅಥವಾ ನಮ್ಮ ತಂಡದೊಂದಿಗೆ WhatsApp ಚಾಟ್‌ನಲ್ಲಿ ಮಾತನಾಡಿ.",
        "tourRewardsT" to "ಬಹುಮಾನ ಮತ್ತು ಉಳಿತಾಯ",
        "tourRewardsB" to "ಸ್ಕ್ರ್ಯಾಚ್ ಕಾರ್ಡ್, ವಾಲೆಟ್‌ನಲ್ಲಿ ಕ್ಯಾಶ್‌ಬ್ಯಾಕ್ ಮತ್ತು ರೆಫರ್ & ಅರ್ನ್: ಹೆಚ್ಚು ಆರ್ಡರ್ ಮಾಡಿದಷ್ಟೂ ಹೆಚ್ಚು ಉಳಿತಾಯ.",
        "mkWelcomeT" to "ಹತ್ತಿರದಲ್ಲೇ ಬಾಡಿಗೆ, ಖರೀದಿ, ಮಾರಾಟ",
        "mkWelcomeB" to "ಬಾಡಿಗೆ ಮನೆ, ಸೈಟ್, PG ರೂಮ್, ಬೈಕ್, ಮೊಬೈಲ್ ಮತ್ತು ಇನ್ನಷ್ಟು ನಿಮ್ಮ ಊರಿನಲ್ಲೇ. ಜಾಹೀರಾತು ಹಾಕುವುದು ಉಚಿತ.",
        "mkPostT" to "3 ಹಂತದಲ್ಲಿ ಜಾಹೀರಾತು",
        "mkPostB" to "ವಿಧ ಆರಿಸಿ, ಬೆಲೆ ಹಾಕಿ, 2 ಫೋಟೋ ಸೇರಿಸಿ. ಖರೀದಿದಾರರು ನಿಮಗೆ ಕರೆ ಅಥವಾ ಚಾಟ್ ಮಾಡುತ್ತಾರೆ.",
        "mkSafeT" to "ಸುರಕ್ಷಿತ ಮತ್ತು ಪರಿಶೀಲಿತ",
        "mkSafeB" to "ಪ್ರತಿ ಮಾರಾಟಗಾರರು ಫೋನ್ ನಂಬರ್‌ನಿಂದ ಲಾಗಿನ್ ಆಗುತ್ತಾರೆ, ಪ್ರಾಪರ್ಟಿ ಜಾಹೀರಾತುಗಳನ್ನು ತೋರಿಸುವ ಮೊದಲು ಪರಿಶೀಲಿಸಲಾಗುತ್ತದೆ, ಯಾರು ಬೇಕಾದರೂ ವರದಿ ಮಾಡಬಹುದು.",
        "mkStart" to "ಶುರು ಮಾಡಿ"
    )

    fun t(lang: String, key: String, vararg args: Any?): String {
        var s = (if (lang == "kn") kn else en)[key] ?: en[key] ?: key
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a?.toString() ?: "") }
        return s
    }
}
