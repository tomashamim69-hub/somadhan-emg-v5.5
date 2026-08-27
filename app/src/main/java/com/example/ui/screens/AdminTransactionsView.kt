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

@Composable
fun AdminTransactionsView(transactions: List<TransactionEntity>) {
    val context = LocalContext.current
    var selectedTimeFilter by remember { mutableStateOf("ALL") } // "ALL", "TODAY", "WEEK", "MONTH"
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") } // "ALL", "FREE_QUOTA", "EXTRA_BILL", "STANDARD"
    val pageSize = 10
    var currentPage by rememberSaveable { mutableIntStateOf(1) }

    LaunchedEffect(selectedTimeFilter, searchQuery, selectedTypeFilter) {
        currentPage = 1
    }

    val now = remember { System.currentTimeMillis() }
    val startOfToday = remember(now) {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        cal.timeInMillis
    }
    val startOfWeek = remember(now) { now - (7L * 24 * 60 * 60 * 1000) }
    val startOfMonth = remember(now) { now - (30L * 24 * 60 * 60 * 1000) }

    val filteredTransactions = remember(transactions, selectedTimeFilter, searchQuery, selectedTypeFilter) {
        val q = searchQuery.trim().lowercase()
        transactions.filter { trx ->
            val matchesTime = when (selectedTimeFilter) {
                "TODAY" -> trx.timestamp >= startOfToday
                "WEEK" -> trx.timestamp >= startOfWeek
                "MONTH" -> trx.timestamp >= startOfMonth
                else -> true
            }

            val matchesType = when (selectedTypeFilter) {
                "FREE_QUOTA" -> trx.wasFreeQuotaJob
                "EXTRA_BILL" -> trx.extraCommissionAmount > 0.0 || trx.extraAmount > 0.0
                "STANDARD" -> !trx.wasFreeQuotaJob && trx.extraCommissionAmount == 0.0
                else -> true
            }

            val matchesQuery = q.isEmpty() ||
                    trx.id.lowercase().contains(q) ||
                    trx.problemTitle.lowercase().contains(q) ||
                    trx.problemId.lowercase().contains(q) ||
                    trx.userId.lowercase().contains(q) ||
                    trx.solverId.lowercase().contains(q)

            matchesTime && matchesType && matchesQuery
        }.sortedByDescending { it.timestamp }
    }

    val totalPages = maxOf(1, (filteredTransactions.size + pageSize - 1) / pageSize)
    val safePage = currentPage.coerceIn(1, totalPages)
    val paginatedList = remember(filteredTransactions, safePage, pageSize) {
        val fromIndex = (safePage - 1) * pageSize
        if (fromIndex >= filteredTransactions.size) {
            emptyList()
        } else {
            filteredTransactions.subList(fromIndex, minOf(fromIndex + pageSize, filteredTransactions.size))
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(safePage) {
        listState.scrollToItem(0)
    }

    val totalGross = remember(filteredTransactions) { filteredTransactions.sumOf { it.grossAmount } }
    val totalCommission = remember(filteredTransactions) { filteredTransactions.sumOf { it.commissionAmount } }
    val totalBaseCommission = remember(filteredTransactions) {
        filteredTransactions.sumOf {
            if (it.baseCommissionAmount > 0.0) it.baseCommissionAmount
            else if (!it.wasFreeQuotaJob) (it.grossAmount * (if (it.commissionPercent > 0) it.commissionPercent else 10.0) / 100.0)
            else 0.0
        }
    }
    val totalExtraCommission = remember(filteredTransactions) { filteredTransactions.sumOf { it.extraCommissionAmount } }
    val freeQuotaJobsCount = remember(filteredTransactions) { filteredTransactions.count { it.wasFreeQuotaJob } }
    val waivedCommissionTotal = remember(filteredTransactions) {
        filteredTransactions.filter { it.wasFreeQuotaJob }.sumOf {
            if (it.baseCommissionAmount > 0.0) it.baseCommissionAmount
            else (it.grossAmount * (if (it.commissionPercent > 0) it.commissionPercent else 10.0) / 100.0)
        }
    }
    val totalNet = remember(filteredTransactions) { filteredTransactions.sumOf { it.netAmount } }
    val totalTrxCount = filteredTransactions.size

    // 1B. Audit & Adjustment Report Data for Historical Extra Bill Transactions
    val auditItems = remember(transactions) {
        transactions.filter { it.extraAmount > 0.0 && it.extraCommissionAmount > 0.0 }.mapNotNull { tx ->
            val normalRate = if (tx.commissionPercent > 0.0) tx.commissionPercent else 10.0
            val normalExtraComm = tx.extraAmount * (normalRate / 100.0)
            val expectedDiscountedExtraComm = normalExtraComm * 0.50 // 50% discount on normal extra commission
            val excess = tx.extraCommissionAmount - expectedDiscountedExtraComm
            if (excess > 0.5) { // excess deduction detected
                Triple(tx, expectedDiscountedExtraComm, excess)
            } else null
        }
    }
    var showAuditDetails by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("admin_transactions_view"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // 1. Header & Breakdown Summary Dashboard Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SomadhanSuccessLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = SomadhanSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "কমিশন ও রেভিনিউ ড্যাশবোর্ড",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary
                                )
                                Text(
                                    text = "বেস কমিশন, অতিরিক্ত বিল কমিশন ও ফ্রি-কোটার বিস্তারিত বিবরণী",
                                    fontSize = 11.sp,
                                    color = SomadhanTextSecondary
                                )
                            }
                        }

                        // Export CSV Button
                        Button(
                            onClick = {
                                CsvExportUtil.exportToCsv(
                                    context = context,
                                    fileName = "commission_report_${System.currentTimeMillis()}",
                                    headers = listOf(
                                        "Transaction ID",
                                        "Problem ID",
                                        "Problem Title",
                                        "Type",
                                        "Customer ID",
                                        "Solver ID",
                                        "Gross Amount (BDT)",
                                        "Total Commission (BDT)",
                                        "Base Commission (BDT)",
                                        "Extra Commission (BDT)",
                                        "Free Quota Applied",
                                        "Solver Net Payout (BDT)",
                                        "Date"
                                    ),
                                    rows = filteredTransactions.map { tx ->
                                        val txType = if (tx.wasFreeQuotaJob) "ফ্রি কোটা" else if (tx.extraCommissionAmount > 0.0) "অতিরিক্ত বিল সহ" else "সাধারণ"
                                        listOf(
                                            tx.id,
                                            tx.problemId,
                                            tx.problemTitle,
                                            txType,
                                            tx.userId,
                                            tx.solverId,
                                            tx.grossAmount.toString(),
                                            tx.commissionAmount.toString(),
                                            (if (tx.baseCommissionAmount > 0.0) tx.baseCommissionAmount else if (!tx.wasFreeQuotaJob) tx.commissionAmount else 0.0).toString(),
                                            tx.extraCommissionAmount.toString(),
                                            if (tx.wasFreeQuotaJob) "YES (Free Quota)" else "NO",
                                            tx.netAmount.toString(),
                                            Formatters.formatDateTimeBengali(tx.timestamp)
                                        )
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "CSV এক্সপোর্ট", modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Divider(color = SomadhanDivider, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Time Filters Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "সব সময়",
                            "TODAY" to "আজ",
                            "WEEK" to "এই সপ্তাহ",
                            "MONTH" to "এই মাস"
                        ).forEach { (key, label) ->
                            val isSelected = selectedTimeFilter == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isSelected) SomadhanOrange else SomadhanBg)
                                    .clickable { selectedTimeFilter = key }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else SomadhanTextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Summary Stats: Primary Row (Gross & Commission)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Gross Volume Card
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "মোট গ্রস লেনদেন",
                                    fontSize = 10.sp,
                                    color = SomadhanTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "৳ ${DistanceUtil.toBengaliDigits(totalGross)}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary
                                )
                            }
                        }

                        // Commission Revenue Card (Highlighted)
                        Card(
                            modifier = Modifier.weight(1.2f),
                            colors = CardDefaults.cardColors(containerColor = SomadhanSuccessLight.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.2.dp, SomadhanSuccess.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(SomadhanSuccess)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "মোট অর্জিত কমিশন",
                                        fontSize = 10.sp,
                                        color = SomadhanSuccess,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "৳ ${DistanceUtil.toBengaliDigits(totalCommission)}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanSuccess
                                )
                            }
                        }

                        // Total Transactions Count
                        Card(
                            modifier = Modifier.weight(0.9f),
                            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "মোট লেনদেন",
                                    fontSize = 10.sp,
                                    color = SomadhanTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${DistanceUtil.toBengaliDigits(totalTrxCount.toString())} টি",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Secondary Breakdown Row: Base Commission vs Extra Bill Commission
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "মূল বেস কমিশন",
                                    fontSize = 10.sp,
                                    color = SomadhanTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "৳ ${DistanceUtil.toBengaliDigits(totalBaseCommission)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary
                                )
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "অতিরিক্ত বিল কমিশন",
                                    fontSize = 10.sp,
                                    color = SomadhanTextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "৳ ${DistanceUtil.toBengaliDigits(totalExtraCommission)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Free-Quota Card (Lost / Waived Commission Info)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanOrange.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "🎁", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "ফ্রি-কোটা সুবিধা প্রাপ্ত কাজ",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanTextPrimary
                                    )
                                    Text(
                                        text = "${DistanceUtil.toBengaliDigits(freeQuotaJobsCount.toString())} টি কাজে ০% কমিশন প্রয়োগ হয়েছে",
                                        fontSize = 10.sp,
                                        color = SomadhanTextSecondary
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "মওকুফকৃত কমিশন",
                                    fontSize = 9.sp,
                                    color = SomadhanTextSecondary
                                )
                                Text(
                                    text = "৳ ${DistanceUtil.toBengaliDigits(waivedCommissionTotal)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "সলভারদের মোট নেট পেআউট: ৳ ${DistanceUtil.toBengaliDigits(totalNet)}",
                        fontSize = 11.sp,
                        color = SomadhanTextHint
                    )
                }
            }
        }

        // 1B. Audit & Adjustment Report Card for Historical Extra Bill Transactions
        if (auditItems.isNotEmpty()) {
            item {
                val totalExcess = auditItems.sumOf { it.third }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_extra_commission_audit_card"),
                    colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanOrange.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(text = "⚠️", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "অতিরিক্ত বিল কমিশন অডিট রিপোর্ট (${DistanceUtil.toBengaliDigits(auditItems.size.toString())}টি লেনদেন)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = SomadhanTextPrimary
                                    )
                                    Text(
                                        text = "চিহ্নিত মোট অতিরিক্ত কর্তন: ৳ ${DistanceUtil.toBengaliDigits(totalExcess)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SomadhanOrange
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    CsvExportUtil.exportToCsv(
                                        context = context,
                                        fileName = "extra_commission_audit_adjustment_${System.currentTimeMillis()}",
                                        headers = listOf(
                                            "Transaction ID",
                                            "Problem Title",
                                            "Solver ID",
                                            "Customer ID",
                                            "Extra Bill Amount (BDT)",
                                            "Charged Extra Commission (BDT)",
                                            "Correct Expected Commission (BDT)",
                                            "Excess Deducted Amount (BDT)",
                                            "Date"
                                        ),
                                        rows = auditItems.map { (tx, expected, excess) ->
                                            listOf(
                                                tx.id,
                                                tx.problemTitle,
                                                tx.solverId,
                                                tx.userId,
                                                tx.extraAmount.toString(),
                                                tx.extraCommissionAmount.toString(),
                                                expected.toString(),
                                                excess.toString(),
                                                Formatters.formatDateTimeBengali(tx.timestamp)
                                            )
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "CSV", modifier = Modifier.size(14.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("অডিট CSV", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "পূর্বে অতিরিক্ত বিলের উপর সরাসরি ৫০% রেট কেটে নেওয়া কিছু লেনদেন পাওয়া গেছে। অ্যাডমিন ম্যানুয়ালি পর্যালোচনা করে অ্যাডজাস্টমেন্ট বা রিফান্ড সিদ্ধান্ত নিতে পারেন (ব্যালেন্স নিজে থেকে পরিবর্তন করা হয়নি)।",
                            fontSize = 11.sp,
                            color = SomadhanTextSecondary,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { showAuditDetails = !showAuditDetails },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (showAuditDetails) "বিবরণ লুকান ▲" else "বিস্তারিত লেনদেনের তালিকা দেখুন ▼",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanOrange
                            )
                        }

                        if (showAuditDetails) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                auditItems.forEach { (tx, expected, excess) ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(0.5.dp, SomadhanBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = tx.problemTitle.ifBlank { tx.id },
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SomadhanTextPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "+৳ ${DistanceUtil.toBengaliDigits(excess)} বেশি কাটা",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SomadhanError
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "সলভার ID: ${tx.solverId} | অতিরিক্ত বিল: ৳${DistanceUtil.toBengaliDigits(tx.extraAmount)} | কাটা হয়েছিল: ৳${DistanceUtil.toBengaliDigits(tx.extraCommissionAmount)} (সঠিক: ৳${DistanceUtil.toBengaliDigits(expected)})",
                                                fontSize = 10.sp,
                                                color = SomadhanTextSecondary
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

        // 2. Search Box
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("লেনদেন আইডি, শিরোনাম বা সলভার আইডি খুঁজুন...", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "সার্চ", tint = SomadhanTextHint, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "মুছুন", tint = SomadhanTextHint, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SomadhanOrange,
                    unfocusedBorderColor = SomadhanBorder
                ),
                shape = RoundedCornerShape(8.dp)
            )
        }

        // 3. Transactions List
        if (filteredTransactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = SomadhanTextHint,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "উক্ত ফিল্টারে কোনো লেনদেন পাওয়া যায়নি",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SomadhanTextSecondary
                        )
                    }
                }
            }
        } else {
            items(paginatedList, key = { it.id }) { trx ->
                val baseAmt = if (trx.baseCommissionAmount > 0.0) trx.baseCommissionAmount
                else if (!trx.wasFreeQuotaJob) trx.commissionAmount else 0.0
                val extraAmt = trx.extraCommissionAmount

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_trx_card_${trx.id}"),
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (trx.problemTitle.isNotBlank()) trx.problemTitle else "সমস্যা আইডি: ${trx.problemId}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "লেনদেন আইডি: ${trx.id}",
                                    fontSize = 10.sp,
                                    color = SomadhanTextHint
                                )
                            }

                            Text(
                                text = Formatters.formatDateTimeBengali(trx.timestamp),
                                fontSize = 10.sp,
                                color = SomadhanTextHint
                            )
                        }

                        // Free quota or type badge
                        if (trx.wasFreeQuotaJob) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(SomadhanSuccessLight)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "🎁 ফ্রি কোটা সুবিধা (০% বেস কমিশন)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanSuccess
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Divider(color = SomadhanDivider, thickness = 0.5.dp)
                        Spacer(modifier = Modifier.height(10.dp))

                        // Amount breakdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "গ্রাহক: ${trx.userId}",
                                    fontSize = 11.sp,
                                    color = SomadhanTextSecondary
                                )
                                Text(
                                    text = "সমাধানকারী: ${trx.solverId}",
                                    fontSize = 11.sp,
                                    color = SomadhanTextSecondary
                                )
                                if (trx.extraCommissionAmount > 0.0 || trx.wasFreeQuotaJob) {
                                    val badgeDesc = if (trx.wasFreeQuotaJob) "ফ্রি-কোটা সুবিধা" else "অতিরিক্ত বিল কমিশন সহ"
                                    Text(
                                        text = "ধরণ: $badgeDesc",
                                        fontSize = 10.sp,
                                        color = SomadhanTextHint
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "গ্রস বিল: ৳ ${DistanceUtil.toBengaliDigits(trx.grossAmount)}",
                                    fontSize = 12.sp,
                                    color = SomadhanTextSecondary
                                )
                                Spacer(modifier = Modifier.height(2.dp))

                                // Base & Extra Breakdown if extra exists
                                if (extraAmt > 0.0) {
                                    Text(
                                        text = "বেস: ৳ ${DistanceUtil.toBengaliDigits(baseAmt)} | অতিরিক্ত: ৳ ${DistanceUtil.toBengaliDigits(extraAmt)}",
                                        fontSize = 10.sp,
                                        color = SomadhanTextHint
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                // Highlighted Total Commission Amount
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "কমিশন (${DistanceUtil.toBengaliDigits(trx.commissionPercent)}%): ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (trx.wasFreeQuotaJob && trx.commissionAmount == 0.0) SomadhanTextHint else SomadhanSuccess
                                    )
                                    Text(
                                        text = "৳ ${DistanceUtil.toBengaliDigits(trx.commissionAmount)}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (trx.wasFreeQuotaJob && trx.commissionAmount == 0.0) SomadhanTextHint else SomadhanSuccess
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "সলভার পেআউট (Net): ৳ ${DistanceUtil.toBengaliDigits(trx.netAmount)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SomadhanOrange
                                )
                            }
                        }
                    }
                }
            }
        }
    }

        // Pagination Bar
        if (filteredTransactions.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (safePage > 1) currentPage = safePage - 1 },
                        enabled = safePage > 1,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "পূর্ববর্তী",
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("পূর্ববর্তী", fontSize = 11.sp)
                    }

                    Text(
                        text = "পেজ ${DistanceUtil.toBengaliDigits(safePage.toString())} / ${DistanceUtil.toBengaliDigits(totalPages.toString())}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )

                    OutlinedButton(
                        onClick = { if (safePage < totalPages) currentPage = safePage + 1 },
                        enabled = safePage < totalPages,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("পরবর্তী", fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "পরবর্তী",
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}
