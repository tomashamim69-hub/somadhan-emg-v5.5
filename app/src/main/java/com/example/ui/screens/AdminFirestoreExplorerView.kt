@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.entity.AdditionalChargeEntity
import com.example.data.entity.AdminAuditLogEntity
import com.example.data.entity.BidEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.EscrowEntity
import com.example.data.entity.FaqEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.RatingEntity
import com.example.data.entity.ReputationEventEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.repository.FirebaseSyncManager
import com.example.data.repository.FirestoreAdminMetrics
import com.example.ui.components.FirebaseConfigDialog
import com.example.ui.components.RealtimeLocationBar
import com.example.ui.components.ReputationBadge
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.navigation.Screen
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanErrorLight
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.theme.SomadhanYellowVerified
import com.example.ui.theme.SomadhanYellowVerifiedBg
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.CsvExportUtil
import com.example.util.CsvImportUtil
import com.example.util.CsvParsedResult
import com.example.util.CsvImportSummary
import com.example.util.DistanceUtil
import com.example.util.FileAttachmentUtil
import com.example.util.Formatters
import com.example.util.FIRESTORE_COLLECTIONS
import com.example.util.COLLECTION_BANG_NAMES
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.text.SimpleDateFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminFirestoreExplorerView(
    viewModel: SomadhanViewModel,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedCollection by remember { mutableStateOf("users") }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var firstPageDocs by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var subsequentDocs by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var lastVisibleDoc by remember { mutableStateOf<DocumentSnapshot?>(null) }

    val rawDocuments = remember(firstPageDocs, subsequentDocs) {
        val combined = firstPageDocs + subsequentDocs
        combined.distinctBy { it["__docId"]?.toString() ?: it.hashCode().toString() }
    }

    fun loadNextFirestorePage() {
        if (isLoadingMore || !hasMore || lastVisibleDoc == null) return
        isLoadingMore = true
        coroutineScope.launch {
            try {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                if (app != null) {
                    val db = FirebaseFirestore.getInstance(app)
                    val snapshot = db.collection(selectedCollection)
                        .startAfter(lastVisibleDoc!!)
                        .limit(10)
                        .get()
                        .await()

                    if (!snapshot.isEmpty) {
                        val newDocs = snapshot.documents.map { doc ->
                            val data = doc.data?.toMutableMap() ?: mutableMapOf<String, Any?>()
                            data["__docId"] = doc.id
                            data.toMap()
                        }
                        subsequentDocs = subsequentDocs + newDocs
                        lastVisibleDoc = snapshot.documents.lastOrNull()
                        hasMore = snapshot.documents.size == 10
                    } else {
                        hasMore = false
                    }
                }
            } catch (e: Exception) {
                viewModel.showToast("আরও ডাটা লোড করতে ত্রুটি: ${e.localizedMessage}")
            } finally {
                isLoadingMore = false
            }
        }
    }

    // Factory Reset / Danger Zone states
    var showFactoryResetDialog by remember { mutableStateOf(false) }
    var factoryResetConfirmText by remember { mutableStateOf("") }
    var isFactoryResetting by remember { mutableStateOf(false) }

    // Compute Dynamic Columns from Union of Keys
    val dynamicColumns = remember(rawDocuments) {
        val allKeys = mutableSetOf<String>()
        rawDocuments.forEach { doc ->
            allKeys.addAll(doc.keys)
        }
        allKeys.remove("__docId")
        val sortedOtherKeys = allKeys.sorted()
        listOf("__docId") + sortedOtherKeys
    }

    // Dialog States
    var editingCellInfo by remember { mutableStateOf<EditingCellInfo?>(null) }
    var editingJsonInfo by remember { mutableStateOf<EditingJsonInfo?>(null) }
    var docToDelete by remember { mutableStateOf<String?>(null) }
    var showNewDocDialog by remember { mutableStateOf(false) }
    var showFirebaseConfigDialog by remember { mutableStateOf(false) }
    var isExportingCsv by remember { mutableStateOf(false) }
    var isExportingAllCsv by remember { mutableStateOf(false) }
    var exportAllProgressText by remember { mutableStateOf("") }
    var exportSuccessDialogInfo by remember { mutableStateOf<String?>(null) }

    // CSV Import States
    var isImportingCsv by remember { mutableStateOf(false) }
    var importProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingImportData by remember { mutableStateOf<CsvParsedResult?>(null) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }
    var isSchemaMismatchWarning by remember { mutableStateOf(false) }
    var importSummaryResult by remember { mutableStateOf<CsvImportSummary?>(null) }

    // Storage Access Framework CSV Document Picker
    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    if (inputStream == null) {
                        viewModel.showToast("ফাইল খুলতে ব্যর্থ হয়েছে")
                        return@launch
                    }
                    val parsed = withContext(Dispatchers.IO) {
                        inputStream.use { CsvImportUtil.parseCsv(it) }
                    }

                    if (parsed.rows.isEmpty() || parsed.headers.isEmpty()) {
                        viewModel.showToast("CSV ফাইলে কোনো ডেটা পাওয়া যায়নি বা ফাইলটি খালি")
                        return@launch
                    }

                    // Check schema mismatch
                    val nonDocIdHeaders = parsed.headers.filter { it != "__docId" }
                    val currentFields = dynamicColumns.filter { it != "__docId" }

                    // Mismatch occurs if current collection already has fields and very few/none match
                    val overlap = nonDocIdHeaders.intersect(currentFields.toSet())
                    val mismatch = currentFields.isNotEmpty() && (overlap.isEmpty() || (overlap.size < (nonDocIdHeaders.size / 2).coerceAtLeast(1)))

                    pendingImportData = parsed
                    isSchemaMismatchWarning = mismatch
                    showImportConfirmDialog = true
                } catch (e: Exception) {
                    viewModel.showToast("CSV পার্সিং ত্রুটি: ${e.localizedMessage}")
                }
            }
        }
    }

    // Real-time Firestore Snapshot Listener (Initial 10 Documents)
    DisposableEffect(selectedCollection, refreshTrigger) {
        isLoading = true
        errorMessage = null
        firstPageDocs = emptyList()
        subsequentDocs = emptyList()
        lastVisibleDoc = null
        hasMore = true
        var registration: ListenerRegistration? = null

        try {
            val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
            if (app != null) {
                val db = FirebaseFirestore.getInstance(app)
                registration = db.collection(selectedCollection)
                    .limit(10)
                    .addSnapshotListener { snapshot, error ->
                        isLoading = false
                        if (error != null) {
                            errorMessage = error.localizedMessage ?: "Firestore লোড ত্রুটি"
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val docs = snapshot.documents.map { doc ->
                                val data = doc.data?.toMutableMap() ?: mutableMapOf<String, Any?>()
                                data["__docId"] = doc.id
                                data.toMap()
                            }
                            firstPageDocs = docs
                            if (subsequentDocs.isEmpty()) {
                                lastVisibleDoc = snapshot.documents.lastOrNull()
                                hasMore = snapshot.documents.size == 10
                            }
                            errorMessage = null
                        }
                    }
            } else {
                isLoading = false
                errorMessage = "Firebase ইনিশিয়ালাইজ করা নেই"
            }
        } catch (e: Exception) {
            isLoading = false
            errorMessage = e.localizedMessage ?: "অপ্রত্যাশিত ত্রুটি"
        }

        onDispose {
            registration?.remove()
        }
    }

    // Client-side Filtered Documents
    val filteredDocuments = remember(rawDocuments, searchQuery) {
        if (searchQuery.isBlank()) {
            rawDocuments
        } else {
            val q = searchQuery.trim().lowercase()
            rawDocuments.filter { doc ->
                doc.values.any { value ->
                    value?.toString()?.lowercase()?.contains(q) == true
                }
            }
        }
    }

    // Main Layout
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SomadhanBg)
            .padding(16.dp)
    ) {
        // Top Header Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SomadhanBorder, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(SomadhanOrange.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = SomadhanOrange,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Firestore ডাটা এক্সপ্লোরার",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = SomadhanTextPrimary
                            )
                            Text(
                                text = "ক্লাউড ফায়ারস্টোর কালেকশন ব্রাউজার ও সিএসভি এক্সপোর্টার",
                                fontSize = 12.sp,
                                color = SomadhanTextSecondary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showFirebaseConfigDialog = true },
                            modifier = Modifier.testTag("firestore_explorer_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Firebase সেটিংস",
                                tint = SomadhanOrange
                            )
                        }
                        // Reload/Refresh Button
                        IconButton(
                            onClick = {
                                refreshTrigger++
                                viewModel.triggerCloudSync()
                            },
                            modifier = Modifier.testTag("firestore_explorer_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "রিফ্রেশ",
                                tint = SomadhanOrange
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Buttons Row: + New Doc, Export CSV, Export All Collections
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showNewDocDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("firestore_explorer_add_doc_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("+ নতুন Document", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    // Import CSV Button (Storage Access Framework)
                    Button(
                        onClick = {
                            if (isImportingCsv || isExportingCsv || isExportingAllCsv) return@Button
                            csvPickerLauncher.launch(
                                arrayOf(
                                    "text/comma-separated-values",
                                    "text/csv",
                                    "application/csv",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        enabled = !isImportingCsv && !isExportingCsv && !isExportingAllCsv,
                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanInfo),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("firestore_explorer_import_csv_button")
                    ) {
                        if (isImportingCsv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ইমপোর্ট হচ্ছে...", fontSize = 13.sp, color = Color.White)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ইমপোর্ট CSV", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            if (isExportingCsv || isExportingAllCsv) return@Button
                            isExportingCsv = true
                            coroutineScope.launch {
                                val success = exportSingleCollectionToCsv(
                                    context = context,
                                    collectionName = selectedCollection,
                                    viewModel = viewModel
                                )
                                isExportingCsv = false
                                if (success != null) {
                                    exportSuccessDialogInfo = "সফলভাবে $selectedCollection কালেকশন ডাউনলোড ফোল্ডারে এক্সপোর্ট হয়েছে:\n$success"
                                }
                            }
                        },
                        enabled = !isExportingCsv && !isExportingAllCsv,
                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanSuccess),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("firestore_explorer_export_current_csv_button")
                    ) {
                        if (isExportingCsv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("এক্সপোর্ট হচ্ছে...", fontSize = 13.sp, color = Color.White)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("এক্সপোর্ট CSV", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (isExportingCsv || isExportingAllCsv) return@OutlinedButton
                            isExportingAllCsv = true
                            coroutineScope.launch {
                                val resultSummary = exportAllCollectionsToCsv(
                                    context = context,
                                    viewModel = viewModel,
                                    onProgress = { current, total, name ->
                                        exportAllProgressText = "($current/$total) $name কালেকশন এক্সপোর্ট হচ্ছে..."
                                    }
                                )
                                isExportingAllCsv = false
                                exportAllProgressText = ""
                                if (resultSummary.isNotBlank()) {
                                    exportSuccessDialogInfo = "১৫টি কালেকশন সফলভাবে আলাদা আলাদা CSV ফাইলে এক্সপোর্ট সম্পন্ন হয়েছে:\n\n$resultSummary"
                                }
                            }
                        },
                        enabled = !isExportingCsv && !isExportingAllCsv,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("firestore_explorer_export_all_csv_button")
                    ) {
                        if (isExportingAllCsv) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SomadhanOrange,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("সব কালেকশন প্রক্রিয়াধীন...", fontSize = 13.sp, color = SomadhanOrange)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = SomadhanOrange)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("সব Collection এক্সপোর্ট", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SomadhanOrange)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active CSV Import Real-time Progress Bar
        if (isImportingCsv && importProgress != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanInfo.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .border(1.dp, SomadhanInfo.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SomadhanInfo,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Firestore-এ CSV ইমপোর্ট প্রক্রিয়াধীন ($selectedCollection)...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanInfo
                            )
                        }
                        val progPercent = if (importProgress!!.second > 0) ((importProgress!!.first * 100) / importProgress!!.second) else 0
                        Text(
                            text = "${importProgress!!.first}/${importProgress!!.second} প্রসেস হয়েছে ($progPercent%)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SomadhanTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (importProgress!!.second > 0) importProgress!!.first.toFloat() / importProgress!!.second else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = SomadhanInfo,
                        trackColor = SomadhanInfo.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // Collection Selector Chips
        Text(
            text = "কালেকশন নির্বাচন করুন (${FIRESTORE_COLLECTIONS.size}টি):",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = SomadhanTextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            items(FIRESTORE_COLLECTIONS) { colName ->
                val isSelected = selectedCollection == colName
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (selectedCollection != colName) {
                            selectedCollection = colName
                            searchQuery = ""
                        }
                    },
                    label = {
                        Text(
                            text = COLLECTION_BANG_NAMES[colName] ?: colName,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SomadhanOrange,
                        selectedLabelColor = Color.White,
                        containerColor = SomadhanCardBg,
                        labelColor = SomadhanTextPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = if (isSelected) SomadhanOrange else SomadhanBorder
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("collection_chip_$colName")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Box & Collection Count Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("কালেকশনের যেকোনো ফিল্ড দিয়ে ফিল্টার করুন...", fontSize = 13.sp, color = SomadhanTextHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SomadhanTextSecondary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "ক্লিয়ার", tint = SomadhanTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SomadhanCardBg,
                    unfocusedContainerColor = SomadhanCardBg,
                    focusedBorderColor = SomadhanOrange,
                    unfocusedBorderColor = SomadhanBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("firestore_explorer_search_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Info Summary Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "কালেকশন: $selectedCollection | প্রদর্শিত: ${filteredDocuments.size} টি ডকুমেন্ট",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = SomadhanTextSecondary
            )
            if (hasMore) {
                TextButton(
                    onClick = { loadNextFirestorePage() },
                    modifier = Modifier.testTag("firestore_explorer_load_more_button"),
                    enabled = !isLoadingMore
                ) {
                    Text(
                        text = if (isLoadingMore) "লোড হচ্ছে..." else "+ আরও ১০টি লোড করুন",
                        fontSize = 12.sp,
                        color = SomadhanOrange,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Error message if any
        if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = SomadhanError)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ত্রুটি: $errorMessage",
                        color = SomadhanError,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Table / Data View
        if (isLoading && rawDocuments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = SomadhanOrange)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Firestore থেকে ডাটা লোড হচ্ছে...", color = SomadhanTextSecondary, fontSize = 13.sp)
                }
            }
        } else if (filteredDocuments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = SomadhanTextHint,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "খোঁজের সাথে মিল রেখে কোনো ডকুমেন্ট পাওয়া যায়নি" else "'$selectedCollection' কালেকশনে কোনো ডকুমেন্ট নেই",
                        color = SomadhanTextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            // Horizontal + Vertical Scrollable Dynamic Table
            val horizontalScrollState = rememberScrollState()

            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, SomadhanBorder, RoundedCornerShape(12.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Header Row
                        item {
                            Row(
                                modifier = Modifier
                                    .background(SomadhanOrange.copy(alpha = 0.10f))
                                    .border(1.dp, SomadhanBorder)
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Actions header
                                Box(
                                    modifier = Modifier.width(90.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "অ্যাকশন",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = SomadhanOrange
                                    )
                                }

                                dynamicColumns.forEach { colName ->
                                    val isIdCol = colName == "__docId"
                                    val colWidth = if (isIdCol) 200.dp else 170.dp
                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = if (isIdCol) "Document ID" else colName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (isIdCol) SomadhanOrange else SomadhanTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Document Rows
                        items(filteredDocuments, key = { it["__docId"]?.toString() ?: it.hashCode().toString() }) { doc ->
                            val docId = doc["__docId"]?.toString() ?: ""

                            Row(
                                modifier = Modifier
                                    .border(0.5.dp, SomadhanDivider)
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Action Buttons (Delete + Edit)
                                Row(
                                    modifier = Modifier.width(90.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Delete Document Button
                                    IconButton(
                                        onClick = { docToDelete = docId },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("delete_doc_button_$docId")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "ডকুমেন্ট মুছুন",
                                            tint = SomadhanError,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Cells for Each Dynamic Column
                                dynamicColumns.forEach { colName ->
                                    val isIdCol = colName == "__docId"
                                    val colWidth = if (isIdCol) 200.dp else 170.dp
                                    val cellValue = doc[colName]
                                    val isPasswordField = isFieldPassword(colName)

                                    Box(
                                        modifier = Modifier
                                            .width(colWidth)
                                            .padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (isIdCol) {
                                            // Document ID Cell (Read-only + Copy Button)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(SomadhanOrangeLight.copy(alpha = 0.5f))
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = docId,
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Medium,
                                                    color = SomadhanOrange,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("docId", docId))
                                                        viewModel.showToast("Document ID কপি করা হয়েছে: $docId")
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.ContentCopy,
                                                        contentDescription = "কপি করুন",
                                                        tint = SomadhanOrange,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        } else if (isPasswordField) {
                                            // Password Field: Masked as •••••••• (non-editable for security)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.LightGray.copy(alpha = 0.25f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Lock,
                                                    contentDescription = "সুরক্ষিত",
                                                    tint = SomadhanTextSecondary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "••••••••",
                                                    fontSize = 11.sp,
                                                    color = SomadhanTextSecondary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else {
                                            // Normal Field: Render and Allow Editing
                                            RenderFieldCell(
                                                fieldName = colName,
                                                value = cellValue,
                                                onEditScalar = {
                                                    editingCellInfo = EditingCellInfo(
                                                        docId = docId,
                                                        fieldName = colName,
                                                        currentValue = cellValue,
                                                        collectionName = selectedCollection
                                                    )
                                                },
                                                onEditJson = {
                                                    editingJsonInfo = EditingJsonInfo(
                                                        docId = docId,
                                                        fieldName = colName,
                                                        currentValue = cellValue,
                                                        collectionName = selectedCollection
                                                    )
                                                },
                                                onToggleBoolean = { currentBool ->
                                                    updateFirestoreField(
                                                        collectionName = selectedCollection,
                                                        docId = docId,
                                                        fieldName = colName,
                                                        newValue = !currentBool,
                                                        viewModel = viewModel
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Load More Button inside Table
                        if (hasMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Button(
                                        onClick = { loadNextFirestorePage() },
                                        enabled = !isLoadingMore,
                                        colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("firestore_explorer_table_load_more_button")
                                    ) {
                                        if (isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("লোড হচ্ছে...", fontSize = 13.sp, color = Color.White)
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "আরও ১০টি ডকুমেন্ট দেখুন",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Danger Zone Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, SomadhanError.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .testTag("admin_danger_zone_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(SomadhanError.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Danger Zone",
                            tint = SomadhanError,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "⚠️ Danger Zone",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SomadhanError
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "সম্পূর্ণ অ্যাপ ডাটা মুছে ফেলতে এবং ফ্যাক্টরি রিসেট করতে এই অপশনটি ব্যবহার করুন।",
                            fontSize = 11.sp,
                            color = SomadhanTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        factoryResetConfirmText = ""
                        showFactoryResetDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanError),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("factory_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "সম্পূর্ণ অ্যাপ ডাটা মুছে ফেলুন (Factory Reset)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    // ----------------- DIALOGS -----------------

    // 1. Single Field Scalar Cell Edit Dialog
    if (editingCellInfo != null) {
        val info = editingCellInfo!!
        EditScalarFieldDialog(
            info = info,
            onDismiss = { editingCellInfo = null },
            onSave = { updatedValue ->
                updateFirestoreField(
                    collectionName = info.collectionName,
                    docId = info.docId,
                    fieldName = info.fieldName,
                    newValue = updatedValue,
                    viewModel = viewModel
                )
                editingCellInfo = null
            }
        )
    }

    // 2. JSON Editor Dialog (for Map & Array fields)
    if (editingJsonInfo != null) {
        val jsonInfo = editingJsonInfo!!
        EditJsonFieldDialog(
            info = jsonInfo,
            onDismiss = { editingJsonInfo = null },
            onSave = { parsedObjectOrArray ->
                updateFirestoreField(
                    collectionName = jsonInfo.collectionName,
                    docId = jsonInfo.docId,
                    fieldName = jsonInfo.fieldName,
                    newValue = parsedObjectOrArray,
                    viewModel = viewModel
                )
                editingJsonInfo = null
            }
        )
    }

    // 3. Delete Document Confirmation Dialog
    if (docToDelete != null) {
        val targetDocId = docToDelete!!
        AlertDialog(
            onDismissRequest = { docToDelete = null },
            icon = {
                Icon(Icons.Default.Delete, contentDescription = null, tint = SomadhanError, modifier = Modifier.size(32.dp))
            },
            title = {
                Text(
                    text = "ডকুমেন্ট মুছে ফেলার নিশ্চিতকরণ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "আপনি কি নিশ্চিত যে '$selectedCollection' কালেকশন থেকে নিচের ডকুমেন্টটি স্থায়ীভাবে মুছে ফেলতে চান?",
                        fontSize = 13.sp,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Document ID: $targetDocId",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanError
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteFirestoreDocument(
                            collectionName = selectedCollection,
                            docId = targetDocId,
                            viewModel = viewModel
                        )
                        docToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanError),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("confirm_delete_doc_button")
                ) {
                    Text("মুছে ফেলুন", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { docToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_doc_button")
                ) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 4. + New Document Creation Dialog
    if (showFirebaseConfigDialog) {
        FirebaseConfigDialog(
            viewModel = viewModel,
            onDismiss = { showFirebaseConfigDialog = false }
        )
    }

    if (showNewDocDialog) {
        NewDocumentDialog(
            collectionName = selectedCollection,
            existingColumns = dynamicColumns.filter { it != "__docId" },
            onDismiss = { showNewDocDialog = false },
            onSave = { customDocId, dataMap ->
                createNewFirestoreDocument(
                    collectionName = selectedCollection,
                    customDocId = customDocId,
                    dataMap = dataMap,
                    viewModel = viewModel
                )
                showNewDocDialog = false
            }
        )
    }

    // 5. CSV Export Success Dialog
    if (exportSuccessDialogInfo != null) {
        AlertDialog(
            onDismissRequest = { exportSuccessDialogInfo = null },
            icon = {
                Icon(Icons.Default.Download, contentDescription = null, tint = SomadhanSuccess, modifier = Modifier.size(32.dp))
            },
            title = {
                Text(
                    text = "CSV এক্সপোর্ট সফল ✅",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Text(
                    text = exportSuccessDialogInfo!!,
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { exportSuccessDialogInfo = null },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanSuccess),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("ঠিক আছে", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 6. CSV Pre-Import & Schema Warning Dialog
    if (showImportConfirmDialog && pendingImportData != null) {
        val data = pendingImportData!!
        AlertDialog(
            onDismissRequest = {
                showImportConfirmDialog = false
                pendingImportData = null
            },
            icon = {
                Icon(
                    imageVector = if (isSchemaMismatchWarning) Icons.Default.Warning else Icons.Default.Download,
                    contentDescription = null,
                    tint = if (isSchemaMismatchWarning) SomadhanError else SomadhanInfo,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (isSchemaMismatchWarning) "সতর্কতা: স্কিমা অমিল শনাক্ত হয়েছে!" else "CSV ইমপোর্ট নিশ্চিতকরণ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = if (isSchemaMismatchWarning) SomadhanError else SomadhanTextPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    if (isSchemaMismatchWarning) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "⚠️ সতর্কতা: আপলোড করা CSV ফাইলের কলামগুলো '$selectedCollection' কালেকশনের প্রচলিত স্কিমার সাথে মিলছে না! ভুলবশত অন্য কালেকশনের ফাইল আপলোড হয়ে থাকলে নিশ্চিত হয়ে নিন।",
                                fontSize = 12.sp,
                                color = SomadhanError,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "টার্গেট কালেকশন: $selectedCollection (${COLLECTION_BANG_NAMES[selectedCollection] ?: selectedCollection})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )
                    Text(
                        text = "মোট সনাক্তকৃত ডেটা রো: ${data.rows.size} টি",
                        fontSize = 13.sp,
                        color = SomadhanTextSecondary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "ফাইলের হেডার কলামসমূহ (${data.headers.size} টি):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SomadhanTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        data.headers.forEach { header ->
                            val isId = header == "__docId"
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isId) SomadhanOrange.copy(alpha = 0.15f) else SomadhanCardBg,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isId) SomadhanOrange else SomadhanBorder)
                            ) {
                                Text(
                                    text = header,
                                    fontSize = 11.sp,
                                    fontWeight = if (isId) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isId) SomadhanOrange else SomadhanTextPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = SomadhanBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 ডুপ্লিকেট পলিসি: হুবহু একই মানের ডকুমেন্ট স্বয়ংক্রিয়ভাবে স্কিপ হবে। __docId মিলে গেলে আপডেট (merge) হবে, অন্যথায় নতুন তৈরি হবে।",
                            fontSize = 11.sp,
                            color = SomadhanTextSecondary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toImport = pendingImportData!!
                        showImportConfirmDialog = false
                        isImportingCsv = true
                        importProgress = Pair(0, toImport.rows.size)
                        coroutineScope.launch {
                            val summary = executeCsvImport(
                                collectionName = selectedCollection,
                                parsedData = toImport,
                                viewModel = viewModel,
                                onProgress = { current, total ->
                                    importProgress = Pair(current, total)
                                }
                            )
                            isImportingCsv = false
                            pendingImportData = null
                            importSummaryResult = summary
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isSchemaMismatchWarning) SomadhanError else SomadhanInfo),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("confirm_import_csv_button")
                ) {
                    Text(
                        text = if (isSchemaMismatchWarning) "সতর্কতা সত্ত্বেও ইমপোর্ট করুন" else "ইমপোর্ট শুরু করুন",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportConfirmDialog = false
                        pendingImportData = null
                    },
                    modifier = Modifier.testTag("cancel_import_csv_button")
                ) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 7. CSV Import Summary Dialog
    if (importSummaryResult != null) {
        val summary = importSummaryResult!!
        AlertDialog(
            onDismissRequest = { importSummaryResult = null },
            icon = {
                Icon(
                    imageVector = if (summary.errors.isEmpty()) Icons.Default.Check else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (summary.errors.isEmpty()) SomadhanSuccess else SomadhanOrange,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "CSV ইমপোর্ট ফলাফল",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                ) {
                    Text(
                        text = "কালেকশন: $selectedCollection (${COLLECTION_BANG_NAMES[selectedCollection] ?: selectedCollection})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Stats 2x2 grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Total
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("মোট রো", fontSize = 11.sp, color = SomadhanTextSecondary)
                                Text("${summary.totalRows}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                            }
                        }
                        // Added
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanSuccessLight),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("নতুন যোগ", fontSize = 11.sp, color = SomadhanSuccess)
                                Text("+${summary.addedCount}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SomadhanSuccess)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Updated
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanInfo.copy(alpha = 0.15f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("আপডেট হয়েছে", fontSize = 11.sp, color = SomadhanInfo)
                                Text("${summary.updatedCount}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SomadhanInfo)
                            }
                        }
                        // Skipped (Duplicate)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("স্কিপ (ডুপ্লিকেট)", fontSize = 11.sp, color = SomadhanOrange)
                                Text("${summary.skippedCount}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SomadhanOrange)
                            }
                        }
                    }

                    if (summary.errors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "ত্রুটিসমূহ (${summary.errors.size} টি):",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanError
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp)
                                .background(SomadhanErrorLight, RoundedCornerShape(6.dp))
                                .padding(8.dp)
                        ) {
                            items(summary.errors) { err ->
                                Text(
                                    text = "• $err",
                                    fontSize = 11.sp,
                                    color = SomadhanError
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { importSummaryResult = null },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("dismiss_import_summary_button")
                ) {
                    Text("ঠিক আছে", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // 8. Danger Zone Factory Reset Confirmation Dialog
    if (showFactoryResetDialog) {
        val isConfirmEnabled = factoryResetConfirmText.trim() == "DELETE ALL DATA"

        AlertDialog(
            onDismissRequest = {
                if (!isFactoryResetting) {
                    showFactoryResetDialog = false
                    factoryResetConfirmText = ""
                }
            },
            icon = {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SomadhanError.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "সতর্কতা",
                        tint = SomadhanError,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "⚠️ সম্পূর্ণ অ্যাপ ডাটা মুছে ফেলার নিশ্চিতকরণ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanError,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "এই পদক্ষেপটি অপরিবর্তনযোগ্য (Irreversible)! নিশ্চিত করার পর:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = SomadhanError
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "• Firestore-এর সমস্ত কালেকশন ও ডকুমেন্টস মুছে যাবে।\n• Room Database-এর সব লোকাল ডেটা মুছে প্রাথমিক অবস্থায় রিসেট হবে।\n• Firebase Storage ও লোকাল ফোল্ডারের ফাইল মুছে যাবে।\n• অ্যাডমিন লগআউট হবে এবং Splash/Login স্ক্রিনে রিডাইরেক্ট হবে।",
                                fontSize = 11.sp,
                                color = SomadhanError,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "অনাকাঙ্ক্ষিত দুর্ঘটনা এড়াতে নিচের ইনপুট বক্সে হুবহু টাইপ করুন:",
                        fontSize = 12.sp,
                        color = SomadhanTextSecondary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        color = SomadhanBg,
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "DELETE ALL DATA",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SomadhanError,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = factoryResetConfirmText,
                        onValueChange = { factoryResetConfirmText = it },
                        placeholder = {
                            Text(
                                text = "DELETE ALL DATA লিখুন",
                                fontSize = 12.sp,
                                color = SomadhanTextHint
                            )
                        },
                        singleLine = true,
                        enabled = !isFactoryResetting,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = SomadhanTextPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (isConfirmEnabled) SomadhanSuccess else SomadhanError,
                            unfocusedBorderColor = SomadhanDivider,
                            focusedContainerColor = SomadhanBg,
                            unfocusedContainerColor = SomadhanBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("danger_zone_confirm_input")
                    )

                    if (isFactoryResetting) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = SomadhanError,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "সমস্ত ডেটাবেস ও স্টোরেজ মোছা হচ্ছে...",
                                fontSize = 12.sp,
                                color = SomadhanError
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isConfirmEnabled && !isFactoryResetting) {
                            isFactoryResetting = true
                            viewModel.adminFactoryResetAllData(
                                onSuccess = {
                                    isFactoryResetting = false
                                    showFactoryResetDialog = false
                                    factoryResetConfirmText = ""
                                    onLogout()
                                },
                                onError = { _ ->
                                    isFactoryResetting = false
                                }
                            )
                        }
                    },
                    enabled = isConfirmEnabled && !isFactoryResetting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SomadhanError,
                        disabledContainerColor = SomadhanError.copy(alpha = 0.3f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("danger_zone_confirm_delete_button")
                ) {
                    if (isFactoryResetting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("রিসেট হচ্ছে...", color = Color.White, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সব ডাটা মুছে ফেলুন", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFactoryResetDialog = false
                        factoryResetConfirmText = ""
                    },
                    enabled = !isFactoryResetting,
                    modifier = Modifier.testTag("danger_zone_cancel_button")
                ) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

/**
 * Data class for single scalar cell editing
 */
data class EditingCellInfo(
    val docId: String,
    val fieldName: String,
    val currentValue: Any?,
    val collectionName: String
)

/**
 * Data class for Map/List JSON editing
 */
data class EditingJsonInfo(
    val docId: String,
    val fieldName: String,
    val currentValue: Any?,
    val collectionName: String
)

/**
 * Check if field name indicates a password field
 */
private fun isFieldPassword(fieldName: String): Boolean {
    val lower = fieldName.lowercase()
    return lower == "password" || lower == "passwordhash" || lower.endsWith("password")
}

/**
 * Renders an individual dynamic cell
 */
@Composable
private fun RenderFieldCell(
    fieldName: String,
    value: Any?,
    onEditScalar: () -> Unit,
    onEditJson: () -> Unit,
    onToggleBoolean: (Boolean) -> Unit
) {
    when (value) {
        null -> {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onEditScalar() }
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "null",
                    fontSize = 11.sp,
                    color = SomadhanTextHint,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "এডিট",
                    tint = SomadhanTextHint,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        is Boolean -> {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (value) SomadhanSuccessLight else SomadhanErrorLight)
                    .clickable { onToggleBoolean(value) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (value) Icons.Default.Check else Icons.Default.Close,
                    contentDescription = null,
                    tint = if (value) SomadhanSuccess else SomadhanError,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (value) "true" else "false",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (value) SomadhanSuccess else SomadhanError
                )
            }
        }
        is Map<*, *>, is List<*> -> {
            // Complex JSON Object or Array
            val jsonPreview = remember(value) {
                try {
                    if (value is Map<*, *>) {
                        JSONObject(value as Map<String, Any?>).toString()
                    } else {
                        JSONArray(value as List<Any?>).toString()
                    }
                } catch (_: Exception) {
                    value.toString()
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SomadhanInfo.copy(alpha = 0.12f))
                    .clickable { onEditJson() }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Storage,
                    contentDescription = "JSON এডিটর",
                    tint = SomadhanInfo,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = jsonPreview,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SomadhanInfo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        is Timestamp -> {
            val dateStr = remember(value) {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                sdf.format(value.toDate())
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onEditScalar() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateStr,
                    fontSize = 11.sp,
                    color = SomadhanTextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "এডিট",
                    tint = SomadhanTextSecondary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        else -> {
            // String, Number, etc.
            val strValue = value.toString()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onEditScalar() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strValue,
                    fontSize = 11.sp,
                    color = SomadhanTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "এডিট",
                    tint = SomadhanTextSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Dialog for editing a single scalar field
 */
@Composable
private fun EditScalarFieldDialog(
    info: EditingCellInfo,
    onDismiss: () -> Unit,
    onSave: (Any?) -> Unit
) {
    var textValue by remember { mutableStateOf(info.currentValue?.toString() ?: "") }
    var selectedType by remember {
        mutableStateOf(
            when (info.currentValue) {
                is Number -> "Number"
                is Boolean -> "Boolean"
                else -> "String"
            }
        )
    }
    var boolValue by remember { mutableStateOf((info.currentValue as? Boolean) ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "ফিল্ড এডিট: ${info.fieldName}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = SomadhanTextPrimary
                )
                Text(
                    text = "Doc ID: ${info.docId}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SomadhanTextSecondary
                )
            }
        },
        text = {
            Column {
                // Type selector
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("String", "Number", "Boolean", "null").forEach { type ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { selectedType = type }
                        ) {
                            RadioButton(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                colors = RadioButtonDefaults.colors(selectedColor = SomadhanOrange)
                            )
                            Text(text = type, fontSize = 12.sp, color = SomadhanTextPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedType) {
                    "Boolean" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Button(
                                onClick = { boolValue = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (boolValue) SomadhanSuccess else SomadhanCardBg
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(1.dp, if (boolValue) SomadhanSuccess else SomadhanBorder, RoundedCornerShape(8.dp))
                            ) {
                                Text("True", color = if (boolValue) Color.White else SomadhanTextPrimary)
                            }

                            Button(
                                onClick = { boolValue = false },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!boolValue) SomadhanError else SomadhanCardBg
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(1.dp, if (!boolValue) SomadhanError else SomadhanBorder, RoundedCornerShape(8.dp))
                            ) {
                                Text("False", color = if (!boolValue) Color.White else SomadhanTextPrimary)
                            }
                        }
                    }
                    "null" -> {
                        Text(
                            text = "মান মুছে 'null' হিসেবে সেভ হবে।",
                            fontSize = 13.sp,
                            color = SomadhanTextSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    else -> {
                        OutlinedTextField(
                            value = textValue,
                            onValueChange = { textValue = it },
                            label = { Text("নতুন মান (${selectedType})", fontSize = 12.sp) },
                            keyboardOptions = if (selectedType == "Number") KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SomadhanOrange,
                                unfocusedBorderColor = SomadhanBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalVal: Any? = when (selectedType) {
                        "Boolean" -> boolValue
                        "null" -> null
                        "Number" -> textValue.toDoubleOrNull() ?: textValue.toLongOrNull() ?: textValue
                        else -> textValue
                    }
                    onSave(finalVal)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("সংরক্ষণ করুন", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = SomadhanTextSecondary)
            }
        },
        containerColor = SomadhanCardBg,
        shape = RoundedCornerShape(16.dp)
    )
}

/**
 * Dedicated JSON Editor Dialog for Map and Array/List fields
 */
@Composable
private fun EditJsonFieldDialog(
    info: EditingJsonInfo,
    onDismiss: () -> Unit,
    onSave: (Any) -> Unit
) {
    val initialJson = remember(info.currentValue) {
        try {
            if (info.currentValue is Map<*, *>) {
                JSONObject(info.currentValue as Map<String, Any?>).toString(2)
            } else if (info.currentValue is List<*>) {
                JSONArray(info.currentValue as List<Any?>).toString(2)
            } else {
                info.currentValue.toString()
            }
        } catch (_: Exception) {
            info.currentValue?.toString() ?: "{}"
        }
    }

    var jsonText by remember { mutableStateOf(initialJson) }
    var parseError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "JSON এডিটর: ${info.fieldName}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = SomadhanTextPrimary
                )
                Text(
                    text = "Doc ID: ${info.docId}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SomadhanTextSecondary
                )
            }
        },
        text = {
            Column {
                Text(
                    text = "নিচে ভ্যালিড JSON অবজেক্ট বা অ্যারে লিখুন:",
                    fontSize = 12.sp,
                    color = SomadhanTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = jsonText,
                    onValueChange = {
                        jsonText = it
                        parseError = null
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    ),
                    maxLines = 15,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SomadhanOrange,
                        unfocusedBorderColor = SomadhanBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 320.dp)
                )

                if (parseError != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "JSON ফরম্যাট সঠিক নয়: $parseError",
                        color = SomadhanError,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = jsonText.trim()
                    try {
                        if (trimmed.startsWith("{")) {
                            val jsonObject = JSONObject(trimmed)
                            val map = jsonObjectToMap(jsonObject)
                            onSave(map)
                        } else if (trimmed.startsWith("[")) {
                            val jsonArray = JSONArray(trimmed)
                            val list = jsonArrayToList(jsonArray)
                            onSave(list)
                        } else {
                            parseError = "JSON অবশ্যই { } অথবা [ ] দিয়ে শুরু হতে হবে"
                        }
                    } catch (e: Exception) {
                        parseError = e.message ?: "Invalid JSON syntax"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("সংরক্ষণ করুন", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = SomadhanTextSecondary)
            }
        },
        containerColor = SomadhanCardBg,
        shape = RoundedCornerShape(16.dp)
    )
}

/**
 * + New Document Creation Form Dialog
 */
@Composable
private fun NewDocumentDialog(
    collectionName: String,
    existingColumns: List<String>,
    onDismiss: () -> Unit,
    onSave: (customId: String?, data: Map<String, Any?>) -> Unit
) {
    var customDocId by remember { mutableStateOf("") }
    val fieldEntries = remember {
        val list = mutableStateListOf<FieldEntry>()
        existingColumns.forEach { col ->
            list.add(FieldEntry(key = col, value = "", type = "String"))
        }
        if (list.isEmpty()) {
            list.add(FieldEntry(key = "title", value = "", type = "String"))
        }
        list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "+ নতুন Document যোগ ($collectionName)",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = SomadhanTextPrimary
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                item {
                    Text(
                        text = "Document ID (ঐচ্ছিক - ফাঁকা রাখলে Firestore অটো আইডি তৈরি করবে):",
                        fontSize = 12.sp,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = customDocId,
                        onValueChange = { customDocId = it },
                        placeholder = { Text("উদা: user_12345 বা সমস্যা আইডি", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SomadhanOrange,
                            unfocusedBorderColor = SomadhanBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Divider(color = SomadhanDivider)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ফিল্ডসমূহ ও মান:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = SomadhanTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(fieldEntries.size) { index ->
                    val entry = fieldEntries[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = entry.key,
                            onValueChange = { entry.key = it },
                            placeholder = { Text("কী (Key)", fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(0.45f)
                                .padding(end = 4.dp)
                        )

                        OutlinedTextField(
                            value = entry.value,
                            onValueChange = { entry.value = it },
                            placeholder = { Text("মান (Value)", fontSize = 11.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .weight(0.55f)
                                .padding(end = 4.dp)
                        )

                        IconButton(
                            onClick = { fieldEntries.removeAt(index) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "মুছুন", tint = SomadhanError, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            fieldEntries.add(FieldEntry(key = "", value = "", type = "String"))
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("+ নতুন ফিল্ড যোগ করুন", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val map = mutableMapOf<String, Any?>()
                    fieldEntries.forEach { entry ->
                        if (entry.key.isNotBlank()) {
                            val v = entry.value.trim()
                            val parsedVal: Any? = when {
                                v.equals("true", ignoreCase = true) -> true
                                v.equals("false", ignoreCase = true) -> false
                                v.toLongOrNull() != null -> v.toLong()
                                v.toDoubleOrNull() != null -> v.toDouble()
                                v.isEmpty() -> ""
                                else -> v
                            }
                            map[entry.key.trim()] = parsedVal
                        }
                    }
                    onSave(customDocId.trim().takeIf { it.isNotBlank() }, map)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("তৈরি করুন", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = SomadhanTextSecondary)
            }
        },
        containerColor = SomadhanCardBg,
        shape = RoundedCornerShape(16.dp)
    )
}

private class FieldEntry(
    var key: String,
    var value: String,
    var type: String
)

/**
 * Updates a single field in Firestore and logs the admin audit trail
 */
private fun updateFirestoreField(
    collectionName: String,
    docId: String,
    fieldName: String,
    newValue: Any?,
    viewModel: SomadhanViewModel
) {
    try {
        val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
        if (app != null) {
            val db = FirebaseFirestore.getInstance(app)
            val docRef = db.collection(collectionName).document(docId)
            if (newValue == null) {
                docRef.update(fieldName, com.google.firebase.firestore.FieldValue.delete())
            } else {
                docRef.update(fieldName, newValue)
            }

            // Log Admin Audit action
            viewModel.logAdminAction(
                actionType = "FIRESTORE_UPDATE_FIELD",
                targetId = docId,
                targetName = collectionName,
                details = "কালেকশন: $collectionName, ফিল্ড: $fieldName, নতুন মান: ${newValue?.toString()?.take(50)}"
            )
            viewModel.showToast("ফিল্ড '$fieldName' সফলভাবে আপডেট হয়েছে!")
        }
    } catch (e: Exception) {
        viewModel.showToast("আপডেট ব্যর্থ: ${e.localizedMessage}")
    }
}

/**
 * Deletes a document from Firestore and logs the admin audit trail
 */
private fun deleteFirestoreDocument(
    collectionName: String,
    docId: String,
    viewModel: SomadhanViewModel
) {
    try {
        val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
        if (app != null) {
            val db = FirebaseFirestore.getInstance(app)
            db.collection(collectionName).document(docId).delete()

            // Log Admin Audit action
            viewModel.logAdminAction(
                actionType = "FIRESTORE_DELETE_DOC",
                targetId = docId,
                targetName = collectionName,
                details = "কালেকশন: $collectionName থেকে ডকুমেন্ট ID: $docId মুছে ফেলা হয়েছে"
            )
            viewModel.showToast("ডকুমেন্ট সফলভাবে মুছে ফেলা হয়েছে!")
        }
    } catch (e: Exception) {
        viewModel.showToast("মুছে ফেলতে ব্যর্থ: ${e.localizedMessage}")
    }
}

/**
 * Creates a new document in Firestore and logs the admin audit trail
 */
private fun createNewFirestoreDocument(
    collectionName: String,
    customDocId: String?,
    dataMap: Map<String, Any?>,
    viewModel: SomadhanViewModel
) {
    try {
        val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
        if (app != null) {
            val db = FirebaseFirestore.getInstance(app)
            val finalData = dataMap.toMutableMap()
            if (!finalData.containsKey("createdAt")) {
                finalData["createdAt"] = System.currentTimeMillis()
            }

            val savedDocId = if (customDocId != null) {
                db.collection(collectionName).document(customDocId).set(finalData)
                customDocId
            } else {
                val newRef = db.collection(collectionName).document()
                newRef.set(finalData)
                newRef.id
            }

            // Log Admin Audit action
            viewModel.logAdminAction(
                actionType = "FIRESTORE_CREATE_DOC",
                targetId = savedDocId,
                targetName = collectionName,
                details = "কালেকশন: $collectionName-এ নতুন ডকুমেন্ট ID: $savedDocId যোগ করা হয়েছে"
            )
            viewModel.showToast("নতুন ডকুমেন্ট সফলভাবে তৈরি হয়েছে!")
        }
    } catch (e: Exception) {
        viewModel.showToast("ডকুমেন্ট তৈরি ব্যর্থ: ${e.localizedMessage}")
    }
}

/**
 * Exports a single Firestore collection to CSV file in Downloads folder.
 * Masking/excluding password fields, serializing JSON for Map/List, and UTF-8 BOM.
 */
private suspend fun exportSingleCollectionToCsv(
    context: Context,
    collectionName: String,
    viewModel: SomadhanViewModel
): String? = withContext(Dispatchers.IO) {
    try {
        val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null } ?: return@withContext null
        val db = FirebaseFirestore.getInstance(app)
        val querySnapshot = db.collection(collectionName).get().await()

        val docs = querySnapshot.documents
        val allFields = mutableSetOf<String>()
        docs.forEach { doc ->
            doc.data?.keys?.forEach { key ->
                if (!isFieldPassword(key)) {
                    allFields.add(key)
                }
            }
        }
        val sortedFields = allFields.sorted()
        val headers = listOf("__docId") + sortedFields

        val rows = docs.map { doc ->
            val data = doc.data ?: emptyMap()
            val rowValues = mutableListOf<String>()
            rowValues.add(doc.id)
            sortedFields.forEach { key ->
                val v = data[key]
                rowValues.add(formatValueForCsv(v))
            }
            rowValues.toList()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "somadhan_${collectionName}_$timestamp.csv"

        val success = CsvExportUtil.exportToCsv(
            context = context,
            fileName = fileName,
            headers = headers,
            rows = rows
        )

        if (success) {
            viewModel.logAdminAction(
                actionType = "FIRESTORE_EXPORT_CSV",
                targetId = collectionName,
                targetName = collectionName,
                details = "কালেকশন: $collectionName থেকে ${docs.size} টি ডকুমেন্ট $fileName ফাইলে এক্সপোর্ট সম্পন্ন"
            )
            fileName
        } else {
            null
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

/**
 * Exports all 15 Firestore collections to separate individual CSV files.
 */
private suspend fun exportAllCollectionsToCsv(
    context: Context,
    viewModel: SomadhanViewModel,
    onProgress: (current: Int, total: Int, collectionName: String) -> Unit
): String = withContext(Dispatchers.IO) {
    val summaryList = mutableListOf<String>()
    var totalRecords = 0
    val totalCols = FIRESTORE_COLLECTIONS.size
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null } ?: return@withContext ""
    val db = FirebaseFirestore.getInstance(app)

    FIRESTORE_COLLECTIONS.forEachIndexed { index, colName ->
        onProgress(index + 1, totalCols, colName)
        try {
            val querySnapshot = db.collection(colName).get().await()
            val docs = querySnapshot.documents
            totalRecords += docs.size

            val allFields = mutableSetOf<String>()
            docs.forEach { doc ->
                doc.data?.keys?.forEach { key ->
                    if (!isFieldPassword(key)) {
                        allFields.add(key)
                    }
                }
            }
            val sortedFields = allFields.sorted()
            val headers = listOf("__docId") + sortedFields

            val rows = docs.map { doc ->
                val data = doc.data ?: emptyMap()
                val rowValues = mutableListOf<String>()
                rowValues.add(doc.id)
                sortedFields.forEach { key ->
                    val v = data[key]
                    rowValues.add(formatValueForCsv(v))
                }
                rowValues.toList()
            }

            val fileName = "somadhan_${colName}_$timestamp.csv"
            CsvExportUtil.exportToCsv(
                context = context,
                fileName = fileName,
                headers = headers,
                rows = rows
            )
            summaryList.add("• $fileName (${docs.size} টি রেকর্ড)")
        } catch (e: Exception) {
            summaryList.add("• $colName (ব্যর্থ: ${e.message})")
        }
    }

    viewModel.logAdminAction(
        actionType = "FIRESTORE_EXPORT_ALL_CSV",
        targetId = "ALL_15_COLLECTIONS",
        targetName = "Firestore Explorer",
        details = "১৫টি Firestore কালেকশন সফলভাবে আলাদা আলাদা CSV ফাইলে এক্সপোর্ট সম্পন্ন (মোট $totalRecords টি রেকর্ড)"
    )

    summaryList.joinToString("\n")
}

/**
 * Formats a Firestore cell value for CSV output
 */
private fun formatValueForCsv(value: Any?): String {
    return when (value) {
        null -> ""
        is Boolean -> if (value) "true" else "false"
        is Number -> value.toString()
        is Timestamp -> {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            sdf.format(value.toDate())
        }
        is Map<*, *> -> {
            try {
                JSONObject(value as Map<String, Any?>).toString()
            } catch (_: Exception) {
                value.toString()
            }
        }
        is List<*> -> {
            try {
                JSONArray(value as List<Any?>).toString()
            } catch (_: Exception) {
                value.toString()
            }
        }
        else -> value.toString()
    }
}

/**
 * Helper to convert JSONObject to Map
 */
private fun jsonObjectToMap(json: JSONObject): Map<String, Any?> {
    val map = mutableMapOf<String, Any?>()
    val keys = json.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        var value = json.get(key)
        if (value is JSONObject) {
            value = jsonObjectToMap(value)
        } else if (value is JSONArray) {
            value = jsonArrayToList(value)
        } else if (value == JSONObject.NULL) {
            value = null
        }
        map[key] = value
    }
    return map
}

/**
 * Helper to convert JSONArray to List
 */
private fun jsonArrayToList(json: JSONArray): List<Any?> {
    val list = mutableListOf<Any?>()
    for (i in 0 until json.length()) {
        var value = json.get(i)
        if (value is JSONObject) {
            value = jsonObjectToMap(value)
        } else if (value is JSONArray) {
            value = jsonArrayToList(value)
        } else if (value == JSONObject.NULL) {
            value = null
        }
        list.add(value)
    }
    return list
}

/**
 * Executes CSV Import into Firestore with type-tolerant duplicate detection,
 * updates for existing IDs with changed fields, adding new docs, batch writes,
 * progress updates, and audit logging.
 */
private suspend fun executeCsvImport(
    collectionName: String,
    parsedData: CsvParsedResult,
    viewModel: SomadhanViewModel,
    onProgress: (current: Int, total: Int) -> Unit
): CsvImportSummary = withContext(Dispatchers.IO) {
    val totalRows = parsedData.rows.size
    var addedCount = 0
    var updatedCount = 0
    var skippedCount = 0
    val errors = mutableListOf<String>()

    val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
    if (app == null) {
        return@withContext CsvImportSummary(
            totalRows = totalRows,
            addedCount = 0,
            updatedCount = 0,
            skippedCount = 0,
            errors = listOf("Firebase পরিষেবা ইনিশিয়ালাইজ করা নেই")
        )
    }

    val db = FirebaseFirestore.getInstance(app)

    try {
        // Fetch existing documents for duplicate and update checks
        val querySnapshot = db.collection(collectionName).get().await()
        val existingDocs = querySnapshot.documents
        val existingDocIdMap = existingDocs.associateBy { it.id }

        val nonDocIdHeaders = parsedData.headers.filter { it != "__docId" }

        var currentBatch = db.batch()
        var batchOpCount = 0

        parsedData.rows.forEachIndexed { index, rowMap ->
            val rowNum = index + 2 // 1-indexed + header row offset

            try {
                // Build typed data map
                val typedData = mutableMapOf<String, Any?>()
                nonDocIdHeaders.forEach { header ->
                    val rawVal = rowMap[header] ?: ""
                    val typed = CsvImportUtil.parseRawValueToTyped(rawVal)
                    typedData[header] = typed
                }

                // 1. Duplicate detection: Check if any existing document has identical values for ALL non-docId headers in the CSV
                val isDuplicate = existingDocs.any { existingDoc ->
                    val existingData = existingDoc.data ?: emptyMap()
                    nonDocIdHeaders.all { header ->
                        val csvVal = rowMap[header]
                        val existingVal = existingData[header]
                        CsvImportUtil.areValuesEquivalent(csvVal, existingVal)
                    }
                }

                if (isDuplicate) {
                    // Exact duplicate -> Skip this row
                    skippedCount++
                } else {
                    // Not duplicate. Check __docId column
                    val csvDocId = rowMap["__docId"]?.trim()

                    if (!csvDocId.isNullOrBlank()) {
                        if (existingDocIdMap.containsKey(csvDocId)) {
                            // Doc ID exists and at least one field is different -> UPDATE/MERGE
                            val docRef = db.collection(collectionName).document(csvDocId)
                            currentBatch.set(docRef, typedData, SetOptions.merge())
                            batchOpCount++
                            updatedCount++
                        } else {
                            // Custom doc ID not present in Firestore -> ADD with specified ID
                            val docRef = db.collection(collectionName).document(csvDocId)
                            currentBatch.set(docRef, typedData)
                            batchOpCount++
                            addedCount++
                        }
                    } else {
                        // No __docId provided -> ADD with auto-generated ID
                        val docRef = db.collection(collectionName).document()
                        currentBatch.set(docRef, typedData)
                        batchOpCount++
                        addedCount++
                    }
                }

                // Periodically commit batch
                if (batchOpCount >= 100) {
                    currentBatch.commit().await()
                    currentBatch = db.batch()
                    batchOpCount = 0
                }

            } catch (e: Exception) {
                errors.add("রো #$rowNum: ${e.localizedMessage ?: "ব্যর্থ"}")
            }

            onProgress(index + 1, totalRows)
        }

        // Commit any remaining operations
        if (batchOpCount > 0) {
            currentBatch.commit().await()
        }

        // Log Admin Audit Action
        viewModel.logAdminAction(
            actionType = "FIRESTORE_IMPORT_CSV",
            targetId = collectionName,
            targetName = collectionName,
            details = "CSV ইমপোর্ট সম্পন্ন: মোট=$totalRows, নতুন যোগ=$addedCount, আপডেট=$updatedCount, স্কিপ (ডুপ্লিকেট)=$skippedCount, ত্রুটি=${errors.size}"
        )

    } catch (e: Exception) {
        errors.add("ইমপোর্ট চলাকালীন ত্রুটি: ${e.localizedMessage ?: e.message}")
    }

    CsvImportSummary(
        totalRows = totalRows,
        addedCount = addedCount,
        updatedCount = updatedCount,
        skippedCount = skippedCount,
        errors = errors
    )
}
