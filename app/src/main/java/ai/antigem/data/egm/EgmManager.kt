package ai.antigem.data.egm

import android.content.Context
import android.util.Log
import ai.antigem.BuildConfig
import ai.antigem.data.local.LocalEnvironmentManager
import ai.antigem.data.remote.SlashCommandItem
import ai.antigem.ui.browser.PluginVersions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import ai.antigem.i18n.L

/**
 * Settings → Agents → EGM: Google's Elephant-Goldfish Model (github.com/google/elephant-goldfish-model, Apache-2.0).
 * The agent (the Elephant) plans a design with the user and writes it down; fresh reviewers (Goldfish) that know
 * nothing of the conversation try to break it; code is written only after the user approves the design.
 *
 * Nothing of EGM ships in the APK: Install downloads EGM's own release ZIP, unchanged (or, if the user picks it, the
 * main branch at one commit, cut down to what a release holds), into ~/.antigem/egm, where every agent on this phone
 * can read it. The app adds three slash commands (/egm, /egm-lite, /egm-review) that
 * [PromptExpansion][ai.antigem.data.remote.PromptExpansion] turns into instructions when a message is sent:
 *
 * - In a normal chat the agent is the Elephant and runs the Goldfish with its own subagent tool.
 * - In a Jarvis chat Jarvis manages the run and starts every Goldfish as a separate task chat. The Elephant is a
 *   planner task chat (or Jarvis itself). The planner writes each reviewer's prompt to a file and asks Jarvis for the
 *   reviewers; Jarvis starts them with a fixed goal and adds nothing of its own, so they stay fresh.
 *
 * The rules for the planner and the reviewers are files the app writes into ~/.antigem/egm-antigem from the settings
 * here, so Jarvis passes only short goals that point at them.
 */
object EgmManager {
    private const val TAG = "EgmManager"
    private const val PREFS = "egm_settings"
    private const val KEY_VERSION = "installed_version"
    private const val KEY_SOURCE = "installed_source"
    private const val KEY_COMMIT = "installed_commit"

    const val REPO = "google/elephant-goldfish-model"
    const val HOMEPAGE = "https://github.com/$REPO"
    private const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val MAIN_COMMIT_URL = "https://api.github.com/repos/$REPO/commits/main"
    /** EGM's runtime ZIP (skills, personas, standards, docs) without a host's plugin folder that the app does not use. */
    private const val ASSET_PREFIX = "egm-openai-"
    /**
     * What a download must hold to be EGM (the skills read the personas and standards while they run). Not egm-lite:
     * releases up to 0.1.1 have none ([State.hasLite] turns /egm-lite on when the installed copy has it).
     */
    private val REQUIRED = listOf(
        "skills/egm-brainstorm/SKILL.md", "skills/egm-draft/SKILL.md", "skills/egm-review/SKILL.md",
        "agents/comprehension.md", "resources/document_standards"
    )
    private const val LITE_SKILL = "skills/egm-lite/SKILL.md"
    /** What EGM's release ZIPs hold; a main-branch download (the whole repository) is cut down to these. */
    private val RUNTIME = setOf("skills", "agents", "resources", "docs", "assets", "plugin.json", "LICENSE", "README.md")

