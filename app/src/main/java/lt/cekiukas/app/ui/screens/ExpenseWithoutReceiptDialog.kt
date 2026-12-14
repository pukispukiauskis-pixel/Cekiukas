package lt.cekiukas.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.ExpenseAttachmentHelper
import lt.cekiukas.app.util.Formatters
import java.io.File
import java.time.LocalDate

private data class QuickExpensePreset(
    val label: String,
    val category: String,
    val subcategory: String,
    val unitPlaceholder: String
)

private val QUICK_EXPENSE_PRESETS = listOf(
    QuickExpensePreset("Vanduo", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Vanduo", "pvz., 5 m³"),
    QuickExpensePreset("Dujos", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Dujos", "pvz., 45 m³"),
    QuickExpensePreset("Elektra", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Elektra", "pvz., 120 kWh"),
    QuickExpensePreset("Malkos", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Malkos", "pvz., 2 m³"),
    QuickExpensePreset("Durpės", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Durpės", "pvz., 1 t"),
    QuickExpensePreset("Anglis", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Anglis", "pvz., 500 kg"),
    QuickExpensePreset("Telefonas", CategoryCatalog.BUSTAS_IR_KOMUNALINES, "Telefonas", "pvz., 1 mėn."),
    QuickExpensePreset("Kavinės", CategoryCatalog.PRAMOGOS, "Kavinės ir restoranai", "pvz., pietūs")
)

private val EXTRA_UTILITY_SUBCATEGORIES = listOf(
    "Elektra", "Šildymas", "Vanduo", "Dujos", "Malkos", "Durpės", "Anglis", "Telefonas"
)

/**
 * Dialogas „Išlaida be čekio“ (komunalinės paslaugos, šildymo kuras, telefonas, kavinės ir kt.)
 * su greitais pasirinkimais, kategorijų/subkategorijų pasirinkimu, „Šiandien“/„Vakar“ data
 * ir pasirenkama JPEG nuotrauka.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseWithoutReceiptDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        attachmentImagePath: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var quantityUnitText by remember { mutableStateOf("") }
    var selectedPresetLabel by remember { mutableStateOf<String?>(null) }
    var unitHint by remember { mutableStateOf("pvz., 2 m³ arba 120 kWh") }

    var category by remember { mutableStateOf(CategoryCatalog.BUSTAS_IR_KOMUNALINES) }
    var subcategory by remember { mutableStateOf("Elektra") }
    var catExpanded by remember { mutableStateOf(false) }
    var subExpanded by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val yesterday = remember(today) { today.minusDays(1) }
    var selectedDate by remember { mutableStateOf(today) }
    var showDatePicker by remember { mutableStateOf(false) }

    var attachmentPath by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var showPhotoSourceChooser by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val availableSubcategories = remember(category) {
        val base = CategoryCatalog.subcategoriesFor(category)
        if (category.equals(CategoryCatalog.BUSTAS_IR_KOMUNALINES, ignoreCase = true)) {
            (EXTRA_UTILITY_SUBCATEGORIES + base).distinct()
        } else {
            base
        }
    }

    fun cleanupAttachmentFile(path: String?) {
        if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }

    fun processSelectedUri(uri: android.net.Uri) {
        coroutineScope.launch {
            isProcessingPhoto = true
            photoError = null
            ExpenseAttachmentHelper.compressAndSaveToInternal(context, uri).fold(
                onSuccess = { savedPath ->
                    cleanupAttachmentFile(attachmentPath)
                    attachmentPath = savedPath
                    isProcessingPhoto = false
                },
                onFailure = { err ->
                    photoError = err.localizedMessage ?: "Nepavyko apdoroti nuotraukos."
                    isProcessingPhoto = false
                }
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(::processSelectedUri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            processSelectedUri(uri)
        }
        pendingCameraFile = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = ExpenseAttachmentHelper.createTempCameraUri(context)
            pendingCameraFile = file
            runCatching { cameraLauncher.launch(uri) }
        } else {
            photoError = "Kameros leidimas nesuteiktas."
        }
    }

    fun launchCameraWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (file, uri) = ExpenseAttachmentHelper.createTempCameraUri(context)
            pendingCameraFile = file
            runCatching { cameraLauncher.launch(uri) }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val parsedAmount = Formatters.parseDecimalInput(amountText) ?: 0.0
    val canSave = parsedAmount > 0.0 && !isProcessingPhoto

    Dialog(
        onDismissRequest = {
            cleanupAttachmentFile(attachmentPath)
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            ForestCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Antraštė
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Išlaida be čekio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                        IconButton(
                            onClick = {
                                cleanupAttachmentFile(attachmentPath)
                                onDismiss()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.close,
                                tint = ForestColors.TextSecondary
                            )
                        }
                    }

                    // Greiti pasirinkimai (chips)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Greiti pasirinkimai",
                            style = MaterialTheme.typography.labelMedium,
                            color = ForestColors.TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QUICK_EXPENSE_PRESETS.forEach { preset ->
                                val isSelected = selectedPresetLabel == preset.label
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedPresetLabel = preset.label
                                        category = preset.category
                                        subcategory = preset.subcategory
                                        unitHint = preset.unitPlaceholder
                                        if (noteText.isBlank() || QUICK_EXPENSE_PRESETS.any { it.label == noteText.trim() }) {
                                            noteText = preset.label
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ForestColors.Mint,
                                        selectedLabelColor = ForestColors.OnAccent
                                    )
                                )
                            }
                        }
                    }

                    // Suma, €
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Suma, €") },
                        placeholder = { Text("0,00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Pastaba + neprivalomas kiekis / vienetas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Pastaba") },
                            placeholder = { Text("pvz., Elektra, Malkos") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.15f)
                        )
                        OutlinedTextField(
                            value = quantityUnitText,
                            onValueChange = { quantityUnitText = it },
                            label = { Text("Kiekis / vnt.") },
                            placeholder = { Text(unitHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    // Kategorija
                    ExposedDropdownMenuBox(
                        expanded = catExpanded,
                        onExpandedChange = { catExpanded = !catExpanded }
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategorija") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = catExpanded,
                            onDismissRequest = { catExpanded = false }
                        ) {
                            CategoryCatalog.categories.forEach { catDef ->
                                DropdownMenuItem(
                                    text = { Text(catDef.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = catDef.icon,
                                            contentDescription = null,
                                            tint = catDef.color,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        category = catDef.name
                                        val subs = if (catDef.name.equals(CategoryCatalog.BUSTAS_IR_KOMUNALINES, ignoreCase = true)) {
                                            (EXTRA_UTILITY_SUBCATEGORIES + CategoryCatalog.subcategoriesFor(catDef.name)).distinct()
                                        } else {
                                            CategoryCatalog.subcategoriesFor(catDef.name)
                                        }
                                        if (subcategory !in subs) {
                                            subcategory = subs.first()
                                        }
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Subkategorija
                    ExposedDropdownMenuBox(
                        expanded = subExpanded,
                        onExpandedChange = { subExpanded = !subExpanded }
                    ) {
                        OutlinedTextField(
                            value = subcategory,
                            onValueChange = { subcategory = it },
                            label = { Text("Subkategorija") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subExpanded) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = subExpanded,
                            onDismissRequest = { subExpanded = false }
                        ) {
                            availableSubcategories.forEach { subOption ->
                                DropdownMenuItem(
                                    text = { Text(subOption) },
                                    onClick = {
                                        subcategory = subOption
                                        subExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Data + spartieji mygtukai „Šiandien“ ir „Vakar“
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForestDateField(
                            value = Formatters.formatDateLt(selectedDate.toString()),
                            label = "Data",
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "Šiandien" to today,
                                "Vakar" to yesterday
                            ).forEach { (label, dateVal) ->
                                val isActive = selectedDate == dateVal
                                val shape = RoundedCornerShape(12.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (isActive) ForestColors.Mint else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isActive) ForestColors.Mint else ForestColors.CardBorder,
                                            shape
                                        )
                                        .clickable { selectedDate = dateVal }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) ForestColors.OnAccent else ForestColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Pasirenkama JPEG nuotrauka (pvz., skaitiklio ar sąskaitos nuotrauka)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val attachedFile = attachmentPath?.let { File(it) }?.takeIf { it.exists() }
                        if (attachedFile != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ForestColors.Background,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = attachedFile,
                                        contentDescription = "Pridėta JPEG nuotrauka",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pridėta JPEG nuotrauka",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ForestColors.Mint
                                        )
                                        val kb = (attachedFile.length() / 1024L).coerceAtLeast(1L)
                                        Text(
                                            text = "Suspausta · ~$kb KB",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ForestColors.TextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            cleanupAttachmentFile(attachmentPath)
                                            attachmentPath = null
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Pašalinti nuotrauką",
                                            tint = ForestColors.Coral
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showPhotoSourceChooser = true },
                                enabled = !isProcessingPhoto,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isProcessingPhoto) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ForestColors.Mint
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Ruošiama JPEG…", color = ForestColors.TextPrimary)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AddAPhoto,
                                        contentDescription = null,
                                        tint = ForestColors.Mint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Pridėti JPEG (neprivaloma)", color = ForestColors.TextPrimary)
                                }
                            }
                        }

                        photoError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.Coral
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Veiksmų mygtukai: Atšaukti / Išsaugoti
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                cleanupAttachmentFile(attachmentPath)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(strings.cancel, color = ForestColors.TextPrimary)
                        }
                        Button(
                            onClick = {
                                val baseTitle = noteText.trim().ifBlank {
                                    subcategory.trim().ifBlank { category }
                                }
                                val qtyPart = quantityUnitText.trim()
                                val finalTitle = if (qtyPart.isNotEmpty()) {
                                    "$baseTitle ($qtyPart)"
                                } else {
                                    baseTitle
                                }
                                onSave(
                                    finalTitle,
                                    parsedAmount,
                                    CategoryCatalog.normalizeCategory(category),
                                    subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(category) },
                                    selectedDate.toString(),
                                    attachmentPath
                                )
                            },
                            enabled = canSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(strings.save, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        ForestDatePickerDialog(
            initialDate = selectedDate,
            onDateSelected = { picked ->
                selectedDate = picked
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showPhotoSourceChooser) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceChooser = false },
            containerColor = ForestColors.Card,
            title = { Text("Pridėti JPEG nuotrauką", color = ForestColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showPhotoSourceChooser = false
                            launchCameraWithPermission()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fotografuoti kamera", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceChooser = false
                            runCatching { galleryLauncher.launch("image/*") }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = ForestColors.Mint, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pasirinkti iš galerijos / failo", color = ForestColors.TextPrimary)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPhotoSourceChooser = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
