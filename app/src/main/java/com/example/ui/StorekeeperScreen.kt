package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssetCategory
import com.example.data.AssetCondition
import com.example.data.AssetItem
import com.example.data.AssetType
import com.example.data.CustodianRole

@Composable
fun StorekeeperScreen(
    data: LedgerDashboardData,
    isSubmitting: Boolean,
    onRegisterAsset: (
        assetCode: String,
        name: String,
        category: AssetCategory,
        assetType: AssetType,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        quantity: Long,
        condition: AssetCondition,
        voucherNo: String,
        remarks: String
    ) -> Unit,
    onUpdateAsset: (
        asset: AssetItem,
        name: String,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        condition: AssetCondition,
        additionalStoreQty: Long,
        remarks: String
    ) -> Unit,
    onIssueToEdp: (
        asset: AssetItem,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ) -> Unit,
    onSendToCondemnation: (
        asset: AssetItem,
        quantity: Long,
        reason: String,
        boardRefNo: String
    ) -> Unit,
    onSeedSampleLedger: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<AssetCategory?>(null) }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var assetToEdit by remember { mutableStateOf<AssetItem?>(null) }
    var assetToIssue by remember { mutableStateOf<AssetItem?>(null) }
    var assetToCondemn by remember { mutableStateOf<AssetItem?>(null) }

    val filteredAssets = remember(data.assets, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        data.assets.filter { item ->
            val catMatch = selectedCategory == null || item.categoryEnum == selectedCategory
            val textMatch = q.isEmpty() ||
                item.assetCode.lowercase().contains(q) ||
                item.name.lowercase().contains(q) ||
                item.serialNumber.lowercase().contains(q) ||
                item.accessoriesIncluded.lowercase().contains(q) ||
                item.specifications.lowercase().contains(q)
            catMatch && textMatch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showRegisterDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_register_store_asset")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Register Storekeeper Asset")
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
                        text = "1. Storekeeper Account & Master Register",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Full control of computers, peripherals, serial numbers & all accessories before issuing to Incharge EDP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SearchAndCategoryFilterBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    selectedCategory = selectedCategory,
                    onCategorySelected = { selectedCategory = it }
                )
            }

            if (data.assets.isEmpty()) {
                item {
                    LedgerEmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "Storekeeper Account Empty",
                        description = "Add computers, monitors, printers, UPS, or accessories with their serials and accessory checklists.",
                        primaryButtonLabel = "Register Computer / Peripheral",
                        onPrimaryClick = { showRegisterDialog = true },
                        secondaryButtonLabel = "Load Sample Ledger",
                        onSecondaryClick = onSeedSampleLedger
                    )
                }
            } else if (filteredAssets.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No store items match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredAssets, key = { it.id }) { item ->
                    StorekeeperAssetCard(
                        item = item,
                        onEdit = { assetToEdit = item },
                        onIssueToEdp = { assetToIssue = item },
                        onSendToCondemnation = { assetToCondemn = item }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showRegisterDialog) {
        RegisterStoreAssetDialog(
            isSubmitting = isSubmitting,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { code, name, cat, type, serial, specs, acc, qty, cond, voucher, remarks ->
                onRegisterAsset(code, name, cat, type, serial, specs, acc, qty, cond, voucher, remarks)
                showRegisterDialog = false
            }
        )
    }

    assetToEdit?.let { target ->
        EditStoreAssetDialog(
            asset = target,
            isSubmitting = isSubmitting,
            onDismiss = { assetToEdit = null },
            onConfirm = { name, serial, specs, acc, cond, addQty, remarks ->
                onUpdateAsset(target, name, serial, specs, acc, cond, addQty, remarks)
                assetToEdit = null
            }
        )
    }

    assetToIssue?.let { target ->
        IssueToEdpDialog(
            asset = target,
            isSubmitting = isSubmitting,
            onDismiss = { assetToIssue = null },
            onConfirm = { qty, voucher, accNote, remarks ->
                onIssueToEdp(target, qty, voucher, accNote, remarks)
                assetToIssue = null
            }
        )
    }

    assetToCondemn?.let { target ->
        CondemnFromStoreDialog(
            asset = target,
            onDismiss = { assetToCondemn = null },
            onConfirm = { qty, reason, refNo ->
                onSendToCondemnation(target, qty, reason, refNo)
                assetToCondemn = null
            }
        )
    }
}

