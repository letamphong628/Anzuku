package com.anzuku.toolkit.data.debloat

import com.anzuku.toolkit.domain.model.DebloatSafetyLevel

/**
 * Curated offline safety classifier for Android system & OEM bloatware packages.
 */
object DebloatSafetyCatalog {

    private val expertExactPackages = setOf(
        "android",
        "com.anzuku.toolkit",
        "moe.shizuku.privileged.api",
        "me.weishu.kernelsu",
        "com.topjohnwu.magisk",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.providers.settings",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.android.providers.contacts",
        "com.android.providers.downloads",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.vending",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.android.networkstack",
        "com.google.android.networkstack",
        "com.android.captiveportallogin",
        "com.google.android.captiveportallogin",
        "com.android.shell",
        "com.android.se",
        "com.android.webview",
        "com.google.android.webview",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin",
        "com.miui.home",
        "com.miui.securitycenter",
        "com.sec.android.app.launcher",
        "com.android.launcher3",
        "com.oppo.launcher",
        "com.bbk.launcher2"
    )

    private val expertPrefixes = listOf(
        "com.android.internal.",
        "com.qualcomm.qti.telephony",
        "com.mediatek.telephony"
    )

    private val recommendedExactPackages = setOf(
        // Meta / Social stubs
        "com.facebook.katana",
        "com.facebook.system",
        "com.facebook.appmanager",
        "com.facebook.services",
        "com.facebook.orca",
        "com.instagram.android",
        // Xiaomi / MIUI / HyperOS bloat
        "com.miui.analytics",
        "com.miui.msa.global",
        "com.miui.daemon",
        "com.miui.bugreport",
        "com.miui.yellowpage",
        "com.miui.player",
        "com.miui.videoplayer",
        "com.miui.hybrid",
        "com.miui.miservice",
        "com.miui.cloudservice",
        "com.miui.cloudbackup",
        "com.miui.compass",
        "com.miui.notes",
        "com.mi.globalbrowser",
        "com.xiaomi.mipicks",
        "com.xiaomi.glgm",
        "com.xiaomi.joyose",
        "com.xiaomi.payment",
        "com.xiaomi.midrop",
        // Samsung bloat & partner preloads
        "com.samsung.android.bixby.agent",
        "com.samsung.android.bixby.wakeup",
        "com.samsung.android.app.spage",
        "com.samsung.android.game.gamehome",
        "com.samsung.android.game.gametools",
        "com.samsung.android.arzone",
        "com.samsung.android.kidsinstaller",
        "com.samsung.android.app.tips",
        "com.samsung.android.scloud",
        "com.samsung.android.mobileservice",
        "com.samsung.android.app.watchmanagerstub",
        "com.samsung.android.mdx",
        "com.samsung.android.mateagent",
        "com.microsoft.skydrive",
        "com.microsoft.appmanager",
        "com.linkedin.android",
        // OPPO / Realme / OnePlus bloat
        "com.heytap.browser",
        "com.heytap.market",
        "com.heytap.cloud",
        "com.heytap.music",
        "com.heytap.pictorial",
        "com.coloros.gamespace",
        "com.coloros.compass2",
        "com.oplus.games",
        "com.nearme.gamecenter",
        "com.nearme.statistics.rom",
        "com.oppo.quicksearchbox",
        "com.oneplus.brickmode",
        // Vivo / iQOO bloat
        "com.vivo.browser",
        "com.vivo.appstore",
        "com.vivo.game",
        "com.vivo.Tips",
        "com.vivo.weather",
        "com.vivo.easyshare",
        "com.bbk.account",
        "com.iqoo.engineermode",
        // Optional Google preloads
        "com.google.android.apps.tachyon",
        "com.google.android.videos",
        "com.google.android.music",
        "com.google.android.apps.youtube.music",
        "com.google.android.apps.podcasts",
        "com.google.android.apps.magazines",
        "com.google.android.apps.books",
        "com.google.android.apps.docs",
        "com.google.android.apps.wellbeing",
        "com.google.android.feedback",
        "com.google.android.marvin.talkback",
        "com.google.ar.core",
        "com.google.android.youtube",
        "com.android.chrome",
        // Partner stubs
        "com.netflix.partner.activation",
        "com.netflix.mediaclient",
        "com.spotify.music",
        "com.amazon.mShop.android.shopping",
        "com.booking",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill"
    )

    private val recommendedPrefixes = listOf(
        "com.facebook.",
        "com.aura.oobe.",
        "com.ironsource.appcloud.oobe"
    )

    fun isSelfProtected(packageName: String): Boolean {
        return packageName == "com.anzuku.toolkit" || packageName == "moe.shizuku.privileged.api"
    }

    fun classify(packageName: String, isSystemApp: Boolean): DebloatSafetyLevel {
        if (packageName in expertExactPackages || expertPrefixes.any { packageName.startsWith(it) }) {
            return DebloatSafetyLevel.EXPERT
        }
        if (packageName in recommendedExactPackages || recommendedPrefixes.any { packageName.startsWith(it) }) {
            return DebloatSafetyLevel.RECOMMENDED
        }
        return if (isSystemApp) DebloatSafetyLevel.CAUTION else DebloatSafetyLevel.USER
    }
}
