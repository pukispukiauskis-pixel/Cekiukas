package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import lt.cekiukas.app.data.backup.BackupRestoreMode
import lt.cekiukas.app.data.backup.BackupSummary
import lt.cekiukas.app.data.backup.CsvColumnMapping
import lt.cekiukas.app.data.backup.CsvExportType
import lt.cekiukas.app.data.backup.ImportedTransactionRecord
import lt.cekiukas.app.data.backup.ParsedCsvTable
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters

@Composable
fun BackupCreateOptionsDialog(
    defaultFileName: String,
    onSaveToDevice: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sukurti atsarginę kopiją") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Į pilną ZIP archyvą „$defaultFileName“ bus įrašyti visi čekiai, prekės, čekių ir garantijų nuotraukos, pajamos, kategorijos, limitai, pasikartojantys mokėjimai, kategorijų taisyklės, pirkinių sąrašas, taros likutis ir nustatymai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = "Saugumo sumetimais jūsų DI (Gemini, ChatGPT, Claude) API raktai į kopiją NEĮTRAUKIAMI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.Mint
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onSaveToDevice,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Išsaugoti telefone / Google Drive", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pasidalinti (El. paštas / Drive)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Atšaukti") }
        }
    )
}

@Composable
fun CsvExportOptionsDialog(
    onSaveToDevice: (CsvExportType) -> Unit,
    onShare: (CsvExportType) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(CsvExportType.EXPENSES_AND_INCOMES) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eksportuoti į CSV (Excel)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Failas generuojamas su UTF-8 BOM ir kabliataškiu (;), todėl lietuviškos raidės ir sumos su kableliu „Microsoft Excel“ programoje atsidaro iškart tvarkingai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )

                CsvExportType.entries.forEach { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedType = type }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ForestColors.TextPrimary
                            )
                            Text(
                                text = type.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onSaveToDevice(selectedType) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Išsaugoti telefone / Drive", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onShare(selectedType) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pasidalinti (El. paštas / Drive)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Atšaukti") }
        }
    )
}

