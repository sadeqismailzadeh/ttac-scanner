package com.drugbarcode.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Basic info from ttac.ir InquiryByUid. The price is NOT here; it comes from nfi.ttac.ir (DrugDetail). */
data class DrugInfo(
    val persianName: String,
    val englishName: String,
    val distributor: String,
    val importer: String,
    val manufacturer: String,
    val gtin: String,
    val irc: String,
    val expiration: String
)

/**
 * Info from nfi.ttac.ir/api/detail/<IRC>, loaded automatically for every scanned drug.
 * [packageConsumerPrice] is in rial, or null when the price is unavailable.
 */
data class DrugDetail(
    val genericName: String,
    val genericCode: String,
    val packageCount: Int,
    val imageUrl: String,
    val packageConsumerPrice: Long?
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TtacTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TtacScannerScreen()
                }
            }
        }
    }
}

private const val PREFS_NAME = "ttac_scanner_prefs"
private const val KEY_DISCLAIMER_SEEN = "disclaimer_seen"

@Composable
fun ContactDialog(
    includeDisclaimer: Boolean,
    onDismiss: () -> Unit
) {
    val c = AppTheme.colors
    val uriHandler = LocalUriHandler.current

    Dialog(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = c.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (includeDisclaimer) {
                            Text(
                                text = "توجه و سلب مسئولیت",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textPrimary
                            )
                            Text(
                                text = "این برنامه به دلیل از کار افتادن اپلیکیشن رسمی تیتک و نیاز داروخانه‌ها به دریافت قیمت‌های به‌روز داروها ساخته شده است.",
                                fontSize = 13.sp,
                                color = c.textBody,
                                lineHeight = 20.sp
                            )
                            Text(
                                text = "این برنامه غیررسمی است و هیچ‌گونه وابستگی به تیتک (TTAC) و سازمان غذا و دارو ندارد. تمامی نام‌ها، علائم تجاری، تصاویر و اطلاعات نمایش‌داده‌شده متعلق به صاحبان و سامانه تیتک است.",
                                fontSize = 13.sp,
                                color = c.textBody,
                                lineHeight = 20.sp
                            )
                            Text(
                                text = "این برنامه تنها درخواست کاربر را مستقیماً از طریق API عمومی وب‌سایت تیتک نمایش می‌دهد و هیچ دیتابیسی ذخیره یا بازنشر نمی‌کند. مسئولیت استفاده از برنامه و بررسی نهایی اطلاعات بر عهده کاربر است و سازنده هیچ مسئولیتی در قبال خطا، اختلاف قیمت یا اختلال در سرویس ندارد.",
                                fontSize = 13.sp,
                                color = c.textBody,
                                lineHeight = 20.sp
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = c.border
                            )
                        }

                        Text(
                            text = "تماس با ما",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary
                        )
                        Text(
                            text = "دکتر صادق اسماعیل زاده",
                            fontSize = 14.sp,
                            color = c.textBody
                        )
                        Text(
                            text = "برای گزارش خطا یا ارائه پیشنهاد، از راه‌های زیر تماس بگیرید:",
                            fontSize = 13.sp,
                            color = c.textSecondary,
                            lineHeight = 20.sp
                        )

                        ContactLinkItem(
                            label = "ایمیل:",
                            text = "sadeqismailzadeh@gmail.com",
                            onClick = {
                                runCatching { uriHandler.openUri("mailto:sadeqismailzadeh@gmail.com") }
                            }
                        )
                        ContactLinkItem(
                            label = "گیت‌هاب:",
                            text = "https://github.com/sadeqismailzadeh/ttac-scanner",
                            onClick = {
                                runCatching {
                                    uriHandler.openUri("https://github.com/sadeqismailzadeh/ttac-scanner")
                                }
                            }
                        )
                        ContactLinkItem(
                            label = "کانال تلگرام:",
                            text = "t.me/ttac_scanner",
                            onClick = {
                                runCatching { uriHandler.openUri("https://t.me/ttac_scanner") }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = if (includeDisclaimer) "متوجه شدم" else "بستن",
                                color = c.accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactLinkItem(
    label: String,
    text: String,
    onClick: () -> Unit
) {
    val c = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = c.textMuted
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = c.accent,
                textDecoration = TextDecoration.Underline,
                textAlign = TextAlign.Left,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
            )
        }
    }
}

@Composable
fun TtacScannerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AppTheme.colors
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var showDisclaimerDialog by rememberSaveable {
        mutableStateOf(!prefs.getBoolean(KEY_DISCLAIMER_SEEN, false))
    }
    var showInfoDialog by rememberSaveable { mutableStateOf(false) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    if (showDisclaimerDialog) {
        ContactDialog(
            includeDisclaimer = true,
            onDismiss = {
                prefs.edit().putBoolean(KEY_DISCLAIMER_SEEN, true).apply()
                showDisclaimerDialog = false
            }
        )
    } else if (showInfoDialog) {
        ContactDialog(
            includeDisclaimer = false,
            onDismiss = { showInfoDialog = false }
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(showDisclaimerDialog) {
        if (!showDisclaimerDialog && !hasCameraPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var isScanning by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("دوربین را مقابل بارکد مربعی دارو بگیرید") }
    var isLoading by remember { mutableStateOf(false) }
    var drugInfo by remember { mutableStateOf<DrugInfo?>(null) }
    var drugDetail by remember { mutableStateOf<DrugDetail?>(null) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var showManualUid by remember { mutableStateOf(false) }
    var manualUid by remember { mutableStateOf("") }

    fun searchUid(rawUid: String) {
        val uid = normalizeDigits(rawUid).trim()
        if (uid.length < 16) {
            statusText = "UID معتبر نیست"
            return
        }
        isScanning = false
        torchEnabled = false
        isLoading = true
        drugInfo = null
        drugDetail = null
        detailError = null
        statusText = "در حال دریافت اطلاعات دارو ..."

        scope.launch {
            val result = fetchDrugByUid(uid)
            result.onSuccess { drug ->
                if (drug == null) {
                    isLoading = false
                    statusText = "دارویی با این UID در TTAC یافت نشد."
                } else {
                    val hasIrc = drug.irc.isNotBlank() && drug.irc != "-"
                    if (hasIrc) {
                        statusText = "در حال دریافت قیمت و جزئیات دارو ..."
                        fetchDrugDetail(drug.irc)
                            .onSuccess { drugDetail = it }
                            .onFailure { detailError = "خطا در دریافت قیمت و اطلاعات: ${it.message}" }
                    }
                    drugInfo = drug
                    isLoading = false
                    statusText = "اطلاعات دارو دریافت شد"
                }
            }.onFailure { err ->
                isLoading = false
                statusText = "خطا در ارتباط با سامانه TTAC: ${err.message}"
            }
        }
    }

    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "اسکنر قیمت دارو (TTAC)",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, c.textMuted, CircleShape)
                        .clickable { showInfoDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "i",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textMuted
                    )
                }
            }

            // Camera Scanner Section
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = c.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasCameraPermission && isScanning) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            BarcodeCameraPreview(
                                torchEnabled = torchEnabled,
                                onBarcodeDetected = { raw ->
                                    val uid = extractUid(raw)
                                    if (uid != null) {
                                        searchUid(uid)
                                    } else {
                                        statusText = "بارکد خوانده شد ولی UID پیدا نشد: $raw"
                                    }
                                }
                            )
                            // Target frame guide
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (torchEnabled) "خاموش کردن چراغ" else "روشن کردن چراغ")
                            }
                            OutlinedButton(
                                onClick = {
                                    isScanning = false
                                    torchEnabled = false
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("توقف دوربین")
                            }
                        }
                    } else if (!hasCameraPermission) {
                        Text(
                            text = "برای اسکن بارکد به دسترسی دوربین نیاز است.",
                            color = c.error,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("اعطای دسترسی دوربین")
                        }
                    } else {
                        Button(
                            onClick = {
                                isScanning = true
                                statusText = "دوربین را مقابل بارکد مربعی دارو بگیرید"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.accent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("اسکن مجدد بارکد")
                        }
                    }

                    OutlinedButton(
                        onClick = { showManualUid = !showManualUid },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showManualUid) "بستن ورود دستی" else "وارد کردن UID به صورت دستی")
                    }

                    if (showManualUid) {
                        OutlinedTextField(
                            value = manualUid,
                            onValueChange = { input -> manualUid = input.filter { it.isDigit() } },
                            label = { Text("UID (۲۰ رقم)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { searchUid(manualUid) },
                            enabled = !isLoading && manualUid.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.accent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("جستجو با UID")
                        }
                    }

                    Text(
                        text = statusText,
                        fontSize = 13.sp,
                        color = c.textSecondary
                    )
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            drugInfo?.let { drug ->
                DrugResultCard(
                    drug = drug,
                    initialDetail = drugDetail,
                    initialDetailError = detailError
                )
            }
        }
    }
}

