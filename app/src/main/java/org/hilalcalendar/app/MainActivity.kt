package org.hilalcalendar.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TimePicker
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.io.File
import java.io.Reader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.hilalcalendar.app.calendar.UmmAlQuraCalendar
import org.hilalcalendar.app.data.ReminderEntity
import org.hilalcalendar.app.data.toDomain
import org.hilalcalendar.app.location.IraqRegionCatalog
import org.hilalcalendar.app.notifications.AnnualEventDateParser
import org.hilalcalendar.core.CalendarEngine
import org.hilalcalendar.core.CalendarMethod
import org.hilalcalendar.core.HijriMonthInfo
import org.hilalcalendar.core.HilalRecord
import org.hilalcalendar.core.ImportPreview
import org.hilalcalendar.core.ImportParser
import org.hilalcalendar.core.MergePolicy
import org.hilalcalendar.core.HIJRI_MONTHS_AR
import org.hilalcalendar.app.source.AnnualEventsCodec
import org.hilalcalendar.app.sync.OfficialPdfSyncScheduler

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crashFile = File(filesDir, "crash.txt")
        val startupCrash = crashFile.takeIf { it.isFile }?.readText()?.take(3000)
        if (startupCrash != null) {
            setContent {
                MaterialTheme {
                    StartupCrashScreen(startupCrash) {
                        crashFile.delete()
                        recreate()
                    }
                }
            }
        } else {
            setContent { HilalTheme { HilalRoot() } }
        }
    }
}

@Composable
private fun StartupCrashScreen(details: String, onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("تفاصيل تعطل التطبيق", style = MaterialTheme.typography.titleLarge)
        Text("انسخ هذه التفاصيل وأرسلها لتحديد سبب الإغلاق:")
        SelectionContainer(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Text(
                details,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text("متابعة إلى التطبيق")
        }
    }
}

private val Ink = Color(0xFF1A272B)
private val LightTeal = Color(0xFF155B5F)
private val LightGold = Color(0xFF765316)
private val Sand = Color(0xFFFAF7F0)
private val DarkCanvas = Color(0xFF0D1B1E)
private val DarkSurface = Color(0xFF16282C)
private val DarkPrimary = Color(0xFFA7D6D0)
private val DarkGold = Color(0xFFF0C879)
private val DarkInk = Color(0xFFECF1EE)
private val DarkVariant = Color(0xFFB8C8C4)

private val AppTypography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = 0.sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 18.sp, lineHeight = 26.sp, letterSpacing = 0.sp),
        titleSmall = base.titleSmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.SansSerif, fontSize = 18.sp, lineHeight = 26.sp, letterSpacing = 0.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp),
        bodySmall = base.bodySmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        labelLarge = base.labelLarge.copy(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        labelMedium = base.labelMedium.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
        labelSmall = base.labelSmall.copy(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
    )
}

private fun effectiveTimeZone(selectedId: String): ZoneId =
    runCatching { ZoneId.of(selectedId.ifBlank { ZoneId.systemDefault().id }) }
        .getOrElse { ZoneId.systemDefault() }

private fun formatBaghdadTimestamp(epochMillis: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.of("Asia/Baghdad"))
        .format(DateTimeFormatter.ofPattern("d MMMM yyyy، HH:mm", Locale.forLanguageTag("ar")))
}.getOrDefault("وقت غير معروف")

private fun Reader.readTextLimited(maxChars: Int): String {
    val output = StringBuilder()
    val buffer = CharArray(8192)
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        require(output.length + read <= maxChars) { "الملف أكبر من الحد المسموح نصاً" }
        output.append(buffer, 0, read)
    }
    return output.toString()
}

@Composable
private fun HilalTheme(content: @Composable () -> Unit) {
    val vm: HilalViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.theme) {
        "DARK" -> true
        "LIGHT" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val colors = if (dark) {
        darkColorScheme(
            primary = DarkPrimary,
            onPrimary = Color(0xFF10383A),
            primaryContainer = Color(0xFF1D474A),
            onPrimaryContainer = Color(0xFFD2ECE8),
            secondary = DarkGold,
            onSecondary = Color(0xFF3C2A08),
            secondaryContainer = Color(0xFF594318),
            onSecondaryContainer = Color(0xFFFFE7B9),
            tertiary = DarkGold,
            onTertiary = Color(0xFF3A2C0C),
            background = DarkCanvas,
            onBackground = DarkInk,
            surface = DarkSurface,
            onSurface = DarkInk,
            surfaceVariant = Color(0xFF24393D),
            onSurfaceVariant = DarkVariant,
            outline = Color(0xFF8B9E9A),
            outlineVariant = Color(0xFF405659),
        )
    } else {
        lightColorScheme(
            primary = LightTeal,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCEBE8),
            onPrimaryContainer = Color(0xFF143F42),
            secondary = LightGold,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF1E2C2),
            onSecondaryContainer = Color(0xFF3B2A10),
            tertiary = LightGold,
            onTertiary = Color.White,
            background = Sand,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Color(0xFFEFEAE1),
            onSurfaceVariant = Color(0xFF46565B),
            outline = Color(0xFF667879),
            outlineVariant = Color(0xFFD3D5CF),
        )
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography) {
        CompositionLocalProvider(
            LocalTextStyle provides AppTypography.bodyMedium,
            content = content,
        )
    }
}

