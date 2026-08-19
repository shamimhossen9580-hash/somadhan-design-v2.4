package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.StarHalf
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.min
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.example.data.entity.CategoryEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.UserEntity
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanErrorLight
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanInfoLight
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanOrangePressed
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanSuccessLight
import com.example.ui.theme.SomadhanSurface
import com.example.ui.theme.SomadhanSurfaceVariant
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.theme.SomadhanYellowVerified
import com.example.ui.theme.SomadhanYellowVerifiedBg
import com.example.util.DistanceUtil
import com.example.util.Formatters
import com.example.util.LocationResult

@Composable
fun ReputationBadge(
    score: Double,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    // Rich, deep background colors with matching high-contrast text and border
    val (bgColor, contentColor, borderColor, icon) = when {
        score >= 80 -> Quadruple(Color(0xFFDCFCE7), Color(0xFF15803D), Color(0xFF86EFAC), Icons.Default.Star)
        score >= 50 -> Quadruple(Color(0xFFE0F2FE), Color(0xFF0369A1), Color(0xFF7DD3FC), Icons.Default.StarHalf)
        else -> Quadruple(Color(0xFFFFEDD5), Color(0xFFC2410C), Color(0xFFFDBA74), Icons.Default.StarBorder)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("reputation_badge")
    ) {
        Icon(icon, contentDescription = "রেপুটেশন স্কোর", tint = contentColor, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = DistanceUtil.toBengaliDigits(score.toInt().toString()),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomadhanTopBar(
    title: String,
    currentUser: UserEntity?,
    unreadCount: Int,
    onNotificationClick: () -> Unit,
    onAdminClick: (() -> Unit)? = null,
    onReputationClick: (() -> Unit)? = null,
    showReputation: Boolean = true,
    locationAddress: String? = null,
    onLocationRefresh: (() -> Unit)? = null,
    isLocationUpdating: Boolean = false
) {
    Column {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = SomadhanTextPrimary
                    )
                    if (currentUser != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        RoleBadge(role = currentUser.role)
                    }
                }
            },
            actions = {
                if (showReputation && currentUser != null) {
                    ReputationBadge(
                        score = currentUser.reputationScore,
                        onClick = onReputationClick
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }

                if (onAdminClick != null) {
                    IconButton(onClick = onAdminClick, modifier = Modifier.testTag("admin_button")) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "অ্যাডমিন প্যানেল",
                            tint = SomadhanOrange
                        )
                    }
                }

                IconButton(
                    onClick = onNotificationClick,
                    modifier = Modifier.testTag("notification_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(
                                    containerColor = SomadhanOrange,
                                    contentColor = Color.White
                                ) {
                                    Text(DistanceUtil.toBengaliDigits(unreadCount.toString()))
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (unreadCount > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                            contentDescription = "বিজ্ঞপ্তি",
                            tint = SomadhanTextPrimary
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = SomadhanBg
            ),
            modifier = Modifier.border(width = 1.dp, color = SomadhanDivider)
        )

        if (locationAddress != null) {
            RealtimeLocationBar(
                locationAddress = locationAddress,
                onRefresh = onLocationRefresh,
                isUpdating = isLocationUpdating,
                isSolver = (currentUser?.role == "SOLVER")
            )
        }
    }
}

@Composable
fun RoleBadge(role: String) {
    val (label, bg, fg) = when (role) {
        "SOLVER" -> Triple("সমাধানকারী", SomadhanOrangeLight, SomadhanOrange)
        "ADMIN" -> Triple("অ্যাডমিন", SomadhanInfoLight, SomadhanInfo)
        else -> Triple("ব্যবহারকারী", SomadhanSuccessLight, SomadhanSuccess)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun SomadhanBottomNav(
    currentRoute: String,
    isSolver: Boolean = false,
    isWalletEnabled: Boolean = true,
    onNavigate: (String) -> Unit
) {
    val selectedColor = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8)
    val indicatorColor = if (isSolver) SomadhanOrangeLight else Color(0xFFDBEAFE)

    NavigationBar(
        containerColor = SomadhanBg,
        modifier = Modifier.border(width = 1.dp, color = SomadhanDivider)
    ) {
        val items = if (isSolver) {
            listOf(
                Triple("home", "হোম", Icons.Default.Home),
                Triple("dashboard", "ড্যাশবোর্ড", Icons.Default.Dashboard),
                Triple("solver_all_posts", "সব পোস্ট", Icons.Default.ListAlt),
                Triple("profile", "প্রোফাইল", Icons.Default.Person)
            )
        } else {
            val list = mutableListOf(
                Triple("home", "হোম", Icons.Default.Home),
                Triple("dashboard", "ড্যাশবোর্ড", Icons.Default.Dashboard)
            )
            if (isWalletEnabled) {
                list.add(Triple("wallet", "ওয়ালেট", Icons.Default.AccountBalanceWallet))
            }
            list.add(Triple("profile", "প্রোফাইল", Icons.Default.Person))
            list
        }

        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = if (isSolver) 11.sp else 12.sp
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = selectedColor,
                    selectedTextColor = selectedColor,
                    indicatorColor = indicatorColor,
                    unselectedIconColor = SomadhanTextSecondary,
                    unselectedTextColor = SomadhanTextSecondary
                ),
                modifier = Modifier.testTag("nav_$route")
            )
        }
    }
}