@Composable
fun DrugResultCard(
    drug: DrugInfo,
    initialDetail: DrugDetail? = null,
    initialDetailError: String? = null
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val formatter = remember { NumberFormat.getNumberInstance(Locale.US) }
    val c = AppTheme.colors
    val imageLoader = remember(context.applicationContext) {
        ImageLoader.Builder(context.applicationContext)
            .okHttpClient(httpClient)
            .build()
    }

    // Detail state (second call, by IRC). It also holds the price.
    var detail by remember(drug, initialDetail, initialDetailError) { mutableStateOf(initialDetail) }
    var detailLoading by remember(drug, initialDetail, initialDetailError) { mutableStateOf(false) }
    var detailError by remember(drug, initialDetail, initialDetailError) { mutableStateOf(initialDetailError) }
    var showImage by remember(drug, initialDetail, initialDetailError) { mutableStateOf(false) }

    val hasIrc = drug.irc.isNotBlank() && drug.irc != "-"
    val displayName = drug.persianName.ifBlank { drug.englishName }
    val imageUrl = detail?.imageUrl.orEmpty()

    fun loadDetail() {
        if (!hasIrc) return
        detailError = null
        detailLoading = true
        scope.launch {
            fetchDrugDetail(drug.irc)
                .onSuccess { detail = it }
                .onFailure { detailError = "خطا در دریافت قیمت و اطلاعات: ${it.message}" }
            detailLoading = false
        }
    }

    // Fullscreen image viewer: tap anywhere to close
    if (showImage && imageUrl.isNotBlank()) {
        Dialog(
            onDismissRequest = { showImage = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .clickable { showImage = false },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = displayName,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = displayName,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .background(c.imageBg)
                            .clickable { showImage = true }
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    if (drug.persianName.isNotBlank() && drug.englishName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = drug.englishName,
                            fontSize = 12.sp,
                            color = c.textMuted,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Price Box (PackageConsumerPrice from nfi.ttac.ir; unknown when unavailable)
            val price = detail?.packageConsumerPrice
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.successBg)
                    .border(1.dp, c.successBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            detailLoading -> "در حال دریافت قیمت ..."
                            price != null -> "${formatter.format(price)} ریال"
                            else -> "قیمت نامشخص"
                        },
                        fontSize = if (price != null) 20.sp else 16.sp,
                        fontWeight = if (price != null) FontWeight.Bold else FontWeight.Normal,
                        color = if (price != null) c.successText else c.textSecondary
                    )
                    val count = detail?.packageCount ?: 0
                    if (count > 0) {
                        Text(
                            text = "$count عدد در بسته",
                            fontSize = 13.sp,
                            color = c.textSecondary
                        )
                    }
                }
            }

            // Basic metadata (from the UID call)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (drug.expiration.isNotBlank()) {
                    Text("تاریخ انقضا: ${drug.expiration}", fontSize = 13.sp, color = c.textBody)
                }
                if (drug.manufacturer.isNotBlank()) {
                    Text("تولیدکننده: ${drug.manufacturer}", fontSize = 13.sp, color = c.textBody)
                }
                if (drug.distributor.isNotBlank()) {
                    Text("توزیع‌کننده: ${drug.distributor}", fontSize = 13.sp, color = c.textBody)
                }
                if (drug.importer.isNotBlank()) {
                    Text("وارد‌کننده: ${drug.importer}", fontSize = 13.sp, color = c.textBody)
                }
                Text(
                    text = "GTIN: ${drug.gtin}   |   IRC: ${drug.irc}",
                    fontSize = 12.sp,
                    color = c.textMuted
                )
            }

            // Extra info (from the IRC call), shown after "More info"
            detail?.let { d ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "نام ژنریک: ${d.genericName.ifBlank { "-" }}",
                        fontSize = 13.sp,
                        color = c.textBody
                    )
                    Text(
                        "کد ژنریک: ${d.genericCode.ifBlank { "-" }}",
                        fontSize = 13.sp,
                        color = c.textBody
                    )
                    Text(
                        "تعداد در بسته: ${if (d.packageCount > 0) d.packageCount.toString() else "-"}",
                        fontSize = 13.sp,
                        color = c.textBody
                    )
                }
            }

            detailError?.let {
                Text(text = it, fontSize = 13.sp, color = c.error)
            }

            // Retry only when the automatic detail/price call failed
            if (hasIrc && detail == null && detailError != null) {
                Button(
                    onClick = { loadDetail() },
                    enabled = !detailLoading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = Color.White
                    )
                ) {
                    if (detailLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text("تلاش مجدد")
                    }
                }
            }

            if (hasIrc) {
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://nfi.ttac.ir/detail/${drug.irc}") }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("باز کردن در TTAC") }
            }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeCameraPreview(
    torchEnabled: Boolean,
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    val currentOnDetected by rememberUpdatedState(onBarcodeDetected)
    var camera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, camera) {
        camera?.cameraControl?.enableTorch(torchEnabled)
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraExecutor = Executors.newSingleThreadExecutor()
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val processing = AtomicBoolean(false)
        var cameraProvider: ProcessCameraProvider? = null

        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_QR_CODE
            )
            .build()
        val scanner = BarcodeScanning.getClient(options)

        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()
            cameraProvider = provider

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()

            val imageAnalysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage == null || processing.get()) {
                    imageProxy.close()
                    return@setAnalyzer
                }
                processing.set(true)
                val inputImage = InputImage.fromMediaImage(
                    mediaImage,
                    imageProxy.imageInfo.rotationDegrees
                )
                scanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        val raw = barcodes.firstOrNull()?.rawValue
                        if (!raw.isNullOrBlank()) {
                            currentOnDetected(raw)
                        }
                    }
                    .addOnCompleteListener {
                        processing.set(false)
                        imageProxy.close()
                    }
            }

            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
                camera?.cameraControl?.enableTorch(torchEnabled)
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                cameraProvider?.unbindAll()
            } catch (_: Exception) {
            }
            scanner.close()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