@Composable
private fun HilalRoot(vm: HilalViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by vm.records.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val archives by vm.archives.collectAsStateWithLifecycle()
    val pending by vm.pendingImports.collectAsStateWithLifecycle()
    val officialEventSets by vm.officialEventSets.collectAsStateWithLifecycle()
    val pendingOfficialEvents by vm.pendingOfficialEventSets.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val domainRecords = remember(records) { records.map { it.toDomain() } }
    val activeReferenceYears = remember(archives) { archives.filter { it.referenceLocked }.map { it.hijriYear }.toSet() }
    var selectedTab by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var eventMonthTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingOnboardingChoice by remember { mutableStateOf<OnboardingChoice?>(null) }
    var importPreview by remember { mutableStateOf<List<HilalRecord>?>(null) }
    var importSummary by remember { mutableStateOf<ImportPreview?>(null) }
    var backupPreview by remember { mutableStateOf<org.hilalcalendar.app.data.LocalBackupSnapshot?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var addEvent by remember { mutableStateOf(false) }
    var remoteReview by remember { mutableStateOf<String?>(null) }
    var officialReviewYear by remember { mutableStateOf<Int?>(null) }
    var pendingEventReminder by remember { mutableStateOf<PendingEventReminder?>(null) }

    val openOfficialUrl: (String) -> Unit = { link ->
        val uri = link.toUri()
        if (uri.scheme == "https" && uri.host == "www.sistani.org") {
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
                .onFailure { importError = "تعذر فتح صفحة المصدر" }
        } else importError = "لا يمكن فتح رابط مصدر غير موثوق"
    }

    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val (text, extension) = withContext(Dispatchers.IO) {
                    val text = requireNotNull(context.contentResolver.openInputStream(uri)) { "تعذر فتح الملف" }
                        .bufferedReader().use { it.readTextLimited(ImportParser.MAX_CHARACTERS) }
                    val extension = (context.contentResolver.getType(uri)?.substringAfterLast('/')
                        ?: uri.lastPathSegment.orEmpty().substringAfterLast('.')).lowercase()
                    text to extension
                }
                val parsed = withContext(Dispatchers.Default) { ImportParser.parse(text, extension) }
                val summary = withContext(Dispatchers.Default) { vm.previewImport(parsed) }
                importPreview = parsed
                importSummary = summary
                importError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                importError = error.message ?: "تعذر قراءة الملف"
            }
        }
    }
    val openBackupFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)) { "تعذر فتح ملف النسخة الاحتياطية" }
                        .bufferedReader().use { it.readTextLimited(org.hilalcalendar.app.data.LocalBackupCodec.MAX_BACKUP_CHARACTERS) }
                }
                val snapshot = withContext(Dispatchers.Default) { vm.previewBackup(text) }
                backupPreview = snapshot
                importError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                importError = error.message ?: "تعذرت قراءة النسخة الاحتياطية"
            }
        }
    }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            try {
                val json = withContext(Dispatchers.Default) { vm.exportBackup() }
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)) { "تعذر فتح الملف للكتابة" }
                        .bufferedWriter().use { it.write(json) }
                }
                importError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                importError = error.message ?: "تعذر إنشاء النسخة الاحتياطية"
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.setReminders(true, settings.leadMinutes)
    }
    val onboardingNotificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val choice = pendingOnboardingChoice
        pendingOnboardingChoice = null
        if (choice != null) {
            vm.completeOnboarding(choice.theme, choice.regionCode, choice.remindersEnabled && granted, choice.leadMinutes)
            if (!granted && choice.remindersEnabled) importError = "لم يُسمح بالإشعارات؛ أكملنا الإعدادات مع إبقاء التنبيهات متوقفة."
        }
    }
    val finishOnboarding: (OnboardingChoice) -> Unit = { choice ->
        if (choice.remindersEnabled && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingOnboardingChoice = choice
            onboardingNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.completeOnboarding(choice.theme, choice.regionCode, choice.remindersEnabled, choice.leadMinutes)
        }
    }
    val eventNotificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val request = pendingEventReminder
        pendingEventReminder = null
        if (granted && request != null) vm.setEventReminder(request.key, request.title, request.eventDate, request.triggerAtEpochMillis)
        else if (!granted) importError = "اسمح بإشعارات التطبيق حتى يصلك تنبيه الحدث."
    }
    val onSetEventReminder: (String, String, LocalDate?, Long?) -> Unit = { key, title, date, triggerAtEpochMillis ->
        if (triggerAtEpochMillis == null) {
            vm.setEventReminder(key, title, date ?: LocalDate.now(), null)
        } else if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingEventReminder = PendingEventReminder(key, title, date, triggerAtEpochMillis)
                eventNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setEventReminder(key, title, date, triggerAtEpochMillis)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        if (settings.onboardingCompleted) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    val names = listOf("التقويم", "الأحداث", "المصادر", "الإعدادات")
                    val icons = listOf(Icons.Filled.CalendarMonth, Icons.Filled.EventAvailable, Icons.AutoMirrored.Filled.MenuBook, Icons.Filled.Settings)
                    names.forEachIndexed { index, name ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icons[index], contentDescription = name) },
                            label = { Text(name) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab == 1) FloatingActionButton(onClick = { addEvent = true }) { Text("+") }
            },
        ) { padding ->
            when (selectedTab) {
                0 -> CalendarScreen(
                    domainRecords, settings.calendarMethod, settings.timeZoneId, settings.regionCode,
                    events, reminders, officialEventSets,
                    theme = settings.theme,
                    onTheme = vm::setTheme,
                    onOpenAbout = { showAbout = true },
                    onOpenEventsMonth = { year, month -> eventMonthTarget = year to month; selectedTab = 1 },
                    activeReferenceYears = activeReferenceYears,
                    savedViewYear = settings.calendarViewYear,
                    savedViewMonth = settings.calendarViewMonth,
                    onSaveView = vm::setCalendarView,
                    onResetView = vm::clearCalendarView,
                    modifier = Modifier.padding(padding),
                )
                1 -> EventsScreen(
                    events, domainRecords, settings.calendarMethod, officialEventSets, settings.timeZoneId, settings.regionCode, reminders,
                    activeReferenceYears = activeReferenceYears,
                    initialMonthTarget = eventMonthTarget,
                    onMonthTargetConsumed = { eventMonthTarget = null },
                    onEventReminder = onSetEventReminder,
                    modifier = Modifier.padding(padding),
                )
                2 -> SourcesScreen(
                    domainRecords, archives, officialEventSets, pending, pendingOfficialEvents,
                    onToggleReference = vm::toggleReference,
                    onReviewPending = { remoteReview = it },
                    onRejectPending = { id -> scope.launch { vm.deletePending(id) } },
                    onOpenUrl = openOfficialUrl,
                    onReviewOfficial = { officialReviewYear = it },
                    onRejectOfficial = { year -> scope.launch { vm.rejectOfficialUpdate(year) } },
                    modifier = Modifier.padding(padding),
                )
                else -> SettingsScreen(
                    settings.calendarMethod, settings.remindersEnabled, settings.leadMinutes, settings.regionCode,
                    onMethod = vm::setCalendarMethod,
                    onReminders = { enabled, lead ->
                        if (enabled && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else vm.setReminders(enabled, lead)
                    },
                    onRegion = vm::setRegionCode,
                    modifier = Modifier.padding(padding),
                )
            }
        }
        } else {
            FirstRunWizard(
                initialTheme = settings.theme,
                initialRegionCode = settings.regionCode,
                initialRemindersEnabled = settings.remindersEnabled,
                initialLeadMinutes = settings.leadMinutes,
                onFinish = finishOnboarding,
            )
        }
    }

    if (showAbout) AlertDialog(
        onDismissRequest = { showAbout = false },
        title = { Text("عن التطبيق") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("تطبيق عربي لمتابعة التقويم الهجري وتوقعات الأهلة والوقائع الشهرية، مع اختيار محافظة عراقية يدوياً وتنبيهات محلية. الحساب الفلكي يقدّر موعد التحري فقط؛ ولا يثبت وحده دخول الشهر شرعاً، إذ لا يتلقى التطبيق شهادة الرؤية ولا يطبّق ضوابط الجهة الشرعية التي تعتمدها.")
                Text("المصدر الرئيسي للتقويم والوقائع السنوية: الموقع الرسمي لمكتب سماحة السيد علي الحسيني السيستاني.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { openOfficialUrl("https://www.sistani.org/arabic/") }) { Text("فتح الموقع الرسمي") }
                Text("الفكرة والبرمجة: علي هادي جبارة", style = MaterialTheme.typography.bodySmall)
                Text("الإصدار ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = { TextButton(onClick = { showAbout = false }) { Text("إغلاق") } },
    )

    if (importError != null) AlertDialog(
        onDismissRequest = { importError = null }, title = { Text("تعذر إتمام العملية") },
        text = { Text(importError.orEmpty()) }, confirmButton = { TextButton(onClick = { importError = null }) { Text("حسناً") } },
    )

    val staged = pending.firstOrNull { it.id == remoteReview }
    if (staged != null) AlertDialog(
        onDismissRequest = { remoteReview = null },
        title = { Text("مراجعة تحديث وارد") },
        text = { Text("المصدر: ${staged.sourceUrl}\nالسجلات: ${staged.recordCount}\nلم تُطبّق هذه البيانات. راجعها واعتمدها يدوياً.") },
        confirmButton = { TextButton(onClick = { scope.launch {
            val err = withContext(Dispatchers.Default) { vm.reviewPending(staged.id, MergePolicy.SMART_MERGE) }
            if (err != null) importError = err
            remoteReview = null
        } }) { Text("اعتماد وإضافة/دمج") } },
        dismissButton = { TextButton(onClick = { scope.launch { vm.deletePending(staged.id); remoteReview = null } }) { Text("رفض") } },
    )

    val officialStaged = pendingOfficialEvents.firstOrNull { it.sourceYear == officialReviewYear }
    if (officialStaged != null) {
        val extracted = remember(officialStaged.payloadJson) {
            if (officialStaged.payloadJson.isBlank()) null
            else runCatching { AnnualEventsCodec.decode(officialStaged.payloadJson) }.getOrNull()
        }
        val canApprove = officialStaged.status == "PENDING_REVIEW" && extracted != null
        AlertDialog(
            onDismissRequest = { officialReviewYear = null },
            title = { Text(if (canApprove) "مراجعة تقويم ${officialStaged.sourceYear} هـ" else "تعذر استخراج ${officialStaged.sourceYear} هـ") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!canApprove) {
                        Text(officialStaged.errorMessage.ifBlank { "لم تُستخرج بيانات صالحة؛ بقي الإصدار المعتمد السابق دون تغيير." })
                    } else {
                        val parsedEvents = requireNotNull(extracted)
                        Text("استُخرجت الأقسام الاثنا عشر. النص قابل لأخطاء استخراج العربية؛ قارن كل قسم بملف PDF قبل الاعتماد. لن تُمس أحداثك الشخصية أو سجلات المواقيت.", style = MaterialTheme.typography.bodySmall)
                        parsedEvents.months.sortedBy { it.monthNumber }.forEach { month ->
                            Text("${HIJRI_MONTHS_AR.getOrElse(month.monthNumber - 1) { "الشهر ${month.monthNumber}" }} — PDF ص ${month.printedPage}", fontWeight = FontWeight.Bold)
                            Text("الوقائع التاريخية\n${month.historicalText}", style = MaterialTheme.typography.bodySmall)
                            Text("الحوادث الفلكية\n${month.astronomicalText}", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = canApprove, onClick = { scope.launch {
                    val error = withContext(Dispatchers.Default) { vm.approveOfficialUpdate(officialStaged.sourceYear) }
                    if (error != null) importError = error
                    else officialReviewYear = null
                } }) { Text("اعتماد الإصدار") }
            },
            dismissButton = {
                Row {
                    if (officialStaged.sourcePdfUrl.isNotBlank()) TextButton(onClick = { openOfficialUrl(officialStaged.sourcePdfUrl) }) { Text("فتح PDF") }
                    TextButton(onClick = { scope.launch { vm.rejectOfficialUpdate(officialStaged.sourceYear); officialReviewYear = null } }) { Text("رفض") }
                }
            },
        )
    }

    val parsed = importPreview
    val summary = importSummary
    if (parsed != null && summary != null) AlertDialog(
        onDismissRequest = { importPreview = null; importSummary = null },
        title = { Text("معاينة استيراد") },
        text = { Text("${parsed.size} سجل\nجديد: ${summary.added} — متغير: ${summary.changed} — محذوف من المصدر: ${summary.removed}\n\nلا يُحذف أي سجل محلي تلقائياً. اختر الإضافة/الدمج أو استبدال السجلات للسنوات الواردة. السنوات المعتمدة مرجعياً محمية.") },
        confirmButton = { TextButton(onClick = { scope.launch {
            val error = withContext(Dispatchers.Default) { vm.applyImport(parsed, MergePolicy.SMART_MERGE) }
            if (error != null) importError = error
            importPreview = null; importSummary = null
        } }) { Text("إضافة / دمج") } },
        dismissButton = { Row {
            TextButton(onClick = { scope.launch {
                val error = withContext(Dispatchers.Default) { vm.applyImport(parsed, MergePolicy.REPLACE) }
                if (error != null) importError = error
                importPreview = null; importSummary = null
            } }) { Text("استبدال") }
            TextButton(onClick = { importPreview = null; importSummary = null }) { Text("إلغاء") }
        } },
    )

    backupPreview?.let { snapshot ->
        val summary = snapshot.summary
        val methodLabel = when (summary.calendarMethod) {
            "VERIFIED_FILE" -> "ملف سنوي مرجعي"
            "CIVIL_TABULAR" -> "تقويم مدني حسابي"
            else -> "أم القرى"
        }
        val themeLabel = when (snapshot.settings.theme) { "DARK" -> "داكن"; "LIGHT" -> "فاتح"; else -> "حسب الجهاز" }
        AlertDialog(
            onDismissRequest = { backupPreview = null },
            title = { Text("معاينة استعادة النسخة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ستستبدل البيانات المحلية الحالية بالنسخة المختارة:")
                    Text("${summary.recordCount} سجل مواقيت · ${summary.archiveCount} أرشيف سنة")
                    Text("${summary.personalEventCount} حدث شخصي · ${summary.reminderCount} تذكير مفعّل")
                    Text("${summary.officialYearCount} إصدار PDF رسمي معتمد")
                    Text("المحافظة: ${IraqRegionCatalog.find(summary.regionCode)?.governorate ?: "غير محددة"} · المحرك: $methodLabel")
                    Text("المظهر: $themeLabel · تنبيه تحرّي الهلال: ${if (snapshot.settings.remindersEnabled) "مفعّل" else "متوقف"}")
                    Text("النسخة لا تشمل عناصر المراجعة غير المعتمدة. ملفات JSON غير مشفرة، واستعدها فقط إذا كنت تثق بمصدرها.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton(onClick = {
                scope.launch {
                    runCatching { withContext(Dispatchers.Default) { vm.restoreBackup(snapshot) } }
                        .onSuccess { backupPreview = null }
                        .onFailure { importError = it.message ?: "تعذرت استعادة النسخة" }
                }
            }) { Text("استعادة واستبدال") } },
            dismissButton = { TextButton(onClick = { backupPreview = null }) { Text("إلغاء") } },
        )
    }

    if (addEvent) AddEventDialog(
        onDismiss = { addEvent = false },
        onSave = { title, description, date, seasonal -> vm.addEvent(title, description, date, seasonal); addEvent = false },
    )
}

@Composable
private fun PageColumn(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), content = content)
}

