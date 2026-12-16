package ai.antigem.ui.chat

import ai.antigem.data.agent.agy.AgyWebAccess
import ai.antigem.data.agent.agy.AgyWebLink
import ai.antigem.data.clipboard.SafeClipboard
import ai.antigem.data.preferences.AuthPreferences
import ai.antigem.i18n.L
import ai.antigem.theme.AppColors
import ai.antigem.ui.browser.BrowserSessionManager
import ai.antigem.theme.arqonGlass
import ai.antigem.ui.components.AppToastHelper
import ai.antigem.ui.components.ChatToastType
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Browser access (the Browser chip of an Antigravity chat): agy's own web UI, the same chats, opened on chat
 * [cascadeId] (null: its home page) through the bridge's one-time login link. Off → offers to turn it on.
 */
@Composable
fun AgyBrowserDialog(cascadeId: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var link by remember { mutableStateOf<AgyWebLink?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    suspend fun load() {
        loading = true
        error = null
        AgyWebAccess.link(cascadeId)
            .onSuccess {
                link = it
                if (!it.success && it.webEnabled) error = if (!it.hubOnline) L.chat.agyBrowser.theAntigravityHubIsNotRunning else it.error
            }
            .onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(Unit) { load() }
    // the link points at 127.0.0.1 of the machine the server runs on
    val otherMachine = AuthPreferences.currentRemoteMode || AuthPreferences.pcOverride != null
    val l = link
    val colors = MaterialTheme.colorScheme
    val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    val shape = RoundedCornerShape(15.dp)
    ArqonChatSheet(L.chat.agyBrowser.openInABrowser, onDismiss) {
        Row(Modifier.fillMaxWidth().arqonGlass().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.Language, null, Modifier.size(22.dp), tint = colors.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val message = when {
                    loading -> L.chat.agyBrowser.gettingTheLink
                    l != null && !l.webEnabled -> L.chat.agyBrowser.browserAccessIsOffTurnIt
                    l != null && l.success -> if (cascadeId != null) L.chat.agyBrowser.antigravitysWebPageOpensOnThis
                        else L.chat.agyBrowser.antigravitysWebPageOpensOnIts
                    else -> null
                }
                if (message != null) Text(message, color = colors.onSurface, fontSize = 14.sp, lineHeight = 20.sp)
                if (!loading && otherMachine && l?.success == true && l.webEnabled) {
                    Text(L.chat.agyBrowser.theServerRunsOnAnotherMachine, fontSize = 13.sp, color = AppColors.warning)
                }
                error?.let { Text(it, fontSize = 13.sp, color = colors.error) }
            }
        }
        when {
            busy || loading -> Button(onClick = {}, enabled = false, modifier = action, shape = shape) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.primary)
                Spacer(Modifier.width(8.dp))
                Text(if (busy) L.chat.agyBrowser.turningOn else L.chat.agyBrowser.opening)
            }
            l != null && !l.webEnabled -> Button(onClick = {
                busy = true
                scope.launch {
                    AgyWebAccess.setEnabled(true)
                        .onSuccess { busy = false; load() }
                        .onFailure { busy = false; error = it.message }
                }
            }, modifier = action, shape = shape) { Text(L.chat.agyBrowser.turnOn) }
            l != null && l.success && l.url.isNotBlank() -> {
                Button(onClick = {
                    BrowserSessionManager.instance.openUrl(l.url, newTab = true)
                    ChatViewModelHolder.peek()?.requestViewMode("BROWSER")
                    onDismiss()
                }, modifier = action, shape = shape) {
                    Icon(Icons.Outlined.OpenInBrowser, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.chat.agyBrowser.inTheAppsBrowser)
                }
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    onDismiss()
                }, modifier = action, shape = shape) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.chat.agyBrowser.inYourBrowser)
                }
                TextButton(onClick = {
                    // Keep the one-time link out of the keyboard's clipboard history.
                    if (SafeClipboard.copy(context, "Antigravity", l.url, sensitive = true)) {
                        AppToastHelper.showToast(L.chat.agyBrowser.linkCopied, ChatToastType.SUCCESS)
                    }
                    onDismiss()
                }, modifier = action) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.chat.agyBrowser.copyTheLink)
                }
            }
            else -> Button(onClick = { scope.launch { load() } }, modifier = action, shape = shape) {
                Text(L.chat.agyBrowser.tryAgain)
            }
        }
    }
}
