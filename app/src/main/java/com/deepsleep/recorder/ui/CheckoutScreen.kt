package com.deepsleep.recorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepsleep.recorder.checkout.CheckoutPhase
import com.deepsleep.recorder.checkout.CheckoutReceipt
import com.deepsleep.recorder.checkout.CheckoutUiState
import com.deepsleep.recorder.checkout.DemoCatalog
import com.deepsleep.recorder.ui.theme.AuroraTeal
import com.deepsleep.recorder.ui.theme.MoonlightIndigo
import com.deepsleep.recorder.ui.theme.ObsidianBorder
import com.deepsleep.recorder.ui.theme.ObsidianCard
import com.deepsleep.recorder.ui.theme.ObsidianElevated
import com.deepsleep.recorder.ui.theme.PureBlack
import com.deepsleep.recorder.ui.theme.QuietEmerald
import com.deepsleep.recorder.ui.theme.TextMutedNight
import com.deepsleep.recorder.ui.theme.TextPrimaryNight
import com.deepsleep.recorder.ui.theme.TextSecondaryNight
import com.deepsleep.recorder.ui.theme.WarmAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CheckoutScreen(
    checkoutState: CheckoutUiState,
    onOpenSheet: () -> Unit,
    onDismissSheet: () -> Unit,
    onConfirmPay: () -> Unit,
    onShowReceipt: () -> Unit,
    onDismissReceipt: () -> Unit,
    onResetDemo: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = "离线演示结账",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryNight
            )
            Text(
                text = "Google Pay 外观演示 · 无真实扣款 · 数据只留在本机",
                fontSize = 12.sp,
                color = TextMutedNight
            )

            Spacer(modifier = Modifier.height(16.dp))

            DemoProductCard(
                owned = checkoutState.owned,
                statusMessage = checkoutState.statusMessage,
                onBuy = onOpenSheet,
                onShowReceipt = onShowReceipt,
                onResetDemo = onResetDemo
            )
        }

        AnimatedVisibility(
            visible = checkoutState.phase == CheckoutPhase.SHEET,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GooglePayDemoSheet(
                onDismiss = onDismissSheet,
                onPay = onConfirmPay
            )
        }

        AnimatedVisibility(
            visible = checkoutState.phase == CheckoutPhase.CONFIRMING,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ConfirmingOverlay()
        }

        AnimatedVisibility(
            visible = checkoutState.phase == CheckoutPhase.CONFIRMED,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ConfirmationOverlay(
                onShowReceipt = onShowReceipt,
                onDone = onDismissReceipt
            )
        }

        AnimatedVisibility(
            visible = checkoutState.phase == CheckoutPhase.RECEIPT && checkoutState.receipt != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            checkoutState.receipt?.let { receipt ->
                ReceiptOverlay(
                    receipt = receipt,
                    onDone = onDismissReceipt
                )
            }
        }
    }
}