@Composable
fun UserVerificationBadge(
    role: String = "USER",
    isKycVerified: Boolean = false,
    onKycClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when (role) {
        "SOLVER" -> {
            if (isKycVerified) {
                // KYC সম্পন্ন সলভার: Green টিক মার্ক সহ Verified
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(SomadhanSuccessLight)
                        .then(if (onKycClick != null) Modifier.clickable { onKycClick() } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Verified Solver",
                        tint = SomadhanSuccess,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Verified",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanSuccess
                    )
                }
            } else {
                // KYC অসম্পূর্ণ সলভার: Yellow টিক মার্ক সহ KYC
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(SomadhanYellowVerifiedBg)
                        .then(if (onKycClick != null) Modifier.clickable { onKycClick() } else Modifier)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "KYC Pending Solver",
                        tint = SomadhanYellowVerified,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "KYC",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309)
                    )
                }
            }
        }
        else -> {
            // সাধারণ User একাউন্টে লেখা থাকবে না, শুধু Yellow টিক মার্ক
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "যাচাইকৃত ইউজার",
                tint = SomadhanYellowVerified,
                modifier = modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun YellowVerifiedBadge(
    role: String = "USER",
    isKycVerified: Boolean = false,
    onKycClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    UserVerificationBadge(role = role, isKycVerified = isKycVerified, onKycClick = onKycClick, modifier = modifier)
}

@Composable
fun StatusBadge(status: String) {
    val (text, bg, fg) = when (status) {
        "OPEN" -> Triple("উন্মুক্ত", SomadhanInfoLight, SomadhanInfo)
        "IN_PROGRESS" -> Triple("চলমান", SomadhanOrangeLight, SomadhanOrange)
        "COMPLETED" -> Triple("সম্পন্ন", SomadhanSuccessLight, SomadhanSuccess)
        "CANCELLED" -> Triple("বাতিল", SomadhanErrorLight, SomadhanError)
        "ACCEPTED" -> Triple("গৃহীত", SomadhanSuccessLight, SomadhanSuccess)
        "REJECTED" -> Triple("বাতিল", SomadhanErrorLight, SomadhanError)
        "PENDING" -> Triple("অপেক্ষমাণ", SomadhanSurfaceVariant, SomadhanTextSecondary)
        else -> Triple(status, SomadhanSurfaceVariant, SomadhanTextSecondary)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun UrgencyBadge(urgency: String) {
    val (bg, fg) = when (urgency) {
        "খুব জরুরি" -> Pair(SomadhanErrorLight, SomadhanError)
        "জরুরি" -> Pair(SomadhanOrangeLight, SomadhanOrange)
        else -> Pair(SomadhanSurfaceVariant, SomadhanTextSecondary)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = urgency,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
fun ProblemCard(
    problem: ProblemEntity,
    posterUser: UserEntity? = null,
    solverLat: Double? = null,
    solverLon: Double? = null,
    accentColor: Color? = null,
    onUserClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val primaryAccent = accentColor ?: SomadhanOrange
    val lightAccent = if (accentColor != null) accentColor.copy(alpha = 0.12f) else SomadhanOrangeLight
    val cardBorderColor = if (accentColor != null) accentColor.copy(alpha = 0.15f) else Color(0xFFEFEFEF)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp, pressedElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, cardBorderColor, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("problem_card_${problem.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(lightAccent)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = problem.categoryName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (problem.isPhysical) SomadhanSuccessLight else SomadhanInfoLight)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (problem.isPhysical) "ফিজিক্যাল" else "ভার্চুয়াল",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (problem.isPhysical) SomadhanSuccess else SomadhanInfo
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    if (problem.userName.isNotBlank() || posterUser != null) {
                        val displayName = problem.userName.ifBlank { posterUser?.name ?: "গ্রাহক" }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SomadhanBg.copy(alpha = 0.7f))
                                .border(0.5.dp, SomadhanBorder, RoundedCornerShape(4.dp))
                                .then(
                                    if (onUserClick != null) {
                                        Modifier.clickable { onUserClick() }
                                    } else Modifier
                                )
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            // User Profile Photo
                            val photoUri = posterUser?.profileImageUri
                            if (!photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUri,
                                    contentDescription = "প্রোফাইল ছবি",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(0.8.dp, primaryAccent.copy(alpha = 0.5f), CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(lightAccent)
                                        .border(0.8.dp, primaryAccent.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = displayName.take(1).uppercase(),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryAccent
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            Text(
                                text = displayName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SomadhanTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    UrgencyBadge(urgency = problem.urgency)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = problem.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = problem.description,
                fontSize = 13.sp,
                color = SomadhanTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Budget Range
                Column {
                    Text(
                        text = "বাজেট রেঞ্জ",
                        fontSize = 11.sp,
                        color = SomadhanTextHint
                    )
                    Text(
                        text = Formatters.formatTakaRange(problem.minBudget, problem.maxBudget),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent
                    )
                }

                // Distance or Time
                Column(horizontalAlignment = Alignment.End) {
                    if (solverLat != null && solverLon != null && problem.isPhysical) {
                        val distance = DistanceUtil.calculateDistanceKm(
                            lat1 = solverLat,
                            lon1 = solverLon,
                            lat2 = problem.latitude,
                            lon2 = problem.longitude
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DirectionsWalk,
                                contentDescription = null,
                                tint = SomadhanSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = DistanceUtil.formatDistance(distance),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanSuccess
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = SomadhanTextHint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = problem.userAddress,
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = Formatters.formatTimeAgo(problem.createdAt),
                        fontSize = 10.sp,
                        color = SomadhanTextHint
                    )
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconColor: Color = SomadhanOrange,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, SomadhanDivider, RoundedCornerShape(12.dp))
            .padding(2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = SomadhanTextSecondary,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = SomadhanTextHint
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleSwitchCategoryDialog(
    allCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "সমাধানকারী স্কিল বাছাই করুন",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = SomadhanTextPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = "সমাধানকারী (Solver) হতে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করুন:",
                    fontSize = 13.sp,
                    color = SomadhanTextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Selected chips display
                if (selectedIds.isNotEmpty()) {
                    Text(
                        text = "বাছাইকৃত ক্যাটাগরি (${DistanceUtil.toBengaliDigits(selectedIds.size.toString())}/৩):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanOrange
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedIds.forEach { id ->
                            val cat = allCategories.find { it.id == id }
                            if (cat != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SomadhanOrange)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = cat.nameBangla,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "বাদ দিন",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { selectedIds = selectedIds - id }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(allCategories) { category ->
                        val isSelected = selectedIds.contains(category.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) SomadhanOrangeLight else SomadhanCardBg)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) SomadhanOrange else SomadhanDivider,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (isSelected) {
                                        selectedIds = selectedIds - category.id
                                        errorMessage = null
                                    } else {
                                        if (selectedIds.size < 3) {
                                            selectedIds = selectedIds + category.id
                                            errorMessage = null
                                        } else {
                                            errorMessage = "সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করা যাবে।"
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.getIcon(category.iconName),
                                contentDescription = null,
                                tint = if (isSelected) SomadhanOrange else SomadhanTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.nameBangla,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = SomadhanTextPrimary
                                )
                                Text(
                                    text = if (category.isPhysical) "ফিজিক্যাল কাজ" else "ভার্চুয়াল কাজ",
                                    fontSize = 11.sp,
                                    color = SomadhanTextHint
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = SomadhanOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage ?: "",
                        fontSize = 12.sp,
                        color = SomadhanError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedIds.isEmpty()) {
                        errorMessage = "কমপক্ষে ১টি ক্যাটাগরি বাছাই করুন।"
                    } else {
                        onConfirm(selectedIds.toList())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange)
            ) {
                Text("নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = SomadhanTextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationBottomSheet(
    notifications: List<NotificationEntity>,
    onDismiss: () -> Unit,
    onMarkAllAsRead: () -> Unit,
    onNotificationClick: (targetType: String, targetId: String) -> Unit = { _, _ -> },
    onNotificationItemClick: ((NotificationEntity) -> Unit)? = null,
    onMarkAsRead: ((String) -> Unit)? = null,
    isSolver: Boolean = false
) {
    val brandColor = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8)
    val unreadBg = if (isSolver) SomadhanOrangeLight.copy(alpha = 0.45f) else Color(0xFFEFF6FF)
    val unreadBorder = if (isSolver) SomadhanOrange.copy(alpha = 0.4f) else Color(0xFFBFDBFE)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SomadhanBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সকল বিজ্ঞপ্তি (${DistanceUtil.toBengaliDigits(notifications.size.toString())})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )

                if (notifications.any { !it.isRead }) {
                    TextButton(onClick = onMarkAllAsRead) {
                        Text(
                            text = "সব পড়া হয়েছে",
                            color = brandColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "আপনার কোনো নতুন বিজ্ঞপ্তি নেই।",
                        color = SomadhanTextHint,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.height(350.dp)) {
                    items(notifications, key = { it.id }) { notif ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (notif.isRead) SomadhanCardBg else unreadBg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(
                                    1.dp,
                                    if (notif.isRead) SomadhanDivider else unreadBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    onMarkAsRead?.invoke(notif.id)
                                    onDismiss()
                                    if (onNotificationItemClick != null) {
                                        onNotificationItemClick(notif)
                                    } else {
                                        val resolvedTargetId = notif.relatedProblemId?.takeIf { it.isNotBlank() }
                                            ?: notif.targetId
                                            ?: ""
                                        onNotificationClick(notif.targetType, resolvedTargetId)
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!notif.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(brandColor)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = notif.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = SomadhanTextPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatTimeAgo(notif.timestamp),
                                        fontSize = 10.sp,
                                        color = SomadhanTextHint
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notif.message,
                                    fontSize = 12.sp,
                                    color = SomadhanTextSecondary,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Universal safe router for all platform notifications.
 * Prevents non-problem IDs (such as user IDs or invalid keys) from breaking the problem detail view.
 */
fun handleSomadhanNotification(
    notif: NotificationEntity,
    onNavigate: (String) -> Unit,
    onProblemClick: ((String) -> Unit)? = null,
    onChatClick: ((String) -> Unit)? = null
) {
    val cleanType = notif.targetType.trim().lowercase()
    val probId = notif.relatedProblemId?.takeIf { it.isNotBlank() }
        ?: notif.targetId?.takeIf { it.startsWith("PROB") }
        ?: ""

    when {
        cleanType == "general" -> onNavigate(com.example.ui.navigation.Screen.NotificationDetail.createRoute(notif.id))
        cleanType == "kyc" -> onNavigate(com.example.ui.navigation.Screen.SolverKyc.route)
        cleanType == "balance" || cleanType == "withdrawal" || cleanType == "payment" -> onNavigate(com.example.ui.navigation.Screen.SolverBalanceWithdraw.route)
        cleanType == "role" || cleanType == "profile" -> onNavigate(com.example.ui.navigation.Screen.Profile.route)
        cleanType == "solver_skills" || cleanType == "category" || cleanType == "skills" -> onNavigate(com.example.ui.navigation.Screen.SolverSkills.route)
        cleanType == "chat" || cleanType == "message" -> {
            if (probId.isNotBlank()) {
                if (onChatClick != null) {
                    onChatClick(probId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.Chat.createRoute(probId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.Messages.route)
            }
        }
        cleanType == "problem" || cleanType == "bid" || cleanType == "post" || probId.isNotBlank() -> {
            val finalProbId = probId.ifBlank {
                notif.targetId?.takeIf { !it.startsWith("USR_") && !it.startsWith("NOTIF_") } ?: ""
            }
            if (finalProbId.isNotBlank()) {
                if (onProblemClick != null) {
                    onProblemClick(finalProbId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.ProblemDetail.createRoute(finalProbId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.NotificationDetail.createRoute(notif.id))
            }
        }
        else -> {
            if (probId.isNotBlank()) {
                if (onProblemClick != null) {
                    onProblemClick(probId)
                } else {
                    onNavigate(com.example.ui.navigation.Screen.ProblemDetail.createRoute(probId))
                }
            } else {
                onNavigate(com.example.ui.navigation.Screen.NotificationDetail.createRoute(notif.id))
            }
        }
    }
}

/**
 * Reusable Pull-to-Refresh container with consistent SomadhanOrange indicator styling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SomadhanPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            Indicator(
                modifier = Modifier.align(Alignment.TopCenter),
                isRefreshing = isRefreshing,
                containerColor = SomadhanSurface,
                color = SomadhanOrange,
                state = state
            )
        }
    ) {
        content()
    }
}

@Composable
fun SomadhanActionBanner(message: String?, onDismiss: () -> Unit) {
    LaunchedEffect(message) {
        if (message != null) {
            delay(3000)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 12.dp, end = 12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = SomadhanTextPrimary),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SomadhanSuccess, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(message ?: "", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ExpandablePaginatedSection(
    allItems: List<ProblemEntity>,
    onProblemClick: (String) -> Unit,
    emptyMessage: String = "কোনো তালিকা পাওয়া যায়নি।",
    listItemContent: @Composable (ProblemEntity) -> Unit
) {
    var isExpanded by remember(allItems) { mutableStateOf(false) }
    var page by remember(allItems) { mutableIntStateOf(0) } // 0-indexed, ব্যবহার হবে এক্সপ্যান্ডেড অবস্থায়

    LaunchedEffect(Unit) {
        page = 0
    }

    val pageSize = 5
    val previewCount = 3

    if (allItems.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
            Text(emptyMessage, fontSize = 13.sp, color = SomadhanTextHint)
        }
        return
    }

    val displayList = if (!isExpanded) {
        allItems.take(previewCount)
    } else {
        val start = page * pageSize
        val end = min(start + pageSize, allItems.size)
        allItems.subList(start.coerceAtMost(allItems.size), end)
    }

    Column {
        displayList.forEach { problem ->
            listItemContent(problem)
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!isExpanded && allItems.size > previewCount) {
            // "আরও দেখুন" বাটন
            TextButton(
                onClick = { isExpanded = true; page = 0 },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("আরও দেখুন ↓", color = SomadhanOrange, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        } else if (isExpanded) {
            val totalPages = ceil(allItems.size.toDouble() / pageSize).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (page > 0) page-- },
                    enabled = page > 0,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("পূর্ববর্তী", fontSize = 12.sp)
                }

                TextButton(onClick = { isExpanded = false; page = 0 }) {
                    Text("কম দেখুন ↑", color = SomadhanTextSecondary, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = { if (page < totalPages - 1) page++ },
                    enabled = page < totalPages - 1,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("পরবর্তী", fontSize = 12.sp)
                }
            }
        }
    }
}

/**
 * Extensible Account Status Enum for current and future statuses
 */
enum class AccountStatusType {
    NONE,
    RESTRICTED,
    BANNED,
    CUSTOM
}

/**
 * Compact, tap-able/long-press account status indicator badge with auto-dismissing tooltip.
 * If user is neither banned nor restricted, this Composable renders nothing and takes zero space.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountStatusIndicator(
    isBanned: Boolean,
    isRestricted: Boolean,
    modifier: Modifier = Modifier,
    customStatus: String? = null,
    customTooltipText: String? = null
) {
    val statusType = when {
        isBanned -> AccountStatusType.BANNED
        isRestricted -> AccountStatusType.RESTRICTED
        !customStatus.isNullOrBlank() -> AccountStatusType.CUSTOM
        else -> AccountStatusType.NONE
    }

    if (statusType == AccountStatusType.NONE) return

    var showTooltip by remember { mutableStateOf(false) }

    // Auto-dismiss tooltip after ~2.8 seconds
    LaunchedEffect(showTooltip) {
        if (showTooltip) {
            delay(2800)
            showTooltip = false
        }
    }

    val icon: ImageVector
    val iconTint: Color
    val bgTint: Color
    val borderTint: Color
    val tooltipText: String
    val contentDesc: String

    when (statusType) {
        AccountStatusType.BANNED -> {
            icon = Icons.Default.Block
            iconTint = SomadhanError
            bgTint = SomadhanError.copy(alpha = 0.12f)
            borderTint = SomadhanError.copy(alpha = 0.4f)
            tooltipText = customTooltipText ?: "অ্যাকাউন্ট স্থগিত (Banned) — অ্যাডমিনের সাথে যোগাযোগ করুন"
            contentDesc = "অ্যাকাউন্ট স্থগিত (Banned)"
        }
        AccountStatusType.RESTRICTED -> {
            icon = Icons.Default.Warning
            iconTint = Color(0xFFD97706)
            bgTint = Color(0xFFFEF3C7)
            borderTint = Color(0xFFF59E0B).copy(alpha = 0.5f)
            tooltipText = customTooltipText ?: "অ্যাকাউন্ট সীমাবদ্ধ (Restricted) — নতুন কার্যক্রমে সীমাবদ্ধতা আছে"
            contentDesc = "অ্যাকাউন্ট সীমাবদ্ধ (Restricted)"
        }
        AccountStatusType.CUSTOM -> {
            icon = Icons.Default.Warning
            iconTint = SomadhanOrange
            bgTint = SomadhanOrangeLight
            borderTint = SomadhanOrange.copy(alpha = 0.4f)
            tooltipText = customTooltipText ?: (customStatus ?: "অ্যাকাউন্ট স্ট্যাটাস")
            contentDesc = customStatus ?: "Custom Status"
        }
        AccountStatusType.NONE -> return
    }

    Box(
        modifier = modifier.testTag("account_status_indicator")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(bgTint)
                .border(0.8.dp, borderTint, CircleShape)
                .combinedClickable(
                    onClick = { showTooltip = !showTooltip },
                    onLongClick = { showTooltip = true }
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
        }

        if (showTooltip) {
            Popup(
                alignment = Alignment.TopCenter,
                onDismissRequest = { showTooltip = false },
                properties = PopupProperties(focusable = false, dismissOnClickOutside = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SomadhanCardBg,
                    shadowElevation = 6.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, borderTint),
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable { showTooltip = false }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tooltipText,
                            color = SomadhanTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}


