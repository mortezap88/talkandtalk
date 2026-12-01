package com.example.webview

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val TALKTALK_HOME_URL = "https://talktalk.ai.studio/"

data class WebErrorState(
  val errorCode: Int,
  val description: String,
  val failingUrl: String,
)

data class TalkTalkUiState(
  val currentUrl: String = TALKTALK_HOME_URL,
  val pageTitle: String = "TalkTalk",
  val loadProgress: Int = 0,
  val isInitialLoad: Boolean = true,
  val isPageLoading: Boolean = true,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isImmersiveFullscreen: Boolean = false,
  val isCustomViewFullscreen: Boolean = false,
  val isControlsExpanded: Boolean = false,
  val errorState: WebErrorState? = null,
)

class TalkTalkWebViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(TalkTalkUiState())
  val uiState: StateFlow<TalkTalkUiState> = _uiState.asStateFlow()

  fun onPageStarted(url: String?) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        isPageLoading = true,
        errorState = null,
      )
    }
  }

  fun onPageFinished(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        loadProgress = 100,
        isInitialLoad = false,
        isPageLoading = false,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update { state ->
      val finishedInitial = if (progress >= 85) false else state.isInitialLoad
      state.copy(
        loadProgress = progress.coerceIn(0, 100),
        isInitialLoad = finishedInitial,
        isPageLoading = progress < 100,
      )
    }
  }

  fun onTitleReceived(title: String?) {
    if (!title.isNullOrBlank()) {
      _uiState.update { it.copy(pageTitle = title) }
    }
  }

  fun onNavigationStateChanged(canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
  }

  fun onPageError(errorCode: Int, description: String, failingUrl: String) {
    _uiState.update { state ->
      state.copy(
        isInitialLoad = false,
        isPageLoading = false,
        errorState = WebErrorState(
          errorCode = errorCode,
          description = description,
          failingUrl = failingUrl,
        ),
      )
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorState = null, isPageLoading = true, loadProgress = 5) }
  }

  fun toggleImmersiveFullscreen() {
    _uiState.update {
      it.copy(
        isImmersiveFullscreen = !it.isImmersiveFullscreen,
        isControlsExpanded = false,
      )
    }
  }

  fun setCustomViewFullscreen(active: Boolean) {
    _uiState.update {
      it.copy(
        isCustomViewFullscreen = active,
        isControlsExpanded = false,
      )
    }
  }

  fun toggleControlsExpanded() {
    _uiState.update { it.copy(isControlsExpanded = !it.isControlsExpanded) }
  }

  fun collapseControls() {
    _uiState.update { it.copy(isControlsExpanded = false) }
  }
}
