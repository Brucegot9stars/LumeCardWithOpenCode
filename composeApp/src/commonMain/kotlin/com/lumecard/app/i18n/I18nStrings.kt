package com.lumecard.app.i18n

interface I18nStrings {
    val appName: String get() = "LumeCard"

    val navHome: String
    val navSettings: String
    val navStats: String

    val actionBack: String
    val actionSave: String
    val actionCancel: String
    val actionDelete: String
    val actionConfirm: String
    val actionEdit: String
    val actionCreate: String
    val actionLearning: String
    val actionOk: String
    val actionDone: String
    val actionSearch: String
    val actionSort: String
    val actionConfigure: String
    val actionSync: String
    val actionRetry: String

    val errorTitle: String
    val errorDesc: String
    val errorUnknown: String
    val settingsRuntimeLogs: String
    val settingsRuntimeLogsEmpty: String
    val settingsSyncFailureDetails: String
    val crashAppError: String
    val crashAppErrorDesc: String
    val crashCompositionError: String
    val crashRenderErrorDesc: String
    val timeHours: String
    val timeMinutes: String
    val timeSeconds: String

    val dashStartLearning: String
    fun dashActivePlans(count: Int): String
    val dashPendingReview: String
    fun dashDuePlans(count: Int): String
    val dashDueCardsLabel: String
    fun dashDueCardsCount(count: Int): String
    fun dashKBCount(count: Int): String
    val dashManageDecks: String
    val dashQuickActions: String
    val dashTodayStudy: String
    val dashTotalCards: String
    val dashDecksWithCards: String
    val dashDecksLabel: String
    val dashNoCardsAvailable: String
    val dashNoDecksYet: String
    val dashCreateFirstDeck: String
    val dashBeginJourney: String
    val dashJourneyDesc: String
    val dashMyDecks: String
    fun dashDecksAvailable(count: Int): String
    fun dashCardsCount(count: Int): String

    val modeMixed: String
    val modeMixedDesc: String
    val modeSingle: String
    val modeSingleDesc: String
    val modeMulti: String
    val modeMultiDesc: String
    val modeTitle: String
    val modeSelectDecks: String
    val modeNoDecks: String
    fun modeCardsCount(count: Int): String
    val modeStartMixed: String
    val modeStartSingle: String
    val modeStartMulti: String
    val modeStartLearning: String
    val modeSelectMode: String

    val studyShowAnswer: String
    val studyCorrectAnswer: String
    val studyYourAnswer: String
    val studyPreviousCard: String
    val studyRatingForgot: String
    val studyRatingHard: String
    val studyRatingGood: String
    val studyRatingEasy: String
    val studyRatingPrompt: String
    val studyProgress: String
    fun studyProgressText(current: Int, total: Int): String
    val studyNoCards: String
    val studyGoCreateCards: String
    val studyComplete: String
    fun studyCompleteMsg(count: Int): String
    val studyCompleteReviewed: String
    val studyCompleteTimeSpent: String
    val studyCompleteXpEarned: String
    val studySwipeEasy: String
    val studySwipeBack: String
    val studyQuestion: String
    val studyAnswer: String
    val studyExplanation: String
    val studyRevealed: String
    val studyClozeHint: String

    val studyCardTypeBasic: String
    val studyCardTypeReversed: String
    val studyCardTypeCloze: String
    val studyCardTypeChoice: String
    val studyCardTypeMarkdown: String
    val studyCardTypeAi: String
    val studyCardTypeRichText: String
    val studyModeTitle: String
    val studyModeDesc: String
    val studyContinueAll: String
    fun studyNewCards(count: Int): String
    fun studyRandom(count: Int): String

    val deckCreate: String
    val deckEdit: String
    val deckDelete: String
    val deckName: String
    val deckDesc: String
    val deckNamePlaceholder: String
    val deckDescPlaceholder: String
    val deckConfirmDelete: String
    fun deckDeleteConfirmText(name: String): String
    val deckDeleted: String
    val deckSortName: String
    val deckSortCreated: String
    val deckSortModified: String
    val deckSortStudyTime: String
    val deckSortTitle: String
    fun deckSortByLabel(field: String): String
    val deckEmpty: String
    val deckEmptyDesc: String
    val deckViewCards: String
    val deckManageTitle: String
    val deckListTitle: String
    fun deckCardsCount(count: Int): String

