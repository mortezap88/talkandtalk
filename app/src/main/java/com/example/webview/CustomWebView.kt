package com.example.webview

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.content.ContextCompat

data class WebViewCallbacks(
  val onPageStarted: (String?) -> Unit,
  val onPageFinished: (String?, Boolean, Boolean) -> Unit,
  val onProgressChanged: (Int) -> Unit,
  val onTitleReceived: (String?) -> Unit,
  val onNavigationStateChanged: (Boolean, Boolean) -> Unit,
  val onMainFrameError: (Int, String, String) -> Unit,
  val onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
  val onHideCustomView: () -> Unit,
  val onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean,
  val onWebPermissionRequest: (PermissionRequest) -> Unit,
  val onOpenExternalUrl: (Uri) -> Unit,
)

@SuppressLint("SetJavaScriptEnabled")
fun createConfiguredTalkTalkWebView(
  context: Context,
  callbacks: WebViewCallbacks,
): WebView {
  return WebView(context).apply {
    val webView = this
    layoutParams = ViewGroup.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT,
    )
    setBackgroundColor(android.graphics.Color.parseColor("#0C1729"))
    isFocusable = true
    isFocusableInTouchMode = true
    overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

    CookieManager.getInstance().apply {
      setAcceptCookie(true)
      setAcceptThirdPartyCookies(webView, true)
    }

    settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      databaseEnabled = true
      mediaPlaybackRequiresUserGesture = false
      javaScriptCanOpenWindowsAutomatically = true
      setSupportMultipleWindows(true)
      useWideViewPort = true
      loadWithOverviewMode = true
      setSupportZoom(true)
      builtInZoomControls = true
      displayZoomControls = false
      allowContentAccess = true
      allowFileAccess = false
      mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
      cacheMode = WebSettings.LOAD_DEFAULT
    }

    webViewClient = object : WebViewClient() {
      override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        callbacks.onPageStarted(url)
      }

      override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        callbacks.onPageFinished(
          url,
          view?.canGoBack() ?: false,
          view?.canGoForward() ?: false,
        )
      }

      override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        callbacks.onNavigationStateChanged(
          view?.canGoBack() ?: false,
          view?.canGoForward() ?: false,
        )
      }

      override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https") {
          val host = uri.host?.lowercase().orEmpty()
          // Keep TalkTalk, AI Studio, and Google auth flows inside the custom WebView.
          val isInAppHost =
            host == "talktalk.ai.studio" ||
              host.endsWith(".ai.studio") ||
              host.endsWith(".google.com") ||
              host.endsWith(".gstatic.com") ||
              host == "accounts.youtube.com"
          if (isInAppHost) {
            return false
          }
          // For top-level navigation to external websites, open in external browser.
          if (request.isForMainFrame) {
            callbacks.onOpenExternalUrl(uri)
            return true
          }
          return false
        }
        // Handle tel:, mailto:, intent:, etc. safely via Android system intents.
        callbacks.onOpenExternalUrl(uri)
        return true
      }

      override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
      ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
          callbacks.onMainFrameError(
            error?.errorCode ?: -1,
            error?.description?.toString().orEmpty(),
            request.url?.toString().orEmpty(),
          )
        }
      }
    }

    webChromeClient = object : WebChromeClient() {
      override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        callbacks.onProgressChanged(newProgress)
      }

      override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        callbacks.onTitleReceived(title)
      }

      override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null || callback == null) {
          super.onShowCustomView(view, callback)
          return
        }
        callbacks.onShowCustomView(view, callback)
      }

      override fun onHideCustomView() {
        super.onHideCustomView()
        callbacks.onHideCustomView()
      }

      override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?,
      ): Boolean {
        if (filePathCallback == null) return false
        return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
      }

      override fun onPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        callbacks.onWebPermissionRequest(request)
      }

      override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
      ): Boolean {
        val targetUrl = view?.hitTestResult?.extra
        if (!targetUrl.isNullOrBlank()) {
          val uri = Uri.parse(targetUrl)
          val host = uri.host?.lowercase().orEmpty()
          if (host == "talktalk.ai.studio" || host.endsWith(".ai.studio") || host.endsWith(".google.com")) {
            view.loadUrl(targetUrl)
          } else {
            callbacks.onOpenExternalUrl(uri)
          }
          return false
        }

        // Route window.open() transport through a temporary WebView to capture target URL cleanly.
        val mainWebView = this@apply
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
        val tempWebView = WebView(context).apply {
          webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              tempView: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val uri = request?.url ?: return true
              val host = uri.host?.lowercase().orEmpty()
              if (host == "talktalk.ai.studio" || host.endsWith(".ai.studio") || host.endsWith(".google.com")) {
                mainWebView.loadUrl(uri.toString())
              } else {
                callbacks.onOpenExternalUrl(uri)
              }
              tempView?.destroy()
              return true
            }
          }
        }
        transport.webView = tempWebView
        resultMsg.sendToTarget()
        return true
      }
    }
  }
}

fun requiredAndroidPermissionsForWebRequest(
  context: Context,
  resources: Array<String>,
): List<String> {
  val needed = mutableListOf<String>()
  if (resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      needed.add(Manifest.permission.RECORD_AUDIO)
    }
  }
  if (resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      needed.add(Manifest.permission.CAMERA)
    }
  }
  return needed
}

fun openUriExternally(context: Context, uri: Uri) {
  try {
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    // Ignore if no handler is installed for the scheme
  }
}

fun createFullscreenContainer(context: Context, customView: View): FrameLayout {
  return FrameLayout(context).apply {
    layoutParams = ViewGroup.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.MATCH_PARENT,
    )
    setBackgroundColor(android.graphics.Color.BLACK)
    addView(
      customView,
      FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )
  }
}