    /** EGM's eight Goldfish reviewer personas (agents/[file]); the synthesizer and the bootstrap orchestrator are left out. */
    enum class Persona(val file: String, private val labelText: () -> String, private val descriptionText: () -> String) {
        ZOOM_OUT("zoom_out.md", { L.egm.manager.zoomOut }, { L.egm.manager.skepticalArchitectASimplerDesignNo }),
        INVENTIVE("inventive_catalyst.md", { L.egm.manager.inventiveCatalyst }, { L.egm.manager.looksForADifferentApproachThat }),
        COMPREHENSION("comprehension.md", { L.egm.manager.comprehension }, { L.egm.manager.naiveReaderExplainsTheDesignBack }),
        DESIGN("design_critic.md", { L.egm.manager.designCritic }, { L.egm.manager.hostileCriticArchitectureFailureCases }),
        STRUCTURAL("structural.md", { L.egm.manager.structure }, { L.egm.manager.theDocumentsLayoutSectionsHeadings }),
        STYLE("style.md", { L.egm.manager.style }, { L.egm.manager.copyEditorClearPreciseNoFiller }),
        READINESS("implementation_readiness.md", { L.egm.manager.implementationReadiness }, { L.egm.manager.techLeadCanThePlanBe }),
        CODEBASE("codebase_details.md", { L.egm.manager.codebaseDetails }, { L.egm.manager.checksThePlanAgainstTheReal });
        val label: String get() = labelText()
        val description: String get() = descriptionText()

        /** The persona's name in EGM's skills (egm-design, egm-zoom-out, …). */
        val egmName: String get() = "egm-" + if (this == DESIGN) "design" else file.removeSuffix(".md").replace('_', '-')
    }

    enum class Preset(private val labelText: () -> String, val reviewers: Set<Persona>) {
        QUICK({ L.egm.manager.quick2 }, setOf(Persona.COMPREHENSION, Persona.DESIGN)),
        STANDARD({ L.egm.manager.standard3 }, setOf(Persona.COMPREHENSION, Persona.DESIGN, Persona.READINESS)),
        FULL({ L.egm.manager.full8 }, Persona.entries.toSet());
        val label: String get() = labelText()
    }

    /** Where Install gets EGM from. */
    enum class Source(private val labelText: () -> String, private val descriptionText: () -> String) {
        RELEASE({ L.egm.manager.newestRelease }, { L.egm.manager.egmsPublishedReleaseCheckedAgainstIts }),
        MAIN({ L.egm.manager.developmentVersionMain }, { L.egm.manager.egmsMainBranchAsItIs });
        val label: String get() = labelText()
        val description: String get() = descriptionText()
    }

    enum class Command(val token: String, private val descriptionText: () -> String, private val argumentHintText: () -> String) {
        FULL("egm", { L.egm.manager.egmBrainstormDesignDocGoldfishReview }, { L.egm.manager.task }),
        LITE("egm-lite", { L.egm.manager.egmLiteChecklistOneGoldfishReview }, { L.egm.manager.task }),
        REVIEW("egm-review", { L.egm.manager.egmGoldfishReviewOfAnExisting }, { L.egm.manager.designDocPath });
        val description: String get() = descriptionText()
        val argumentHint: String get() = argumentHintText()
    }

    data class Settings(
        /** The slash commands work (EGM stays installed when off). */
        val enabled: Boolean = true,
        val reviewers: Set<Persona> = Preset.STANDARD.reviewers,
        /** egm-review stops after each stage for the user (else it runs all stages, then reports once). */
        val checkpoints: Boolean = false,
        /** How often a review stage may run again after the document was fixed. */
        val rounds: Int = 1,
        /** Goldfish reviewers running at the same time. */
        val parallel: Int = 2,
        /** Where design documents and reports go, relative to the project (one folder per topic inside). */
        val artifactDir: String = DEFAULT_ARTIFACT_DIR,
        /** What Install and Update download. */
        val source: Source = Source.RELEASE,
        val chatTemplate: String = DEFAULT_CHAT_TEMPLATE
    )