    val cardCreate: String
    val cardEdit: String
    val cardDelete: String
    val cardType: String
    val cardPreview: String
    val cardQuestionLabel: String
    val cardAnswerLabel: String
    val cardExplanation: String
    val cardExplanationHint: String
    fun cardExplanationTooLong(limit: Int): String
    val cardFrontLabel: String
    val cardBackLabel: String
    val cardTitle: String
    val cardFrontLabelRev: String
    val cardBackLabelRev: String
    val cardFrontPlaceholder: String
    val cardBackPlaceholder: String
    val cardTags: String
    val cardHorizontalCenter: String
    val cardVerticalCenter: String
    val cardFont: String
    val cardFontSize: String
    val cardTagsPlaceholder: String
    val cardTagsHint: String
    val cardTypeHelp: String
    val cardCollapse: String
    val cardExpand: String
    val cardExample: String
    val cardSortTitle: String
    val cardSortName: String
    val cardSortCreated: String
    val cardSortModified: String
    val cardSortStudyTime: String
    fun cardSortByLabel(field: String): String
    val cardEmpty: String
    val cardEmptyDesc: String
    val cardAdd: String
    val cardNoCards: String
    val cardNoCardsDesc: String
    val cardSaved: String

    val cardTypeBasic: String
    val cardTypeReversed: String
    val cardTypeCloze: String
    val cardTypeChoice: String
    val cardTypeTrueFalse: String
    val cardTypeTrueFalseDesc: String
    val cardTypeTrueFalseHelp: String
    val cardTypeTrueFalseExample: String
    val cardTrueFalseStatement: String
    val cardTrueFalseExplanation: String
    val trueFalseTrue: String
    val trueFalseFalse: String
    val cardTypeMarkdown: String
    val cardTypeAi: String
    val cardTypeRichText: String
    val cardTypeBasicDesc: String
    val cardTypeReversedDesc: String
    val cardTypeClozeDesc: String
    val cardTypeChoiceDesc: String
    val cardTypeMarkdownDesc: String
    val cardTypeAiDesc: String
    val cardTypeRichTextDesc: String
    val cardTypeBasicHelp: String
    val cardTypeReversedHelp: String
    val cardTypeClozeHelp: String
    val cardTypeChoiceHelp: String
    val cardTypeMarkdownHelp: String
    val cardTypeAiHelp: String
    val cardTypeRichTextHelp: String
    val cardTypeBasicExample: String
    val cardTypeReversedExample: String
    val cardTypeClozeExample: String
    val cardTypeChoiceExample: String
    val cardTypeMarkdownExample: String
    val cardTypeAiExample: String
    val cardTypeRichTextExample: String
    val cardClozeContent: String
    val cardClozeFormatHint: String
    val cardClozePlaceholder: String
    val cardClozeFullText: String
    val cardClozeBackPlaceholder: String
    val cardChoiceQuestion: String
    val cardChoiceQuestionPlaceholder: String
    val cardChoiceOptions: String
    val cardChoiceFormatHint: String
    val cardChoicePlaceholder: String
    val cardMarkdownHint: String

    val settingsTitle: String
    val settingsLearning: String
    val settingsDailyGoal: String
    val settingsDailyGoalDesc: String
    fun settingsDailyGoalValue(count: Int): String
    val settingsNewCards: String
    val settingsNewCardsDesc: String
    val settingsReviewMode: String
    val settingsAnswerDisplay: String
    val settingsAnswerMode: String
    val settingsAppearance: String
    val settingsDarkMode: String
    val settingsDarkModeDesc: String
    val settingsNotifications: String
    val settingsDailyReminder: String
    val settingsDailyReminderDesc: String
    val settingsDataManagement: String
    val settingsFontTitle: String
    val settingsFontImport: String
    val settingsFontImportSuccess: String
    val settingsFontImportFailed: String
    val settingsFontDeleteConfirm: String
    val settingsFontOpenDir: String
    val settingsExport: String
    val settingsExportDesc: String
    fun settingsExportSuccess(length: Int): String
    fun settingsExportError(msg: String): String
    val settingsImport: String
    val settingsImportDesc: String
    val settingsImportHint: String
    fun settingsImportError(msg: String): String
    val settingsImportErrorReadFile: String
    val settingsImportErrorInvalidJson: String
    fun settingsImportSuccess(kbs: Int, decks: Int, cards: Int): String
    /**
     * Export result. [mediaIncluded] > 0 means a .lumecard archive was written;
     * [mediaMissing] > 0 means some referenced files no longer exist on disk.
     */
    fun settingsExportArchiveSuccess(mediaIncluded: Int): String
    /**
     * The archive write broke off midway and the export fell back to a plain JSON file, so the
     * media files are *not* included. Must be shown instead of a success message.
     */
    fun settingsExportArchiveFailed(): String
    fun settingsExportMissingMedia(mediaMissing: Int): String
    /**
     * Import result. [mediaWritten] / [mediaSkipped] / [mediaMissing] describe archived
     * media handling and are all 0 for a plain JSON import.
     */
    fun settingsImportArchiveSuccess(
        kbs: Int,
        decks: Int,
        cards: Int,
        mediaWritten: Int,
        mediaSkipped: Int,
        mediaMissing: Int,
    ): String
    /**
     * Suffix appended to the success message when archived media files were present but could not
     * be written to disk. Kept separate from [settingsImportArchiveSuccess] so plain JSON imports
     * are unaffected.
     */
    fun settingsImportFailedMedia(failed: Int): String
    val settingsCloudSync: String
    val settingsCloudSyncDesc: String
    val settingsTodayProgress: String
    fun settingsProgressText(current: Int, target: Int): String
    val settingsTodayCompleted: String
    val settingsNewCardsLearned: String
    val settingsAbout: String
    val settingsVersion: String
    val settingsAboutApp: String

