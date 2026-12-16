package ai.antigem.ui.onboarding

import ai.antigem.data.local.LocalInstallerState
import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LinuxInstallProgressTest {
    @get:Rule val compose = createComposeRule()

    private val download = LocalInstallerState.Downloading(
        400_054_861L, 400_054_861L, 1f, "22.2 MB/s", "rootfs.zip"
    )
    private val unpack = LocalInstallerState.Extracting(0, 1200, 0.05f, "Preparing directories")

    @Test fun firstLogArrivesInTheSameFrameAsUnpacking() {
        val extracting = mutableStateOf(false)
        compose.setContent {
            // Switch both inputs in one frame without replacing the progress screen.
            val started = extracting.value
            LinuxInstallProgress(
                state = if (started) unpack else download,
                logs = if (started) listOf("Archive ready") else emptyList()
            )
        }
        compose.onNodeWithText("01 / 04").assertExists()
        compose.runOnIdle { extracting.value = true }
        compose.onNodeWithText("02 / 04").assertExists()
        compose.onNodeWithText("Preparing directories").assertExists()
        compose.onNodeWithText("22.2 MB/s").assertDoesNotExist()
    }

    @Test fun progressSurvivesSeparateLogUpdatesVerificationAndRetry() {
        val state = mutableStateOf<LocalInstallerState>(download)
        val logs = mutableStateOf(emptyList<String>())
        compose.setContent { LinuxInstallProgress(state.value, logs.value) }
        compose.runOnIdle { logs.value = listOf("Archive ready") }
        compose.runOnIdle { state.value = unpack }
        compose.onNodeWithText("02 / 04").assertExists()
        compose.runOnIdle { state.value = LocalInstallerState.Configuring("Configuring shell", 0.88f) }
        compose.onNodeWithText("03 / 04").assertExists()
        compose.runOnIdle { state.value = LocalInstallerState.Verifying("Shell") }
        compose.onNodeWithText("04 / 04").assertExists()
        compose.runOnIdle {
            logs.value = emptyList()
            state.value = download.copy(bytesDownloaded = 0L, totalBytes = -1L, speedText = "")
        }
        compose.onNodeWithText("01 / 04").assertExists()
        compose.runOnIdle { state.value = download }
        compose.onNodeWithText("22.2 MB/s").assertExists()
    }
}
