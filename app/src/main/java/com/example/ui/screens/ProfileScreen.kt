package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.util.DistanceUtil
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.components.AccountStatusIndicator
import com.example.ui.components.NotificationBottomSheet
import com.example.ui.components.handleSomadhanNotification
import com.example.ui.components.ReputationBadge
import com.example.ui.components.RoleBadge
import com.example.ui.components.RoleSwitchCategoryDialog
import com.example.ui.components.SomadhanBottomNav
import com.example.ui.components.SomadhanPullToRefresh
import com.example.ui.components.SomadhanTopBar
import com.example.ui.components.UserVerificationBadge
import com.example.ui.components.YellowVerifiedBadge
import com.example.ui.navigation.Screen
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanErrorLight
import com.example.ui.theme.SomadhanInfoLight
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: SomadhanViewModel,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onAdminClick: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val isUploadingProfileImage by viewModel.isUploadingProfileImage.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    val myProblems = allProblems.filter { it.userId == currentUser?.id }
    val myActiveCount = myProblems.count { it.status == "OPEN" || it.status == "IN_PROGRESS" }
    val myCompletedCount = myProblems.count { it.status == "COMPLETED" }

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showRoleCategoryDialog by remember { mutableStateOf(false) }
    var showRoleConfirmDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showPhotoUploadSheet by remember { mutableStateOf(false) }

    val isSolver = currentUser?.role == "SOLVER"
    val switchBoxBg = if (isSolver) SomadhanOrangeLight else Color(0xFFEFF6FF)
    val switchBoxBorder = if (isSolver) SomadhanOrange.copy(alpha = 0.45f) else Color(0xFFBFDBFE)
    val switchBoxSpot = if (isSolver) SomadhanOrange.copy(alpha = 0.25f) else Color(0x201D4ED8)
    val switchBoxAccent = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8)

    // Photo picker from device gallery
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadAndSaveProfileImage(
                uri = uri,
                onSuccess = {
                    showPhotoUploadSheet = false
                }
            )
        }
    }

    // Preset avatars list for instant choice
    val presetAvatars = remember {
        listOf(
            "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=200&auto=format&fit=crop&q=80",
            "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=200&auto=format&fit=crop&q=80",
            "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=200&auto=format&fit=crop&q=80",
            "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=200&auto=format&fit=crop&q=80",
            "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=200&auto=format&fit=crop&q=80",
            "https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=200&auto=format&fit=crop&q=80"
        )
    }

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
                    onNavigate = onNavigate
                )
            },
            isSolver = (currentUser?.role == "SOLVER")
        )
    }

    if (showPhotoUploadSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPhotoUploadSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SomadhanBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "প্রোফাইল ছবি পরিবর্তন ও আপলোড",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanTextPrimary
                    )
                    IconButton(onClick = { showPhotoUploadSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = SomadhanTextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Gallery upload option
                val uploadBoxBg = if (isSolver) SomadhanOrangeLight else Color(0xFFEFF6FF)
                val uploadBoxAccent = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8)
                val uploadBoxBorder = if (isSolver) SomadhanOrange.copy(alpha = 0.3f) else Color(0xFFBFDBFE)

                Card(
                    colors = CardDefaults.cardColors(containerColor = uploadBoxBg),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, uploadBoxBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isUploadingProfileImage) {
                            galleryLauncher.launch("image/*")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(uploadBoxAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isUploadingProfileImage) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isUploadingProfileImage) "ছবি ক্লাউডে আপলোড হচ্ছে..." else "গ্যালারি / ডিভাইস থেকে ছবি আপলোড করুন",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = uploadBoxAccent
                            )
                            Text(
                                text = if (isUploadingProfileImage) "অনুগ্রহ করে অপেক্ষা করুন, ফায়ারবেসে সেভ হচ্ছে" else "ফোন মেমরি থেকে পছন্দের ছবি বাছাই করুন",
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "অথবা প্রিসেট অবতার নির্বাচন করুন:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SomadhanTextSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    presetAvatars.take(6).forEach { avatarUrl ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (currentUser?.profileImageUri == avatarUrl) 2.5.dp else 1.dp,
                                    color = if (currentUser?.profileImageUri == avatarUrl) uploadBoxAccent else SomadhanDivider,
                                    shape = CircleShape
                                )
                                .clickable {
                                    viewModel.updateProfileImage(avatarUrl)
                                    showPhotoUploadSheet = false
                                }
                        ) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = "অবতার",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                if (!currentUser?.profileImageUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = SomadhanDivider)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.updateProfileImage("")
                                showPhotoUploadSheet = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = SomadhanError, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("বর্তমান ছবি মুছে ডিফল্ট করুন", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SomadhanError)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showRoleCategoryDialog) {
        RoleSwitchCategoryDialog(
            allCategories = allCategories,
            onDismiss = { showRoleCategoryDialog = false },
            onConfirm = { selectedCats ->
                showRoleCategoryDialog = false
                viewModel.switchRoleToSolver(
                    newCategories = selectedCats,
                    onSuccess = {},
                    onError = { viewModel.showToast(it) }
                )
            }
        )
    }

    if (showRoleConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRoleConfirmDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(switchBoxBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = switchBoxAccent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = if (isSolver) "ইউজার রোলে ফিরে যেতে চান?" else "সমাধানকারী (Solver) হতে চান?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = SomadhanTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isSolver)
                            "আপনি এখন থেকে সমস্যা পোস্ট করতে পারবেন, বিড গ্রহণ করতে পারবেন না।"
                        else
                            "আপনি এখন থেকে অন্যদের সমস্যার সমাধান দিয়ে আয় করতে পারবেন।",
                        fontSize = 13.sp,
                        color = SomadhanTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRoleConfirmDialog = false
                        viewModel.requestSwitchRole(
                            onShowCategoryPicker = { showRoleCategoryDialog = true },
                            onSuccess = {}
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = switchBoxAccent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("হ্যাঁ, পরিবর্তন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRoleConfirmDialog = false }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = SomadhanBg
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = { Text("লগআউট নিশ্চিতকরণ", fontWeight = FontWeight.Bold, color = SomadhanTextPrimary) },
            text = { Text("আপনি কি নিশ্চিতভাবে আপনার অ্যাকাউন্ট থেকে লগআউট করতে চান?", color = SomadhanTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        viewModel.logout()
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SomadhanError)
                ) {
                    Text("লগআউট")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("বাতিল", color = SomadhanTextSecondary)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            SomadhanTopBar(
                title = "প্রোফাইল",
                currentUser = currentUser,
                unreadCount = unreadCount,
                onNotificationClick = { showNotificationsSheet = true },
                onAdminClick = null,
                showReputation = false,
                locationAddress = liveLocation.address,
                onLocationRefresh = { viewModel.refreshLiveLocation() }
            )
        },
        bottomBar = {
            val platformSettings by viewModel.allPlatformSettings.collectAsStateWithLifecycle()
            val isWalletEnabled = platformSettings.find { it.key == "menu_wallet_enabled" }?.value != "false"
            SomadhanBottomNav(
                currentRoute = "profile",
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
            // Profile Card with Photo on LEFT and User Details on RIGHT
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8)
                ),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = if (isSolver) SomadhanOrange.copy(alpha = 0.35f) else Color(0xFF1D4ED8).copy(alpha = 0.35f),
                        ambientColor = if (isSolver) SomadhanOrange.copy(alpha = 0.15f) else Color(0xFF0F172A).copy(alpha = 0.15f)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isSolver) {
                                    listOf(
                                        Color(0xFFFFA23E), // lighter warm orange on the left
                                        Color(0xFFFF851A), // medium smooth transition
                                        Color(0xFFFF5900)  // rich, slightly deeper orange on the right
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF3B82F6), // lighter vibrant royal blue on the left
                                        Color(0xFF1D4ED8), // rich royal blue in the middle
                                        Color(0xFF0F172A)  // deep midnight slate on the right
                                    )
                                }
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Side: Profile Photo with upload action
                        Box(
                            modifier = Modifier.size(86.dp),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f))
                                    .border(2.dp, Color.White, CircleShape)
                                    .clickable(enabled = !isUploadingProfileImage) { showPhotoUploadSheet = true }
                                    .testTag("profile_photo_avatar"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isUploadingProfileImage) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(34.dp),
                                        strokeWidth = 3.dp
                                    )
                                } else {
                                    val imageUri = currentUser?.profileImageUri
                                    if (!imageUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = imageUri,
                                            contentDescription = "প্রোফাইল ছবি",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = "প্রোফাইল ছবি",
                                            tint = Color.White,
                                            modifier = Modifier.size(50.dp)
                                        )
                                    }
                                }
                            }

                            // Camera icon overlay badge on bottom right of the photo
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.5.dp, if (isSolver) SomadhanOrange else Color(0xFF1D4ED8), CircleShape)
                                    .clickable(enabled = !isUploadingProfileImage) { showPhotoUploadSheet = true }
                                    .testTag("upload_photo_badge"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "ছবি আপলোড করুন",
                                    tint = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // Right Side: User Information
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = currentUser?.name ?: "ব্যবহারকারী",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                UserVerificationBadge(
                                    role = currentUser?.role ?: "USER",
                                    isKycVerified = currentUser?.isKycVerified == true,
                                    onKycClick = { onNavigate("solver_kyc") }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                ReputationBadge(
                                    score = currentUser?.reputationScore ?: 50.0,
                                    modifier = Modifier.clickable {
                                        onNavigate(Screen.ReputationDetail.createRoute(currentUser?.id ?: ""))
                                    }
                                )
                                if (currentUser?.isBanned == true || currentUser?.isRestricted == true) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    AccountStatusIndicator(
                                        isBanned = currentUser?.isBanned == true,
                                        isRestricted = currentUser?.isRestricted == true
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // UID Display - Visible only to account owner on ProfileScreen, 1-click copyable
                            val userDisplayUid = currentUser?.displayUid?.takeIf { it.isNotBlank() }
                                ?: currentUser?.id?.filter { it.isDigit() }?.takeLast(9)
                                ?: (100000000L + (Math.abs((currentUser?.id ?: "user").hashCode()) % 899999999L)).toString()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .border(
                                        0.8.dp,
                                        Color.White.copy(alpha = 0.45f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(userDisplayUid))
                                        viewModel.showToast("UID কপি করা হয়েছে: $userDisplayUid")
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("profile_display_uid_chip")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "UID",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "UID: $userDisplayUid",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "UID কপি করুন",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }

                            if (!currentUser?.address.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = currentUser?.address ?: "",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ছবি পরিবর্তন",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .background(
                                            Color.White.copy(alpha = 0.22f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .border(0.8.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .clickable { showPhotoUploadSheet = true }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )

                                Text(
                                    text = "তথ্য সম্পাদন",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSolver) SomadhanOrange else Color(0xFF1D4ED8),
                                    modifier = Modifier
                                        .background(
                                            Color.White,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable { onNavigate(Screen.UserInfo.route) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // USER QUICK ACTIVITY & STATS SUMMARY (When in User Role)
            if (!isSolver) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(14.dp),
                            spotColor = Color(0x1F000000),
                            ambientColor = Color(0x0D000000)
                        )
                        .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Active Problems
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate("user_active_problems") }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = DistanceUtil.toBengaliDigits(myActiveCount.toString()),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "চলমান সমস্যা",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SomadhanTextSecondary
                            )
                        }

                        Box(modifier = Modifier.width(1.dp).height(28.dp).background(Color(0xFFE2E8F0)))

                        // 2. Solved Problems
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate("user_completed_problems") }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = DistanceUtil.toBengaliDigits(myCompletedCount.toString()),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanSuccess
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "সমাধান হয়েছে",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SomadhanTextSecondary
                            )
                        }

                        Box(modifier = Modifier.width(1.dp).height(28.dp).background(Color(0xFFE2E8F0)))

                        // 3. User Reputation / Rating Score
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onNavigate(Screen.ReputationDetail.createRoute(currentUser?.id ?: ""))
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            val repScore = currentUser?.reputationScore ?: 50.0
                            Text(
                                text = DistanceUtil.toBengaliDigits(repScore.toInt().toString()),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1D4ED8)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "রেপুটেশন স্কোর",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = SomadhanTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Role Switch Button (User ↔ Solver switch) with Deep Shadow
            Card(
                colors = CardDefaults.cardColors(containerColor = switchBoxBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(14.dp),
                        spotColor = switchBoxSpot,
                        ambientColor = Color(0x14000000)
                    )
                    .border(1.dp, switchBoxBorder, RoundedCornerShape(14.dp))
                    .clickable { showRoleConfirmDialog = true }
                    .testTag("role_switch_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = switchBoxAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isSolver) "ইউজার রোলে স্যুইচ করুন" else "সমাধানকারী (Solver) রোলে স্যুইচ করুন",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = switchBoxAccent
                            )
                            Text(
                                text = if (isSolver) "সমস্যা পোস্ট ও সমাধান নিতে ইউজার হন" else "সমস্যার সমাধান দিয়ে আয় করতে সলভার হন",
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = switchBoxAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "অ্যাকাউন্ট মেনু",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic Menu Items based on USER or SOLVER with Deep Shadow
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = Color(0x33000000),
                        ambientColor = Color(0x1F000000)
                    )
                    .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(16.dp))
            ) {
                Column {
                    if (!isSolver) {
                        // USER SPECIFIC MENU ITEMS:
                        // 1. ব্যবহারকারীর তথ্য
                        ProfileMenuItem(
                            title = "ব্যবহারকারীর তথ্য",
                            subtitle = "নাম, ইমেইল ও ঠিকানা সম্পাদনা",
                            icon = Icons.Default.Edit,
                            iconColor = Color(0xFF2563EB),
                            onClick = { onNavigate("user_info") }
                        )

                        // 2. চলমান সমস্যা সমূহ
                        ProfileMenuItem(
                            title = "চলমান সমস্যা সমূহ",
                            subtitle = "${DistanceUtil.toBengaliDigits(myActiveCount.toString())}টি সমস্যা চলমান রয়েছে",
                            icon = Icons.Default.ListAlt,
                            iconColor = Color(0xFF2563EB),
                            onClick = { onNavigate("user_active_problems") }
                        )

                        // 3. সম্পন্ন সমস্যা সমূহ
                        ProfileMenuItem(
                            title = "সম্পন্ন সমস্যা সমূহ",
                            subtitle = "${DistanceUtil.toBengaliDigits(myCompletedCount.toString())}টি সমস্যা সমাধান হয়েছে",
                            icon = Icons.Default.CheckCircle,
                            iconColor = SomadhanSuccess,
                            onClick = { onNavigate("user_completed_problems") }
                        )

                        // 4. রিভিউ সমূহ
                        ProfileMenuItem(
                            title = "রিভিউ সমূহ",
                            subtitle = "সকল রেটিং ও রিভিউ",
                            icon = Icons.Default.RateReview,
                            iconColor = Color(0xFFD97706),
                            onClick = { onNavigate("user_reviews") }
                        )

                        // 5. ওয়ালেট ও উইথড্র
                        ProfileMenuItem(
                            title = "আমার ওয়ালেট",
                            subtitle = "ব্যালেন্স, এসক্রো ও অর্থ উত্তোলন",
                            icon = Icons.Default.AccountBalanceWallet,
                            iconColor = Color(0xFF1D4ED8),
                            onClick = { onNavigate("user_wallet") }
                        )
                    } else {
                        // SOLVER SPECIFIC MENU ITEMS:
                        // 1. সমাধানকারী স্কিল
                        ProfileMenuItem(
                            title = "সমাধানকারী স্কিল",
                            subtitle = "আপনার ১-৩টি ক্যাটাগরি পরিবর্তন করুন",
                            icon = Icons.Default.Category,
                            iconColor = SomadhanOrange,
                            onClick = { onNavigate("solver_skills") }
                        )

                        // চলমান কাজগুলো
                        ProfileMenuItem(
                            title = "চলমান কাজগুলো",
                            subtitle = "আপনার চলমান কাজের তালিকা",
                            icon = Icons.Default.ListAlt,
                            iconColor = SomadhanOrange,
                            onClick = { onNavigate("solver_active_jobs") }
                        )

                        // সম্পন্ন কাজগুলো
                        ProfileMenuItem(
                            title = "সম্পন্ন কাজগুলো",
                            subtitle = "আপনার সম্পন্ন করা কাজের তালিকা",
                            icon = Icons.Default.ListAlt,
                            iconColor = SomadhanSuccess,
                            onClick = { onNavigate("solver_own_completed_jobs") }
                        )

                        // 2. KYC ভেরিফিকেশন (Strictly "KYC ভেরিফিকেশন", NO NID wording)
                        ProfileMenuItem(
                            title = "KYC ভেরিফিকেশন",
                            subtitle = if (currentUser?.isKycVerified == true) "যাচাইকৃত (Verified)" else "ভেরিফিকেশন আবশ্যক",
                            icon = Icons.Default.VerifiedUser,
                            iconColor = if (currentUser?.isKycVerified == true) SomadhanSuccess else SomadhanOrange,
                            onClick = { onNavigate("solver_kyc") }
                        )

                        // 3. ব্যালেন্স ও উইথড্র
                        ProfileMenuItem(
                            title = "ব্যালেন্স ও উইথড্র",
                            subtitle = "বিকাশ, নগদ, রকেট বা ব্যাংকে উত্তোলন",
                            icon = Icons.Default.AccountBalanceWallet,
                            iconColor = SomadhanOrange,
                            onClick = { onNavigate("solver_balance_withdraw") }
                        )

                        // 4. প্রাপ্ত রিভিউ সমূহ
                        ProfileMenuItem(
                            title = "প্রাপ্ত রিভিউ সমূহ",
                            subtitle = "ক্লায়েন্টদের থেকে পাওয়া রেটিং ও মতামত",
                            icon = Icons.Default.RateReview,
                            iconColor = SomadhanOrange,
                            onClick = { onNavigate("solver_reviews") }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Logout Button with Shadow
            Card(
                colors = CardDefaults.cardColors(containerColor = SomadhanErrorLight),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(14.dp),
                        spotColor = SomadhanError.copy(alpha = 0.2f),
                        ambientColor = Color(0x14000000)
                    )
                    .clickable { showLogoutConfirmDialog = true }
                    .border(1.dp, SomadhanError.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .testTag("logout_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "লগআউট",
                        tint = SomadhanError,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "লগআউট করুন",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SomadhanError
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
}

@Composable
fun ProfileMenuItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color = SomadhanOrange,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SomadhanTextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = SomadhanTextHint
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = SomadhanTextHint,
            modifier = Modifier.size(16.dp)
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SomadhanDivider.copy(alpha = 0.6f))
    )
}