    val updateChecking: String
    val updateCheckingDesc: String
    val updateAvailable: String
    val updateUpToDate: String
    val updateUpToDateDesc: String
    val updateCurrentVersion: String
    val updateLatestVersion: String
    val updateReleaseNotes: String
    val updateDownload: String
    val updateError: String
    val actionClose: String
    val emojiChoose: String
    val emojiSearchHint: String
    val settingsCheckUpdate: String
    val updateDownloading: String
    val updateInstalling: String
    val updateComplete: String
    val updateCompleteDesc: String
    val updateInstallFailed: String
    val updateDownloadFailed: String
    val updatePublishedAt: String
    val updateCopyError: String
    val updateCopySuccess: String
    fun updateErrorCopyFormat(version: String, error: String, time: String): String
    val exportErrorPermission: String
    val exportErrorDiskSpace: String
    val exportErrorWrite: String

    val settingsDeveloper: String
    val settingsLicense: String
    val settingsOpenSource: String
    val settingsGoalDialogTitle: String
    val settingsCardCount: String
    val settingsSyncDialogTitle: String
    val settingsWebdavUrl: String
    val settingsWebdavUser: String
    val settingsWebdavPass: String
    val settingsSyncing: String
    fun settingsSyncSuccess(decksCount: Int): String
    fun settingsSyncError(msg: String): String
    val settingsSyncAddConfig: String
    val settingsSyncConfigName: String
    val settingsSyncConfigNamePlaceholder: String
    val settingsSyncLastSync: String
    val settingsSyncNever: String
    val settingsSyncTestConnection: String
    val settingsSyncTestConnecting: String
    val settingsSyncTestSuccess: String
    fun settingsSyncTestError(msg: String): String
    val settingsSyncDeleteConfirm: String
    val settingsSyncSetDefault: String
    val settingsSyncDefault: String
    val settingsSyncNotConfigured: String
    val settingsAutoSync: String
    val settingsAutoSyncDesc: String
    val settingsAutoSyncInterval: String
    val settingsAutoSyncMin15: String
    val settingsAutoSyncMin30: String
    val settingsAutoSyncMin60: String
    val settingsAutoSyncMin120: String
    val settingsAutoSyncRunning: String
    val settingsAutoSyncStopped: String
    val settingsLastSyncTime: String
    val settingsConnectionStatus: String
    val settingsConnected: String
    val settingsDisconnected: String
    val syncForceUpload: String
    val syncForceDownload: String
    val syncForceUploadConfirm: String
    val syncForceUploadConfirmDesc: String
    val syncForceDownloadConfirm: String
    val syncForceDownloadConfirmDesc: String
    val syncScopeData: String
    val syncScopeConfig: String
    val syncForceUploadConfig: String
    val syncForceDownloadConfig: String
    val syncForceUploadConfigConfirm: String
    val syncForceUploadConfigConfirmDesc: String
    val syncForceDownloadConfigConfirm: String
    val syncForceDownloadConfigConfirmDesc: String
    val syncConfigSyncSuccess: String
    val syncNoHistoryFound: String
    val syncFailedToLoadHistory: String
    val syncRestoreHistory: String
    val syncNoHistoryAvailable: String
    fun syncHistoryEntryFormat(timestamp: String, deviceId: String): String
    val syncRestoreData: String
    val syncRestoreConfig: String
    val syncBackupNameFallback: String
    val syncNoLocalBackups: String
    val syncClearAllBackups: String
    val syncClearAllBackupsConfirm: String
    val syncClearAllBackupsDesc: String
    val syncClearAllBackupsDone: String
    val syncRestoreCloud: String
    val syncRestoreCloudConfirm1: String
    val syncRestoreCloudConfirm2: String
    val syncRestoreCloudConfirm3: String
    val syncRestoreCloudInputHint: String
    val syncRestoreCloudDone: String
    val syncLegacyStateWarning: String
    fun syncSkippedHistory(reviews: Int, states: Int): String
    val syncRestoreLocalHistory: String
    val syncRestoreRemoteHistory: String
    val settingsBackupLimits: String
    val settingsMaxCloudBackups: String
    val settingsMaxLocalBackups: String
    fun syncIntervalMinutes(minutes: Int): String
    val webdavProviderLabel: String
    val webdavProviderCustom: String
    val webdavProviderJianguoyun: String
    val webdavProviderNextcloud: String
    val webdavProviderOwncloud: String
    val webdavProviderSyncthing: String
    val settingsLanguage: String
    val settingsLanguageDesc: String
    val settingsFontScale: String

