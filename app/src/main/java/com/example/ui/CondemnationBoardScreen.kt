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
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.AssetItem
import com.example.data.BoardStatus
import com.example.data.CondemnationRecord
import com.example.data.CustodianRole
import com.example.ui.theme.AmberDemand
import com.example.ui.theme.CrimsonCondemn
import com.example.ui.theme.EmeraldServiceable

@Composable
fun CondemnationBoardScreen(
    data: LedgerDashboardData,
    activeRole: CustodianRole,
    isSubmitting: Boolean,
    onProposeCondemnation: (
        asset: AssetItem,
        sourceCustodian: String,
        quantity: Long,
        reportedBy: CustodianRole,
        reason: String,
        boardRefNo: String
    ) -> Unit,
    onUpdateBoardProceeding: (
        record: CondemnationRecord,
        asset: AssetItem?,
        newStatus: BoardStatus,
        boardRefNo: String,
        boardRemarks: String,
        replacementDemanded: Boolean
    ) -> Unit
) {
    var showProposeDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<CondemnationRecord?>(null) }

    val availableAssets = remember(data.assets) {
        data.assets.filter { it.serviceableHolding > 0L }
    }

    Scaffold(
        floatingActionButton = {
            if (availableAssets.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showProposeDialog = true },
                    containerColor = CrimsonCondemn,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("fab_propose_condemnation")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Propose for Condemnation Board")
                }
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
                        text = "Condemnation Board Register",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Track unserviceable / BER computers and peripherals through board review, condemnation, disposal, or retention.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.condemnations.isNotEmpty()) {
                item {
                    val activeCases = data.condemnations.count {
                        it.boardStatusEnum == BoardStatus.PROPOSED || it.boardStatusEnum == BoardStatus.BOARD_REVIEW
                    }
                    val condemnedOrDisposed = data.condemnations
                        .filter { it.boardStatusEnum == BoardStatus.CONDEMNED || it.boardStatusEnum == BoardStatus.DISPOSED }
                        .sumOf { it.quantity }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LedgerStatTile(
                            title = "Awaiting Board",
                            value = "$activeCases",
                            subtitle = "Proposed / In Review",
                            accentColor = AmberDemand,
                            icon = Icons.Rounded.Gavel,
                            modifier = Modifier.weight(1f)
                        )
                        LedgerStatTile(
                            title = "Written Off",
                            value = "$condemnedOrDisposed",
                            subtitle = "Condemned / Disposed",
                            accentColor = CrimsonCondemn,
                            icon = Icons.Rounded.Gavel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (data.condemnations.isEmpty()) {
                item {
                    LedgerEmptyStateCard(
                        icon = Icons.Rounded.Gavel,
                        title = "No Condemnation Board Cases",
                        description = if (availableAssets.isEmpty()) {
                            "Register serviceable items in the Storekeeper Account first before proposing any unserviceable items to the Condemnation Board."
                        } else {
                            "Submit unserviceable or Beyond Economical Repair (BER) computers and peripherals for Condemnation Board review."
                        },
                        primaryButtonLabel = if (availableAssets.isNotEmpty()) "Propose Asset to Board" else "Waiting for Store Stock",
                        onPrimaryClick = { if (availableAssets.isNotEmpty()) showProposeDialog = true }
                    )
                }
            } else {
                items(data.condemnations, key = { it.id }) { record ->
                    CondemnationCaseCard(
                        record = record,
                        onUpdateProceeding = { editingRecord = record }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showProposeDialog && availableAssets.isNotEmpty()) {
        ProposeCondemnationDialog(
            assets = availableAssets,
            activeRole = activeRole,
            isSubmitting = isSubmitting,
            onDismiss = { showProposeDialog = false },
            onConfirm = { asset, source, qty, reason, refNo ->
                onProposeCondemnation(asset, source, qty, activeRole, reason, refNo)
                showProposeDialog = false
            }
        )
    }

    editingRecord?.let { target ->
        val matchingAsset = data.assets.firstOrNull { it.id == target.assetId }
        UpdateCondemnationDialog(
            record = target,
            isSubmitting = isSubmitting,
            onDismiss = { editingRecord = null },
            onConfirm = { status, refNo, remarks, repl ->
                onUpdateBoardProceeding(target, matchingAsset, status, refNo, remarks, repl)
                editingRecord = null
            }
        )
    }
}

@Composable
private fun CondemnationCaseCard(
    record: CondemnationRecord,
    onUpdateProceeding: () -> Unit
) {
    val isLockedDisposed = record.boardStatusEnum == BoardStatus.DISPOSED

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("condemn_card_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CrimsonCondemn.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryIcon(record.categoryEnum),
                            contentDescription = null,
                            tint = CrimsonCondemn
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${record.assetCode} • ${record.boardRefNo.ifBlank { "No Ref" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${record.assetName} (${record.quantity} qty)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BoardStatusBadge(record.boardStatusEnum)
            }

            Text(
                text = "Reason: ${record.reason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (record.boardRemarks.isNotBlank()) {
                Text(
                    text = "Board Remarks: ${record.boardRemarks}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "By ${record.reportedBy.replace("_", " ")} • ${formatLedgerDate(record.updatedAt ?: record.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.replacementDemanded) {
                    StatusPill(
                        text = "REPLACEMENT DEMANDED",
                        containerColor = EmeraldServiceable.copy(alpha = 0.14f),
                        contentColor = EmeraldServiceable
                    )
                }
            }

            if (!isLockedDisposed) {
                Button(
                    onClick = onUpdateProceeding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("update_board_${record.id}"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update Board Decision")
                }
            }
        }
    }
}

@Composable
private fun ProposeCondemnationDialog(
    assets: List<AssetItem>,
    activeRole: CustodianRole,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        asset: AssetItem,
        sourceCustodian: String,
        quantity: Long,
        reason: String,
        boardRefNo: String
    ) -> Unit
) {
    var selectedAsset by remember { mutableStateOf(assets.first()) }
    val availableSources = remember(selectedAsset) {
        buildList {
            if (selectedAsset.storekeeperQty > 0L) add("Storekeeper")
            if (selectedAsset.edpInchargeQty > 0L) add("Incharge EDP")
            if (selectedAsset.distributedQty > 0L) add("Distributed Section")
        }
    }
    var selectedSource by remember(selectedAsset) {
        mutableStateOf(
            if (activeRole == CustodianRole.STOREKEEPER && selectedAsset.storekeeperQty > 0L) "Storekeeper"
            else availableSources.firstOrNull() ?: "Storekeeper"
        )
    }
    var qtyText by remember { mutableStateOf("1") }
    var boardRef by remember { mutableStateOf("CB-2026-${(100..999).random()}") }
    var reason by remember { mutableStateOf("") }

    val maxQty = when (selectedSource) {
        "Storekeeper" -> selectedAsset.storekeeperQty
        "Incharge EDP" -> selectedAsset.edpInchargeQty
        else -> selectedAsset.distributedQty
    }
    val qty = qtyText.toLongOrNull() ?: 0L
    val valid = qty in 1L..maxQty && reason.trim().length >= 2 && !isSubmitting

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Propose to Condemnation Board") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Asset", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    assets.forEach { asset ->
                        FilterChip(
                            selected = selectedAsset.id == asset.id,
                            onClick = { selectedAsset = asset },
                            label = { Text(asset.assetCode) }
                        )
                    }
                }
                Text(
                    text = selectedAsset.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text("Custody Source", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableSources.forEach { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = src },
                            label = { Text(src) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Qty (max $maxQty)*") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = boardRef,
                        onValueChange = { boardRef = it },
                        label = { Text("Board Ref") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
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
                onClick = { onConfirm(selectedAsset, selectedSource, qty, reason, boardRef) },
                enabled = valid
            ) {
                Text("Submit Case")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun UpdateCondemnationDialog(
    record: CondemnationRecord,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        newStatus: BoardStatus,
        boardRefNo: String,
        boardRemarks: String,
        replacementDemanded: Boolean
    ) -> Unit
) {
    var status by remember { mutableStateOf(record.boardStatusEnum) }
    var boardRef by remember { mutableStateOf(record.boardRefNo) }
    var remarks by remember { mutableStateOf(record.boardRemarks) }
    var replDemanded by remember { mutableStateOf(record.replacementDemanded) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Condemnation Board Proceeding") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${record.assetName} (${record.quantity} qty)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text("Board Verdict", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BoardStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = boardRef,
                    onValueChange = { boardRef = it },
                    label = { Text("Board Ref / Proceeding No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Board Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = replDemanded,
                        onCheckedChange = { replDemanded = it }
                    )
                    Text(
                        text = "Include in Further Demand (Replacement)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(status, boardRef, remarks, replDemanded) },
                enabled = !isSubmitting
            ) {
                Text("Save Verdict")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