@Composable
fun RestoreBackupConfirmDialog(
    summary: BackupSummary,
    onConfirm: (BackupRestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atkurti iš kopijos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ForestColors.Background)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Formatas: ${if (summary.isZipArchive) "Pilnas ZIP archyvas (v${summary.schemaVersion})" else "JSON kopija (v${summary.schemaVersion})"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.Amber
                        )
                        Text(
                            text = "Rasta: ${summary.receiptCount} čekiai, ${summary.itemCount} prekės, ${summary.categoryCount} kategorijų",
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestColors.Mint
                        )
                        val extras = buildList {
                            if (summary.imageCount > 0) add("nuotraukų: ${summary.imageCount}")
                            if (summary.incomeCount > 0) add("pajamų: ${summary.incomeCount}")
                            if (summary.recurringCount > 0) add("pasikartojančių: ${summary.recurringCount}")
                            if (summary.rulesCount > 0) add("taisyklių: ${summary.rulesCount}")
                            if (summary.shoppingItemCount > 0) add("pirkinių sąrašas: ${summary.shoppingItemCount}")
                            if (summary.inflationItemCount > 0) add("infliacijos krepšelis: ${summary.inflationItemCount}")
                        }
                        if (extras.isNotEmpty()) {
                            Text(
                                text = extras.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                    }
                }

                Text(
                    text = "Pasirinkite atkūrimo būdą:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestColors.TextPrimary
                )

                Button(
                    onClick = { onConfirm(BackupRestoreMode.MERGE) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sujungti su esamais", fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Prideda tik trūkstamus įrašus, praleisdamas dublikatus pagal datą, sumą ir parduotuvę.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )

                OutlinedButton(
                    onClick = { onConfirm(BackupRestoreMode.REPLACE) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestColors.Coral),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pakeisti esamus duomenis", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "Švariai išvalo esamą duomenų bazę ir atkuria kopiją vienoje saugioje transakcijoje.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Atšaukti") }
        }
    )
}

@Composable
fun CsvImportMappingDialog(
    table: ParsedCsvTable,
    onImport: (CsvColumnMapping) -> Unit,
    onDismiss: () -> Unit
) {
    var mapping by remember(table) { mutableStateOf(table.suggestedMapping) }

    val delimiterLabel = when (table.delimiter) {
        ';' -> "kabliataškis (;)"
        ',' -> "kablelis (,)"
        '\t' -> "tabuliacija (Tab)"
        else -> table.delimiter.toString()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ForestColors.Card,
            border = BorderStroke(1.dp, ForestColors.CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "CSV stulpelių susiejimas",
                        style = MaterialTheme.typography.titleLarge,
                        color = ForestColors.TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Uždaryti", tint = ForestColors.TextSecondary)
                    }
                }

                Text(
                    text = "Rasta eilučių: ${table.rows.size} · Skirtukas: $delimiterLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.Mint
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Pirmų 3 eilučių peržiūra
                    Text(
                        text = "Pirmų 3 eilučių peržiūra:",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForestColors.TextSecondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ForestColors.Background)
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = table.headers.joinToString("  |  "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.Mint
                            )
                            HorizontalDivider(color = ForestColors.CardBorder)
                            table.rows.take(3).forEach { row ->
                                Text(
                                    text = row.joinToString("  |  ") { it.take(24) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextPrimary
                                )
                            }
                        }
                    }

                    // Stulpelių parinkikliai
                    ColumnSelectorDropdown(
                        label = "Data",
                        headers = table.headers,
                        selectedIndex = mapping.dateCol,
                        onSelect = { mapping = mapping.copy(dateCol = it) }
                    )
                    ColumnSelectorDropdown(
                        label = "Suma € (privaloma)",
                        headers = table.headers,
                        selectedIndex = mapping.amountCol,
                        onSelect = { mapping = mapping.copy(amountCol = it) }
                    )
                    ColumnSelectorDropdown(
                        label = "Pavadinimas / Parduotuvė",
                        headers = table.headers,
                        selectedIndex = mapping.nameCol,
                        onSelect = { mapping = mapping.copy(nameCol = it) }
                    )
                    ColumnSelectorDropdown(
                        label = "Kategorija (neprivaloma)",
                        headers = table.headers,
                        selectedIndex = mapping.categoryCol,
                        onSelect = { mapping = mapping.copy(categoryCol = it) }
                    )
                    ColumnSelectorDropdown(
                        label = "Tipas: Išlaida/Pajamos (neprivaloma)",
                        headers = table.headers,
                        selectedIndex = mapping.typeCol,
                        onSelect = { mapping = mapping.copy(typeCol = it) }
                    )
                    ColumnSelectorDropdown(
                        label = "Pastabos / Prekės (neprivaloma)",
                        headers = table.headers,
                        selectedIndex = mapping.notesCol,
                        onSelect = { mapping = mapping.copy(notesCol = it) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Atšaukti", color = ForestColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onImport(mapping) },
                        enabled = mapping.amountCol >= 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importuoti", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnSelectorDropdown(
    label: String,
    headers: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = headers.getOrNull(selectedIndex) ?: "— Nenaudoti —"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("— Nenaudoti —", color = ForestColors.TextSecondary) },
                onClick = {
                    onSelect(-1)
                    expanded = false
                }
            )
            headers.forEachIndexed { idx, header ->
                DropdownMenuItem(
                    text = { Text("${idx + 1}. $header") },
                    onClick = {
                        onSelect(idx)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun ForeignJsonImportDialog(
    records: List<ImportedTransactionRecord>,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val expensesCount = records.count { !it.isIncome }
    val incomesCount = records.count { it.isIncome }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importuoti iš kitos programėlės") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Automatiškai atpažinta: $expensesCount išlaidų ir $incomesCount pajamų įrašų.",
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestColors.Mint
                )
                Text(
                    text = "Įrašai bus saugiai sujungti su esamais (esami duomenys nebus pašalinti, dublikatai bus praleisti).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ForestColors.Background)
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Pirmųjų įrašų peržiūra:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                        records.take(3).forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${rec.dateIso} · ${rec.titleOrStore}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoResizeAmountText(
                                    text = "${if (rec.isIncome) "+" else ""}${Formatters.formatEur(rec.amount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rec.isIncome) ForestColors.Mint else ForestColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmImport,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                )
            ) {
                Text("Importuoti", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Atšaukti") }
        }
    )
}