    val aiTitle: String
    val aiConfig: String
    val aiConfigDesc: String
    val aiProvider: String
    val aiProviderCustom: String
    val aiProtocol: String
    val aiModel: String
    val aiFetchModels: String
    val aiModelListNotSupported: String
    val aiApiKey: String
    val aiBaseUrl: String
    val aiSystemPrompt: String
    val aiTemperature: String
    val aiContextWindow: String
    val aiTopP: String
    val aiFrequencyPenalty: String
    val aiPresencePenalty: String
    val aiTestConnection: String
    val aiTestConnecting: String
    val aiTestSuccess: String
    fun aiTestError(msg: String): String
    val aiAddConfig: String
    val aiConfigName: String
    val aiConfigNamePlaceholder: String
    val aiDeleteConfirm: String
    val aiSetDefault: String
    val aiDefault: String
    val aiNotConfigured: String
    val aiConnectionStatus: String
    val aiConnected: String
    val aiDisconnected: String
    val aiSaveSuccess: String
    val aiDeleteSuccess: String

    // AI Card Generation
    val aiCardGeneration: String
    val aiCardGenerationDesc: String
    val aiCardModeAuto: String
    val aiCardModeAutoDesc: String
    val aiCardModeKb: String
    val aiCardModeKbDesc: String
    val aiCardModeBoth: String
    val aiCardModeBothDesc: String
    val aiCardSelectKb: String
    val aiCardSelectDeck: String
    val aiCardSelectConfig: String
    val aiCardSelectConfigLabel: String
    val aiCardNoConfig: String
    val aiCardNoConfigDesc: String
    val aiCardNoKb: String
    val aiCardNoDeck: String
    val aiCardTopic: String
    val aiCardTopicPlaceholder: String
    val aiCardMaterials: String
    val aiCardMaterialsPlaceholder: String
    val aiCardImportFile: String
    val aiCardImportFileError: String
    val aiCardSupportedFormats: String
    val aiCardCount: String
    val aiCardCountDesc: String
    val aiCardAdditionalReqs: String
    val aiCardAdditionalReqsPlaceholder: String
    fun aiCardLargeCountConfirm(count: Int): String
    val aiCardPrompt: String
    val aiCardPromptCopy: String
    val aiCardPromptCopied: String
    val aiCardPromptRestore: String
    val aiCardPromptRestoreConfirm: String
    val aiCardPromptRestored: String
    val aiCardGenerate: String
    val aiCardClear: String
    val aiCardGenerating: String
    fun aiCardResultCreated(count: Int): String
    val aiCardResultDesc: String
    val aiCardConfirmLargeCountTitle: String
    val aiCardErrorNoConfig: String
    val aiCardErrorConnection: String
    val aiCardErrorAuth: String
    val aiCardErrorApi: String
    val aiCardErrorParse: String
    val aiCardErrorRateLimit: String
    val aiCardErrorTimeout: String
    val aiCardErrorNoContent: String
    val aiCardAutoClassify: String
    val aiCardAutoClassifyDesc: String
    val aiCardTopicRequired: String
    val aiCardCancelled: String
    fun aiCardErrorLoadData(message: String): String
    fun aiCardErrorBatch(batch: Int, message: String): String
    fun aiCardErrorGeneration(message: String): String
    val aiCardStopGeneration: String
    val aiCardErrorHeader: String
    val aiCardErrorClipboardLabel: String
    val aiCardErrorCopied: String
    val aiCardErrorCopyButton: String
    fun aiCardLogTitle(count: Int): String
    val aiCardLogEmpty: String
    val aiCardStopDialogTitle: String
    val aiCardStopDialogText: String
    val aiCardDeletePartial: String
    val aiCardStopConfirm: String

