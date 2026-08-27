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
import androidx.compose.material.icons.filled.Gavel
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
fun AdminPanelScreen(
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit,
    onNavigate: (String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val allWithdrawals by viewModel.allWithdrawals.collectAsStateWithLifecycle()
    val allAdminNotifications by viewModel.allAdminNotifications.collectAsStateWithLifecycle()
    val allHeldEscrows by viewModel.allHeldEscrows.collectAsStateWithLifecycle()
    val allReleasedEscrows by viewModel.allReleasedEscrows.collectAsStateWithLifecycle()
    val allRefundedEscrows by viewModel.allRefundedEscrows.collectAsStateWithLifecycle()
    val allCancelledBids by viewModel.allCancelledBids.collectAsStateWithLifecycle()
    val allAdditionalCharges by viewModel.allAdditionalCharges.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val allRatings by viewModel.allRatings.collectAsStateWithLifecycle()
    val allFaqs by viewModel.allFaqsForAdmin.collectAsStateWithLifecycle()
    val recentAuditLogs by viewModel.recentAuditLogs.collectAsStateWithLifecycle()
    val adminMetrics by viewModel.firestoreAdminMetrics.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val commissionPercent by viewModel.platformCommissionPercent.collectAsStateWithLifecycle()
    val physicalCategoryRadiusKm by viewModel.physicalCategoryRadiusKm.collectAsStateWithLifecycle()
    val isPhysicalWorkEnabled by viewModel.isPhysicalWorkEnabled.collectAsStateWithLifecycle()
    val isVirtualWorkEnabled by viewModel.isVirtualWorkEnabled.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    data class AdminDrawerItem(
        val index: Int,
        val title: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector
    )

    data class AdminDrawerGroup(
        val groupTitle: String,
        val groupIcon: androidx.compose.ui.graphics.vector.ImageVector,
        val items: List<AdminDrawerItem>
    )

    val drawerGroups = listOf(
        AdminDrawerGroup(
            groupTitle = "ড্যাশবোর্ড",
            groupIcon = Icons.Default.BarChart,
            items = listOf(
                AdminDrawerItem(0, "পরিসংখ্যান ও চার্ট", Icons.Default.BarChart)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "ইউজার ব্যবস্থাপনা",
            groupIcon = Icons.Default.Group,
            items = listOf(
                AdminDrawerItem(18, "ইউজার/সলভার সার্চ", Icons.Default.Search),
                AdminDrawerItem(19, "সলভার কোটা", Icons.Default.EmojiEvents),
                AdminDrawerItem(4, "ইউজারগণ", Icons.Default.Group),
                AdminDrawerItem(1, "কেওয়াইসি", Icons.Default.VerifiedUser),
                AdminDrawerItem(12, "অ্যাক্টিভিটি লগ", Icons.Default.History)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "কাজ ও চুক্তি",
            groupIcon = Icons.Default.Assignment,
            items = listOf(
                AdminDrawerItem(5, "সমস্যাসমূহ", Icons.Default.Assignment),
                AdminDrawerItem(21, "জরুরি / ইনস্ট্যান্ট জবস", Icons.Default.FlashOn),
                AdminDrawerItem(14, "বিড বাতিলের ইতিহাস", Icons.Default.Cancel),
                AdminDrawerItem(16, "সরাসরি চুক্তি প্রজেক্ট", Icons.Default.Assignment),
                AdminDrawerItem(15, "চ্যাট মনিটরিং", Icons.Default.Chat)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "আর্থিক ব্যবস্থাপনা",
            groupIcon = Icons.Default.AccountBalanceWallet,
            items = listOf(
                AdminDrawerItem(2, "উইথড্রয়াল", Icons.Default.AccountBalanceWallet),
                AdminDrawerItem(7, "Escrow", Icons.Default.Shield),
                AdminDrawerItem(8, "অতিরিক্ত চার্জ", Icons.Default.PostAdd),
                AdminDrawerItem(9, "লেনদেন হিস্ট্রি", Icons.Default.ReceiptLong)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "কনফিগারেশন",
            groupIcon = Icons.Default.Settings,
            items = listOf(
                AdminDrawerItem(6, "ক্যাটাগরি", Icons.Default.Category),
                AdminDrawerItem(20, "রেপুটেশন ইঞ্জিন", Icons.Default.EmojiEvents),
                AdminDrawerItem(11, "সেটিংস", Icons.Default.Settings),
                AdminDrawerItem(13, "FAQ ম্যানেজমেন্ট", Icons.Default.QuestionAnswer)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "বিরোধ ব্যবস্থাপনা",
            groupIcon = Icons.Default.Gavel,
            items = listOf(
                AdminDrawerItem(22, "বিরোধ কেন্দ্র", Icons.Default.Gavel)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "যোগাযোগ",
            groupIcon = Icons.Default.NotificationsActive,
            items = listOf(
                AdminDrawerItem(3, "বিজ্ঞপ্তি প্রেরণ", Icons.Default.NotificationsActive)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "মডারেশন",
            groupIcon = Icons.Default.RateReview,
            items = listOf(
                AdminDrawerItem(10, "রিভিউ মডারেশন", Icons.Default.RateReview)
            )
        ),
        AdminDrawerGroup(
            groupTitle = "সিস্টেম / অ্যাডভান্সড",
            groupIcon = Icons.Default.Storage,
            items = listOf(
                AdminDrawerItem(17, "Firestore ডাটা এক্সপ্লোরার", Icons.Default.Storage)
            )
        )
    )

    val drawerItems = drawerGroups.flatMap { it.items }

    var expandedGroupTitles by rememberSaveable {
        val initialGroup = drawerGroups.find { group -> group.items.size > 1 && group.items.any { it.index == selectedTabIndex } }
        mutableStateOf(if (initialGroup != null) setOf(initialGroup.groupTitle) else emptySet())
    }

    // Automatically expand only the group containing the currently selected tab, and collapse if navigating to a single item
    LaunchedEffect(selectedTabIndex) {
        val currentGroup = drawerGroups.find { group -> group.items.size > 1 && group.items.any { it.index == selectedTabIndex } }
        expandedGroupTitles = if (currentGroup != null) {
            setOf(currentGroup.groupTitle)
        } else {
            emptySet()
        }
    }

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var categoryForEditDialog by remember { mutableStateOf<CategoryEntity?>(null) }
    var showAddFaqDialog by remember { mutableStateOf(false) }
    var addFaqTargetAudience by remember { mutableStateOf("USER") }
    var faqForEditDialog by remember { mutableStateOf<FaqEntity?>(null) }
    var showAdminLogoutDialog by remember { mutableStateOf(false) }
    var showFirebaseConfigDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        FirebaseSyncManager.startRealtimeListeners()
        FirebaseSyncManager.pullAllCloudDataToLocal()
    }

    if (showFirebaseConfigDialog) {
        FirebaseConfigDialog(
            viewModel = viewModel,
            onDismiss = { showFirebaseConfigDialog = false }
        )
    }

    if (showAdminLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showAdminLogoutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = SomadhanError,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "অ্যাডমিন লগআউট নিশ্চিতকরণ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Text(
                    text = "আপনি কি নিশ্চিত যে অ্যাডমিন প্যানেল থেকে লগআউট করতে চান? পুনরায় লগইন করতে অ্যাডমিন মোবাইল ও পাসওয়ার্ড প্রয়োজন হবে।",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAdminLogoutDialog = false
                        viewModel.showToast("অ্যাডমিন প্যানেল থেকে সফলভাবে লগআউট হয়েছে।")
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanError),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("admin_drawer_confirm_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("লগআউট করুন", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAdminLogoutDialog = false },
                    modifier = Modifier.testTag("admin_drawer_cancel_logout_button")
                ) {
                    Text("বাতিল", color = SomadhanTextSecondary, fontWeight = FontWeight.Medium)
                }
            },
            containerColor = SomadhanCardBg,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showAddCategoryDialog) {
        CategoryFormDialog(
            categoryToEdit = null,
            radiusKm = physicalCategoryRadiusKm,
            onDismiss = { showAddCategoryDialog = false },
            onSave = { newCategory ->
                viewModel.adminAddCategory(newCategory)
                showAddCategoryDialog = false
            }
        )
    }

    if (categoryForEditDialog != null) {
        CategoryFormDialog(
            categoryToEdit = categoryForEditDialog,
            radiusKm = physicalCategoryRadiusKm,
            onDismiss = { categoryForEditDialog = null },
            onSave = { updatedCategory ->
                viewModel.adminUpdateCategory(updatedCategory)
                categoryForEditDialog = null
            }
        )
    }

    if (showAddFaqDialog) {
        FaqFormDialog(
            faqToEdit = null,
            defaultAudience = addFaqTargetAudience,
            onDismiss = { showAddFaqDialog = false },
            onSave = { newFaq ->
                viewModel.adminAddFaq(
                    question = newFaq.question,
                    answer = newFaq.answer,
                    targetAudience = newFaq.targetAudience,
                    displayOrder = newFaq.displayOrder,
                    isActive = newFaq.isActive
                )
                showAddFaqDialog = false
            }
        )
    }

    if (faqForEditDialog != null) {
        FaqFormDialog(
            faqToEdit = faqForEditDialog,
            onDismiss = { faqForEditDialog = null },
            onSave = { updatedFaq ->
                viewModel.adminUpdateFaq(updatedFaq)
                faqForEditDialog = null
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SomadhanBg,
                drawerContentColor = SomadhanTextPrimary,
                modifier = Modifier.width(300.dp)
            ) {
                // Header section: "সমাধান" ব্র্যান্ড নাম + "অ্যাডমিন কন্ট্রোল প্যানেল" সাবটাইটেল
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(SomadhanOrange, Color(0xFFE65100))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Column {
                        Text(
                            text = "সমাধান",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "অ্যাডমিন কন্ট্রোল প্যানেল",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                Divider(color = SomadhanDivider, thickness = 1.dp)

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    drawerGroups.forEach { group ->
                        if (group.items.size == 1) {
                            val item = group.items.first()
                            val isSelected = selectedTabIndex == item.index
                            NavigationDrawerItem(
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = if (isSelected) SomadhanOrange else SomadhanTextSecondary
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.title,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                },
                                selected = isSelected,
                                onClick = {
                                    selectedTabIndex = item.index
                                    expandedGroupTitles = emptySet()
                                    coroutineScope.launch {
                                        drawerState.close()
                                    }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = SomadhanOrange.copy(alpha = 0.12f),
                                    unselectedContainerColor = Color.Transparent,
                                    selectedTextColor = SomadhanOrange,
                                    unselectedTextColor = SomadhanTextSecondary,
                                    selectedIconColor = SomadhanOrange,
                                    unselectedIconColor = SomadhanTextSecondary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .testTag("admin_drawer_item_${item.index}")
                            )
                        } else {
                            val isExpanded = expandedGroupTitles.contains(group.groupTitle)
                            val hasSelectedChild = group.items.any { it.index == selectedTabIndex }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (hasSelectedChild && !isExpanded) SomadhanOrange.copy(alpha = 0.08f) else Color.Transparent)
                                        .clickable {
                                            expandedGroupTitles = if (isExpanded) {
                                                emptySet()
                                            } else {
                                                setOf(group.groupTitle)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = group.groupIcon,
                                                contentDescription = null,
                                                tint = if (hasSelectedChild) SomadhanOrange else SomadhanTextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = group.groupTitle,
                                                fontSize = 13.sp,
                                                fontWeight = if (hasSelectedChild) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (hasSelectedChild) SomadhanOrange else SomadhanTextPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "সংকোচন করুন" else "প্রসারিত করুন",
                                            tint = if (hasSelectedChild) SomadhanOrange else SomadhanTextHint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically(),
                                    exit = shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 2.dp, bottom = 4.dp)
                                    ) {
                                        group.items.forEach { item ->
                                            val isSelected = selectedTabIndex == item.index
                                            NavigationDrawerItem(
                                                icon = {
                                                    Icon(
                                                        imageVector = item.icon,
                                                        contentDescription = item.title,
                                                        tint = if (isSelected) SomadhanOrange else SomadhanTextSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = item.title,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        fontSize = 13.sp
                                                    )
                                                },
                                                selected = isSelected,
                                                onClick = {
                                                    selectedTabIndex = item.index
                                                    expandedGroupTitles = setOf(group.groupTitle)
                                                    coroutineScope.launch {
                                                        drawerState.close()
                                                    }
                                                },
                                                colors = NavigationDrawerItemDefaults.colors(
                                                    selectedContainerColor = SomadhanOrange.copy(alpha = 0.12f),
                                                    unselectedContainerColor = Color.Transparent,
                                                    selectedTextColor = SomadhanOrange,
                                                    unselectedTextColor = SomadhanTextSecondary,
                                                    selectedIconColor = SomadhanOrange,
                                                    unselectedIconColor = SomadhanTextSecondary
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 1.dp)
                                                    .testTag("admin_drawer_item_${item.index}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Divider(color = SomadhanDivider, thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "লগআউট",
                                tint = SomadhanError
                            )
                        },
                        label = {
                            Text(
                                text = "লগআউট (Logout)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = SomadhanError
                            )
                        },
                        selected = false,
                        onClick = {
                            coroutineScope.launch {
                                drawerState.close()
                            }
                            showAdminLogoutDialog = true
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = SomadhanError.copy(alpha = 0.08f),
                            unselectedTextColor = SomadhanError,
                            unselectedIconColor = SomadhanError
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .testTag("admin_drawer_logout_item")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "মূল অ্যাপে ফিরুন",
                                tint = SomadhanTextSecondary
                            )
                        },
                        label = {
                            Text(
                                text = "মূল অ্যাপে ফিরুন",
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                        },
                        selected = false,
                        onClick = {
                            coroutineScope.launch {
                                drawerState.close()
                            }
                            onNavigateBack()
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = Color.Transparent,
                            unselectedTextColor = SomadhanTextSecondary,
                            unselectedIconColor = SomadhanTextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            val currentItem = drawerItems.find { it.index == selectedTabIndex }
                            val currentGroup = drawerGroups.find { group -> group.items.any { it.index == selectedTabIndex } }
                            Column {
                                Text(
                                    text = "অ্যাডমিন কন্ট্রোল প্যানেল",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = SomadhanTextPrimary
                                )
                                val subtitleText = if (currentGroup != null && currentGroup.items.size > 1 && currentGroup.groupTitle != currentItem?.title) {
                                    "${currentGroup.groupTitle} • ${currentItem?.title ?: ""}"
                                } else {
                                    currentItem?.title ?: "ড্যাশবোর্ড"
                                }
                                Text(
                                    text = subtitleText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SomadhanOrange,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        drawerState.open()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "মেনু খুলুন",
                                    tint = SomadhanTextPrimary
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showFirebaseConfigDialog = true },
                                modifier = Modifier.testTag("admin_top_bar_firebase_config_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Firebase প্রজেক্ট সেটিংস", tint = SomadhanOrange)
                            }
                            IconButton(
                                onClick = { viewModel.triggerCloudSync() },
                                enabled = !isRefreshing
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = SomadhanOrange, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Sync, contentDescription = "সিঙ্ক করুন", tint = SomadhanOrange)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = SomadhanBg),
                        modifier = Modifier.border(1.dp, SomadhanDivider)
                    )
                    RealtimeLocationBar(
                        locationAddress = liveLocation.address,
                        onRefresh = { viewModel.refreshLiveLocation() }
                    )
                }
            },
            containerColor = SomadhanBg
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(SomadhanBg)
            ) {
                when (selectedTabIndex) {
                    0 -> AdminStatsView(
                        metrics = adminMetrics,
                        commissionPercent = commissionPercent,
                        heldEscrows = allHeldEscrows,
                        additionalCharges = allAdditionalCharges,
                        allTransactions = allTransactions,
                        allProblems = allProblems,
                        allUsers = allUsers,
                        isRefreshing = isRefreshing,
                        onSyncClick = { viewModel.triggerCloudSync() },
                        onOpenFirebaseConfig = { showFirebaseConfigDialog = true }
                    )
                    1 -> AdminKycView(
                        users = allUsers,
                        onApproveKyc = { userId -> viewModel.adminApproveKyc(userId) },
                        onRejectKyc = { userId, reason -> viewModel.adminRejectKyc(userId, reason) },
                        onRevokeKyc = { userId, reason -> viewModel.adminRevokeKyc(userId, reason) },
                        onUpdateKycInfo = { userId, docNumber, firstName, lastName, address ->
                            viewModel.adminUpdateKycInfo(userId, docNumber, firstName, lastName, address)
                        },
                        onBulkApprove = { userIds -> viewModel.adminBulkApproveKyc(userIds) },
                        onResetKycToPending = { userId -> viewModel.adminResetKycToPending(userId) }
                    )
                    2 -> AdminWithdrawalsView(
                        withdrawals = allWithdrawals,
                        allUsers = allUsers,
                        viewModel = viewModel,
                        onUpdateStatus = { w, s, trx -> viewModel.adminUpdateWithdrawalStatus(w, s, trx) }
                    )
                    3 -> AdminManualNotificationView(
                        allUsers = allUsers,
                        allNotifications = allAdminNotifications,
                        onSendNotification = { role, title, message, type, scheduledFor, onSuccess, onError ->
                            viewModel.adminSendManualNotification(role, title, message, type, scheduledFor, onSuccess, onError)
                        },
                        onCancelScheduledNotification = { title, scheduledFor, timestamp ->
                            viewModel.adminCancelScheduledNotification(title, scheduledFor, timestamp)
                        },
                        onDeleteNotification = { title, timestamp ->
                            viewModel.adminDeleteManualNotification(title, timestamp)
                        }
                    )
                    4 -> AdminUsersView(
                        users = allUsers,
                        viewModel = viewModel,
                        onDeleteUser = { viewModel.adminDeleteUser(it) },
                        onNavigateToReputation = { userId ->
                            onNavigate(Screen.ReputationDetail.createRoute(userId))
                        }
                    )
                    5 -> AdminProblemsView(
                        problems = allProblems,
                        allUsers = allUsers,
                        viewModel = viewModel,
                        onDeleteProblem = { viewModel.adminDeleteProblem(it) }
                    )
                    6 -> AdminCategoriesView(
                        categories = allCategories,
                        radiusKm = physicalCategoryRadiusKm,
                        isPhysicalWorkEnabled = isPhysicalWorkEnabled,
                        isVirtualWorkEnabled = isVirtualWorkEnabled,
                        onSetPhysicalWorkEnabled = { viewModel.adminSetPhysicalWorkEnabled(it) },
                        onSetVirtualWorkEnabled = { viewModel.adminSetVirtualWorkEnabled(it) },
                        onAddClick = { showAddCategoryDialog = true },
                        onEditCategory = { categoryForEditDialog = it },
                        onDeleteCategory = { viewModel.adminDeleteCategory(it) },
                        onToggleActive = { categoryId, isActive ->
                            viewModel.adminToggleCategoryActive(categoryId, isActive)
                        }
                    )
                    7 -> AdminEscrowView(
                        heldEscrows = allHeldEscrows,
                        releasedEscrows = allReleasedEscrows,
                        refundedEscrows = allRefundedEscrows,
                        allUsers = allUsers,
                        viewModel = viewModel
                    )
                    8 -> AdminAdditionalChargesView(charges = allAdditionalCharges)
                    9 -> AdminTransactionsView(transactions = allTransactions)
                    10 -> AdminRatingsView(
                        ratings = allRatings,
                        onDelete = { viewModel.adminDeleteRating(it) }
                    )
                    11 -> AdminSettingsView(
                        viewModel = viewModel,
                        onLogout = onLogout
                    )
                    12 -> AdminAuditLogView(auditLogs = recentAuditLogs)
                    13 -> AdminFaqManagementView(
                        faqs = allFaqs,
                        onAddClick = { audience ->
                            addFaqTargetAudience = audience
                            showAddFaqDialog = true
                        },
                        onEditFaq = { faqForEditDialog = it },
                        onDeleteFaq = { viewModel.adminDeleteFaq(it) }
                    )
                    14 -> AdminCancelledBidsView(
                        cancelledBids = allCancelledBids,
                        allProblems = allProblems,
                        allUsers = allUsers,
                        viewModel = viewModel
                    )
                    15 -> AdminChatMonitoringView(
                        viewModel = viewModel,
                        allProblems = allProblems,
                        allUsers = allUsers
                    )
                    16 -> AdminDirectContractsView(
                        problems = allProblems,
                        allUsers = allUsers,
                        viewModel = viewModel
                    )
                    17 -> AdminFirestoreExplorerView(
                        viewModel = viewModel,
                        onLogout = onLogout
                    )
                    18 -> AdminUserLookupView(
                        allUsers = allUsers,
                        allProblems = allProblems,
                        allWithdrawals = allWithdrawals,
                        allHeldEscrows = allHeldEscrows,
                        allRefundedEscrows = allRefundedEscrows,
                        allCancelledBids = allCancelledBids,
                        allAdditionalCharges = allAdditionalCharges,
                        allTransactions = allTransactions,
                        allRatings = allRatings,
                        viewModel = viewModel,
                        onNavigate = onNavigate
                    )
                    19 -> AdminSolverQuotaView(
                        allUsers = allUsers,
                        allProblems = allProblems,
                        allTransactions = allTransactions,
                        viewModel = viewModel,
                        onNavigate = onNavigate
                    )
                    20 -> AdminReputationEngineView(
                        viewModel = viewModel
                    )
                    21 -> AdminInstantJobsView(
                        allProblems = allProblems,
                        allUsers = allUsers,
                        allCategories = allCategories,
                        allHeldEscrows = allHeldEscrows,
                        allReleasedEscrows = allReleasedEscrows,
                        allRefundedEscrows = allRefundedEscrows,
                        viewModel = viewModel,
                        onNavigate = onNavigate
                    )
                    22 -> AdminDisputeCenterView(
                        viewModel = viewModel,
                        allProblems = allProblems,
                        allUsers = allUsers
                    )
                }
            }
        }
    }
}
