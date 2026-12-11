package com.example.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustodianRole
import com.example.data.LedgerMovement
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDemand
import com.example.ui.theme.CrimsonCondemn
import com.example.ui.theme.EmeraldServiceable

@Composable
fun OverviewScreen(
    data: LedgerDashboardData,
    activeRole: CustodianRole,
    onRoleSelected: (CustodianRole) -> Unit,
    onNavigateToStorekeeper: () -> Unit,
    onNavigateToEdp: () -> Unit,
    onNavigateToDemand: () -> Unit,
    onNavigateToCondemnation: () -> Unit,
    onAcknowledgeMovement: (LedgerMovement) -> Unit,
    onSeedSampleLedger: () -> Unit
) {
    val metrics = data.metrics

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RoleSwitcherBar(
                activeRole = activeRole,
                onRoleSelected = onRoleSelected
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    Color(0xFF1D4ED8)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE CUSTODIAN: ${activeRole.label.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF93C5FD)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${metrics.totalRegisteredQty} Total Units Tracked",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = activeRole.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${data.assets.size}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "SKUs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBFDBFE)
                                    )
                                }
                            }
                        }

                        // Pipeline chain bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PipelineNode("Storekeeper", metrics.storekeeperQty, Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(16.dp)
                            )
                            PipelineNode("EDP Hold", metrics.edpInchargeQty, Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(16.dp)
                            )
                            PipelineNode("Sections", metrics.distributedQty, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (data.assets.isEmpty()) {
            item {
                LedgerEmptyStateCard(
                    icon = Icons.Rounded.Inventory2,
                    title = "No IT Assets Registered Yet",
                    description = "Begin in the Storekeeper Account to log computers, monitors, printers, UPS, and accessories, then issue to Incharge EDP and distribute to sections.",
                    primaryButtonLabel = "Open Storekeeper Register",
                    onPrimaryClick = onNavigateToStorekeeper,
                    secondaryButtonLabel = "Load Sample Storekeeper & EDP Ledger",
                    onSecondaryClick = onSeedSampleLedger
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LedgerStatTile(
                        title = "Pending EDP Ack",
                        value = "${metrics.pendingEdpAckCount}",
                        subtitle = if (metrics.pendingEdpAckCount > 0) "Vouchers waiting receipt" else "All receipts verified",
                        accentColor = if (metrics.pendingEdpAckCount > 0) AmberDemand else EmeraldServiceable,
                        icon = Icons.Rounded.PendingActions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_pending_ack")
                    )
                    LedgerStatTile(
                        title = "Demand Deficiency",
                        value = "${metrics.totalDeficiencyForDemand}",
                        subtitle = if (metrics.totalDeficiencyForDemand > 0) "Units short vs Auth" else "Holding meets scale",
                        accentColor = if (metrics.totalDeficiencyForDemand > 0) CrimsonCondemn else EmeraldServiceable,
                        icon = Icons.Rounded.FactCheck,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_demand_deficiency")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LedgerStatTile(
                        title = "Condemnation Board",
                        value = "${metrics.condemnedQty}",
                        subtitle = "${metrics.activeCondemnationCount} active case(s)",
                        accentColor = CrimsonCondemn,
                        icon = Icons.Rounded.Gavel,
                        modifier = Modifier.weight(1f)
                    )
                    LedgerStatTile(
                        title = "Active Sections",
                        value = "${data.sectionSummaries.size}",
                        subtitle = "${metrics.distributedQty} units deployed",
                        accentColor = EmeraldServiceable,
                        icon = Icons.Rounded.AccountTree,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Quick Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = if (activeRole == CustodianRole.STOREKEEPER) onNavigateToStorekeeper else onNavigateToEdp,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("overview_primary_workflow_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (activeRole == CustodianRole.STOREKEEPER) Icons.Rounded.Inventory2 else Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (activeRole == CustodianRole.STOREKEEPER) "Manage Store" else "EDP & Sections",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onNavigateToDemand,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("overview_demand_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FactCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Auth vs Holding", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Pending EDP Acknowledgements Section
            if (data.pendingEdpVouchers.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Incharge EDP Receipts",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(data.pendingEdpVouchers, key = { it.id }) { voucher ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AmberContainer.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AmberDemand
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${voucher.assetName} (${voucher.quantity} qty)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Voucher ${voucher.voucherNo} • Accessories: ${voucher.accessoriesNote.ifBlank { "Verified" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onAcknowledgeMovement(voucher) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ack_voucher_${voucher.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberDemand),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ack")
                            }
                        }
                    }
                }
            }

            // Recent Movements Trail
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Custody & Ledger Trail",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${data.movements.size} entries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.movements.isEmpty()) {
                item {
                    Text(
                        text = "No issue or distribution movements recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(data.movements.take(10), key = { it.id }) { mov ->
                    MovementAuditRow(mov)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PipelineNode(
    label: String,
    qty: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = qty.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFDBEAFE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MovementAuditRow(mov: LedgerMovement) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mov.assetName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${mov.quantity} qty",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "${mov.fromCustodian} → ${mov.toCustodian}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (mov.accessoriesNote.isNotBlank()) {
                    Text(
                        text = "Accessories: ${mov.accessoriesNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${mov.voucherNo} • ${mov.ackStatusEnum.label} • ${formatLedgerDate(mov.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