    // Move / Merge
    val actionMove: String
    val actionMerge: String
    val moveDeckTitle: String
    val moveCardTitle: String
    val mergeKbTitle: String
    val mergeDeckTitle: String
    fun mergeKbConfirm(source: String, target: String): String
    fun mergeDeckConfirm(source: String, target: String): String
    fun moveDeckConfirm(deck: String, targetKb: String): String
    fun moveCardConfirm(card: String, targetDeck: String): String
    val moveMergeSuccess: String
    fun moveMergeResult(items: Int, conflicts: Int): String
    val mergeDeckConflictDesc: String
    val mergeKbConflictDesc: String
    val confirmNoPrompt60s: String
    val moveDeckNoTarget: String
    val selectTargetKb: String
    val selectTargetDeck: String
    val operationMove: String
    val operationMerge: String

    val kbTitle: String
    val kbCreate: String
    val kbEdit: String
    val kbEmpty: String
    val kbDeleteConfirm: String
    val kbDeleteConfirmDesc: String

    val planTitle: String
    val planCreate: String
    val planEdit: String
    val planCreated: String
    val planUpdated: String
    val planSavedDescCreate: String
    val planSavedDescUpdate: String
    val planEmpty: String
    val planDeleteConfirm: String
    val planDeleteConfirmDesc: String
    val planStatusNotStarted: String
    val planStatusInProgress: String
    val planStatusCompleted: String
    val planDefault: String
    fun planAutoName(deckCount: Int): String
    val planRandom: String
    val planRandomDesc: String
    val planSelectToStart: String
    val planProgress: String
    val planResetConfirm: String
    val planResetConfirmDesc: String
    val planReview: String
    val planLearn: String
    val planAllDoneTitle: String
    val planAllDoneDesc: String
    val planReviewAgain: String
    fun planCardsCount(count: Int): String
    val planSelectCardsTitle: String
    val planNoDecksInKb: String
    val planNoCardsInDeck: String

    val fieldName: String
    val fieldDescription: String

    val warehouseTitle: String
    val warehouseSearch: String
    val warehouseEmpty: String
    val warehouseAdd: String
    val warehouseCreateKB: String
    val warehouseCreateDeck: String
    val warehouseCreateCard: String
    val warehouseEdit: String
    val warehouseCardContent: String
    val warehouseDeleteConfirm: String
    val warehouseDeleteDesc: String
    val warehouseExpandAll: String
    val warehouseCollapseAll: String
    fun warehouseSelectedCount(count: Int): String
    fun warehouseChildCount(count: Int): String

    val statsTitle: String
    val statsOverview: String
    val statsTotalCards: String
    val statsTotalDecks: String
    val statsTotalReviews: String
    val statsTodayLearning: String
    val statsTodayReviews: String
    val statsRetentionRate: String
    fun statsRetentionValue(rate: Double): String
    val statsStudyTime: String
    fun statsStudyTimeValue(minutes: Int): String
    val statsStreak: String
    fun statsStreakValue(days: Int): String
    val statsTimeStats: String
    val statsThisWeek: String
    fun statsThisWeekValue(count: Int): String
    val statsThisMonth: String
    fun statsThisMonthValue(count: Int): String
    val statsTotal: String
    fun statsTotalValue(count: Int): String
    val statsAvgRetention: String
    val statsHabits: String
    val statsStreakDays: String
    val statsCardDistribution: String
    val statsNewCards: String
    val statsForecast: String
    val statsForecastBacklog: String
    fun statsForecastBacklogValue(count: Int): String
    val statsForecastDueToday: String
    val statsForecastDue1Month: String
    val statsForecastDue3Months: String
    val statsForecastDue6Months: String
    val statsForecastDue1Year: String
    val statsForecastDueAllTime: String
    val statsReviewIntervals: String
    val statsReviewIntervalAvg: String
    fun statsReviewIntervalAvgValue(days: Double): String
    val statsReviewIntervalMax: String
    fun statsReviewIntervalMaxValue(days: Int): String
    val statsRetention: String
    val statsRetentionYoung: String
    val statsRetentionMature: String
    val statsRetentionOverall: String
    val statsRetentionPeriodToday: String
    val statsRetentionPeriodYesterday: String
    val statsRetentionPeriodWeek: String
    val statsRetentionPeriodMonth: String
    val statsRetentionPeriodYear: String
    val statsRetentionPeriodAllTime: String
    val statsCardCountsNew: String
    val statsCardCountsLearning: String
    val statsCardCountsYoung: String
    val statsCardCountsMature: String