@Composable
private fun DemoProductCard(
    owned: Boolean,
    statusMessage: String?,
    onBuy: () -> Unit,
    onShowReceipt: () -> Unit,
    onResetDemo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(WarmAmber.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "DEMO ITEM",
                    color = WarmAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = DemoCatalog.ITEM_ID,
                color = TextMutedNight,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = DemoCatalog.ITEM_NAME,
            color = TextPrimaryNight,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "夜间报告解锁（演示）· 仅保存在本机",
            color = TextSecondaryNight,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = DemoCatalog.ITEM_DESCRIPTION,
            color = TextMutedNight,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("展示价", color = TextMutedNight, fontSize = 11.sp)
                Text(
                    text = DemoCatalog.DISPLAY_PRICE,
                    color = TextPrimaryNight,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("实际扣款", color = TextMutedNight, fontSize = 11.sp)
                Text(
                    text = DemoCatalog.CHARGED_AMOUNT,
                    color = QuietEmerald,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = DemoCatalog.DEMO_NOTICE,
            color = WarmAmber,
            fontSize = 12.sp
        )

        statusMessage?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = it, color = AuroraTeal, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (owned) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LockOpen,
                    contentDescription = null,
                    tint = QuietEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "已在本机解锁 Night Report Unlock",
                    color = QuietEmerald,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            DarkActionButton(
                label = "查看演示收据",
                onClick = onShowReceipt
            )
            TextButton(onClick = onResetDemo) {
                Text("重置演示（清除本机解锁）", color = TextMutedNight, fontSize = 12.sp)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = TextMutedNight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "尚未解锁 · 结账过程不会访问网络",
                    color = TextMutedNight,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            GooglePayBuyButton(onClick = onBuy)
        }
    }
}

@Composable
private fun GooglePayBuyButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(ObsidianElevated)
            .border(1.dp, Color(0xFF3C4043), RoundedCornerShape(26.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        GooglePayWordmark()
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Buy  ·  Demo",
            color = TextPrimaryNight,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun GooglePayWordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A73E8)),
            contentAlignment = Alignment.Center
        ) {
            Text("G", color = Color(0xFFE8EAED), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Pay",
            color = TextPrimaryNight,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun GooglePayDemoSheet(
    onDismiss: () -> Unit,
    onPay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(ObsidianCard)
                .clickable(onClick = {})
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ObsidianBorder)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GooglePayWordmark()
                Text("Demo", color = WarmAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text("Pay ${DemoCatalog.MERCHANT_NAME}", color = TextSecondaryNight, fontSize = 13.sp)
            Text(
                text = DemoCatalog.DISPLAY_PRICE,
                color = TextPrimaryNight,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = DemoCatalog.ITEM_NAME,
                color = TextSecondaryNight,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianElevated)
                    .padding(14.dp)
            ) {
                Text("Payment method", color = TextMutedNight, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Visa  ····  4242", color = TextPrimaryNight, fontSize = 16.sp)
                Text("Demo card · not a real wallet", color = TextMutedNight, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "No Google account, no Play services, no charge. Confirming stores a receipt on this device only.",
                color = TextMutedNight,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            DarkActionButton(label = "Pay  ${DemoCatalog.DISPLAY_PRICE}  ·  Demo", onClick = onPay)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Cancel", color = TextSecondaryNight)
            }
        }
    }
}

@Composable
private fun ConfirmingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MoonlightIndigo)
            Spacer(modifier = Modifier.height(16.dp))
            Text("Confirming demo payment…", color = TextPrimaryNight, fontSize = 16.sp)
            Text("Nothing is sent off this device", color = TextMutedNight, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ConfirmationOverlay(
    onShowReceipt: () -> Unit,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = QuietEmerald,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Payment successful",
                color = TextPrimaryNight,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Demo confirmation · charged ${DemoCatalog.CHARGED_AMOUNT}",
                color = QuietEmerald,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Night Report Unlock is now stored on this device.",
                color = TextSecondaryNight,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            DarkActionButton(label = "View receipt", onClick = onShowReceipt)
            TextButton(onClick = onDone) {
                Text("Done", color = TextSecondaryNight)
            }
        }
    }
}

@Composable
private fun ReceiptOverlay(
    receipt: CheckoutReceipt,
    onDone: () -> Unit
) {
    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        .format(Date(receipt.purchasedAtEpochMs))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = MoonlightIndigo
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Demo receipt",
                    color = TextPrimaryNight,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Stored only on this device",
                color = TextMutedNight,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReceiptRow("Merchant", DemoCatalog.MERCHANT_NAME)
                ReceiptRow("Order", receipt.orderId)
                ReceiptRow("Item", receipt.itemName)
                ReceiptRow("SKU", receipt.itemId)
                ReceiptRow("Display price", receipt.displayPrice)
                ReceiptRow("Charged", receipt.chargedAmount)
                ReceiptRow("Method", receipt.paymentMethod)
                ReceiptRow("When", stamp)
                ReceiptRow("Currency", receipt.currency)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = receipt.demoNotice, color = WarmAmber, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(20.dp))
            DarkActionButton(label = "Done", onClick = onDone)
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextMutedNight, fontSize = 13.sp)
        Text(
            text = value,
            color = TextPrimaryNight,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DarkActionButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MoonlightIndigo.copy(alpha = 0.18f))
            .border(1.dp, MoonlightIndigo.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = MoonlightIndigo,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
