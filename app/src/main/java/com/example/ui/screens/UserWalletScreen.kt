package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.entity.EscrowEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WithdrawalEntity
import com.example.ui.components.NotificationBottomSheet
import com.example.ui.components.SomadhanBottomNav
import com.example.ui.components.SomadhanTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.handleSomadhanNotification
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanDivider
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.DistanceUtil
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserWalletScreen(
    viewModel: SomadhanViewModel,
    onNavigateBack: () -> Unit,
    onNavigate: ((String) -> Unit)? = null,
    onNavigateToSupport: (() -> Unit)? = null
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val liveLocation by viewModel.liveLocation.collectAsStateWithLifecycle()
    val isLocationUpdating by viewModel.isLocationUpdating.collectAsStateWithLifecycle()
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val userEscrows by viewModel.userEscrows.collectAsStateWithLifecycle()
    val userTransactions by viewModel.userTransactions.collectAsStateWithLifecycle()
    val userWithdrawals by viewModel.solverWithdrawals.collectAsStateWithLifecycle()
    val minWithdrawalAmount by viewModel.minWithdrawalAmount.collectAsStateWithLifecycle()

    var showWithdrawForm by remember { mutableStateOf(false) }
    var selectedWithdrawalDetail by remember { mutableStateOf<WithdrawalEntity?>(null) }

    val minWithdrawBengali = DistanceUtil.toBengaliDigits(
        if (minWithdrawalAmount % 1.0 == 0.0) minWithdrawalAmount.toInt().toString() else minWithdrawalAmount.toString()
    )

    val paymentMethods = listOf("বিকাশ (bKash)", "নগদ (Nagad)", "রকেট (Rocket)", "ব্যাংক একাউন্ট")
    var selectedMethod by remember { mutableStateOf(paymentMethods.first()) }
    var amountStr by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var branchName by remember { mutableStateOf("") }
    var accountHolderName by remember { mutableStateOf("") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val currentBalance = currentUser?.balance ?: 0.0

    // Filter held escrows for the current user
    val heldEscrows = remember(userEscrows) {
        userEscrows.filter { it.status.uppercase() == "HELD" }
    }
    val totalHeldEscrowAmount = remember(heldEscrows) {
        heldEscrows.sumOf { it.baseAmount + it.extraAmount }
    }

    val isSolver = currentUser?.role == "SOLVER"

    if (showNotificationsSheet) {
        NotificationBottomSheet(
            notifications = notifications,
            onDismiss = { showNotificationsSheet = false },
            onMarkAllAsRead = { viewModel.markAllNotificationsRead() },
            onMarkAsRead = { notifId -> viewModel.markNotificationRead(notifId) },
            onNotificationItemClick = { notif ->
                showNotificationsSheet = false
                if (onNavigate != null) {
                    handleSomadhanNotification(
                        notif = notif,
                        onNavigate = onNavigate
                    )
                }
            },
            isSolver = isSolver
        )
    }

    Scaffold(
        topBar = {
            SomadhanTopBar(
                title = "ওয়ালেট",
                currentUser = currentUser,
                unreadCount = unreadCount,
                onNotificationClick = { showNotificationsSheet = true },
                onAdminClick = null,
                showReputation = false,
                locationAddress = liveLocation.address,
                onLocationRefresh = { viewModel.refreshLiveLocation() },
                isLocationUpdating = isLocationUpdating
            )
        },
        bottomBar = {
            if (onNavigate != null) {
                val platformSettings by viewModel.allPlatformSettings.collectAsStateWithLifecycle()
                val isWalletEnabled = platformSettings.find { it.key == "menu_wallet_enabled" }?.value != "false"
                SomadhanBottomNav(
                    currentRoute = "wallet",
                    isSolver = isSolver,
                    isWalletEnabled = isWalletEnabled,
                    onNavigate = onNavigate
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("user_wallet_screen")
        ) {
            // 1. Current Balance Card (Withdrawable Balance)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D4ED8)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "বর্তমান ওয়ালেট ব্যালেন্স",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Formatters.formatTaka(currentBalance),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "সর্বনিম্ন উত্তোলনের পরিমাণ ${minWithdrawBengali} টাকা",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { showWithdrawForm = !showWithdrawForm },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF1D4ED8)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("toggle_withdraw_btn")
                    ) {
                        Icon(
                            imageVector = if (showWithdrawForm) Icons.Default.ArrowUpward else Icons.Default.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showWithdrawForm) "উইথড্র ফর্ম বন্ধ করুন" else "টাকা তুলুন (Withdraw)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2. Withdraw Form (Collapsible / Expandable)
            AnimatedVisibility(visible = showWithdrawForm) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "অর্থ উত্তোলনের অনুরোধ",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("উত্তোলনের মাধ্যম *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                paymentMethods.forEach { method ->
                                    val isSelected = selectedMethod == method
                                    val shortName = when {
                                        method.contains("bKash") -> "বিকাশ"
                                        method.contains("Nagad") -> "নগদ"
                                        method.contains("Rocket") -> "রকেট"
                                        else -> "ব্যাংক"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) Color(0xFF1D4ED8) else SomadhanCardBg)
                                            .border(1.dp, if (isSelected) Color(0xFF1D4ED8) else SomadhanDivider, RoundedCornerShape(8.dp))
                                            .clickable {
                                                selectedMethod = method
                                                errorMessage = null
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = shortName,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else SomadhanTextPrimary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text("উত্তোলনের পরিমাণ (টাকা) *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = amountStr,
                                onValueChange = { amountStr = it; errorMessage = null },
                                placeholder = { Text("যেমন: 500", color = SomadhanTextHint, fontSize = 13.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF1D4ED8),
                                    unfocusedBorderColor = SomadhanBorder,
                                    focusedContainerColor = SomadhanBg,
                                    unfocusedContainerColor = SomadhanCardBg
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("user_withdraw_amount_input")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Mobile Banking Account Number
                            if (!selectedMethod.contains("ব্যাংক")) {
                                Text("মোবাইল ব্যাংকিং অ্যাকাউন্ট নম্বর *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = accountNumber,
                                    onValueChange = { accountNumber = it; errorMessage = null },
                                    placeholder = { Text("01XXXXXXXXX", color = SomadhanTextHint, fontSize = 13.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Color(0xFF1D4ED8)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF1D4ED8),
                                        unfocusedBorderColor = SomadhanBorder,
                                        focusedContainerColor = SomadhanBg,
                                        unfocusedContainerColor = SomadhanCardBg
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("user_withdraw_acc_input")
                                )
                            } else {
                                // Bank Account Fields
                                Text("ব্যাংকের নাম *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = bankName,
                                    onValueChange = { bankName = it; errorMessage = null },
                                    placeholder = { Text("যেমন: ডাচ বাংলা ব্যাংক / ইসলামী ব্যাংক", color = SomadhanTextHint, fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null, tint = Color(0xFF1D4ED8)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF1D4ED8),
                                        unfocusedBorderColor = SomadhanBorder,
                                        focusedContainerColor = SomadhanBg,
                                        unfocusedContainerColor = SomadhanCardBg
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text("শাখার নাম *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = branchName,
                                    onValueChange = { branchName = it; errorMessage = null },
                                    placeholder = { Text("যেমন: মিরপুর শাখা", color = SomadhanTextHint, fontSize = 13.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF1D4ED8),
                                        unfocusedBorderColor = SomadhanBorder,
                                        focusedContainerColor = SomadhanBg,
                                        unfocusedContainerColor = SomadhanCardBg
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text("অ্যাকাউন্টধারীর নাম *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = accountHolderName,
                                    onValueChange = { accountHolderName = it; errorMessage = null },
                                    placeholder = { Text("ব্যাংক একাউন্টের নাম লিখুন", color = SomadhanTextHint, fontSize = 13.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF1D4ED8),
                                        unfocusedBorderColor = SomadhanBorder,
                                        focusedContainerColor = SomadhanBg,
                                        unfocusedContainerColor = SomadhanCardBg
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text("ব্যাংক অ্যাকাউন্ট নম্বর *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = accountNumber,
                                    onValueChange = { accountNumber = it; errorMessage = null },
                                    placeholder = { Text("অ্যাকাউন্ট নম্বর লিখুন", color = SomadhanTextHint, fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null, tint = Color(0xFF1D4ED8)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF1D4ED8),
                                        unfocusedBorderColor = SomadhanBorder,
                                        focusedContainerColor = SomadhanBg,
                                        unfocusedContainerColor = SomadhanCardBg
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (errorMessage != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(text = errorMessage ?: "", fontSize = 12.sp, color = SomadhanError)
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Button(
                                onClick = {
                                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                                    if (amount < minWithdrawalAmount) {
                                        errorMessage = "সর্বনিম্ন উত্তোলনের পরিমাণ ${minWithdrawBengali} টাকা।"
                                        return@Button
                                    }
                                    if (amount > currentBalance) {
                                        errorMessage = "আপনার ব্যালেন্সে পর্যাপ্ত টাকা নেই।"
                                        return@Button
                                    }
                                    if (accountNumber.isBlank()) {
                                        errorMessage = "অ্যাকাউন্ট নম্বর প্রদান করুন।"
                                        return@Button
                                    }

                                    isSubmitting = true
                                    viewModel.requestWithdrawal(
                                        amount = amount,
                                        method = selectedMethod,
                                        accountNumber = accountNumber,
                                        bankName = if (selectedMethod.contains("ব্যাংক")) bankName else null,
                                        branchName = if (selectedMethod.contains("ব্যাংক")) branchName else null,
                                        accountHolderName = if (selectedMethod.contains("ব্যাংক")) accountHolderName else null,
                                        onSuccess = {
                                            isSubmitting = false
                                            amountStr = ""
                                            accountNumber = ""
                                            bankName = ""
                                            branchName = ""
                                            accountHolderName = ""
                                            showWithdrawForm = false
                                        },
                                        onError = {
                                            isSubmitting = false
                                            errorMessage = it
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("submit_user_withdraw_btn")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                                } else {
                                    Text("উইথড্র রিকোয়েস্ট জমা দিন", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Escrow Section (Funds Held in Escrow)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFD97706).copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFD97706),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "এসক্রোতে রক্ষিত টাকা",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "কাজ সফলভাবে সম্পন্ন হলে রিলিজ হবে",
                                    fontSize = 11.sp,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }

                        Text(
                            text = Formatters.formatTaka(totalHeldEscrowAmount),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E)
                        )
                    }

                    if (heldEscrows.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color(0xFFFDE68A), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(10.dp))

                        heldEscrows.forEach { escrow ->
                            val totalAmount = escrow.baseAmount + escrow.extraAmount
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(10.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = escrow.problemTitle.ifBlank { "সমস্যা #${escrow.problemId.take(8)}" },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SomadhanTextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = Formatters.formatTaka(totalAmount),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFD97706)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "হোল্ড তারিখ: ${Formatters.formatDateBengali(escrow.createdAt)}",
                                            fontSize = 11.sp,
                                            color = SomadhanTextHint
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFFFEF3C7))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "HELD",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFD97706)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "বর্তমানে কোনো টাকা এসক্রোতে আটকে নেই।",
                            fontSize = 12.sp,
                            color = Color(0xFF92400E).copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. Transaction History (User Transactions)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "লেনদেনের ইতিহাস (${DistanceUtil.toBengaliDigits(userTransactions.size.toString())})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SomadhanTextPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (userTransactions.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("এখনও কোনো লেনদেনের তথ্য নেই।", fontSize = 13.sp, color = SomadhanTextHint)
                    }
                }
            } else {
                userTransactions.forEach { trx ->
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = trx.problemTitle.ifBlank { "সমস্যা সমাধান লেনদেন" },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SomadhanTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "-${Formatters.formatTaka(trx.grossAmount)}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "আইডি: ${trx.id.take(12)}",
                                    fontSize = 11.sp,
                                    color = SomadhanTextSecondary
                                )
                                Text(
                                    text = Formatters.formatDateBengali(trx.timestamp),
                                    fontSize = 10.sp,
                                    color = SomadhanTextHint
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 5. Withdrawal Requests History
            Text(
                text = "উইথড্রয়াল অনুরোধসমূহ (${DistanceUtil.toBengaliDigits(userWithdrawals.size.toString())})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = SomadhanTextPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (userWithdrawals.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SomadhanCardBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("এখনও কোনো উইথড্রয়াল রিকোয়েস্ট নেই।", fontSize = 13.sp, color = SomadhanTextHint)
                    }
                }
            } else {
                userWithdrawals.forEach { item ->
                    val isClickable = item.status == "REJECTED" || item.status == "COMPLETED"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SomadhanBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .border(1.dp, SomadhanDivider, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = isClickable) {
                                selectedWithdrawalDetail = item
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = Formatters.formatTaka(item.amount),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8)
                                )
                                StatusBadge(status = item.status)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "মাধ্যম: ${item.method} (${item.accountNumber})",
                                fontSize = 12.sp,
                                color = SomadhanTextSecondary
                            )
                            if (item.bankName != null) {
                                Text(
                                    text = "ব্যাংক: ${item.bankName}, শাখা: ${item.branchName ?: ""}",
                                    fontSize = 11.sp,
                                    color = SomadhanTextHint
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = Formatters.formatDateBengali(item.createdAt),
                                    fontSize = 10.sp,
                                    color = SomadhanTextHint
                                )
                                if (isClickable) {
                                    Text(
                                        text = "বিস্তারিত দেখতে ট্যাপ করুন ›",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (item.status == "REJECTED") SomadhanError else Color(0xFF1D4ED8)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }

    // Withdrawal Detail Popup Dialog
    if (selectedWithdrawalDetail != null) {
        val item = selectedWithdrawalDetail!!
        val isRejected = item.status == "REJECTED"

        AlertDialog(
            onDismissRequest = { selectedWithdrawalDetail = null },
            icon = {
                Icon(
                    imageVector = if (isRejected) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (isRejected) SomadhanError else SomadhanSuccess,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (isRejected) "উইথড্র বাতিলের বিবরণ" else "উইথড্র সম্পন্নের বিবরণ",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = SomadhanTextPrimary
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isRejected) {
                        Text(
                            text = "বাতিলের কারণ:",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SomadhanTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.rejectionReason?.ifBlank { "কোনো নির্দিষ্ট কারণ উল্লেখ করা হয়নি" }
                                ?: "কোনো নির্দিষ্ট কারণ উল্লেখ করা হয়নি",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanError
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = SomadhanDivider, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "আরও সহায়তার জন্য সাপোর্টে যোগাযোগ করুন।",
                            fontSize = 12.sp,
                            color = SomadhanTextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (onNavigateToSupport != null) {
                            Button(
                                onClick = {
                                    selectedWithdrawalDetail = null
                                    onNavigateToSupport()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SupportAgent,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "সাপোর্টে যোগাযোগ করুন",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        // COMPLETED
                        Text(
                            text = "পরিমাণ: ${Formatters.formatTaka(item.amount)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SomadhanTextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "মাধ্যম (অপারেটর): ${item.method}",
                            fontSize = 13.sp,
                            color = SomadhanTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "অ্যাকাউন্ট নম্বর: ${item.accountNumber}",
                            fontSize = 13.sp,
                            color = SomadhanTextSecondary
                        )
                        if (!item.bankName.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "ব্যাংক: ${item.bankName}${if (!item.branchName.isNullOrBlank()) ", শাখা: ${item.branchName}" else ""}",
                                fontSize = 12.sp,
                                color = SomadhanTextHint
                            )
                        }
                        if (!item.accountHolderName.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "হোল্ডার: ${item.accountHolderName}",
                                fontSize = 12.sp,
                                color = SomadhanTextHint
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = SomadhanDivider, thickness = 1.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ট্রানজেকশন আইডি: ${item.trxId?.ifBlank { "N/A" } ?: "N/A"}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SomadhanSuccess
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedWithdrawalDetail = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRejected) SomadhanCardBg else Color(0xFF1D4ED8)
                    ),
                    border = if (isRejected) androidx.compose.foundation.BorderStroke(1.dp, SomadhanDivider) else null,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "বন্ধ করুন",
                        color = if (isRejected) SomadhanTextPrimary else Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}
