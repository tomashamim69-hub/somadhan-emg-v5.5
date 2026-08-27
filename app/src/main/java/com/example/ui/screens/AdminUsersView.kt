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
fun AdminUsersView(
    users: List<com.example.data.entity.UserEntity>,
    viewModel: SomadhanViewModel,
    onDeleteUser: (String) -> Unit,
    onNavigateToReputation: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortByLowestReputation by remember { mutableStateOf(false) }
    var selectedRoleFilter by remember { mutableStateOf("ALL") }
    var selectedUserForReputation by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }

    // Dialog & Menu states
    var expandedMenuUserId by remember { mutableStateOf<String?>(null) }
    var userForBanToggle by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForRestrictToggle by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForBalanceAdjust by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForRoleChange by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForReputationAdjust by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForPasswordReset by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }
    var userForDeleteConfirm by remember { mutableStateOf<com.example.data.entity.UserEntity?>(null) }

    // Balance form inputs
    var balanceAmountInput by remember { mutableStateOf("") }
    var isBalanceAddition by remember { mutableStateOf(true) }
    var balanceReasonInput by remember { mutableStateOf("") }

    // Role form inputs
    var selectedNewRole by remember { mutableStateOf("USER") }

    // Reputation form inputs
    var repScoreChangeInput by remember { mutableStateOf("") }
    var isRepAddition by remember { mutableStateOf(true) }
    var repNoteInput by remember { mutableStateOf("") }

    var newPasswordInput by remember { mutableStateOf("") }

    val filteredAndSortedUsers = remember(users, sortByLowestReputation, selectedRoleFilter, searchQuery) {
        val query = searchQuery.trim().lowercase()
        val filtered = users.filter { user ->
            val matchesRole = when (selectedRoleFilter) {
                "USER" -> user.role.equals("USER", ignoreCase = true)
                "SOLVER" -> user.role.equals("SOLVER", ignoreCase = true)
                else -> true
            }
            val matchesQuery = query.isEmpty() ||
                user.name.lowercase().contains(query) ||
                user.phone.lowercase().contains(query) ||
                user.email.lowercase().contains(query) ||
                user.displayUid.lowercase().contains(query) ||
                user.id.lowercase().contains(query)

            matchesRole && matchesQuery
        }
        if (sortByLowestReputation) {
            filtered.sortedBy { it.reputationScore }
        } else {
            filtered.sortedByDescending { it.createdAt }
        }
    }

    val pageSize = 10
    var currentPage by remember { mutableIntStateOf(1) }

    LaunchedEffect(searchQuery, selectedRoleFilter, sortByLowestReputation) {
        currentPage = 1
    }

    val totalPages = maxOf(1, (filteredAndSortedUsers.size + pageSize - 1) / pageSize)
    val safePage = currentPage.coerceIn(1, totalPages)
    val paginatedUsers = remember(filteredAndSortedUsers, safePage, pageSize) {
        val fromIndex = (safePage - 1) * pageSize
        if (fromIndex >= filteredAndSortedUsers.size) {
            emptyList()
        } else {
            filteredAndSortedUsers.subList(fromIndex, minOf(fromIndex + pageSize, filteredAndSortedUsers.size))
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(safePage) {
        listState.scrollToItem(0)
    }

    // 1. Ban Toggle Confirmation Dialog
    if (userForBanToggle != null) {
        val target = userForBanToggle!!
        val isCurrentlyBanned = target.isBanned
        AlertDialog(
            onDismissRequest = { userForBanToggle = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isCurrentlyBanned) Icons.Default.CheckCircle else Icons.Default.Cancel,
                        contentDescription = null,
                        tint = if (isCurrentlyBanned) SomadhanSuccess else SomadhanError
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCurrentlyBanned) "ব্যান প্রত্যাহার করুন" else "ব্যবহারকারীকে ব্যান করুন",
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )
                }
            },
            text = {
                Text(
                    text = if (isCurrentlyBanned)
                        "আপনি কি নিশ্চিত যে '${target.name}'-এর ওপর থেকে ব্যান নিষেধাজ্ঞা প্রত্যাহার করতে চান? ব্যবহারকারী পুনরায় স্বাভাবিকভাবে অ্যাপ ব্যবহার করতে পারবেন।"
                    else
                        "আপনি কি নিশ্চিত যে '${target.name}'-কে ব্যান করতে চান? ব্যান করা অবস্থায় ব্যবহারকারী কোনো সমাধান পোস্ট বা বিড করতে পারবেন না।",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminSetBanned(target.id, !isCurrentlyBanned)
                        userForBanToggle = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCurrentlyBanned) SomadhanSuccess else SomadhanError
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isCurrentlyBanned) "আনব্যান করুন" else "হ্যাঁ, ব্যান করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForBanToggle = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 2. Restrict Toggle Confirmation Dialog
    if (userForRestrictToggle != null) {
        val target = userForRestrictToggle!!
        val isCurrentlyRestricted = target.isRestricted
        AlertDialog(
            onDismissRequest = { userForRestrictToggle = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isCurrentlyRestricted) Icons.Default.Check else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isCurrentlyRestricted) SomadhanSuccess else SomadhanOrange
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCurrentlyRestricted) "সীমাবদ্ধতা প্রত্যাহার করুন" else "অ্যাকাউন্ট রেস্ট্রিক্ট করুন",
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )
                }
            },
            text = {
                Text(
                    text = if (isCurrentlyRestricted)
                        "আপনি কি নিশ্চিত যে '${target.name}'-এর অ্যাকাউন্টের সীমাবদ্ধতা (Restriction) প্রত্যাহার করতে চান?"
                    else
                        "আপনি কি নিশ্চিত যে '${target.name}'-এর অ্যাকাউন্ট রেস্ট্রিক্ট করতে চান? এর ফলে ব্যবহারকারীর কিছু কার্যকলাপ সীমিত করা হবে।",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminSetRestricted(target.id, !isCurrentlyRestricted)
                        userForRestrictToggle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(if (isCurrentlyRestricted) "সীমাবদ্ধতা তুলুন" else "হ্যাঁ, রেস্ট্রিক্ট করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForRestrictToggle = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 3. Balance Adjustment Dialog
    if (userForBalanceAdjust != null) {
        val target = userForBalanceAdjust!!
        AlertDialog(
            onDismissRequest = { userForBalanceAdjust = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = SomadhanOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ব্যালেন্স সমন্বয় - ${target.name}", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = "বর্তমান ব্যালেন্স: ৳ ${target.balance.toInt()}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isBalanceAddition = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isBalanceAddition) SomadhanSuccess else SomadhanCardBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (isBalanceAddition) SomadhanSuccess else SomadhanDivider, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "+ যোগ করুন",
                                color = if (isBalanceAddition) Color.White else SomadhanTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { isBalanceAddition = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isBalanceAddition) SomadhanError else SomadhanCardBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (!isBalanceAddition) SomadhanError else SomadhanDivider, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "- কর্তন করুন",
                                color = if (!isBalanceAddition) Color.White else SomadhanTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = balanceAmountInput,
                        onValueChange = { balanceAmountInput = it },
                        label = { Text("টাকার পরিমাণ (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = balanceReasonInput,
                        onValueChange = { balanceReasonInput = it },
                        label = { Text("কারণ (যেমন: রিফান্ড, বোনাস, জরিমানা)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = balanceAmountInput.trim().toDoubleOrNull()
                        if (amount != null && amount > 0) {
                            val reason = balanceReasonInput.trim().ifBlank { if (isBalanceAddition) "অ্যাডমিন কর্তৃক ব্যালেন্স ক্রেডিট" else "অ্যাডমিন কর্তৃক ব্যালেন্স ডেবিট" }
                            viewModel.adminAdjustBalance(target.id, amount, isBalanceAddition, reason)
                            userForBalanceAdjust = null
                        } else {
                            viewModel.showToast("অনুগ্রহ করে সঠিক টাকার পরিমাণ প্রদান করুন")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("সংরক্ষণ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForBalanceAdjust = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 4. Role Change Dialog
    if (userForRoleChange != null) {
        val target = userForRoleChange!!
        val roles = listOf(
            Triple("USER", "গ্রাহক (Customer / Problem Poster)", "সমস্যা পোস্ট ও সমাধান গ্রহণ করতে পারেন"),
            Triple("SOLVER", "সমাধানকারী (Solver / Service Provider)", "সমস্যা সমাধান ও বিড পেশ করতে পারেন"),
            Triple("ADMIN", "অ্যাডমিন (System Administrator)", "সম্পূর্ণ অ্যাডমিন কন্ট্রোল ও ম্যানেজমেন্ট সুবিধা")
        )
        AlertDialog(
            onDismissRequest = { userForRoleChange = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = SomadhanInfo)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("রোল পরিবর্তন - ${target.name}", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = "ব্যবহারকারীর নতুন ভূমিকা নির্বাচন করুন:",
                        fontSize = 12.sp,
                        color = SomadhanTextSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    roles.forEach { (roleKey, roleTitle, roleDesc) ->
                        val isSelected = selectedNewRole == roleKey
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) SomadhanOrangeLight else SomadhanCardBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(
                                    1.dp,
                                    if (isSelected) SomadhanOrange else SomadhanDivider,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedNewRole = roleKey }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedNewRole = roleKey },
                                    colors = RadioButtonDefaults.colors(selectedColor = SomadhanOrange)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Column {
                                    Text(
                                        text = roleTitle,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) SomadhanOrange else SomadhanTextPrimary
                                    )
                                    Text(text = roleDesc, fontSize = 11.sp, color = SomadhanTextSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminChangeRole(target.id, selectedNewRole)
                        userForRoleChange = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("পরিবর্তন নিশ্চিত করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForRoleChange = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 5. Reputation Adjustment Dialog
    if (userForReputationAdjust != null) {
        val target = userForReputationAdjust!!
        AlertDialog(
            onDismissRequest = { userForReputationAdjust = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = SomadhanOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("রেপুটেশন সমন্বয় - ${target.name}", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = "বর্তমান রেপুটেশন স্কোর: ${target.reputationScore.toInt()} / ১০০",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isRepAddition = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRepAddition) SomadhanSuccess else SomadhanCardBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (isRepAddition) SomadhanSuccess else SomadhanDivider, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "+ স্কোর বৃদ্ধি",
                                color = if (isRepAddition) Color.White else SomadhanTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { isRepAddition = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isRepAddition) SomadhanError else SomadhanCardBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (!isRepAddition) SomadhanError else SomadhanDivider, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "- স্কোর হ্রাস",
                                color = if (!isRepAddition) Color.White else SomadhanTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = repScoreChangeInput,
                        onValueChange = { repScoreChangeInput = it },
                        label = { Text("স্কোর পরিবর্তনের পরিমাণ (যেমন: ৫, ১০)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = repNoteInput,
                        onValueChange = { repNoteInput = it },
                        label = { Text("পরিবর্তনের বিবরণ / নোট") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val score = repScoreChangeInput.trim().toDoubleOrNull()
                        if (score != null && score > 0) {
                            val change = if (isRepAddition) score else -score
                            val note = repNoteInput.trim().ifBlank { "অ্যাডমিন কর্তৃক রেপুটেশন সমন্বয়" }
                            viewModel.adminAdjustReputation(target.id, change, note)
                            userForReputationAdjust = null
                        } else {
                            viewModel.showToast("অনুগ্রহ করে সঠিক স্কোর মান প্রদান করুন")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("সংরক্ষণ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForReputationAdjust = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 6. Password Reset Dialog
    if (userForPasswordReset != null) {
        val target = userForPasswordReset!!
        AlertDialog(
            onDismissRequest = { userForPasswordReset = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = SomadhanOrange)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("পাসওয়ার্ড রিসেট - ${target.name}", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = "এই ব্যবহারকারীর জন্য একটি নতুন পাসওয়ার্ড সেট করুন। ইউজার পরবর্তীতে এই পাসওয়ার্ড দিয়ে লগইন করতে পারবেন।",
                        fontSize = 12.sp,
                        color = SomadhanTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { newPasswordInput = it },
                        label = { Text("নতুন পাসওয়ার্ড (কমপক্ষে ৮ অক্ষর)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val plainPass = newPasswordInput.trim()
                        if (plainPass.length >= 8) {
                            viewModel.adminResetUserPassword(target.id, plainPass)
                            userForPasswordReset = null
                        } else {
                            viewModel.showToast("পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("রিসেট সম্পন্ন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForPasswordReset = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    // 7. Delete User Confirmation Dialog
    if (userForDeleteConfirm != null) {
        val target = userForDeleteConfirm!!
        AlertDialog(
            onDismissRequest = { userForDeleteConfirm = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = SomadhanError)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ব্যবহারকারী মুছে ফেলুন", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                }
            },
            text = {
                Text(
                    text = "আপনি কি নিশ্চিত যে '${target.name}' ব্যবহারকারীর অ্যাকাউন্টটি স্থায়ীভাবে মুছে ফেলতে চান? এই ক্রিয়াটি আর পূর্বাবস্থায় ফিরিয়ে আনা যাবে না।",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target.id)
                        userForDeleteConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanError),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { userForDeleteConfirm = null }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    if (selectedUserForReputation != null) {
        val targetUser = selectedUserForReputation!!
        val reputationEvents by viewModel.getRecentReputationEvents(targetUser.id, limit = 20)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { selectedUserForReputation = null },
            sheetState = sheetState,
            containerColor = SomadhanBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = targetUser.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )
                            RoleBadge(role = targetUser.role)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "রেপুটেশন হিস্ট্রি (সাম্প্রতিক ২০টি)",
                            fontSize = 12.sp,
                            color = SomadhanTextSecondary
                        )
                    }
                    ReputationBadge(score = targetUser.reputationScore)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Divider(color = SomadhanDivider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(10.dp))

                if (reputationEvents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "কোনো রেপুটেশন ইভেন্ট হিস্ট্রি পাওয়া যায়নি।",
                            fontSize = 13.sp,
                            color = SomadhanTextHint
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(reputationEvents, key = { it.id }) { event ->
                            val isPositive = event.scoreChange >= 0
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isPositive) SomadhanSuccess.copy(alpha = 0.3f) else SomadhanError.copy(alpha = 0.3f),
                                        RoundedCornerShape(8.dp)
                                    )
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when (event.eventType) {
                                                "KYC_APPROVED" -> "KYC অনুমোদন"
                                                "PROBLEM_COMPLETED" -> "কাজ সম্পন্ন"
                                                "RATING_5_STAR" -> "৫ স্টার রেটিং"
                                                "RATING_LOW" -> "কম রেটিং"
                                                "EXTRA_CHARGE_ACCEPTED" -> "অতিরিক্ত চার্জ গৃহীত"
                                                "EXTRA_CHARGE_REJECTED" -> "অতিরিক্ত চার্জ প্রত্যাখ্যাত"
                                                "ADMIN_ADJUSTMENT" -> "অ্যাডমিন অ্যাডজাস্টমেন্ট"
                                                else -> event.eventType
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SomadhanTextPrimary
                                        )

                                        Text(
                                            text = if (event.scoreChange > 0) "+${event.scoreChange}" else "${event.scoreChange}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPositive) SomadhanSuccess else SomadhanError
                                        )
                                    }

                                    if (event.note.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = event.note,
                                            fontSize = 11.sp,
                                            color = SomadhanTextSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${Formatters.formatDateBengali(event.createdAt)} (${Formatters.formatTimeAgo(event.createdAt)})",
                                            fontSize = 10.sp,
                                            color = SomadhanTextHint
                                        )
                                        Text(
                                            text = "পরিবর্তন পরবর্তী স্কোর: ${DistanceUtil.toBengaliDigits(event.scoreAfter.toInt().toString())}",
                                            fontSize = 10.sp,
                                            color = SomadhanTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        val uid = targetUser.id
                        selectedUserForReputation = null
                        onNavigateToReputation(uid)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SomadhanOrange),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SomadhanOrange)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "সম্পূর্ণ রেপুটেশন বিস্তারিত পেজ দেখুন ↗",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SomadhanOrange
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SomadhanBg),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ব্যবহারকারী তালিকা (${DistanceUtil.toBengaliDigits(filteredAndSortedUsers.size.toString())} জন)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sortByLowestReputation) SomadhanOrangeLight else SomadhanCardBg)
                            .border(1.dp, if (sortByLowestReputation) SomadhanOrange else SomadhanDivider, RoundedCornerShape(8.dp))
                            .clickable { sortByLowestReputation = !sortByLowestReputation }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                tint = if (sortByLowestReputation) SomadhanOrange else SomadhanTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (sortByLowestReputation) "কম রেপুটেশন আগে ✓" else "সবচেয়ে কম রেপুটেশন আগে",
                                fontSize = 11.sp,
                                fontWeight = if (sortByLowestReputation) FontWeight.Bold else FontWeight.Normal,
                                color = if (sortByLowestReputation) SomadhanOrange else SomadhanTextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("UID, নাম, ফোন বা ইমেইল দিয়ে সার্চ করুন...", fontSize = 12.sp, color = SomadhanTextHint) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = SomadhanTextSecondary, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "মুছুন", tint = SomadhanTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SomadhanOrange,
                        unfocusedBorderColor = SomadhanDivider,
                        focusedContainerColor = SomadhanCardBg,
                        unfocusedContainerColor = SomadhanCardBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "সকল", "USER" to "গ্রাহক", "SOLVER" to "সমাধানকারী").forEach { (roleKey, roleLabel) ->
                        val isSelected = selectedRoleFilter == roleKey
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) SomadhanOrange else SomadhanCardBg)
                                .border(1.dp, if (isSelected) SomadhanOrange else SomadhanDivider, RoundedCornerShape(16.dp))
                                .clickable { selectedRoleFilter = roleKey }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = roleLabel,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else SomadhanTextSecondary
                            )
                        }
                    }
                }
            }
        }

        if (filteredAndSortedUsers.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("কোনো ইউজার পাওয়া যায়নি", fontSize = 13.sp, color = SomadhanTextHint)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(paginatedUsers, key = { it.id }) { user ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                        .clickable { selectedUserForReputation = user }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(user.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SomadhanTextPrimary)
                                RoleBadge(role = user.role)

                                if (user.isBanned) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SomadhanErrorLight)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "ব্যানড",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SomadhanError
                                        )
                                    }
                                }

                                if (user.isRestricted) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFFEF3C7))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "রেস্ট্রিক্টেড",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD97706)
                                        )
                                    }
                                }

                                if (user.isVerifiedBadge) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "ভেরিফাইড ব্যবহারকারী",
                                        tint = SomadhanInfo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier.clickable {
                                        onNavigateToReputation(user.id)
                                    }
                                ) {
                                    ReputationBadge(score = user.reputationScore)
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            val displayUidText = if (user.displayUid.isNotBlank()) user.displayUid else user.id
                            Text("UID: $displayUidText | ফোন: ${user.phone}", fontSize = 11.sp, color = SomadhanOrange, fontWeight = FontWeight.SemiBold)
                            Text("ইমেইল: ${user.email} | ঠিকানা: ${user.address}", fontSize = 11.sp, color = SomadhanTextSecondary)
                            Text("ব্যালেন্স: ৳ ${user.balance.toInt()}", fontSize = 11.sp, color = SomadhanTextHint)
                            
                            // Account creation exact date and time
                            if (user.createdAt > 0) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = SomadhanTextHint,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "অ্যাকাউন্ট তৈরি: ${Formatters.formatDateTimeBengali(user.createdAt)} (${Formatters.formatTimeAgo(user.createdAt)})",
                                        fontSize = 10.sp,
                                        color = SomadhanTextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("রেপুটেশন হিস্ট্রি দেখতে ট্যাপ করুন ℹ️", fontSize = 10.sp, color = SomadhanInfo)
                                Text(
                                    text = "• বিস্তারিত পেজ ↗",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SomadhanOrange,
                                    modifier = Modifier.clickable { onNavigateToReputation(user.id) }
                                )
                            }
                        }

                        // More Actions Dropdown Menu
                        Box {
                            IconButton(onClick = { expandedMenuUserId = user.id }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "অ্যাকশন অপশন", tint = SomadhanTextSecondary)
                            }

                            DropdownMenu(
                                expanded = expandedMenuUserId == user.id,
                                onDismissRequest = { expandedMenuUserId = null },
                                modifier = Modifier.background(SomadhanCardBg)
                            ) {
                                // 1. ব্যান / আনব্যান
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (user.isBanned) "আনব্যান করুন" else "ব্যান করুন",
                                            color = if (user.isBanned) SomadhanSuccess else SomadhanError,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (user.isBanned) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = if (user.isBanned) SomadhanSuccess else SomadhanError,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForBanToggle = user
                                    }
                                )

                                // 2. রেস্ট্রিক্ট / রেস্ট্রিকশন প্রত্যাহার
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (user.isRestricted) "রেস্ট্রিকশন তুলুন" else "রেস্ট্রিক্ট করুন",
                                            color = SomadhanTextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (user.isRestricted) Icons.Default.Check else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (user.isRestricted) SomadhanSuccess else Color(0xFFD97706),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForRestrictToggle = user
                                    }
                                )

                                // 3. ভেরিফাইড ব্যাজ
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (user.isVerifiedBadge) "ভেরিফাইড ব্যাজ সরান" else "ভেরিফাইড ব্যাজ দিন",
                                            color = SomadhanTextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = null,
                                            tint = if (user.isVerifiedBadge) SomadhanTextHint else SomadhanInfo,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        viewModel.adminSetVerifiedBadge(user.id, !user.isVerifiedBadge)
                                    }
                                )

                                // 4. ব্যালেন্স সমন্বয়
                                DropdownMenuItem(
                                    text = { Text("ব্যালেন্স সমন্বয় করুন", color = SomadhanTextPrimary, fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = SomadhanOrange, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForBalanceAdjust = user
                                        balanceAmountInput = ""
                                        isBalanceAddition = true
                                        balanceReasonInput = ""
                                    }
                                )

                                // 5. রোল পরিবর্তন
                                DropdownMenuItem(
                                    text = { Text("রোল পরিবর্তন করুন", color = SomadhanTextPrimary, fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = SomadhanInfo, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForRoleChange = user
                                        selectedNewRole = user.role
                                    }
                                )

                                // 6. রেপুটেশন সমন্বয়
                                DropdownMenuItem(
                                    text = { Text("রেপুটেশন সমন্বয় করুন", color = SomadhanTextPrimary, fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(Icons.Default.TrendingUp, contentDescription = null, tint = SomadhanOrange, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForReputationAdjust = user
                                        repScoreChangeInput = ""
                                        isRepAddition = true
                                        repNoteInput = ""
                                    }
                                )

                                // 7. পাসওয়ার্ড রিসেট
                                DropdownMenuItem(
                                    text = { Text("পাসওয়ার্ড রিসেট করুন", color = SomadhanTextPrimary, fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = SomadhanOrange, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        expandedMenuUserId = null
                                        userForPasswordReset = user
                                        newPasswordInput = ""
                                    }
                                )

                                if (user.role != "ADMIN") {
                                    Divider(color = SomadhanDivider, thickness = 0.5.dp)

                                    // 8. মুছে ফেলুন
                                    DropdownMenuItem(
                                        text = { Text("মুছে ফেলুন", color = SomadhanError, fontWeight = FontWeight.SemiBold) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = SomadhanError, modifier = Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            expandedMenuUserId = null
                                            userForDeleteConfirm = user
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        // Pagination Controls at bottom (Fixed)
        if (filteredAndSortedUsers.isNotEmpty()) {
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পূর্ববর্তী", modifier = Modifier.size(13.dp))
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
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "পরবর্তী", modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}