private data class PendingEventReminder(val key: String, val title: String, val eventDate: LocalDate?, val triggerAtEpochMillis: Long)
private data class OnboardingChoice(val theme: String, val regionCode: String, val remindersEnabled: Boolean, val leadMinutes: Int)

@Composable
private fun CalendarScreen(
    records: List<HilalRecord>,
    method: String,
    timeZoneId: String,
    regionCode: String,
    events: List<org.hilalcalendar.app.data.UserEventEntity>,
    reminders: List<ReminderEntity>,
    officialEventSets: List<org.hilalcalendar.app.data.OfficialEventSetEntity>,
    theme: String,
    onTheme: (String) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenEventsMonth: (Int, Int) -> Unit,
    activeReferenceYears: Set<Int>,
    savedViewYear: Int?,
    savedViewMonth: Int?,
    onSaveView: (Int, Int) -> Unit,
    onResetView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeLabel = when (theme) { "DARK" -> "داكن"; "LIGHT" -> "فاتح"; else -> "حسب الجهاز" }
    val nextTheme = when (theme) { "SYSTEM" -> "LIGHT"; "LIGHT" -> "DARK"; else -> "SYSTEM" }
    val selectedRegion = IraqRegionCatalog.find(regionCode)
    val zone = effectiveTimeZone(selectedRegion?.timeZoneId ?: timeZoneId)
    val today = LocalDate.now(zone)
    val referenceRecords = remember(records, method, activeReferenceYears) {
        if (method == "VERIFIED_FILE") records else records.filter { it.hijriYear in activeReferenceYears }
    }
    val reference = remember(today, referenceRecords) { CalendarEngine.fromReference(today, referenceRecords) }
    val activeRecord = remember(today, referenceRecords) {
        referenceRecords.filter { it.estimatedMonthStartDate <= today }.maxByOrNull { it.estimatedMonthStartDate }
    }
    val usingFile = reference != null && activeRecord != null
    val hijri = remember(today, usingFile, reference, method, zone.id) {
        when {
            usingFile -> requireNotNull(reference)
            method == "CIVIL_TABULAR" -> CalendarEngine.fromCivilTabular(today)
            else -> runCatching { UmmAlQuraCalendar.fromGregorian(today, zone.id) }.getOrElse { CalendarEngine.fromCivilTabular(today) }
        }
    }
    var calendarPickerOpen by rememberSaveable { mutableStateOf(false) }
    var calendarMonthManuallySelected by rememberSaveable { mutableStateOf(false) }
    var viewedHijriYear by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var viewedHijriMonth by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(1) }
    var pendingHijriYear by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var pendingHijriMonth by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(1) }
    LaunchedEffect(hijri.year, hijri.month, savedViewYear, savedViewMonth) {
        if (savedViewYear != null && savedViewYear in 1300..1600 && savedViewMonth != null && savedViewMonth in 1..12) {
            calendarMonthManuallySelected = true
            viewedHijriYear = savedViewYear
            viewedHijriMonth = savedViewMonth
        } else {
            calendarMonthManuallySelected = false
            viewedHijriYear = hijri.year
            viewedHijriMonth = hijri.month
        }
    }
    val monthInfo = remember(usingFile, activeRecord, records, method, today, zone.id) {
        when {
            usingFile -> {
                val current = requireNotNull(activeRecord)
                val next = records.asSequence()
                    .filter { it.estimatedMonthStartDate > current.estimatedMonthStartDate }
                    .minByOrNull { it.estimatedMonthStartDate }
                val observedLength = next?.let { it.estimatedMonthStartDate.toEpochDay() - current.estimatedMonthStartDate.toEpochDay() }
                    ?.takeIf { it in 29..30 }?.toInt()
                HijriMonthInfo(
                    current.estimatedMonthStartDate,
                    observedLength ?: runCatching { UmmAlQuraCalendar.monthInfo(today, zone.id).days }.getOrDefault(30),
                )
            }
            method == "CIVIL_TABULAR" -> CalendarEngine.civilMonthInfo(today)
            else -> runCatching { UmmAlQuraCalendar.monthInfo(today, zone.id) }
                .getOrElse { CalendarEngine.civilMonthInfo(today) }
        }
    }
    val viewedYear = if (viewedHijriYear in 1300..1600) viewedHijriYear else hijri.year
    val viewedMonth = if (viewedHijriMonth in 1..12) viewedHijriMonth else hijri.month
    val viewedStart = remember(viewedYear, viewedMonth, hijri.year, hijri.month, monthInfo.startDate, method, records, zone.id, activeReferenceYears) {
        if (viewedYear == hijri.year && viewedMonth == hijri.month) monthInfo.startDate
        else hijriDayToGregorian(viewedYear, viewedMonth, 1, method, records, zone.id, activeReferenceYears) ?: monthInfo.startDate
    }
    val nextViewedYear = if (viewedMonth == 12) viewedYear + 1 else viewedYear
    val nextViewedMonth = if (viewedMonth == 12) 1 else viewedMonth + 1
    val nextViewedStart = remember(nextViewedYear, nextViewedMonth, method, records, zone.id, activeReferenceYears) {
        hijriDayToGregorian(nextViewedYear, nextViewedMonth, 1, method, records, zone.id, activeReferenceYears)
    }
    val viewedLength = remember(nextViewedStart, viewedStart, viewedYear, viewedMonth, hijri.year, hijri.month, monthInfo.days, method, zone.id) {
        nextViewedStart?.let { it.toEpochDay() - viewedStart.toEpochDay() }
            ?.takeIf { it in 29..30 }?.toInt()
            ?: if (viewedYear == hijri.year && viewedMonth == hijri.month) monthInfo.days
            else if (method == "CIVIL_TABULAR") runCatching { CalendarEngine.civilMonthInfo(viewedStart).days }.getOrDefault(30)
            else runCatching { UmmAlQuraCalendar.monthInfo(viewedStart, zone.id).days }.getOrDefault(30)
    }
    val viewedMonthInfo = HijriMonthInfo(viewedStart, viewedLength)
    val viewedLeadingBlanks = (viewedMonthInfo.startDate.dayOfWeek.value + 1) % 7
    val cellCount = ((viewedLeadingBlanks + viewedMonthInfo.days + 6) / 7) * 7
    val monthEnd = viewedMonthInfo.startDate.plusDays((viewedMonthInfo.days - 1).toLong())
    var selectedCalendarDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCalendarDate = selectedCalendarDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.takeIf { !it.isBefore(viewedMonthInfo.startDate) && !it.isAfter(monthEnd) }
    val calendarEventsByDate = remember(events, records, officialEventSets, method, viewedYear, viewedMonth, viewedMonthInfo, zone.id, activeReferenceYears) {
        buildMap<LocalDate, List<String>> {
            fun addEvent(date: LocalDate?, title: String) {
                if (date == null || date.isBefore(viewedMonthInfo.startDate) || date.isAfter(monthEnd)) return
                val cleanedTitle = title.trim()
                if (cleanedTitle.isEmpty()) return
                val previous = this[date].orEmpty()
                if (cleanedTitle !in previous) put(date, previous + cleanedTitle)
            }
            events.forEach { event ->
                val original = runCatching { LocalDate.parse(event.eventDate) }.getOrNull() ?: return@forEach
                if (event.isSeasonal) {
                    (viewedMonthInfo.startDate.year..monthEnd.year).forEach { year ->
                        val seasonalDate = runCatching { original.withYear(year) }
                            .getOrElse { runCatching { LocalDate.of(year, original.monthValue, 28) }.getOrNull() }
                        addEvent(seasonalDate, event.title)
                    }
                } else addEvent(original, event.title)
            }
            records.filter { it.hijriYear == viewedYear && it.monthNumber == viewedMonth }
                .forEach { addEvent(it.predictedCrescentDate, "تحرّي الهلال المتوقع: ${it.monthName} ${it.hijriYear} هـ") }
            val latestSet = officialEventSets.maxByOrNull { it.sourceYear }
            val payload = latestSet?.let { runCatching { AnnualEventsCodec.decode(it.payloadJson) }.getOrNull() }
            payload?.months?.firstOrNull { it.monthNumber == viewedMonth }?.let { officialMonth ->
                AnnualEventDateParser.splitEntries(officialMonth.historicalText).forEach { title ->
                    AnnualEventDateParser.parseHijriDay(title)?.let { day ->
                        addEvent(
                            hijriDayToGregorian(viewedYear, viewedMonth, day, method, records, zone.id, activeReferenceYears),
                            "واقعة تاريخية: $title",
                        )
                    }
                }
                if (payload.hijriYear == viewedYear) {
                    AnnualEventDateParser.splitEntries(officialMonth.astronomicalText)
                        .forEach { title -> addEvent(AnnualEventDateParser.parseGregorianDate(title), "حدث فلكي: $title") }
                }
            }
        }
    }
    val reminderDays = remember(reminders, zone.id, viewedMonthInfo) {
        reminders.filter { it.enabled }.mapNotNull { reminder ->
            runCatching { java.time.Instant.ofEpochMilli(reminder.triggerAtEpochMillis).atZone(zone).toLocalDate() }.getOrNull()
        }.filter { !it.isBefore(viewedMonthInfo.startDate) && !it.isAfter(monthEnd) }.toSet()
    }
    val forecastDays = remember(records, viewedYear, viewedMonth, viewedMonthInfo) {
        records.filter { it.hijriYear == viewedYear && it.monthNumber == viewedMonth }
            .map { it.predictedCrescentDate }.filter { !it.isBefore(viewedMonthInfo.startDate) && !it.isAfter(monthEnd) }.toSet()
    }
    val nextMonthSerial = (hijri.year - 1) * 12 + hijri.month
    val nextMonth = HijriMonthKey(Math.floorDiv(nextMonthSerial, 12) + 1, Math.floorMod(nextMonthSerial, 12) + 1)
    val nextMonthName = HIJRI_MONTHS_AR.getOrElse(nextMonth.month - 1) { "الشهر ${nextMonth.month}" }
    PageColumn(modifier.verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("مواقيت الأهلة", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            IconButton(onClick = { onTheme(nextTheme) }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = when (theme) { "DARK" -> Icons.Filled.DarkMode; else -> Icons.Filled.LightMode },
                    contentDescription = "المظهر الحالي: $themeLabel. اضغط للتبديل",
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(onClick = onOpenAbout, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Info, contentDescription = "عن التطبيق", modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        val selectedRegionLabel = selectedRegion?.governorate ?: "المحافظة غير محددة — اخترها من الإعدادات"
        Text("$selectedRegionLabel  ·  ${today.format(DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar")))}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("تاريخ اليوم", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${hijri.day} ${hijri.monthName} ${hijri.year} هـ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    pendingHijriYear = viewedYear
                    pendingHijriMonth = viewedMonth
                    calendarPickerOpen = true
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${HIJRI_MONTHS_AR.getOrElse(viewedMonth - 1) { "الشهر $viewedMonth" }} $viewedYear هـ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Icon(Icons.Filled.CalendarMonth, contentDescription = "اختيار شهر التقويم")
                }
            }
            Text(
                if (viewedYear == hijri.year && viewedMonth == hijri.month) "الشهر الحالي" else "الشهر المعروض",
                modifier = Modifier.padding(start = 8.dp),
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(8.dp))
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("س", "ح", "ن", "ث", "ر", "خ", "ج").forEach { Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                (0 until cellCount step 7).forEach { weekStart ->
                    Row(Modifier.fillMaxWidth()) {
                        (weekStart until weekStart + 7).forEach { cell ->
                            val day = cell - viewedLeadingBlanks + 1
                            if (day in 1..viewedMonthInfo.days) {
                                val gregorian = viewedMonthInfo.startDate.plusDays((day - 1).toLong())
                                val isToday = gregorian == today
                                val isSelected = gregorian == selectedCalendarDate
                                Box(
                                    Modifier.weight(1f).aspectRatio(0.9f).padding(2.dp)
                                        .background(if (isToday) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
                                        .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape) else Modifier)
                                        .clickable { selectedCalendarDateIso = gregorian.toString() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(day.toString(), fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal, color = if (isToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                        Text(gregorian.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (calendarEventsByDate.containsKey(gregorian)) Box(Modifier.size(4.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                            if (reminderDays.contains(gregorian)) Box(Modifier.size(4.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                                            if (forecastDays.contains(gregorian)) Box(Modifier.size(4.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
                                        }
                                    }
                                }
                            } else Spacer(Modifier.weight(1f).aspectRatio(0.9f))
                            }
                    }
                }
                Text(
                    "الأرقام الصغيرة هي اليوم الميلادي الموافق؛ يستخدم المرجع المفعّل داخل فترته فقط، وخارجها يعتمد المحرك المختار.",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Text("● مناسبة", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    Text("● تنبيه", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelSmall)
                    Text("● تحرّي", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        selectedCalendarDate?.let { date ->
            Spacer(Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "مناسبات ${date.dayOfMonth} ${HIJRI_MONTHS_AR.getOrElse(viewedMonth - 1) { "الشهر $viewedMonth" }} $viewedYear هـ · ${date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ar")))} م",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val dayEvents = calendarEventsByDate[date].orEmpty()
                    if (dayEvents.isEmpty()) {
                        Text("لا توجد مناسبات مسجلة في هذا اليوم.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        dayEvents.forEach { title -> Text("• $title", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onOpenEventsMonth(nextMonth.year, nextMonth.month) },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.tertiary.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("الشهر القادم", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                    Text("$nextMonthName ${nextMonth.year} هـ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("اضغط لعرض أحداث هذا الشهر", style = MaterialTheme.typography.bodySmall)
                }
                Text("عرض", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (calendarPickerOpen) AlertDialog(
        onDismissRequest = { calendarPickerOpen = false },
        title = { Text("اختيار شهر التقويم") },
        text = {
            val yearRecords = records.filter { it.hijriYear == pendingHijriYear }
            val yearSourceDescription = when {
                pendingHijriYear in activeReferenceYears && yearRecords.isNotEmpty() ->
                    "السنة $pendingHijriYear هـ مرتبطة بملفها المرجعي المفعّل ضمن فترة تواريخه فقط."
                method == "VERIFIED_FILE" && yearRecords.isNotEmpty() ->
                    "يعتمد لهذه السنة ملف المواقيت المختار في الإعدادات."
                method == "CIVIL_TABULAR" ->
                    "لا يوجد ملف مرجعي مفعّل لهذه السنة؛ يعتمد الحساب المدني الجدولي التقديري."
                method == "UMM_AL_QURA" ->
                    "لا يوجد ملف مرجعي مفعّل لهذه السنة؛ يعتمد تقويم أم القرى، ثم المدني عند عدم توفره."
                else ->
                    "لا توجد بيانات ملف لهذه السنة؛ يحاول التطبيق أم القرى، ثم يعتمد الحساب المدني عند عدم توفره."
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("تاريخ اليوم: ${hijri.monthName} ${hijri.year} هـ. اختيار سنة أخرى يعرض أرشيفها ولا يغيّر تاريخ اليوم.", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { if (pendingHijriYear > 1300) pendingHijriYear-- }) { Text("سنة −") }
                    Text("$pendingHijriYear هـ", fontWeight = FontWeight.Bold)
                    TextButton(onClick = { if (pendingHijriYear < 1600) pendingHijriYear++ }) { Text("سنة +") }
                }
                Text("الاختيار: ${HIJRI_MONTHS_AR.getOrElse(pendingHijriMonth - 1) { "شهر $pendingHijriMonth" }} $pendingHijriYear هـ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Text(yearSourceDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HIJRI_MONTHS_AR.indices.chunked(3).forEach { indices ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        indices.forEach { index ->
                            val month = index + 1
                            val label = HIJRI_MONTHS_AR[index] + if (pendingHijriYear == hijri.year && month == hijri.month) " · شهر اليوم" else ""
                            if (month == pendingHijriMonth) {
                                Button(onClick = { pendingHijriMonth = month }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            } else {
                                OutlinedButton(onClick = { pendingHijriMonth = month }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = {
                    calendarMonthManuallySelected = false
                    viewedHijriYear = hijri.year
                    viewedHijriMonth = hijri.month
                    selectedCalendarDateIso = null
                    onResetView()
                    calendarPickerOpen = false
                }) { Text("العودة إلى شهر اليوم") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                calendarMonthManuallySelected = true
                viewedHijriYear = pendingHijriYear
                viewedHijriMonth = pendingHijriMonth
                selectedCalendarDateIso = null
                onSaveView(pendingHijriYear, pendingHijriMonth)
                calendarPickerOpen = false
            }) { Text("اعتماد وعرض") }
        },
        dismissButton = { TextButton(onClick = { calendarPickerOpen = false }) { Text("إلغاء") } },
    )
}

@Composable
private fun ForecastRow(
    record: HilalRecord,
) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.tertiary.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) { Text("☾", color = MaterialTheme.colorScheme.tertiary) }
            Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${record.monthName} ${record.hijriYear} هـ — توقع", fontWeight = FontWeight.Bold)
                Text("موعد التحري المتوقع: ${record.predictedCrescentDate}", style = MaterialTheme.typography.bodySmall)
                Text("الحساب الفلكي يقدّر موعد التحري ولا يثبت دخول الشهر شرعاً وحده.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

private data class HijriMonthKey(val year: Int, val month: Int)

private fun hijriMonthKey(
    date: LocalDate,
    method: String,
    records: List<HilalRecord>,
    timeZoneId: String,
    activeReferenceYears: Set<Int> = emptySet(),
): HijriMonthKey {
    val zoneId = effectiveTimeZone(timeZoneId).id
    val referenceRecords = if (method == "VERIFIED_FILE") records else records.filter { it.hijriYear in activeReferenceYears }
    val value = CalendarEngine.fromReference(date, referenceRecords) ?: when (method) {
        "CIVIL_TABULAR" -> CalendarEngine.fromCivilTabular(date)
        else -> runCatching { UmmAlQuraCalendar.fromGregorian(date, zoneId) }
            .getOrElse { CalendarEngine.fromCivilTabular(date) }
    }
    return HijriMonthKey(value.year, value.month)
}

private data class ReminderDialogTarget(
    val key: String,
    val title: String,
    val date: LocalDate?,
    val reminderDate: LocalDate,
    val reminderTime: LocalTime,
    val isSaved: Boolean,
)

private fun dateFromSavedReminder(reminder: ReminderEntity, timeZoneId: String): LocalDate? =
    reminder.eventDate.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: if (reminder.leadMinutes > 0) runCatching {
            java.time.Instant.ofEpochMilli(reminder.triggerAtEpochMillis)
                .atZone(effectiveTimeZone(timeZoneId))
                .toLocalDate()
                .plusDays((reminder.leadMinutes / (24 * 60)).toLong())
        }.getOrNull() else null

private fun createReminderDialogTarget(
    key: String,
    title: String,
    eventDate: LocalDate?,
    saved: ReminderEntity?,
    today: LocalDate,
    timeZoneId: String,
): ReminderDialogTarget {
    val zone = effectiveTimeZone(timeZoneId)
    val triggerDateTime = saved?.let { runCatching { java.time.Instant.ofEpochMilli(it.triggerAtEpochMillis).atZone(zone) }.getOrNull() }
    val restoredEventDate = saved?.let { dateFromSavedReminder(it, timeZoneId) } ?: eventDate
    val reminderDate = triggerDateTime?.toLocalDate()?.takeUnless { it.isBefore(today) }
        ?: restoredEventDate?.minusDays(1)?.takeUnless { it.isBefore(today) }
        ?: today
    return ReminderDialogTarget(
        key = key,
        title = title,
        date = restoredEventDate,
        reminderDate = restoredEventDate?.let { if (reminderDate.isAfter(it)) it else reminderDate } ?: reminderDate,
        reminderTime = triggerDateTime?.toLocalTime() ?: LocalTime.of(9, 0),
        isSaved = saved != null,
    )
}

private fun hijriDayToGregorian(
    year: Int,
    month: Int,
    day: Int,
    method: String,
    records: List<HilalRecord>,
    zoneId: String,
    activeReferenceYears: Set<Int> = emptySet(),
): LocalDate? {
    if (method == "VERIFIED_FILE" || year in activeReferenceYears) {
        records.firstOrNull { it.hijriYear == year && it.monthNumber == month }?.let { record ->
            val next = records.asSequence()
                .filter { it.estimatedMonthStartDate > record.estimatedMonthStartDate }
                .minByOrNull { it.estimatedMonthStartDate }
            val monthLength = next?.let { nextRecord ->
                (nextRecord.estimatedMonthStartDate.toEpochDay() - record.estimatedMonthStartDate.toEpochDay()).toInt()
            }?.takeIf { it in 29..30 } ?: 30
            return runCatching { record.estimatedMonthStartDate.plusDays((day.coerceAtMost(monthLength) - 1).toLong()) }.getOrNull()
        }
    }
    fun convert(candidateDay: Int): LocalDate? = if (method == "CIVIL_TABULAR") {
        runCatching { CalendarEngine.toCivilTabular(year, month, candidateDay) }.getOrNull()
    } else {
        UmmAlQuraCalendar.toGregorian(year, month, candidateDay, zoneId)
            ?: runCatching { CalendarEngine.toCivilTabular(year, month, candidateDay) }.getOrNull()
    }
    return convert(day) ?: if (day == 30) convert(29) else null
}

private fun nextRecurringHijriEventDate(
    month: Int,
    day: Int,
    method: String,
    records: List<HilalRecord>,
    today: LocalDate,
    timeZoneId: String,
    activeReferenceYears: Set<Int> = emptySet(),
): LocalDate? {
    val currentYear = hijriMonthKey(today, method, records, timeZoneId, activeReferenceYears).year
    val thisYear = hijriDayToGregorian(currentYear, month, day, method, records, timeZoneId, activeReferenceYears)
    if (thisYear != null && thisYear.isAfter(today)) return thisYear
    return hijriDayToGregorian(currentYear + 1, month, day, method, records, timeZoneId, activeReferenceYears)
}

private fun nextSeasonalDate(original: LocalDate, today: LocalDate): LocalDate? {
    val thisYear = runCatching { original.withYear(today.year) }
        .getOrElse { runCatching { LocalDate.of(today.year, original.monthValue, 28) }.getOrNull() }
        ?: return null
    if (thisYear.isAfter(today)) return thisYear
    return runCatching { original.withYear(today.year + 1) }
        .getOrElse { runCatching { LocalDate.of(today.year + 1, original.monthValue, 28) }.getOrNull() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventsScreen(
    events: List<org.hilalcalendar.app.data.UserEventEntity>,
    records: List<HilalRecord>,
    method: String,
    officialEventSets: List<org.hilalcalendar.app.data.OfficialEventSetEntity>,
    timeZoneId: String,
    regionCode: String,
    reminders: List<ReminderEntity>,
    activeReferenceYears: Set<Int>,
    initialMonthTarget: Pair<Int, Int>?,
    onMonthTargetConsumed: () -> Unit,
    onEventReminder: (String, String, LocalDate?, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val selectedRegion = IraqRegionCatalog.resolve(regionCode)
    val zone = effectiveTimeZone(selectedRegion.timeZoneId)
    val today = LocalDate.now(zone)
    val currentMonth = remember(today, method, records, zone.id, activeReferenceYears) {
        hijriMonthKey(today, method, records, zone.id, activeReferenceYears)
    }
    val recordsStateKey = remember(records) { records.hashCode() }
    val referenceYearsStateKey = remember(activeReferenceYears) { activeReferenceYears.hashCode() }
    val savedReminders = remember(reminders) { reminders.associateBy { it.reminderKey } }
    var reminderTarget by remember { mutableStateOf<ReminderDialogTarget?>(null) }
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    val defaultSourceYear = remember(officialEventSets, currentMonth.year) { officialEventSets.maxByOrNull { it.sourceYear }?.sourceYear ?: currentMonth.year }
    var selectedYear by rememberSaveable(today.toString(), method, recordsStateKey, referenceYearsStateKey, defaultSourceYear, zone.id) { androidx.compose.runtime.mutableIntStateOf(defaultSourceYear) }
    var selectedMonth by rememberSaveable(today.toString(), method, recordsStateKey, referenceYearsStateKey, defaultSourceYear, zone.id) { androidx.compose.runtime.mutableIntStateOf(currentMonth.month) }
    LaunchedEffect(initialMonthTarget) {
        initialMonthTarget?.let { (year, month) ->
            selectedYear = year
            selectedMonth = month
            onMonthTargetConsumed()
        }
    }
    val selectedKey = HijriMonthKey(selectedYear, selectedMonth)
    val sourceRecord = remember(records, selectedYear, selectedMonth) { records.firstOrNull { it.hijriYear == selectedYear && it.monthNumber == selectedMonth } }
    val latestEventSet = remember(officialEventSets) { officialEventSets.maxByOrNull { it.sourceYear } }
    val officialPayload = remember(latestEventSet?.payloadJson) {
        latestEventSet?.let { runCatching { AnnualEventsCodec.decode(it.payloadJson) }.getOrNull() }
    }
    val officialMonth = officialPayload?.months?.firstOrNull { it.monthNumber == selectedMonth }
    val monthEvents = remember(events, selectedYear, selectedMonth, method, records, zone.id, activeReferenceYears) {
        events.filter { event ->
            runCatching { hijriMonthKey(LocalDate.parse(event.eventDate), method, records, zone.id, activeReferenceYears) == selectedKey }.getOrDefault(false)
        }
    }
    val personalEventsByDate = remember(monthEvents, today) {
        monthEvents
            .map { event ->
                val originalDate = runCatching { LocalDate.parse(event.eventDate) }.getOrNull()
                event to originalDate?.let { if (event.isSeasonal) nextSeasonalDate(it, today) else it }
            }
            .sortedWith(compareBy<Pair<org.hilalcalendar.app.data.UserEventEntity, LocalDate?>> { it.second == null }.thenBy { it.second ?: LocalDate.MAX })
            .groupBy { it.second }
    }
    val currentHijriYear = remember(today, method, records, zone.id, activeReferenceYears) {
        hijriMonthKey(today, method, records, zone.id, activeReferenceYears).year
    }
    val historicalEvents: Map<LocalDate?, List<Pair<String, LocalDate?>>> = remember(
        officialPayload?.hijriYear, officialMonth?.historicalText, selectedMonth, method, records, today, zone.id, activeReferenceYears,
    ) {
        officialMonth?.let { month ->
            AnnualEventDateParser.splitEntries(month.historicalText)
                .map { title ->
                    val eventDate = AnnualEventDateParser.parseHijriDay(title)?.let { day ->
                        val thisYear = hijriDayToGregorian(currentHijriYear, selectedMonth, day, method, records, zone.id, activeReferenceYears)
                        thisYear?.takeIf { it.isAfter(today) }
                            ?: hijriDayToGregorian(currentHijriYear + 1, selectedMonth, day, method, records, zone.id, activeReferenceYears)
                    }
                    title to eventDate
                }
                .sortedWith(compareBy<Pair<String, LocalDate?>> { it.second == null }.thenBy { it.second ?: LocalDate.MAX })
                .groupBy { it.second }
        }.orEmpty()
    }
    val astronomicalEvents: Map<LocalDate?, List<Pair<String, LocalDate?>>> = remember(
        officialPayload?.hijriYear, officialMonth?.astronomicalText, selectedMonth,
    ) {
        officialMonth?.let { month ->
            AnnualEventDateParser.splitEntries(month.astronomicalText)
                .map { title -> title to AnnualEventDateParser.parseGregorianDate(title) }
                .sortedWith(compareBy<Pair<String, LocalDate?>> { it.second == null }.thenBy { it.second ?: LocalDate.MAX })
                .groupBy { it.second }
        }.orEmpty()
    }
    PageColumn(modifier) {
        Text("أحداث الشهر الهجري — ${selectedRegion.governorate}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { showMonthPicker = true }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${HIJRI_MONTHS_AR.getOrElse(selectedMonth - 1) { "شهر $selectedMonth" }} $selectedYear هـ", fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.CalendarMonth, contentDescription = "اختيار الشهر")
            }
        }
        TextButton(onClick = { selectedYear = defaultSourceYear; selectedMonth = currentMonth.month }) { Text("العودة إلى سنة المصدر الحالية") }
        if (showMonthPicker) {
            AlertDialog(
                onDismissRequest = { showMonthPicker = false },
                title = { Text("اختر الشهر الهجري") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { selectedYear-- }) { Text("سنة −") }
                            Text("$selectedYear هـ", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            TextButton(onClick = { selectedYear++ }) { Text("سنة +") }
                        }
                        Text("المحدد الآن: ${HIJRI_MONTHS_AR.getOrElse(selectedMonth - 1) { "شهر $selectedMonth" }} $selectedYear هـ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        HIJRI_MONTHS_AR.indices.chunked(3).forEach { rowIndices ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowIndices.forEach { index ->
                                    val monthNumber = index + 1
                                    val monthName = HIJRI_MONTHS_AR[index]
                                    val selectMonth = {
                                        selectedMonth = monthNumber
                                        showMonthPicker = false
                                    }
                                    if (monthNumber == selectedMonth) {
                                        Button(onClick = selectMonth, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                                            Text(monthName, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        OutlinedButton(onClick = selectMonth, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                                            Text(monthName, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showMonthPicker = false }) { Text("إغلاق") } },
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    EventSectionHeading("التوقع الفلكي")
                    Text("لا يثبت بداية الشهر شرعاً", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (sourceRecord != null) item { ForecastRow(sourceRecord) }
            else item {
                Text("لا يوجد توقع محفوظ لهذا الشهر ضمن المصادر الحالية. تُضاف التوقعات عندما تنشر الجهة ملف السنة.", style = MaterialTheme.typography.bodyMedium)
            }
            item { EventSectionHeading("الوقائع التاريخية") }
            if (officialPayload != null && officialMonth != null) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            historicalEvents.forEach { (eventDate, eventsForDate) ->
                                EventDaySeparator(eventDate)
                                eventsForDate.forEachIndexed { index, (title, _) ->
                                    val key = "event-official-${officialPayload.hijriYear}-$selectedMonth-history-${title.hashCode()}"
                                    val saved = savedReminders[key]
                                    ReminderEventRow(title, saved) {
                                        reminderTarget = createReminderDialogTarget(key, title, eventDate, saved, today, zone.id)
                                    }
                                    if (index < eventsForDate.lastIndex) HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            } else {
                item { Text("لا تتوفر بيانات تاريخية مستوردة لهذا الشهر.", style = MaterialTheme.typography.bodyMedium) }
            }
            item { EventSectionHeading("الحوادث الفلكية") }
            if (officialPayload != null && officialMonth != null && officialPayload.hijriYear == selectedYear) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            astronomicalEvents.forEach { (eventDate, eventsForDate) ->
                                EventDaySeparator(eventDate)
                                eventsForDate.forEachIndexed { index, (title, _) ->
                                    val key = "event-official-${officialPayload.hijriYear}-$selectedMonth-astronomy-${title.hashCode()}"
                                    val saved = savedReminders[key]
                                    ReminderEventRow(title, saved) {
                                        reminderTarget = createReminderDialogTarget(key, title, eventDate, saved, today, zone.id)
                                    }
                                    if (index < eventsForDate.lastIndex) HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            } else if (officialPayload != null && officialMonth != null) {
                item {
                    Text("الحوادث الفلكية المعروضة تخص سنة ${officialPayload.hijriYear} هـ.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                item { Text("لا توجد بيانات فلكية موثقة لهذا الشهر حالياً.", style = MaterialTheme.typography.bodyMedium) }
            }
            item { Spacer(Modifier.height(6.dp)); EventSectionHeading("أحداثي في هذا الشهر") }
            if (monthEvents.isEmpty()) item { Text("لا توجد أحداث شخصية مسجلة لهذا الشهر.", style = MaterialTheme.typography.bodyMedium) }
            personalEventsByDate.forEach { (eventDate, eventsForDate) ->
                item(key = "personal-day-${eventDate ?: "undated"}") { EventDaySeparator(eventDate) }
                items(eventsForDate, key = { it.first.id }) { (event, eventDate) ->
                    val eventTitle = event.title
                    val key = "event-user-${event.id}"
                    val saved = savedReminders[key]
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(event.title, fontWeight = FontWeight.Bold)
                            Text("${eventDate ?: event.eventDate}${if (event.isSeasonal) " · موسمي" else " · غير موسمي"}")
                            if (event.description.isNotBlank()) Text(event.description, style = MaterialTheme.typography.bodySmall)
                            ReminderEventRow(eventTitle, saved) {
                                reminderTarget = createReminderDialogTarget(key, eventTitle, eventDate, saved, today, zone.id)
                            }
                        }
                    }
                }
            }
        }
    }
    reminderTarget?.let { target ->
        androidx.compose.runtime.key(target.key) {
            var selectedReminderDate by remember { mutableStateOf(target.reminderDate) }
            var calendarMonth by remember { mutableStateOf(YearMonth.from(target.reminderDate)) }
            val timeState = rememberTimePickerState(
                initialHour = target.reminderTime.hour,
                initialMinute = target.reminderTime.minute,
                is24Hour = true,
            )
            val triggerAtEpochMillis = selectedReminderDate.atTime(timeState.hour, timeState.minute)
                .atZone(zone).toInstant().toEpochMilli()
            val canSaveReminder = !selectedReminderDate.isBefore(today) &&
                (target.date == null || (!target.date.isBefore(today) && !selectedReminderDate.isAfter(target.date))) &&
                triggerAtEpochMillis > System.currentTimeMillis()
            val firstDay = calendarMonth.atDay(1)
            val calendarLeadingBlanks = (firstDay.dayOfWeek.value + 1) % 7
            val daysInMonth = calendarMonth.lengthOfMonth()
            val calendarCellCount = ((calendarLeadingBlanks + daysInMonth + 6) / 7) * 7
            AlertDialog(
                onDismissRequest = { reminderTarget = null },
                title = { Text(if (target.isSaved) "تعديل تذكير الحدث" else "تذكير اختياري بالحدث") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(target.title, fontWeight = FontWeight.SemiBold)
                        target.date?.let { Text("موعد الحدث: $it", style = MaterialTheme.typography.bodySmall) }
                            ?: Text("لم يحدد المصدر تاريخاً دقيقاً؛ اختر يوم وصول التذكير.", style = MaterialTheme.typography.bodySmall)
                        Text("اختر يوم التنبيه من التقويم والوقت هنا. التوقيت المحلي لمحافظة ${selectedRegion.governorate}.", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { calendarMonth = calendarMonth.minusMonths(1) }) { Text("‹ السابق") }
                            Text(calendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("ar"))), fontWeight = FontWeight.Bold)
                            TextButton(onClick = { calendarMonth = calendarMonth.plusMonths(1) }) { Text("التالي ›") }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            listOf("س", "ح", "ن", "ث", "ر", "خ", "ج").forEach { day ->
                                Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        (0 until calendarCellCount step 7).forEach { weekStart ->
                            Row(Modifier.fillMaxWidth()) {
                                (weekStart until weekStart + 7).forEach { cell ->
                                    val day = cell - calendarLeadingBlanks + 1
                                    if (day in 1..daysInMonth) {
                                        val date = calendarMonth.atDay(day)
                                        val isAllowed = !date.isBefore(today) && (target.date == null || !date.isAfter(target.date))
                                        val isSelected = date == selectedReminderDate
                                        Box(
                                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                        isAllowed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                                                        else -> Color.Transparent
                                                    },
                                                    CircleShape,
                                                )
                                                .clickable(enabled = isAllowed) { selectedReminderDate = date },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                day.toString(),
                                                color = if (isAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .4f),
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            )
                                        }
                                    } else Spacer(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                        Text("يوم التنبيه: $selectedReminderDate", style = MaterialTheme.typography.labelMedium)
                        HorizontalDivider()
                        Text("وقت التنبيه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = timeState) }
                        if (triggerAtEpochMillis <= System.currentTimeMillis()) {
                            Text("اختر وقتاً لم يمر بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                confirmButton = { TextButton(enabled = canSaveReminder, onClick = {
                    onEventReminder(target.key, target.title, target.date, triggerAtEpochMillis)
                    reminderTarget = null
                }) { Text(if (target.isSaved) "حفظ التعديل" else "حفظ التذكير") } },
                dismissButton = {
                    Row {
                        if (target.isSaved) TextButton(onClick = {
                            onEventReminder(target.key, target.title, target.date, null)
                            reminderTarget = null
                        }) { Text("إيقاف التنبيه") }
                        TextButton(onClick = { reminderTarget = null }) { Text("إلغاء") }
                    }
                },
            )
        }
    }
}

@Composable
private fun EventDaySeparator(date: LocalDate?) {
    val label = date?.format(DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy", Locale.forLanguageTag("ar")))
        ?: "تاريخ غير محدد"
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EventSectionHeading(title: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.tertiary.copy(alpha = .45f))
    }
}

@Composable
private fun ReminderEventRow(
    title: String,
    saved: ReminderEntity?,
    onClick: () -> Unit,
) {
    val enabled = saved != null
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        IconButton(onClick = onClick) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = if (enabled) "تعديل أو إيقاف تنبيه الحدث" else "تحديد يوم ووقت تنبيه الحدث",
                tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddEventDialog(onDismiss: () -> Unit, onSave: (String, String, LocalDate, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var seasonal by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة حدث") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("العنوان") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("التاريخ الميلادي YYYY-MM-DD") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("تفاصيل (اختياري)") })
                Row(verticalAlignment = Alignment.CenterVertically) { Switch(seasonal, { seasonal = it }); Text("حدث موسمي", modifier = Modifier.padding(start = 8.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = { runCatching { LocalDate.parse(date) }.getOrNull()?.let { parsed -> if (title.isNotBlank()) onSave(title.trim(), description.trim(), parsed, seasonal) } }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
private fun SourcesScreen(
    records: List<HilalRecord>,
    archives: List<org.hilalcalendar.app.data.SourceArchiveEntity>,
    officialEventSets: List<org.hilalcalendar.app.data.OfficialEventSetEntity>,
    pending: List<org.hilalcalendar.app.data.PendingImportSummary>,
    pendingOfficial: List<org.hilalcalendar.app.data.PendingOfficialEventSetEntity>,
    onToggleReference: (Int, Boolean) -> Unit,
    onReviewPending: (String) -> Unit,
    onRejectPending: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onReviewOfficial: (Int) -> Unit,
    onRejectOfficial: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recordCountsByYear = remember(records) { records.groupingBy { it.hijriYear }.eachCount() }
    PageColumn(modifier) {
        Text("مصادر مواقيت الأهلة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("مصادر التوقعات السنوية لأفق النجف الأشرف.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            if (pending.isNotEmpty()) {
                item { Text("تحديثات بانتظار قرارك", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) }
                items(pending, key = { it.id }) { item ->
                    Card {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("${item.recordCount} سجل — ${item.sourceUrl}", maxLines = 2)
                            Text("لم يُطبّق تلقائياً", style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = { onReviewPending(item.id) }) { Text("مراجعة") }
                                TextButton(onClick = { onRejectPending(item.id) }) { Text("رفض") }
                            }
                        }
                    }
                }
            }
            if (pendingOfficial.isNotEmpty()) {
                item { Text("تقويم رسمي بانتظار المراجعة", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary) }
                items(pendingOfficial, key = { "official-${it.sourceYear}" }) { item ->
                    Card {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("إصدار ${item.sourceYear} هـ", fontWeight = FontWeight.Bold)
                            Text(if (item.status == "PENDING_REVIEW") "استُخرجت بيانات 12 شهراً ولم تُطبّق بعد." else item.errorMessage.ifBlank { "فشل التحقق أو استخراج PDF؛ بقي الإصدار المعتمد كما هو." }, style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = { onReviewOfficial(item.sourceYear) }) { Text(if (item.payloadJson.isBlank()) "التفاصيل" else "مراجعة البيانات") }
                                if (item.sourcePdfUrl.isNotBlank()) TextButton(onClick = { onOpenUrl(item.sourcePdfUrl) }) { Text("فتح PDF") }
                                TextButton(onClick = { onRejectOfficial(item.sourceYear) }) { Text("إزالة") }
                            }
                        }
                    }
                }
            }
            items(archives, key = { it.hijriYear }) { archive ->
                val yearRecordCount = recordCountsByYear[archive.hijriYear] ?: 0
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(archive.title, fontWeight = FontWeight.Bold)
                        Text("$yearRecordCount توقعاً شهرياً · PDF سنوي · أفق النجف", style = MaterialTheme.typography.bodySmall)
                        Text("التواريخ توقعات فلكية، وليست إثباتاً شرعياً.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onOpenUrl(archive.pageUrl) }) { Text("صفحة المصدر") }
                            TextButton(onClick = { onOpenUrl(archive.pdfUrl) }) { Text("ملف PDF") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(archive.referenceLocked, { onToggleReference(archive.hijriYear, it) })
                            Text(if (archive.referenceLocked) "مرجعية ومحمية من الاستبدال" else "اعتمادها سنة مرجعية")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    method: String,
    remindersEnabled: Boolean,
    leadMinutes: Int,
    regionCode: String,
    onMethod: (String) -> Unit,
    onReminders: (Boolean, Int) -> Unit,
    onRegion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var methodExpanded by remember { mutableStateOf(false) }
    var leadExpanded by remember { mutableStateOf(false) }
    var showRegionPicker by rememberSaveable { mutableStateOf(false) }
    var regionSearch by rememberSaveable { mutableStateOf("") }
    val selectedRegion = IraqRegionCatalog.find(regionCode)
    val regionOptions = remember(regionSearch) { IraqRegionCatalog.search(regionSearch) }
    val methods = listOf("CIVIL_TABULAR" to "التقويم المدني (الأساسي)", "UMM_AL_QURA" to "أم القرى (اختياري)", "VERIFIED_FILE" to "الملف السنوي المرجعي (اختياري)")
    val leads = listOf(0 to "وقت الحدث", 60 to "ساعة", 180 to "3 ساعات", 1440 to "يوم", 10080 to "أسبوع")
    PageColumn(modifier.verticalScroll(rememberScrollState())) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("إعدادات المحافظة والتقويم والتنبيهات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("المنطقة والمحافظة — العراق", fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = { regionSearch = ""; showRegionPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(selectedRegion?.label ?: "اختر محافظة عراقية") }
                Text(
                    selectedRegion?.let { "المحافظة المحددة: ${it.governorate} — مركزها ${it.center}." }
                        ?: "لم تُحدد محافظة بعد. اختر من محافظات العراق أو ابحث باسم المحافظة أو مركزها.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("كل الخيارات عراقية فقط. تُحسب مواعيد التنبيه من إحداثيات مركز المحافظة المختارة، بالتوقيت المحلي للعراق؛ لا حاجة إلى GPS أو إذن الموقع.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("محرك التقويم", fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton(onClick = { methodExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text(methods.firstOrNull { it.first == method }?.second ?: methods[0].second) }
                    DropdownMenu(methodExpanded, { methodExpanded = false }) {
                        methods.forEach { option -> DropdownMenuItem(text = { Text(option.second) }, onClick = { onMethod(option.first); methodExpanded = false }) }
                    }
                }
                Text("التقويم المدني هو الاختيار الأساسي. يمكنك اختيار أم القرى أو الملف السنوي من هنا؛ تواريخ الملف توقعات ولا تثبت بداية الشهر شرعاً.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, null)
                    Text("التنبيهات", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    Switch(remindersEnabled, { onReminders(it, leadMinutes) })
                }
                Box {
                    OutlinedButton(onClick = { leadExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text("قبل الموعد: ${leads.firstOrNull { it.first == leadMinutes }?.second ?: "$leadMinutes دقيقة"}") }
                    DropdownMenu(leadExpanded, { leadExpanded = false }) {
                        leads.forEach { option -> DropdownMenuItem(text = { Text(option.second) }, onClick = { onReminders(remindersEnabled, option.first); leadExpanded = false }) }
                    }
                }
                Text("تنبيه محلي قبل غروب الشمس التقريبي لمركز المحافظة المختارة. الحساب تقريبي ولا يحسب إمكان رؤية الهلال. قد يؤخر وضع توفير الطاقة التنبيه؛ ويمكن تأجيله 10 دقائق.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        Spacer(Modifier.height(10.dp))
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("الخصوصية والوقت المحلي", fontWeight = FontWeight.Bold)
                Text("تُخزّن السجلات محلياً في قاعدة SQLCipher، ومفتاحها مغلّف بمفتاح Android Keystore. لا تتضمن النسخة الاحتياطية المفتاح.", style = MaterialTheme.typography.bodySmall)
                Text("المنطقة الزمنية المستخدمة لمحافظات العراق: Asia/Baghdad.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showRegionPicker) AlertDialog(
        onDismissRequest = { showRegionPicker = false },
        title = { Text("اختيار محافظة عراقية") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = regionSearch,
                    onValueChange = { regionSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("ابحث عن محافظة أو مدينة عراقية") },
                    placeholder = { Text("مثال: النجف، الموصل، البصرة") },
                    singleLine = true,
                )
                Text("تظهر محافظات ومدن العراق فقط؛ الاختيار يدوي ولا يحتاج GPS.", style = MaterialTheme.typography.bodySmall)
                if (regionOptions.isEmpty()) {
                    Text("لم نعثر على نتيجة عراقية. جرّب اسم المحافظة أو مركزها.")
                } else {
                    LazyColumn(Modifier.fillMaxWidth().height(300.dp)) {
                        items(regionOptions, key = { it.code }) { option ->
                            TextButton(
                                onClick = {
                                    onRegion(option.code)
                                    showRegionPicker = false
                                    regionSearch = ""
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(option.label, fontWeight = FontWeight.SemiBold)
                                    Text("العراق · ${option.code}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showRegionPicker = false }) { Text("إغلاق") } },
    )
}


@Composable
private fun FirstRunWizard(
    initialTheme: String,
    initialRegionCode: String,
    initialRemindersEnabled: Boolean,
    initialLeadMinutes: Int,
    onFinish: (OnboardingChoice) -> Unit,
) {
    var step by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var selectedTheme by rememberSaveable(initialTheme) { mutableStateOf(initialTheme) }
    var selectedRegionCode by rememberSaveable(initialRegionCode) { mutableStateOf(initialRegionCode) }
    var remindersEnabled by rememberSaveable(initialRemindersEnabled) { mutableStateOf(initialRemindersEnabled) }
    var leadMinutes by rememberSaveable(initialLeadMinutes) { androidx.compose.runtime.mutableIntStateOf(initialLeadMinutes) }
    var regionQuery by rememberSaveable { mutableStateOf("") }
    var leadExpanded by remember { mutableStateOf(false) }
    val regionOptions = remember(regionQuery) { IraqRegionCatalog.search(regionQuery) }
    val selectedRegion = IraqRegionCatalog.find(selectedRegionCode)
    val stepTitles = listOf("الترحيب", "المظهر", "المحافظة", "التنبيهات")
    val themeOptions = listOf(
        Triple("SYSTEM", "حسب إعداد الجهاز", "يتبع الوضع الفاتح أو الداكن في هاتفك"),
        Triple("LIGHT", "فاتح", "ألوان فاتحة وواضحة"),
        Triple("DARK", "داكن", "ألوان مريحة في الإضاءة المنخفضة"),
    )
    val leadOptions = listOf(0 to "وقت الموعد", 60 to "قبل الموعد بساعة", 180 to "قبل الموعد بثلاث ساعات", 1440 to "قبل الموعد بيوم")

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.92f).heightIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        Text("${step + 1} من 4 — ${stepTitles[step]}", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            stepTitles.indices.forEach { index ->
                Box(
                    Modifier.weight(1f).height(5.dp).background(
                        if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(50),
                    ),
                )
            }
        }
        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            val contentModifier = Modifier.fillMaxSize().padding(18.dp)
            Column(
                modifier = if (step == 2) contentModifier else contentModifier.verticalScroll(rememberScrollState()),
                verticalArrangement = if (step == 0) Arrangement.Center else Arrangement.spacedBy(12.dp),
                horizontalAlignment = if (step == 0) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                when (step) {
                    0 -> {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("مرحباً بك في تطبيق مواقيت الأهلة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text("تهيئة سريعة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("سنضبط معاً مظهر التطبيق ومحافظتك والتنبيهات. اختيار المحافظة يدوي، ولا يستخدم التطبيق GPS.")
                        Text("تستطيع تغيير هذه الخيارات لاحقاً؛ المظهر متاح من أيقونته بجانب «عن التطبيق»، وبقية الخيارات في الإعدادات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    1 -> {
                        Text("اختر المظهر", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("اختر الطريقة التي تفضّلها لعرض التطبيق.", style = MaterialTheme.typography.bodyMedium)
                        themeOptions.forEach { option ->
                            val selected = selectedTheme == option.first
                            Card(
                                Modifier.fillMaxWidth().clickable { selectedTheme = option.first },
                                colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(option.second, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        if (selected) Text("محدد", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                    }
                                    Text(option.third, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    2 -> {
                        Text("اختر محافظتك", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("المحافظات والمدن العراقية فقط؛ لا حاجة إلى GPS.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = regionQuery,
                            onValueChange = { regionQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("ابحث عن محافظة أو مدينة عراقية") },
                            placeholder = { Text("مثال: النجف، الموصل، البصرة") },
                            singleLine = true,
                        )
                        Text(selectedRegion?.let { "المختارة: ${it.governorate} — ${it.center}" } ?: "اختر محافظة للمتابعة", style = MaterialTheme.typography.labelMedium)
                        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(regionOptions, key = { it.code }) { option ->
                                TextButton(onClick = { selectedRegionCode = option.code }, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(option.label, fontWeight = if (selectedRegionCode == option.code) FontWeight.Bold else FontWeight.Normal)
                                            Text("العراق · ${option.center}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (selectedRegionCode == option.code) Text("محدد", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text("التنبيهات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("يمكنك تشغيل تنبيه محلي تقريبي لموعد تحرّي الهلال. التنبيه تذكير فقط ولا يثبت بداية الشهر شرعاً.")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("تفعيل التنبيهات", fontWeight = FontWeight.SemiBold)
                                Text("تستطيع تغيير الإعداد أو إيقافه لاحقاً.", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = remindersEnabled, onCheckedChange = { remindersEnabled = it })
                        }
                        if (remindersEnabled) {
                            Box {
                                OutlinedButton(onClick = { leadExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(leadOptions.firstOrNull { it.first == leadMinutes }?.second ?: "قبل الموعد بدقائق")
                                }
                                DropdownMenu(leadExpanded, { leadExpanded = false }) {
                                    leadOptions.forEach { option ->
                                        DropdownMenuItem(text = { Text(option.second) }, onClick = { leadMinutes = option.first; leadExpanded = false })
                                    }
                                }
                            }
                            Text("إذا فعّلتها سيطلب Android إذن الإشعارات عند الإكمال؛ إن رفضت الإذن سيكتمل الإعداد مع إيقاف التنبيهات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) {
                OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) { Text("السابق") }
            }
            Button(
                onClick = {
                    if (step < 3) step++
                    else onFinish(OnboardingChoice(selectedTheme, selectedRegionCode, remindersEnabled, leadMinutes))
                },
                enabled = step != 2 || selectedRegionCode.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) { Text(if (step == 3) "إنهاء وبدء الاستخدام" else "التالي") }
        }
        }
    }
}