    val statsResetData: String
    val statsResetDataDesc: String
    val statsResetStep1Title: String
    val statsResetStep1Desc: String
    val statsResetStep2Title: String
    val statsResetStep2Desc: String
    val statsResetInputPrompt: String
    val statsResetStep3Title: String
    val statsResetStep3Desc: String
    val statsResetSuccess: String

    val algoFsrs: String
    val algoFsrsDesc: String
    val algoSm2: String
    val algoSm2Desc: String
    val algoLeitner: String
    val algoLeitnerDesc: String
    val algoSimple: String
    val algoSimpleDesc: String

    val displayFlip: String
    val displayFlipDesc: String
    val displaySplit: String
    val displaySplitDesc: String

    val langSystem: String
    val langZhCn: String
    val langZhTw: String
    val langEn: String
    val langJa: String
    val langEs: String

    val actionCopy: String
    val actionSelectAll: String
    val actionPreview: String
    val editorPlaceholder: String
    val editorEmptyPreview: String
    val editorColorTitle: String
    val editorColorNone: String
    val editorColorRed: String
    val editorColorBlue: String
    val editorColorGreen: String
    val editorColorOrange: String
    val editorColorPurple: String
    val editorColorTeal: String
    val editorColorBrown: String
    val editorColorGray: String
    val editorColorCustom: String
    fun editorFontSizePx(size: Int): String
    val mermaidChartTitle: String
    fun deckNameLabel(name: String): String
    fun deckListTitle(name: String): String
    fun cardListTitle(name: String): String

    val noteMarkdownSupport: String
    val noteOptional: String

    val pasteMedia: String
    val browseMedia: String

    val splashQuoteTitle: String
    val splashQuoteSettingsDesc: String
    val splashQuoteEnabled: String
    val splashQuoteEnabledDesc: String
    val splashQuoteDuration: String
    val splashQuoteDurationDesc: String
    val splashQuoteDirection: String
    val splashQuoteDirectionHorizontal: String
    val splashQuoteDirectionVertical: String
    val splashQuoteFont: String
    val splashQuoteFontSize: String
    val splashQuoteBackground: String
    val splashQuoteBackgroundDesc: String
    val splashQuoteBackgroundDefault: String
    val splashQuoteBackgroundClear: String
    val splashQuoteStrategy: String
    val splashQuoteStrategyRandom: String
    val splashQuoteStrategySequential: String
    val splashQuoteShowAuthor: String
    val splashQuoteShowAuthorDesc: String
    val splashQuotePreview: String
    val splashQuotePreviewDesc: String
    val splashQuoteManage: String
    val splashQuoteManageDesc: String
    val splashQuoteAdd: String
    val splashQuoteEdit: String
    val splashQuoteDelete: String
    val splashQuoteImport: String
    val splashQuoteExport: String
    val splashQuoteImportAppend: String
    val splashQuoteImportOverwrite: String
    val splashQuoteImportSuccess: String
    val splashQuoteExportSuccess: String
    val splashQuoteTextLabel: String
    val splashQuoteAuthorLabel: String
    val splashQuoteEmpty: String
    val splashQuoteDurationSeconds: String
    val splashQuoteDeleteConfirm: String
    val splashQuoteDeleteConfirmDesc: String
    val splashQuoteClearBgConfirm: String
    val splashQuoteFontDefault: String
    val splashQuoteBrowse: String
    val splashQuoteOverrideEnabled: String
    val splashQuoteOverrideGlobal: String
    val splashQuoteBgSolidColor: String
    val splashQuoteBgImage: String
    val splashQuoteBgColorLabel: String
    val splashQuoteBgImageLabel: String
    val splashQuoteLayout: String
    val splashQuoteTextAlign: String
    val splashQuoteAuthorAlign: String
    val splashQuoteVerticalPosition: String
    fun splashQuoteContentSpacing(value: Int): String
    fun splashQuotePagePadding(value: Int): String
    fun splashQuoteMaxWidth(value: Int): String
    val splashQuoteUnsavedTitle: String
    val splashQuoteUnsavedDesc: String
    val splashQuoteDiscard: String
    val splashQuoteImportError: String
    fun splashQuoteAuthorPrefix(author: String): String
    fun splashQuoteFontSizeValue(size: Int): String
    val splashQuoteBuiltinSection: String
    val splashQuoteBuiltinHint: String
    val splashQuoteBuiltinDeleteDesc: String
    val splashQuoteBuiltinRestoreAll: String
    val settingsSearchNoResults: String

