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
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.AssetItem
import com.example.data.LedgerMovement
import com.example.data.MovementType
import com.example.data.STANDARD_SECTIONS
import com.example.data.SectionAllocationSummary
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDemand
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldServiceable

@Composable
fun EdpDistributionScreen(
    data: LedgerDashboardData,
    isSubmitting: Boolean,
    onAcknowledgeReceipt: (LedgerMovement, String) -> Unit,
    onDistributeToSection: (
        asset: AssetItem,
        sectionName: String,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ) -> Unit,
    onReturnToEdp: (
        asset: AssetItem,
        fromSection: String,
        quantity: Long,
        remarks: String
    ) -> Unit,
    onCondemnFromEdp: (
        asset: AssetItem,
        sourceCustodian: String,
        quantity: Long,
        reason: String,
        boardRefNo: String
    ) -> Unit,
    onNavigateToStorekeeper: () -> Unit
) {
    var assetToDistribute by remember { mutableStateOf<AssetItem?>(null) }
    var assetToReturn by remember { mutableStateOf<AssetItem?>(null) }
    var assetToCondemn by remember { mutableStateOf<Pair<AssetItem, String>?>(null) }

    val edpHeldAssets = remember(data.assets) {
        data.assets.filter { it.edpInchargeQty > 0L || it.distributedQty > 0L }
    }
    val receivedHistory = remember(data.movements) {
        data.movements.filter {
            it.movementTypeEnum == MovementType.ISSUE_TO_EDP ||
                it.movementTypeEnum == MovementType.DISTRIBUTE_TO_SECTION ||
                it.movementTypeEnum == MovementType.RETURN_TO_EDP
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "2. Incharge EDP & Section Distribution",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Receive stock from Storekeeper, maintain EDP receipt records, and distribute computers & peripherals to required sections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Pending Storekeeper -> EDP Vouchers
        if (data.pendingEdpVouchers.isNotEmpty()) {
            item {
                Text(
                    text = "Incoming from Storekeeper (${data.pendingEdpVouchers.size} Pending Ack)",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberDemand
                )
            }
            items(data.pendingEdpVouchers, key = { it.id }) { mov ->
                PendingEdpVoucherCard(
                    movement = mov,
                    isSubmitting = isSubmitting,
                    onAcknowledge = { onAcknowledgeReceipt(mov, "Received & verified in EDP Ledger") }
                )
            }
        }

        // EDP Incharge Holding Ready for Section Distribution
        item {
            Text(
                text = "EDP Incharge Custody & Section Distribution",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (edpHeldAssets.isEmpty()) {
            item {
                LedgerEmptyStateCard(
                    icon = Icons.Rounded.LocalShipping,
                    title = "No Stock Issued to Incharge EDP",
                    description = "Issue computers or peripherals from the Storekeeper Account first so Incharge EDP can receive and distribute them to sections.",
                    primaryButtonLabel = "Go to Storekeeper Account",
                    onPrimaryClick = onNavigateToStorekeeper
                )
            }
        } else {
            items(edpHeldAssets, key = { it.id }) { asset ->
                EdpCustodyCard(
                    asset = asset,
                    onDistribute = { assetToDistribute = asset },
                    onReturn = { assetToReturn = asset },
                    onCondemnFromEdp = {
                        val source = if (asset.edpInchargeQty > 0L) "Incharge EDP" else "Distributed Section"
                        assetToCondemn = asset to source
                    }
                )
            }
        }

        // Section-wise Summary
        if (data.sectionSummaries.isNotEmpty()) {
            item {
                Text(
                    text = "Section-Wise Holding Summary",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(data.sectionSummaries, key = { it.sectionName }) { section ->
                SectionSummaryCard(section)
            }
        }

        // EDP Receipt & Distribution Ledger Log
        if (receivedHistory.isNotEmpty()) {
            item {
                Text(
                    text = "EDP Receipt & Issue Register",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(receivedHistory.take(12), key = { "hist_${it.id}" }) { mov ->
                MovementAuditRow(mov)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    assetToDistribute?.let { asset ->
        DistributeToSectionDialog(
            asset = asset,
            isSubmitting = isSubmitting,
            onDismiss = { assetToDistribute = null },
            onConfirm = { section, qty, voucher, accNote, remarks ->
                onDistributeToSection(asset, section, qty, voucher, accNote, remarks)
                assetToDistribute = null
            }
        )
    }

    assetToReturn?.let { asset ->
        ReturnToEdpDialog(
            asset = asset,
            isSubmitting = isSubmitting,
            onDismiss = { assetToReturn = null },
            onConfirm = { section, qty, remarks ->
                onReturnToEdp(asset, section, qty, remarks)
                assetToReturn = null
            }
        )
    }

    assetToCondemn?.let { (asset, source) ->
        CondemnFromEdpDialog(
            asset = asset,
            sourceCustodian = source,
            onDismiss = { assetToCondemn = null },
            onConfirm = { qty, reason, refNo ->
                onCondemnFromEdp(asset, source, qty, reason, refNo)
                assetToCondemn = null
            }
        )
    }
}

@Composable
private fun PendingEdpVoucherCard(
    movement: LedgerMovement,
    isSubmitting: Boolean,
    onAcknowledge: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AmberContainer.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${movement.assetCode} • ${movement.voucherNo}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF92400E)
                )
                StatusPill(
                    text = "${movement.quantity} QTY",
                    containerColor = AmberDemand,
                    contentColor = Color.White
                )
            }
            Text(
                text = movement.assetName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Accessories: ${movement.accessoriesNote.ifBlank { "As per Storekeeper voucher" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAcknowledge,
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = AmberDemand),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("edp_ack_btn_${movement.id}"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Acknowledge & Record in EDP Ledger")
            }
        }
    }
}

@Composable
private fun EdpCustodyCard(
    asset: AssetItem,
    onDistribute: () -> Unit,
    onReturn: () -> Unit,
    onCondemnFromEdp: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("edp_asset_card_${asset.assetCode}")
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
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(asset.categoryEnum),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset.assetCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = asset.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = "EDP: ${asset.edpInchargeQty}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = "Sec: ${asset.distributedQty}",
                    containerColor = EmeraldContainer,
                    contentColor = Color(0xFF065F46)
                )
            }

            if (asset.accessoriesIncluded.isNotBlank()) {
                Text(
                    text = "Accessories: ${asset.accessoriesIncluded}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDistribute,
                    enabled = asset.edpInchargeQty > 0L,
                    modifier = Modifier
                        .weight(1.3f)
                        .minimumInteractiveComponentSize()
                        .testTag("distribute_btn_${asset.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Distribute", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onReturn,
                    enabled = asset.distributedQty > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("return_btn_${asset.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Return", maxLines = 1)
                }
                if (asset.edpInchargeQty > 0L || asset.distributedQty > 0L) {
                    OutlinedButton(
                        onClick = onCondemnFromEdp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("condemn_edp_${asset.id}"),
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
private fun SectionSummaryCard(summary: SectionAllocationSummary) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.AccountTree,
                        contentDescription = null,
                        tint = EmeraldServiceable,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = summary.sectionName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatusPill(
                    text = "${summary.totalUnits} UNITS",
                    containerColor = EmeraldContainer,
                    contentColor = Color(0xFF065F46)
                )
            }
            summary.assetBreakdown.forEach { (assetName, count) ->
                Text(
                    text = "• $assetName: $count",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DistributeToSectionDialog(
    asset: AssetItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        sectionName: String,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ) -> Unit
) {
    var selectedSection by remember { mutableStateOf(STANDARD_SECTIONS.first()) }
    var customSection by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var voucherNo by remember { mutableStateOf("EDP-SEC-${(100..999).random()}") }
    var accessoriesNote by remember { mutableStateOf(asset.accessoriesIncluded) }
    var remarks by remember { mutableStateOf("") }

    val targetSection = customSection.trim().ifBlank { selectedSection }
    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = targetSection.length >= 2 && qty in 1L..asset.edpInchargeQty && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Distribute to Required Section") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${asset.name} • Incharge EDP Holding: ${asset.edpInchargeQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Select Required Section", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STANDARD_SECTIONS.forEach { sec ->
                        FilterChip(
                            selected = customSection.isBlank() && selectedSection == sec,
                            onClick = {
                                selectedSection = sec
                                customSection = ""
                            },
                            label = { Text(sec) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customSection,
                    onValueChange = { customSection = it },
                    label = { Text("Or Custom Section / Lab Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Qty (max ${asset.edpInchargeQty})*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("dist_qty_input")
                    )
                    OutlinedTextField(
                        value = voucherNo,
                        onValueChange = { voucherNo = it },
                        label = { Text("Slip No") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = accessoriesNote,
                    onValueChange = { accessoriesNote = it },
                    label = { Text("Accessories Handed Over") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Section Recipient / Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(targetSection, qty, voucherNo, accessoriesNote, remarks) },
                enabled = valid,
                modifier = Modifier.testTag("dist_confirm_btn")
            ) {
                Text("Distribute")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReturnToEdpDialog(
    asset: AssetItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (fromSection: String, quantity: Long, remarks: String) -> Unit
) {
    var fromSection by remember { mutableStateOf(STANDARD_SECTIONS.first()) }
    var qtyText by remember { mutableStateOf("1") }
    var remarks by remember { mutableStateOf("") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = qty in 1L..asset.distributedQty && fromSection.trim().length >= 2 && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return from Section to EDP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${asset.name} • Distributed: ${asset.distributedQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STANDARD_SECTIONS.forEach { sec ->
                        FilterChip(
                            selected = fromSection == sec,
                            onClick = { fromSection = sec },
                            label = { Text(sec) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Return Qty (max ${asset.distributedQty})*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Return Reason / Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(fromSection, qty, remarks) },
                enabled = valid
            ) {
                Text("Return to EDP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CondemnFromEdpDialog(
    asset: AssetItem,
    sourceCustodian: String,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Long, reason: String, boardRefNo: String) -> Unit
) {
    val maxQty = if (sourceCustodian == "Incharge EDP") asset.edpInchargeQty else asset.distributedQty
    var qtyText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var boardRef by remember { mutableStateOf("CB-${(100..999).random()}") }

    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = qty in 1L..maxQty && reason.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit to Condemnation Board") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${asset.name} • Source: $sourceCustodian (Max $maxQty)",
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
                    label = { Text("Technical Defect / BER Reason*") },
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
