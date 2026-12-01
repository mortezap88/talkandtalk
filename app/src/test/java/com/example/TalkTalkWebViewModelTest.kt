package com.example

import com.example.webview.TALKTALK_HOME_URL
import com.example.webview.TalkTalkWebViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkTalkWebViewModelTest {

  @Test
  fun `initial state points to talktalk url`() {
    val vm = TalkTalkWebViewModel()
    val state = vm.uiState.value
    assertEquals(TALKTALK_HOME_URL, state.currentUrl)
    assertTrue(state.isInitialLoad)
    assertFalse(state.isImmersiveFullscreen)
    assertFalse(state.isCustomViewFullscreen)
  }

  @Test
  fun `fullscreen and error recovery updates state`() {
    val vm = TalkTalkWebViewModel()

    vm.toggleControlsExpanded()
    assertTrue(vm.uiState.value.isControlsExpanded)

    vm.toggleImmersiveFullscreen()
    assertTrue(vm.uiState.value.isImmersiveFullscreen)
    assertFalse(vm.uiState.value.isControlsExpanded)

    vm.setCustomViewFullscreen(true)
    assertTrue(vm.uiState.value.isCustomViewFullscreen)

    vm.onPageError(-2, "net::ERR_INTERNET_DISCONNECTED", TALKTALK_HOME_URL)
    assertEquals(-2, vm.uiState.value.errorState?.errorCode)
    assertFalse(vm.uiState.value.isInitialLoad)

    vm.clearError()
    assertNull(vm.uiState.value.errorState)
    assertTrue(vm.uiState.value.isPageLoading)
  }

  @Test
  fun `navigation state updates on page finished`() {
    val vm = TalkTalkWebViewModel()
    vm.onPageStarted("https://talktalk.ai.studio/chat")
    assertEquals("https://talktalk.ai.studio/chat", vm.uiState.value.currentUrl)
    assertTrue(vm.uiState.value.isPageLoading)

    vm.onPageFinished("https://talktalk.ai.studio/chat", canGoBack = true, canGoForward = false)
    assertFalse(vm.uiState.value.isInitialLoad)
    assertFalse(vm.uiState.value.isPageLoading)
    assertEquals(100, vm.uiState.value.loadProgress)
    assertTrue(vm.uiState.value.canGoBack)
    assertFalse(vm.uiState.value.canGoForward)
  }
}
