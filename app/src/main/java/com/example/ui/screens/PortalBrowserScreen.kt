package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.domain.model.PortalType
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalBrowserScreen(
    clientName: String,
    portalType: PortalType,
    username: String,
    password: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val defaultMobileUa = remember(context) { WebSettings.getDefaultUserAgent(context) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(portalType.loginUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var isDesktopMode by remember { mutableStateOf(false) }
    var didAutoFillOnce by remember { mutableStateOf(false) }

    val hasCredentials = username.isNotBlank() || password.isNotBlank()

    fun isVerifiedPortalHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val schemeOk = parsed.scheme.equals("https", ignoreCase = true)
        val host = parsed.host.orEmpty()
        val hostOk = host.equals(portalType.allowedHost, ignoreCase = true) ||
            host.endsWith(".gst.gov.in", ignoreCase = true) ||
            host.endsWith(".ewaybillgst.gov.in", ignoreCase = true)
        return schemeOk && hostOk
    }

    fun triggerAutoFill(view: WebView?, url: String?, showToast: Boolean) {
        if (view == null || !hasCredentials) return
        if (!isVerifiedPortalHost(url)) {
            if (showToast) {
                scope.launch {
                    snackbarHostState.showSnackbar("Auto-fill is enabled only on official portal login pages.")
                }
            }
            return
        }
        val script = buildAutoFillJavaScript(portalType, username, password)
        view.evaluateJavascript(script) { result ->
            if (showToast) {
                val msg = if (result?.contains("filled") == true) {
                    "Login details filled. Enter Captcha to sign in."
                } else {
                    "Open the login form on the portal and tap Auto-Fill again."
                }
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    fun applyViewportMode(view: WebView, desktop: Boolean) {
        view.settings.apply {
            userAgentString = if (desktop) DESKTOP_USER_AGENT else defaultMobileUa
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
        }
        view.setInitialScale(if (desktop) 1 else 0)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch { snackbarHostState.showSnackbar("$label copied.") }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("browser_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Browser",
                            tint = Color.White
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (clientName.isNotBlank()) "${portalType.shortLabel} • $clientName" else portalType.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Https,
                                contentDescription = "Secure HTTPS",
                                tint = if (currentUrl.startsWith("https://")) SkyBlueBright else Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = runCatching { Uri.parse(currentUrl).host }.getOrNull() ?: portalType.allowedHost,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDesktopMode) SkyBluePrimary else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clickable {
                                val nextMode = !isDesktopMode
                                isDesktopMode = nextMode
                                webViewRef?.let { wv ->
                                    applyViewportMode(wv, nextMode)
                                    wv.reload()
                                }
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (nextMode) "Switched to Desktop Mode" else "Switched to Mobile Mode"
                                    )
                                }
                            }
                            .testTag("browser_mode_toggle_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isDesktopMode) Icons.Filled.DesktopWindows else Icons.Filled.PhoneAndroid,
                                contentDescription = if (isDesktopMode) "Desktop Mode" else "Mobile Mode",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isDesktopMode) "Desktop" else "Mobile",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("browser_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.takeIf { it.canGoForward() }?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.testTag("browser_forward_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Forward",
                                tint = if (canGoForward) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isLoading) webViewRef?.stopLoading() else webViewRef?.reload()
                            },
                            modifier = Modifier.testTag("browser_reload_btn")
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                                contentDescription = if (isLoading) "Stop" else "Reload",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                didAutoFillOnce = false
                                webViewRef?.loadUrl(portalType.loginUrl)
                            },
                            modifier = Modifier.testTag("browser_home_btn")
                        ) {
                            Icon(
                                Icons.Filled.Home,
                                contentDescription = "Portal Login Page",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextMode = !isDesktopMode
                                isDesktopMode = nextMode
                                webViewRef?.let { wv ->
                                    applyViewportMode(wv, nextMode)
                                    wv.reload()
                                }
                            },
                            modifier = Modifier.testTag("browser_bottom_mode_btn")
                        ) {
                            Icon(
                                imageVector = if (isDesktopMode) Icons.Filled.PhoneAndroid else Icons.Filled.DesktopWindows,
                                contentDescription = if (isDesktopMode) "Switch to Mobile Mode" else "Switch to Desktop Mode",
                                tint = SkyBluePrimary
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = SkyBluePrimary
                )
            }

            if (hasCredentials) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TealSoftContainer,
                            border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clickable { triggerAutoFill(webViewRef, currentUrl, showToast = true) }
                                .testTag("browser_autofill_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = "Auto-Fill Login",
                                    tint = TealSuccess,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Auto-Fill Login",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TealSuccess,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (username.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SkyBlueSoft,
                                border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .clickable { copyToClipboard("Username", username) }
                                    .testTag("browser_copy_user_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy Username",
                                        tint = SkyBluePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Copy ID",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SkyBluePrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (password.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .clickable { copyToClipboard("Password", password) }
                                    .testTag("browser_copy_pass_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy Password",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Copy Password",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                setSupportZoom(true)
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url ?: return true
                                    val scheme = url.scheme.orEmpty()
                                    // Security: allow only HTTPS/HTTP navigation inside browser
                                    return !(scheme.equals("https", ignoreCase = true) ||
                                        scheme.equals("http", ignoreCase = true))
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true

                                    if (!didAutoFillOnce && hasCredentials && isVerifiedPortalHost(url)) {
                                        didAutoFillOnce = true
                                        view?.postDelayed({
                                            triggerAutoFill(view, url, showToast = true)
                                        }, 550L)
                                    }
                                }
                            }

                            webViewRef = this
                            loadUrl(portalType.loginUrl)
                        }
                    }
                )
            }
        }
    }
}

private fun buildAutoFillJavaScript(
    portalType: PortalType,
    username: String,
    password: String
): String {
    val quotedUser = JSONObject.quote(username)
    val quotedPass = JSONObject.quote(password)
    val userSelectors = when (portalType) {
        PortalType.GST_PORTAL -> "['#username', 'input[name=\"user_name\"]', 'input[name*=\"user\" i]', 'input[id*=\"user\" i]', 'input[type=\"text\"]']"
        PortalType.EWAY_BILL -> "['#txt_username', 'input[id*=\"username\" i]', 'input[name*=\"user\" i]', 'input[type=\"text\"]']"
    }
    val passSelectors = when (portalType) {
        PortalType.GST_PORTAL -> "['#user_pass', 'input[name=\"user_pass\"]', 'input[type=\"password\"]']"
        PortalType.EWAY_BILL -> "['#txt_password', 'input[id*=\"password\" i]', 'input[type=\"password\"]']"
    }

    return """
        (function() {
          try {
            var uVal = $quotedUser;
            var pVal = $quotedPass;
            var uSelectors = $userSelectors;
            var pSelectors = $passSelectors;
            function findInput(selectors) {
              for (var i = 0; i < selectors.length; i++) {
                var el = document.querySelector(selectors[i]);
                if (el && !el.disabled && el.offsetParent !== null) return el;
              }
              return null;
            }
            function setNativeValue(el, val) {
              if (!el || !val) return false;
              var proto = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
              if (proto && proto.set) { proto.set.call(el, val); } else { el.value = val; }
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
              el.dispatchEvent(new Event('blur', { bubbles: true }));
              return true;
            }
            var uEl = findInput(uSelectors);
            var pEl = findInput(pSelectors);
            var ok1 = setNativeValue(uEl, uVal);
            var ok2 = setNativeValue(pEl, pVal);
            return (ok1 || ok2) ? 'filled' : 'not_found';
          } catch (e) {
            return 'error';
          }
        })();
    """.trimIndent()
}