fun normalizeDigits(s: String): String = buildString {
    for (c in s) {
        append(
            when (c) {
                in '۰'..'۹' -> '0' + (c - '۰')
                in '٠'..'٩' -> '0' + (c - '٠')
                else -> c
            }
        )
    }
}

/**
 * TTAC DataMatrix is GS1: 01<GTIN14> 21<UID> 10<LOT> 17<EXP>.
 * The UID follows the GTIN (AI 21). Also accepts "(01)...(21)..." and a bare 20-digit UID.
 * Returns null when the barcode carries no UID.
 */
fun extractUid(rawText: String): String? {
    val cleaned = normalizeDigits(rawText)
        .replace(Regex("^\\]d2", RegexOption.IGNORE_CASE), "")
        .trimStart('\u001D')
        .trim()

    if (Regex("^\\d{20}$").matches(cleaned)) return cleaned

    Regex("^(?:\\(01\\)|01)(\\d{14})(?:\\(21\\)|21)(\\d{16,20})")
        .find(cleaned)?.let { return it.groupValues[2] }

    return null
}

fun extractGtin(rawText: String): String? {
    val cleaned = rawText
        .replace(Regex("^\\]d2", RegexOption.IGNORE_CASE), "")
        .trimStart('\u001D')
        .trim()

    Regex("^\\(01\\)(\\d{14})").find(cleaned)?.let { return it.groupValues[1] }
    Regex("^01(\\d{14})").find(cleaned)?.let { return it.groupValues[1] }
    Regex("\\u001D01(\\d{14})").find(cleaned)?.let { return it.groupValues[1] }
    Regex("^\\d{13,14}$").find(cleaned)?.let { return it.value.padStart(14, '0') }

    return null
}

