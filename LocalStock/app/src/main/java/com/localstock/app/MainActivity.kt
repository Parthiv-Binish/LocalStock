package com.localstock.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.launch
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.localstock.app.data.*
import com.localstock.app.backup.DatabaseBackup
import com.localstock.app.documents.InvoicePdf
import android.app.Activity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.localstock.app.backup.AutoBackupWorker
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val backupRequest = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "localstock-auto-backup", ExistingPeriodicWorkPolicy.KEEP, backupRequest
        )
        val db = Room.databaseBuilder(applicationContext, LocalStockDatabase::class.java, "localstock.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF65D9B4), onPrimary = Color(0xFF062B24),
                secondary = Color(0xFF9AB7C5), background = Color(0xFF101820),
                surface = Color(0xFF182631), onSurface = Color(0xFFEAF2F5),
                surfaceVariant = Color(0xFF263945), onSurfaceVariant = Color(0xFFB8C8D0)
            )) { LocalStockApp(db) }
        }
    }
}

private enum class Screen { INVENTORY, BILLING, SCANNER, ADD, PRODUCT, BACKUP, HISTORY, SETTINGS, REPORTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalStockApp(db: LocalStockDatabase) {
    var screen by remember { mutableStateOf(Screen.INVENTORY) }
    var scannedBarcode by remember { mutableStateOf("") }
    var scannerReturnToBilling by remember { mutableStateOf(false) }
    var billingSearch by remember { mutableStateOf("") }
    var selectedProductId by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    val products by (if (search.isBlank()) db.productDao().observeAll() else db.productDao().search(search))
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val sales by db.saleDao().observeSales().collectAsStateWithLifecycle(initialValue = emptyList())
    var message by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var agreementAccepted by remember { mutableStateOf(context.getSharedPreferences("localstock_legal", android.content.Context.MODE_PRIVATE).getBoolean("accepted_v1", false)) }
    var showPrivacy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LocalStock") },
                actions = {
                    IconButton(onClick = { screen = Screen.SETTINGS }) { Icon(Icons.Default.Settings, "Settings") }
                    IconButton(onClick = { screen = Screen.BACKUP }) { Icon(Icons.Default.Backup, "Backup") }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = screen == Screen.INVENTORY, onClick = { screen = Screen.INVENTORY }, icon = { Icon(Icons.Default.Inventory2, null) }, label = { Text("Stock") })
                NavigationBarItem(selected = screen == Screen.BILLING, onClick = { search = ""; screen = Screen.BILLING }, icon = { Icon(Icons.Default.PointOfSale, null) }, label = { Text("Billing") })
                NavigationBarItem(selected = screen == Screen.SCANNER, onClick = { screen = Screen.SCANNER }, icon = { Icon(Icons.Default.QrCodeScanner, null) }, label = { Text("Scan") })
                NavigationBarItem(selected = screen == Screen.HISTORY, onClick = { screen = Screen.HISTORY }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("Sales") })
            }
        },
        floatingActionButton = {
            if (screen == Screen.INVENTORY) FloatingActionButton(onClick = { scannedBarcode = ""; screen = Screen.ADD }) { Icon(Icons.Default.Add, "Add product") }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            when (screen) {
                Screen.INVENTORY -> {
                    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text("Search name, SKU or barcode") }, singleLine = true)
                    Spacer(Modifier.height(12.dp))
                    val lowCount = products.count { it.stockQty <= it.lowStockAt }
                    val stockValue = products.sumOf { it.purchasePrice * it.stockQty }
                    Text("${products.size} products • $lowCount low stock", style = MaterialTheme.typography.titleSmall)
                    Text("Stock cost value: ₹${"%.2f".format(stockValue)}", style = MaterialTheme.typography.bodySmall)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(products, key = { it.id }) { p ->
                            Card(Modifier.fillMaxWidth().clickable { selectedProductId = p.id; screen = Screen.PRODUCT }) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                                        Text("SKU ${p.sku}  •  ${p.barcode ?: "No barcode"}", style = MaterialTheme.typography.bodySmall)
                                        Text("₹${"%.2f".format(p.sellingPrice)}  •  Stock ${p.stockQty}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (p.stockQty <= p.lowStockAt) AssistChip(onClick = {}, label = { Text("Low stock") })
                                }
                            }
                        }
                    }
                }
                Screen.ADD -> AddProductScreen(db, scannedBarcode, onSaved = {
                    message = "Product saved"
                    if (scannerReturnToBilling) { scannerReturnToBilling = false; billingSearch = scannedBarcode; screen = Screen.BILLING }
                    else screen = Screen.INVENTORY
                }, onCancel = {
                    if (scannerReturnToBilling) { scannerReturnToBilling = false; screen = Screen.BILLING }
                    else screen = Screen.INVENTORY
                })
                Screen.PRODUCT -> products.firstOrNull { it.id == selectedProductId }?.let { product -> ProductDetailScreen(db, product, onBack = { screen = Screen.INVENTORY }, onSaved = { message = it; screen = Screen.INVENTORY }) } ?: Text("Product not found.")
                Screen.SCANNER -> ScannerScreen(
                    onBarcode = { code ->
                        scope.launch {
                            val existing = db.productDao().activeByBarcode(code)
                            if (existing != null) {
                                if (scannerReturnToBilling) {
                                    billingSearch = code
                                    scannerReturnToBilling = false
                                    message = "Found ${existing.name}. Add it to the bill."
                                    screen = Screen.BILLING
                                } else {
                                    message = "Already in inventory: ${existing.name}"
                                    screen = Screen.INVENTORY
                                }
                            } else {
                                scannedBarcode = code
                                screen = Screen.ADD
                            }
                        }
                    },
                    onManual = { screen = Screen.ADD }
                )
                Screen.BILLING -> BillingScreen(db, products, initialQuery = billingSearch, onScan = { search = ""; scannerReturnToBilling = true; screen = Screen.SCANNER }, onMessage = { message = it })
                Screen.HISTORY -> InvoiceHistoryScreen(db, onReports = { screen = Screen.REPORTS })
                Screen.REPORTS -> SalesReportsScreen(db, onBack = { screen = Screen.HISTORY })
                Screen.BACKUP -> BackupScreen(db)
                Screen.SETTINGS -> SettingsScreen(db)
            }
        }
    }
    message?.let { msg ->
        LaunchedEffect(msg) { kotlinx.coroutines.delay(2200); message = null }
        SnackbarHost(hostState = remember { SnackbarHostState() })
        Text(msg, modifier = Modifier.padding(8.dp), color = MaterialTheme.colorScheme.primary)
    }
    if (!agreementAccepted) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Welcome to LocalStock") },
            text = { Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Before you continue, please review how LocalStock works.", style = MaterialTheme.typography.titleSmall)
                Text("LocalStock stores your inventory, sales, invoices and settings on this device. No account is required.")
                Text("If you use barcode lookup, only the barcode is sent to our Render catalogue service and public product catalogues. Product details may be incomplete or inaccurate and must be checked.")
                Text("You are responsible for prices, GST, invoice compliance, backups and protecting exported business data.")
                Text("Security notice: the current local database and exported backup ZIP are not yet encrypted. Use a trusted, screen-locked device and protect exported files. Do not store highly sensitive customer data until encryption is implemented.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text("LocalStock does not process UPI, card or bank payments. Payment methods are recorded for bookkeeping only.")
                TextButton(onClick = { showPrivacy = true }) { Text("Read privacy and data details") }
            } },
            confirmButton = { TextButton(onClick = {
                context.getSharedPreferences("localstock_legal", android.content.Context.MODE_PRIVATE).edit().putBoolean("accepted_v1", true).apply()
                agreementAccepted = true
            }) { Text("Agree and continue") } }
        )
    }
    if (showPrivacy) AlertDialog(
        onDismissRequest = { showPrivacy = false },
        title = { Text("Privacy and data use") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("On-device data: products, prices, stock, invoices, sales and optional customer details stay in the local app database.")
            Text("Online lookup: the scanned barcode is sent to LocalStock's Render API. The API checks Open Food Facts, Open Products Facts, Open Beauty Facts, Open Pet Food Facts and UPCitemdb Trial. Those providers receive the barcode and normal network metadata.")
            Text("The lookup API is designed not to store product lookup history or business records. Hosting providers may keep operational logs under their own policies.")
            Text("Camera access is used for barcode scanning. Internet is used for optional catalogue lookup. You can continue manually or use the app offline.")
            Text("Exported backups may contain sensitive business/customer data. Store them securely. App-private backups may be lost if the app is uninstalled or the device is lost.")
            Text("This is a plain-language in-app summary. Full draft: docs/PRIVACY_POLICY.md in the LocalStock repository.")
        } },
        confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Close") } }
    )
}