@Composable
private fun StorekeeperAssetCard(
    item: AssetItem,
    onEdit: () -> Unit,
    onIssueToEdp: () -> Unit,
    onSendToCondemnation: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_asset_card_${item.assetCode}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(item.categoryEnum),
                            contentDescription = item.categoryEnum.label,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.assetCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            text = item.assetTypeEnum.label,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ConditionBadge(item.conditionEnum)
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.accessoriesIncluded.isNotBlank()) {
                        Text(
                            text = "Accessories: ${item.accessoriesIncluded}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) 4 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CustodyDistributionStrip(
                storeQty = item.storekeeperQty,
                edpQty = item.edpInchargeQty,
                sectionQty = item.distributedQty,
                condemnedQty = item.condemnedQty
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    DetailLine("Serial / Batch", item.serialNumber.ifBlank { "N/A" })
                    DetailLine("Specifications", item.specifications.ifBlank { "Not specified" })
                    DetailLine("Receipt Voucher", item.voucherNo.ifBlank { "—" })
                    DetailLine("Total Registered", "${item.totalQty} units (${item.serviceableHolding} serviceable)")
                    if (item.remarks.isNotBlank()) {
                        DetailLine("Storekeeper Notes", item.remarks)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("edit_asset_${item.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit / Add", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onIssueToEdp,
                    enabled = item.storekeeperQty > 0L,
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .testTag("issue_edp_${item.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Issue to EDP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (item.storekeeperQty > 0L) {
                    OutlinedButton(
                        onClick = onSendToCondemnation,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("condemn_store_${item.id}"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Gavel,
                            contentDescription = "Send to Condemnation Board",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RegisterStoreAssetDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        assetCode: String,
        name: String,
        category: AssetCategory,
        assetType: AssetType,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        quantity: Long,
        condition: AssetCondition,
        voucherNo: String,
        remarks: String
    ) -> Unit
) {
    var assetCode by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AssetCategory.COMPUTER) }
    var assetType by remember { mutableStateOf(AssetType.MAIN_SYSTEM) }
    var serialNumber by remember { mutableStateOf("") }
    var specifications by remember { mutableStateOf("") }
    var accessoriesIncluded by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var condition by remember { mutableStateOf(AssetCondition.SERVICEABLE) }
    var voucherNo by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val canSubmit = assetCode.trim().length >= 2 && name.trim().length >= 2 && qty in 1L..100000L && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register in Storekeeper Account") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = assetCode,
                    onValueChange = { assetCode = it },
                    label = { Text("Asset / Stock Code*") },
                    placeholder = { Text("e.g. CMP-2026-001") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_asset_code")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Computer / Peripheral Name*") },
                    placeholder = { Text("e.g. Dell OptiPlex 7010") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_asset_name")
                )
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
                Text("Classification", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssetType.entries.forEach { t ->
                        FilterChip(
                            selected = assetType == t,
                            onClick = { assetType = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Qty*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("reg_asset_qty")
                    )
                    OutlinedTextField(
                        value = voucherNo,
                        onValueChange = { voucherNo = it },
                        label = { Text("Receipt Voucher") },
                        placeholder = { Text("RV-2026-01") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                    label = { Text("Serial Number / Batch Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specifications,
                    onValueChange = { specifications = it },
                    label = { Text("Technical Specifications") },
                    placeholder = { Text("CPU, RAM, SSD, Wattage, DPI...") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accessoriesIncluded,
                    onValueChange = { accessoriesIncluded = it },
                    label = { Text("All Accessories Record (Storekeeper Control)") },
                    placeholder = { Text("Power cord, HDMI/DP cable, USB keyboard, mouse, toner...") },
                    modifier = Modifier.fillMaxWidth().testTag("reg_asset_accessories")
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        assetCode, name, category, assetType, serialNumber,
                        specifications, accessoriesIncluded, qty, condition, voucherNo, remarks
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("reg_asset_submit")
            ) {
                Text("Save to Store")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditStoreAssetDialog(
    asset: AssetItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        condition: AssetCondition,
        additionalStoreQty: Long,
        remarks: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(asset.name) }
    var serial by remember { mutableStateOf(asset.serialNumber) }
    var specs by remember { mutableStateOf(asset.specifications) }
    var accessories by remember { mutableStateOf(asset.accessoriesIncluded) }
    var condition by remember { mutableStateOf(asset.conditionEnum) }
    var addQtyText by remember { mutableStateOf("0") }
    var remarks by remember { mutableStateOf(asset.remarks) }

    val addQty = addQtyText.toLongOrNull() ?: 0L
    val valid = name.trim().length >= 2 && addQty >= 0L && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${asset.assetCode}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = addQtyText,
                    onValueChange = { addQtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Add New Stock to Storekeeper") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serial,
                    onValueChange = { serial = it },
                    label = { Text("Serial / Batch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specs,
                    onValueChange = { specs = it },
                    label = { Text("Specifications") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accessories,
                    onValueChange = { accessories = it },
                    label = { Text("Accessories Record") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Condition", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssetCondition.entries.forEach { c ->
                        FilterChip(
                            selected = condition == c,
                            onClick = { condition = c },
                            label = { Text(c.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, serial, specs, accessories, condition, addQty, remarks) },
                enabled = valid
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun IssueToEdpDialog(
    asset: AssetItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Long, voucherNo: String, accessoriesNote: String, remarks: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("1") }
    var voucherNo by remember { mutableStateOf("IV-EDP-${(100..999).random()}") }
    var accessoriesNote by remember { mutableStateOf(asset.accessoriesIncluded) }
    var remarks by remember { mutableStateOf("") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = qty in 1L..asset.storekeeperQty && voucherNo.isNotBlank() && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue to Incharge EDP") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${asset.name} (${asset.assetCode})\nAvailable in Storekeeper Account: ${asset.storekeeperQty}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Issue Quantity (max ${asset.storekeeperQty})*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("issue_qty_input")
                )
                OutlinedTextField(
                    value = voucherNo,
                    onValueChange = { voucherNo = it },
                    label = { Text("Issue Voucher No*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accessoriesNote,
                    onValueChange = { accessoriesNote = it },
                    label = { Text("Accessories Issued with Unit") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks for Incharge EDP") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(qty, voucherNo, accessoriesNote, remarks) },
                enabled = valid,
                modifier = Modifier.testTag("issue_edp_confirm")
            ) {
                Text("Issue Voucher")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CondemnFromStoreDialog(
    asset: AssetItem,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Long, reason: String, boardRefNo: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var boardRef by remember { mutableStateOf("CB-${(100..999).random()}") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = qty in 1L..asset.storekeeperQty && reason.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Propose for Condemnation Board") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${asset.name} • Storekeeper Stock: ${asset.storekeeperQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Quantity*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = boardRef,
                    onValueChange = { boardRef = it },
                    label = { Text("Board Reference No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Defect / BER Justification*") },
                    placeholder = { Text("e.g. Damaged motherboard, obsolete") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(qty, reason, boardRef) },
                enabled = valid
            ) {
                Text("Submit to Board")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