    // Unified Quote Settings sections
    val splashQuoteAnimation: String
    val splashQuoteAnimationDesc: String
    val splashQuoteAnimationEnable: String
    val splashQuoteAnimationStyle: String
    val splashQuoteAnimationNone: String
    val splashQuoteAnimationTypewriter: String
    val splashQuoteAnimationFadeIn: String
    val splashQuoteAnimationSlideUp: String
    val splashQuoteAnimationSentence: String
    val splashQuoteAdvanced: String

    // Screen Saver
    val settingsScreenSaver: String
    val settingsScreenSaverDesc: String
    val settingsScreenSaverEnabled: String
    val settingsScreenSaverIdleMinutes: String
    val settingsScreenSaverRotation: String

    // Study Timer
    val settingsStudyTimer: String
    val settingsStudyTimerIdlePause: String
    val settingsStudyTimerIdlePauseDesc: String
    val settingsStudyTimerIdlePauseThreshold: String

    // Help Center
    val helpCenter: String
    val helpCenterSearchPlaceholder: String
    val helpCenterNoResults: String
    val helpCenterTableOfContents: String
    val helpCenterRelatedArticles: String
    val helpCenterDangerContent: String
    val helpCenterBackToToc: String
    val helpCenterTip: String
    val helpCenterWarning: String
    val helpCenterDanger: String

    // Welcome Tour
    val welcomeTourTitle: String
    val welcomeTourPage1Title: String
    val welcomeTourPage1Desc: String
    val welcomeTourPage2Title: String
    val welcomeTourPage2Desc: String
    val welcomeTourPage3Title: String
    val welcomeTourPage3Desc: String
    val welcomeTourGetStarted: String
    val welcomeTourNext: String
    val welcomeTourSkip: String

    // Card images (defaults are English fallbacks; each locale overrides below)
    val cardImageLoading: String get() = "Loading image…"
    val cardImageViewer: String get() = "Image viewer"
    val cardImageZoomIn: String get() = "Zoom in"
    val cardImageZoomOut: String get() = "Zoom out"
    val cardImageFit: String get() = "Fit to screen"
    val cardImageClose: String get() = "Close"
    val cardImageSection: String get() = "Images"
    val cardImageAddLocal: String get() = "Add local image"
    val cardImageAddUrl: String get() = "Add image URL"
    val cardImageUrlLabel: String get() = "Image URL (https)"
    val cardImageCaption: String get() = "Caption (optional)"
    val cardImageTarget: String get() = "Show on"
    val cardImageTargetBoth: String get() = "Both sides"
    val cardImageTargetFront: String get() = "Front only"
    val cardImageTargetBack: String get() = "Back only"
    val cardImageRemove: String get() = "Remove"
    val cardImageEmpty: String get() = "No images yet"
    val cardImageHttpsOnly: String get() = "Only https image URLs are supported"
    val cardImageLoadFailed: String get() = "Failed to load image"
    val cardImageDecodeFailed: String get() = "Failed to decode image"
    val cardImageLocalHint: String get() = "Relative media path, file://, content:// or absolute path"
    val cardImageInvalidUrl: String get() = "Enter a valid https URL"
    val cardImageAlignment: String get() = "Alignment"
    val cardImageAlignStart: String get() = "Left"
    val cardImageAlignCenter: String get() = "Center"
    val cardImageAlignEnd: String get() = "Right"
    val cardImageCompress: String get() = "Compress"
    val cardImageCompressHint: String get() = "Shrink images over 2048px on import"

