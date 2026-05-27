package com.example.ui.main

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.DiscountedTransaction
import com.example.data.model.ReceiptItem
import com.example.ui.DiscountViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.text.SimpleDateFormat
import java.util.*

enum class ActiveTab {
    VALIDATOR,
    LOGBOOK,
    STATUS_REPORTS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: DiscountViewModel) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(ActiveTab.VALIDATOR) }

    // Collect variables from ViewModel
    val receiptItems by viewModel.receiptItems.collectAsStateWithLifecycle()
    val totalGrossAmount by viewModel.totalGrossAmount.collectAsStateWithLifecycle()
    val vatExemptSales by viewModel.vatExemptSales.collectAsStateWithLifecycle()
    val vatAmountStripped by viewModel.vatAmountStripped.collectAsStateWithLifecycle()
    val discountAmount by viewModel.discountAmount.collectAsStateWithLifecycle()
    val nonDiscountableTotal by viewModel.nonDiscountableTotal.collectAsStateWithLifecycle()
    val finalPayableAmount by viewModel.finalPayableAmount.collectAsStateWithLifecycle()

    val ocrLoading by viewModel.ocrLoading.collectAsStateWithLifecycle()
    val ocrError by viewModel.ocrError.collectAsStateWithLifecycle()
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()

    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val allTaxPeriods by viewModel.allTaxPeriods.collectAsStateWithLifecycle()
    val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

    // Dialog state for adding manual items
    var showAddItemDialog by remember { mutableStateOf(false) }

    // Toast feedback on save
    LaunchedEffect(saveStatus) {
        saveStatus?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    // Photo picker launcher for OCR
    val singlePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let {
                try {
                    val inputStream = context.contentResolver.openInputStream(it)
                    val bytes = inputStream?.readBytes()
                    val mimeType = context.contentResolver.getType(it) ?: "image/jpeg"
                    if (bytes != null) {
                        viewModel.scanImage(bytes, mimeType)
                    } else {
                        Toast.makeText(context, "Failed to read image data", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FactCheck,
                            contentDescription = "App Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "BIR Senior/PWD Validator",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "B2B Legal Tax Compliance",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!viewModel.isGeminiKeyConfigured() && currentTab == ActiveTab.VALIDATOR) {
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "DEMO MODE",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        },
        bottomBar = {
            NavigationBar(
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == ActiveTab.VALIDATOR,
                    onClick = { currentTab = ActiveTab.VALIDATOR },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = "Validator") },
                    label = { Text("Compute") },
                    modifier = Modifier.testTag("nav_tab_validator")
                )
                NavigationBarItem(
                    selected = currentTab == ActiveTab.LOGBOOK,
                    onClick = { currentTab = ActiveTab.LOGBOOK },
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = "Logbook") },
                    label = { Text("Logbook") },
                    modifier = Modifier.testTag("nav_tab_logbook")
                )
                NavigationBarItem(
                    selected = currentTab == ActiveTab.STATUS_REPORTS,
                    onClick = { currentTab = ActiveTab.STATUS_REPORTS },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Reports") },
                    label = { Text("Tax Filing") },
                    modifier = Modifier.testTag("nav_tab_reports")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                ActiveTab.VALIDATOR -> {
                    ValidatorTab(
                        viewModel = viewModel,
                        receiptItems = receiptItems,
                        totalGrossAmount = totalGrossAmount,
                        vatExemptSales = vatExemptSales,
                        vatAmountStripped = vatAmountStripped,
                        discountAmount = discountAmount,
                        nonDiscountableTotal = nonDiscountableTotal,
                        finalPayableAmount = finalPayableAmount,
                        ocrLoading = ocrLoading,
                        ocrError = ocrError,
                        onScanClick = {
                            singlePhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onManualAddClick = { showAddItemDialog = true }
                    )
                }
                ActiveTab.LOGBOOK -> {
                    LogbookTab(
                        transactions = allTransactions,
                        onDeleteClick = { viewModel.deleteTransaction(it) }
                    )
                }
                ActiveTab.STATUS_REPORTS -> {
                    ReportsTab(
                        transactions = filteredTransactions,
                        allPeriods = allTaxPeriods,
                        selectedPeriod = selectedPeriod,
                        onPeriodSelect = { viewModel.selectPeriod(it) },
                        onShareExport = { csvReport ->
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, csvReport)
                                putExtra(Intent.EXTRA_SUBJECT, "BIR Senior/PWD Tax Logbook - $selectedPeriod")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Tax Summary"))
                        }
                    )
                }
            }
        }
    }

    // Manual Add Item Dialog
    if (showAddItemDialog) {
        AddItemDialog(
            onDismiss = { showAddItemDialog = false },
            onAdd = { item ->
                viewModel.addItem(item)
                showAddItemDialog = false
            }
        )
    }
}

