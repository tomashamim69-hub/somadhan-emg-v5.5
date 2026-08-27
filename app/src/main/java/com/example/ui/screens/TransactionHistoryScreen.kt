package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val transactions by viewModel.userTransactions.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val userEscrows by viewModel.userEscrows.collectAsStateWithLifecycle()
    val allAdditionalCharges by viewModel.allAdditionalCharges.collectAsStateWithLifecycle()
    val currentUserId = currentUser?.id ?: ""
    val isSolver = currentUser?.role.equals("SOLVER", ignoreCase = true)

    LaunchedEffect(currentUser?.id) {
        viewModel.resetTransactionsPagination(currentUser?.id)
    }

    val transactionsPaged = viewModel.transactionsPaged
    var selectedTab by rememberSaveable { mutableStateOf("ALL") }

    val allTransactionsList = remember(transactions, transactionsPaged) {
        val raw = if (transactions.isNotEmpty()) transactions else transactionsPaged.toList()
        raw.distinctBy { it.id }
    }
    val sortedTransactions = remember(allTransactionsList) {
        allTransactionsList.sortedByDescending { it.timestamp }
    }
    val filteredTransactions = remember(sortedTransactions, selectedTab, isSolver) {
        if (isSolver) {
            sortedTransactions
        } else {
            when (selectedTab) {
                "PAYMENT" -> sortedTransactions.filter { it.type == "PAYMENT" || it.type.isBlank() }
                "REFUND" -> sortedTransactions.filter { it.type == "REFUND" }
                else -> sortedTransactions
            }
        }
    }

    val totalCount = sortedTransactions.size
    val paymentCount = remember(sortedTransactions) {
        sortedTransactions.count { it.type == "PAYMENT" || it.type.isBlank() }
    }
    val refundCount = remember(sortedTransactions) {
        sortedTransactions.count { it.type == "REFUND" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "সকল লেনদেনের ইতিহাস",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = SomadhanTextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("transaction_history_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = SomadhanTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SomadhanCardBg)
            )
        },
        containerColor = SomadhanBg
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(14.dp))

                // Summary Stats Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "মোট লেনদেন",
                                fontSize = 12.sp,
                                color = SomadhanTextSecondary
                            )
                            Text(
                                text = "${DistanceUtil.toBengaliDigits(totalCount.toString())} টি",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanOrange
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "ফিল্টার ফলাফল",
                                fontSize = 12.sp,
                                color = SomadhanTextSecondary
                            )
                            Text(
                                text = "${DistanceUtil.toBengaliDigits(filteredTransactions.size.toString())} টি",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )
                        }
                    }
                }

                if (!isSolver) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // Sub-tabs for regular users: "সব", "পেমেন্ট", "রিফান্ড"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedTab == "ALL",
                            onClick = { selectedTab = "ALL" },
                            label = {
                                Text(
                                    text = "সব (${DistanceUtil.toBengaliDigits(totalCount.toString())})",
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedTab == "ALL") FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SomadhanOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("transaction_history_tab_all")
                        )
                        FilterChip(
                            selected = selectedTab == "PAYMENT",
                            onClick = { selectedTab = "PAYMENT" },
                            label = {
                                Text(
                                    text = "পেমেন্ট (${DistanceUtil.toBengaliDigits(paymentCount.toString())})",
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedTab == "PAYMENT") FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SomadhanOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("transaction_history_tab_payment")
                        )
                        FilterChip(
                            selected = selectedTab == "REFUND",
                            onClick = { selectedTab = "REFUND" },
                            label = {
                                Text(
                                    text = "রিফান্ড (${DistanceUtil.toBengaliDigits(refundCount.toString())})",
                                    fontSize = 12.sp,
                                    fontWeight = if (selectedTab == "REFUND") FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SomadhanOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("transaction_history_tab_refund")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            if (filteredTransactions.isEmpty() && !viewModel.transactionsLoadingMore) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isSolver) {
                                    "এখনও কোনো লেনদেনের তথ্য নেই।"
                                } else {
                                    when (selectedTab) {
                                        "PAYMENT" -> "কোনো সম্পন্ন পেমেন্টের লেনদেন পাওয়া যায়নি।"
                                        "REFUND" -> "কোনো রিফান্ডের লেনদেন পাওয়া যায়নি।"
                                        else -> "এখনও কোনো লেনদেনের তথ্য নেই।"
                                    }
                                },
                                fontSize = 14.sp,
                                color = SomadhanTextHint
                            )
                        }
                    }
                }
            } else {
                items(filteredTransactions, key = { it.id }) { trx ->
                    val isRefund = (trx.type == "REFUND")
                    val isEarning = (currentUserId == trx.solverId && !isRefund)
                    val isUserRefund = (currentUserId == trx.userId && isRefund)
                    val isPositive = isEarning || isUserRefund
                    val displayTitle = if (isRefund) {
                        if (trx.problemTitle.isNotBlank()) "রিফান্ড: ${trx.problemTitle}" else "বাতিল কাজের রিফান্ড"
                    } else {
                        trx.problemTitle.ifBlank { "সমস্যা সমাধান লেনদেন" }
                    }

                    val escrow = userEscrows.find { it.problemId == trx.problemId }
                    val problem = allProblems.find { it.id == trx.problemId }
                    val acceptedExtraCharges = allAdditionalCharges.filter { it.problemId == trx.problemId && it.status == "ACCEPTED" }.sumOf { it.amount }

                    val extraAmt = if (trx.extraAmount > 0.0) {
                        trx.extraAmount
                    } else if (escrow != null && escrow.extraAmount > 0.0) {
                        escrow.extraAmount
                    } else if (acceptedExtraCharges > 0.0) {
                        acceptedExtraCharges
                    } else if (problem != null && problem.releaseRequestExtraAmount > 0.0) {
                        problem.releaseRequestExtraAmount
                    } else {
                        0.0
                    }

                    val baseBidAmt = if (trx.baseAmount > 0.0) {
                        trx.baseAmount
                    } else if (escrow != null && escrow.baseAmount > 0.0) {
                        escrow.baseAmount
                    } else if (problem?.acceptedAmount != null && problem.acceptedAmount > 0.0) {
                        problem.acceptedAmount
                    } else {
                        (trx.grossAmount - extraAmt).coerceAtLeast(0.0)
                    }

                    val finalExtra = if (trx.extraAmount > 0.0) {
                        trx.extraAmount
                    } else if (extraAmt > 0.0 && baseBidAmt + extraAmt == trx.grossAmount) {
                        extraAmt
                    } else if (trx.grossAmount > baseBidAmt && baseBidAmt > 0.0) {
                        (trx.grossAmount - baseBidAmt)
                    } else {
                        extraAmt
                    }
                    val finalBid = if (trx.baseAmount > 0.0) {
                        trx.baseAmount
                    } else {
                        (trx.grossAmount - finalExtra).coerceAtLeast(0.0)
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isRefund -> Color(0xFF2563EB).copy(alpha = 0.12f)
                                                    isEarning -> SomadhanSuccess.copy(alpha = 0.12f)
                                                    else -> SomadhanOrange.copy(alpha = 0.12f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                isRefund -> Icons.Default.MonetizationOn
                                                isEarning -> Icons.Default.MonetizationOn
                                                else -> Icons.Default.ReceiptLong
                                            },
                                            contentDescription = null,
                                            tint = when {
                                                isRefund -> Color(0xFF2563EB)
                                                isEarning -> SomadhanSuccess
                                                else -> SomadhanOrange
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = displayTitle,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SomadhanTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isRefund) "রিফান্ড আইডি: ${trx.id.take(12)}" else "আইডি: ${trx.id.take(12)}",
                                            fontSize = 11.sp,
                                            color = SomadhanTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isPositive) "+ " else "- "}৳ ${DistanceUtil.toBengaliDigits(if (isEarning) trx.netAmount else trx.grossAmount)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPositive) SomadhanSuccess else SomadhanOrange
                                    )
                                    Text(
                                        text = Formatters.formatDateTimeBengali(trx.timestamp),
                                        fontSize = 10.sp,
                                        color = SomadhanTextHint
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Breakdown section with Bid Amount, Extra Amount, and Total Amount
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .border(0.5.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isRefund) "ফেরত মূল অংশ: ৳${DistanceUtil.toBengaliDigits(finalBid)}" else "বিড চুক্তি মূল্য: ৳${DistanceUtil.toBengaliDigits(finalBid)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SomadhanTextPrimary
                                    )
                                    if (finalExtra > 0.0) {
                                        Text(
                                            text = if (isRefund) "ফেরত অতিরিক্ত বিল: +৳${DistanceUtil.toBengaliDigits(finalExtra)}" else "অতিরিক্ত বিল: +৳${DistanceUtil.toBengaliDigits(finalExtra)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isRefund) Color(0xFF2563EB) else SomadhanOrange
                                        )
                                    } else {
                                        Text(
                                            text = if (isRefund) "অতিরিক্ত বিল: ৳০" else "অতিরিক্ত বিল: ৳০",
                                            fontSize = 11.sp,
                                            color = SomadhanTextSecondary
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (isRefund) "মোট রিফান্ড: ৳${DistanceUtil.toBengaliDigits(trx.grossAmount)}" else "সর্বমোট লেনদেন: ৳${DistanceUtil.toBengaliDigits(trx.grossAmount)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPositive) SomadhanSuccess else Color(0xFF1E293B)
                                    )
                                    if (isEarning) {
                                        val effectiveBaseAmt = if (trx.baseAmount > 0.0) trx.baseAmount else (trx.grossAmount - trx.extraAmount).coerceAtLeast(0.0)
                                        val effectiveBaseComm = if (trx.baseCommissionAmount > 0.0 || trx.wasFreeQuotaJob) trx.baseCommissionAmount else (trx.commissionAmount - trx.extraCommissionAmount).coerceAtLeast(0.0)
                                        if (effectiveBaseAmt > 0.0) {
                                            val basePercent = if (effectiveBaseAmt > 0.0) (effectiveBaseComm / effectiveBaseAmt) * 100.0 else 0.0
                                            Text(
                                                text = "বেস কমিশন (${DistanceUtil.toBengaliDigits(basePercent)}%): " +
                                                    "-৳${DistanceUtil.toBengaliDigits(effectiveBaseComm)}" +
                                                    (if (trx.wasFreeQuotaJob) "  🆓 কমিশন-ফ্রি জব" else ""),
                                                fontSize = 11.sp,
                                                color = if (trx.wasFreeQuotaJob) SomadhanSuccess else Color(0xFF64748B)
                                            )
                                        }
                                        if (trx.extraAmount > 0.0) {
                                            val extraPercent = (trx.extraCommissionAmount / trx.extraAmount) * 100.0
                                            Text(
                                                text = "অতিরিক্ত বিল কমিশন (${DistanceUtil.toBengaliDigits(extraPercent)}%" +
                                                    (if (trx.extraCommissionApplied) ", ছাড় প্রযোজ্য" else "") + "): " +
                                                    "-৳${DistanceUtil.toBengaliDigits(trx.extraCommissionAmount)}",
                                                fontSize = 11.sp,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                        Text(
                                            text = "মোট কমিশন: -৳${DistanceUtil.toBengaliDigits(trx.commissionAmount)} " +
                                                "(নিট প্রাপ্তি: ৳${DistanceUtil.toBengaliDigits(trx.netAmount)})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SomadhanTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Infinite Scroll Footer
                if (viewModel.transactionsHasMore) {
                    item {
                        LaunchedEffect(Unit) {
                            viewModel.loadNextTransactionsPage()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (viewModel.transactionsLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = SomadhanOrange
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}
