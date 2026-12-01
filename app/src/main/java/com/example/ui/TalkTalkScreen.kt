package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.BrightIndigo
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedSlate
import com.example.webview.TALKTALK_HOME_URL
import com.example.webview.TalkTalkWebViewModel
import com.example.webview.WebErrorState
import com.example.webview.WebViewCallbacks
import com.example.webview.createConfiguredTalkTalkWebView
import com.example.webview.createFullscreenContainer
import com.example.webview.openUriExternally
import com.example.webview.requiredAndroidPermissionsForWebRequest

@Composable
fun TalkTalkScreen(
  modifier: Modifier = Modifier,
  viewModel: TalkTalkWebViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val localView = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var customFullscreenView by remember { mutableStateOf<View?>(null) }
  var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  var pendingWebPermission by remember { mutableStateOf<PermissionRequest?>(null) }

  val fileChooserLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
      pendingFileCallback?.onReceiveValue(uris)
      pendingFileCallback = null
    }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
      val request = pendingWebPermission ?: return@rememberLauncherForActivityResult
      pendingWebPermission = null
      val grantedResources =
        request.resources.filter { resource ->
          when (resource) {
            PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            else -> true
          }
        }
      if (grantedResources.isNotEmpty()) {
        request.grant(grantedResources.toTypedArray())
      } else {
        request.deny()
      }
    }

  val exitCustomFullscreen: () -> Unit = {
    customViewCallback?.onCustomViewHidden()
    customViewCallback = null
    customFullscreenView = null
    viewModel.setCustomViewFullscreen(false)
  }

  // Sync Android system bars with immersive fullscreen or HTML5 custom-view fullscreen.
  val isSystemBarsHidden = uiState.isImmersiveFullscreen || uiState.isCustomViewFullscreen
  LaunchedEffect(isSystemBarsHidden) {
    val window = context.findActivity()?.window ?: return@LaunchedEffect
    val controller = WindowCompat.getInsetsController(window, localView)
    if (isSystemBarsHidden) {
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  // Handle back navigation priority: exit HTML5 fullscreen -> collapse HUD -> WebView back.
  BackHandler(
    enabled =
      customFullscreenView != null || uiState.isControlsExpanded || uiState.canGoBack,
  ) {
    when {
      customFullscreenView != null -> exitCustomFullscreen()
      uiState.isControlsExpanded -> viewModel.collapseControls()
      uiState.canGoBack -> webViewRef?.goBack()
    }
  }

  // Forward lifecycle pause/resume to WebView and clean up on disposal.
  DisposableEffect(lifecycleOwner, webViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
        Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      customViewCallback?.onCustomViewHidden()
      webViewRef?.apply {
        stopLoading()
        webChromeClient = null
        destroy()
      }
      webViewRef = null
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MidnightSlate),
  ) {
    // Primary Custom WebView container.
    val webViewInsetsModifier =
      if (uiState.isImmersiveFullscreen || uiState.isCustomViewFullscreen) {
        Modifier.fillMaxSize().imePadding()
      } else {
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
      }

    AndroidView(
      modifier = webViewInsetsModifier.testTag("talktalk_webview"),
      factory = { ctx ->
        createConfiguredTalkTalkWebView(
          context = ctx,
          callbacks =
            WebViewCallbacks(
              onPageStarted = viewModel::onPageStarted,
              onPageFinished = viewModel::onPageFinished,
              onProgressChanged = viewModel::onProgressChanged,
              onTitleReceived = viewModel::onTitleReceived,
              onNavigationStateChanged = viewModel::onNavigationStateChanged,
              onMainFrameError = viewModel::onPageError,
              onShowCustomView = { view, callback ->
                customViewCallback?.onCustomViewHidden()
                customFullscreenView = view
                customViewCallback = callback
                viewModel.setCustomViewFullscreen(true)
              },
              onHideCustomView = {
                customFullscreenView = null
                customViewCallback = null
                viewModel.setCustomViewFullscreen(false)
              },
              onShowFileChooser = { callback, params ->
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = callback
                val intent = params?.createIntent()
                if (intent != null) {
                  try {
                    fileChooserLauncher.launch(intent)
                    true
                  } catch (_: Exception) {
                    pendingFileCallback = null
                    callback.onReceiveValue(null)
                    false
                  }
                } else {
                  pendingFileCallback = null
                  false
                }
              },
              onWebPermissionRequest = { request ->
                val needed = requiredAndroidPermissionsForWebRequest(ctx, request.resources)
                if (needed.isEmpty()) {
                  request.grant(request.resources)
                } else {
                  pendingWebPermission?.deny()
                  pendingWebPermission = request
                  permissionLauncher.launch(needed.toTypedArray())
                }
              },
              onOpenExternalUrl = { uri -> openUriExternally(ctx, uri) },
            ),
        ).also { created ->
          webViewRef = created
          created.loadUrl(TALKTALK_HOME_URL)
        }
      },
      update = { /* State updates are driven via callbacks and explicit commands */ },
    )

    // Thin top progress indicator during active page navigation after initial launch.
    AnimatedVisibility(
      visible =
        !uiState.isInitialLoad &&
          uiState.isPageLoading &&
          uiState.errorState == null &&
          customFullscreenView == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .let { if (!uiState.isImmersiveFullscreen) it.statusBarsPadding() else it },
    ) {
      LinearProgressIndicator(
        progress = { uiState.loadProgress / 100f },
        modifier =
          Modifier
            .fillMaxWidth()
            .height(3.dp)
            .testTag("page_loading_bar"),
        color = ElectricCyan,
        trackColor = Color.Transparent,
      )
    }

    // Error / Offline recovery overlay.
    AnimatedVisibility(
      visible = uiState.errorState != null,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      uiState.errorState?.let { error ->
        TalkTalkErrorOverlay(
          error = error,
          onRetry = {
            viewModel.clearError()
            webViewRef?.let { wv ->
              if (wv.url.isNullOrBlank()) {
                wv.loadUrl(TALKTALK_HOME_URL)
              } else {
                wv.reload()
              }
            }
          },
          onOpenExternal = {
            openUriExternally(context, Uri.parse(uiState.currentUrl))
          },
        )
      }
    }

    // Initial branded splash loading overlay.
    AnimatedVisibility(
      visible = uiState.isInitialLoad && uiState.errorState == null,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      TalkTalkInitialLoadingOverlay(progress = uiState.loadProgress)
    }

    // Floating quick-controls pill (tucked out of the way in bottom-end safe area).
    if (customFullscreenView == null && !uiState.isInitialLoad) {
      FloatingWebControls(
        canGoBack = uiState.canGoBack,
        canGoForward = uiState.canGoForward,
        isImmersiveFullscreen = uiState.isImmersiveFullscreen,
        isExpanded = uiState.isControlsExpanded,
        onToggleExpanded = viewModel::toggleControlsExpanded,
        onBack = { webViewRef?.goBack() },
        onForward = { webViewRef?.goForward() },
        onReload = {
          viewModel.clearError()
          webViewRef?.reload()
        },
        onToggleFullscreen = viewModel::toggleImmersiveFullscreen,
        onOpenExternal = { openUriExternally(context, Uri.parse(uiState.currentUrl)) },
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .imePadding()
            .padding(16.dp),
      )
    }

    // HTML5 CustomView Fullscreen Overlay (for <video> or element.requestFullscreen()).
    customFullscreenView?.let { activeCustomView ->
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("html5_fullscreen_overlay"),
      ) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { ctx -> createFullscreenContainer(ctx, activeCustomView) },
        )

        Surface(
          shape = CircleShape,
          color = MidnightSlate.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.2f)),
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .padding(16.dp),
        ) {
          IconButton(
            onClick = exitCustomFullscreen,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("exit_html5_fullscreen_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.FullscreenExit,
              contentDescription = stringResource(R.string.cd_exit_fullscreen),
              tint = CrispWhite,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TalkTalkInitialLoadingOverlay(progress: Int) {
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(MidnightSlate, DeepSlate, MidnightSlate),
          ),
        )
        .testTag("initial_loading_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(20.dp),
      modifier = Modifier.padding(horizontal = 32.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.talktalk_icon_fg_1796148638170),
        contentDescription = stringResource(R.string.cd_app_logo),
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(24.dp)),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.SemiBold,
          color = CrispWhite,
        )
        Text(
          text = stringResource(R.string.loading_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MutedSlate,
          textAlign = TextAlign.Center,
        )
      }

      LinearProgressIndicator(
        progress = { (progress.coerceAtLeast(12)) / 100f },
        modifier =
          Modifier
            .widthIn(max = 220.dp)
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape),
        color = ElectricCyan,
        trackColor = BrightIndigo.copy(alpha = 0.22f),
      )
    }
  }
}