// ==========================================
// VALIDATOR TAB (Main Screen Layout)
// ==========================================
@Composable
fun ValidatorTab(
    viewModel: DiscountViewModel,
    receiptItems: List<ReceiptItem>,
    totalGrossAmount: Double,
    vatExemptSales: Double,
    vatAmountStripped: Double,
    discountAmount: Double,
    nonDiscountableTotal: Double,
    finalPayableAmount: Double,
    ocrLoading: Boolean,
    ocrError: String?,
    onScanClick: () -> Unit,
    onManualAddClick: () -> Unit
) {
    val customerName by viewModel.customerName.collectAsStateWithLifecycle()
    val customerIdNo by viewModel.customerIdNo.collectAsStateWithLifecycle()
    val customerType by viewModel.customerType.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cash Register Hot Matrix Card - Shows precisely what numbers cashier outputs to POS!
        item {
            RegisterKeypadOutCard(
                finalPayable = finalPayableAmount,
                discount = discountAmount,
                vatExempt = vatExemptSales,
                vatStripped = vatAmountStripped,
                gross = totalGrossAmount,
                nonDiscountable = nonDiscountableTotal
            )
        }

        // Customer Info Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "BIR Logbook KYC Credentials",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Radio group for customer type
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { viewModel.setCustomerType("SENIOR") }
                        ) {
                            RadioButton(
                                selected = customerType == "SENIOR",
                                onClick = { viewModel.setCustomerType("SENIOR") },
                                modifier = Modifier.testTag("radio_senior")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Senior Citizen", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { viewModel.setCustomerType("PWD") }
                        ) {
                            RadioButton(
                                selected = customerType == "PWD",
                                onClick = { viewModel.setCustomerType("PWD") },
                                modifier = Modifier.testTag("radio_pwd")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PWD Licensee", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { viewModel.setCustomerName(it) },
                        label = { Text("Full Legal Customer Name") },
                        placeholder = { Text("Juan Dela Cruz") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_customer_name"),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) }
                    )

                    OutlinedTextField(
                        value = customerIdNo,
                        onValueChange = { viewModel.setCustomerIdNo(it) },
                        label = { Text(if (customerType == "SENIOR") "OSCA Senior ID card No." else "PWD License Certificate No.") },
                        placeholder = { Text("12-3456-7890") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_customer_id"),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) }
                    )
                }
            }
        }

        // Receipt Scanner OCR Controller Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Automated Receipt Parsing",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Snap or choose a photo of the receipt. Gemini AI automatically registers items, prices, VAT exemption factors, and individual discount qualifications.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )

                    if (ocrLoading) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Gemini AI extracting receipt lines...",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (ocrError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = ocrError,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onScanClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_pickup_image"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            enabled = !ocrLoading
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan Receipt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        FilledTonalButton(
                            onClick = { viewModel.simulateMockScanner() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_demo_mock"),
                            enabled = !ocrLoading
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Quick Demo Run", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Cart Header & Manual Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Receipt Items List (${receiptItems.size})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onManualAddClick,
                        modifier = Modifier.testTag("btn_add_item")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item")
                    }
                    if (receiptItems.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.clearBasket() },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("btn_clear_basket")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
            }
        }

        if (receiptItems.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "Empty Shopping Cart",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "Scan a receipt using Gemini AI above or click 'Add Item' to manually punch in the receipt items.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            itemsIndexed(receiptItems) { index, item ->
                ReceiptItemRow(
                    item = item,
                    onToggleVatable = {
                        viewModel.updateItem(index, item.copy(isVatable = !item.isVatable))
                    },
                    onToggleDiscountable = {
                        viewModel.updateItem(index, item.copy(isDiscountable = !item.isDiscountable))
                    },
                    onDelete = {
                        viewModel.removeItem(index)
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Safe/Submit Section at bottom of calculator tab
        if (receiptItems.isNotEmpty()) {
            item {
                Button(
                    onClick = { viewModel.saveTransaction() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("btn_save_logbook"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Certify & Save to Tax Logbook",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

// ==========================================
// REGISTER KEYPAD OUTPUT CARD (The critical visual summary for the cashier)
// ==========================================
@Composable
fun RegisterKeypadOutCard(
    finalPayable: Double,
    discount: Double,
    vatExempt: Double,
    vatStripped: Double,
    gross: Double,
    nonDiscountable: Double
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "DISCOUNTED TOTAL DUE",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Text(
                        "Php ${String.format("%,.2f", finalPayable)}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                Icon(
                    imageVector = Icons.Default.PointOfSale,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
            }

            Divider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))

            // Sub metrics for register keying
            Text(
                "KEY THESE AMOUNTS IN CASH REGISTER / POS:",
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 0.5.sp
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    POSAmountLabel("VAT Exempt Sale", "Php ${String.format("%.2f", vatExempt)}")
                    Spacer(modifier = Modifier.height(6.dp))
                    POSAmountLabel("12% VAT Exempted", "-Php ${String.format("%.2f", vatStripped)}")
                }
                Column(modifier = Modifier.weight(1f)) {
                    POSAmountLabel("20% SC/PWD Disc.", "Php ${String.format("%.2f", discount)}")
                    Spacer(modifier = Modifier.height(6.dp))
                    POSAmountLabel("Non-Discountable", "Php ${String.format("%.2f", nonDiscountable)}")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Original Regular Total:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Php ${String.format("%.2f", gross)} (Savings: Php ${String.format("%.2f", gross - finalPayable)})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun POSAmountLabel(label: String, value: String) {
    Column {
        Text(
            text = label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

// ==========================================
// RECEIPT ITEM LIST ROW
// ==========================================
@Composable
fun ReceiptItemRow(
    item: ReceiptItem,
    onToggleVatable: () -> Unit,
    onToggleDiscountable: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isDiscountable) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            }
        ),
        border = BorderStroke(
            1.dp,
            if (item.isDiscountable) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isDiscountable) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Eligible SC/PWD",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = item.name,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Price: Php ${String.format("%.2f", item.price)} × ${item.quantity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    val computedRowTotal = item.price * item.quantity
                    if (item.isDiscountable) {
                        val vatExemptPart = if (item.isVatable) computedRowTotal / 1.12 else computedRowTotal
                        val discPart = vatExemptPart * 0.20
                        val netPart = vatExemptPart - discPart
                        Text(
                            text = "Php ${String.format("%.2f", computedRowTotal)}",
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough),
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "Php ${String.format("%.2f", netPart)}",
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "(Save Php ${String.format("%.2f", computedRowTotal - netPart)})",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else {
                        Text(
                            text = "Php ${String.format("%.2f", computedRowTotal)}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Regular Rate",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            Spacer(modifier = Modifier.height(8.dp))

            // Row Controls (Chips to customize BIR properties of this item on the fly!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = item.isVatable,
                        onClick = onToggleVatable,
                        label = { Text("12% VAT", fontSize = 10.sp) },
                        leadingIcon = if (item.isVatable) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        } else null
                    )

                    FilterChip(
                        selected = item.isDiscountable,
                        onClick = onToggleDiscountable,
                        label = { Text("SC/PWD Eligible", fontSize = 10.sp) },
                        leadingIcon = if (item.isDiscountable) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(12.dp)) }
                        } else null
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove Item",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// ADD MANUAL ITEM DIALOG
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemDialog(
    onDismiss: () -> Unit,
    onAdd: (ReceiptItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var isVatable by remember { mutableStateOf(true) }
    var isDiscountable by remember { mutableStateOf(true) }

    var hasError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Add Item Manually",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name / Description") },
                    placeholder = { Text("e.g. Panadol Forte 500mg") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_item_name"),
                    singleLine = true
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it },
                        label = { Text("Price (Php)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("dialog_item_price"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_item_qty"),
                        singleLine = true
                    )
                }

                // Checkboxes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isVatable = !isVatable }
                    ) {
                        Checkbox(
                            checked = isVatable,
                            onCheckedChange = { isVatable = it },
                            modifier = Modifier.testTag("dialog_chk_vatable")
                        )
                        Text("12% Vatable", style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isDiscountable = !isDiscountable }
                    ) {
                        Checkbox(
                            checked = isDiscountable,
                            onCheckedChange = { isDiscountable = it },
                            modifier = Modifier.testTag("dialog_chk_eligible")
                        )
                        Text("SC/PWD Eligible", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (hasError) {
                    Text(
                        "Please fill out Name and valid numbers.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        modifier = Modifier.testTag("dialog_btn_add"),
                        onClick = {
                            val priceValue = priceStr.toDoubleOrNull()
                            val qtyValue = qtyStr.toIntOrNull()
                            if (name.isNotEmpty() && priceValue != null && qtyValue != null) {
                                onAdd(
                                    ReceiptItem(
                                        name = name.trim(),
                                        price = priceValue,
                                        quantity = qtyValue,
                                        isVatable = isVatable,
                                        isDiscountable = isDiscountable
                                    )
                                )
                            } else {
                                hasError = true
                            }
                        }
                    ) {
                        Text("Add to Cart")
                    }
                }
            }
        }
    }
}

// ==========================================
// REGISTRY / LOGBOOK TAB DIRECTORY
// ==========================================
@Composable
fun LogbookTab(
    transactions: List<DiscountedTransaction>,
    onDeleteClick: (Int) -> Unit
) {
    val displayDateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    var expandedTransactionId by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Official BIR Compliance Audit Logbook",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Philippine BIR rules require a digital/physical ledger of all transactions granting senior/PWD VAT-exemption and discount. Securely saved offline locally.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Text("No transactions logged yet", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                    Text(
                        "Certify a discount in Computations to log records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(transactions.size) { index ->
                    val tx = transactions[index]
                    val isExpanded = expandedTransactionId == tx.id

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedTransactionId = if (isExpanded) null else tx.id
                            }
                            .testTag("logbook_card_${tx.id}"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Top Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (tx.customerType == "SENIOR") {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = tx.customerType,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = if (tx.customerType == "SENIOR") {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        }
                                    )
                                }

                                Text(
                                    text = displayDateFormatter.format(Date(tx.date)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = tx.customerName,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Text(
                                text = "ID: ${tx.idNo}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            Spacer(modifier = Modifier.height(8.dp))

                            // Details
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Gross Total", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                    Text("Php ${String.format("%.2f", tx.totalGrossAmount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Discount (20%)", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                    Text("Php ${String.format("%.2f", tx.discountAmount)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Net Paid", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                    Text("Php ${String.format("%.2f", tx.finalPayableAmount)}", fontWeight = FontWeight.Black, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }

                            // Dynamic Expansion to list actual items inside the receipt! Beautiful.
                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Divider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    "RECEIPT LINE ITEMS:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                // Deserialize list of items
                                val itemsList = remember(tx.itemsJson) {
                                    try {
                                        val moshi = Moshi.Builder().build()
                                        val listType = Types.newParameterizedType(List::class.java, ReceiptItem::class.java)
                                        moshi.adapter<List<ReceiptItem>>(listType).fromJson(tx.itemsJson) ?: emptyList()
                                    } catch (e: Exception) {
                                        emptyList<ReceiptItem>()
                                    }
                                }

                                itemsList.forEach { i ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                i.name,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                "Qty ${i.quantity} @ Php ${String.format("%.2f", i.price)} each • ${if (i.isVatable) "Vatable" else "Exempt"}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }

                                        Text(
                                            if (i.isDiscountable) {
                                                val rowTotal = i.price * i.quantity
                                                val NetR = if (i.isVatable) (rowTotal / 1.12) * 0.80 else rowTotal * 0.80
                                                "Php ${String.format("%.2f", NetR)} (Disc.)"
                                            } else {
                                                "Php ${String.format("%.2f", i.price * i.quantity)}"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (i.isDiscountable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                                Spacer(modifier = Modifier.height(12.dp))

                                // Delete and Audit confirmation row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "VAT-Exempt Sale: Php ${String.format("%.2f", tx.vatExemptSales)}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "VAT Exempted: Php ${String.format("%.2f", tx.vatAmountStripped)}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onDeleteClick(tx.id) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier.testTag("btn_delete_tx_${tx.id}"),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Delete Entry")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// REPORTS & MONTHLY EXPORTS TAB
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsTab(
    transactions: List<DiscountedTransaction>,
    allPeriods: List<String>,
    selectedPeriod: String,
    onPeriodSelect: (String) -> Unit,
    onShareExport: (String) -> Unit
) {
    var isDropdownExpanded by remember { mutableStateOf(false) }

    // Aggregate Calculations
    val totalTransactions = transactions.size
    val totalOriginalGross = transactions.sumOf { it.totalGrossAmount }
    val totalVatExempt = transactions.sumOf { it.vatExemptSales }
    val totalVatStripped = transactions.sumOf { it.vatAmountStripped }
    val totalDiscounts = transactions.sumOf { it.discountAmount }
    val totalNetRevenue = transactions.sumOf { it.finalPayableAmount }

    val csvReportString = remember(transactions, selectedPeriod) {
        val s = StringBuilder()
        s.append("BIR TAX REPORT AND SENIOR/PWD REGISTER EXPORT\n")
        s.append("TAX PERIOD: $selectedPeriod\n")
        s.append("DATE GENERATED: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}\n")
        s.append("------------------------------------------------------------------------------------------\n")
        s.append("Transaction ID,Date/Time,Customer Name,Customer Type,OSCA/PWD ID,Gross Sales,VAT-Exempt Sales,VAT Stripped,20% Discount,Non-Discountable portion,Net Sales Received\n")
        
        transactions.forEach { tx ->
            val formattedDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(tx.date))
            s.append("${tx.id},")
            s.append("\"${tx.customerName.replace("\"", "\"\"")}\",")
            s.append("${tx.customerType},")
            s.append("\"${tx.idNo.replace("\"", "\"\"")}\",")
            s.append("${String.format("%.2f", tx.totalGrossAmount)},")
            s.append("${String.format("%.2f", tx.vatExemptSales)},")
            s.append("${String.format("%.2f", tx.vatAmountStripped)},")
            s.append("${String.format("%.2f", tx.discountAmount)},")
            s.append("${String.format("%.2f", tx.nonDiscountableTotal)},")
            s.append("${String.format("%.2f", tx.finalPayableAmount)}\n")
        }
        
        s.append("------------------------------------------------------------------------------------------\n")
        s.append("AGGREGATED MONTHLY TOTALS:\n")
        s.append("Total Transactions: ${transactions.size}\n")
        s.append("Total original Gross sales: Php ${String.format("%,.2f", transactions.sumOf { it.totalGrossAmount })}\n")
        s.append("Total VAT-Exempt portion: Php ${String.format("%,.2f", transactions.sumOf { it.vatExemptSales })}\n")
        s.append("Total VAT Stripped (12% Exemption): Php ${String.format("%,.2f", transactions.sumOf { it.vatAmountStripped })}\n")
        s.append("Total discounts granted (20% Deductible): Php ${String.format("%,.2f", transactions.sumOf { it.discountAmount })}\n")
        s.append("Total non-discountable sales: Php ${String.format("%,.2f", transactions.sumOf { it.nonDiscountableTotal })}\n")
        s.append("Total actual sales revenue received net: Php ${String.format("%,.2f", transactions.sumOf { it.finalPayableAmount })}\n")
        s.toString()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Bureau of Internal Revenue Tax Accountant Portal",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Generate and export your monthly BIR tax file reports. Businesses get audited on these figures. Match these figures precisely in your quarterly and monthly returns.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Period Selection Dropdown
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Tax Filing Period:",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Box {
                    ExposedDropdownMenuBox(
                        expanded = isDropdownExpanded,
                        onExpandedChange = { isDropdownExpanded = !isDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPeriod,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                            modifier = Modifier
                                .width(160.dp)
                                .menuAnchor()
                                .testTag("dropdown_tax_period"),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        ExposedDropdownMenu(
                            expanded = isDropdownExpanded,
                            onDismissRequest = { isDropdownExpanded = false }
                        ) {
                            val displayPeriods = if (allPeriods.isEmpty()) listOf(selectedPeriod) else allPeriods
                            displayPeriods.forEach { period ->
                                DropdownMenuItem(
                                    text = { Text(period, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        onPeriodSelect(period)
                                        isDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // KPI Summary Cards Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KPICard(
                        title = "Tax Credit (20% Discounts)",
                        value = "Php ${String.format("%,.2f", totalDiscounts)}",
                        icon = Icons.Default.Discount,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.primary
                    )
                    KPICard(
                        title = "VAT Exempt Sales Value",
                        value = "Php ${String.format("%,.2f", totalVatExempt)}",
                        icon = Icons.Default.MoneyOff,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KPICard(
                        title = "Total Stripped VAT",
                        value = "Php ${String.format("%,.2f", totalVatStripped)}",
                        icon = Icons.Default.LocalActivity,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    KPICard(
                        title = "Net Revenue Recv.",
                        value = "Php ${String.format("%,.2f", totalNetRevenue)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KPICard(
                        title = "Total Gross Sales",
                        value = "Php ${String.format("%,.2f", totalOriginalGross)}",
                        icon = Icons.Default.TrendingUp,
                        modifier = Modifier.weight(1.5f),
                        color = MaterialTheme.colorScheme.outline
                    )
                    KPICard(
                        title = "Sales Volume",
                        value = "$totalTransactions txs",
                        icon = Icons.Default.Receipt,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Export Controls
        if (transactions.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Export Audit Logsheet",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Share complete BIR tax spreadsheet as a .CSV and ledger format to your store's legal accountant, or save to device files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { onShareExport(csvReportString) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_export_csv"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share CSV Tax Report", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Visual Table Preview
        item {
            Text(
                text = "Ledger Audit Trail Preview",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (transactions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                ) {
                    Text(
                        "No transactions in month $selectedPeriod to display.",
                        color = MaterialTheme.colorScheme.outline,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(transactions.size) { idx ->
                val tx = transactions[idx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.customerName, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("ID: ${tx.idNo} • ${tx.customerType}", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("Php ${String.format("%.2f", tx.finalPayableAmount)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("-Php ${String.format("%.2f", tx.discountAmount)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==========================================
// SMALL UI HELPERS
// ==========================================
@Composable
fun KPICard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
