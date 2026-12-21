package com.aura.phone.ui.recents

import com.aura.phone.core.designsystem.theme.accentStyle
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.phone.AuraApplication
import com.aura.phone.ui.contacts.indexContactPhones
import com.aura.phone.R
import com.aura.phone.core.calllog.CallLogFastCache
import com.aura.phone.core.calllog.CallLogRepository
import com.aura.phone.core.contacts.MyProfileCard
import com.aura.phone.core.designsystem.components.BlockOrReportDialog
import com.aura.phone.core.designsystem.components.ContactAvatar
import com.aura.phone.core.designsystem.components.LineIcon
import com.aura.phone.core.designsystem.components.MonochromeMenuItem
import com.aura.phone.core.designsystem.components.MonochromePopupMenu
import com.aura.phone.core.designsystem.components.NumberActionSheet
import com.aura.phone.core.designsystem.components.PosterSurface
import com.aura.phone.core.designsystem.components.SegmentedListItem
import com.aura.phone.core.designsystem.components.SegmentedSectionLabel
import com.aura.phone.core.designsystem.components.SheetActionRow
import com.aura.phone.core.designsystem.components.SheetCircularAction
import com.aura.phone.core.designsystem.components.SheetDetailHeader
import com.aura.phone.core.designsystem.components.SheetGroupedSurface
import com.aura.phone.core.designsystem.components.SheetHairlineDivider
import com.aura.phone.core.designsystem.components.ViceCircleIconButton
import com.aura.phone.core.designsystem.components.ViceInlineSearchBar
import com.aura.phone.core.designsystem.components.VicePillButton
import com.aura.phone.core.designsystem.components.ViceTopSegmentedPill
import com.aura.phone.core.designsystem.components.blockOrReportNumber
import com.aura.phone.core.designsystem.components.copyPhoneNumberToClipboard
import com.aura.phone.core.designsystem.components.modalTouchBoundary
import com.aura.phone.ui.contacts.formatTimelineDayHeading
import com.aura.phone.core.designsystem.theme.BottomSheetTopShape
import com.aura.phone.core.designsystem.theme.EditorialSerifFamily
import com.aura.phone.core.designsystem.theme.LocalAuraPalette
import com.aura.phone.core.designsystem.theme.LocalReducedMotion
import com.aura.phone.core.designsystem.theme.ManropeDisplayFamily
import com.aura.phone.core.designsystem.theme.NeutralSansFamily
import com.aura.phone.core.designsystem.theme.SuggestedCardShape
import com.aura.phone.core.designsystem.theme.vicePageBackground
import com.aura.phone.core.model.CallDirection
import com.aura.phone.core.model.CallGroup
import com.aura.phone.core.model.CallLogFilter
import com.aura.phone.core.model.ContactItem
import com.aura.phone.core.model.SimAccount
import com.aura.phone.core.model.formatMissedCallDisplayLabel
import com.aura.phone.core.model.formatMissedRingSubtitlePart
import com.aura.phone.core.poster.model.ContactPoster
import com.aura.phone.core.screening.PhoneNumberNormalizer
import com.aura.phone.core.screening.SpamShieldRepository
import com.aura.phone.core.screening.model.ScreeningAction
import com.aura.phone.core.screening.model.ScreeningLogEntry
import com.aura.phone.core.screening.model.SpamClassification
import com.aura.phone.core.settings.CallExtrasRepository
import com.aura.phone.core.settings.RecentsLayoutMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SuggestedCallItem(
    val key: String,
    val number: String,
    val displayName: String,
    val photoUri: String?,
    val reason: String,
    val isMissed: Boolean,
    val latestTimestampMillis: Long
)

private fun resolveRecentContact(contactsByKey: Map<String, ContactItem>, number: String): ContactItem? {
    if (number.isBlank()) return null
    val digits = number.filter { it.isDigit() }
    return when {
        digits.length >= 10 -> contactsByKey[digits.takeLast(10)] ?: contactsByKey[number.trim()]
        digits.isNotEmpty() -> contactsByKey[digits] ?: contactsByKey[number.trim()]
        else -> contactsByKey[number.trim()]
    }
}

data class RecentRowMeta(
    val contact: ContactItem?,
    val phoneLabel: String?,
    val formattedDate: String,
    val canonicalKey: String
)

data class RecentTabData(
    val blockedKeys: Set<String>,
    val trustedKeys: Set<String>,
    val screeningByNumber: Map<String, ScreeningLogEntry>,
    val suggestions: List<SuggestedCallItem>,
    val canonicalByNumber: Map<String, String> = emptyMap(),
    val allSections: List<Map.Entry<String, List<CallGroup>>> = emptyList(),
    val rowMetaById: Map<Long, RecentRowMeta> = emptyMap()
)

private fun resolvePhoneLabelForNumber(contact: ContactItem?, number: String): String? {
    if (contact == null || contact.phones.isEmpty()) return null
    val groupDigits = number.filter(Char::isDigit)
    return contact.phones.firstOrNull { phone ->
        val pDigits = phone.normalizedNumber.ifBlank { phone.number }.filter(Char::isDigit)
        phone.number == number || (groupDigits.isNotEmpty() && if (groupDigits.length >= 10 && pDigits.length >= 10) {
            pDigits.takeLast(10) == groupDigits.takeLast(10)
        } else {
            pDigits == groupDigits
        })
    }?.label
}

enum class RecentsCategoryFilter(val label: String) {
    CALLS("Calls"),
    UNKNOWN_CALLERS("Unknown Callers"),
    SPAM("Spam")
}

private var cachedRecentLocale: Locale? = null
private var cachedRecentTimeFormatter: SimpleDateFormat? = null
private var cachedRecentShortDateFormatter: SimpleDateFormat? = null

private fun rememberRecentTimeFormatter(): SimpleDateFormat {
    val locale = Locale.getDefault()
    val existing = cachedRecentTimeFormatter
    if (existing != null && cachedRecentLocale == locale) return existing
    return SimpleDateFormat("h:mm a", locale).also {
        cachedRecentLocale = locale
        cachedRecentTimeFormatter = it
    }
}

private fun rememberRecentShortDateFormatter(): SimpleDateFormat {
    val locale = Locale.getDefault()
    val existing = cachedRecentShortDateFormatter
    if (existing != null && cachedRecentLocale == locale) return existing
    return SimpleDateFormat("d MMM", locale).also {
        cachedRecentLocale = locale
        cachedRecentShortDateFormatter = it
    }
}

internal fun formatReferenceRecentTime(
    timestampMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    if (timestampMillis <= 0L) return ""
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    if (nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    ) {
        return rememberRecentTimeFormatter().format(Date(timestampMillis))
    }
    val yest = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (yest.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        yest.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Yesterday"
    }
    return rememberRecentShortDateFormatter().format(Date(timestampMillis))
}

private fun rememberRecentDateFormatter(): SimpleDateFormat = rememberRecentTimeFormatter()

