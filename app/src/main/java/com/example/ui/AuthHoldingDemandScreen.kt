package com.example.ui

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssetCategory
import com.example.data.AuthorisationHoldingSummary
import com.example.data.DemandStatus
import com.example.data.STANDARD_SECTIONS
import com.example.ui.theme.AmberDemand
import com.example.ui.theme.CrimsonCondemn
import com.example.ui.theme.EmeraldServiceable

@Composable
fun AuthHoldingDemandScreen(
    data: LedgerDashboardData,
    isSubmitting: Boolean,
    onSaveAuthorisation: (
        existingId: String?,
        category: AssetCategory,
        itemTitle: String,
        sectionName: String,
        authorisedQty: Long,
        demandQty: Long,
        demandStatus: DemandStatus,
        demandRefNo: String,
        justification: String
    ) -> Unit,
    onDeleteAuthorisation: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingSummary by remember { mutableStateOf<AuthorisationHoldingSummary?>(null) }

    val totalAuthorised = remember(data.authHoldingSummaries) {
        data.authHoldingSummaries.sumOf { it.record.authorisedQty }
    }
    val totalServiceable = remember(data.authHoldingSummaries) {
        data.authHoldingSummaries.sumOf { it.serviceableHolding }
    }
    val totalDeficiency = remember(data.authHoldingSummaries) {
        data.authHoldingSummaries.sumOf { it.deficiencyQty }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_authorisation")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Authorisation Scale")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Authorisation vs Holding & Further Demand",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Compares sanctioned authorisation against actual serviceable holding (Storekeeper + EDP + Sections) to prepare further demand.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.authHoldingSummaries.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LedgerStatTile(
                            title = "Authorised",
                            value = "$totalAuthorised",
                            subtitle = "${data.authHoldingSummaries.size} scale rows",
                            accentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Rounded.FactCheck,
                            modifier = Modifier.weight(1f)
                        )
                        LedgerStatTile(
                            title = "Holding",
                            value = "$totalServiceable",
                            subtitle = "Serviceable stock",
                            accentColor = EmeraldServiceable,
                            icon = Icons.Rounded.FactCheck,
                            modifier = Modifier.weight(1f)
                        )
                        LedgerStatTile(
                            title = "Deficiency",
                            value = "$totalDeficiency",
                            subtitle = "For Further Demand",
                            accentColor = if (totalDeficiency > 0L) CrimsonCondemn else EmeraldServiceable,
                            icon = Icons.Rounded.PostAdd,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (data.authHoldingSummaries.isEmpty()) {
                item {
                    LedgerEmptyStateCard(
                        icon = Icons.Rounded.FactCheck,
                        title = "No Authorisation Scale Recorded",
                        description = "Define authorised quantities for computers, monitors, printers, UPS, or accessories to automatically calculate shortages and prepare further demands.",
                        primaryButtonLabel = "Add Authorisation & Holding Rule",
                        onPrimaryClick = { showCreateDialog = true }
                    )
                }
            } else {
                items(data.authHoldingSummaries, key = { it.record.id }) { summary ->
                    AuthorisationHoldingCard(
                        summary = summary,
                        onPrepareDemand = { editingSummary = summary },
                        onDelete = { onDeleteAuthorisation(summary.record.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showCreateDialog) {
        AuthorisationDialog(
            initial = null,
            isSubmitting = isSubmitting,
            onDismiss = { showCreateDialog = false },
            onConfirm = { cat, title, sec, authQty, demQty, status, refNo, just ->
                onSaveAuthorisation(null, cat, title, sec, authQty, demQty, status, refNo, just)
                showCreateDialog = false
            }
        )
    }

    editingSummary?.let { target ->
        AuthorisationDialog(
            initial = target,
            isSubmitting = isSubmitting,
            onDismiss = { editingSummary = null },
            onConfirm = { cat, title, sec, authQty, demQty, status, refNo, just ->
                onSaveAuthorisation(target.record.id, cat, title, sec, authQty, demQty, status, refNo, just)
                editingSummary = null
            }
        )
    }
}

@Composable
private fun AuthorisationHoldingCard(
    summary: AuthorisationHoldingSummary,
    onPrepareDemand: () -> Unit,
    onDelete: () -> Unit
) {
    val rec = summary.record
    val progress = if (rec.authorisedQty > 0L) {
        (summary.serviceableHolding.toFloat() / rec.authorisedQty.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val barColor = when {
        summary.deficiencyQty > 0L -> CrimsonCondemn
        summary.surplusQty > 0L -> MaterialTheme.colorScheme.primary
        else -> EmeraldServiceable
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_card_${rec.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(rec.categoryEnum),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rec.itemTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rec.categoryEnum.label} • ${rec.sectionName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DemandStatusBadge(rec.demandStatusEnum)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricBox("Authorised", rec.authorisedQty, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricBox("Holding", summary.serviceableHolding, EmeraldServiceable, Modifier.weight(1f))
                MetricBox(
                    label = if (summary.deficiencyQty > 0L) "Shortage" else "Surplus",
                    value = if (summary.deficiencyQty > 0L) summary.deficiencyQty else summary.surplusQty,
                    accent = if (summary.deficiencyQty > 0L) CrimsonCondemn else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricBox("Demand", rec.demandQty, AmberDemand, Modifier.weight(1f))
            }

            LinearProgressIndicator(
                progress = { progress },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            if (rec.sectionName.equals("All Sections", ignoreCase = true)) {
                Text(
                    text = "Holding Breakdown: Storekeeper ${summary.storekeeperHolding} • EDP ${summary.edpHolding} • Sections ${summary.sectionHolding} • Condemned ${summary.condemnedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (rec.demandRefNo.isNotBlank() || rec.justification.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        rec.demandRefNo.takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                        rec.justification.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPrepareDemand,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("prepare_demand_${rec.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (summary.deficiencyQty > 0L) "Prepare Further Demand" else "Update Auth / Demand")
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Authorisation Row",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AuthorisationDialog(
    initial: AuthorisationHoldingSummary?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        category: AssetCategory,
        itemTitle: String,
        sectionName: String,
        authorisedQty: Long,
        demandQty: Long,
        demandStatus: DemandStatus,
        demandRefNo: String,
        justification: String
    ) -> Unit
) {
    val rec = initial?.record
    var category by remember { mutableStateOf(rec?.categoryEnum ?: AssetCategory.COMPUTER) }
    var itemTitle by remember { mutableStateOf(rec?.itemTitle ?: "") }
    var sectionName by remember { mutableStateOf(rec?.sectionName ?: "All Sections") }
    var authorisedText by remember { mutableStateOf((rec?.authorisedQty ?: 10L).toString()) }
    var demandText by remember {
        val suggested = initial?.deficiencyQty?.takeIf { it > 0L } ?: (rec?.demandQty ?: 0L)
        mutableStateOf(suggested.toString())
    }
    var demandStatus by remember {
        val suggestedStatus = when {
            rec != null -> rec.demandStatusEnum
            else -> DemandStatus.DEMAND_REQUIRED
        }
        mutableStateOf(suggestedStatus)
    }
    var demandRefNo by remember {
        mutableStateOf(rec?.demandRefNo?.ifBlank { "DEM-2026-${(10..99).random()}" } ?: "DEM-2026-${(10..99).random()}")
    }
    var justification by remember { mutableStateOf(rec?.justification ?: "") }

    val authQty = authorisedText.toLongOrNull() ?: -1L
    val demQty = demandText.toLongOrNull() ?: -1L
    val valid = itemTitle.trim().length >= 2 && sectionName.trim().length >= 2 && authQty >= 0L && demQty >= 0L && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rec == null) "Set Authorisation Scale" else "Authorisation & Further Demand") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial != null) {
                    Text(
                        text = "Current Serviceable Holding: ${initial.serviceableHolding} | Shortage: ${initial.deficiencyQty}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (initial.deficiencyQty > 0L) CrimsonCondemn else EmeraldServiceable
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssetCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = itemTitle,
                    onValueChange = { itemTitle = it },
                    label = { Text("Authorised Item Title*") },
                    placeholder = { Text("e.g. Desktop Workstations") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("auth_item_title")
                )
                Text("Scope / Section", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("All Sections") + STANDARD_SECTIONS).forEach { sec ->
                        FilterChip(
                            selected = sectionName == sec,
                            onClick = { sectionName = sec },
                            label = { Text(sec) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = authorisedText,
                        onValueChange = { authorisedText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Authorised Qty*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("auth_qty_input")
                    )
                    OutlinedTextField(
                        value = demandText,
                        onValueChange = { demandText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Further Demand*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("demand_qty_input")
                    )
                }
                Text("Demand Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DemandStatus.entries.forEach { st ->
                        FilterChip(
                            selected = demandStatus == st,
                            onClick = { demandStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = demandRefNo,
                    onValueChange = { demandRefNo = it },
                    label = { Text("Demand Indent / Ref No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = justification,
                    onValueChange = { justification = it },
                    label = { Text("Demand Justification / Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(category, itemTitle, sectionName, authQty, demQty, demandStatus, demandRefNo, justification)
                },
                enabled = valid,
                modifier = Modifier.testTag("auth_save_btn")
            ) {
                Text("Save Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
