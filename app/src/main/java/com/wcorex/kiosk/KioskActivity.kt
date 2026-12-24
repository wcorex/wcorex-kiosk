package com.wcorex.kiosk

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * WCoreX Yıkama Kiosk — Pavo cihazı için ince kabuk.
 *
 * - Ekranın kendisi WCoreX'tedir (/kiosk): ilk açılışta yönetici bir kez giriş yapıp cihazı makineye bağlar,
 *   sonra yalnız satış ekranı açılır. Yönetim paneli bu uygulamadan açılamaz (yalnız /kiosk adresine izin var).
 * - Ödeme: WCoreX, Pavo UniCloud ile bu cihaza ödeme isteği gönderir; Pavo'nun ödeme ekranı öne gelir.
 *   Bu yüzden ekran sabitleme (lock task) KULLANILMAZ — sabitleme Pavo ekranının açılmasını engeller.
 *   Bunun yerine: tam ekran, geri tuşu kapalı, uygulama "Ana ekran" seçilebilir, açılışta kendiliğinden başlar.
 * - Kiosktan çıkış: satış ekranında başlığa 3 sn basılı tutup yönetici PIN'i → WcxKiosk.cikis().
 */
class KioskActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private val ana = Handler(Looper.getMainLooper())
    private val kioskUri: Uri by lazy { Uri.parse(BuildConfig.KIOSK_URL) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tamEkran()

        web = WebView(this)
        setContentView(web)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, false)
        }
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            userAgentString = userAgentString + " WCoreXKiosk/" + BuildConfig.VERSION_NAME
        }
        web.isLongClickable = false
        web.setOnLongClickListener { true }
        web.isHapticFeedbackEnabled = false
        web.addJavascriptInterface(Kopru(), "WcxKiosk")
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Yalnız WCoreX'in /kiosk sayfaları açılır; başka her adres engellenir (yönetim paneli dahil).
                return !izinli(request.url)
            }
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { tamEkran() }
            override fun onPageFinished(view: WebView, url: String?) { CookieManager.getInstance().flush() }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) hataSayfasi()
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* kioskta geri tuşu kapalı */ }
        })

        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(BuildConfig.KIOSK_URL)
        ustteGosterIzniIste()
    }

    /**
     * v1.1: ödeme bitince kioskun kendiliğinden öne gelebilmesi için Android "Diğer uygulamaların üzerinde göster"
     * izni gerekir (Android 10+ arka plandan ekran açmayı yasaklar). İzin yoksa kurulumda bir kez ayar ekranı açılır.
     */
    private fun ustteGosterIzniIste() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) return
        ana.postDelayed({
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) { }
        }, 1500)
    }

    /**
     * Pavo'nun ödeme uygulamasını (PavoPay) bulur. Sıra: adında "pavopay" / "pavo pay", sonra "unicloud",
     * en son "pavo" geçen — "demo" / "intent" / "test" geçenler (ör. Intent Demo) hiç seçilmez.
     */
    private fun pavoPaketi(): String? {
        val pref = getSharedPreferences("kiosk", MODE_PRIVATE)
        pref.getString("pavoPayPaket", null)?.let { p -> if (packageManager.getLaunchIntentForPackage(p) != null) return p }
        val liste = try {
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        } catch (_: Exception) { emptyList() }
        val adaylar = liste.mapNotNull {
            val pk = it.activityInfo.packageName
            if (pk == packageName) return@mapNotNull null
            val ad = it.loadLabel(packageManager).toString()
            val metin = ("$pk $ad").lowercase().replace(" ", "")
            if (listOf("demo", "intent", "test").any { y -> metin.contains(y) }) return@mapNotNull null
            pk to metin
        }
        fun ara(k: String) = adaylar.firstOrNull { it.second.contains(k) }?.first
        val bulunan = ara("pavopay") ?: ara("unicloud") ?: ara("pavo") ?: return null
        pref.edit().putString("pavoPayPaket", bulunan).apply()
        return bulunan
    }

    private fun izinli(u: Uri): Boolean =
        u.scheme == "https" && u.host.equals(kioskUri.host, ignoreCase = true) && (u.path ?: "").startsWith("/kiosk")

    private fun hataSayfasi() {
        val html = """
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
            <style>body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;
            font-family:sans-serif;background:#0b1020;color:#f1f5f9;text-align:center;padding:24px}
            @media (prefers-color-scheme: light){body{background:#f3f5fb;color:#0f172a}}
            button{margin-top:24px;min-height:56px;padding:0 32px;border:0;border-radius:16px;background:#6366f1;color:#fff;font-size:17px;font-weight:700}</style></head>
            <body><div style="font-size:48px">📶</div><h2>Bağlantı yok</h2><p>İnternet bağlantısı bekleniyor. Otomatik yeniden denenecek.</p>
            <button onclick="location.replace('${BuildConfig.KIOSK_URL}')">Tekrar dene</button>
            <script>setTimeout(function(){location.replace('${BuildConfig.KIOSK_URL}')},15000)</script></body></html>
        """.trimIndent()
        web.loadDataWithBaseURL(BuildConfig.KIOSK_URL, html, "text/html", "UTF-8", null)
    }

    private fun tamEkran() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) tamEkran()
    }

    override fun onResume() {
        super.onResume()
        tamEkran()
        // Ödeme ekranından (Pavo) dönünce sayfa kaldığı yerden devam eder; uzun süre arka planda kaldıysa tazele.
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    /** Sayfadan çağrılan köprü. Yalnız izinli (/kiosk) sayfadan gelen çağrı işlenir. */
    inner class Kopru {
        @JavascriptInterface
        fun cikis() {
            ana.post {
                val u = web.url?.let { Uri.parse(it) }
                if (u == null || !izinli(u)) return@post
                // Ana ekran seçimini değiştirmek / cihaz ayarlarına gitmek için Ayarlar açılır.
                try { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
            }
        }

        @JavascriptInterface
        fun surum(): String = BuildConfig.VERSION_NAME

        /** Satış başlatılınca Pavo ödeme uygulamasını öne getirir (UniCloud isteği ancak öndeyken hemen alır). */
        @JavascriptInterface
        fun odemeAc(): Boolean {
            val p = pavoPaketi() ?: return false
            ana.post {
                try {
                    packageManager.getLaunchIntentForPackage(p)?.let {
                        startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                    }
                } catch (_: Exception) { }
            }
            return true
        }

        /** Ödeme sonucu gelince kiosku yeniden öne getirir. */
        @JavascriptInterface
        fun oneGel() {
            ana.post {
                try {
                    startActivity(Intent(this@KioskActivity, KioskActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                } catch (_: Exception) { }
                try {
                    val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
                    am.moveTaskToFront(taskId, 0)
                } catch (_: Exception) { }
            }
        }
    }
}