// TLS trust for ttac.ir is configured in res/xml/network_security_config.xml.
internal val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

/** Collapses runs of whitespace (TTAC names contain many padding spaces). */
private fun cleanText(s: String): String = s.replace(Regex("\\s+"), " ").trim()

/**
 * UID -> ttac.ir/api/Inquiry/InquiryByUid/<UID>. Returns names, IRC, GTIN, etc.
 * (no price: InquiryByUid no longer provides it, see fetchDrugDetail).
 * Success(null) when the UID is unknown (no "Data" in the response).
 */
suspend fun fetchDrugByUid(uid: String): Result<DrugInfo?> = withContext(Dispatchers.IO) {
    try {
        val digits = normalizeDigits(uid).trim()
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("ttac.ir")
            .addPathSegments("api/Inquiry/InquiryByUid")
            .addPathSegment(digits)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${resp.code}"))
            }
            val body = resp.body?.string()
            if (body.isNullOrBlank()) {
                return@withContext Result.failure(Exception("پاسخ خالی از سرور"))
            }
            val data = JSONObject(body).optJSONObject("Data")
                ?: return@withContext Result.success(null)

            val irc = data.strOrEmpty("Irc").trim()
            val persianName = cleanText(data.strOrEmpty("PersianName"))
            val englishName = cleanText(data.strOrEmpty("EnglishName"))
            if (irc.isBlank() && persianName.isBlank() && englishName.isBlank()) {
                return@withContext Result.success(null)
            }

            Result.success(
                DrugInfo(
                    persianName = persianName,
                    englishName = englishName,
                    distributor = cleanText(data.strOrEmpty("Distributer")),
                    importer = cleanText(data.strOrEmpty("Importer")),
                    manufacturer = cleanText(data.strOrEmpty("Manufacturer")),
                    gtin = data.strOrEmpty("GTIN").ifBlank { "-" },
                    irc = irc.ifBlank { "-" },
                    expiration = data.strOrEmpty("Expiration").trim()
                )
            )
        }
    } catch (e: Exception) {
        Result.failure(Exception(describeError(e), e))
    }
}

