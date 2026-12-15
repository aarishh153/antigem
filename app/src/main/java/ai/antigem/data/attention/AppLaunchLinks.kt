package ai.antigem.data.attention

import ai.antigem.MainActivity
import ai.antigem.data.security.AppIntentKey
import ai.antigem.domain.model.AgentKind
import ai.antigem.ui.chat.ChatViewModel
import android.content.Context
import android.content.Intent

/** Signed navigation intents used by notifications to open a specific chat or Teams screen in [MainActivity]. */
object AppLaunchLinks {
    private const val ACTION_NAV = "ai.antigem.action.OPEN_NAV"
    private const val EXTRA_KIND = "ai.antigem.extra.NAV_KIND"
    private const val EXTRA_ID = "ai.antigem.extra.NAV_ID"
    private const val EXTRA_AGENT = "ai.antigem.extra.NAV_AGENT"

    private const val KIND_CHAT = "chat"
    private const val KIND_TEAM_CHAT = "team_chat"
    private const val KIND_TEAM_NEEDS = "team_needs"
    private const val KIND_PAGE_CHAT = "page_chat"

    fun chatIntent(context: Context, agent: AgentKind, chatId: String): Intent =
        signedIntent(context, KIND_CHAT, chatId, agent)

    fun teamChatIntent(context: Context, chatId: String): Intent =
        signedIntent(context, KIND_TEAM_CHAT, chatId, null)

    fun teamNeedsIntent(context: Context): Intent =
        signedIntent(context, KIND_TEAM_NEEDS, null, null)

    fun openChatPageIntent(context: Context): Intent =
        signedIntent(context, KIND_PAGE_CHAT, null, null)

    private fun signedIntent(context: Context, kind: String, id: String?, agent: AgentKind?): Intent {
        val purpose = "nav:$kind:${agent?.name.orEmpty()}:${id.orEmpty()}"
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_NAV)
            .putExtra(EXTRA_KIND, kind)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (id != null) intent.putExtra(EXTRA_ID, id)
        if (agent != null) intent.putExtra(EXTRA_AGENT, agent.name)
        return AppIntentKey.sign(context, intent, purpose)
    }

    fun handle(context: Context, vm: ChatViewModel, intent: Intent?) {
        if (intent?.action != ACTION_NAV) return
        val kind = intent.getStringExtra(EXTRA_KIND)
        val id = intent.getStringExtra(EXTRA_ID)
        val agentName = intent.getStringExtra(EXTRA_AGENT)
        val purpose = "nav:${kind.orEmpty()}:${agentName.orEmpty()}:${id.orEmpty()}"
        val trusted = AppIntentKey.isTrusted(context, intent, purpose)
        intent.action = Intent.ACTION_MAIN
        intent.removeExtra(EXTRA_KIND)
        intent.removeExtra(EXTRA_ID)
        intent.removeExtra(EXTRA_AGENT)
        intent.removeExtra(AppIntentKey.EXTRA_SIG)
        if (!trusted || kind == null) return
        when (kind) {
            KIND_CHAT -> {
                val chatId = id?.takeIf { it.isNotBlank() } ?: return
                val agent = AgentKind.entries.firstOrNull { it.name == agentName } ?: return
                vm.requestViewMode("CHAT")
                vm.openChatFromOutside(chatId, agent)
            }
            KIND_TEAM_CHAT -> {
                val chatId = id?.takeIf { it.isNotBlank() } ?: return
                ai.antigem.ui.teams.TeamsNav.openChat(chatId)
                vm.requestViewMode("TEAMS")
            }
            KIND_TEAM_NEEDS -> {
                ai.antigem.ui.teams.TeamsNav.openNeeds()
                vm.requestViewMode("TEAMS")
            }
            KIND_PAGE_CHAT -> vm.requestViewMode("CHAT")
        }
    }
}
