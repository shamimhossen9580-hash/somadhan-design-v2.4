package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.CategoryIconHelper
import com.example.ui.components.ProblemCard
import com.example.ui.components.RealtimeLocationBar
import com.example.ui.components.SomadhanPullToRefresh
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import kotlin.math.ceil
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProblemsScreen(
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit,
    onProblemClick: (String) -> Unit,
    initialTab: Int = 0
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val isLocationUpdating by viewModel.isLocationUpdating.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(initialTab) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var showCategoryFilterDialog by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    val pageSize = 5

    // Reset pagination to page 1 whenever screen is opened or reloaded
    LaunchedEffect(Unit) {
        currentPage = 1
    }

    // User's own problems
    val activeProblems = allProblems.filter { it.userId == currentUser?.id && (it.status == "OPEN" || it.status == "IN_PROGRESS") }
    val completedProblems = allProblems.filter { it.userId == currentUser?.id && it.status == "COMPLETED" }

    val rawTabList = if (selectedTabIndex == 0) activeProblems else completedProblems
    val filteredList = if (!selectedCategoryFilter.isNullOrBlank()) {
        rawTabList.filter { it.categoryId == selectedCategoryFilter }
    } else {
        rawTabList
    }

    val totalPages = if (filteredList.isEmpty()) 1 else ceil(filteredList.size.toDouble() / pageSize).toInt()
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIndex = (safePage - 1) * pageSize
    val endIndex = min(startIndex + pageSize, filteredList.size)
    val paginatedProblems = if (filteredList.isNotEmpty() && startIndex < filteredList.size) {
        filteredList.subList(startIndex, endIndex)
    } else {
        emptyList()
    }

    // Category Filter Dialog
    if (showCategoryFilterDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryFilterDialog = false },
            title = {
                Text(
                    text = "ক্যাটাগরি অনুযায়ী ফিল্টার করুন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val isSelected = selectedCategoryFilter == null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF9FAFB))
                                .border(
                                    1.dp,
                                    if (isSelected) Color(0xFF2563EB) else Color(0xFFE5E7EB),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedCategoryFilter = null
                                    currentPage = 1
                                    showCategoryFilterDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "সব ক্যাটাগরি (সব সমস্যা)",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = if (isSelected) Color(0xFF2563EB) else SomadhanTextPrimary
                            )
                            Text(
                                text = "(${DistanceUtil.toBengaliDigits(rawTabList.size.toString())}টি)",
                                fontSize = 12.sp,
                                color = if (isSelected) Color(0xFF2563EB) else SomadhanTextSecondary
                            )
                        }
                    }

                    items(allCategories.filter { it.isActive }) { cat ->
                        val isSelected = selectedCategoryFilter == cat.id
                        val count = rawTabList.count { it.categoryId == cat.id }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF9FAFB))
                                .border(
                                    1.dp,
                                    if (isSelected) Color(0xFF2563EB) else Color(0xFFE5E7EB),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedCategoryFilter = cat.id
                                    currentPage = 1
                                    showCategoryFilterDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = CategoryIconHelper.getIcon(cat.iconName),
                                    contentDescription = null,
                                    tint = if (isSelected) Color(0xFF2563EB) else SomadhanTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = cat.nameBangla,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    color = if (isSelected) Color(0xFF2563EB) else SomadhanTextPrimary
                                )
                            }
                            Text(
                                text = "(${DistanceUtil.toBengaliDigits(count.toString())}টি)",
                                fontSize = 12.sp,
                                color = if (isSelected) Color(0xFF2563EB) else SomadhanTextSecondary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryFilterDialog = false }) {
                    Text("বন্ধ করুন", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = if (selectedTabIndex == 0)
                                "চলমান সমস্যা সমূহ (${DistanceUtil.toBengaliDigits(activeProblems.size.toString())})"
                            else
                                "সম্পন্ন সমস্যা সমূহ (${DistanceUtil.toBengaliDigits(completedProblems.size.toString())})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = SomadhanTextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "ফিরে যান",
                                tint = SomadhanTextPrimary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showCategoryFilterDialog = true },
                            modifier = Modifier.testTag("topbar_category_filter_btn")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "ফিল্টার করুন",
                                    tint = if (selectedCategoryFilter != null) Color(0xFF2563EB) else SomadhanTextPrimary
                                )
                                if (selectedCategoryFilter != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2563EB))
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SomadhanBg),
                    modifier = Modifier.border(1.dp, SomadhanDivider)
                )
                RealtimeLocationBar(
                    locationAddress = liveLocation.address,
                    isSolver = false,
                    onRefresh = { viewModel.refreshLiveLocation() },
                    isUpdating = isLocationUpdating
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
            // Tabs: চলমান সমস্যা (Active) & সম্পন্ন সমস্যা (Completed)
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = SomadhanBg,
                contentColor = Color(0xFF2563EB),
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = Color(0xFF2563EB),
                        height = 3.dp
                    )
                },
                divider = {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(SomadhanDivider))
                }
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = {
                        selectedTabIndex = 0
                        currentPage = 1
                    },
                    text = {
                        Text(
                            text = "চলমান সমস্যা (${DistanceUtil.toBengaliDigits(activeProblems.size.toString())})",
                            fontSize = 14.sp,
                            fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTabIndex == 0) Color(0xFF2563EB) else SomadhanTextSecondary
                        )
                    },
                    modifier = Modifier.testTag("user_active_problems_tab")
                )

                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = {
                        selectedTabIndex = 1
                        currentPage = 1
                    },
                    text = {
                        Text(
                            text = "সম্পন্ন সমস্যা (${DistanceUtil.toBengaliDigits(completedProblems.size.toString())})",
                            fontSize = 14.sp,
                            fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTabIndex == 1) Color(0xFF2563EB) else SomadhanTextSecondary
                        )
                    },
                    modifier = Modifier.testTag("user_completed_problems_tab")
                )
            }

            // Header Row with Problem Count and Right-Aligned Filter Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SomadhanBg)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "মোট সমস্যা: ${DistanceUtil.toBengaliDigits(filteredList.size.toString())}টি",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )

                    // Right Side Filter Action Button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selectedCategoryFilter != null) Color(0xFF2563EB) else Color(0xFFF3F4F6))
                            .border(
                                1.dp,
                                if (selectedCategoryFilter != null) Color(0xFF2563EB) else Color(0xFFE5E7EB),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { showCategoryFilterDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("user_problems_category_filter_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "ক্যাটাগরি ফিল্টার",
                                tint = if (selectedCategoryFilter != null) Color.White else SomadhanTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (selectedCategoryFilter != null) "ফিল্টারযুক্ত" else "ফিল্টার",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedCategoryFilter != null) Color.White else SomadhanTextSecondary
                            )
                        }
                    }
                }

                // Active Filter Removable Pill
                if (selectedCategoryFilter != null) {
                    val selectedCatName = allCategories.find { it.id == selectedCategoryFilter }?.nameBangla ?: "নির্বাচিত ক্যাটাগরি"
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFEFF6FF))
                            .border(1.dp, Color(0xFF2563EB).copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                            .clickable {
                                selectedCategoryFilter = null
                                currentPage = 1
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ফিল্টার: $selectedCatName",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF2563EB)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "ফিল্টার সরান",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            SomadhanPullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshData() },
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = SomadhanTextHint,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (selectedCategoryFilter != null) {
                                        "এই ক্যাটাগরিতে কোনো সমস্যা পাওয়া যায়নি।"
                                    } else if (selectedTabIndex == 0) {
                                        "কোনো চলমান সমস্যা পাওয়া যায়নি।"
                                    } else {
                                        "কোনো সম্পন্ন সমস্যা পাওয়া যায়নি।"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        items(paginatedProblems, key = { it.id }) { problem ->
                            ProblemCard(
                                problem = problem,
                                accentColor = Color(0xFF1D4ED8),
                                onClick = { onProblemClick(problem.id) }
                            )
                        }

                        // Pagination Controls (matching pattern)
                        item {
                            Spacer(modifier = Modifier.height(14.dp))

                            Card(
                                colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { if (currentPage > 1) currentPage-- },
                                        enabled = currentPage > 1,
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("পূর্ববর্তী", fontSize = 12.sp)
                                    }

                                    Text(
                                        text = "পেজ ${DistanceUtil.toBengaliDigits(safePage.toString())} / ${DistanceUtil.toBengaliDigits(totalPages.toString())}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanTextPrimary
                                    )

                                    OutlinedButton(
                                        onClick = { if (currentPage < totalPages) currentPage++ },
                                        enabled = currentPage < totalPages,
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("পরবর্তী", fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}
