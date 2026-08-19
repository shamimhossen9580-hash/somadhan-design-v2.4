package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.ProblemEntity
import com.example.ui.components.NotificationBottomSheet
import com.example.ui.components.handleSomadhanNotification
import com.example.ui.components.SomadhanBottomNav
import com.example.ui.components.SomadhanPullToRefresh
import com.example.ui.components.SomadhanTopBar
import com.example.ui.components.StatCard
import com.example.ui.components.StatusBadge
import com.example.ui.navigation.Screen
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    viewModel: SomadhanViewModel,
    onNavigate: (String) -> Unit,
    onNavigateToCompletedJobs: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
    onAdminClick: () -> Unit,
    onProblemClick: ((String) -> Unit)? = null
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val isLocationUpdating by viewModel.isLocationUpdating.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    var showNotificationsSheet by remember { mutableStateOf(false) }
    val isSolver = currentUser?.role == "SOLVER"

    if (showNotificationsSheet) {
        NotificationBottomSheet(
            notifications = notifications,
            onDismiss = { showNotificationsSheet = false },
            onMarkAllAsRead = { viewModel.markAllNotificationsRead() },
            onMarkAsRead = { notifId -> viewModel.markNotificationRead(notifId) },
            onNotificationItemClick = { notif ->
                showNotificationsSheet = false
                handleSomadhanNotification(
                    notif = notif,
                    onNavigate = onNavigate,
                    onProblemClick = onProblemClick
                )
            },
            isSolver = isSolver
        )
    }

    Scaffold(
        topBar = {
            SomadhanTopBar(
                title = if (isSolver) "সলভার ড্যাশবোর্ড" else "ইউজার ড্যাশবোর্ড",
                currentUser = currentUser,
                unreadCount = unreadCount,
                onNotificationClick = { showNotificationsSheet = true },
                onAdminClick = null,
                onReputationClick = {
                    currentUser?.id?.let { uid ->
                        onNavigate(Screen.ReputationDetail.createRoute(uid))
                    }
                },
                locationAddress = liveLocation.address,
                onLocationRefresh = { viewModel.refreshLiveLocation() },
                isLocationUpdating = isLocationUpdating
            )
        },
        bottomBar = {
            val platformSettings by viewModel.allPlatformSettings.collectAsStateWithLifecycle()
            val isWalletEnabled = platformSettings.find { it.key == "menu_wallet_enabled" }?.value != "false"
            SomadhanBottomNav(
                currentRoute = "dashboard",
                isSolver = isSolver,
                isWalletEnabled = isWalletEnabled,
                onNavigate = onNavigate
            )
        },
        containerColor = SomadhanBg
    ) { paddingValues ->
        SomadhanPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshData() },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(SomadhanBg)
        ) {
            if (isSolver) {
                SolverDashboardContent(
                    viewModel = viewModel,
                    onNavigateToCompletedJobs = onNavigateToCompletedJobs,
                    onNavigateToWithdraw = onNavigateToWithdraw,
                    onProblemClick = { problemId ->
                        if (onProblemClick != null) {
                            onProblemClick(problemId)
                        } else {
                            onNavigate(Screen.ProblemDetail.createRoute(problemId))
                        }
                    }
                )
            } else {
                UserDashboardContent(
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
fun UserDashboardContent(viewModel: SomadhanViewModel) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()

    val userBlue = Color(0xFF1D4ED8)
    val userBlueLight = Color(0xFFEFF6FF)

    val myProblems = allProblems.filter { it.userId == currentUser?.id }
    val totalPosts = myProblems.size
    val completedProblems = myProblems.filter { it.status == "COMPLETED" }
    val totalSpent = completedProblems.sumOf { it.acceptedAmount ?: 0.0 }
    val inProgressCount = myProblems.count { it.status == "IN_PROGRESS" }
    val openCount = myProblems.count { it.status == "OPEN" }

    // Category breakdown
    val categoryCounts = myProblems.groupBy { it.categoryName }.mapValues { it.value.size }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Text(
                text = "আপনার পরিসংখ্যান ও সারাংশ",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Stat Cards Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "মোট পোস্ট",
                    value = DistanceUtil.toBengaliDigits(totalPosts.toString()),
                    subtitle = "পোস্টকৃত সমস্যা",
                    icon = Icons.Default.PostAdd,
                    iconColor = userBlue,
                    modifier = Modifier.weight(1f)
                )

                StatCard(
                    title = "মোট সম্পন্ন",
                    value = DistanceUtil.toBengaliDigits(completedProblems.size.toString()),
                    subtitle = "সফল সমাধান",
                    icon = Icons.Default.CheckCircle,
                    iconColor = SomadhanSuccess,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "চলমান কাজ",
                    value = DistanceUtil.toBengaliDigits(inProgressCount.toString()),
                    subtitle = "প্রক্রিয়াধীন",
                    icon = Icons.Default.Equalizer,
                    iconColor = SomadhanInfo,
                    modifier = Modifier.weight(1f)
                )

                StatCard(
                    title = "মোট ব্যয়",
                    value = Formatters.formatTaka(totalSpent),
                    subtitle = "পরিশোধিত অর্থ",
                    icon = Icons.Default.MonetizationOn,
                    iconColor = userBlue,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Category Distribution / Bar Chart
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ক্যাটাগরি অনুযায়ী পোস্ট বিভাজন",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (categoryCounts.isEmpty()) {
                        Text(
                            text = "এখনো কোনো পোস্ট করেননি।",
                            fontSize = 13.sp,
                            color = SomadhanTextHint
                        )
                    } else {
                        categoryCounts.forEach { (catName, count) ->
                            val progress = if (totalPosts > 0) count.toFloat() / totalPosts.toFloat() else 0f
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = catName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SomadhanTextPrimary
                                    )
                                    Text(
                                        text = "${DistanceUtil.toBengaliDigits(count.toString())} টি (${(progress * 100).toInt()}%)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = userBlue
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = userBlue,
                                    trackColor = userBlueLight,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Composable
fun SolverDashboardContent(
    viewModel: SomadhanViewModel,
    onNavigateToCompletedJobs: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
    onProblemClick: (String) -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val solverBids by viewModel.solverBids.collectAsStateWithLifecycle()
    val completedJobs by viewModel.solverCompletedJobs.collectAsStateWithLifecycle()
    val dismissedReminderIds by viewModel.dismissedReminderIds.collectAsStateWithLifecycle()
    val givenRatings by viewModel.solverGivenReviews.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val ratedProblemIds = remember(givenRatings) {
        givenRatings.filter { it.raterRole == "SOLVER" }.map { it.problemId }.toSet()
    }
    val pendingRatingJobs = remember(completedJobs, ratedProblemIds, dismissedReminderIds) {
        completedJobs.filter { job ->
            job.id !in ratedProblemIds && job.id !in dismissedReminderIds
        }.sortedBy { it.completedAt }
    }

    val totalBids = solverBids.size
    val wonBids = solverBids.count { it.status == "ACCEPTED" }
    val winRate = if (totalBids > 0) ((wonBids.toDouble() / totalBids.toDouble()) * 100).toInt() else 0
    val totalEarnings = currentUser?.balance ?: 0.0

    // Recent completed job (takes first 1-2 for dashboard card)
    val recentCompleted = completedJobs.take(2)
    val currentPendingJob = pendingRatingJobs.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (currentPendingJob != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanOrangeLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .border(1.dp, SomadhanOrange.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .clickable {
                            viewModel.dismissSolverRatingReminder(context, currentPendingJob.id)
                            onProblemClick(currentPendingJob.id)
                        }
                        .testTag("solver_pending_rating_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = SomadhanOrange,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "গ্রাহককে রেটিং দিন ⭐",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanOrange
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "\"${currentPendingJob.title}\"",
                                fontSize = 11.sp,
                                color = SomadhanOrange.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = SomadhanOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        item {
            // Balance & Earnings Banner Card
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanOrange),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "বর্তমান উত্তোলনযোগ্য ব্যালেন্স",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "সক্রিয়",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = Formatters.formatTaka(totalEarnings),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onNavigateToWithdraw,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("dashboard_withdraw_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = SomadhanOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "টাকা উইথড্র করুন",
                            color = SomadhanOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "কাজের পারফরম্যান্স পরিসংখ্যান",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4 Stats Grid: Total Bids, Win Rate %, Completed Jobs, Total Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "মোট বিড",
                    value = DistanceUtil.toBengaliDigits(totalBids.toString()),
                    subtitle = "জমাকৃত প্রস্তাবনা",
                    icon = Icons.Default.Gavel,
                    iconColor = SomadhanOrange,
                    modifier = Modifier.weight(1f)
                )

                StatCard(
                    title = "বিড জয়ের হার",
                    value = "${DistanceUtil.toBengaliDigits(winRate.toString())}%",
                    subtitle = "গ্রহণযোগ্যতার হার",
                    icon = Icons.Default.TrendingUp,
                    iconColor = SomadhanSuccess,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = "সম্পন্ন কাজ",
                    value = DistanceUtil.toBengaliDigits(completedJobs.size.toString()),
                    subtitle = "সফল সমাপ্তি",
                    icon = Icons.Default.CheckCircle,
                    iconColor = SomadhanSuccess,
                    modifier = Modifier.weight(1f)
                )

                StatCard(
                    title = "আয়ের পরিমাণ",
                    value = Formatters.formatTaka(totalEarnings),
                    subtitle = "ওয়ালেট জমা",
                    icon = Icons.Default.MonetizationOn,
                    iconColor = SomadhanOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Recent Completed Jobs Section + "See More" Button (No Rating/Review section here, as mandated!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সম্প্রতি সম্পন্ন কাজ",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                TextButton(
                    onClick = onNavigateToCompletedJobs,
                    modifier = Modifier.testTag("see_more_completed_jobs")
                ) {
                    Text(
                        text = "আরও দেখুন (See More)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        if (recentCompleted.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "এখনও কোনো কাজ সম্পন্ন হয়নি।",
                            fontSize = 13.sp,
                            color = SomadhanTextHint
                        )
                    }
                }
            }
        } else {
            items(recentCompleted) { job ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = job.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "৳ ${DistanceUtil.toBengaliDigits(job.acceptedAmount?.toInt().toString())}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanSuccess
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ক্লায়েন্ট: ${job.userName}",
                                fontSize = 12.sp,
                                color = SomadhanTextSecondary
                            )
                            Text(
                                text = Formatters.formatTimeAgo(job.completedAt ?: job.createdAt),
                                fontSize = 10.sp,
                                color = SomadhanTextHint
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
