package com.example.ui

import android.app.Application
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.db.DiscountedTransaction
import com.example.data.model.ReceiptItem
import com.example.data.repository.DiscountRepository
import com.example.network.GeminiService
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class DiscountViewModel(
    application: Application,
    private val repository: DiscountRepository
) : AndroidViewModel(application) {

    private val TAG = "DiscountViewModel"

    // --- State for the Current Receipt Construction ---
    private val _receiptItems = MutableStateFlow<List<ReceiptItem>>(emptyList())
    val receiptItems: StateFlow<List<ReceiptItem>> = _receiptItems.asStateFlow()

    // --- State for Customer Details ---
    var customerName = MutableStateFlow("")
        private set
    var customerIdNo = MutableStateFlow("")
        private set
    var customerType = MutableStateFlow("SENIOR") // "SENIOR" or "PWD"
        private set

    // --- State for Save Status ---
    private val _saveStatus = MutableStateFlow<String?>(null)
    val saveStatus: StateFlow<String?> = _saveStatus.asStateFlow()

    // --- State for OCR Scanning ---
    private val _ocrLoading = MutableStateFlow(false)
    val ocrLoading: StateFlow<Boolean> = _ocrLoading.asStateFlow()

    private val _ocrError = MutableStateFlow<String?>(null)
    val ocrError: StateFlow<String?> = _ocrError.asStateFlow()

    // --- State for Selected Tax Period ---
    private val _selectedPeriod = MutableStateFlow<String>("")
    val selectedPeriod: StateFlow<String> = _selectedPeriod.asStateFlow()

    // --- Database Flows ---
    val allTransactions: StateFlow<List<DiscountedTransaction>> = repository.allTransactions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allTaxPeriods: StateFlow<List<String>> = repository.allTaxPeriods
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Transactions filtered by selectedPeriod (if selectedPeriod is empty, default to latest month, or show all)
    val filteredTransactions: StateFlow<List<DiscountedTransaction>> = combine(
        _selectedPeriod,
        allTransactions
    ) { period, txs ->
        if (period.isEmpty()) {
            txs
        } else {
            txs.filter { it.taxPeriod == period }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Current date formatters
    private val periodFormatter = SimpleDateFormat("yyyy-MM", Locale.US)
    private val displayDateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    init {
        // Automatically select the latest period if available, or current month
        viewModelScope.launch {
            allTaxPeriods.collect { periods ->
                if (periods.isNotEmpty() && _selectedPeriod.value.isEmpty()) {
                    _selectedPeriod.value = periods.first()
                } else if (_selectedPeriod.value.isEmpty()) {
                    _selectedPeriod.value = periodFormatter.format(Date())
                }
            }
        }
    }

    // --- Computed Values for Current Basket ---
    // 1. Total Gross Amount (Original retail price before discounts)
    val totalGrossAmount: StateFlow<Double> = _receiptItems.map { items ->
        items.sumOf { it.price * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // 2. VAT Exempt Sales (Purchase vatable portion of eligible items stripped of VAT)
    val vatExemptSales: StateFlow<Double> = _receiptItems.map { items ->
        items.filter { it.isDiscountable }.sumOf { item ->
            val itemSum = item.price * item.quantity
            if (item.isVatable) {
                itemSum / 1.12
            } else {
                itemSum
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // 3. Stripped VAT Amount (12% VAT amount we subtracted)
    val vatAmountStripped: StateFlow<Double> = _receiptItems.map { items ->
        items.filter { it.isDiscountable && it.isVatable }.sumOf { item ->
            val itemSum = item.price * item.quantity
            itemSum - (itemSum / 1.12)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // 4. 20% Discount (Discount amount calculated on the VAT-exempt sales amount)
    val discountAmount: StateFlow<Double> = vatExemptSales.map { exemptSales ->
        exemptSales * 0.20
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // 5. Non-Discountable Total (Total price for non-eligible items, keeping 12% VAT if any)
    val nonDiscountableTotal: StateFlow<Double> = _receiptItems.map { items ->
        items.filter { !it.isDiscountable }.sumOf { it.price * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // 6. Final Payable Amount (Exempted/discounted eligible items + full non-eligible items)
    val finalPayableAmount: StateFlow<Double> = combine(
        vatExemptSales,
        discountAmount,
        nonDiscountableTotal
    ) { exempt, discount, nonDiscountable ->
        (exempt - discount) + nonDiscountable
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // --- Action Methods ---

    fun setCustomerName(name: String) {
        customerName.value = name
    }

    fun setCustomerIdNo(idNo: String) {
        customerIdNo.value = idNo
    }

    fun setCustomerType(type: String) {
        customerType.value = type
    }

    fun selectPeriod(period: String) {
        _selectedPeriod.value = period
    }

    fun addItem(item: ReceiptItem) {
        _receiptItems.value = _receiptItems.value + item
    }

    fun updateItem(index: Int, updatedItem: ReceiptItem) {
        val list = _receiptItems.value.toMutableList()
        if (index in list.indices) {
            list[index] = updatedItem
            _receiptItems.value = list
        }
    }

    fun removeItem(index: Int) {
        val list = _receiptItems.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _receiptItems.value = list
        }
    }

    fun clearBasket() {
        _receiptItems.value = emptyList()
        _saveStatus.value = null
        _ocrError.value = null
    }

    fun resetCustomer() {
        customerName.value = ""
        customerIdNo.value = ""
        _saveStatus.value = null
    }

    // Is the Gemini key set?
    fun isGeminiKeyConfigured(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY
        return key.isNotEmpty() && key != "MY_GEMINI_API_KEY"
    }

    // --- Receipt Image Processing (Camera/Gallery) ---
    fun scanImage(bytes: ByteArray, mimeType: String) {
        viewModelScope.launch {
            _ocrLoading.value = true
            _ocrError.value = null
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    throw Exception("Gemini API key is not configured in the Secrets panel in AI Studio. Please add GEMINI_API_KEY to proceed.")
                }
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val items = GeminiService.scanReceipt(apiKey, base64, mimeType)
                _receiptItems.value = _receiptItems.value + items
            } catch (e: Exception) {
                Log.e(TAG, "Failed OCR scan", e)
                _ocrError.value = e.localizedMessage ?: "OCR processing failed"
            } finally {
                _ocrLoading.value = false
            }
        }
    }

    // Mock scanning to demonstrate Gemini experience immediately without key or photo
    fun simulateMockScanner() {
        viewModelScope.launch {
            _ocrLoading.value = true
            _ocrError.value = null
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                val items = if (isGeminiKeyConfigured()) {
                    GeminiService.generateMockReceiptItems(apiKey)
                } else {
                    // Local fallback mock generation if there's no API Key available, ensuring perfect user experience!
                    kotlinx.coroutines.delay(1500) // simulated loading
                    listOf(
                        ReceiptItem("Sizzling Sisig Portion", 195.0, 1, isVatable = true, isDiscountable = true),
                        ReceiptItem("Red Iced Tea Glass", 65.0, 1, isVatable = true, isDiscountable = true),
                        ReceiptItem("Family Crispy Pata (Shared)", 680.0, 1, isVatable = true, isDiscountable = false),
                        ReceiptItem("B-Complex Capsule Senior", 18.5, 5, isVatable = false, isDiscountable = true)
                    )
                }
                _receiptItems.value = _receiptItems.value + items
            } catch (e: Exception) {
                Log.e(TAG, "Mock scanner error, using static fallback", e)
                // Reliable static local fallback
                _receiptItems.value = _receiptItems.value + listOf(
                    ReceiptItem("Sizzling Sisig Portion", 195.0, 1, isVatable = true, isDiscountable = true),
                    ReceiptItem("Red Iced Tea Glass", 65.0, 1, isVatable = true, isDiscountable = true),
                    ReceiptItem("Family Crispy Pata (Shared)", 680.0, 1, isVatable = true, isDiscountable = false),
                    ReceiptItem("B-Complex Capsule Senior", 18.5, 5, isVatable = false, isDiscountable = true)
                )
            } finally {
                _ocrLoading.value = false
            }
        }
    }

    // --- Save Transaction to BIR Logbook ---
    fun saveTransaction() {
        if (_receiptItems.value.isEmpty()) {
            _saveStatus.value = "Error: Receipt is empty"
            return
        }
        if (customerName.value.trim().isEmpty()) {
            _saveStatus.value = "Error: Customer Name is required"
            return
        }
        if (customerIdNo.value.trim().isEmpty()) {
            _saveStatus.value = "Error: OSCA / PWD ID is required"
            return
        }

        viewModelScope.launch {
            try {
                val moshi = Moshi.Builder().build()
                val listType = Types.newParameterizedType(List::class.java, ReceiptItem::class.java)
                val jsonStr = moshi.adapter<List<ReceiptItem>>(listType).toJson(_receiptItems.value)

                val now = System.currentTimeMillis()
                val currentPeriod = periodFormatter.format(Date(now))

                val transaction = DiscountedTransaction(
                    date = now,
                    customerName = customerName.value.trim(),
                    idNo = customerIdNo.value.trim(),
                    customerType = customerType.value,
                    totalGrossAmount = totalGrossAmount.value,
                    vatExemptSales = vatExemptSales.value,
                    vatAmountStripped = vatAmountStripped.value,
                    discountAmount = discountAmount.value,
                    nonDiscountableTotal = nonDiscountableTotal.value,
                    finalPayableAmount = finalPayableAmount.value,
                    taxPeriod = currentPeriod,
                    itemsJson = jsonStr
                )

                repository.insertTransaction(transaction)

                _saveStatus.value = "Success: Logbook entry saved!"
                clearBasket()
                resetCustomer()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save transaction", e)
                _saveStatus.value = "Save Failed: ${e.localizedMessage}"
            }
        }
    }

    fun deleteTransaction(id: Int) {
        viewModelScope.launch {
            try {
                repository.deleteTransactionById(id)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete transaction", e)
            }
        }
    }

    // --- Generate Text Export / CSV string ---
    fun generatePeriodCSVExport(period: String, txs: List<DiscountedTransaction>): String {
        val s = StringBuilder()
        s.append("BIR TAX REPORT AND SENIOR/PWD REGISTER EXPORT\n")
        s.append("TAX PERIOD: $period\n")
        s.append("DATE GENERATED: ${displayDateFormatter.format(Date())}\n")
        s.append("------------------------------------------------------------------------------------------\n")
        s.append("Transaction ID,Date/Time,Customer Name,Customer Type,OSCA/PWD ID,Gross Sales,VAT-Exempt Sales,VAT Stripped,20% Discount,Non-Discountable portion,Net Sales Received\n")
        
        txs.forEach { tx ->
            val formattedDate = displayDateFormatter.format(Date(tx.date))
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
        s.append("Total Transactions: ${txs.size}\n")
        s.append("Total original Gross sales: Php ${String.format("%,.2f", txs.sumOf { it.totalGrossAmount })}\n")
        s.append("Total VAT-Exempt portion: Php ${String.format("%,.2f", txs.sumOf { it.vatExemptSales })}\n")
        s.append("Total VAT Stripped (12% Exemption): Php ${String.format("%,.2f", txs.sumOf { it.vatAmountStripped })}\n")
        s.append("Total discounts granted (20% Deductible): Php ${String.format("%,.2f", txs.sumOf { it.discountAmount })}\n")
        s.append("Total non-discountable sales: Php ${String.format("%,.2f", txs.sumOf { it.nonDiscountableTotal })}\n")
        s.append("Total actual sales revenue received net: Php ${String.format("%,.2f", txs.sumOf { it.finalPayableAmount })}\n")
        return s.toString()
    }
}

class DiscountViewModelFactory(
    private val application: Application,
    private val repository: DiscountRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DiscountViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DiscountViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