    // ── Object-scoped export / import (defaults are English; each locale overrides below) ──
    val objectTransferTitle: String get() = "Import by object"
    val objectTransferEntry: String get() = "Import by object"
    val objectTransferEntryDesc: String get() = "Import a single knowledge base, deck or card"
    val objectTransferPickFile: String get() = "Choose a file"
    val objectTransferRepick: String get() = "Choose another file"
    val objectTransferFileType: String get() = "File type"
    val objectTransferObjectName: String get() = "Object"
    val objectTransferFullRejected: String get() = "This is a full export. Use the regular Import button in Settings."
    val objectTransferConflictTitle: String get() = "Name conflict"
    val objectTransferConflictOverwrite: String get() = "Overwrite the existing object"
    val objectTransferConflictKeepBoth: String get() = "Keep both (auto-rename)"
    val objectTransferDuplicateTitle: String get() = "Duplicate cards (type + front/back)"
    val objectTransferDuplicateOverwrite: String get() = "Overwrite duplicates"
    val objectTransferDuplicateKeepBoth: String get() = "Keep both"
    val objectTransferDuplicateSkip: String get() = "Skip duplicates"
    val objectTransferTargetKb: String get() = "Target knowledge base"
    val objectTransferTargetDeck: String get() = "Target deck"
    val objectTransferCreateKb: String get() = "Create a new knowledge base"
    val objectTransferCreateDeck: String get() = "Create a new deck"
    val objectTransferNewKbName: String get() = "New knowledge base name"
    val objectTransferNewDeckName: String get() = "New deck name"
    val objectTransferNoKb: String get() = "No knowledge base exists yet — create one below."
    val objectTransferStart: String get() = "Import"
    val objectTransferBusy: String get() = "Importing…"
    val objectTransferExportAction: String get() = "Export this object"
    val objectTransferResultTitle: String get() = "Result"
    val objectTransferConfirmTitle: String get() = "Confirm overwrite"
    val objectTransferConfirmOverwrite: String get() = "Overwrite"

    fun objectTransferExportSuccess(name: String, path: String): String = "Exported \"$name\" to $path"
    fun objectTransferExportFailed(reason: String): String = "Export failed: $reason"
    fun objectTransferImportFailed(reason: String): String = "Import failed: $reason"
    // Counts use a "label: n" shape on purpose: the interface has no plural rules, so
    // "$n card(s)" is the only alternative and it reads as a bug in the UI.
    fun objectTransferImportSuccess(kb: Int, deck: Int, card: Int): String =
        "Imported — knowledge bases: $kb, decks: $deck, cards: $card"
    fun objectTransferSkipped(count: Int): String = "Duplicate cards skipped: $count"
    fun objectTransferRenamed(count: Int): String = "Objects auto-renamed: $count"
    fun objectTransferUnusedMediaRemoved(count: Int): String =
        "Unused files from this import removed: $count"
    fun objectTransferNonImageSkipped(count: Int): String =
        "Audio/video/attachment files not included in exports: $count"
    fun objectTransferMediaFailed(count: Int): String = "Media files that could not be written: $count"
    fun objectTransferPlansScrubbed(count: Int): String = "Learning plans updated: $count"
    fun objectTransferDeleted(kb: Int, deck: Int, card: Int): String =
        "Removed — knowledge bases: $kb, decks: $deck, cards: $card"
    fun objectTransferMediaMissing(count: Int): String =
        "Referenced images missing from the file: $count"
    fun objectTransferExportMediaMissing(count: Int): String =
        "Images not stored locally (not included): $count"
    fun objectTransferRollbackIncomplete(count: Int): String =
        "Imported files that could not be cleaned up: $count"
    fun objectTransferPlanWillDelete(kb: Int, deck: Int, card: Int): String =
        "Overwriting removes — knowledge bases: $kb, decks: $deck, cards: $card. Continue?"

    fun objectTransferTypeLabel(type: String): String = when (type) {
        "knowledgeBase" -> "Knowledge base"
        "deck" -> "Deck"
        "card" -> "Card"
        else -> "Full export"
    }

    fun objectTransferErrorLabel(code: String): String = when (code) {
        "EMPTY_ROOT" -> "No object was selected"
        "UNKNOWN_OBJECT_TYPE" -> "Unknown object type"
        "INVALID_JSON" -> "Invalid JSON"
        "UNSUPPORTED_SCHEMA" -> "Unsupported file version"
        "EMPTY_PAYLOAD" -> "The file contains no importable data"
        "INVALID_ID" -> "The file contains a broken reference"
        "INVALID_TIMESTAMP" -> "The file contains an invalid timestamp"
        "INVALID_CARD_TYPE" -> "The file contains an unknown card type"
        "INVALID_TRUE_FALSE" -> "A true/false card must have a statement, a valid answer and an explanation"
        "DUPLICATE_ID" -> "The file contains duplicate IDs"
        "DECK_CYCLE" -> "The file contains a deck parent cycle"
        "PAYLOAD_TOO_LARGE" -> "The file is too large"
        "TARGET_REQUIRED" -> "Choose a target first"
        "TARGET_NOT_FOUND" -> "The chosen target no longer exists"
        "TARGET_DECK_MISMATCH" -> "The chosen deck does not belong to the target"
        "NO_KNOWLEDGE_BASE" -> "Create a knowledge base first"
        "READ_FAILED" -> "Could not read the file"
        "WRITE_FAILED" -> "Could not write the file"
        else -> code
    }
}
