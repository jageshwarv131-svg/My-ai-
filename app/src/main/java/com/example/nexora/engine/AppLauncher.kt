package com.example.nexora.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.util.Locale
import kotlin.math.min

data class InstalledAppInfo(
    val appName: String,
    val packageName: String
)

data class AppLaunchResult(
    val success: Boolean,
    val appName: String,
    val packageName: String? = null,
    val errorMessage: String? = null
)

class AppLauncher(private val context: Context) {

    fun getLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }

        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) return@mapNotNull null
                InstalledAppInfo(appName = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    fun launchByPackage(packageName: String, displayName: String? = null): AppLaunchResult {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
            ?: return AppLaunchResult(
                success = false,
                appName = displayName ?: packageName,
                packageName = packageName,
                errorMessage = "${displayName ?: packageName} is not installed or cannot be launched."
            )

        return runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            AppLaunchResult(
                success = true,
                appName = displayName ?: resolveAppName(packageName),
                packageName = packageName
            )
        }.getOrElse { ex ->
            AppLaunchResult(
                success = false,
                appName = displayName ?: packageName,
                packageName = packageName,
                errorMessage = ex.localizedMessage ?: "Failed to launch application."
            )
        }
    }

    fun sendWhatsAppMessage(message: String, phoneNumber: String? = null): AppLaunchResult {
        val cleanMsg = message.trim()
        val cleanPhone = phoneNumber?.filter { it.isDigit() }
        return runCatching {
            if (!cleanPhone.isNullOrBlank()) {
                val uri = Uri.parse("https://wa.me/$cleanPhone?text=${Uri.encode(cleanMsg)}")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, cleanMsg)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(sendIntent)
            }
            AppLaunchResult(success = true, appName = "WhatsApp", packageName = "com.whatsapp")
        }.getOrElse {
            // Fallback to generic share sheet if WhatsApp package is WhatsApp Business or absent
            runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, cleanMsg)
                }
                val chooser = Intent.createChooser(shareIntent, "Send message").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                AppLaunchResult(success = true, appName = "Messaging App")
            }.getOrElse { ex ->
                AppLaunchResult(
                    success = false,
                    appName = "WhatsApp",
                    errorMessage = ex.localizedMessage ?: "Could not open WhatsApp message."
                )
            }
        }
    }

    fun findAndLaunchApp(rawQuery: String): AppLaunchResult {
        val cleaned = normalizeQuery(rawQuery)
        if (cleaned.isBlank()) {
            return AppLaunchResult(
                success = false,
                appName = rawQuery,
                errorMessage = "Please specify which app to open."
            )
        }

        val apps = getLaunchableApps()

        // 1. Exact case-insensitive label match
        val exactMatch = apps.firstOrNull {
            it.appName.lowercase(Locale.ROOT) == cleaned
        }
        if (exactMatch != null) {
            return launchByPackage(exactMatch.packageName, exactMatch.appName)
        }

        // 2. Bilingual alias match (checks known package names + app name keywords)
        val aliasCandidates = bilingualAliases[cleaned].orEmpty()
        for (candidate in aliasCandidates) {
            val matched = apps.firstOrNull {
                val lowerPkg = it.packageName.lowercase(Locale.ROOT)
                val lowerName = it.appName.lowercase(Locale.ROOT)
                lowerPkg == candidate || lowerName == candidate ||
                    lowerPkg.contains(candidate) || lowerName.contains(candidate)
            }
            if (matched != null) {
                return launchByPackage(matched.packageName, matched.appName)
            }
        }

        // 3. Scored partial + Levenshtein fuzzy match across ALL installed apps on device
        val compactQuery = cleaned.replace(" ", "")
        val queryWords = cleaned.split(" ").filter { it.length >= 2 }
        val scoredMatch = apps
            .mapNotNull { app ->
                val lowerName = app.appName.lowercase(Locale.ROOT)
                val compactName = lowerName.replace(" ", "")
                val lowerPkg = app.packageName.lowercase(Locale.ROOT)
                val similarity = similarityScore(compactQuery, compactName)
                val score = when {
                    lowerName.startsWith(cleaned) -> 100
                    compactName == compactQuery -> 98
                    lowerName.contains(cleaned) -> 88
                    cleaned.contains(lowerName) && lowerName.length >= 3 -> 80
                    lowerPkg.contains(compactQuery) && compactQuery.length >= 3 -> 72
                    queryWords.isNotEmpty() && queryWords.all { lowerName.contains(it) } -> 68
                    similarity >= 0.68f -> (similarity * 65f).toInt()
                    else -> 0
                }
                if (score > 0) app to score else null
            }
            .maxByOrNull { it.second }
            ?.first

        if (scoredMatch != null) {
            return launchByPackage(scoredMatch.packageName, scoredMatch.appName)
        }

        // 4. Official Android system category / intent fallbacks for Vivo/OEM built-ins
        val systemFallback = tryLaunchSystemCategoryFallback(cleaned)
        if (systemFallback != null) {
            return systemFallback
        }

        return AppLaunchResult(
            success = false,
            appName = rawQuery.trim(),
            errorMessage = "App \"$rawQuery\" was not found among ${apps.size} installed apps on this device."
        )
    }

    private fun similarityScore(a: String, b: String): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        val maxLen = maxOf(a.length, b.length)
        val dist = levenshtein(a, b)
        return 1f - (dist.toFloat() / maxLen.toFloat())
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) {
                    prev
                } else {
                    1 + min(prev, min(dp[j], dp[j - 1]))
                }
                prev = temp
            }
        }
        return dp[b.length]
    }

    private fun tryLaunchSystemCategoryFallback(cleaned: String): AppLaunchResult? {
        val intentAndLabel: Pair<Intent, String>? = when {
            cleaned in setOf("camera", "कैमरा", "cam") ->
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) to "Camera"
            cleaned in setOf("phone", "dialer", "call", "फोन", "फ़ोन", "डायलर") ->
                Intent(Intent.ACTION_DIAL) to "Phone"
            cleaned in setOf("browser", "chrome", "internet", "क्रोम", "ब्राउज़र") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER) to "Browser"
            cleaned in setOf("calculator", "calc", "कैलकुलेटर") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR) to "Calculator"
            cleaned in setOf("calendar", "कैलेंडर") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR) to "Calendar"
            cleaned in setOf("contacts", "कॉन्टैक्ट्स") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS) to "Contacts"
            cleaned in setOf("email", "mail", "gmail", "जीमेल", "ईमेल") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL) to "Email"
            cleaned in setOf("gallery", "photos", "albums", "गैलरी", "फोटो", "फ़ोटो") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY) to "Gallery"
            cleaned in setOf("maps", "map", "navigation", "मैप्स") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS) to "Maps"
            cleaned in setOf("messages", "messaging", "sms", "मैसेज") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING) to "Messages"
            cleaned in setOf("music", "spotify", "म्यूजिक", "गाना") ->
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC) to "Music"
            else -> null
        }

        val (intent, label) = intentAndLabel ?: return null
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            AppLaunchResult(success = true, appName = label)
        }.getOrNull()
    }

    private fun resolveAppName(packageName: String): String {
        val pm = context.packageManager
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse { packageName }
    }

    private fun normalizeQuery(raw: String): String {
        var q = raw.trim().lowercase(Locale.ROOT)
        bilingualAliases.keys.forEach { alias ->
            if (q == alias) return alias
        }
        val noiseWords = listOf(
            "app", "application", "ऐप", "एप्प", "को", "पर", "में",
            "खोलो", "चलाओ", "ओपन", "करो", "open", "launch", "start", "please"
        )
        noiseWords.forEach { w ->
            q = q.replace(Regex("(?<=\\s|^)${Regex.escape(w)}(?=\\s|$)"), " ")
        }
        return q.replace(Regex("\\s+"), " ").trim()
    }

    companion object {
        private val bilingualAliases: Map<String, List<String>> = mapOf(
            "व्हाट्सएप" to listOf("com.whatsapp", "com.whatsapp.w4b", "whatsapp"),
            "वाट्सअप" to listOf("com.whatsapp", "whatsapp"),
            "watsap" to listOf("com.whatsapp", "whatsapp"),
            "whatsup" to listOf("com.whatsapp", "whatsapp"),
            "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b", "whatsapp"),
            "whats app" to listOf("com.whatsapp", "whatsapp"),
            "whatsapp business" to listOf("com.whatsapp.w4b", "whatsapp business"),
            "यूट्यूब" to listOf("com.google.android.youtube", "youtube"),
            "youtube" to listOf("com.google.android.youtube", "youtube"),
            "yt" to listOf("com.google.android.youtube", "youtube"),
            "क्रोम" to listOf("com.android.chrome", "chrome"),
            "chrome" to listOf("com.android.chrome", "chrome"),
            "browser" to listOf("com.vivo.browser", "com.android.chrome", "browser"),
            "ब्राउज़र" to listOf("com.vivo.browser", "com.android.chrome", "browser"),
            "कैमरा" to listOf("com.android.camera", "com.vivo.camera", "camera"),
            "camera" to listOf("com.android.camera", "com.vivo.camera", "camera"),
            "गैलरी" to listOf("com.vivo.gallery", "com.google.android.apps.photos", "gallery", "albums", "photos"),
            "gallery" to listOf("com.vivo.gallery", "com.google.android.apps.photos", "gallery", "albums", "photos"),
            "फ़ोटो" to listOf("com.google.android.apps.photos", "photos", "gallery", "albums"),
            "फोटो" to listOf("com.google.android.apps.photos", "photos", "gallery", "albums"),
            "photos" to listOf("com.google.android.apps.photos", "photos", "albums"),
            "कैलकुलेटर" to listOf("com.android.bbkcalculator", "com.google.android.calculator", "calculator"),
            "calculator" to listOf("com.android.bbkcalculator", "com.google.android.calculator", "calculator"),
            "मैप्स" to listOf("com.google.android.apps.maps", "maps"),
            "maps" to listOf("com.google.android.apps.maps", "maps"),
            "google maps" to listOf("com.google.android.apps.maps", "maps"),
            "जीमेल" to listOf("com.google.android.gm", "gmail"),
            "gmail" to listOf("com.google.android.gm", "gmail"),
            "इंस्टाग्राम" to listOf("com.instagram.android", "instagram"),
            "इंस्टा" to listOf("com.instagram.android", "instagram"),
            "instagram" to listOf("com.instagram.android", "instagram"),
            "insta" to listOf("com.instagram.android", "instagram"),
            "फेसबुक" to listOf("com.facebook.katana", "facebook"),
            "facebook" to listOf("com.facebook.katana", "facebook"),
            "fb" to listOf("com.facebook.katana", "facebook"),
            "स्नैपचैट" to listOf("com.snapchat.android", "snapchat"),
            "snapchat" to listOf("com.snapchat.android", "snapchat"),
            "टेलीग्राम" to listOf("org.telegram.messenger", "telegram"),
            "telegram" to listOf("org.telegram.messenger", "telegram"),
            "फ़ोन" to listOf("com.google.android.dialer", "com.android.dialer", "phone", "dialer"),
            "फोन" to listOf("com.google.android.dialer", "com.android.dialer", "phone", "dialer"),
            "phone" to listOf("com.google.android.dialer", "com.android.dialer", "phone", "dialer"),
            "dialer" to listOf("com.google.android.dialer", "com.android.dialer", "dialer", "phone"),
            "कॉन्टैक्ट्स" to listOf("com.google.android.contacts", "com.android.contacts", "contacts"),
            "contacts" to listOf("com.google.android.contacts", "com.android.contacts", "contacts"),
            "मैसेज" to listOf("com.google.android.apps.messaging", "com.android.mms", "messages", "messaging"),
            "messages" to listOf("com.google.android.apps.messaging", "com.android.mms", "messages"),
            "प्ले स्टोर" to listOf("com.android.vending", "play store"),
            "play store" to listOf("com.android.vending", "play store"),
            "कैलेंडर" to listOf("com.google.android.calendar", "calendar"),
            "calendar" to listOf("com.google.android.calendar", "calendar"),
            "क्लॉक" to listOf("com.google.android.deskclock", "com.android.deskclock", "clock"),
            "अलार्म" to listOf("com.google.android.deskclock", "com.android.deskclock", "clock"),
            "clock" to listOf("com.google.android.deskclock", "com.android.deskclock", "clock"),
            "फाइल" to listOf("com.google.android.apps.nbu.files", "com.vivo.filemanager", "files", "file manager"),
            "files" to listOf("com.google.android.apps.nbu.files", "com.vivo.filemanager", "files"),
            "नोट्स" to listOf("com.google.android.keep", "com.vivo.notes", "notes", "keep"),
            "notes" to listOf("com.google.android.keep", "com.vivo.notes", "notes"),
            "स्पॉटिफाई" to listOf("com.spotify.music", "spotify"),
            "spotify" to listOf("com.spotify.music", "spotify"),
            "म्यूजिक" to listOf("com.google.android.apps.youtube.music", "com.spotify.music", "music"),
            "music" to listOf("com.google.android.apps.youtube.music", "com.spotify.music", "music"),
            "जियो" to listOf("com.jio.myjio", "myjio"),
            "myjio" to listOf("com.jio.myjio", "myjio"),
            "एयरटेल" to listOf("com.myairtelapp", "airtel"),
            "airtel" to listOf("com.myairtelapp", "airtel"),
            "ट्रूकॉलर" to listOf("com.truecaller", "truecaller"),
            "truecaller" to listOf("com.truecaller", "truecaller"),
            "हॉटस्टार" to listOf("in.startv.hotstar", "hotstar", "jiohotstar"),
            "hotstar" to listOf("in.startv.hotstar", "hotstar", "jiohotstar"),
            "पेटीएम" to listOf("net.one97.paytm", "paytm"),
            "paytm" to listOf("net.one97.paytm", "paytm"),
            "फोनपे" to listOf("com.phonepe.app", "phonepe"),
            "phonepe" to listOf("com.phonepe.app", "phonepe"),
            "गूगल पे" to listOf("com.google.android.apps.nbu.paisa.user", "gpay", "google pay"),
            "gpay" to listOf("com.google.android.apps.nbu.paisa.user", "gpay"),
            "अमेज़न" to listOf("in.amazon.mShop.android.shopping", "amazon"),
            "amazon" to listOf("in.amazon.mShop.android.shopping", "amazon"),
            "फ्लिपकार्ट" to listOf("com.flipkart.android", "flipkart"),
            "flipkart" to listOf("com.flipkart.android", "flipkart"),
            "मीशो" to listOf("com.meesho.supply", "meesho"),
            "meesho" to listOf("com.meesho.supply", "meesho"),
            "ज़ोमैटो" to listOf("com.application.zomato", "zomato"),
            "zomato" to listOf("com.application.zomato", "zomato"),
            "स्विगी" to listOf("in.swiggy.android", "swiggy"),
            "swiggy" to listOf("in.swiggy.android", "swiggy")
        )
    }
}