private fun groupCallLogsByDate(callLogs: List<CallGroup>): List<Map.Entry<String, List<CallGroup>>> {
    if (callLogs.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<CallGroup>>()
    for (group in callLogs) {
        val section = group.dateGroup.ifBlank { "Recent" }
        grouped.getOrPut(section) { mutableListOf() }.add(group)
    }
    return grouped.entries.toList()
}

@Composable
internal fun rememberRecentData(
    allLogsForSuggestions: List<CallGroup>,
    contactsByKey: Map<String, ContactItem>,
    resolvedSpamRepo: SpamShieldRepository?,
    callExtrasRepository: CallExtrasRepository?,
    showSuggestedContacts: Boolean,
    refreshKey: Int = 0
): RecentTabData {
    val blockedNumbers by (remember(resolvedSpamRepo) { resolvedSpamRepo?.getBlockedNumbers() }?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val trustedNumbers by (remember(resolvedSpamRepo) { resolvedSpamRepo?.getTrustedNumbers() }?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val screeningLogs by (remember(resolvedSpamRepo) { resolvedSpamRepo?.getScreeningLogs() }?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val blockedCanonicalSet = remember(blockedNumbers) {
        blockedNumbers.mapNotNull { item ->
            item.canonicalKey.ifBlank {
                PhoneNumberNormalizer.normalize(item.number).canonicalKey
            }.takeIf { it.isNotBlank() }
        }.toSet()
    }
    val trustedCanonicalSet = remember(trustedNumbers) {
        trustedNumbers.mapNotNull { item ->
            item.canonicalKey.ifBlank {
                PhoneNumberNormalizer.normalize(item.number).canonicalKey
            }.takeIf { it.isNotBlank() }
        }.toSet()
    }
    val latestLogByCanonical = remember(screeningLogs) {
        val map = LinkedHashMap<String, ScreeningLogEntry>(screeningLogs.size)
        for (entry in screeningLogs) {
            val canonical = entry.canonicalKey.ifBlank {
                PhoneNumberNormalizer.normalize(entry.number).canonicalKey
            }
            if (canonical.isNotBlank() && !map.containsKey(canonical)) {
                map[canonical] = entry
            }
        }
        map
    }
    val needsScreeningLookup = blockedCanonicalSet.isNotEmpty() ||
        trustedCanonicalSet.isNotEmpty() ||
        latestLogByCanonical.isNotEmpty()
    var allSections by remember { mutableStateOf<List<Map.Entry<String, List<CallGroup>>>>(emptyList()) }
    var canonicalByNumber by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var rowMetaById by remember { mutableStateOf<Map<Long, RecentRowMeta>>(emptyMap()) }
    LaunchedEffect(allLogsForSuggestions, contactsByKey, needsScreeningLookup) {
        if (allLogsForSuggestions.isEmpty()) {
            allSections = emptyList()
            canonicalByNumber = emptyMap()
            rowMetaById = emptyMap()
        } else {
            val (grouped, canonicalMap, metaMap) = withContext(Dispatchers.Default) {
                val sections = groupCallLogsByDate(allLogsForSuggestions)
                val resolved = if (!needsScreeningLookup) {
                    emptyMap()
                } else {
                    val map = HashMap<String, String>()
                    for (group in allLogsForSuggestions) {
                        val number = group.number
                        if (number.isNotBlank() && !map.containsKey(number)) {
                            map[number] = PhoneNumberNormalizer.normalize(number).canonicalKey
                        }
                    }
                    map
                }
                val nowMillis = System.currentTimeMillis()
                val precomputedLimit = minOf(allLogsForSuggestions.size, 60)
                val meta = HashMap<Long, RecentRowMeta>(precomputedLimit * 2)
                for (i in 0 until precomputedLimit) {
                    val group = allLogsForSuggestions[i]
                    val contact = resolveRecentContact(contactsByKey, group.number)
                    val phoneLabel = resolvePhoneLabelForNumber(contact, group.number)
                    val canonical = if (needsScreeningLookup && group.number.isNotBlank()) {
                        resolved[group.number].orEmpty()
                    } else ""
                    meta[group.primaryId] = RecentRowMeta(
                        contact = contact,
                        phoneLabel = phoneLabel,
                        formattedDate = formatReferenceRecentTime(group.latestTimestampMillis, nowMillis),
                        canonicalKey = canonical
                    )
                }
                Triple(sections, resolved, meta)
            }
            allSections = grouped
            canonicalByNumber = canonicalMap
            rowMetaById = metaMap
        }
    }

    val dismissedMap by (callExtrasRepository?.dismissedSuggestions?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) })
    val suggestions by produceState(emptyList<SuggestedCallItem>(), allLogsForSuggestions, contactsByKey, dismissedMap,
        blockedCanonicalSet, trustedCanonicalSet, latestLogByCanonical, showSuggestedContacts, refreshKey) {
        value = if (!showSuggestedContacts || allLogsForSuggestions.isEmpty()) {
            emptyList()
        } else withContext(Dispatchers.Default) {
            val blockedOrSpamKeys = buildSet {
                addAll(blockedCanonicalSet)
                latestLogByCanonical.forEach { (canonical, entry) ->
                    if (canonical !in trustedCanonicalSet &&
                        (entry.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
                            entry.classification == SpamClassification.MANUALLY_BLOCKED ||
                            entry.action == ScreeningAction.REJECT)
                    ) {
                        add(canonical)
                    }
                }
            }
            val nonBlockedLogs = allLogsForSuggestions.asSequence()
                .take(300)
                .filter { group ->
                    group.direction != CallDirection.BLOCKED && (blockedOrSpamKeys.isEmpty() ||
                        PhoneNumberNormalizer.normalize(group.number).canonicalKey !in blockedOrSpamKeys)
                }
                .toList()
            buildRealSuggestions(
                groups = nonBlockedLogs,
                resolveContact = { resolveRecentContact(contactsByKey, it) },
                isDismissed = { key, ts ->
                    callExtrasRepository?.isSuggestionDismissed(key, ts) == true
                }
            )
        }
    }

    return RecentTabData(
        blockedKeys = blockedCanonicalSet,
        trustedKeys = trustedCanonicalSet,
        screeningByNumber = latestLogByCanonical,
        suggestions = suggestions,
        canonicalByNumber = canonicalByNumber,
        allSections = allSections,
        rowMetaById = rowMetaById
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun RecentsScreen(
    callLogRepository: CallLogRepository,
    onCallClick: (number: String) -> Unit,
    modifier: Modifier = Modifier,
    contacts: List<ContactItem> = emptyList(),
    preloadedAllLogs: List<CallGroup>? = null,
    simAccounts: List<SimAccount> = emptyList(),
    callExtrasRepository: CallExtrasRepository? = null,
    spamShieldRepository: SpamShieldRepository? = null,
    showSuggestedContacts: Boolean = true,
    groupSubsequentCalls: Boolean = true,
    useDotMatrixAvatars: Boolean = true,
    hasCallLogPermission: Boolean = true,
    isDefaultDialer: Boolean = true,
    applyStatusBarPadding: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    onRequestPermissions: () -> Unit = {},
    onRequestDefaultDialer: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenHelpFeedback: () -> Unit = {},
    onEditBeforeCall: (String) -> Unit = {},
    onOpenContactByNumber: (String) -> Unit = {},
    onSaveUnsavedNumber: ((String) -> Unit)? = null,
    preloadedContactIndex: Map<String, ContactItem>? = null,
    preparedData: RecentTabData? = null,
    layoutMode: RecentsLayoutMode = RecentsLayoutMode.CLASSIC,
    onLayoutModeChange: (RecentsLayoutMode) -> Unit = {},
    showContactPhotos: Boolean = true,
    myProfile: MyProfileCard? = null,
    onOpenMyCard: () -> Unit = {},
    onOpenSpamShield: () -> Unit = {},
    onVoiceSearch: (() -> Unit)? = null,
    favoriteContacts: List<ContactItem> = emptyList(),
    postersByLookupKey: Map<String, ContactPoster> = emptyMap(),
    onOpenContact: (ContactItem) -> Unit = {}
) {
    val palette = LocalAuraPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    var selectedFilter by remember { mutableStateOf(CallLogFilter.ALL) }
    var categoryFilter by remember { mutableStateOf(RecentsCategoryFilter.CALLS) }
    var inlineSearchQuery by remember { mutableStateOf("") }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedCallIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var selectedGroupForDetail by remember { mutableStateOf<CallGroup?>(null) }
    var longPressGroupTarget by remember { mutableStateOf<CallGroup?>(null) }
    var recordToDelete by remember { mutableStateOf<CallGroup?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var numberToBlock by remember { mutableStateOf<String?>(null) }
    var blockReportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var noteEditorTarget by remember { mutableStateOf<CallGroup?>(null) }
    var editMenuExpanded by remember { mutableStateOf(false) }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resolvedSpamRepo = remember(spamShieldRepository, context) {
        spamShieldRepository ?: (context.applicationContext as? AuraApplication)?.spamShieldRepository
    }
    BackHandler(
        enabled = editMenuExpanded || filterMenuExpanded || isSelectionMode ||
            selectedGroupForDetail != null || longPressGroupTarget != null ||
            recordToDelete != null || numberToBlock != null || blockReportTarget != null ||
            noteEditorTarget != null || showClearAllDialog || showBatchDeleteConfirm ||
            inlineSearchQuery.isNotBlank()
    ) {
        when {
            editMenuExpanded -> editMenuExpanded = false
            filterMenuExpanded -> filterMenuExpanded = false
            showBatchDeleteConfirm -> showBatchDeleteConfirm = false
            isSelectionMode -> {
                isSelectionMode = false
                selectedCallIds = emptySet()
            }
            inlineSearchQuery.isNotBlank() -> inlineSearchQuery = ""
            noteEditorTarget != null -> noteEditorTarget = null
            recordToDelete != null -> recordToDelete = null
            numberToBlock != null -> numberToBlock = null
            blockReportTarget != null -> blockReportTarget = null
            longPressGroupTarget != null -> longPressGroupTarget = null
            showClearAllDialog -> showClearAllDialog = false
            selectedGroupForDetail != null -> selectedGroupForDetail = null
        }
    }

    val allLogsForSuggestions by if (preloadedAllLogs != null) {
        remember(preloadedAllLogs) { mutableStateOf(preloadedAllLogs) }
    } else {
        val initialLogs = remember(callLogRepository, groupSubsequentCalls) {
            (callLogRepository as? CallLogFastCache)?.peekCallLogs(CallLogFilter.ALL, groupSubsequentCalls) ?: emptyList()
        }
        remember(callLogRepository, groupSubsequentCalls) {
            callLogRepository.getCallLogs(CallLogFilter.ALL, groupSubsequentCalls)
        }.collectAsState(initial = initialLogs)
    }

    val queriedFilteredLogs by if (preloadedAllLogs != null) {
        remember(preloadedAllLogs, selectedFilter) {
            mutableStateOf(filterPreloadedCallGroups(preloadedAllLogs, selectedFilter))
        }
    } else {
        val initialFiltered = remember(callLogRepository, selectedFilter, groupSubsequentCalls) {
            (callLogRepository as? CallLogFastCache)?.peekCallLogs(selectedFilter, groupSubsequentCalls) ?: emptyList()
        }
        remember(callLogRepository, selectedFilter, groupSubsequentCalls) {
            callLogRepository.getCallLogs(selectedFilter, groupSubsequentCalls)
        }.collectAsState(initial = initialFiltered)
    }
    var lastLoadedByFilter by remember { mutableStateOf<Map<CallLogFilter, List<CallGroup>>>(emptyMap()) }
    LaunchedEffect(queriedFilteredLogs, selectedFilter) {
        lastLoadedByFilter = lastLoadedByFilter + (selectedFilter to queriedFilteredLogs)
    }
    val callLogs = if (preloadedAllLogs != null) {
        queriedFilteredLogs
    } else if (queriedFilteredLogs.isEmpty() && lastLoadedByFilter[selectedFilter]?.isNotEmpty() == true) {
        lastLoadedByFilter[selectedFilter].orEmpty()
    } else {
        queriedFilteredLogs
    }

    val notesMap by (callExtrasRepository?.notes?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) })

    val contactsByKey = preloadedContactIndex ?: remember(contacts) { indexContactPhones(contacts) }

    fun resolveContact(number: String) = resolveRecentContact(contactsByKey, number)

    val simSlotByAccountId = remember(simAccounts) {
        simAccounts.mapIndexed { idx, sim ->
            val slotNumber = if (sim.slotIndex >= 0) sim.slotIndex + 1 else idx + 1
            sim.id to slotNumber
        }.toMap()
    }

    val recentData = preparedData ?: rememberRecentData(
        allLogsForSuggestions, contactsByKey, resolvedSpamRepo, callExtrasRepository, showSuggestedContacts
    )
    val (blockedCanonicalSet, trustedCanonicalSet, latestLogByCanonical, suggestions, canonicalByNumber, precomputedAllSections, rowMetaById) = recentData
    val needsScreeningLookup = blockedCanonicalSet.isNotEmpty() ||
        trustedCanonicalSet.isNotEmpty() ||
        latestLogByCanonical.isNotEmpty()

    val displayedCallLogs = remember(
        callLogs,
        categoryFilter,
        inlineSearchQuery,
        contactsByKey,
        blockedCanonicalSet,
        latestLogByCanonical,
        canonicalByNumber
    ) {
        val q = inlineSearchQuery.trim()
        callLogs.filter { group ->
            val matchedContact = resolveRecentContact(contactsByKey, group.number)
            val canonical = if (group.number.isBlank()) "" else {
                canonicalByNumber[group.number] ?: PhoneNumberNormalizer.normalize(group.number).canonicalKey
            }
            val screening = canonical.takeIf { it.isNotBlank() }?.let { latestLogByCanonical[it] }
            val isSpamOrBlocked = group.direction == CallDirection.BLOCKED ||
                (canonical.isNotBlank() && canonical in blockedCanonicalSet) ||
                screening?.classification == SpamClassification.SUSPECTED_SPAM ||
                screening?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
                screening?.classification == SpamClassification.SUSPECTED_SCAM
            val catMatch = when (categoryFilter) {
                RecentsCategoryFilter.CALLS -> true
                RecentsCategoryFilter.UNKNOWN_CALLERS -> matchedContact == null
                RecentsCategoryFilter.SPAM -> isSpamOrBlocked
            }
            if (!catMatch) return@filter false
            if (q.isEmpty()) return@filter true
            val name = matchedContact?.displayName ?: group.displayName
            name.contains(q, ignoreCase = true) || group.number.contains(q, ignoreCase = true)
        }
    }

    val sections = if (preloadedAllLogs != null &&
        selectedFilter == CallLogFilter.ALL &&
        categoryFilter == RecentsCategoryFilter.CALLS &&
        inlineSearchQuery.isBlank() &&
        precomputedAllSections.isNotEmpty()
    ) {
        precomputedAllSections
    } else {
        remember(displayedCallLogs) { groupCallLogsByDate(displayedCallLogs) }
    }

    val topLevelFavorites = remember(contacts, favoriteContacts) {
        if (favoriteContacts.isNotEmpty()) favoriteContacts
        else contacts.filter { it.isStarred }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .vicePageBackground()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Reference-matched Top Bar (R01 / R19 / R20 / R21 / R22)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                if (isSelectionMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = displayedCallLogs.isNotEmpty() &&
                            displayedCallLogs.all { it.primaryId in selectedCallIds }
                        VicePillButton(
                            label = if (allSelected) "Deselect All" else "Select All",
                            onClick = {
                                selectedCallIds = if (allSelected) emptySet()
                                else displayedCallLogs.map { it.primaryId }.toSet()
                            }
                        )
                        Text(
                            text = if (selectedCallIds.isEmpty()) "Select Calls" else "${selectedCallIds.size} Selected",
                            fontFamily = NeutralSansFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = accentStyle(palette.primaryText)
                        )
                        VicePillButton(
                            label = "Done",
                            emphasized = true,
                            onClick = {
                                isSelectionMode = false
                                selectedCallIds = emptySet()
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            VicePillButton(
                                label = "Edit",
                                onClick = { editMenuExpanded = true },
                                modifier = Modifier.testTag("recents_edit_button")
                            )
                            RecentsEditPopover(
                                expanded = editMenuExpanded,
                                myProfile = myProfile,
                                hasCallLogs = callLogs.isNotEmpty(),
                                onDismiss = { editMenuExpanded = false },
                                onOpenMyCard = {
                                    editMenuExpanded = false
                                    onOpenMyCard()
                                },
                                onEnterSelect = {
                                    editMenuExpanded = false
                                    isSelectionMode = true
                                    selectedCallIds = emptySet()
                                },
                                onOpenSettings = {
                                    editMenuExpanded = false
                                    onOpenSettings()
                                },
                                onOpenReminders = {
                                    editMenuExpanded = false
                                    onOpenReminders()
                                },
                                onClearHistory = {
                                    editMenuExpanded = false
                                    showClearAllDialog = true
                                },
                                onOpenHelpFeedback = {
                                    editMenuExpanded = false
                                    onOpenHelpFeedback()
                                }
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                !hasCallLogPermission -> MonochromeHeaderPill("Grant access", onClick = onRequestPermissions)
                                !isDefaultDialer -> MonochromeHeaderPill("Set default", onClick = onRequestDefaultDialer)
                                layoutMode == RecentsLayoutMode.UNIFIED -> Text(
                                    text = "Calls",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = accentStyle(palette.primaryText)
                                )
                                else -> ViceTopSegmentedPill(
                                    options = listOf("All", "Missed"),
                                    selectedIndex = if (selectedFilter == CallLogFilter.MISSED) 1 else 0,
                                    onSelect = { idx ->
                                        selectedFilter = if (idx == 1) CallLogFilter.MISSED else CallLogFilter.ALL
                                    },
                                    modifier = Modifier.testTag("recents_all_missed_pill"),
                                    insetIndicator = true
                                )
                            }
                        }

                        Box {
                            ViceCircleIconButton(
                                iconRes = R.drawable.ic_line_layout,
                                contentDescription = "Filter and layout",
                                iconTint = if (categoryFilter != RecentsCategoryFilter.CALLS) palette.characterPink else palette.primaryText,
                                onClick = { filterMenuExpanded = true },
                                modifier = Modifier.testTag("recents_filter_button")
                            )
                            RecentsFilterLayoutPopover(
                                expanded = filterMenuExpanded,
                                layoutMode = layoutMode,
                                categoryFilter = categoryFilter,
                                onDismiss = { filterMenuExpanded = false },
                                onSelectLayout = { mode ->
                                    filterMenuExpanded = false
                                    onLayoutModeChange(mode)
                                },
                                onSelectCategory = { cat ->
                                    filterMenuExpanded = false
                                    categoryFilter = cat
                                },
                                onManageFiltering = {
                                    filterMenuExpanded = false
                                    onOpenSpamShield()
                                }
                            )
                        }
                    }
                }
            }

            val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = navBottomPad + 96.dp)
            ) {
                if (layoutMode == RecentsLayoutMode.CLASSIC) {
                    item(key = "recents_large_title") {
                        Text(
                            text = if (categoryFilter == RecentsCategoryFilter.CALLS) "Recents" else categoryFilter.label,
                            fontFamily = ManropeDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            lineHeight = 36.sp,
                            letterSpacing = (-0.6).sp,
                            style = accentStyle(palette.primaryText),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    item(key = "recents_inline_search") {
                        ViceInlineSearchBar(
                            query = inlineSearchQuery,
                            onQueryChange = { inlineSearchQuery = it },
                            placeholder = "Search",
                            onVoiceClick = onVoiceSearch,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 4.dp, bottom = 10.dp)
                        )
                    }
                } else {
                    // Unified Layout (R19): Horizontal Favourite Poster Cards + "Recents" heading
                    if (topLevelFavorites.isNotEmpty() && inlineSearchQuery.isBlank()) {
                        item(key = "unified_favorites_carousel") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = topLevelFavorites.take(12),
                                    key = { "uni_fav_${it.id}_${it.lookupKey}" }
                                ) { fav ->
                                    UnifiedFavoritePosterCard(
                                        contact = fav,
                                        poster = postersByLookupKey[fav.lookupKey],
                                        showContactPhotos = showContactPhotos,
                                        useDotMatrixAvatars = useDotMatrixAvatars,
                                        onClick = {
                                            val num = fav.primaryPhone?.number.orEmpty()
                                            if (num.isNotBlank()) onCallClick(num) else onOpenContact(fav)
                                        },
                                        onLongClick = { onOpenContact(fav) }
                                    )
                                }
                            }
                        }
                    }
                    item(key = "unified_recents_heading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (categoryFilter == RecentsCategoryFilter.CALLS) "Recents" else categoryFilter.label,
                                fontFamily = ManropeDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                style = accentStyle(palette.primaryText)
                            )
                            if (selectedFilter == CallLogFilter.MISSED || categoryFilter != RecentsCategoryFilter.CALLS) {
                                VicePillButton(
                                    label = "Show All",
                                    onClick = {
                                        selectedFilter = CallLogFilter.ALL
                                        categoryFilter = RecentsCategoryFilter.CALLS
                                    }
                                )
                            }
                        }
                    }
                }

                // Suggested Contacts Horizontal Carousel (preserved cleanly when enabled)
                if (suggestions.isNotEmpty() &&
                    selectedFilter == CallLogFilter.ALL &&
                    categoryFilter == RecentsCategoryFilter.CALLS &&
                    inlineSearchQuery.isBlank()
                ) {
                    item(key = "suggested_header") {
                        SegmentedSectionLabel(
                            title = "Suggested",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    item(key = "suggested_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(
                                items = suggestions,
                                key = { it.key },
                                contentType = { "suggested_card" }
                            ) { item ->
                                SuggestedContactCard(
                                    item = item,
                                    useDotMatrixAvatars = useDotMatrixAvatars,
                                    onCall = { onCallClick(item.number) },
                                    onDismiss = { callExtrasRepository?.dismissSuggestion(item.key) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (!hasCallLogPermission) {
                    item(key = "permission_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                                .clip(SuggestedCardShape)
                                .background(palette.primarySurface)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Call log access required",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = accentStyle(palette.primaryText)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Grant Phone & Call Log permissions to view recent calls.",
                                    fontFamily = NeutralSansFamily,
                                    fontSize = 13.sp,
                                    color = palette.secondaryText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(palette.secondarySurface)
                                        .clickable { onRequestPermissions() }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Grant Access",
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        style = accentStyle(palette.primaryText)
                                    )
                                }
                            }
                        }
                    }
                } else if (displayedCallLogs.isEmpty()) {
                    item(key = "empty_recents") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 32.dp)
                                .clip(SuggestedCardShape)
                                .background(palette.primarySurface)
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    inlineSearchQuery.isNotBlank() -> "No matching calls"
                                    categoryFilter == RecentsCategoryFilter.UNKNOWN_CALLERS -> "No unknown callers"
                                    categoryFilter == RecentsCategoryFilter.SPAM -> "No spam or blocked calls"
                                    selectedFilter == CallLogFilter.MISSED -> "No missed calls"
                                    selectedFilter == CallLogFilter.INCOMING -> "No incoming calls"
                                    selectedFilter == CallLogFilter.OUTGOING -> "No outgoing calls"
                                    else -> "No recent calls yet"
                                },
                                fontFamily = NeutralSansFamily,
                                fontSize = 15.sp,
                                color = palette.secondaryText
                            )
                        }
                    }
                } else {
                    sections.forEachIndexed { sectionIndex, (sectionTitle, groups) ->
                        if (sectionIndex > 0 && layoutMode == RecentsLayoutMode.CLASSIC) {
                            item(key = "sec_${sectionIndex}_$sectionTitle") {
                                SegmentedSectionLabel(
                                    title = sectionTitle,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }
                        }

                        itemsIndexed(
                            items = groups,
                            key = { _, g -> "rec_${g.primaryId}" },
                            contentType = { _, _ -> "recent_call_row" }
                        ) { index, group ->
                            val precomputed = rowMetaById[group.primaryId]
                            val matchedContact = precomputed?.contact ?: resolveContact(group.number)
                            val simSlot = group.simAccountId?.let { simSlotByAccountId[it] }
                            val phoneLabel = if (precomputed != null) {
                                precomputed.phoneLabel
                            } else {
                                resolvePhoneLabelForNumber(matchedContact, group.number)
                            }
                            val groupCanonical = if (!needsScreeningLookup || group.number.isBlank()) {
                                ""
                            } else {
                                precomputed?.canonicalKey?.takeIf { it.isNotEmpty() }
                                    ?: canonicalByNumber[group.number]
                                    ?: PhoneNumberNormalizer.normalize(group.number).canonicalKey
                            }
                            val formattedRowDate = precomputed?.formattedDate
                                ?: formatReferenceRecentTime(group.latestTimestampMillis)
                            val isNumberBlocked = groupCanonical.isNotBlank() && groupCanonical in blockedCanonicalSet
                            val isNumberTrusted = groupCanonical.isNotBlank() && groupCanonical in trustedCanonicalSet
                            val screeningLog = groupCanonical.takeIf { it.isNotBlank() }?.let { latestLogByCanonical[it] }
                            val spamBadgeText = when {
                                group.direction == CallDirection.BLOCKED &&
                                    (screeningLog?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
                                        screeningLog?.classification == SpamClassification.SUSPECTED_SCAM) -> "Blocked · Spam"
                                group.direction == CallDirection.BLOCKED -> "Blocked"
                                isNumberBlocked -> "Blocked"
                                screeningLog?.classification == SpamClassification.SUSPECTED_SCAM -> "Suspected scam"
                                screeningLog?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM -> "Spam"
                                screeningLog?.classification == SpamClassification.SUSPECTED_SPAM -> "Suspected spam"
                                isNumberTrusted -> "Trusted"
                                else -> null
                            }
                            val isSpamWarning = group.direction == CallDirection.BLOCKED ||
                                isNumberBlocked ||
                                screeningLog?.classification == SpamClassification.SUSPECTED_SPAM ||
                                screeningLog?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
                                screeningLog?.classification == SpamClassification.SUSPECTED_SCAM
                            val isSelectedRow = group.primaryId in selectedCallIds

                            val rowMotion = if (reducedMotion) Modifier else Modifier.animateItem(
                                fadeInSpec = tween(160),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(120)
                            )
                            Column(modifier = Modifier.fillMaxWidth().then(rowMotion)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onLongClickLabel = "Number options",
                                            onLongClick = {
                                                if (!isSelectionMode) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    longPressGroupTarget = group
                                                }
                                            },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedCallIds = if (isSelectedRow) {
                                                        selectedCallIds - group.primaryId
                                                    } else {
                                                        selectedCallIds + group.primaryId
                                                    }
                                                } else if (layoutMode == RecentsLayoutMode.CLASSIC) {
                                                    if (group.number.isBlank()) selectedGroupForDetail = group
                                                    else onCallClick(group.number)
                                                } else {
                                                    selectedGroupForDetail = group
                                                }
                                            }
                                        )
                                ) {
                                    RecentCallItem(
                                        group = group,
                                        resolvedDisplayName = matchedContact?.displayName ?: group.displayName,
                                        isSavedContact = matchedContact != null,
                                        photoUri = if (showContactPhotos) matchedContact?.photoUri else null,
                                        isStarred = matchedContact?.isStarred == true,
                                        phoneLabel = phoneLabel,
                                        simSlotNumber = simSlot,
                                        formattedDate = formattedRowDate,
                                        useDotMatrixAvatars = useDotMatrixAvatars,
                                        spamBadgeText = spamBadgeText,
                                        isSpamOrBlocked = isSpamWarning,
                                        isTrustedCaller = isNumberTrusted,
                                        useUnifiedCallButton = layoutMode == RecentsLayoutMode.UNIFIED,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelectedRow,
                                        onInfoClick = { selectedGroupForDetail = group },
                                        onCallClick = {
                                            if (group.number.isBlank()) selectedGroupForDetail = group
                                            else onCallClick(group.number)
                                        }
                                    )
                                }
                                if (index < groups.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 68.dp, end = 16.dp)
                                            .height(0.5.dp)
                                            .background(palette.subtleOutline)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Batch Delete Bar during R21 Select mode
        if (isSelectionMode && selectedCallIds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 82.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.endCallRed)
                        .clickable(role = Role.Button) { showBatchDeleteConfirm = true }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Delete Selected (${selectedCallIds.size})",
                        fontFamily = NeutralSansFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }
    }

    if (showBatchDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            containerColor = palette.bottomSheet,
            title = { Text("Delete selected calls?", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText)) },
            text = {
                Text(
                    "Remove ${selectedCallIds.size} selected call group(s) from your call log?",
                    fontFamily = NeutralSansFamily,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val toDelete = displayedCallLogs
                        .filter { it.primaryId in selectedCallIds }
                        .flatMap { it.records.map { rec -> rec.id } }
                    scope.launch { callLogRepository.deleteCalls(toDelete) }
                    showBatchDeleteConfirm = false
                    isSelectionMode = false
                    selectedCallIds = emptySet()
                }) {
                    Text("Delete", color = palette.missedCallRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Call Detail Bottom Sheet
    selectedGroupForDetail?.let { group ->
        val matchedContact = resolveContact(group.number)
        val existingNote = callExtrasRepository?.getNoteForNumber(group.number) ?: notesMap[callExtrasRepository?.normalizeKey(group.number)]
        val groupCanonical = PhoneNumberNormalizer.normalize(group.number).canonicalKey
        val isNumberBlocked = groupCanonical.isNotBlank() && groupCanonical in blockedCanonicalSet
        val isNumberTrusted = groupCanonical.isNotBlank() && groupCanonical in trustedCanonicalSet
        val screeningLog = groupCanonical.takeIf { it.isNotBlank() }?.let { latestLogByCanonical[it] }
        ModalBottomSheet(
            onDismissRequest = { selectedGroupForDetail = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bottomSheet,
            shape = BottomSheetTopShape
        ) {
            Box(modifier = Modifier.modalTouchBoundary()) {
                CallDetailBottomSheetContent(
                    group = group,
                    contact = matchedContact,
                    existingNote = existingNote?.text,
                    useDotMatrixAvatars = useDotMatrixAvatars,
                    screeningLog = screeningLog,
                    simSlotByAccountId = simSlotByAccountId,
                    isBlocked = isNumberBlocked,
                    isTrusted = isNumberTrusted,
                    onCall = {
                        selectedGroupForDetail = null
                        onCallClick(group.number)
                    },
                    onMessage = {
                        selectedGroupForDetail = null
                        val smsIntent = Intent(
                            Intent.ACTION_VIEW,
                            com.aura.phone.core.telecom.PhoneNumberSanitizer.buildSmsUri(group.number)
                        )
                        runCatching { context.startActivity(smsIntent) }
                    },
                    onAddOrOpenContact = {
                        selectedGroupForDetail = null
                        if (matchedContact != null) {
                            onOpenContactByNumber(group.number)
                        } else if (onSaveUnsavedNumber != null) {
                            onSaveUnsavedNumber(group.number)
                        } else {
                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                type = ContactsContract.Contacts.CONTENT_TYPE
                                putExtra(ContactsContract.Intents.Insert.PHONE, group.number)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    },
                    onEditNote = {
                        selectedGroupForDetail = null
                        noteEditorTarget = group
                    },
                    onCopyNumber = {
                        copyPhoneNumberToClipboard(context, group.number)
                    },
                    onEditBeforeCall = {
                        selectedGroupForDetail = null
                        onEditBeforeCall(group.number)
                    },
                    onDelete = {
                        selectedGroupForDetail = null
                        recordToDelete = group
                    },
                    onBlock = {
                        selectedGroupForDetail = null
                        if (isNumberBlocked && resolvedSpamRepo != null) {
                            scope.launch { resolvedSpamRepo.unblockNumber(group.number) }
                        } else {
                            val resolvedName = matchedContact?.displayName ?: group.displayName
                            blockReportTarget = group.number to resolvedName
                        }
                    },
                    onMarkNotSpam = {
                        selectedGroupForDetail = null
                        resolvedSpamRepo?.let { repo ->
                            scope.launch { repo.markNotSpam(group.number, addToAllowlist = false) }
                        }
                    },
                    onToggleTrust = {
                        selectedGroupForDetail = null
                        resolvedSpamRepo?.let { repo ->
                            scope.launch {
                                if (isNumberTrusted) {
                                    repo.untrustNumber(group.number)
                                } else {
                                    repo.markNotSpam(group.number, addToAllowlist = true)
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    longPressGroupTarget?.let { group ->
        val matchedContact = resolveContact(group.number)
        val resolvedName = matchedContact?.displayName ?: group.displayName
        NumberActionSheet(
            title = resolvedName,
            number = group.number,
            onDismiss = { longPressGroupTarget = null },
            onAddToContact = if (matchedContact == null && group.number.isNotBlank() && onSaveUnsavedNumber != null) {
                { onSaveUnsavedNumber(group.number) }
            } else null,
            onEditBeforeCall = if (group.number.isNotBlank()) {
                { onEditBeforeCall(group.number) }
            } else null,
            onBlockOrReport = if (group.number.isNotBlank()) {
                { blockReportTarget = group.number to resolvedName }
            } else null,
            onDelete = { recordToDelete = group }
        )
    }

    blockReportTarget?.let { (number, displayName) ->
        BlockOrReportDialog(
            displayName = displayName,
            number = number,
            onDismiss = { blockReportTarget = null },
            onConfirm = { reason, reportAsSpam ->
                resolvedSpamRepo?.let { repo ->
                    scope.launch {
                        blockOrReportNumber(repo, number, reason, reportAsSpam)
                    }
                }
                blockReportTarget = null
            }
        )
    }

    // Note Editor Dialog
    noteEditorTarget?.let { group ->
        val matchedContact = resolveContact(group.number)
        val resolvedTitleName = matchedContact?.displayName ?: group.displayName
        val existing = callExtrasRepository?.getNoteForNumber(group.number)?.text.orEmpty()
        var draftNote by remember(group.primaryId) { mutableStateOf(existing) }
        AlertDialog(
            onDismissRequest = { noteEditorTarget = null },
            containerColor = palette.bottomSheet,
            title = {
                Text(
                    text = "Call note",
                    fontFamily = EditorialSerifFamily,
                    style = accentStyle(palette.primaryText)
                )
            },
            text = {
                Column(modifier = Modifier.imePadding()) {
                    Text(
                        text = resolvedTitleName,
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.sp,
                        color = palette.secondaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = { draftNote = it },
                        placeholder = { Text("Add a note for this caller", color = palette.tertiaryText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText,
                            focusedBorderColor = palette.primaryText,
                            unfocusedBorderColor = palette.subtleOutline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    callExtrasRepository?.saveNote(group.number, resolvedTitleName, draftNote.trim())
                    noteEditorTarget = null
                }) {
                    Text("Save", style = accentStyle(palette.primaryText), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteEditorTarget = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    recordToDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            containerColor = palette.bottomSheet,
            title = { Text("Delete call record", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText)) },
            text = {
                Text(
                    "Remove call history with ${group.displayName}?",
                    fontFamily = NeutralSansFamily,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = group.records.map { it.id }
                    scope.launch { callLogRepository.deleteCalls(ids) }
                    recordToDelete = null
                }) {
                    Text("Delete", color = palette.missedCallRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Clear All Dialog
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            containerColor = palette.bottomSheet,
            title = { Text("Clear call history", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText)) },
            text = {
                Text(
                    "Delete all visible call records from your device call log?",
                    fontFamily = NeutralSansFamily,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = callLogs.flatMap { g -> g.records.map { it.id } }
                    scope.launch { callLogRepository.deleteCalls(ids) }
                    showClearAllDialog = false
                }) {
                    Text("Clear", color = palette.missedCallRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Block Number Confirmation Dialog
    numberToBlock?.let { number ->
        AlertDialog(
            onDismissRequest = { numberToBlock = null },
            containerColor = palette.bottomSheet,
            title = { Text("Block $number?", fontFamily = EditorialSerifFamily, style = accentStyle(palette.primaryText)) },
            text = {
                Text(
                    "Future calls from this number will be filtered by Spam Shield.",
                    fontFamily = NeutralSansFamily,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val auraApp = context.applicationContext as AuraApplication
                        auraApp.spamShieldRepository.blockNumber(number, "Blocked from Recents")
                    }
                    numberToBlock = null
                }) {
                    Text("Block", color = palette.missedCallRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { numberToBlock = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun MonochromeHeaderPill(
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalAuraPalette.current
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(palette.secondarySurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.primaryText,
            maxLines = 1
        )
    }
}

@Composable
private fun SuggestedContactCard(
    item: SuggestedCallItem,
    useDotMatrixAvatars: Boolean,
    onCall: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val density = LocalDensity.current
    val widthDp = with(density) { kotlin.math.round(LocalWindowInfo.current.containerSize.width / this.density).toInt() }
    val fontScale = density.fontScale
    // Show ~2 complete compact cards at standard phone width, expanding smoothly for large fonts
    val cardWidth = remember(widthDp, fontScale) {
        val twoColTarget = ((widthDp - 32) / 2f).coerceIn(178f, 220f)
        if (fontScale >= 1.3f) twoColTarget.coerceAtLeast(204f).dp else twoColTarget.dp
    }

    Row(
        modifier = Modifier
            .width(cardWidth)
            .heightIn(min = 96.dp)
            .clip(SuggestedCardShape)
            .background(palette.primarySurface)
            .clickable(
                role = Role.Button,
                onClickLabel = "Call ${item.displayName}",
                onClick = onCall
            )
            .semantics { contentDescription = "${item.displayName}, ${item.reason}" }
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(
            displayName = item.displayName,
            photoUri = item.photoUri,
            size = 34.dp,
            useDotMatrix = useDotMatrixAvatars,
            isMissed = item.isMissed
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.displayName,
                fontFamily = NeutralSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                style = accentStyle(palette.primaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.reason,
                fontFamily = NeutralSansFamily,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                color = if (item.isMissed) palette.missedCallRed else palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Dismiss ${item.displayName}",
                        onClick = onDismiss
                    )
                    .semantics { contentDescription = "Dismiss ${item.displayName}" },
                contentAlignment = Alignment.Center
            ) {
                LineIcon(
                    iconRes = R.drawable.ic_line_close,
                    contentDescription = null,
                    tint = palette.tertiaryText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Call ${item.displayName}",
                        onClick = onCall
                    )
                    .semantics { contentDescription = "Call ${item.displayName}" },
                contentAlignment = Alignment.Center
            ) {
                LineIcon(
                    iconRes = R.drawable.ic_line_call,
                    contentDescription = null,
                    tint = if (item.isMissed) palette.missedCallRed else palette.characterPink,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

private fun semanticCallDirectionVisuals(
    direction: CallDirection,
    isSpamOrBlocked: Boolean,
    spamBadgeText: String?,
    palette: com.aura.phone.core.designsystem.theme.AuraPalette
): Pair<Int, Color> {
    val isConfirmedSpam = isSpamOrBlocked && spamBadgeText?.contains("Spam", ignoreCase = true) == true
    return when {
        isConfirmedSpam -> R.drawable.ic_line_block to palette.confirmedSpamRed
        direction == CallDirection.BLOCKED || isSpamOrBlocked -> R.drawable.ic_line_block to palette.blockedMauve
        direction == CallDirection.MISSED -> R.drawable.ic_line_call_missed to palette.missedCallRed
        direction == CallDirection.REJECTED -> R.drawable.ic_line_call_missed to palette.declinedAmber
        direction == CallDirection.OUTGOING -> R.drawable.ic_line_call_outgoing to palette.outgoingLavender
        direction == CallDirection.INCOMING -> R.drawable.ic_line_call_incoming to palette.incomingMint
        else -> R.drawable.ic_line_call to palette.failedCoral
    }
}

@Composable
fun RecentCallItem(
    group: CallGroup,
    modifier: Modifier = Modifier,
    resolvedDisplayName: String = group.displayName,
    isSavedContact: Boolean = false,
    photoUri: String? = null,
    isStarred: Boolean = false,
    phoneLabel: String? = null,
    simSlotNumber: Int? = null,
    formattedDate: String? = null,
    useDotMatrixAvatars: Boolean = true,
    spamBadgeText: String? = null,
    isSpamOrBlocked: Boolean = false,
    isTrustedCaller: Boolean = false,
    useUnifiedCallButton: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onInfoClick: (() -> Unit)? = null,
    onCallClick: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val isMissed = group.direction == CallDirection.MISSED || group.direction == CallDirection.REJECTED
    val latestRecord = group.records.firstOrNull()
    val dateStr = formattedDate ?: remember(group.latestTimestampMillis) {
        formatReferenceRecentTime(group.latestTimestampMillis)
    }

    val hasNonContactCallerId = !isSavedContact &&
        !latestRecord?.cachedName.isNullOrBlank() &&
        latestRecord?.cachedName != group.number &&
        !latestRecord?.cachedName.equals("Private number", ignoreCase = true) &&
        !latestRecord?.cachedName.equals("Unknown caller", ignoreCase = true)

    val missedRingPart = if (group.direction == CallDirection.MISSED) {
        formatMissedRingSubtitlePart(latestRecord, isGroupedMultiple = group.count > 1)
    } else {
        null
    }

    val subtitleLabel = remember(group, isSavedContact, hasNonContactCallerId, latestRecord, phoneLabel, spamBadgeText, missedRingPart) {
        buildList {
            if (!spamBadgeText.isNullOrBlank()) {
                add(spamBadgeText)
            }
            if (hasNonContactCallerId) {
                add(latestRecord?.cachedName.orEmpty())
            } else {
                val typeOrLocation = phoneLabel?.takeIf { it.isNotBlank() }
                    ?: latestRecord?.geocodedLocation?.takeIf { it.isNotBlank() }
                    ?: if (isSavedContact && group.number.isNotBlank()) "mobile" else null
                if (typeOrLocation != null) {
                    add(typeOrLocation)
                } else if (missedRingPart != null) {
                    add(if (group.number.isNotBlank()) "phone" else "Unknown")
                }
            }
            if (missedRingPart != null) {
                add(missedRingPart)
            }
        }.joinToString(" · ").ifBlank { if (group.number.isNotBlank()) "phone" else "Unknown" }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelectionMode) {
            LineIcon(
                iconRes = if (isSelected) R.drawable.ic_line_checkbox_checked else R.drawable.ic_line_checkbox_unchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) palette.characterPink else palette.tertiaryText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        ContactAvatar(
            displayName = resolvedDisplayName,
            photoUri = photoUri,
            size = 40.dp,
            useDotMatrix = useDotMatrixAvatars,
            isMissed = isMissed || (isSpamOrBlocked && spamBadgeText?.contains("Spam", ignoreCase = true) == true)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            val isConfirmedSpam = isSpamOrBlocked && spamBadgeText?.contains("Spam", ignoreCase = true) == true
            val nameColor = when {
                isConfirmedSpam -> palette.confirmedSpamRed
                group.direction == CallDirection.MISSED -> palette.missedCallRed
                group.direction == CallDirection.REJECTED -> palette.declinedAmber
                group.direction == CallDirection.BLOCKED -> palette.blockedMauve
                else -> palette.primaryText
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = resolvedDisplayName,
                    fontFamily = NeutralSansFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    style = accentStyle(nameColor, enabled = isMissed && !isConfirmedSpam),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (group.count > 1) {
                    Text(
                        text = "(${group.count})",
                        fontFamily = NeutralSansFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = if (isMissed) nameColor.copy(alpha = 0.85f) else palette.tertiaryText
                    )
                }
                if (isStarred) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_star_filled,
                        contentDescription = "Favorite",
                        tint = palette.accentPeach.copy(alpha = 0.85f),
                        modifier = Modifier.size(11.dp)
                    )
                }
                if (isTrustedCaller && !isStarred) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_shield_verified,
                        contentDescription = "Trusted caller",
                        tint = palette.incomingMint,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val (dirIconRes, dirTint) = semanticCallDirectionVisuals(
                    direction = group.direction,
                    isSpamOrBlocked = isSpamOrBlocked,
                    spamBadgeText = spamBadgeText,
                    palette = palette
                )
                LineIcon(
                    iconRes = dirIconRes,
                    contentDescription = null,
                    tint = dirTint,
                    modifier = Modifier.size(12.dp)
                )
                if (simSlotNumber != null) {
                    MinimalSimSlotBadge(slotNumber = simSlotNumber)
                }
                val metaColor = when {
                    isConfirmedSpam -> palette.confirmedSpamRed
                    isSpamOrBlocked -> palette.blockedMauve
                    else -> palette.tertiaryText
                }
                Text(
                    text = subtitleLabel,
                    fontFamily = NeutralSansFamily,
                    fontSize = 13.sp,
                    color = metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (dateStr.isNotBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = dateStr,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = NeutralSansFamily,
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.tertiaryText,
                maxLines = 1
            )
        }

        if (!isSelectionMode) {
            if (useUnifiedCallButton) {
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_call,
                    contentDescription = "Call ${group.displayName}",
                    visualSize = 34.dp,
                    iconSize = 16.dp,
                    containerColor = palette.secondarySurface,
                    iconTint = palette.characterPink,
                    showBorder = false,
                    onClick = onCallClick
                )
            } else {
                ViceCircleIconButton(
                    iconRes = R.drawable.ic_line_info,
                    contentDescription = "Info for ${group.displayName}",
                    visualSize = 30.dp,
                    iconSize = 16.dp,
                    containerColor = palette.secondarySurface,
                    iconTint = palette.characterPink,
                    showBorder = false,
                    onClick = onInfoClick ?: onCallClick
                )
            }
        }
    }
}

@Composable
private fun RecentsEditPopover(
    expanded: Boolean,
    myProfile: MyProfileCard?,
    hasCallLogs: Boolean,
    onDismiss: () -> Unit,
    onOpenMyCard: () -> Unit,
    onEnterSelect: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReminders: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenHelpFeedback: () -> Unit
) {
    if (!expanded) return
    val palette = LocalAuraPalette.current
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, 12),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 230.dp, max = 280.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.secondarySurface)
                .border(0.5.dp, palette.subtleOutline, RoundedCornerShape(20.dp))
                .modalTouchBoundary()
                .padding(vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenMyCard)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactAvatar(
                    displayName = myProfile?.displayName?.takeIf { it != "Me" } ?: "My Card",
                    photoUri = myProfile?.photoUri,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = myProfile?.displayName?.takeIf { it != "Me" } ?: "My Contact Card",
                        fontFamily = NeutralSansFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Name & Photo",
                        fontFamily = NeutralSansFamily,
                        fontSize = 12.5.sp,
                        color = palette.secondaryText
                    )
                }
            }
            SheetHairlineDivider(startIndent = 14.dp, endIndent = 14.dp)
            SheetActionRow(iconRes = R.drawable.ic_line_check, label = "Select", showDividerAfter = true, onClick = onEnterSelect)
            SheetActionRow(iconRes = R.drawable.ic_line_settings, label = "Settings", showDividerAfter = false, onClick = onOpenSettings)
            SheetActionRow(iconRes = R.drawable.ic_line_reminder, label = "Callback reminders", showDividerAfter = hasCallLogs, onClick = onOpenReminders)
            if (hasCallLogs) {
                SheetActionRow(
                    iconRes = R.drawable.ic_line_delete,
                    label = "Clear call history",
                    iconTint = palette.missedCallRed,
                    labelColor = palette.missedCallRed,
                    showDividerAfter = false,
                    onClick = onClearHistory
                )
            }
            SheetActionRow(iconRes = R.drawable.ic_line_feedback, label = "Help and feedback", showDividerAfter = false, onClick = onOpenHelpFeedback)
        }
    }
}

@Composable
private fun RecentsFilterLayoutPopover(
    expanded: Boolean,
    layoutMode: RecentsLayoutMode,
    categoryFilter: RecentsCategoryFilter,
    onDismiss: () -> Unit,
    onSelectLayout: (RecentsLayoutMode) -> Unit,
    onSelectCategory: (RecentsCategoryFilter) -> Unit,
    onManageFiltering: () -> Unit
) {
    if (!expanded) return
    val palette = LocalAuraPalette.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, 12),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 248.dp, max = 290.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.secondarySurface)
                .border(0.5.dp, palette.subtleOutline, RoundedCornerShape(22.dp))
                .modalTouchBoundary()
                .padding(vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RecentsLayoutOptionCard(
                    label = "Classic",
                    selected = layoutMode == RecentsLayoutMode.CLASSIC,
                    isUnifiedIcon = false,
                    onClick = { onSelectLayout(RecentsLayoutMode.CLASSIC) },
                    modifier = Modifier.weight(1f)
                )
                RecentsLayoutOptionCard(
                    label = "Unified",
                    selected = layoutMode == RecentsLayoutMode.UNIFIED,
                    isUnifiedIcon = true,
                    onClick = { onSelectLayout(RecentsLayoutMode.UNIFIED) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            SheetHairlineDivider(startIndent = 14.dp, endIndent = 14.dp)
            RecentsCategoryFilter.entries.forEach { cat ->
                val isSelected = categoryFilter == cat
                val iconRes = when (cat) {
                    RecentsCategoryFilter.CALLS -> R.drawable.ic_line_call
                    RecentsCategoryFilter.UNKNOWN_CALLERS -> R.drawable.ic_line_person
                    RecentsCategoryFilter.SPAM -> R.drawable.ic_line_shield
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clickable(role = Role.RadioButton) { onSelectCategory(cat) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(20.dp), contentAlignment = Alignment.Center) {
                        if (isSelected) {
                            LineIcon(
                                iconRes = R.drawable.ic_line_check,
                                contentDescription = "Selected",
                                tint = palette.characterPink,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LineIcon(
                        iconRes = iconRes,
                        contentDescription = null,
                        tint = palette.primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = cat.label,
                        fontFamily = NeutralSansFamily,
                        fontSize = 15.sp,
                        style = accentStyle(palette.primaryText, enabled = isSelected)
                    )
                }
            }
            SheetHairlineDivider(startIndent = 14.dp, endIndent = 14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clickable(role = Role.Button, onClick = onManageFiltering)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(28.dp))
                Text(
                    text = "Manage Filtering",
                    fontFamily = NeutralSansFamily,
                    fontSize = 15.sp,
                    color = palette.characterPink,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun RecentsLayoutOptionCard(
    label: String,
    selected: Boolean,
    isUnifiedIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val strokeColor = if (selected) palette.characterPink else palette.tertiaryText
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(70.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(1.5.dp, strokeColor, RoundedCornerShape(9.dp))
                .padding(5.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (isUnifiedIcon) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(strokeColor.copy(alpha = 0.25f))
                            )
                        }
                    }
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(strokeColor.copy(alpha = 0.22f))
                        )
                    }
                } else {
                    repeat(6) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(strokeColor.copy(alpha = 0.28f))
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontFamily = NeutralSansFamily,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (selected) palette.characterPink else Color.Transparent)
                .border(1.dp, if (selected) palette.characterPink else palette.tertiaryText, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                LineIcon(
                    iconRes = R.drawable.ic_line_check,
                    contentDescription = "Selected",
                    tint = palette.background,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnifiedFavoritePosterCard(
    contact: ContactItem,
    poster: ContactPoster?,
    showContactPhotos: Boolean,
    useDotMatrixAvatars: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalAuraPalette.current
    val cardShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(cardShape)
                .background(palette.primarySurface)
                .border(0.5.dp, palette.subtleOutline, cardShape)
                .combinedClickable(
                    onLongClick = onLongClick,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (poster != null) {
                PosterSurface(
                    poster = poster,
                    name = "",
                    applySystemBarsPadding = false,
                    status = {},
                    controls = {}
                )
            } else {
                ContactAvatar(
                    displayName = contact.displayName,
                    photoUri = if (showContactPhotos) contact.photoUri else null,
                    size = 56.dp,
                    useDotMatrix = useDotMatrixAvatars
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.65f)
                        )
                    )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            LineIcon(
                iconRes = R.drawable.ic_line_call,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = contact.displayName,
                fontFamily = NeutralSansFamily,
                fontSize = 12.sp,
                style = accentStyle(palette.primaryText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MinimalSimSlotBadge(
    slotNumber: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    Text(
        text = "SIM$slotNumber",
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = NeutralSansFamily,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum"
        ),
        color = palette.tertiaryText,
        maxLines = 1,
        modifier = modifier.semantics {
            contentDescription = "SIM $slotNumber"
        }
    )
}

@Composable
private fun CallDetailBottomSheetContent(
    group: CallGroup,
    contact: ContactItem?,
    existingNote: String?,
    useDotMatrixAvatars: Boolean,
    screeningLog: ScreeningLogEntry? = null,
    simSlotByAccountId: Map<String, Int> = emptyMap(),
    isBlocked: Boolean = false,
    isTrusted: Boolean = false,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onAddOrOpenContact: () -> Unit,
    onEditNote: () -> Unit,
    onCopyNumber: () -> Unit,
    onEditBeforeCall: () -> Unit,
    onDelete: () -> Unit,
    onBlock: () -> Unit,
    onMarkNotSpam: () -> Unit = {},
    onToggleTrust: () -> Unit = {}
) {
    val palette = LocalAuraPalette.current
    val resolvedName = contact?.displayName ?: group.displayName
    val hasNumber = group.number.isNotBlank()
    val subtitle = if (hasNumber && group.number != resolvedName) {
        if (contact == null) "Caller ID · ${group.number}" else group.number
    } else null
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val groupedHistory = remember(group.records) {
        group.records.take(15).groupBy { formatTimelineDayHeading(it.timestampMillis) }.entries.toList()
    }
    val showSpamRecovery = hasNumber && (
        isBlocked ||
            group.direction == CallDirection.BLOCKED ||
            isTrusted ||
            screeningLog?.classification == SpamClassification.SUSPECTED_SPAM ||
            screeningLog?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
            screeningLog?.classification == SpamClassification.SUSPECTED_SCAM
        )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Caller Identity Header
        SheetDetailHeader(
            displayName = resolvedName,
            photoUri = contact?.photoUri,
            useDotMatrixAvatars = useDotMatrixAvatars,
            subtitle = subtitle,
            isFavorite = contact?.isStarred == true
        )

        // 2. Compact Primary Actions
        if (hasNumber) {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetCircularAction(
                    iconRes = R.drawable.ic_line_call,
                    label = "Call back",
                    containerColor = palette.callGreen,
                    contentColor = Color.White,
                    labelColor = palette.primaryText,
                    onClick = onCall,
                    modifier = Modifier.weight(1f)
                )
                SheetCircularAction(
                    iconRes = R.drawable.ic_line_message,
                    label = "Message",
                    onClick = onMessage,
                    modifier = Modifier.weight(1f)
                )
                SheetCircularAction(
                    iconRes = if (contact != null) R.drawable.ic_line_person else R.drawable.ic_line_person_add,
                    label = if (contact != null) "Contact" else "Add contact",
                    onClick = onAddOrOpenContact,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Screening Context (only when relevant)
        if (screeningLog != null || group.direction == CallDirection.BLOCKED || isBlocked || isTrusted) {
            Spacer(modifier = Modifier.height(16.dp))
            SheetGroupedSurface {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LineIcon(
                        iconRes = R.drawable.ic_line_shield,
                        contentDescription = null,
                        tint = if (isBlocked || group.direction == CallDirection.BLOCKED) {
                            palette.missedCallRed
                        } else if (isTrusted) {
                            palette.incomingMint
                        } else {
                            palette.secondaryText
                        },
                        modifier = Modifier.padding(top = 2.dp).size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                isTrusted -> "Trusted caller"
                                screeningLog != null -> "${screeningLog.classification.label} · ${screeningLog.action.name.lowercase().replaceFirstChar { it.uppercase() }}"
                                isBlocked || group.direction == CallDirection.BLOCKED -> "Blocked by local screening"
                                else -> "Call screening details"
                            },
                            fontFamily = NeutralSansFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.primaryText
                        )
                        Text(
                            text = screeningLog?.details?.takeIf { it.isNotBlank() }
                                ?: if (isTrusted) "Allowed via Trusted numbers allowlist." else "Handled via local screening rules.",
                            fontFamily = NeutralSansFamily,
                            fontSize = 12.5.sp,
                            color = palette.secondaryText
                        )
                        if (screeningLog != null) {
                            Text(
                                text = "Reason: ${screeningLog.reason.title}",
                                fontFamily = NeutralSansFamily,
                                fontSize = 11.5.sp,
                                color = palette.tertiaryText
                            )
                        }
                    }
                }
            }
        }

        // 4. Date-Grouped Chronological Call Timeline
        if (groupedHistory.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            groupedHistory.forEachIndexed { dayIndex, (dayHeading, dayRecords) ->
                if (dayIndex > 0) Spacer(modifier = Modifier.height(10.dp))
                SegmentedSectionLabel(title = dayHeading)
                SheetGroupedSurface {
                    dayRecords.forEachIndexed { idx, record ->
                        val (dirIconRes, dirTint) = semanticCallDirectionVisuals(
                            direction = record.direction,
                            isSpamOrBlocked = record.direction == CallDirection.BLOCKED,
                            spamBadgeText = null,
                            palette = palette
                        )
                        val callLabel = when (record.direction) {
                            CallDirection.INCOMING -> "Incoming call"
                            CallDirection.OUTGOING -> "Outgoing call"
                            CallDirection.MISSED -> formatMissedCallDisplayLabel(record)
                            CallDirection.REJECTED -> "Declined call"
                            CallDirection.BLOCKED -> "Blocked call"
                        }
                        val slot = record.simAccountId?.let { simSlotByAccountId[it] }
                        val timeText = if (record.timestampMillis > 0L) timeFmt.format(Date(record.timestampMillis)) else ""
                        val metaParts = buildList {
                            if (timeText.isNotBlank()) add(timeText)
                            if (record.formattedDuration.isNotBlank()) add(record.formattedDuration)
                            if (record.direction == CallDirection.MISSED && record.missedRingCount != null && record.missedRingWasSilent) {
                                add("Silent")
                            }
                            if (slot != null) add("SIM$slot")
                        }.joinToString(" · ")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LineIcon(
                                iconRes = dirIconRes,
                                contentDescription = callLabel,
                                tint = dirTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = callLabel,
                                fontFamily = NeutralSansFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Normal,
                                style = accentStyle(
                                    if (record.direction == CallDirection.MISSED) palette.missedCallRed else palette.primaryText,
                                    enabled = record.direction != CallDirection.BLOCKED, accent = dirTint
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (metaParts.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = metaParts,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = NeutralSansFamily,
                                        fontSize = 12.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                        if (idx < dayRecords.lastIndex) {
                            SheetHairlineDivider(startIndent = 44.dp, endIndent = 14.dp)
                        }
                    }
                }
            }
        }

        // 5. Organized Secondary Actions
        if (hasNumber) {
            Spacer(modifier = Modifier.height(16.dp))
            SheetGroupedSurface {
                SheetActionRow(
                    iconRes = R.drawable.ic_line_copy,
                    label = "Copy number",
                    trailingText = group.number,
                    showDividerAfter = true,
                    onClick = onCopyNumber
                )
                SheetActionRow(
                    iconRes = R.drawable.ic_line_edit,
                    label = "Edit before call",
                    showDividerAfter = true,
                    onClick = onEditBeforeCall
                )
                SheetActionRow(
                    iconRes = R.drawable.ic_line_note,
                    label = "Note",
                    subtitle = existingNote?.takeIf { it.isNotBlank() } ?: "Add a note",
                    showDividerAfter = showSpamRecovery,
                    onClick = onEditNote
                )
                if (showSpamRecovery) {
                    val showNotSpam = isBlocked ||
                        group.direction == CallDirection.BLOCKED ||
                        screeningLog?.classification == SpamClassification.SUSPECTED_SPAM ||
                        screeningLog?.classification == SpamClassification.HIGH_CONFIDENCE_SPAM ||
                        screeningLog?.classification == SpamClassification.SUSPECTED_SCAM
                    if (showNotSpam) {
                        SheetActionRow(
                            iconRes = R.drawable.ic_line_success,
                            label = "Not spam",
                            iconTint = palette.callGreen,
                            labelColor = palette.callGreen,
                            showDividerAfter = true,
                            onClick = onMarkNotSpam
                        )
                    }
                    SheetActionRow(
                        iconRes = R.drawable.ic_line_shield_verified,
                        label = if (isTrusted) "Remove from trusted" else "Trust caller",
                        iconTint = if (isTrusted) palette.secondaryText else palette.callGreen,
                        onClick = onToggleTrust
                    )
                }
            }
        }

        // 6. Separated Destructive Actions
        Spacer(modifier = Modifier.height(16.dp))
        SheetGroupedSurface {
            if (hasNumber) {
                SheetActionRow(
                    iconRes = if (isBlocked) R.drawable.ic_line_success else R.drawable.ic_line_block,
                    label = if (isBlocked) "Unblock" else "Block",
                    iconTint = if (isBlocked) palette.callGreen else palette.missedCallRed,
                    labelColor = if (isBlocked) palette.callGreen else palette.missedCallRed,
                    showDividerAfter = true,
                    onClick = onBlock
                )
            }
            SheetActionRow(
                iconRes = R.drawable.ic_line_delete,
                label = "Delete call history",
                iconTint = palette.missedCallRed,
                labelColor = palette.missedCallRed,
                onClick = onDelete
            )
        }
    }
}

private const val SUGGESTION_MISSED_WINDOW_HOURS = 48.0
private const val SUGGESTION_FREQUENCY_WINDOW_MS = 21L * 24L * 60L * 60L * 1000L

internal fun buildRealSuggestions(
    groups: List<CallGroup>,
    resolveContact: (String) -> ContactItem?,
    isDismissed: (String, Long) -> Boolean,
    nowMillis: Long = System.currentTimeMillis()
): List<SuggestedCallItem> {
    if (groups.isEmpty()) return emptyList()

    val byNumber = LinkedHashMap<String, MutableList<CallGroup>>()
    for (g in groups) {
        if (g.direction == CallDirection.BLOCKED) continue
        val callable = com.aura.phone.core.telecom.PhoneNumberSanitizer.sanitizePhoneNumber(g.number)
        if (callable.isBlank()) continue
        val canonical = PhoneNumberNormalizer.normalize(callable).canonicalKey
        val key = canonical.ifBlank {
            callable.filter { it.isDigit() }.let { if (it.length >= 7) it.takeLast(10) else callable }
        }
        if (key.isBlank()) continue
        byNumber.getOrPut(key) { mutableListOf() }.add(g)
    }

    val windowStartMillis = nowMillis - SUGGESTION_FREQUENCY_WINDOW_MS
    val candidates = mutableListOf<Pair<Double, SuggestedCallItem>>()
    for ((key, list) in byNumber) {
        val records = list.flatMap { grp ->
            grp.records.ifEmpty {
                listOf(
                    com.aura.phone.core.model.CallRecord(
                        id = grp.primaryId,
                        number = grp.number,
                        cachedName = grp.displayName,
                        timestampMillis = grp.latestTimestampMillis,
                        durationSeconds = 0L,
                        direction = grp.direction,
                        simAccountId = grp.simAccountId
                    )
                )
            }
        }
            .filter { it.direction != CallDirection.BLOCKED }
            .sortedByDescending { it.timestampMillis }
        if (records.isEmpty()) continue

        val latest = records.first()
        if (isDismissed(key, latest.timestampMillis)) continue

        val latestMissed = records.firstOrNull { it.direction == CallDirection.MISSED }
        val hasConnectedFollowUp = latestMissed != null && records.any { rec ->
            rec.timestampMillis > latestMissed.timestampMillis &&
                (rec.direction == CallDirection.OUTGOING || rec.direction == CallDirection.INCOMING) &&
                rec.durationSeconds > 0L
        }
        val missedAgeHours = latestMissed?.let {
            ((nowMillis - it.timestampMillis) / (1000.0 * 60.0 * 60.0)).coerceAtLeast(0.0)
        } ?: Double.MAX_VALUE
        val isPendingMissedCallback = latestMissed != null &&
            !hasConnectedFollowUp &&
            missedAgeHours <= SUGGESTION_MISSED_WINDOW_HOURS

        val callsInWindow = records.count { it.timestampMillis >= windowStartMillis }
        if (!isPendingMissedCallback && callsInWindow == 0) continue

        val contact = resolveContact(latest.number)
        val displayName = contact?.displayName?.takeIf { it.isNotBlank() } ?: latest.displayName
        val ageHours = ((nowMillis - latest.timestampMillis) / (1000.0 * 60.0 * 60.0)).coerceAtLeast(0.0)

        val reason = when {
            isPendingMissedCallback -> formatPendingMissedReason(latestMissed!!.timestampMillis, nowMillis)
            callsInWindow >= 4 -> "Frequently called"
            else -> "Recently called"
        }

        val score = when {
            isPendingMissedCallback -> 200.0 - missedAgeHours * 0.8 + callsInWindow.coerceAtMost(20) * 1.5
            callsInWindow >= 4 -> 40.0 + callsInWindow.coerceAtMost(30) * 3.0 + (if (contact?.isStarred == true) 12.0 else 0.0) - ageHours * 0.15
            else -> callsInWindow.coerceAtMost(15) * 3.0 + (if (contact?.isStarred == true) 8.0 else 0.0) - ageHours * 0.15
        }

        candidates.add(
            score to SuggestedCallItem(
                key = key,
                number = latest.number,
                displayName = displayName,
                photoUri = contact?.photoUri,
                reason = reason,
                isMissed = isPendingMissedCallback,
                latestTimestampMillis = latest.timestampMillis
            )
        )
    }

    return candidates
        .sortedWith(
            compareByDescending<Pair<Double, SuggestedCallItem>> { it.first }
                .thenByDescending { it.second.latestTimestampMillis }
                .thenBy { it.second.key }
        )
        .map { it.second }
        .take(6)
}

private fun formatPendingMissedReason(timestampMillis: Long, nowMillis: Long): String {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    if (nowCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Missed today"
    }
    val yest = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (yest.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        yest.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Missed yesterday"
    }
    return "Missed ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestampMillis))}"
}

internal sealed class RecentsListItem(val key: String) {
    data class Header(val dateGroup: String, val primaryId: Long, val itemKey: String = "header_${dateGroup}_$primaryId") : RecentsListItem(itemKey)
    data class Call(val group: CallGroup, val itemKey: String = "call_${group.primaryId}") : RecentsListItem(itemKey)
}

internal fun filterPreloadedCallGroups(
    allGroups: List<CallGroup>,
    filter: CallLogFilter
): List<CallGroup> {
    if (filter == CallLogFilter.ALL) return allGroups
    return allGroups.mapNotNull { group ->
        val matchingRecords = if (group.records.isNotEmpty()) {
            group.records.filter { record ->
                when (filter) {
                    CallLogFilter.ALL -> true
                    CallLogFilter.MISSED -> record.direction == CallDirection.MISSED
                    CallLogFilter.INCOMING -> record.direction == CallDirection.INCOMING
                    CallLogFilter.OUTGOING -> record.direction == CallDirection.OUTGOING
                }
            }
        } else {
            emptyList()
        }
        if (matchingRecords.isNotEmpty()) {
            val latest = matchingRecords.first()
            group.copy(
                primaryId = latest.id,
                displayName = latest.displayName,
                latestTimestampMillis = latest.timestampMillis,
                direction = latest.direction,
                simAccountId = latest.simAccountId,
                records = matchingRecords
            )
        } else {
            val groupMatches = when (filter) {
                CallLogFilter.ALL -> true
                CallLogFilter.MISSED -> group.direction == CallDirection.MISSED
                CallLogFilter.INCOMING -> group.direction == CallDirection.INCOMING
                CallLogFilter.OUTGOING -> group.direction == CallDirection.OUTGOING
            }
            if (group.records.isEmpty() && groupMatches) group else null
        }
    }
}
