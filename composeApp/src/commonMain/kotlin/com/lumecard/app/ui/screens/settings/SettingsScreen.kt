package com.lumecard.app.ui.screens.settings

import com.lumecard.app.di.rememberInjectedScreenModel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.lumecard.shared.AppVersion
import com.lumecard.shared.data.ExportManager
import com.lumecard.shared.data.ObjectExportBuilder
import com.lumecard.shared.data.ObjectFileKind
import com.lumecard.shared.data.ObjectTransferError
import com.lumecard.shared.data.UpdateManager
import com.lumecard.shared.data.UpdatePlatform
import com.lumecard.shared.data.UpdateState
import com.lumecard.shared.data.AiConfigManager
import com.lumecard.shared.data.WebDavConfigManager
import com.lumecard.app.platform.copyToClipboard
import com.lumecard.shared.domain.scheduler.ReviewMode
import com.lumecard.shared.repository.CardRepository
import com.lumecard.shared.repository.DeckRepository
import com.lumecard.app.i18n.AppLocale
import com.lumecard.app.i18n.I18nStrings
import com.lumecard.app.ui.components.ContextHelpButton
import com.lumecard.app.ui.components.LumeCardDialog
import com.lumecard.app.ui.components.LumeCardTopBar
import com.lumecard.app.ui.components.LumeCardTextField
import com.lumecard.app.ui.screens.ai.AiConfigScreen
import com.lumecard.app.ui.screens.aicard.AiCardScreen
import com.lumecard.app.ui.screens.dashboard.DashboardScreen
import com.lumecard.app.ui.screens.settings.quote.QuoteSettingsScreen
import com.lumecard.app.ui.screens.stats.StatsScreen
import com.lumecard.shared.settings.SettingsSearchResult
import com.lumecard.app.ui.components.UpdateCheckDialog
import com.lumecard.app.ui.components.ErrorDialog
import com.lumecard.app.diagnostics.RuntimeLog
import com.lumecard.app.i18n.I18nManager
import com.lumecard.app.ui.theme.LumeCardTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.Deck
import com.lumecard.shared.model.KnowledgeBase
import com.lumecard.shared.model.CardType
import kotlin.time.Instant
import com.lumecard.app.platform.getAppVersion
import com.lumecard.app.platform.pickSaveFile
import com.lumecard.app.platform.pickOpenFile
import com.lumecard.app.platform.readFileContent
import com.lumecard.app.platform.fileParentDirectory
import com.lumecard.app.platform.readFileHeader
import com.lumecard.app.platform.getMediaBasePath
import com.lumecard.app.platform.platformDeleteFile
import com.lumecard.app.platform.resolveMediaFilePath
import com.lumecard.app.data.LumecardArchive
import com.lumecard.app.data.ExportOutcome
import com.lumecard.app.data.importArchiveMedia
import com.lumecard.app.data.jsonSiblingPath
import com.lumecard.app.data.packageExport
import com.lumecard.app.data.resolveRenamedPath
import com.lumecard.app.platform.installApk
import com.lumecard.app.platform.getApkCacheDir
import com.lumecard.app.platform.isDesktopPlatform
import com.lumecard.app.font.FontInitializer
import com.lumecard.app.font.FontRegistry
import com.lumecard.app.font.registerFontFile
import com.lumecard.app.font.getFontStorageDir
import com.lumecard.app.platform.openDirectory
import org.koin.compose.koinInject

