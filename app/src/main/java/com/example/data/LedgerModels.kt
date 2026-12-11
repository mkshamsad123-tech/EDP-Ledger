package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CustodianRole(val label: String, val subtitle: String) {
    STOREKEEPER("Storekeeper", "Central store, accessories & EDP issues"),
    INCHARGE_EDP("Incharge EDP", "EDP receipts, section distribution & demand")
}

enum class AssetCategory(val label: String, val shortLabel: String) {
    COMPUTER("Computer / PC", "PCs"),
    MONITOR("Monitor / Display", "Monitors"),
    PRINTER("Printer / MFP", "Printers"),
    SCANNER("Scanner", "Scanners"),
    UPS("UPS / Power Backup", "UPS"),
    NETWORKING("Networking Gear", "Network"),
    ACCESSORY("Peripherals & Accessories", "Accessories");

    companion object {
        fun fromRaw(raw: String): AssetCategory =
            entries.firstOrNull { it.name == raw } ?: ACCESSORY
    }
}

enum class AssetType(val label: String) {
    MAIN_SYSTEM("Main System"),
    PERIPHERAL("Peripheral"),
    ACCESSORY("Accessory");

    companion object {
        fun fromRaw(raw: String): AssetType =
            entries.firstOrNull { it.name == raw } ?: PERIPHERAL
    }
}

enum class AssetCondition(val label: String) {
    SERVICEABLE("Serviceable"),
    REPAIRABLE("Repairable"),
    UNSERVICEABLE("Unserviceable"),
    CONDEMNED("Condemned");

    companion object {
        fun fromRaw(raw: String): AssetCondition =
            entries.firstOrNull { it.name == raw } ?: SERVICEABLE
    }
}

enum class MovementType(val label: String) {
    STORE_RECEIPT("Store Receipt"),
    ISSUE_TO_EDP("Issued to EDP"),
    EDP_RECEIVE_ACK("EDP Received"),
    DISTRIBUTE_TO_SECTION("Distributed to Section"),
    RETURN_TO_EDP("Returned to EDP"),
    SEND_TO_CONDEMNATION("Sent to Condemnation");

    companion object {
        fun fromRaw(raw: String): MovementType =
            entries.firstOrNull { it.name == raw } ?: STORE_RECEIPT
    }
}

enum class AckStatus(val label: String) {
    PENDING_ACK("Pending EDP Ack"),
    ACKNOWLEDGED("Acknowledged"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String): AckStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class DemandStatus(val label: String) {
    BALANCED("Balanced"),
    DEMAND_REQUIRED("Demand Required"),
    DEMAND_RAISED("Demand Raised"),
    SURPLUS("Surplus");

    companion object {
        fun fromRaw(raw: String): DemandStatus =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class BoardStatus(val label: String) {
    PROPOSED("Proposed"),
    BOARD_REVIEW("Board Review"),
    CONDEMNED("Condemned"),
    DISPOSED("Disposed"),
    RETAINED("Retained");

    companion object {
        fun fromRaw(raw: String): BoardStatus =
            entries.firstOrNull { it.name == raw } ?: PROPOSED
    }
}

val STANDARD_SECTIONS = listOf(
    "Admin Section",
    "Accounts Section",
    "HR Section",
    "Operations Section",
    "IT Lab",
    "Engineering Section",
    "Records & Registry",
    "Security Control"
)

@Keep
@IgnoreExtraProperties
data class AssetItem(
    @DocumentId val id: String = "",
    val assetCode: String = "",
    val name: String = "",
    val category: String = AssetCategory.COMPUTER.name,
    val assetType: String = AssetType.MAIN_SYSTEM.name,
    val serialNumber: String = "",
    val specifications: String = "",
    val accessoriesIncluded: String = "",
    val totalQty: Long = 0L,
    val storekeeperQty: Long = 0L,
    val edpInchargeQty: Long = 0L,
    val distributedQty: Long = 0L,
    val condemnedQty: Long = 0L,
    val condition: String = AssetCondition.SERVICEABLE.name,
    val voucherNo: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AssetCategory get() = AssetCategory.fromRaw(category)
    val assetTypeEnum: AssetType get() = AssetType.fromRaw(assetType)
    val conditionEnum: AssetCondition get() = AssetCondition.fromRaw(condition)
    val serviceableHolding: Long get() = storekeeperQty + edpInchargeQty + distributedQty
}

@Keep
@IgnoreExtraProperties
data class LedgerMovement(
    @DocumentId val id: String = "",
    val assetId: String = "",
    val assetCode: String = "",
    val assetName: String = "",
    val movementType: String = MovementType.STORE_RECEIPT.name,
    val fromCustodian: String = "",
    val toCustodian: String = "",
    val sectionName: String = "",
    val quantity: Long = 0L,
    val voucherNo: String = "",
    val accessoriesNote: String = "",
    val acknowledgementStatus: String = AckStatus.COMPLETED.name,
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val movementTypeEnum: MovementType get() = MovementType.fromRaw(movementType)
    val ackStatusEnum: AckStatus get() = AckStatus.fromRaw(acknowledgementStatus)
}

@Keep
@IgnoreExtraProperties
data class AuthorisationRecord(
    @DocumentId val id: String = "",
    val category: String = AssetCategory.COMPUTER.name,
    val itemTitle: String = "",
    val sectionName: String = "All Sections",
    val authorisedQty: Long = 0L,
    val demandQty: Long = 0L,
    val demandStatus: String = DemandStatus.BALANCED.name,
    val demandRefNo: String = "",
    val justification: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AssetCategory get() = AssetCategory.fromRaw(category)
    val demandStatusEnum: DemandStatus get() = DemandStatus.fromRaw(demandStatus)
}

@Keep
@IgnoreExtraProperties
data class CondemnationRecord(
    @DocumentId val id: String = "",
    val assetId: String = "",
    val assetCode: String = "",
    val assetName: String = "",
    val category: String = AssetCategory.COMPUTER.name,
    val quantity: Long = 0L,
    val reportedBy: String = CustodianRole.INCHARGE_EDP.name,
    val reason: String = "",
    val boardRefNo: String = "",
    val boardStatus: String = BoardStatus.PROPOSED.name,
    val boardRemarks: String = "",
    val replacementDemanded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AssetCategory get() = AssetCategory.fromRaw(category)
    val boardStatusEnum: BoardStatus get() = BoardStatus.fromRaw(boardStatus)
}

data class AuthorisationHoldingSummary(
    val record: AuthorisationRecord,
    val storekeeperHolding: Long,
    val edpHolding: Long,
    val sectionHolding: Long,
    val condemnedCount: Long,
    val serviceableHolding: Long,
    val deficiencyQty: Long,
    val surplusQty: Long
)

data class SectionAllocationSummary(
    val sectionName: String,
    val totalUnits: Long,
    val transferCount: Long,
    val assetBreakdown: List<Pair<String, Long>>
)

data class LedgerSummaryMetrics(
    val totalRegisteredQty: Long = 0L,
    val storekeeperQty: Long = 0L,
    val edpInchargeQty: Long = 0L,
    val distributedQty: Long = 0L,
    val condemnedQty: Long = 0L,
    val pendingEdpAckCount: Int = 0,
    val totalDeficiencyForDemand: Long = 0L,
    val activeCondemnationCount: Int = 0
)