/** Reads a string field, treating JSON null as "". */
private fun JSONObject.strOrEmpty(key: String): String =
    if (isNull(key)) "" else optString(key, "")

/** Error text that is never null/blank: message if present, otherwise the exception class name. */
private fun describeError(e: Throwable): String =
    e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName

/**
 * IRC -> nfi.ttac.ir/api/detail/<IRC>: package consumer price (rial), generic name,
 * generic code, package count and the first attachment image.
 * The price is null when "PackageConsumerPrice" is missing, null or not positive.
 */
suspend fun fetchDrugDetail(irc: String): Result<DrugDetail> = withContext(Dispatchers.IO) {
    try {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("nfi.ttac.ir")
            .addPathSegments("api/detail")
            .addPathSegment(irc)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val reason = response.message.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                val hint = if (response.code == 404) " (جزئیاتی برای این IRC در nfi.ttac.ir وجود ندارد)" else ""
                return@withContext Result.failure(
                    Exception("HTTP ${response.code}$reason$hint")
                )
            }
            val body = response.body?.string()
            if (body.isNullOrBlank()) {
                return@withContext Result.failure(Exception("پاسخ خالی از سرور"))
            }

            val item = JSONObject(body)

            // First attachment with a URL is used as the product image.
            val imageUrl = item.optJSONObject("Attachments")
                ?.optJSONArray("\$values")
                ?.let { arr ->
                    (0 until arr.length())
                        .mapNotNull { arr.optJSONObject(it)?.strOrEmpty("Url") }
                        .firstOrNull { it.isNotBlank() }
                }
                .orEmpty()

            Result.success(
                DrugDetail(
                    genericName = item.strOrEmpty("DrugGenericPersianName")
                        .ifBlank { item.strOrEmpty("DrugGenericName") },
                    genericCode = item.strOrEmpty("GenericCode"),
                    packageCount = item.optInt("PackageCount", 0),
                    imageUrl = imageUrl,
                    packageConsumerPrice = if (item.isNull("PackageConsumerPrice")) {
                        null
                    } else {
                        item.optDouble("PackageConsumerPrice", 0.0).toLong().takeIf { it > 0 }
                    }
                )
            )
        }
    } catch (e: Exception) {
        Result.failure(Exception(describeError(e), e))
    }
}