class SettingsScreen(
    @Transient private val onNavigateToHome: (() -> Unit)? = null,
) : Screen {
    override val key: ScreenKey = "Settings"

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settingsViewModel: SettingsViewModel = rememberInjectedScreenModel()
        val strings = koinInject<I18nManager>().strings
        val i18nManager = koinInject<I18nManager>()
        val settingsState = settingsViewModel.state
        val exportManager: ExportManager = koinInject()
        val deckRepository: DeckRepository = koinInject()
        val cardRepository: CardRepository = koinInject()
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val webDavConfigManager: WebDavConfigManager = koinInject()
        val aiConfigManager: AiConfigManager = koinInject()
        val knowledgeBaseRepository: com.lumecard.shared.repository.KnowledgeBaseRepository = koinInject()
        val updateManager: UpdateManager = koinInject()
        val updatePlatform = if (isDesktopPlatform()) UpdatePlatform.DESKTOP else UpdatePlatform.ANDROID
        val spacing = LumeCardTheme.spacing
        val radius = LumeCardTheme.radius

        var defaultConfigName by remember { mutableStateOf("") }
        var aiDefaultConfigName by remember { mutableStateOf("") }
        var showModeDropdown by remember { mutableStateOf(false) }
        var showAnswerModeDropdown by remember { mutableStateOf(false) }
        var showGoalDialog by remember { mutableStateOf(false) }
        var goalInput by remember { mutableStateOf("") }
        var showUpdateDialog by remember { mutableStateOf(false) }
        var runtimeLogText by remember { mutableStateOf<String?>(null) }
        var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
        var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        var currentDestPath by remember { mutableStateOf<String?>(null) }
        var lastFontImportDir by remember { mutableStateOf<String?>(null) }

        // ── Global Settings Search ──────────────────────────
        var searchQuery by remember { mutableStateOf("") }
        var searchResults by remember { mutableStateOf<List<SettingsSearchResult>>(emptyList()) }
        val searchEngine = rememberSettingsSearchEngine(strings)
        LaunchedEffect(searchQuery) {
            searchResults = searchEngine.search(searchQuery)
        }

        fun navigateToSearchResult(result: SettingsSearchResult) {
            searchQuery = ""
            val route = result.entry.route
            when (route) {
                "QuoteSettings" -> navigator.push(com.lumecard.app.ui.screens.settings.quote.QuoteSettingsScreen())
                "WebDAV" -> navigator.push(WebDavConfigScreen())
                "AIConfig" -> navigator.push(AiConfigScreen())
                "AICards" -> navigator.push(com.lumecard.app.ui.screens.aicard.AiCardScreen())
                "Stats" -> navigator.push(StatsScreen())
                "HelpCenter" -> navigator.push(com.lumecard.app.ui.screens.help.HelpScreen())
                else -> {} // "Settings" entries are on the current page
            }
        }

        LaunchedEffect(Unit) {
            settingsViewModel.loadSettings()
            try { withContext(Dispatchers.IO) { webDavConfigManager.getDefault() }?.let { defaultConfigName = it.name } } catch (_: Exception) { }
            try { withContext(Dispatchers.IO) { aiConfigManager.getDefault() }?.let { aiDefaultConfigName = it.name } } catch (_: Exception) { }
        }

        Scaffold(
            topBar = {
                LumeCardTopBar(
                    title = strings.settingsTitle,
                    onBack = {
                        if (onNavigateToHome != null) onNavigateToHome()
                        else navigator.replace(DashboardScreen())
                    },
                    action = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContextHelpButton(articleId = "settings-guide")
                            if (settingsState.isDirty) {
                                FilledTonalButton(
                                    onClick = { settingsViewModel.saveSettings() },
                                    enabled = !settingsState.isSaving,
                                    modifier = Modifier.padding(end = 0.dp)
                                ) {
                                    if (settingsState.isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(strings.actionSave)
                                    }
                                }
                            }
                        }
                    }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                com.lumecard.app.ui.components.SettingsSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = strings.actionSearch,
                    modifier = Modifier.padding(horizontal = spacing.md),
                )

                if (searchQuery.isNotBlank()) {
                    SettingsSearchResults(
                        query = searchQuery,
                        results = searchResults,
                        onResultClick = { navigateToSearchResult(it) },
                        strings = strings,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.section),
                    ) {
                        Spacer(modifier = Modifier.height(spacing.xs))

                        // === Learning ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsLearning,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.settingsDailyGoal) },
                            supportingContent = { Text(strings.settingsDailyGoalDesc) },
                            trailingContent = {
                                TextButton(onClick = {
                                    goalInput = settingsState.dailyGoal.toString()
                                    showGoalDialog = true
                                }) {
                                    Text(
                                        strings.settingsDailyGoalValue(settingsState.dailyGoal),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsNewCards) },
                            supportingContent = { Text(strings.settingsNewCardsDesc) },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilledIconButton(onClick = {
                                        val v = (settingsState.newCardsPerDay - 5).coerceAtLeast(1)
                                        settingsViewModel.setNewCardsPerDay(v)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Text("-", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "${settingsState.newCardsPerDay}",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    FilledIconButton(onClick = {
                                        val v = (settingsState.newCardsPerDay + 5).coerceAtMost(999)
                                        settingsViewModel.setNewCardsPerDay(v)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Text("+", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsReviewMode) },
                            supportingContent = { Text(reviewModeDesc(settingsState.reviewMode)) },
                            trailingContent = {
                                Box {
                                    TextButton(onClick = { showModeDropdown = true }) {
                                        Text(
                                            reviewModeName(settingsState.reviewMode),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = showModeDropdown,
                                        onDismissRequest = { showModeDropdown = false },
                                    ) {
                                        ReviewMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(reviewModeName(mode), style = MaterialTheme.typography.bodyLarge)
                                                        Text(reviewModeDesc(mode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                },
                                                onClick = {
                                                    settingsViewModel.setReviewMode(mode)
                                                    showModeDropdown = false
                                                },
                                                leadingIcon = {
                                                    if (mode == settingsState.reviewMode) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    }
                }

                // === Answer Display ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsAnswerDisplay,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    ListItem(
                        headlineContent = { Text(strings.settingsAnswerMode) },
                        supportingContent = { Text(answerDisplayDesc(settingsState.answerDisplayMode)) },
                        trailingContent = {
                            Box {
                                TextButton(onClick = { showAnswerModeDropdown = true }) {
                                    Text(
                                        answerDisplayName(settingsState.answerDisplayMode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = showAnswerModeDropdown,
                                    onDismissRequest = { showAnswerModeDropdown = false },
                                ) {
                                    AnswerDisplayMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(answerDisplayName(mode), style = MaterialTheme.typography.bodyLarge)
                                                    Text(answerDisplayDesc(mode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            },
                                            onClick = {
                                                settingsViewModel.setAnswerDisplayMode(mode)
                                                showAnswerModeDropdown = false
                                            },
                                            leadingIcon = {
                                                if (mode == settingsState.answerDisplayMode) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }

                // === Appearance ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsAppearance,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    ListItem(
                        headlineContent = { Text(strings.settingsDarkMode) },
                        supportingContent = { Text(strings.settingsDarkModeDesc) },
                        leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                        trailingContent = {
                            Switch(
                                checked = settingsState.isDarkMode,
                                onCheckedChange = { settingsViewModel.setDarkMode(it) },
                            )
                        },
                    )
                }

                // === Language ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsLanguage,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    var showLangDropdown by remember { mutableStateOf(false) }
                    ListItem(
                        headlineContent = { Text(strings.settingsLanguageDesc) },
                        trailingContent = {
                            Box {
                                TextButton(onClick = { showLangDropdown = true }) {
                                    Text(
                                        when (settingsState.language) {
                                            AppLocale.SYSTEM -> i18nManager.systemStrings.langSystem
                                            AppLocale.ZH_CN -> "🇨🇳 ${strings.langZhCn}"
                                            AppLocale.ZH_TW -> "🇹🇼 ${strings.langZhTw}"
                                            AppLocale.EN -> "🇺🇸 ${strings.langEn}"
                                            AppLocale.JA -> "🇯🇵 ${strings.langJa}"
                                            AppLocale.ES -> "🇪🇸 ${strings.langEs}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = showLangDropdown,
                                    onDismissRequest = { showLangDropdown = false },
                                ) {
                                    AppLocale.entries.forEach { locale ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    when (locale) {
                                                        AppLocale.SYSTEM -> "\u2699\uFE0F ${i18nManager.systemStrings.langSystem}"
                                                        AppLocale.ZH_CN -> "🇨🇳 ${strings.langZhCn}"
                                                        AppLocale.ZH_TW -> "🇹🇼 ${strings.langZhTw}"
                                                        AppLocale.EN -> "🇺🇸 ${strings.langEn}"
                                                        AppLocale.JA -> "🇯🇵 ${strings.langJa}"
                                                        AppLocale.ES -> "🇪🇸 ${strings.langEs}"
                                                    }
                                                )
                                            },
                                            onClick = {
                                                settingsViewModel.setLanguage(locale)
                                                showLangDropdown = false
                                            },
                                            leadingIcon = {
                                                if (locale == settingsState.language) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }

                // === Font Scale ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.FormatSize, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(strings.settingsFontScale, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                        Text("${(settingsState.fontScale * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(spacing.xs))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("70%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Slider(
                                modifier = Modifier.weight(1f).padding(horizontal = spacing.sm),
                                value = settingsState.fontScale,
                                onValueChange = { settingsState.fontScale = (it * 20).toInt() / 20f; settingsState.markDirty() },
                                valueRange = 0.7f..1.5f,
                                steps = 15,
                            )
                            Text("150%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // === Fonts ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(strings.settingsFontTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                ) {
                    Column {
                        // Default font selector
                        var showFontDropdown by remember { mutableStateOf(false) }
                        val allFontSpecs = FontRegistry.fonts
                        val currentFontName = FontRegistry.findById(settingsState.defaultFontFamily)?.displayName ?: "Default"
                        ListItem(
                            headlineContent = { Text(strings.cardFont) },
                            trailingContent = {
                                Box {
                                    TextButton(onClick = { showFontDropdown = true }) {
                                        Text(currentFontName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(expanded = showFontDropdown, onDismissRequest = { showFontDropdown = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Default") },
                                            onClick = {
                                                settingsState.defaultFontFamily = ""
                                                FontRegistry.defaultFontId = ""
                                                showFontDropdown = false
                                                settingsState.markDirty()
                                            },
                                        )
                                        allFontSpecs.forEach { spec ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(spec.displayName)
                                                        if (spec.source == com.lumecard.app.font.FontSource.USER_IMPORTED) {
                                                            Spacer(Modifier.width(6.dp))
                                                            Icon(
                                                                Icons.Default.Download,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(14.dp),
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    settingsState.defaultFontFamily = spec.id
                                                    FontRegistry.defaultFontId = spec.id
                                                    showFontDropdown = false
                                                    settingsState.markDirty()
                                                },
                                            )
                                        }
                                    }
                                }
                            },
                        )
                        HorizontalDivider()
                        // Import font (remembers last-used directory within this session)
                        ListItem(
                            headlineContent = { Text(strings.settingsFontImport) },
                            leadingContent = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    val path = pickOpenFile("application/x-font-ttf", initialDirectory = lastFontImportDir)
                                    if (path != null) {
                                        lastFontImportDir = fileParentDirectory(path)
                                        val name = path.substringAfterLast("/").substringAfterLast("\\").substringBeforeLast(".")
                                        val spec = FontRegistry.importFont(path, name)
                                        if (spec != null) {
                                            FontInitializer.saveUserFonts()
                                            snackbarHostState.showSnackbar(strings.settingsFontImportSuccess, duration = SnackbarDuration.Short)
                                        } else {
                                            snackbarHostState.showSnackbar(strings.settingsFontImportFailed, duration = SnackbarDuration.Short)
                                        }
                                    }
                                }
                            },
                        )
                        if (isDesktopPlatform()) {
                            HorizontalDivider()
                            ListItem(
                                headlineContent = { Text(strings.settingsFontOpenDir) },
                                leadingContent = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                modifier = Modifier.clickable { openDirectory(getFontStorageDir()) },
                            )
                        }
                        // User imported fonts list (with delete)
                        val userFonts = FontRegistry.fonts.filter { it.source == com.lumecard.app.font.FontSource.USER_IMPORTED }
                        userFonts.forEach { spec ->
                            ListItem(
                                headlineContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(spec.displayName)
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                trailingContent = {
                                    Row {
                                        val isApplied = spec.id == FontRegistry.defaultFontId
                                        IconButton(onClick = {
                                            settingsState.defaultFontFamily = spec.id
                                            FontRegistry.defaultFontId = spec.id
                                            settingsState.markDirty()
                                        }) {
                                            if (isApplied) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = strings.actionConfirm, tint = MaterialTheme.colorScheme.primary)
                                            } else {
                                                Icon(Icons.Default.AddCircle, contentDescription = strings.actionConfirm, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        var showDeleteConfirm by remember { mutableStateOf(false) }
                                        IconButton(onClick = { showDeleteConfirm = true }) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.actionDelete, tint = MaterialTheme.colorScheme.error)
                                        }
                                        if (showDeleteConfirm) {
                                            AlertDialog(
                                                onDismissRequest = { showDeleteConfirm = false },
                                                title = { Text(spec.displayName) },
                                                text = { Text(strings.settingsFontDeleteConfirm) },
                                                confirmButton = {
                                                    Button(onClick = {
                                                        scope.launch {
                                                            FontRegistry.remove(spec.id)
                                                            FontInitializer.saveUserFonts()
                                                        }
                                                        showDeleteConfirm = false
                                                    }) { Text(strings.actionConfirm) }
                                                },
                                                dismissButton = {
                                                    TextButton(onClick = { showDeleteConfirm = false }) {
                                                        Text(strings.actionCancel)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                // === Splash Quote & Screen Saver ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.splashQuoteTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                ) {
                    ListItem(
                        headlineContent = { Text(strings.splashQuoteTitle) },
                        supportingContent = { Text(strings.splashQuoteSettingsDesc) },
                        leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                        modifier = Modifier.clickable { navigator.push(com.lumecard.app.ui.screens.settings.quote.QuoteSettingsScreen()) },
                        trailingContent = {
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                    )
                }

                // === Study Timer (inside Learning) ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsStudyTimer,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.settingsStudyTimerIdlePause) },
                            supportingContent = { Text(strings.settingsStudyTimerIdlePauseDesc) },
                            trailingContent = {
                                Switch(
                                    checked = settingsState.idlePauseEnabled,
                                    onCheckedChange = { settingsViewModel.setIdlePauseEnabled(it) },
                                )
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsStudyTimerIdlePauseThreshold) },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilledIconButton(onClick = {
                                        val v = (settingsState.idlePauseThresholdSeconds - 5).coerceAtLeast(10)
                                        settingsViewModel.setIdlePauseThresholdSeconds(v)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Text("-", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "${settingsState.idlePauseThresholdSeconds}",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    FilledIconButton(onClick = {
                                        val v = (settingsState.idlePauseThresholdSeconds + 5).coerceAtMost(600)
                                        settingsViewModel.setIdlePauseThresholdSeconds(v)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Text("+", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            },
                        )
                    }
                }

                // === Notifications ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsNotifications,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    ListItem(
                        headlineContent = { Text(strings.settingsDailyReminder) },
                        supportingContent = { Text(strings.settingsDailyReminderDesc) },
                        leadingContent = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        trailingContent = {
                            Switch(
                                checked = settingsState.notificationsEnabled,
                                onCheckedChange = { settingsViewModel.setNotifications(it) },
                            )
                        },
                    )
                }

                // === Data Management ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsDataManagement,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.settingsExport) },
                            supportingContent = { Text(strings.settingsExportDesc) },
                            leadingContent = { Icon(Icons.Default.Share, contentDescription = null) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    try {
                                        val knowledgeBases = knowledgeBaseRepository.getAll().first()
                                        val decks = deckRepository.getAll().first()
                                        val allCards = cardRepository.getAll().first()
                                        val json = withContext(Dispatchers.IO) {
                                            exportManager.exportShareData(knowledgeBases, decks, allCards)
                                        }
                                        // Knowledge bases that reference local media must ship those
                                        // files too, otherwise the JSON points at images the
                                        // recipient does not have. Ask for a .lumecard archive up
                                        // front so the picker suggests the right extension.
                                        val hasLocalMedia = withContext(Dispatchers.IO) {
                                            LumecardArchive.referencedLocalMedia(allCards).isNotEmpty()
                                        }
                                        val baseName = "lumecard_export"
                                        val suggestedName = if (hasLocalMedia) {
                                            "$baseName.${LumecardArchive.EXTENSION}"
                                        } else {
                                            "$baseName.json"
                                        }
                                        val chosenPath = pickSaveFile(
                                            suggestedName,
                                            if (hasLocalMedia) LumecardArchive.MIME_TYPE else "application/json",
                                        )
                                        if (chosenPath == null) {
                                            snackbarHostState.showSnackbar(strings.actionCancel)
                                            return@launch
                                        }
                                        val outcome = withContext(Dispatchers.IO) {
                                            // A `.lumecard` picker name must not turn into
                                            // `x.lumecard.json` when the export falls back to JSON.
                                            val jsonOutputPath = jsonSiblingPath(chosenPath)
                                            packageExport(
                                                manifestJson = json,
                                                cards = allCards,
                                                outputPath = chosenPath,
                                                jsonOutputPath = jsonOutputPath,
                                            )
                                        }
                                        snackbarHostState.showSnackbar(
                                            outcome.exportMessage(strings, json.length, chosenPath)
                                        )
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(strings.settingsExportError(e.message ?: "未知错误"))
                                    }
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsImport) },
                            supportingContent = { Text(strings.settingsImportDesc) },
                            leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    try {
                                        // Accept both .lumecard archives and plain .json exports.
                                        val pickedPath = pickOpenFile("application/zip")
                                        if (pickedPath == null) {
                                            // A null result is either a cancelled picker or an
                                            // unusable selection, so do not claim the user cancelled.
                                            snackbarHostState.showSnackbar(strings.settingsImportHint)
                                            return@launch
                                        }
                                        val isArchive = withContext(Dispatchers.IO) {
                                            readFileHeader(pickedPath, 4)?.let { LumecardArchive.looksLikeZip(it) } == true
                                        }
                                        val json = withContext(Dispatchers.IO) {
                                            if (isArchive) LumecardArchive.readManifest(pickedPath)
                                            else readFileContent(pickedPath)
                                        }
                                        if (json == null) {
                                            snackbarHostState.showSnackbar(
                                                strings.settingsImportError(strings.settingsImportErrorReadFile)
                                            )
                                            return@launch
                                        }
                                        val export = exportManager.importData(json)
                                        if (export == null) {
                                            snackbarHostState.showSnackbar(strings.settingsImportError(strings.settingsImportErrorInvalidJson))
                                            return@launch
                                        }
                                        // Only *scoped* share files can be validated: a full share
                                        // export carries the same exportType but has no objectScope,
                                        // and validate() would reject it as UNKNOWN_OBJECT_TYPE.
                                        val validationError = if (
                                            withContext(Dispatchers.IO) { ObjectExportBuilder.detect(json) } ==
                                            ObjectFileKind.SCOPED
                                        ) {
                                            withContext(Dispatchers.IO) {
                                                ObjectExportBuilder.decode(json)?.let { ObjectExportBuilder.validate(it) }
                                                    ?: ObjectTransferError.INVALID_JSON
                                            }
                                        } else null
                                        if (validationError != null) {
                                            snackbarHostState.showSnackbar(
                                                strings.settingsImportError(strings.objectTransferErrorLabel(validationError.name))
                                            )
                                            return@launch
                                        }
                                        // Extract archived media first: a card must not be inserted
                                        // while its image is still missing on disk.
                                        val mediaOutcome = if (isArchive) {
                                            val entries = withContext(Dispatchers.IO) {
                                                LumecardArchive.listEntries(pickedPath)
                                            }
                                            // A null/empty listing means the archive is damaged or
                                            // over the entry cap. Importing anyway would insert all
                                            // the cards with dead image paths and still say "success".
                                            if (entries.isNullOrEmpty()) {
                                                snackbarHostState.showSnackbar(
                                                    strings.settingsImportError(strings.settingsImportErrorReadFile)
                                                )
                                                return@launch
                                            }
                                            withContext(Dispatchers.IO) {
                                                importArchiveMedia(
                                                    pickedPath,
                                                    entries,
                                                    // Filter by type the same way the writer does.
                                                    // Audio/video are never archived today, so
                                                    // counting them here would report them as
                                                    // missing images on every import.
                                                    referencedPaths = LumecardArchive.referencedLocalMediaFrom(
                                                        export.cards.flatMap { c ->
                                                            c.media.map { it.filePath to it.type.name }
                                                        }
                                                    ),
                                                )
                                            }
                                        } else null
                                        val renames = mediaOutcome?.renamed.orEmpty()
                                        // Each repository insert commits on its own. Track what this
                                        // attempt wrote so a failure can undo it before the media is
                                        // removed; otherwise the catch leaves live rows whose images
                                        // are gone — a half-import that looks successful in the DB.
                                        val insertedKbIds = mutableListOf<String>()
                                        val insertedDeckIds = mutableListOf<String>()
                                        val insertedCardIds = mutableListOf<String>()
                                        try {
                                            withContext(Dispatchers.IO) {
                                            for (ekb in export.knowledgeBases) {
                                                // insert() uses REPLACE. Only rows that did not exist
                                                // belong to this attempt; rolling back a replaced row
                                                // would delete the user's original data.
                                                val existed = knowledgeBaseRepository.getById(ekb.id) != null
                                                knowledgeBaseRepository.insert(
                                                    KnowledgeBase(
                                                        id = ekb.id, name = ekb.name, description = ekb.description,
                                                        icon = ekb.icon,
                                                        createdAt = Instant.parse(ekb.createdAt),
                                                        updatedAt = Instant.parse(ekb.updatedAt),
                                                        version = ekb.version
                                                    )
                                                )
                                                if (!existed) insertedKbIds += ekb.id
                                            }
                                            for (ed in export.decks) {
                                                val existed = deckRepository.getById(ed.id) != null
                                                deckRepository.insert(
                                                    Deck(
                                                        id = ed.id, knowledgeBaseId = ed.knowledgeBaseId,
                                                        name = ed.name, description = ed.description,
                                                        color = ed.color, icon = ed.icon,
                                                        parentId = ed.parentId,
                                                        createdAt = Instant.parse(ed.createdAt),
                                                        updatedAt = Instant.parse(ed.updatedAt),
                                                        version = ed.version
                                                    )
                                                )
                                                if (!existed) insertedDeckIds += ed.id
                                            }
                                            for (ec in export.cards) {
                                                // A rename only happens on a same-name/different-content
                                                // collision, so the card reference must follow the file.
                                                val media = if (renames.isEmpty()) ec.media else {
                                                    ec.media.map { m ->
                                                        resolveRenamedPath(renames, m.filePath)?.let { m.copy(filePath = it) } ?: m
                                                    }
                                                }
                                                val existed = cardRepository.getById(ec.id) != null
                                                cardRepository.insert(
                                                    Card(
                                                        id = ec.id, deckId = ec.deckId,
                                                        type = try { CardType.valueOf(ec.type) } catch (_: Exception) { CardType.BASIC },
                                                        front = ec.front, back = ec.back,
                                                        explanation = ec.explanation, tags = ec.tags,
                                                        title = ec.title, media = media, metadata = ec.metadata,
                                                        createdAt = Instant.parse(ec.createdAt),
                                                        updatedAt = Instant.parse(ec.updatedAt),
                                                        lastReviewedAt = ec.lastReviewedAt?.let { Instant.parse(it) },
                                                        nextReviewAt = ec.nextReviewAt?.let { Instant.parse(it) },
                                                        version = ec.version
                                                    )
                                                )
                                                if (!existed) insertedCardIds += ec.id
                                            }
                                            }
                                        } catch (e: Exception) {
                                            // Undo only the rows this attempt actually wrote, then the
                                            // media. Reversing in child→parent order keeps the soft
                                            // deletes valid under foreign keys, and leaves no live row
                                            // pointing at a file we are about to remove.
                                            withContext(Dispatchers.IO) {
                                                insertedCardIds.forEach { id -> runCatching { cardRepository.delete(id) } }
                                                insertedDeckIds.forEach { id -> runCatching { deckRepository.delete(id) } }
                                                insertedKbIds.forEach { id -> runCatching { knowledgeBaseRepository.delete(id) } }
                                                mediaOutcome?.newlyWrittenPaths?.forEach { path ->
                                                    runCatching {
                                                        platformDeleteFile(
                                                            resolveMediaFilePath(getMediaBasePath(), path)
                                                        )
                                                    }
                                                }
                                            }
                                            throw e
                                        }
                                        val importedKBs = export.knowledgeBases.size
                                        val importedDecks = export.decks.size
                                        val importedCards = export.cards.size
                                        // Files that were in the archive but could not land on disk
                                        // are neither "written" nor "missing", so report them apart.
                                        val failedMedia = mediaOutcome?.failed ?: 0
                                        val importMessage = strings.settingsImportArchiveSuccess(
                                            importedKBs, importedDecks, importedCards,
                                            mediaOutcome?.written ?: 0,
                                            mediaOutcome?.skipped ?: 0,
                                            mediaOutcome?.missing ?: 0,
                                        ) + if (failedMedia > 0) strings.settingsImportFailedMedia(failedMedia) else ""
                                        snackbarHostState.showSnackbar(importMessage)
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(strings.settingsImportError(e.message ?: strings.errorUnknown))
                                    }
                                }
                            },
                        )
                        HorizontalDivider()
                        // Independent scoped-import entry point. The full-import button above is a
                        // separate path (hardened here); this screen refuses FULL exports.
                        ListItem(
                            headlineContent = { Text(strings.objectTransferEntry) },
                            supportingContent = { Text(strings.objectTransferEntryDesc) },
                            leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
                            modifier = Modifier.clickable {
                                // The screen key is constant; a double tap would otherwise leave
                                // two identical screens on the back stack.
                                if (navigator.lastItemOrNull?.key != ObjectImportScreen().key) {
                                    navigator.push(ObjectImportScreen())
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsCloudSync) },
                            supportingContent = {
                                Text(
                                    if (defaultConfigName.isNotEmpty()) "$defaultConfigName | ${strings.settingsCloudSyncDesc}"
                                    else strings.settingsCloudSyncDesc,
                                )
                            },
                            leadingContent = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            modifier = Modifier.clickable { navigator.push(WebDavConfigScreen()) },
                            trailingContent = {
                                TextButton(onClick = { navigator.push(WebDavConfigScreen()) }) {
                                    Text(
                                        if (defaultConfigName.isNotEmpty()) defaultConfigName
                                        else strings.settingsSyncNotConfigured,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }

                // === AI Config ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.aiConfig,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.aiTitle) },
                            supportingContent = { Text(strings.aiConfigDesc) },
                            leadingContent = { Icon(Icons.Default.SmartToy, contentDescription = null) },
                            modifier = Modifier.clickable { navigator.push(AiConfigScreen()) },
                            trailingContent = {
                                TextButton(onClick = { navigator.push(AiConfigScreen()) }) {
                                    Text(
                                        if (aiDefaultConfigName.isNotEmpty()) aiDefaultConfigName
                                        else strings.aiNotConfigured,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }

                // === AI Card Generation ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(spacing.xs))
                    Text(strings.aiCardGeneration, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.aiCardGeneration) },
                            supportingContent = { Text(strings.aiCardGenerationDesc) },
                            leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                            modifier = Modifier.clickable { navigator.push(com.lumecard.app.ui.screens.aicard.AiCardScreen()) },
                            trailingContent = {
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                        )
                    }
                }

                // === Help Center ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Help, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.helpCenter,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column {
                        ListItem(
                            headlineContent = { Text(strings.helpCenter) },
                            supportingContent = { Text(strings.helpCenterSearchPlaceholder) },
                            leadingContent = { Icon(Icons.Default.QuestionAnswer, contentDescription = null) },
                            trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            modifier = Modifier.clickable {
                                navigator.push(com.lumecard.app.ui.screens.help.HelpScreen())
                            },
                        )
                    }
                }

                // === About ===
                Row(
                    modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(spacing.sm))
                    Text(
                        strings.settingsAbout,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = radius.card,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(spacing.lg))
                        Surface(
                            shape = radius.pill,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("LC", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.height(spacing.sm))
                        Text(strings.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("v${getAppVersion()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(spacing.md))
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsCheckUpdate) },
                            supportingContent = { Text("v${getAppVersion()}") },
                            leadingContent = { Icon(Icons.Default.Refresh, contentDescription = null) },
                            modifier = Modifier.clickable {
                                updateState = UpdateState.Checking
                                showUpdateDialog = true
                                scope.launch {
                                    val info = updateManager.checkForUpdate(getAppVersion(), updatePlatform)
                                    updateState = if (info?.hasUpdate == true) {
                                        UpdateState.UpdateAvailable(info)
                                    } else if (info != null) {
                                        UpdateState.UpToDate
                                    } else {
                                        UpdateState.Error(strings.updateError)
                                    }
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsDeveloper) },
                            trailingContent = { Text("Brucegot9stars", style = MaterialTheme.typography.bodyMedium) },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsRuntimeLogs) },
                            modifier = Modifier.clickable {
                                scope.launch {
                                    runtimeLogText = withContext(Dispatchers.IO) { RuntimeLog.recent() }
                                        .ifBlank { strings.settingsRuntimeLogsEmpty }
                                }
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(strings.settingsLicense) },
                            trailingContent = { Text(strings.settingsOpenSource, style = MaterialTheme.typography.bodyMedium) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xxl))
                    }
                }
            }
        }

        if (showGoalDialog) {
            LumeCardDialog(
                title = strings.settingsGoalDialogTitle,
                onDismiss = { showGoalDialog = false },
                onConfirm = {
                    goalInput.toIntOrNull()?.let { settingsViewModel.setDailyGoal(it) }
                    showGoalDialog = false
                },
                confirmText = strings.actionOk,
                confirmEnabled = goalInput.toIntOrNull() != null,
            ) {
                LumeCardTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it.filter { c -> c.isDigit() } },
                    label = strings.settingsCardCount,
                )
            }
        }

        ErrorDialog(
            error = runtimeLogText,
            title = strings.settingsRuntimeLogs,
            description = "",
            onDismiss = { runtimeLogText = null },
        )

        if (showUpdateDialog) {
            UpdateCheckDialog(
                updateState = updateState,
                onDismiss = { showUpdateDialog = false },
                onCheckUpdate = {
                    updateState = UpdateState.Checking
                    scope.launch {
                        val info = updateManager.checkForUpdate(getAppVersion(), updatePlatform)
                        updateState = if (info?.hasUpdate == true) {
                            UpdateState.UpdateAvailable(info)
                        } else if (info != null) {
                            UpdateState.UpToDate
                        } else {
                            UpdateState.Error(strings.updateError)
                        }
                    }
                },
                    onUpdate = {
                        val info = (updateState as? UpdateState.UpdateAvailable)?.info ?: return@UpdateCheckDialog
                        downloadJob = scope.launch {
                            updateState = UpdateState.Downloading()
                            try {
                                val asset = info.assets.firstOrNull()
                                if (asset == null) {
                                    updateState = UpdateState.Error(strings.updateDownloadFailed)
                                    return@launch
                                }
                                val filename = asset.name
                                currentDestPath = com.lumecard.app.platform.platformJoinPath(getApkCacheDir().absolutePath, filename)
                                val success = updateManager.downloadApk(asset.downloadUrl, currentDestPath!!, asset.size) { downloaded, total ->
                                    updateState = UpdateState.Downloading(downloaded, total)
                                }
                                if (success) {
                                    updateState = UpdateState.Installing
                                    val installed = installApk(currentDestPath!!)
                                    if (installed) {
                                        updateState = UpdateState.Complete
                                    } else {
                                        updateState = UpdateState.Error(strings.updateInstallFailed)
                                    }
                                } else {
                                    updateState = UpdateState.Error(strings.updateDownloadFailed)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                RuntimeLog.failure("Application update", e)
                                println("[LumeCard] Update error: ${e::class.simpleName} ${e.message}")
                                e.printStackTrace()
                                updateState = UpdateState.Error("更新失败：${e::class.simpleName}: ${e.message ?: "未知错误"}")
                            }
                        }
                    },
                    onCancel = {
                        downloadJob?.cancel()
                        downloadJob = null
                        currentDestPath?.let { path ->
                            if (com.lumecard.app.platform.platformPathExists(path)) {
                                com.lumecard.app.platform.platformDeleteFile(path)
                            }
                        }
                        currentDestPath = null
                        updateState = UpdateState.Idle
                        showUpdateDialog = false
                    },
                onCopyError = { errorMsg ->
                    scope.launch {
                        try {
                            copyToClipboard(errorMsg)
                            snackbarHostState.showSnackbar(strings.updateCopySuccess)
                        } catch (_: Exception) {
                            snackbarHostState.showSnackbar(strings.updateCopyError)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun answerDisplayName(mode: AnswerDisplayMode): String {
    val s = koinInject<I18nManager>().strings
    return when (mode) {
        AnswerDisplayMode.FLIP -> s.displayFlip
        AnswerDisplayMode.SPLIT -> s.displaySplit
    }
}

@Composable
private fun answerDisplayDesc(mode: AnswerDisplayMode): String {
    val s = koinInject<I18nManager>().strings
    return when (mode) {
        AnswerDisplayMode.FLIP -> s.displayFlipDesc
        AnswerDisplayMode.SPLIT -> s.displaySplitDesc
    }
}

@Composable
private fun reviewModeName(mode: ReviewMode): String {
    val s = koinInject<I18nManager>().strings
    return when (mode) {
        ReviewMode.FSRS -> s.algoFsrs
        ReviewMode.SM2 -> s.algoSm2
        ReviewMode.LEITNER -> s.algoLeitner
        ReviewMode.SIMPLE -> s.algoSimple
    }
}

@Composable
private fun reviewModeDesc(mode: ReviewMode): String {
    val s = koinInject<I18nManager>().strings
    return when (mode) {
        ReviewMode.FSRS -> s.algoFsrsDesc
        ReviewMode.SM2 -> s.algoSm2Desc
        ReviewMode.LEITNER -> s.algoLeitnerDesc
        ReviewMode.SIMPLE -> s.algoSimpleDesc
    }
}

/**
 * Turn an [ExportOutcome] into a user-facing message.
 *
 * Missing media is reported explicitly instead of being folded into "success": the archive is
 * valid but some referenced images were already gone from disk before the export ran.
 *
 * The written file name is appended whenever it differs from what the user picked, because a
 * fallback (`writeFailed`, or every image missing) silently changes both the format and the name,
 * and the user needs to know what to look for in their file manager.
 */
private fun ExportOutcome.exportMessage(strings: I18nStrings, jsonLength: Int, chosenPath: String): String {
    val writtenName = path.substringAfterLast('/').substringAfterLast('\\')
    val chosenName = chosenPath.substringAfterLast('/').substringAfterLast('\\')
    val base = when {
        // Checked *before* writeFailed: both can be true at once, and "a plain JSON was exported
        // instead" would be a lie when the fallback write failed too (nothing landed at all).
        // Reuses the localized WRITE_FAILED label rather than the read-error string, which would
        // tell the user the wrong thing about what failed.
        plainJsonWriteFailed ->
            strings.objectTransferExportFailed(
                strings.objectTransferErrorLabel(ObjectTransferError.WRITE_FAILED.name)
            )
        // A write that broke off must be stated explicitly: the user asked for an archive and got JSON.
        writeFailed -> strings.settingsExportArchiveFailed()
        !isArchive && mediaMissing > 0 -> strings.settingsExportMissingMedia(mediaMissing)
        isArchive && mediaMissing > 0 ->
            strings.settingsExportArchiveSuccess(mediaIncluded) + " · " + strings.settingsExportMissingMedia(mediaMissing)
        isArchive -> strings.settingsExportArchiveSuccess(mediaIncluded)
        else -> strings.settingsExportSuccess(jsonLength)
    }
    return when {
        writtenName.isBlank() -> base
        // Only name the file when it differs from the name the user picked: repeating the obvious
        // for a normal export would just add noise to the snackbar.
        writtenName == chosenName -> base
        else -> "$base · $writtenName"
    }
}