@Composable
private fun TalkTalkErrorOverlay(
  error: WebErrorState,
  onRetry: () -> Unit,
  onOpenExternal: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(MidnightSlate, DeepSlate),
          ),
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = DeepSlate,
      tonalElevation = 6.dp,
      border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.1f)),
      modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(28.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = ElectricCyan.copy(alpha = 0.14f),
          modifier = Modifier.size(64.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.WifiOff,
              contentDescription = null,
              tint = ElectricCyan,
              modifier = Modifier.size(30.dp),
            )
          }
        }

        Text(
          text = stringResource(R.string.error_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
          color = CrispWhite,
          textAlign = TextAlign.Center,
        )

        Text(
          text =
            error.description.ifBlank { stringResource(R.string.error_offline_message) },
          style = MaterialTheme.typography.bodyMedium,
          color = MutedSlate,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = onOpenExternal,
            modifier =
              Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("open_browser_button"),
            border = BorderStroke(1.dp, CrispWhite.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrispWhite),
          ) {
            Text(text = stringResource(R.string.action_open_browser))
          }

          Button(
            onClick = onRetry,
            modifier =
              Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("retry_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = MidnightSlate,
              ),
          ) {
            Text(
              text = stringResource(R.string.action_retry),
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingWebControls(
  canGoBack: Boolean,
  canGoForward: Boolean,
  isImmersiveFullscreen: Boolean,
  isExpanded: Boolean,
  onToggleExpanded: () -> Unit,
  onBack: () -> Unit,
  onForward: () -> Unit,
  onReload: () -> Unit,
  onToggleFullscreen: () -> Unit,
  onOpenExternal: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    AnimatedVisibility(
      visible = isExpanded,
      enter = fadeIn() + scaleIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
      exit = fadeOut() + scaleOut(),
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = MidnightSlate.copy(alpha = 0.9f),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.28f)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
          IconButton(
            onClick = onBack,
            enabled = canGoBack,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("nav_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_navigate_back),
              tint = if (canGoBack) CrispWhite else MutedSlate.copy(alpha = 0.4f),
            )
          }

          IconButton(
            onClick = onForward,
            enabled = canGoForward,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("nav_forward_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = stringResource(R.string.cd_navigate_forward),
              tint = if (canGoForward) CrispWhite else MutedSlate.copy(alpha = 0.4f),
            )
          }

          IconButton(
            onClick = onReload,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("reload_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_reload_page),
              tint = CrispWhite,
            )
          }

          IconButton(
            onClick = onToggleFullscreen,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("fullscreen_toggle_button"),
          ) {
            Icon(
              imageVector =
                if (isImmersiveFullscreen) {
                  Icons.Rounded.FullscreenExit
                } else {
                  Icons.Rounded.Fullscreen
                },
              contentDescription = stringResource(R.string.cd_toggle_fullscreen),
              tint = ElectricCyan,
            )
          }

          IconButton(
            onClick = onOpenExternal,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("external_browser_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
              contentDescription = stringResource(R.string.cd_open_external),
              tint = CrispWhite,
            )
          }
        }
      }
    }

    Surface(
      shape = CircleShape,
      color = MidnightSlate.copy(alpha = if (isExpanded) 0.92f else 0.65f),
      tonalElevation = 6.dp,
      shadowElevation = 6.dp,
      border =
        BorderStroke(
          1.dp,
          if (isExpanded) ElectricCyan.copy(alpha = 0.5f) else CrispWhite.copy(alpha = 0.18f),
        ),
    ) {
      IconButton(
        onClick = onToggleExpanded,
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .testTag("controls_toggle_button"),
      ) {
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.Close else Icons.Rounded.Tune,
          contentDescription = stringResource(R.string.cd_web_controls_toggle),
          tint = if (isExpanded) ElectricCyan else CrispWhite,
        )
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
