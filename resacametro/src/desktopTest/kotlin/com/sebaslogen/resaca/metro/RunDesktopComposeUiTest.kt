@file:OptIn(ExperimentalTestApi::class)

package com.sebaslogen.resaca.metro

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.time.Duration.Companion.minutes

/**
 * [runComposeUiTest] with a longer timeout than its 1 minute default.
 *
 * The first Compose UI test in a test JVM loads Skiko's native library and initializes the Compose and font
 * runtime inside the test's timeout. That takes ~2 s locally, but on busy GitHub macOS runners it has taken
 * 95-120 s, failing whichever test happened to run first with `UncompletedCoroutinesError`.
 * A real hang still fails, just later.
 */
internal fun runDesktopComposeUiTest(block: suspend ComposeUiTest.() -> Unit) =
    runComposeUiTest(testTimeout = 5.minutes, block = block)