@Composable
private fun ProductDetailScreen(db: LocalStockDatabase, product: Product, onBack: () -> Unit, onSaved: (String) -> Unit) {
    var name by remember(product.id) { mutableStateOf(product.name) }
    var sku by remember(product.id) { mutableStateOf(product.sku) }
    var barcode by remember(product.id) { mutableStateOf(product.barcode ?: "") }
    var brand by remember(product.id) { mutableStateOf(product.brand) }
    var category by remember(product.id) { mutableStateOf(product.category) }
    var unit by remember(product.id) { mutableStateOf(product.unit) }
    var cost by remember(product.id) { mutableStateOf(product.purchasePrice.toString()) }
    var selling by remember(product.id) { mutableStateOf(product.sellingPrice.toString()) }
    var mrp by remember(product.id) { mutableStateOf(product.mrpPrice.toString()) }
    var low by remember(product.id) { mutableStateOf(product.lowStockAt.toString()) }
    var gst by remember(product.id) { mutableStateOf((product.gstRateBasisPoints / 100.0).toString()) }
    var description by remember(product.id) { mutableStateOf(product.description) }
    var adjustment by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("CORRECTION") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmArchive by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null); Text("Back") }
            Text("Product details", style = MaterialTheme.typography.headlineSmall)
        }
        Text("Current stock: ${product.stockQty} ${product.unit}", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Product name") }, singleLine = true)
        OutlinedTextField(sku, { sku = it }, Modifier.fillMaxWidth(), label = { Text("SKU") }, singleLine = true)
        OutlinedTextField(barcode, { barcode = it }, Modifier.fillMaxWidth(), label = { Text("Barcode") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(brand, { brand = it }, Modifier.weight(1f), label = { Text("Brand") }, singleLine = true)
            OutlinedTextField(category, { category = it }, Modifier.weight(1f), label = { Text("Category") }, singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(unit, { unit = it }, Modifier.weight(1f), label = { Text("Unit") }, singleLine = true)
            OutlinedTextField(low, { low = it }, Modifier.weight(1f), label = { Text("Low stock at") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(cost, { cost = it }, Modifier.weight(1f), label = { Text("Purchase ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(selling, { selling = it }, Modifier.weight(1f), label = { Text("Selling ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(mrp, { mrp = it }, Modifier.weight(1f), label = { Text("MRP ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(gst, { gst = it }, Modifier.weight(1f), label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 2)
        Button(onClick = {
            val c = cost.toDoubleOrNull(); val s = selling.toDoubleOrNull(); val m = mrp.toDoubleOrNull() ?: 0.0
            val l = low.toIntOrNull(); val g = gst.toDoubleOrNull()
            if (name.isBlank() || sku.isBlank() || c == null || s == null || c < 0 || s < 0 || m < 0 ||
                (mrp.isNotBlank() && mrp.toDoubleOrNull() == null) || l == null || l < 0 || g == null || g !in 0.0..100.0) {
                error = "Check product name, SKU, prices, stock threshold and GST."
            } else scope.launch {
                try {
                    db.productDao().updateProduct(product.id, name.trim(), sku.trim(), category.trim(), brand.trim(), unit.trim().ifBlank { "pcs" },
                        barcode.trim().ifBlank { null }, c, s, m, description.trim(), MoneyMath.percentToBasisPoints(g), l)
                    onSaved("Product updated.")
                } catch (e: Exception) { error = e.message ?: "Could not update product. SKU or barcode may already exist." }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save product changes") }

        Divider()
        Text("Adjust stock", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(adjustment, { adjustment = it }, Modifier.fillMaxWidth(), label = { Text("Quantity change (+5 or -2)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(reason, { reason = it.uppercase(Locale.ROOT) }, Modifier.fillMaxWidth(), label = { Text("Reason: PURCHASE / DAMAGE / CORRECTION / RETURN / OTHER") }, singleLine = true)
        OutlinedButton(onClick = {
            val delta = adjustment.toIntOrNull()
            if (delta == null || delta == 0) error = "Enter a non-zero whole-number stock adjustment."
            else scope.launch {
                try {
                    InventoryRepository(db).adjustStock(product.id, delta, reason)
                    onSaved("Stock adjusted and recorded.")
                } catch (e: Exception) { error = e.message ?: "Stock adjustment failed." }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save stock adjustment") }
        OutlinedButton(onClick = { confirmArchive = true }, modifier = Modifier.fillMaxWidth()) { Text("Archive product") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirmArchive) AlertDialog(
        onDismissRequest = { confirmArchive = false },
        title = { Text("Archive product?") },
        text = { Text("The product will disappear from active inventory but its past invoices will remain.") },
        confirmButton = { TextButton(onClick = {
            confirmArchive = false
            scope.launch {
                try { InventoryRepository(db).archiveProduct(product.id); onSaved("Product archived.") }
                catch (e: Exception) { error = e.message ?: "Could not archive product." }
            }
        }) { Text("Archive") } },
        dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text("Cancel") } }
    )
}

@Composable
private fun AddProductScreen(db: LocalStockDatabase, initialBarcode: String, onSaved: () -> Unit, onCancel: () -> Unit) {
    var barcode by remember(initialBarcode) { mutableStateOf(initialBarcode) }
    var lookupLoading by remember { mutableStateOf(false) }
    var lookupMessage by remember { mutableStateOf<String?>(null) }
    var lookupDoneFor by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("LS-${System.currentTimeMillis().toString().takeLast(8)}") }
    var brand by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("pcs") }
    var purchase by remember { mutableStateOf("") }
    var selling by remember { mutableStateOf("") }
    var mrp by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("0") }
    var low by remember { mutableStateOf("5") }
    var gst by remember { mutableStateOf("0") }
    val lookupProduct: suspend (String) -> Unit = { code ->
        if (code.isNotBlank()) {
            lookupLoading = true
            lookupMessage = "Looking up product details online…"
            try {
                val found = ProductLookupRepository().findByBarcode(code)
                if (found != null) {
                    if (name.isBlank()) name = found.name
                    if (brand.isBlank()) brand = found.brand
                    if (category.isBlank()) category = found.category
                    if (unit == "pcs" && found.unit.isNotBlank()) unit = found.unit
                    lookupMessage = "Product details found via " + found.source + ". Review them, then enter your shop prices and stock."
                } else {
                    lookupMessage = "No catalogue match. You can still add this product manually."
                }
            } catch (e: Exception) {
                lookupMessage = (e.message?.takeIf { it.isNotBlank() } ?: "Online lookup unavailable.") + " You can continue manually; inventory remains available."
            } finally { lookupLoading = false }
        }
    }
    LaunchedEffect(initialBarcode) {
        if (initialBarcode.isNotBlank() && lookupDoneFor != initialBarcode) {
            lookupDoneFor = initialBarcode
            lookupProduct(initialBarcode)
        }
    }
    LaunchedEffect(Unit) {
        db.commerceDao().setting("default_low_stock")?.let { low = it }
        db.commerceDao().setting("default_gst_percent")?.let { gst = it }
    }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Add product", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(barcode, { barcode = it }, Modifier.fillMaxWidth(), label = { Text("Barcode (optional)") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { scope.launch { lookupProduct(barcode) } }, enabled = barcode.isNotBlank() && !lookupLoading) {
                Text("Fetch product details")
            }
            if (lookupLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        lookupMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Product name *") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(sku, { sku = it }, Modifier.weight(1f), label = { Text("Internal SKU *") }, singleLine = true)
            OutlinedTextField(unit, { unit = it }, Modifier.weight(1f), label = { Text("Unit") }, singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(brand, { brand = it }, Modifier.weight(1f), label = { Text("Brand") }, singleLine = true)
            OutlinedTextField(category, { category = it }, Modifier.weight(1f), label = { Text("Category") }, singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(purchase, { purchase = it }, Modifier.weight(1f), label = { Text("Cost ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(selling, { selling = it }, Modifier.weight(1f), label = { Text("Selling ₹ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(mrp, { mrp = it }, Modifier.weight(1f), label = { Text("MRP ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(gst, { gst = it }, Modifier.weight(1f), label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(quantity, { quantity = it }, Modifier.weight(1f), label = { Text("Opening stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            OutlinedTextField(low, { low = it }, Modifier.weight(1f), label = { Text("Low stock at") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        }
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 2)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(onClick = {
                val price = selling.toDoubleOrNull()
                val cost = purchase.toDoubleOrNull() ?: 0.0
                val retail = mrp.toDoubleOrNull() ?: 0.0
                val qty = quantity.toIntOrNull()
                val threshold = low.toIntOrNull()
                val gstPercent = gst.toDoubleOrNull() ?: 0.0
                if (name.isBlank() || price == null || qty == null || threshold == null ||
                    cost < 0 || retail < 0 || qty < 0 || threshold < 0 || gstPercent !in 0.0..100.0 ||
                    (purchase.isNotBlank() && purchase.toDoubleOrNull() == null) ||
                    (mrp.isNotBlank() && mrp.toDoubleOrNull() == null) ||
                    (gst.isNotBlank() && gst.toDoubleOrNull() == null)) {
                    error = "Check required fields, prices, stock and GST percentage."
                } else {
                    scope.launch {
                        try {
                            InventoryRepository(db).createProduct(Product(
                                barcode = barcode.trim().ifBlank { null }, sku = sku.trim(), name = name.trim(),
                                category = category.trim(), brand = brand.trim(), unit = unit.trim().ifBlank { "pcs" },
                                purchasePrice = cost, sellingPrice = price, mrpPrice = retail,
                                stockQty = qty, lowStockAt = threshold, description = description.trim(),
                                gstRateBasisPoints = MoneyMath.percentToBasisPoints(gstPercent)
                            ))
                            onSaved()
                        } catch (e: Exception) { error = e.message ?: "Could not save product. Check for duplicate SKU or barcode." }
                    }
                }
            }, modifier = Modifier.weight(1f)) { Text("Save product") }
        }
    }
}

@OptIn(androidx.camera.core.ExperimentalGetImage::class)
@androidx.annotation.OptIn(markerClass = [androidx.camera.core.ExperimentalGetImage::class])
@Composable
private fun ScannerScreen(onBarcode: (String) -> Unit, onManual: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var permissionGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionGranted = it }
    var scanned by remember { mutableStateOf(false) }
    val cameraProviderRef = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var closeScanner by remember { mutableStateOf<(() -> Unit)?>(null) }
    var shutdownExecutor by remember { mutableStateOf<(() -> Unit)?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            cameraProviderRef.value?.unbindAll()
            closeScanner?.invoke()
            shutdownExecutor?.invoke()
        }
    }

    Text("Scan a product barcode", style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(8.dp))
    if (!permissionGranted) {
        Text("Camera permission is needed to scan barcodes.")
        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
    } else {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(400.dp),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    cameraProviderRef.value = provider
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val options = BarcodeScannerOptions.Builder().setBarcodeFormats(
                        Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39,
                        Barcode.FORMAT_QR_CODE
                    ).build()
                    val scanner = BarcodeScanning.getClient(options)
                    closeScanner = { scanner.close() }
                    val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    val executor = Executors.newSingleThreadExecutor()
                    shutdownExecutor = { executor.shutdown() }
                    analysis.setAnalyzer(executor) { proxy ->
                        val media = proxy.image
                        if (media != null && !scanned) {
                            val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                            scanner.process(image)
                                .addOnSuccessListener { codes ->
                                    val value = codes.firstOrNull()?.rawValue
                                    if (!value.isNullOrBlank() && !scanned) {
                                        scanned = true
                                        previewView.post { onBarcode(value) }
                                    }
                                }
                                .addOnCompleteListener { proxy.close() }
                        } else proxy.close()
                    }
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    } catch (_: Exception) { }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onManual, modifier = Modifier.fillMaxWidth()) { Text("Enter product manually") }
}

@Composable
private fun BillingScreen(db: LocalStockDatabase, products: List<Product>, initialQuery: String, onScan: () -> Unit, onMessage: (String) -> Unit) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var taxRate by remember { mutableStateOf("0") }
    var taxInclusive by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        db.commerceDao().setting("default_gst_percent")?.let { taxRate = it }
        db.commerceDao().setting("default_tax_inclusive")?.let { taxInclusive = it.toBoolean() }
    }
    var discount by remember { mutableStateOf("0") }
    val cart = remember { mutableStateMapOf<Long, Int>() }
    val checkoutGate = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val shown = products.filter { it.name.contains(query, true) || it.barcode?.contains(query) == true || it.sku.contains(query, true) }
    val subtotal = cart.entries.sumOf { (id, qty) ->
        val p = products.firstOrNull { it.id == id }
        (p?.sellingPrice ?: 0.0) * qty
    }
    val discountValue = discount.toDoubleOrNull() ?: 0.0
    val taxValue = taxRate.toDoubleOrNull() ?: 0.0

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("New bill", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onScan) { Icon(Icons.Default.QrCodeScanner, null); Text("Scan") }
    }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Find product by name / barcode / SKU") }, singleLine = true)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(shown, key = { it.id }) { p ->
            ListItem(
                headlineContent = { Text(p.name) },
                supportingContent = { Text("₹${"%.2f".format(p.sellingPrice)} • Available ${p.stockQty}") },
                trailingContent = {
                    Button(onClick = { if (p.stockQty > (cart[p.id] ?: 0)) cart[p.id] = (cart[p.id] ?: 0) + 1 }) { Text("Add") }
                }
            )
        }
    }
    if (cart.isNotEmpty()) {
        Text("Cart items", style = MaterialTheme.typography.titleMedium)
        cart.toMap().forEach { (id, quantity) ->
            val product = products.firstOrNull { it.id == id }
            if (product != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(product.name, style = MaterialTheme.typography.bodyMedium)
                    Text("₹${"%.2f".format(product.sellingPrice * quantity)}", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = {
                    if (quantity <= 1) cart.remove(id) else cart[id] = quantity - 1
                }) { Text("−") }
                Text(quantity.toString())
                TextButton(onClick = {
                    if (quantity < product.stockQty) cart[id] = quantity + 1
                }) { Text("+") }
                TextButton(onClick = { cart.remove(id) }) { Text("Remove") }
            }
        }
        TextButton(onClick = { cart.clear() }) { Text("Clear cart") }
        OutlinedTextField(customerName, { customerName = it }, Modifier.fillMaxWidth(), label = { Text("Customer name (optional)") }, singleLine = true)
        OutlinedTextField(customerPhone, { customerPhone = it }, Modifier.fillMaxWidth(), label = { Text("Customer phone (optional)") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(discount, { discount = it }, Modifier.weight(1f), label = { Text("Discount ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(taxRate, { taxRate = it }, Modifier.weight(1f), label = { Text("Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
            Text("Prices include tax")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("CASH", "UPI", "CARD", "OTHER").forEach { method ->
                FilterChip(selected = paymentMethod == method, onClick = { paymentMethod = method }, label = { Text(method) })
            }
        }
        Text("Cart: ${cart.values.sum()} items • Subtotal ₹${"%.2f".format(subtotal)}")
        Text("Discount ₹${"%.2f".format(discountValue)} • Tax ${taxValue}%")
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val valid = cart.isNotEmpty() && !busy && discountValue >= 0 && taxValue in 0.0..100.0 &&
        discountValue <= subtotal && (discount.isBlank() || discount.toDoubleOrNull() != null) &&
        (taxRate.isBlank() || taxRate.toDoubleOrNull() != null)
    Button(
        enabled = valid,
        onClick = {
            if (checkoutGate.compareAndSet(false, true)) {
                busy = true
                error = null
                scope.launch {
                    try {
                    val result = CheckoutRepository(db).checkout(
                        CheckoutInput(
                            lines = cart.map { CheckoutLineInput(it.key, it.value) },
                            paymentMethod = paymentMethod,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            discountPaise = java.math.BigDecimal.valueOf(discountValue).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact(),
                            taxRateBasisPoints = MoneyMath.percentToBasisPoints(taxValue),
                            taxInclusive = taxInclusive
                        )
                    )
                    cart.clear()
                    customerName = ""
                    customerPhone = ""
                    discount = "0"
                    onMessage("Sale ${result.invoiceNumber} saved • ₹${"%.2f".format(result.totalPaise / 100.0)}")
                } catch (e: Exception) {
                    error = e.message ?: "Checkout failed. No sale was saved."
                    } finally {
                        busy = false
                        checkoutGate.set(false)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text(if (busy) "Saving bill…" else "Complete sale") }
    }
}

@Composable
private fun SettingsScreen(db: LocalStockDatabase) {
    val scope = rememberCoroutineScope()
    var shopName by remember { mutableStateOf("My Store") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("LS") }
    var defaultGst by remember { mutableStateOf("0") }
    var lowStock by remember { mutableStateOf("5") }
    var taxInclusive by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        shopName = db.commerceDao().setting("shop_name") ?: shopName
        phone = db.commerceDao().setting("shop_phone") ?: ""
        address = db.commerceDao().setting("shop_address") ?: ""
        prefix = db.commerceDao().setting("invoice_prefix") ?: "LS"
        defaultGst = db.commerceDao().setting("default_gst_percent") ?: "0"
        lowStock = db.commerceDao().setting("default_low_stock") ?: "5"
        taxInclusive = db.commerceDao().setting("default_tax_inclusive")?.toBoolean() ?: false
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Business settings", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(shopName, { shopName = it }, Modifier.fillMaxWidth(), label = { Text("Shop name") }, singleLine = true)
        OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("Shop phone") }, singleLine = true)
        OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text("Shop address") }, minLines = 2)
        OutlinedTextField(prefix, { prefix = it }, Modifier.fillMaxWidth(), label = { Text("Invoice prefix") }, singleLine = true)
        OutlinedTextField(defaultGst, { defaultGst = it }, Modifier.fillMaxWidth(), label = { Text("Default GST % (0 if not applicable)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        OutlinedTextField(lowStock, { lowStock = it }, Modifier.fillMaxWidth(), label = { Text("Default low-stock threshold") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
            Text("Selling prices include tax by default")
        }
        Text("Tax settings are configurable. Confirm your GST registration and applicable tax rates with your accountant.")
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        HorizontalDivider()
        Text("Privacy, agreement & security", style = MaterialTheme.typography.titleMedium)
        Text("Your business data is stored locally. Exported backups are not password protected; keep them in a secure location.", style = MaterialTheme.typography.bodySmall)
        Text("Catalogue lookup sends only the barcode to the LocalStock Render API and configured public catalogues.", style = MaterialTheme.typography.bodySmall)
        Text("Review the privacy policy and user agreement drafts in the repository before commercial deployment.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val gst = defaultGst.toDoubleOrNull()
            val threshold = lowStock.toIntOrNull()
            if (shopName.isBlank() || prefix.isBlank() || prefix.length > 8 || !prefix.matches(Regex("[A-Za-z0-9-]+")) ||
                gst == null || gst !in 0.0..100.0 || threshold == null || threshold < 0) {
                status = "Check shop name, invoice prefix, GST and stock threshold."
            } else scope.launch {
                try {
                    db.commerceDao().putSetting(AppSetting("shop_name", shopName.trim()))
                    db.commerceDao().putSetting(AppSetting("shop_phone", phone.trim()))
                    db.commerceDao().putSetting(AppSetting("shop_address", address.trim()))
                    db.commerceDao().putSetting(AppSetting("invoice_prefix", prefix.trim()))
                    db.commerceDao().putSetting(AppSetting("default_gst_percent", gst.toString()))
                    db.commerceDao().putSetting(AppSetting("default_low_stock", threshold.toString()))
                    db.commerceDao().putSetting(AppSetting("default_tax_inclusive", taxInclusive.toString()))
                    status = "Settings saved on this device."
                } catch (e: Exception) { status = e.message ?: "Could not save settings." }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save settings") }
    }
}

@Composable
private fun SalesReportsScreen(db: LocalStockDatabase, onBack: () -> Unit) {
    var period by remember { mutableStateOf("7 days") }
    var total by remember { mutableLongStateOf(0L) }
    var count by remember { mutableIntStateOf(0) }
    var payments by remember { mutableStateOf<List<PaymentSummary>>(emptyList()) }
    var products by remember { mutableStateOf<List<ProductSalesSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(period) {
        loading = true
        val day = java.util.Calendar.getInstance()
        day.set(java.util.Calendar.HOUR_OF_DAY, 0); day.set(java.util.Calendar.MINUTE, 0)
        day.set(java.util.Calendar.SECOND, 0); day.set(java.util.Calendar.MILLISECOND, 0)
        val days = when (period) { "Today" -> 1; "30 days" -> 30; else -> 7 }
        day.add(java.util.Calendar.DAY_OF_YEAR, -(days - 1))
        val from = day.timeInMillis
        val until = System.currentTimeMillis() + 1
        total = db.commerceDao().salesTotalBetween(from, until)
        count = db.commerceDao().salesCountBetween(from, until)
        payments = db.commerceDao().paymentSummary(from, until)
        products = db.commerceDao().topProducts(from, until)
        loading = false
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null); Text("Back") }
            Text("Sales reports", style = MaterialTheme.typography.headlineSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Today", "7 days", "30 days").forEach { value ->
                FilterChip(selected = period == value, onClick = { period = value }, label = { Text(value) })
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("Sales total", style = MaterialTheme.typography.titleSmall)
        Text("₹${"%.2f".format(total / 100.0)}", style = MaterialTheme.typography.headlineMedium)
        Text("$count completed bills")
        Divider()
        Text("Payment methods", style = MaterialTheme.typography.titleMedium)
        if (payments.isEmpty()) Text("No sales in this period.")
        payments.forEach { item ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${item.paymentMethod} • ${item.billCount} bills")
                Text("₹${"%.2f".format(item.totalPaise / 100.0)}")
            }
        }
        Divider()
        Text("Top-selling products", style = MaterialTheme.typography.titleMedium)
        if (products.isEmpty()) Text("No product sales in this period.")
        products.forEach { item ->
            Column {
                Text(item.productName, style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${item.quantitySold} sold")
                    Text("₹${"%.2f".format(item.revenuePaise / 100.0)}")
                }
                Text("Estimated gross margin: ₹${"%.2f".format((item.revenuePaise - item.costPaise) / 100.0)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("Profit is an estimate based on saved purchase cost; it excludes overheads and other expenses.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InvoiceHistoryScreen(db: LocalStockDatabase, onReports: () -> Unit) {
    val context = LocalContext.current
    val invoices by db.commerceDao().observeInvoices().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var selectedInvoice by remember { mutableStateOf<Invoice?>(null) }
    var invoiceToVoid by remember { mutableStateOf<Invoice?>(null) }
    var voidReason by remember { mutableStateOf("Customer cancellation") }
    var shopName by remember { mutableStateOf("My Store") }
    var shopPhone by remember { mutableStateOf("") }
    var shopAddress by remember { mutableStateOf("") }
    var receiptMode by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        shopName = db.commerceDao().setting("shop_name")?.ifBlank { "My Store" } ?: "My Store"
        shopPhone = db.commerceDao().setting("shop_phone") ?: ""
        shopAddress = db.commerceDao().setting("shop_address") ?: ""
    }
    var status by remember { mutableStateOf<String?>(null) }
    var todaySales by remember { mutableLongStateOf(0L) }
    var todayBills by remember { mutableIntStateOf(0) }
    LaunchedEffect(invoices) {
        val day = java.util.Calendar.getInstance()
        day.set(java.util.Calendar.HOUR_OF_DAY, 0); day.set(java.util.Calendar.MINUTE, 0)
        day.set(java.util.Calendar.SECOND, 0); day.set(java.util.Calendar.MILLISECOND, 0)
        val from = day.timeInMillis
        day.add(java.util.Calendar.DAY_OF_MONTH, 1)
        todaySales = db.commerceDao().salesTotalBetween(from, day.timeInMillis)
        todayBills = db.commerceDao().salesCountBetween(from, day.timeInMillis)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val invoice = selectedInvoice
        if (uri != null && invoice != null) scope.launch {
            try {
                val lines = withContext(Dispatchers.IO) { db.commerceDao().linesForInvoice(invoice.id) }
                withContext(Dispatchers.IO) { InvoicePdf.write(context, uri, invoice, lines, shopName, shopPhone, shopAddress, receiptMode) }
                status = "Invoice PDF saved."
            } catch (e: Exception) { status = e.message ?: "Could not create invoice PDF." }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text("Sales history", style = MaterialTheme.typography.headlineSmall)
        TextButton(onClick = onReports) { Text("Reports") }
    }
    Text("Today: ₹${"%.2f".format(todaySales / 100.0)} • $todayBills bills", style = MaterialTheme.typography.titleMedium)
    Text("${invoices.size} invoices total", style = MaterialTheme.typography.bodySmall)
    status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    if (invoices.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No completed sales yet. Your invoices will appear here.")
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(invoices, key = { it.id }) { invoice ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(invoice.invoiceNumber, style = MaterialTheme.typography.titleMedium)
                        Text(java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(invoice.createdAt)))
                        Text("₹${"%.2f".format(invoice.totalPaise / 100.0)} • ${invoice.paymentMethod} • ${invoice.status}")
                        Row {
                            TextButton(onClick = {
                                selectedInvoice = invoice
                                receiptMode = false
                                pdfLauncher.launch("${invoice.invoiceNumber}-A4.pdf")
                            }) { Text("A4 PDF") }
                            TextButton(onClick = {
                                selectedInvoice = invoice
                                receiptMode = true
                                pdfLauncher.launch("${invoice.invoiceNumber}-receipt.pdf")
                            }) { Text("80mm receipt") }
                        }
                        if (invoice.status == "COMPLETED") TextButton(onClick = { invoiceToVoid = invoice }) { Text("Void sale") }
                    }
                }
            }
        }
    }
    invoiceToVoid?.let { invoice ->
        AlertDialog(
            onDismissRequest = { invoiceToVoid = null },
            title = { Text("Void ${invoice.invoiceNumber}?") },
            text = {
                Column {
                    Text("This records a void and restores the sold quantities to inventory. It does not process a bank, UPI or card refund.")
                    OutlinedTextField(voidReason, { voidReason = it }, Modifier.fillMaxWidth(), label = { Text("Reason") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    invoiceToVoid = null
                    scope.launch {
                        try {
                            RefundRepository(db).voidSale(invoice.id, voidReason)
                            status = "Invoice voided and stock restored."
                        } catch (e: Exception) { status = e.message ?: "Could not void invoice." }
                    }
                }) { Text("Confirm void") }
            },
            dismissButton = { TextButton(onClick = { invoiceToVoid = null }) { Text("Cancel") } }
        )
    }
}


@Composable
private fun BackupScreen(db: LocalStockDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Export a complete local backup file and keep it somewhere safe. The backup itself is not password protected.") }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var pendingCsv by remember { mutableStateOf("") }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val csv = pendingCsv
        if (uri != null && csv.isNotEmpty()) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                        ?: error("Could not open CSV destination.")
                }
                status = "Product CSV exported."
            } catch (e: Exception) { status = e.message ?: "CSV export failed." }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            status = "Creating full backup…"
            try {
                withContext(Dispatchers.IO) { DatabaseBackup.export(context, uri) }
                status = "Full database backup exported successfully."
            } catch (e: Exception) { status = e.message ?: "Backup export failed." }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { restoreUri = uri; confirmRestore = true }
    }

    Text("Backup & restore", style = MaterialTheme.typography.headlineSmall)
    Text("A full backup includes products, invoices, invoice lines, payments, customers, settings and stock movement history.", style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    Button(onClick = { exportLauncher.launch("LocalStock-backup-${System.currentTimeMillis()}.zip") }, modifier = Modifier.fillMaxWidth()) {
        Text("Export full backup")
    }
    OutlinedButton(onClick = {
        scope.launch {
            try {
                val rows = withContext(Dispatchers.IO) { db.productDao().allForExport() }
                val csv = buildString {
                    appendLine("id,barcode,sku,name,brand,category,unit,purchasePrice,sellingPrice,mrpPrice,stockQty,lowStockAt,gstRateBasisPoints,archived")
                    rows.forEach { p ->
                        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
                        appendLine("${p.id},${q(p.barcode ?: "")},${q(p.sku)},${q(p.name)},${q(p.brand)},${q(p.category)},${q(p.unit)},${p.purchasePrice},${p.sellingPrice},${p.mrpPrice},${p.stockQty},${p.lowStockAt},${p.gstRateBasisPoints},${p.isArchived}")
                    }
                }
                pendingCsv = csv
                csvLauncher.launch("localstock-products-${System.currentTimeMillis()}.csv")
            } catch (e: Exception) { status = e.message ?: "CSV export failed." }
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Export products CSV") }
    Text(status, style = MaterialTheme.typography.bodySmall)
    Text("Important: Android app uninstall or device loss can remove local data. Export a full backup regularly and store a copy outside this phone.", style = MaterialTheme.typography.bodySmall)
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false; restoreUri = null },
            title = { Text("Replace local data?") },
            text = { Text("Restoring replaces the current LocalStock database with the selected backup. A temporary copy of the current database is made first. Continue only if you trust this backup.") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = restoreUri
                    confirmRestore = false
                    if (uri != null) scope.launch {
                        status = "Validating and restoring backup…"
                        try {
                            withContext(Dispatchers.IO) { DatabaseBackup.restore(context, uri, db) }
                            status = "Restore completed. Restarting LocalStock…"
                            (context as? Activity)?.recreate()
                        } catch (e: Exception) { status = e.message ?: "Restore failed. Reopen the app and verify your data."; (context as? Activity)?.recreate() }
                    }
                    restoreUri = null
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false; restoreUri = null }) { Text("Cancel") } }
        )
    }
}