    data class State(
        /** The installed EGM version (its plugin.json), null when not installed. */
        val version: String? = null,
        /** Where the installed copy came from. */
        val installedSource: Source? = null,
        /** The main-branch commit installed (7 characters), for [Source.MAIN]. */
        val installedCommit: String? = null,
        /** The newest release seen by the last check. */
        val latest: String? = null,
        /** The main branch's newest commit seen by the last check (7 characters). */
        val latestCommit: String? = null,
        /** The installed copy has egm-lite (EGM added it after release 0.1.1). */
        val hasLite: Boolean = false,
        val task: String? = null,
        val progress: String? = null,
        val message: String? = null,
        val isError: Boolean = false,
        val log: List<String> = emptyList()
    ) {
        val busy: Boolean get() = task != null
        val hasUpdate: Boolean get() = if (installedSource == Source.MAIN) {
            installedCommit != null && latestCommit != null && latestCommit != installedCommit
        } else {
            version != null && latest != null && (PluginVersions.compare(latest, version) ?: 0) > 0
        }
        /** What is installed, for the page: "v0.1.1", or "main 70406c4" for the development version. */
        val label: String? get() = version?.let { v -> if (installedSource == Source.MAIN) "main ${installedCommit ?: v}" else "v$v" }
    }

    const val DEFAULT_ARTIFACT_DIR = ".egm"
    const val MAX_ROUNDS = 3
    const val MAX_PARALLEL = 4

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private lateinit var appContext: Context
    private var job: Job? = null

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    }

    private val prefs get() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------- paths ----------------

    private val home get() = LocalEnvironmentManager.getHomeDir(appContext)
    /** EGM's own files, exactly as released. */
    val rootDir: File get() = File(home, ".antigem/egm")
    /** The app's rules for the planner and the reviewers of a Jarvis run (rewritten from the settings). */
    val adapterDir: File get() = File(home, ".antigem/egm-antigem")
    private val plannerFile get() = File(adapterDir, "planner.md")
    private val goldfishFile get() = File(adapterDir, "goldfish.md")

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        _settings.value = load()
        _state.update { it.copy(version = prefs.getString(KEY_VERSION, null), installedSource = installedSourcePref(), installedCommit = prefs.getString(KEY_COMMIT, null)) }
        refresh()
    }

    fun clearMessage() = _state.update { it.copy(message = null, isError = false) }

    private fun report(message: String, isError: Boolean = false) = _state.update { it.copy(message = message, isError = isError) }

    private fun progress(text: String) = _state.update { it.copy(progress = text) }

    private fun appendLog(line: String) = _state.update { it.copy(log = (it.log + line).takeLast(200)) }

    // ---------------- install, update, remove ----------------

    /** Re-reads what is installed (the folder may have been removed in the terminal) and rewrites the rule files. */
    fun refresh() = scope.launch {
        if (_state.value.busy) return@launch
        val version = if (File(rootDir, "skills").isDirectory) readVersion() ?: prefs.getString(KEY_VERSION, null) ?: "?" else null
        if (version == null) prefs.edit().remove(KEY_VERSION).remove(KEY_SOURCE).remove(KEY_COMMIT).apply()
        else prefs.edit().putString(KEY_VERSION, version).apply()
        _state.update {
            it.copy(
                version = version,
                installedSource = installedSourcePref(),
                installedCommit = if (version == null) null else prefs.getString(KEY_COMMIT, null),
                hasLite = version != null && hasLiteSkill()
            )
        }
        if (version != null) runCatching { writeAdapterFiles() }.onFailure { Log.w(TAG, "rule files: ${it.message}") }
    }

    /** Looks up the newest version of the chosen source (shown as an update on the page). */
    fun checkForUpdate() = scope.launch {
        when (_settings.value.source) {
            Source.RELEASE -> runCatching { latestRelease() }
                .onSuccess { r -> _state.update { it.copy(latest = r.version) } }
                .onFailure { Log.w(TAG, "update check: ${it.message}") }
            Source.MAIN -> runCatching { latestMainCommit() }
                .onSuccess { sha -> _state.update { it.copy(latestCommit = sha.take(7)) } }
                .onFailure { Log.w(TAG, "update check: ${it.message}") }
        }
    }

    /**
     * Installs EGM from the chosen source ([Settings.source]), or replaces the installed copy with the newest one of
     * that source (Update, or a switch between release and main).
     */
    fun install() = runTask("install") {
        val source = _settings.value.source
        val work = File(home, ".antigem/egm-download")
        work.deleteRecursively()
        work.mkdirs()
        try {
            val zip = File(work, "egm.zip")
            // (release version, main commit): one of them
            val got: Pair<String?, String?> = when (source) {
                Source.RELEASE -> {
                    progress(L.egm.manager.lookingUpTheNewestEgmRelease)
                    val release = latestRelease()
                    appendLog(L.egm.manager.releaseTagZipname(release.tag, release.zipName.ifBlank { L.egm.manager.sourceArchive }))
                    progress(L.egm.manager.downloadingEgmVersion(release.version))
                    download(release.zipUrl, zip)
                    appendLog(L.egm.manager.downloadedValueKb(zip.length() / 1024))
                    release.sumsUrl?.let { url ->
                        val expected = httpGet(url).lineSequence()
                            .map { it.trim().split(Regex("\\s+")) }
                            .firstOrNull { it.size >= 2 && it.last().removePrefix("*") == release.zipName }
                            ?.first()
                        if (expected == null) {
                            appendLog(L.egm.manager.theReleaseListsNoChecksumFor(release.zipName))
                        } else {
                            if (!sha256(zip).equals(expected, ignoreCase = true)) {
                                throw IllegalStateException(L.egm.manager.theDownloadDoesNotMatchThe)
                            }
                            appendLog(L.egm.manager.checksumMatches)
                        }
                    }
                    release.version to null
                }
                Source.MAIN -> {
                    progress(L.egm.manager.lookingUpEgmsMainBranch)
                    val sha = latestMainCommit()
                    appendLog(L.egm.manager.mainBranchAtValueDevelopmentVersion(sha.take(7)))
                    progress(L.egm.manager.downloadingEgmMainValue(sha.take(7)))
                    // That exact commit, so what is installed is what was looked up
                    download("https://codeload.github.com/$REPO/zip/$sha", zip)
                    appendLog(L.egm.manager.downloadedValueKb(zip.length() / 1024))
                    null to sha.take(7)
                }
            }
            val released = got.first
            val commit = got.second
            progress(L.egm.manager.unpacking)
            val staging = File(work, "unpacked")
            staging.mkdirs()
            unzip(zip, staging)
            val bundle = bundleRoot(staging) ?: throw IllegalStateException(L.egm.manager.theDownloadHasNoEgmSkills)
            val missing = REQUIRED.filterNot { File(bundle, it).exists() }
            if (missing.isNotEmpty()) throw IllegalStateException(L.egm.manager.theDownloadIsMissingFiles(missing.joinToString()))
            // The main branch comes as the whole repository (tests, site, CI…): keep what a release ZIP holds
            if (source == Source.MAIN) bundle.listFiles()?.filter { it.name !in RUNTIME }?.forEach { it.deleteRecursively() }
            // The old copy goes as a whole: files a release dropped must not stay behind (EGM's own advice)
            rootDir.deleteRecursively()
            rootDir.parentFile?.mkdirs()
            if (!bundle.renameTo(rootDir)) bundle.copyRecursively(rootDir, overwrite = true)
            val version = readVersion() ?: released ?: "?"
            val edit = prefs.edit().putString(KEY_VERSION, version).putString(KEY_SOURCE, source.name)
            if (commit != null) edit.putString(KEY_COMMIT, commit) else edit.remove(KEY_COMMIT)
            edit.apply()
            _state.update {
                it.copy(
                    version = version, installedSource = source, installedCommit = commit,
                    latest = released ?: it.latest, latestCommit = commit ?: it.latestCommit, hasLite = hasLiteSkill()
                )
            }
            writeAdapterFiles()
            val label = _state.value.label ?: version
            appendLog(L.egm.manager.egmLabelInAbsolutepath(label, rootDir.absolutePath))
            if (!_state.value.hasLite) appendLog(L.egm.manager.egmLabelHasNoEgmLite(label))
            val commands = Command.entries.filter { available(it) }.joinToString { "/${it.token}" }
            report(L.egm.manager.egmLabelInstalledTypeCommandsIn(label, commands))
        } finally {
            work.deleteRecursively()
        }
    }

    /** Removes EGM and the rule files; design documents in projects stay. */
    fun uninstall() = runTask("remove") {
        progress(L.egm.manager.removingEgm)
        rootDir.deleteRecursively()
        adapterDir.deleteRecursively()
        prefs.edit().remove(KEY_VERSION).remove(KEY_SOURCE).remove(KEY_COMMIT).apply()
        _state.update { it.copy(version = null, installedSource = null, installedCommit = null, hasLite = false) }
        appendLog(L.egm.manager.removedPath(rootDir.absolutePath))
        report(L.egm.manager.egmRemovedItsSlashCommandsAre)
    }

    private fun runTask(task: String, block: suspend () -> Unit) {
        if (job?.isActive == true) {
            report(L.egm.manager.somethingIsAlreadyRunningWaitFor, isError = true)
            return
        }
        job = scope.launch {
            _state.update { it.copy(task = task, log = emptyList(), progress = null, message = null, isError = false) }
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "$task failed", e)
                appendLog("✗ ${e.message ?: e.javaClass.simpleName}")
                report(e.message ?: L.egm.manager.failed, isError = true)
            } finally {
                _state.update { it.copy(task = null, progress = null) }
            }
        }
    }

    private data class Release(val tag: String, val version: String, val zipUrl: String, val zipName: String, val sumsUrl: String?)

    private suspend fun latestRelease(): Release {
        val json = JSONObject(httpGet(LATEST_URL))
        val tag = json.optString("tag_name").ifBlank { throw IllegalStateException("The newest EGM release has no version tag.") }
        val assets = json.optJSONArray("assets") ?: JSONArray()
        var zipUrl: String? = null
        var zipName = ""
        var sumsUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (url.isBlank()) continue
            if (name.startsWith(ASSET_PREFIX) && name.endsWith(".zip")) { zipUrl = url; zipName = name }
            if (name == "SHA256SUMS") sumsUrl = url
        }
        // A release without the runtime ZIP: the tag's source archive (one top folder, plus files EGM does not need)
        val url = zipUrl ?: json.optString("zipball_url").ifBlank { null }
            ?: throw IllegalStateException("The release $tag has nothing to download.")
        return Release(tag, tag.removePrefix("v"), url, zipName, if (zipUrl != null) sumsUrl else null)
    }

    private fun hasLiteSkill(): Boolean = File(rootDir, LITE_SKILL).isFile

    /** Where the installed copy came from; a copy installed before this was recorded is a release. */
    private fun installedSourcePref(): Source? =
        if (prefs.getString(KEY_VERSION, null) == null) null
        else prefs.getString(KEY_SOURCE, null)?.let { runCatching { Source.valueOf(it) }.getOrNull() } ?: Source.RELEASE

    /** The main branch's newest commit (the full SHA). */
    private suspend fun latestMainCommit(): String {
        val sha = httpGet(MAIN_COMMIT_URL, accept = "application/vnd.github.sha").trim()
        if (!Regex("[0-9a-f]{40}").matches(sha)) throw IllegalStateException("Could not read EGM's main branch from GitHub.")
        return sha
    }

    private fun readVersion(): String? = runCatching {
        JSONObject(File(rootDir, "plugin.json").readText()).optString("version").ifBlank { null }
    }.getOrNull()

    /** The folder of [dir] that holds EGM: [dir] itself, or its single top folder (a source archive). */
    private fun bundleRoot(dir: File): File? {
        if (File(dir, "skills").isDirectory) return dir
        val only = dir.listFiles()?.singleOrNull { it.isDirectory } ?: return null
        return only.takeIf { File(it, "skills").isDirectory }
    }

    /** Unpacks [zip] into [target]; an entry that would land outside it stops the install. */
    private fun unzip(zip: File, target: File) {
        val base = target.canonicalFile
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                val out = File(base, entry.name).canonicalFile
                if (out.path != base.path && !out.path.startsWith(base.path + File.separator)) {
                    throw IllegalStateException("Unsafe path in the download: ${entry.name}")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { input.copyTo(it) }
                }
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun download(url: String, target: File) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", "AntiGem/${BuildConfig.VERSION_NAME}").build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Download failed (HTTP ${response.code}): $url")
            val body = response.body ?: throw IllegalStateException("Empty response: $url")
            val total = body.contentLength()
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) progress("Downloading… ${done * 100 / total}%")
                    }
                }
            }
        }
    }

    private suspend fun httpGet(url: String, accept: String? = null): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).header("User-Agent", "AntiGem/${BuildConfig.VERSION_NAME}")
        if (accept != null) builder.header("Accept", accept)
        val request = builder.build()
        http.newCall(request).execute().use { response ->
            if (response.code == 403) throw IllegalStateException("GitHub refused the request (HTTP 403, maybe its hourly limit). Try again later.")
            if (!response.isSuccessful) throw IllegalStateException("Download failed (HTTP ${response.code}): $url")
            response.body?.string() ?: throw IllegalStateException("Empty response: $url")
        }
    }

    // ---------------- settings ----------------

    fun update(transform: (Settings) -> Settings) {
        if (!::appContext.isInitialized) return
        val next = normalized(transform(_settings.value))
        _settings.value = next
        save(next)
        if (_state.value.version != null) scope.launch { runCatching { writeAdapterFiles() } }
    }

    private fun normalized(s: Settings) = s.copy(
        reviewers = s.reviewers.ifEmpty { Preset.STANDARD.reviewers },
        rounds = s.rounds.coerceIn(0, MAX_ROUNDS),
        parallel = s.parallel.coerceIn(1, MAX_PARALLEL),
        artifactDir = s.artifactDir.trim().trimEnd('/').ifBlank { DEFAULT_ARTIFACT_DIR },
        chatTemplate = s.chatTemplate.ifBlank { DEFAULT_CHAT_TEMPLATE }
    )

    private fun load(): Settings {
        val p = prefs
        val d = Settings()
        val reviewers = p.getStringSet("reviewers", null)
            ?.mapNotNull { name -> runCatching { Persona.valueOf(name) }.getOrNull() }?.toSet()
        return normalized(
            Settings(
                enabled = p.getBoolean("enabled", d.enabled),
                reviewers = reviewers ?: d.reviewers,
                checkpoints = p.getBoolean("checkpoints", d.checkpoints),
                rounds = p.getInt("rounds", d.rounds),
                parallel = p.getInt("parallel", d.parallel),
                artifactDir = p.getString("artifact_dir", null) ?: d.artifactDir,
                source = p.getString("source", null)?.let { runCatching { Source.valueOf(it) }.getOrNull() } ?: d.source,
                // A template the user never changed is not stored, so a newer app's default reaches them
                chatTemplate = p.getString("chat_template", null) ?: d.chatTemplate
            )
        )
    }

    private fun save(s: Settings) {
        prefs.edit().apply {
            putBoolean("enabled", s.enabled)
            putStringSet("reviewers", s.reviewers.map { it.name }.toSet())
            putBoolean("checkpoints", s.checkpoints)
            putInt("rounds", s.rounds)
            putInt("parallel", s.parallel)
            putString("artifact_dir", s.artifactDir)
            putString("source", s.source.name)
            if (s.chatTemplate == DEFAULT_CHAT_TEMPLATE) remove("chat_template") else putString("chat_template", s.chatTemplate)
        }.apply()
    }

    // ---------------- slash commands ----------------

    /** EGM is installed and its commands are on. */
    val isActive: Boolean get() = ::appContext.isInitialized && _settings.value.enabled && _state.value.version != null

    /** Whether the installed EGM has what [command] runs (egm-lite is missing from releases up to 0.1.1). */
    fun available(command: Command, s: State = _state.value): Boolean = command != Command.LITE || s.hasLite

    /** The EGM command [token] (without the slash) names, when EGM is active and has it. */
    fun command(token: String): Command? =
        if (!isActive) null else Command.entries.firstOrNull { it.token.equals(token, ignoreCase = true) && available(it) }

    /** The commands in the chat's `/` list. */
    fun slashItems(): List<SlashCommandItem> = if (!isActive) emptyList() else Command.entries.filter { available(it) }.map {
        SlashCommandItem(it.token, "/${it.token}", it.description, "custom", argumentHint = it.argumentHint)
    }

    /**
     * The instructions [command] sends, with [args] (the rest of the message: the task, or the document for a review).
     */
    fun expansion(command: Command, args: String): String {
        val s = _settings.value
        return listOf(setupBlock(s), chatTaskBlock(command, args), s.chatTemplate.trim()).joinToString("\n\n")
    }

    private val root get() = rootDir.absolutePath

    private fun skill(name: String) = "$root/skills/$name/SKILL.md"

    /** The facts every EGM run needs, from the settings: where EGM is, which reviewers, the limits. */
    private fun setupBlock(s: Settings): String = buildString {
        val version = _state.value.label?.let { " $it" }.orEmpty()
        appendLine("EGM (Elephant-Goldfish Model$version, $HOMEPAGE) is installed by AntiGem. It makes you plan and defend a design before any code: the Elephant (the main agent, with the whole context) writes a design document, and fresh Goldfish reviewers that know nothing of the conversation try to break it.")
        appendLine("- EGM root: $root (skills/<name>/SKILL.md = the workflows, agents/<file>.md = the Goldfish reviewer personas, resources/document_standards/ = the review standards, docs/ = notes per agent).")
        appendLine("- EGM is not installed as a plugin of your agent here: its skills are not in your skill list and its personas are not registered subagent types. Read the files and follow them; never call a Skill tool for them. Where an EGM file says \${CLAUDE_PLUGIN_ROOT}, \"the plugin root\" or a path like agents/…, resources/… or docs/…, use the EGM root. A skill's references/ folder is next to its SKILL.md.")
        appendLine("- If the EGM root does not exist where you run (an agent on a PC or a server), stop and tell the user that EGM is installed on the phone only.")
        appendLine("- EGM artifact directory: ${s.artifactDir}/<short-topic-name>/ in the project folder (one folder per topic; create it). Drafts, checklists and every review report are files there, not long text in the chat.")
        val chosen = Persona.entries.filter { it in s.reviewers }
        if (chosen.size == Persona.entries.size) {
            appendLine("- Goldfish reviewers: all eight personas, as EGM's skills list them.")
        } else {
            appendLine("- Goldfish reviewers: only ${chosen.joinToString { "${it.egmName} (agents/${it.file})" }}. Wherever an EGM skill lists reviewers (the brainstorm lenses, the review stages, egm-review-loop), keep only these and skip the others; skip a review stage that has none of them and keep the order of the rest. The user chose this in Settings → Agents → EGM. egm-lite has its own single reviewer and is not affected.")
        }
        appendLine("- Do not use the egm-synthesizer persona: dispatch the reviewers of a stage directly and merge their findings yourself (EGM's direct-dispatch fallback).")
        if (s.checkpoints) {
            appendLine("- Review mode: for egm-review use Step = interactive (check in with the user after each stage); do not ask the preset question.")
        } else {
            appendLine("- Review mode: for egm-review use Step = uninterrupted (run the stages without stopping, then write consolidated_review_report.md); do not ask the preset question.")
        }
        appendLine("- Re-reviews: after the document is fixed, run a review stage again at most ${s.rounds} time(s); then record what is left as accepted trade-offs.")
        appendLine("- At most ${s.parallel} Goldfish reviewer(s) at the same time (this runs on a phone).")
        append("- No project code is written or changed before the user explicitly approves the design (in egm-lite: before the user says exec or Proceed).")
    }

    /** What the user asked for, in a normal chat. */
    private fun chatTaskBlock(command: Command, args: String): String = when (command) {
        Command.FULL -> buildString {
            appendLine("The user started the full EGM flow.")
            appendLine(if (args.isBlank()) "Task: none given yet. Ask what they want to build, then start." else "Task: $args")
            appendLine("Phases, in order:")
            appendLine("1. Brainstorm: follow ${skill("egm-brainstorm")} with the user.")
            appendLine("2. Draft: follow ${skill("egm-draft")} to write the design document.")
            appendLine("3. Review: follow ${skill("egm-review")} on that document; fix or contest findings with ${skill("egm-resolve")}.")
            appendLine("4. Approval: give the user the final document's path and what is still open, and ask them to approve it.")
            append("5. Only after the approval: implement exactly the approved design, then tell the user what changed.")
        }
        Command.LITE -> buildString {
            appendLine("The user started EGM lite. Follow ${skill("egm-lite")} (its phase commands: checklist, goldfish / review, exec).")
            append(if (args.isBlank()) "Task: none given yet. Ask what they want to do." else "Task: $args")
        }
        Command.REVIEW -> buildString {
            appendLine("The user started an EGM review of a design document. Follow ${skill("egm-review")}.")
            appendLine(if (args.isBlank()) "TargetFile: none given. Ask the user for the document's path." else "TargetFile: $args (relative to the project folder unless absolute)")
            append("When the review is done, ask the user whether to fix the findings (${skill("egm-resolve")}) before anything else.")
        }
    }

    private fun phases(command: Command): String = when (command) {
        Command.FULL -> "Brainstorm, Draft, Review, Approval, Implement"
        Command.LITE -> "Checklist, Spec review, Approval (exec), Implement, Diff review"
        Command.REVIEW -> "Review, Fixes, Approval"
    }

    /** What the planner does, for its goal. */
    private fun plannerFlow(command: Command, args: String): String = when (command) {
        Command.FULL -> "Run the full EGM flow: ${skill("egm-brainstorm")}, then ${skill("egm-draft")}, then ${skill("egm-review")} (fix or contest findings with ${skill("egm-resolve")}). Then wait for the user's approval; implement only after APPROVED. " +
            (if (args.isBlank()) "The user gave no task yet: ask for it first." else "The user's task: $args")
        Command.LITE -> "Follow ${skill("egm-lite")}. " + (if (args.isBlank()) "The user gave no task yet: ask for it first." else "The user's task: $args")
        Command.REVIEW -> "Run ${skill("egm-review")}. " + (if (args.isBlank()) "The user gave no document yet: ask for its path first." else "TargetFile: $args")
    }

    const val DEFAULT_CHAT_TEMPLATE = """How to run EGM in this chat:
- You are the Elephant: you keep the project context, work with the user and write the documents.
- Goldfish reviewers run in your own fresh-context subagent tool (Claude Code: Agent; Codex: spawn_agent; Antigravity: invoke_subagent). For each reviewer spawn a general-purpose subagent and pass the prompt the skill gives, starting with "Read <EGM root>/agents/<persona file> first and follow it.", with absolute paths. Never pass a summary of this conversation, your opinions or hints about what you think is wrong.
- Tell every reviewer it is read-only (no file changes, no builds or commands that change anything) and must put its whole report in its reply. You write the report files.
- If you have no fresh-context subagent tool, stop before any Goldfish step and tell the user: a review in this same chat is not a Goldfish review.
- Ask the user one question at a time (your question tool if you have one, else plain chat), as EGM says."""
}
