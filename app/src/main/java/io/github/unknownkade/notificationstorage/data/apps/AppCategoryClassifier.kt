package io.github.unknownkade.notificationstorage.data.apps

import android.content.pm.ApplicationInfo

/**
 * Sorts an app into an [AppCategory]. In order: a list of well-known apps, words in the package
 * name, the category the app declares in its manifest, then whether it is a system app.
 */
object AppCategoryClassifier {

    fun classify(packageName: String, declaredCategory: Int, isSystemApp: Boolean): AppCategory {
        KNOWN_APPS[packageName]?.let { return it }
        KNOWN_PREFIXES.firstOrNull { packageName.startsWith(it.first) }?.let { return it.second }
        val name = packageName.lowercase()
        KEYWORDS.firstOrNull { (words, _) -> words.any { it in name } }?.let { return it.second }
        declaredCategory(declaredCategory)?.let { return it }
        return if (isSystemApp) AppCategory.SYSTEM else AppCategory.OTHER
    }

    private fun declaredCategory(category: Int): AppCategory? = when (category) {
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
        ApplicationInfo.CATEGORY_AUDIO,
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        else -> null
    }

    private val KNOWN_APPS: Map<String, AppCategory> = buildMap {
        fun put(category: AppCategory, vararg packages: String) = packages.forEach { put(it, category) }

        put(
            AppCategory.MESSAGING,
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms",
            "com.facebook.orca", "com.facebook.mlite", "jp.naver.line.android", "com.kakao.talk",
            "com.discord", "com.google.android.apps.messaging", "com.viber.voip", "com.skype.raider",
            "com.microsoft.teams", "com.Slack", "com.tencent.mm", "com.google.android.apps.tachyon",
            "com.google.android.apps.dynamite", "us.zoom.videomeetings", "com.google.android.dialer",
            "com.android.server.telecom", "com.samsung.android.incallui", "im.vector.app",
            "com.wire", "chat.rocket.android", "com.truecaller",
        )
        put(
            AppCategory.EMAIL,
            "com.google.android.gm", "com.microsoft.office.outlook", "com.yahoo.mobile.client.android.mail",
            "ch.protonmail.android", "com.samsung.android.email.provider", "com.fsck.k9",
            "com.nhn.android.mail", "net.daum.android.mail", "com.readdle.spark", "com.easilydo.mail",
        )
        put(
            AppCategory.SOCIAL,
            "com.instagram.android", "com.instagram.barcelona", "com.facebook.katana", "com.facebook.lite",
            "com.twitter.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
            "com.reddit.frontpage", "com.linkedin.android", "com.pinterest", "com.snapchat.android",
            "com.nhn.android.band", "xyz.blueskyweb.app", "org.joinmastodon.android", "com.tumblr",
            "com.kakao.story", "com.vkontakte.android", "com.sina.weibo", "com.everytime.v2",
            "com.bereal.ft", "com.quora.android",
        )
        put(
            AppCategory.SHOPPING,
            "com.amazon.mShop.android.shopping", "com.coupang.mobile", "com.ebay.mobile",
            "com.alibaba.aliexpresshd", "com.einnovation.temu", "com.zzkko", "com.etsy.android",
            "com.ebay.kr.gmarket", "com.ebay.kr.auction", "kr.co.ssg", "com.elevenst", "com.wemakeprice", "com.tmon", "com.musinsa.store",
            "com.kurly.delivery", "com.nhn.android.shopping", "com.sampleapp", "com.baemin", "com.walmart.android", "com.target.ui", "com.shopify.arrive",
            "com.contextlogic.wish", "com.mercari", "com.vinted", "com.ubercab.eats",
            "com.dd.doordash", "com.grubhub.android", "com.yogiyo.android", "com.coupang.mobile.eats",
            "com.towneers.www", "com.daangn.daangn",
        )
        put(
            AppCategory.FINANCE,
            "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.authy.authy",
            "com.x8bit.bitwarden", "com.agilebits.onepassword", "com.lastpass.lpandroid",
            "com.dashlane", "proton.android.pass", "com.google.android.apps.walletnfcrel",
            "com.paypal.android.p2pmobile", "com.venmo", "com.squareup.cash", "com.revolut.revolut",
            "com.transferwise.android", "viva.republica.toss", "com.kakaobank.channel",
            "com.kakaopay.app", "com.nhnent.payapp", "com.kbstar.kbbank", "com.shinhan.sbanking",
            "com.wooribank.smart.npib", "com.hanabank.ebk.channel.android.hananbank",
            "nh.smart.banking", "com.ibk.android.ionebank", "com.kbankwith.smartbank",
            "com.samsung.android.spay", "com.coinbase.android", "com.binance.dev", "com.robinhood.android",
            "com.chase.sig.android", "com.infonow.bofa", "com.wf.wellsfargomobile", "com.konylabs.capitalone",
            "com.americanexpress.android.acctsvcs.us", "com.monzo.android", "com.starlingbank.android",
            "com.dunamu.exchange", "com.btckorea.bithumb", "com.dunamu.stockplus",
        )
        put(
            AppCategory.NEWS,
            "com.google.android.apps.magazines", "flipboard.app", "com.nytimes.android",
            "bbc.mobile.news.ww", "com.cnn.mobile.android.phone", "com.guardian", "com.medium.reader",
            "com.microsoft.amp.apps.bingnews",
        )
        put(
            AppCategory.MEDIA,
            "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.spotify.music",
            "com.netflix.mediaclient", "com.disney.disneyplus", "com.google.android.apps.photos",
            "tv.twitch.android.app", "com.amazon.avod.thirdpartyclient", "com.apple.android.music",
            "com.soundcloud.android", "com.iloen.melon", "com.kt.android.genie", "com.naver.vibe",
            "net.daum.android.tistoryapp", "com.nhn.android.naverwebtoon", "com.kakao.page",
            "com.wavve.player", "net.cj.cjhv.gs.tving", "com.frograms.wplay", "com.google.android.apps.podcasts",
        )
        put(
            AppCategory.PRODUCTIVITY,
            "com.google.android.calendar", "com.samsung.android.calendar", "com.google.android.keep",
            "com.google.android.apps.docs", "com.google.android.apps.tasks", "com.notion.id",
            "com.todoist", "com.microsoft.todos", "com.trello", "com.atlassian.android.jira.core",
            "com.asana.app", "com.evernote", "com.dropbox.android", "com.microsoft.skydrive",
            "com.github.android", "com.openai.chatgpt", "com.anthropic.claude", "com.figma.mirror",
            "com.google.android.apps.bard", "com.linear", "com.clickup.app", "com.nhn.android.ndrive",
            "com.google.android.deskclock", "com.sec.android.app.clockpackage",
        )
        put(
            AppCategory.TRAVEL,
            "com.google.android.apps.maps", "com.ubercab", "com.lyft.android", "com.airbnb.android",
            "com.booking", "com.expedia.bookings", "com.nhn.android.nmap", "net.daum.android.map",
            "com.kakao.taxi", "com.skt.tmap.ku", "com.waze", "com.tripadvisor.tripadvisor",
            "com.agoda.mobile.consumer", "com.yanolja.android",
        )
        put(AppCategory.SYSTEM, "android", "com.android.systemui", "com.android.vending", "com.google.android.gms")
    }

