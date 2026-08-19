package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.entity.UserEntity
import com.example.ui.components.RealtimeLocationBar
import com.example.ui.components.ReputationBadge
import com.example.ui.components.SomadhanPullToRefresh
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.theme.SomadhanYellowVerified
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import java.util.Locale

data class FavoriteSolverItem(
    val solver: UserEntity,
    val completedJobsTogether: Int,
    val averageRating: Double,
    val reviewsCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoriteSolversScreen(
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProfile: (String) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val allRatings by viewModel.allRatings.collectAsStateWithLifecycle()

    var favoriteSolvers by remember { mutableStateOf<List<FavoriteSolverItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }

    val user = currentUser
    val favoriteIds = remember(user?.favoriteSolverIds) {
        user?.favoriteSolverIds?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    }

    LaunchedEffect(favoriteIds, allProblems, allRatings) {
        isLoading = true
        val solversList = viewModel.getFavoriteSolvers()
        val currentUserId = user?.id ?: ""

        favoriteSolvers = solversList.map { solver ->
            val completedCount = allProblems.count {
                it.userId == currentUserId && it.acceptedSolverId == solver.id && it.status == "COMPLETED"
            }
            val solverRatings = allRatings.filter { it.solverId == solver.id && it.raterRole == "USER" }
            val avg = if (solverRatings.isNotEmpty()) solverRatings.map { it.stars }.average() else 5.0

            FavoriteSolverItem(
                solver = solver,
                completedJobsTogether = completedCount,
                averageRating = avg,
                reviewsCount = solverRatings.size
            )
        }
        isLoading = false
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "পছন্দের সমাধানকারী",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("favorite_solvers_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "ফিরে যান",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFFE11D48)
                    )
                )
                RealtimeLocationBar(
                    locationAddress = liveLocation.address,
                    onRefresh = { viewModel.refreshLiveLocation() },
                    isSolver = currentUser?.role == "SOLVER"
                )
            }
        },
        containerColor = SomadhanBg
    ) { paddingValues ->
        SomadhanPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = {
                viewModel.refreshData()
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading && favoriteSolvers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFFE11D48), strokeWidth = 3.dp)
                }
            } else if (favoriteSolvers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.testTag("favorite_solvers_empty_state")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFF1F2)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = Color(0xFFE11D48),
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "কোনো পছন্দের সমাধানকারী নেই",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ভার্চুয়াল বা অনলাইন কাজের সমাধান সম্পন্ন হলে আপনি দক্ষ সমাধানকারীকে পছন্দের তালিকায় যোগ করতে পারবেন।",
                            fontSize = 13.sp,
                            color = SomadhanTextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("favorite_solvers_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "মোট সংরক্ষিত: ${DistanceUtil.toBengaliDigits(favoriteSolvers.size.toString())} জন",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )
                            Text(
                                text = "ভার্চুয়াল বিশেষজ্ঞ",
                                fontSize = 12.sp,
                                color = Color(0xFFE11D48),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    items(favoriteSolvers, key = { it.solver.id }) { item ->
                        FavoriteSolverCard(
                            item = item,
                            onViewProfile = { onNavigateToProfile(item.solver.id) },
                            onToggleFavorite = {
                                viewModel.toggleFavoriteSolver(item.solver.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteSolverCard(
    item: FavoriteSolverItem,
    onViewProfile: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val solver = item.solver

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("favorite_solver_card_${solver.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
        border = BorderStroke(1.dp, SomadhanDivider),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Avatar, Name, Reputation, Favorite Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFF1F2))
                        .border(1.5.dp, Color(0xFFE11D48).copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!solver.profileImageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = solver.profileImageUri,
                            contentDescription = "প্রোফাইল ছবি",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Color(0xFFE11D48),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = solver.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (solver.isVerifiedBadge || solver.isKycVerified) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "ভেরিফায়েড",
                                tint = Color(0xFFE11D48),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReputationBadge(score = solver.reputationScore)

                        // Rating info
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = SomadhanYellowVerified,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f", item.averageRating),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SomadhanTextPrimary
                            )
                            if (item.reviewsCount > 0) {
                                Text(
                                    text = " (${DistanceUtil.toBengaliDigits(item.reviewsCount.toString())})",
                                    fontSize = 11.sp,
                                    color = SomadhanTextSecondary
                                )
                            }
                        }
                    }
                }

                // Heart Icon (Remove/Toggle)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("remove_favorite_btn_${solver.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "পছন্দের তালিকা থেকে সরান",
                        tint = Color(0xFFE11D48),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Completed Together badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SomadhanSuccessLight)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.TaskAlt,
                        contentDescription = null,
                        tint = SomadhanSuccess,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "আপনার সাথে সম্পন্ন ভার্চুয়াল কাজ:",
                        fontSize = 12.sp,
                        color = SomadhanTextSecondary
                    )
                }
                Text(
                    text = "${DistanceUtil.toBengaliDigits(item.completedJobsTogether.toString())} টি",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanSuccess
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Profile Button
            OutlinedButton(
                onClick = onViewProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("view_profile_btn_${solver.id}"),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFFE11D48).copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFFE11D48)
                )
            ) {
                Text(
                    text = "প্রোফাইল দেখুন",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
