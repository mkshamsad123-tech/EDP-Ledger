package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AckStatus
import com.example.data.AssetCategory
import com.example.data.AssetCondition
import com.example.data.AssetItem
import com.example.data.AssetType
import com.example.data.AuthorisationHoldingSummary
import com.example.data.AuthorisationRecord
import com.example.data.BoardStatus
import com.example.data.CondemnationRecord
import com.example.data.CustodianRole
import com.example.data.DemandStatus
import com.example.data.LedgerMovement
import com.example.data.LedgerRepository
import com.example.data.LedgerSummaryMetrics
import com.example.data.MovementType
import com.example.data.SectionAllocationSummary
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LedgerDashboardData(
    val assets: List<AssetItem> = emptyList(),
    val movements: List<LedgerMovement> = emptyList(),
    val authorisations: List<AuthorisationRecord> = emptyList(),
    val condemnations: List<CondemnationRecord> = emptyList(),
    val metrics: LedgerSummaryMetrics = LedgerSummaryMetrics(),
    val authHoldingSummaries: List<AuthorisationHoldingSummary> = emptyList(),
    val sectionSummaries: List<SectionAllocationSummary> = emptyList(),
    val pendingEdpVouchers: List<LedgerMovement> = emptyList()
)

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _activeRole = MutableStateFlow(CustodianRole.STOREKEEPER)
    val activeRole: StateFlow<CustodianRole> = _activeRole.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> {
        return map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    private val assetsState = repository.observeAssets(currentUserId).toUiStateFlow("assets")
    private val movementsState = repository.observeMovements(currentUserId).toUiStateFlow("movements")
    private val authsState = repository.observeAuthorisations(currentUserId).toUiStateFlow("authorisations")
    private val condemnationsState = repository.observeCondemnations(currentUserId).toUiStateFlow("condemnations")

    val dashboardState: StateFlow<UiState<LedgerDashboardData>> = combine(
        assetsState,
        movementsState,
        authsState,
        condemnationsState
    ) { aState, mState, auState, cState ->
        val firstError = listOf(aState, mState, auState, cState)
            .filterIsInstance<UiState.Error>()
            .firstOrNull()
        if (firstError != null) {
            return@combine UiState.Error(firstError.message)
        }
        if (aState !is UiState.Success ||
            mState !is UiState.Success ||
            auState !is UiState.Success ||
            cState !is UiState.Success
        ) {
            return@combine UiState.Loading
        }

        val assets = aState.data.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        val movements = mState.data.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val auths = auState.data.sortedBy { it.category }
        val condemnations = cState.data.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }

        val pendingVouchers = movements.filter {
            it.movementTypeEnum == MovementType.ISSUE_TO_EDP && it.ackStatusEnum == AckStatus.PENDING_ACK
        }

        // Compute section-level net holdings from movements (DIST - RETURN - CONDEMNATION_FROM_SECTION)
        val sectionNetByAsset = mutableMapOf<String, MutableMap<String, Long>>()
        for (mov in movements) {
            val section = mov.sectionName.trim()
            if (section.isBlank()) continue
            when (mov.movementTypeEnum) {
                MovementType.DISTRIBUTE_TO_SECTION -> {
                    val map = sectionNetByAsset.getOrPut(section) { mutableMapOf() }
                    map[mov.assetName] = (map[mov.assetName] ?: 0L) + mov.quantity
                }
                MovementType.RETURN_TO_EDP -> {
                    val map = sectionNetByAsset.getOrPut(section) { mutableMapOf() }
                    val current = map[mov.assetName] ?: 0L
                    map[mov.assetName] = (current - mov.quantity).coerceAtLeast(0L)
                }
                MovementType.SEND_TO_CONDEMNATION -> {
                    if (mov.fromCustodian != "Storekeeper" && mov.fromCustodian != "Incharge EDP") {
                        val map = sectionNetByAsset.getOrPut(mov.fromCustodian) { mutableMapOf() }
                        val current = map[mov.assetName] ?: 0L
                        map[mov.assetName] = (current - mov.quantity).coerceAtLeast(0L)
                    }
                }
                else -> Unit
            }
        }
        val sectionSummaries = sectionNetByAsset.entries
            .map { (section, breakdown) ->
                val activeBreakdown = breakdown.entries
                    .filter { it.value > 0L }
                    .map { it.key to it.value }
                val total = activeBreakdown.sumOf { it.second }
                val count = movements.count {
                    it.sectionName == section && it.movementTypeEnum == MovementType.DISTRIBUTE_TO_SECTION
                }.toLong()
                SectionAllocationSummary(
                    sectionName = section,
                    totalUnits = total,
                    transferCount = count,
                    assetBreakdown = activeBreakdown
                )
            }
            .filter { it.totalUnits > 0L || it.transferCount > 0L }
            .sortedByDescending { it.totalUnits }

        val authSummaries = auths.map { record ->
            val matchingAssets = assets.filter { it.categoryEnum == record.categoryEnum }
            val storeHold: Long
            val edpHold: Long
            val secHold: Long
            val condHold: Long
            if (record.sectionName.equals("All Sections", ignoreCase = true)) {
                storeHold = matchingAssets.sumOf { it.storekeeperQty }
                edpHold = matchingAssets.sumOf { it.edpInchargeQty }
                secHold = matchingAssets.sumOf { it.distributedQty }
                condHold = matchingAssets.sumOf { it.condemnedQty }
            } else {
                // Section-specific holding computed from distributed units in that section for matching category
                val categoryAssetNames = matchingAssets.map { it.name }.toSet()
                val secMap = sectionNetByAsset[record.sectionName].orEmpty()
                secHold = secMap.filterKeys { it in categoryAssetNames }.values.sum()
                storeHold = 0L
                edpHold = 0L
                condHold = 0L
            }
            val serviceable = storeHold + edpHold + secHold
            val deficiency = (record.authorisedQty - serviceable).coerceAtLeast(0L)
            val surplus = (serviceable - record.authorisedQty).coerceAtLeast(0L)
            AuthorisationHoldingSummary(
                record = record,
                storekeeperHolding = storeHold,
                edpHolding = edpHold,
                sectionHolding = secHold,
                condemnedCount = condHold,
                serviceableHolding = serviceable,
                deficiencyQty = deficiency,
                surplusQty = surplus
            )
        }

        val metrics = LedgerSummaryMetrics(
            totalRegisteredQty = assets.sumOf { it.totalQty },
            storekeeperQty = assets.sumOf { it.storekeeperQty },
            edpInchargeQty = assets.sumOf { it.edpInchargeQty },
            distributedQty = assets.sumOf { it.distributedQty },
            condemnedQty = assets.sumOf { it.condemnedQty },
            pendingEdpAckCount = pendingVouchers.size,
            totalDeficiencyForDemand = authSummaries.sumOf { it.deficiencyQty },
            activeCondemnationCount = condemnations.count {
                it.boardStatusEnum != BoardStatus.DISPOSED && it.boardStatusEnum != BoardStatus.RETAINED
            }
        )

        UiState.Success(
            LedgerDashboardData(
                assets = assets,
                movements = movements,
                authorisations = auths,
                condemnations = condemnations,
                metrics = metrics,
                authHoldingSummaries = authSummaries,
                sectionSummaries = sectionSummaries,
                pendingEdpVouchers = pendingVouchers
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun switchRole(role: CustodianRole) {
        _activeRole.value = role
    }

    fun clearMessages() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }

    private fun launchMutation(
        successMessage: String,
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val result = block()
            _isSubmitting.value = false
            result
                .onSuccess { _feedbackMessage.value = successMessage }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Operation failed"
                }
        }
    }

    fun registerStoreAsset(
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
    ) = launchMutation("Registered in Storekeeper account") {
        repository.registerStoreAsset(
            assetCode, name, category, assetType, serialNumber,
            specifications, accessoriesIncluded, quantity, condition, voucherNo, remarks
        )
    }

    fun updateStoreAssetDetails(
        asset: AssetItem,
        name: String,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        condition: AssetCondition,
        additionalStoreQty: Long,
        remarks: String
    ) = launchMutation("Storekeeper record updated") {
        repository.updateStoreAssetDetails(
            asset, name, serialNumber, specifications,
            accessoriesIncluded, condition, additionalStoreQty, remarks
        )
    }

    fun issueToEdp(
        asset: AssetItem,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ) = launchMutation("Issued $quantity unit(s) to Incharge EDP") {
        repository.issueToEdp(asset, quantity, voucherNo, accessoriesNote, remarks)
    }

    fun acknowledgeEdpReceipt(movement: LedgerMovement, remarks: String) =
        launchMutation("Receipt acknowledged by Incharge EDP") {
            repository.acknowledgeEdpReceipt(movement, remarks)
        }

    fun distributeToSection(
        asset: AssetItem,
        sectionName: String,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ) = launchMutation("Distributed $quantity unit(s) to $sectionName") {
        repository.distributeToSection(asset, sectionName, quantity, voucherNo, accessoriesNote, remarks)
    }

    fun returnFromSectionToEdp(
        asset: AssetItem,
        fromSection: String,
        quantity: Long,
        remarks: String
    ) = launchMutation("Returned $quantity unit(s) to Incharge EDP") {
        repository.returnFromSectionToEdp(asset, fromSection, quantity, remarks)
    }

    fun submitToCondemnationBoard(
        asset: AssetItem,
        sourceCustodian: String,
        quantity: Long,
        reportedBy: CustodianRole,
        reason: String,
        boardRefNo: String
    ) = launchMutation("Submitted to Condemnation Board") {
        repository.submitToCondemnationBoard(asset, sourceCustodian, quantity, reportedBy, reason, boardRefNo)
    }

    fun updateCondemnationBoard(
        record: CondemnationRecord,
        asset: AssetItem?,
        newStatus: BoardStatus,
        boardRefNo: String,
        boardRemarks: String,
        replacementDemanded: Boolean
    ) = launchMutation("Condemnation Board proceeding updated") {
        repository.updateCondemnationBoard(record, asset, newStatus, boardRefNo, boardRemarks, replacementDemanded)
    }

    fun saveAuthorisationRecord(
        existingId: String?,
        category: AssetCategory,
        itemTitle: String,
        sectionName: String,
        authorisedQty: Long,
        demandQty: Long,
        demandStatus: DemandStatus,
        demandRefNo: String,
        justification: String
    ) = launchMutation("Authorisation & Demand record saved") {
        repository.saveAuthorisationRecord(
            existingId, category, itemTitle, sectionName,
            authorisedQty, demandQty, demandStatus, demandRefNo, justification
        )
    }

    fun deleteAuthorisationRecord(authId: String) =
        launchMutation("Authorisation record removed") {
            repository.deleteAuthorisationRecord(authId)
        }

    fun seedSampleLedger() = launchMutation("Sample Storekeeper & EDP ledger loaded") {
        repository.seedSampleLedger()
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
