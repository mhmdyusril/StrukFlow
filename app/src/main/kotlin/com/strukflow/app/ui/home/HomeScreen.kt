package com.strukflow.app.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.ReceiptLineItem
import com.strukflow.core.model.SyncStatus
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import com.strukflow.core.ui.component.SerratedReceiptCard
import com.strukflow.core.ui.theme.HeroInkAccent
import com.strukflow.core.ui.theme.HeroInkMuted
import com.strukflow.core.ui.theme.HeroInkSubtle
import com.strukflow.core.ui.theme.HeroInkSurfaceDark
import com.strukflow.core.ui.theme.HeroInkSurfaceLight
import com.strukflow.core.ui.theme.HeroInkText
import com.strukflow.core.ui.theme.OverBudgetError
import com.strukflow.core.ui.theme.PendingBgLight
import com.strukflow.core.ui.theme.PendingTextLight
import com.strukflow.core.ui.theme.SyncOkLight
import com.strukflow.core.ui.util.badgeContainerColor
import com.strukflow.core.ui.util.badgeIconColor
import com.strukflow.core.ui.util.formatDateGroupLabel
import com.strukflow.core.ui.util.formatRupiah
import com.strukflow.core.ui.util.formatTime
import com.strukflow.core.ui.util.formatYearMonth
import com.strukflow.core.ui.util.icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    snackbarHostState: SnackbarHostState,
    onAddManualClick: () -> Unit,
    onEditTransactionClick: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val darkTheme = MaterialTheme.colorScheme.background.red < 0.2f

    var searchExpanded by remember { mutableStateOf(false) }
    var selectedTxForSheet by remember { mutableStateOf<Transaction?>(null) }

    val grouped = state.filteredTransactions.groupBy { formatDateGroupLabel(it.transactionDate) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HomeTopBar(
                monthLabel = formatYearMonth(state.currentMonth),
                pendingSyncCount = state.pendingSyncCount,
                isSignedIn = state.isSignedIn,
                searchExpanded = searchExpanded,
                onPreviousMonth = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.previousMonth()
                },
                onNextMonth = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.nextMonth()
                },
                onSyncClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.triggerSyncNow()
                },
                onToggleSearch = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) viewModel.onSearchQueryChange("")
                },
                onAddManualClick = onAddManualClick
            )
        }

        item {
            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = { Text("Cari merchant, catatan, kategori...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Bersihkan", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp)
                )
            }
        }

        item {
            EditorialHeroCard(state = state, darkTheme = darkTheme)
        }

        item {
            CategoryFilterStrip(
                selectedCategory = state.selectedCategory,
                onSelect = { cat ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onCategoryFilterChange(cat)
                }
            )
        }

        if (state.filteredTransactions.isEmpty()) {
            item {
                val isFiltered = state.selectedCategory != null || state.searchQuery.isNotBlank()
                EmptyLedgerCard(
                    isFiltered = isFiltered,
                    onResetFilter = {
                        viewModel.onCategoryFilterChange(null)
                        viewModel.onSearchQueryChange("")
                    },
                    onAddManualClick = onAddManualClick
                )
            }
        } else {
            grouped.forEach { (dateLabel, items) ->
                item(key = "header_$dateLabel") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dateLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(items.sumOf { it.amount }),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item(key = "group_$dateLabel") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            items.forEachIndexed { index, tx ->
                                TransactionRow(
                                    transaction = tx,
                                    darkTheme = darkTheme,
                                    onClick = { selectedTxForSheet = tx }
                                )
                                if (index < items.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(start = 66.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTxForSheet?.let { tx ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedTxForSheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            TransactionReceiptDetailSheet(
                transaction = tx,
                darkTheme = darkTheme,
                onEdit = {
                    selectedTxForSheet = null
                    onEditTransactionClick(tx.id)
                },
                onDelete = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selectedTxForSheet = null
                    viewModel.deleteTransaction(tx.id)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "${tx.merchantName} dihapus",
                            actionLabel = "Urungkan",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.restoreTransaction(tx.id)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun HomeTopBar(
    monthLabel: String,
    pendingSyncCount: Int,
    isSignedIn: Boolean,
    searchExpanded: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSyncClick: () -> Unit,
    onToggleSearch: () -> Unit,
    onAddManualClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "STRUKFLOW",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousMonth, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Bulan lalu", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Bulan depan", modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val hasPending = pendingSyncCount > 0 && isSignedIn
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (hasPending) PendingBgLight else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onSyncClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (hasPending) Icons.Outlined.CloudSync else Icons.Outlined.CloudDone,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (hasPending) PendingTextLight else SyncOkLight
                    )
                    Text(
                        text = when {
                            !isSignedIn -> "Lokal"
                            hasPending -> "$pendingSyncCount antre"
                            else -> "Sinkron"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasPending) PendingTextLight else SyncOkLight
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (searchExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSearch)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Cari",
                        modifier = Modifier.size(18.dp),
                        tint = if (searchExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddManualClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Catat manual",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialHeroCard(state: HomeUiState, darkTheme: Boolean) {
    val pct = (state.budgetProgress * 100f).roundToInt()
    val animatedProgress by animateFloatAsState(
        targetValue = state.budgetProgress,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "budgetProgress"
    )
    val barColor = when {
        pct >= 95 -> Color(0xFFFB7185)
        pct >= 78 -> Color(0xFFFBBF24)
        else -> HeroInkAccent
    }
    val heroBg = if (darkTheme) HeroInkSurfaceDark else HeroInkSurfaceLight

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = heroBg,
        shadowElevation = if (darkTheme) 0.dp else 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Total pengeluaran",
                        style = MaterialTheme.typography.labelMedium,
                        color = HeroInkMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(state.totalSpent),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = HeroInkText
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HeroInkSubtle
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = barColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = barColor,
                    trackColor = HeroInkSubtle,
                    strokeCap = StrokeCap.Round
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sisa ${formatRupiah(state.remainingBudget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroInkText.copy(alpha = 0.88f)
                    )
                    Text(
                        text = "Batas ${formatRupiah(state.monthlyBudget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroInkMuted
                    )
                }
            }

            if (state.totalIncome > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(HeroInkSubtle)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Pemasukan", style = MaterialTheme.typography.labelSmall, color = HeroInkMuted)
                        Text(
                            text = "+${formatRupiah(state.totalIncome)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF4ADE80)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Saldo bersih", style = MaterialTheme.typography.labelSmall, color = HeroInkMuted)
                        val prefix = if (state.netCashflow >= 0L) "+" else "-"
                        Text(
                            text = "$prefix${formatRupiah(kotlin.math.abs(state.netCashflow))}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (state.netCashflow >= 0L) HeroInkText else Color(0xFFFB7185)
                        )
                    }
                }
            }

            if (state.last7Days.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                val maxDay = (state.last7Days.maxOfOrNull { it.totalAmount } ?: 1L).coerceAtLeast(1L)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    state.last7Days.forEach { day ->
                        val targetRatio = if (day.totalAmount == 0L) 0.14f
                        else (day.totalAmount.toFloat() / maxDay.toFloat()).coerceIn(0.2f, 1f)
                        val animatedRatio by animateFloatAsState(
                            targetValue = targetRatio,
                            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                            label = "dayBar_${day.dayLabel}"
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height((36 * animatedRatio).dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(
                                        if (day.isToday) HeroInkAccent
                                        else Color.White.copy(alpha = if (day.totalAmount > 0L) 0.28f else 0.10f)
                                    )
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = day.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day.isToday) HeroInkText else HeroInkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterStrip(
    selectedCategory: ExpenseCategory?,
    onSelect: (ExpenseCategory?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelect(null) },
                label = { Text("Semua") },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
        items(ExpenseCategory.entries) { cat ->
            FilterChip(
                selected = selectedCategory == cat,
                onClick = { onSelect(cat) },
                label = { Text(cat.label) },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    darkTheme: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(transaction.category.badgeContainerColor(darkTheme)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = transaction.category.icon(),
                contentDescription = transaction.category.label,
                modifier = Modifier.size(19.dp),
                tint = transaction.category.badgeIconColor(darkTheme)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.merchantName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "${transaction.category.label} · ${formatTime(transaction.transactionDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (transaction.receiptLocalPath != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = "Ada struk",
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            val isIncome = transaction.type == TransactionType.INCOME
            Text(
                text = if (isIncome) "+${formatRupiah(transaction.amount)}" else "-${formatRupiah(transaction.amount)}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isIncome) SyncOkLight else MaterialTheme.colorScheme.onSurface
            )
            if (transaction.syncStatus == SyncStatus.SYNCED) {
                Text(
                    text = "Tersinkron",
                    style = MaterialTheme.typography.labelSmall,
                    color = SyncOkLight
                )
            }
        }
    }
}

@Composable
private fun TransactionReceiptDetailSheet(
    transaction: Transaction,
    darkTheme: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val parsedItems = remember(transaction.itemsJson) {
        transaction.itemsJson?.let { raw ->
            runCatching { Json.decodeFromString<List<ReceiptLineItem>>(raw) }.getOrNull()
        }.orEmpty()
    }

    val receiptBitmap by produceState<Bitmap?>(initialValue = null, transaction.receiptLocalPath) {
        val path = transaction.receiptLocalPath ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                if (path.startsWith("content://") || path.startsWith("file://")) {
                    context.contentResolver.openInputStream(Uri.parse(path))?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                } else {
                    val file = File(path)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath, opts) else null
                }
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SerratedReceiptCard {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(transaction.category.badgeContainerColor(darkTheme)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = transaction.category.icon(),
                            contentDescription = null,
                            tint = transaction.category.badgeIconColor(darkTheme)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = transaction.merchantName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${transaction.category.label} · ${formatDateGroupLabel(transaction.transactionDate)}, ${formatTime(transaction.transactionDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "TOTAL",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiah(transaction.amount),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (parsedItems.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "RINCIAN ITEM (${parsedItems.size})",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        parsedItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (item.quantity > 1) "${item.name} x${item.quantity}" else item.name,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatRupiah(item.price),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                transaction.note?.takeIf { it.isNotBlank() }?.let { note ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        receiptBitmap?.let { bmp ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "FOTO STRUK",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Foto struk",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = OverBudgetError)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hapus", color = OverBudgetError)
            }
            Button(
                onClick = onEdit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Edit")
            }
        }
    }
}

@Composable
private fun EmptyLedgerCard(
    isFiltered: Boolean,
    onResetFilter: () -> Unit,
    onAddManualClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (isFiltered) "Tidak ada transaksi yang cocok" else "Belum ada transaksi bulan ini",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isFiltered) "Coba ubah kata kunci pencarian atau reset filter kategori."
                else "Ketuk Scan Struk di kanan bawah atau tombol + di kanan atas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = if (isFiltered) onResetFilter else onAddManualClick,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isFiltered) "Reset Filter" else "Catat Pengeluaran")
            }
        }
    }
}
