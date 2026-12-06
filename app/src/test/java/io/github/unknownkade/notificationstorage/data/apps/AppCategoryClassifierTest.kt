package io.github.unknownkade.notificationstorage.data.apps

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategoryClassifierTest {

    private fun classify(
        packageName: String,
        declared: Int = ApplicationInfo.CATEGORY_UNDEFINED,
        system: Boolean = false,
    ) = AppCategoryClassifier.classify(packageName, declared, system)

    @Test
    fun `well-known apps get their type`() {
        assertEquals(AppCategory.MESSAGING, classify("com.kakao.talk"))
        assertEquals(AppCategory.MESSAGING, classify("com.whatsapp"))
        assertEquals(AppCategory.EMAIL, classify("com.google.android.gm", system = true))
        assertEquals(AppCategory.SOCIAL, classify("com.instagram.android"))
        assertEquals(AppCategory.SHOPPING, classify("com.coupang.mobile"))
        assertEquals(AppCategory.FINANCE, classify("viva.republica.toss"))
        assertEquals(AppCategory.FINANCE, classify("com.google.android.apps.authenticator2"))
    }

    @Test
    fun `the known list wins over the declared category`() {
        assertEquals(AppCategory.MESSAGING, classify("com.discord", declared = ApplicationInfo.CATEGORY_SOCIAL))
    }

    @Test
    fun `package name words pick a type`() {
        assertEquals(AppCategory.FINANCE, classify("com.example.mybank"))
        assertEquals(AppCategory.FINANCE, classify("com.example.authenticator"))
        assertEquals(AppCategory.MESSAGING, classify("com.samsung.android.messaging", system = true))
        assertEquals(AppCategory.EMAIL, classify("com.example.mailclient"))
        assertEquals(AppCategory.SHOPPING, classify("com.example.shopping"))
    }

    @Test
    fun `finance words win over other words`() {
        assertEquals(AppCategory.FINANCE, classify("com.example.bank.messenger"))
    }

    @Test
    fun `declared manifest category is used when nothing else matches`() {
        assertEquals(AppCategory.GAMES, classify("com.example.puzzle", declared = ApplicationInfo.CATEGORY_GAME))
        assertEquals(AppCategory.SOCIAL, classify("com.example.circle", declared = ApplicationInfo.CATEGORY_SOCIAL))
        assertEquals(AppCategory.MEDIA, classify("com.example.tunes", declared = ApplicationInfo.CATEGORY_AUDIO))
        assertEquals(AppCategory.TRAVEL, classify("com.example.route", declared = ApplicationInfo.CATEGORY_MAPS))
    }

    @Test
    fun `unmatched apps fall back to system or other`() {
        assertEquals(AppCategory.SYSTEM, classify("com.example.oemservice", system = true))
        assertEquals(AppCategory.OTHER, classify("com.example.thing"))
        assertEquals(AppCategory.SYSTEM, classify("android"))
    }
}
