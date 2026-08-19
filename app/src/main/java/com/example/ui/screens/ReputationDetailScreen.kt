package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.entity.RatingEntity
import com.example.ui.components.RealtimeLocationBar
import com.example.ui.theme.SomadhanBg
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
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import com.example.util.Formatters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReputationDetailScreen(
    viewModel: SomadhanViewModel,
    userId: String,
    isOwnProfile: Boolean,
    onNavigateBack: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val targetUser by viewModel.getUserByIdFlow(userId).collectAsStateWithLifecycle(initialValue = null)
    val effectiveUser = targetUser ?: (if (isOwnProfile || userId == currentUser?.id) currentUser else null)
    val recentEvents by viewModel.getReputationHistory(userId).collectAsStateWithLifecycle(initialValue = emptyList())
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()

    var ratings by remember { mutableStateOf<List<RatingEntity>>(emptyList()) }
    LaunchedEffect(userId) {
        viewModel.getRatingsForUserFlow(userId).collect { list ->
            ratings = list
        }
    }

    val isSolver = effectiveUser?.role == "SOLVER"

    val userBlue = Color(0xFF1D4ED8)
    val userBlueLight = Color(0xFFEFF6FF)
    val userBlueBorder = Color(0xFFBFDBFE)

    val accentColor = if (isSolver) SomadhanOrange else userBlue
    val topGradientColor = if (isSolver) SomadhanOrangeLight.copy(alpha = 0.5f) else userBlueLight.copy(alpha = 0.6f)
    val avatarBorderColor = if (isSolver) SomadhanOrange.copy(alpha = 0.4f) else userBlue.copy(alpha = 0.35f)

    // Stats calculations
    val completedJobsCount = if (isSolver) {
        allProblems.count { it.acceptedSolverId == userId && it.status == "COMPLETED" }
    } else {
        allProblems.count { it.userId == userId && it.status == "COMPLETED" }
    }
    val totalPostedProblems = allProblems.count { it.userId == userId }

    val averageRating = if (ratings.isNotEmpty()) {
        ratings.map { it.stars }.average()
    } else {
        5.0
    }

    var animatedScore by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(effectiveUser?.reputationScore) {
        val target = (effectiveUser?.reputationScore ?: 0.0).toFloat()
        animate(
            initialValue = 0f,
            targetValue = target,
            animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing)
        ) { value, _ -> animatedScore = value }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isOwnProfile) "আপনার রেপুটেশন" else "প্রোফাইল রেপুটেশন",
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "ফিরে যান",
                                tint = SomadhanTextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SomadhanBg),
                    modifier = Modifier.border(1.dp, SomadhanDivider)
                )
                RealtimeLocationBar(
                    locationAddress = liveLocation.address,
                    isSolver = isSolver,
                    onRefresh = { viewModel.refreshLiveLocation() }
                )
            }
        },
        containerColor = SomadhanBg
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            topGradientColor,
                            SomadhanBg,
                            SomadhanBg
                        )
                    )
                )
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Score Gauge Arc with Full Profile Photo inside + Attached Score Badge on Top-Right
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(190.dp)
                ) {
                    // Gauge Track & Progress Arc around the circle
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val strokeWidth = 10.dp.toPx()
                        // Background track
                        drawArc(
                            color = SomadhanDivider,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        // Animated progress arc
                        val sweep = (animatedScore / 100f) * 360f
                        val arcColor = if (isSolver) {
                            when {
                                animatedScore >= 80f -> SomadhanSuccess
                                animatedScore >= 50f -> SomadhanInfo
                                else -> SomadhanOrange
                            }
                        } else {
                            userBlue
                        }
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    // Centered Profile Image filling the circle
                    Box(
                        modifier = Modifier
                            .size(150.dp)
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(SomadhanCardBg)
                            .border(2.5.dp, avatarBorderColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val imageUri = effectiveUser?.profileImageUri
                        if (!imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = imageUri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(76.dp)
                            )
                        }
                    }

                    // Attached Score Badge on Top Right
                    val badgeBg = if (isSolver) {
                        when {
                            animatedScore >= 80f -> SomadhanSuccess
                            animatedScore >= 50f -> SomadhanInfo
                            else -> SomadhanOrange
                        }
                    } else {
                        userBlue
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = badgeBg,
                        shadowElevation = 4.dp,
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("🛡️", fontSize = 12.sp)
                            Text(
                                text = "${DistanceUtil.toBengaliDigits(animatedScore.toInt().toString())} / ১০০",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = effectiveUser?.name ?: "",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ---------------- STATS CARDS ----------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSolver) {
                        // SOLVER CARD 1: সম্পন্ন কাজ
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("সম্পন্ন কাজ", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${DistanceUtil.toBengaliDigits(completedJobsCount.toString())} টি",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanOrange,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // SOLVER CARD 2: গড় রেটিং
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("গড় রেটিং", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⭐", fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = DistanceUtil.toBengaliDigits(String.format(Locale.US, "%.1f", averageRating)),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanTextPrimary
                                    )
                                }
                            }
                        }

                        // SOLVER CARD 3: KYC স্ট্যাটাস
                        val isKycVerified = targetUser?.isKycVerified == true
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isKycVerified) SomadhanSuccessLight else SomadhanOrangeLight
                            ),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("KYC স্ট্যাটাস", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isKycVerified) "✅ ভেরিফায়েড" else "⏳ পেন্ডিং",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isKycVerified) SomadhanSuccess else SomadhanOrange,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // USER CARD 1: সম্পন্ন কাজ
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("সম্পন্ন কাজ", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${DistanceUtil.toBengaliDigits(completedJobsCount.toString())} টি",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = userBlue,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // USER CARD 2: গড় রেটিং
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("গড় রেটিং", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⭐", fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = DistanceUtil.toBengaliDigits(String.format(Locale.US, "%.1f", averageRating)),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SomadhanTextPrimary
                                    )
                                }
                            }
                        }

                        // USER CARD 3: KYC স্ট্যাটাস
                        val isUserKyc = effectiveUser?.isKycVerified == true
                        Card(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isUserKyc) userBlueLight else SomadhanCardBg),
                            border = if (isUserKyc) BorderStroke(1.dp, userBlueBorder) else CardDefaults.outlinedCardBorder()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("KYC স্ট্যাটাস", fontSize = 11.sp, color = SomadhanTextSecondary, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isUserKyc) "✅ ভেরিফায়েড" else "⏳ পেন্ডিং",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUserKyc) userBlue else SomadhanTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                // ---------------- RECENT REPUTATION EVENTS ----------------
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "সাম্প্রতিক Reputation ইভেন্ট",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val displayEvents = recentEvents.take(20)
                    if (displayEvents.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                            border = CardDefaults.outlinedCardBorder()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "এখনও কোনো রেপুটেশন ইভেন্ট রেকর্ড হয়নি",
                                    fontSize = 13.sp,
                                    color = SomadhanTextHint,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayEvents.forEach { event ->
                                val isPositive = event.scoreChange >= 0
                                val eventIcon = when {
                                    event.eventType.contains("COMPLETED", ignoreCase = true) || event.eventType.contains("JOB", ignoreCase = true) -> "✅"
                                    event.eventType.contains("KYC", ignoreCase = true) || event.eventType.contains("VERIF", ignoreCase = true) -> "🛡️"
                                    event.eventType.contains("RATING", ignoreCase = true) || event.eventType.contains("STAR", ignoreCase = true) -> "⭐"
                                    event.eventType.contains("CHARGE", ignoreCase = true) -> "💰"
                                    else -> "📈"
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                                    border = CardDefaults.outlinedCardBorder()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isPositive) SomadhanSuccessLight else SomadhanErrorLight
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(text = eventIcon, fontSize = 18.sp)
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = event.note.ifBlank { event.eventType },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = SomadhanTextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = Formatters.formatTimeAgo(event.createdAt),
                                                fontSize = 11.sp,
                                                color = SomadhanTextHint
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isPositive) SomadhanSuccessLight else SomadhanErrorLight
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            val changeText = if (isPositive) {
                                                "+${DistanceUtil.toBengaliDigits(String.format(Locale.US, "%.1f", event.scoreChange))}"
                                            } else {
                                                "-${DistanceUtil.toBengaliDigits(String.format(Locale.US, "%.1f", -event.scoreChange))}"
                                            }
                                            Text(
                                                text = changeText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isPositive) SomadhanSuccess else SomadhanError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