    /** Package prefixes for app families that publish many packages. */
    private val KNOWN_PREFIXES: List<Pair<String, AppCategory>> = listOf(
        "com.kakaobank." to AppCategory.FINANCE,
        "com.kbcard." to AppCategory.FINANCE,
        "com.shinhancard." to AppCategory.FINANCE,
        "com.hyundaicard." to AppCategory.FINANCE,
        "com.samsungcard." to AppCategory.FINANCE,
        "com.lottecard." to AppCategory.FINANCE,
        "com.supercell." to AppCategory.GAMES,
        "com.king." to AppCategory.GAMES,
        "com.netmarble." to AppCategory.GAMES,
        "com.nexon." to AppCategory.GAMES,
        "com.ncsoft." to AppCategory.GAMES,
        "com.nianticlabs." to AppCategory.GAMES,
    )

    /**
     * Words in the package name, checked in this order. Finance comes first so that a bank's
     * "messenger" or "shop" app stays out of the history by default.
     */
    private val KEYWORDS: List<Pair<List<String>, AppCategory>> = listOf(
        listOf("bank", "authenticator", "password", "bitwarden", "keepass", "wallet", ".otp", "otp.", "card.app", "securities", "stock") to AppCategory.FINANCE,
        listOf("messenger", "messaging", ".sms", "sms.", ".mms", "dialer", "telecom", "incallui", "contacts") to AppCategory.MESSAGING,
        listOf("mail") to AppCategory.EMAIL,
        listOf("shop", "store.", ".mall", "market") to AppCategory.SHOPPING,
        listOf("news") to AppCategory.NEWS,
        listOf("game") to AppCategory.GAMES,
        listOf("music", "video", "player", "camera", "gallery", "photo", "podcast") to AppCategory.MEDIA,
        listOf("calendar", "notes", "todo", "clock") to AppCategory.PRODUCTIVITY,
        listOf(".maps", "navi", "taxi", "transit", "travel") to AppCategory.TRAVEL,
    )
}
