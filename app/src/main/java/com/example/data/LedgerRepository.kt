package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    fun observeAssets(userId: String): Flow<List<AssetItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/assets"
        emitAll(
            userRoot(userId).collection("assets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AssetItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMovements(userId: String): Flow<List<LedgerMovement>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/ledgerMovements"
        emitAll(
            userRoot(userId).collection("ledgerMovements")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerMovement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuthorisations(userId: String): Flow<List<AuthorisationRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/authorisations"
        emitAll(
            userRoot(userId).collection("authorisations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuthorisationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCondemnations(userId: String): Flow<List<CondemnationRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/condemnations"
        emitAll(
            userRoot(userId).collection("condemnations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CondemnationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun registerStoreAsset(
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
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets"
        return try {
            val uid = requireUserId()
            val cleanCode = assetCode.trim().take(40)
            val cleanName = name.trim().take(80)
            val cleanSerial = serialNumber.trim().take(64)
            val cleanSpecs = specifications.trim().take(200)
            val cleanAcc = accessoriesIncluded.trim().take(200)
            val cleanVoucher = voucherNo.trim().ifBlank { "RV-${System.currentTimeMillis() % 10000}" }.take(40)
            val cleanRemarks = remarks.trim().take(240)

            require(cleanCode.length in 2..40) { "Asset code must be 2 to 40 characters." }
            require(cleanName.length in 2..80) { "Item name must be 2 to 80 characters." }
            require(quantity in 1L..100000L) { "Quantity must be between 1 and 100,000." }

            val assetRef = userRoot(uid).collection("assets").document()
            val movRef = userRoot(uid).collection("ledgerMovements").document()
            opPath = assetRef.path

            val assetPayload = mapOf(
                "assetCode" to cleanCode,
                "name" to cleanName,
                "category" to category.name,
                "assetType" to assetType.name,
                "serialNumber" to cleanSerial,
                "specifications" to cleanSpecs,
                "accessoriesIncluded" to cleanAcc,
                "totalQty" to quantity,
                "storekeeperQty" to quantity,
                "edpInchargeQty" to 0L,
                "distributedQty" to 0L,
                "condemnedQty" to 0L,
                "condition" to condition.name,
                "voucherNo" to cleanVoucher,
                "remarks" to cleanRemarks,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val movementPayload = mapOf(
                "assetId" to assetRef.id,
                "assetCode" to cleanCode,
                "assetName" to cleanName,
                "movementType" to MovementType.STORE_RECEIPT.name,
                "fromCustodian" to "Procurement / Central Supply",
                "toCustodian" to "Storekeeper",
                "sectionName" to "Storekeeper Account",
                "quantity" to quantity,
                "voucherNo" to cleanVoucher,
                "accessoriesNote" to cleanAcc,
                "acknowledgementStatus" to AckStatus.COMPLETED.name,
                "remarks" to cleanRemarks.ifBlank { "Registered in Storekeeper master ledger" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(assetRef, assetPayload)
            batch.set(movRef, movementPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun updateStoreAssetDetails(
        asset: AssetItem,
        name: String,
        serialNumber: String,
        specifications: String,
        accessoriesIncluded: String,
        condition: AssetCondition,
        additionalStoreQty: Long,
        remarks: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets/${asset.id}"
        return try {
            val uid = requireUserId()
            require(asset.id.isNotBlank()) { "Asset ID cannot be blank." }
            val cleanName = name.trim().take(80)
            require(cleanName.length in 2..80) { "Item name must be 2 to 80 characters." }
            require(additionalStoreQty >= 0L) { "Additional store stock cannot be negative." }

            val newTotal = asset.totalQty + additionalStoreQty
            val newStoreQty = asset.storekeeperQty + additionalStoreQty
            require(newTotal in 1L..100000L) { "Total quantity exceeds allowed range." }

            val docRef = userRoot(uid).collection("assets").document(asset.id)
            opPath = docRef.path

            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "name" to cleanName,
                    "serialNumber" to serialNumber.trim().take(64),
                    "specifications" to specifications.trim().take(200),
                    "accessoriesIncluded" to accessoriesIncluded.trim().take(200),
                    "condition" to condition.name,
                    "totalQty" to newTotal,
                    "storekeeperQty" to newStoreQty,
                    "remarks" to remarks.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (additionalStoreQty > 0L) {
                val movRef = userRoot(uid).collection("ledgerMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "assetId" to asset.id,
                        "assetCode" to asset.assetCode,
                        "assetName" to cleanName,
                        "movementType" to MovementType.STORE_RECEIPT.name,
                        "fromCustodian" to "Procurement / Central Supply",
                        "toCustodian" to "Storekeeper",
                        "sectionName" to "Storekeeper Account",
                        "quantity" to additionalStoreQty,
                        "voucherNo" to "RV-ADD-${System.currentTimeMillis() % 10000}",
                        "accessoriesNote" to accessoriesIncluded.trim().take(200),
                        "acknowledgementStatus" to AckStatus.COMPLETED.name,
                        "remarks" to "Stock replenished in Storekeeper account",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun issueToEdp(
        asset: AssetItem,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets/${asset.id}"
        return try {
            val uid = requireUserId()
            require(asset.id.isNotBlank()) { "Asset ID cannot be blank." }
            require(quantity in 1L..asset.storekeeperQty) {
                "Issue quantity must be between 1 and Storekeeper holding (${asset.storekeeperQty})."
            }
            val cleanVoucher = voucherNo.trim().ifBlank { "IV-EDP-${System.currentTimeMillis() % 10000}" }.take(40)
            val assetRef = userRoot(uid).collection("assets").document(asset.id)
            val movRef = userRoot(uid).collection("ledgerMovements").document()
            opPath = assetRef.path

            val batch = db.batch()
            batch.update(
                assetRef,
                mapOf(
                    "storekeeperQty" to (asset.storekeeperQty - quantity),
                    "edpInchargeQty" to (asset.edpInchargeQty + quantity),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                movRef,
                mapOf(
                    "assetId" to asset.id,
                    "assetCode" to asset.assetCode,
                    "assetName" to asset.name,
                    "movementType" to MovementType.ISSUE_TO_EDP.name,
                    "fromCustodian" to "Storekeeper",
                    "toCustodian" to "Incharge EDP",
                    "sectionName" to "EDP Cell",
                    "quantity" to quantity,
                    "voucherNo" to cleanVoucher,
                    "accessoriesNote" to accessoriesNote.trim().ifBlank { asset.accessoriesIncluded }.take(200),
                    "acknowledgementStatus" to AckStatus.PENDING_ACK.name,
                    "remarks" to remarks.trim().ifBlank { "Issued by Storekeeper to Incharge EDP" }.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeEdpReceipt(movement: LedgerMovement, remarks: String): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/ledgerMovements/${movement.id}"
        return try {
            val uid = requireUserId()
            require(movement.id.isNotBlank()) { "Movement ID cannot be blank." }
            require(movement.ackStatusEnum != AckStatus.COMPLETED) { "Movement is already completed." }

            val docRef = userRoot(uid).collection("ledgerMovements").document(movement.id)
            opPath = docRef.path
            docRef.update(
                mapOf(
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to remarks.trim().ifBlank { "Received & verified by Incharge EDP" }.take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun distributeToSection(
        asset: AssetItem,
        sectionName: String,
        quantity: Long,
        voucherNo: String,
        accessoriesNote: String,
        remarks: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets/${asset.id}"
        return try {
            val uid = requireUserId()
            require(asset.id.isNotBlank()) { "Asset ID cannot be blank." }
            val cleanSection = sectionName.trim().take(60)
            require(cleanSection.length in 2..60) { "Target section name is required." }
            require(quantity in 1L..asset.edpInchargeQty) {
                "Distribution qty must be between 1 and EDP holding (${asset.edpInchargeQty})."
            }

            val cleanVoucher = voucherNo.trim().ifBlank { "EDP-SEC-${System.currentTimeMillis() % 10000}" }.take(40)
            val assetRef = userRoot(uid).collection("assets").document(asset.id)
            val movRef = userRoot(uid).collection("ledgerMovements").document()
            opPath = assetRef.path

            val batch = db.batch()
            batch.update(
                assetRef,
                mapOf(
                    "edpInchargeQty" to (asset.edpInchargeQty - quantity),
                    "distributedQty" to (asset.distributedQty + quantity),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                movRef,
                mapOf(
                    "assetId" to asset.id,
                    "assetCode" to asset.assetCode,
                    "assetName" to asset.name,
                    "movementType" to MovementType.DISTRIBUTE_TO_SECTION.name,
                    "fromCustodian" to "Incharge EDP",
                    "toCustodian" to cleanSection,
                    "sectionName" to cleanSection,
                    "quantity" to quantity,
                    "voucherNo" to cleanVoucher,
                    "accessoriesNote" to accessoriesNote.trim().ifBlank { asset.accessoriesIncluded }.take(200),
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to remarks.trim().ifBlank { "Distributed by Incharge EDP to $cleanSection" }.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun returnFromSectionToEdp(
        asset: AssetItem,
        fromSection: String,
        quantity: Long,
        remarks: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets/${asset.id}"
        return try {
            val uid = requireUserId()
            require(asset.id.isNotBlank()) { "Asset ID cannot be blank." }
            val cleanSection = fromSection.trim().ifBlank { "Assigned Section" }.take(60)
            require(quantity in 1L..asset.distributedQty) {
                "Return qty must be between 1 and distributed holding (${asset.distributedQty})."
            }

            val assetRef = userRoot(uid).collection("assets").document(asset.id)
            val movRef = userRoot(uid).collection("ledgerMovements").document()
            opPath = assetRef.path

            val batch = db.batch()
            batch.update(
                assetRef,
                mapOf(
                    "distributedQty" to (asset.distributedQty - quantity),
                    "edpInchargeQty" to (asset.edpInchargeQty + quantity),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                movRef,
                mapOf(
                    "assetId" to asset.id,
                    "assetCode" to asset.assetCode,
                    "assetName" to asset.name,
                    "movementType" to MovementType.RETURN_TO_EDP.name,
                    "fromCustodian" to cleanSection,
                    "toCustodian" to "Incharge EDP",
                    "sectionName" to cleanSection,
                    "quantity" to quantity,
                    "voucherNo" to "RET-${System.currentTimeMillis() % 10000}",
                    "accessoriesNote" to asset.accessoriesIncluded.take(200),
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to remarks.trim().ifBlank { "Returned from $cleanSection to Incharge EDP" }.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun submitToCondemnationBoard(
        asset: AssetItem,
        sourceCustodian: String,
        quantity: Long,
        reportedBy: CustodianRole,
        reason: String,
        boardRefNo: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/condemnations"
        return try {
            val uid = requireUserId()
            require(asset.id.isNotBlank()) { "Asset ID cannot be blank." }
            val cleanReason = reason.trim().take(240)
            require(cleanReason.length in 2..240) { "Please provide condemnation reason (2-240 chars)." }

            val newStoreQty: Long
            val newEdpQty: Long
            val newDistQty: Long
            when (sourceCustodian) {
                "Storekeeper" -> {
                    require(quantity in 1L..asset.storekeeperQty) {
                        "Quantity exceeds Storekeeper holding (${asset.storekeeperQty})."
                    }
                    newStoreQty = asset.storekeeperQty - quantity
                    newEdpQty = asset.edpInchargeQty
                    newDistQty = asset.distributedQty
                }
                "Incharge EDP" -> {
                    require(quantity in 1L..asset.edpInchargeQty) {
                        "Quantity exceeds EDP holding (${asset.edpInchargeQty})."
                    }
                    newStoreQty = asset.storekeeperQty
                    newEdpQty = asset.edpInchargeQty - quantity
                    newDistQty = asset.distributedQty
                }
                else -> {
                    require(quantity in 1L..asset.distributedQty) {
                        "Quantity exceeds Section distributed holding (${asset.distributedQty})."
                    }
                    newStoreQty = asset.storekeeperQty
                    newEdpQty = asset.edpInchargeQty
                    newDistQty = asset.distributedQty - quantity
                }
            }

            val newCondemnedQty = asset.condemnedQty + quantity
            val newCondition = if (newCondemnedQty == asset.totalQty) {
                AssetCondition.CONDEMNED.name
            } else {
                AssetCondition.UNSERVICEABLE.name
            }

            val assetRef = userRoot(uid).collection("assets").document(asset.id)
            val condRef = userRoot(uid).collection("condemnations").document()
            val movRef = userRoot(uid).collection("ledgerMovements").document()
            opPath = condRef.path

            val cleanRefNo = boardRefNo.trim().ifBlank { "CB-${System.currentTimeMillis() % 10000}" }.take(40)

            val batch = db.batch()
            batch.update(
                assetRef,
                mapOf(
                    "storekeeperQty" to newStoreQty,
                    "edpInchargeQty" to newEdpQty,
                    "distributedQty" to newDistQty,
                    "condemnedQty" to newCondemnedQty,
                    "condition" to newCondition,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                condRef,
                mapOf(
                    "assetId" to asset.id,
                    "assetCode" to asset.assetCode,
                    "assetName" to asset.name,
                    "category" to asset.category,
                    "quantity" to quantity,
                    "reportedBy" to reportedBy.name,
                    "reason" to cleanReason,
                    "boardRefNo" to cleanRefNo,
                    "boardStatus" to BoardStatus.PROPOSED.name,
                    "boardRemarks" to "Submitted to Condemnation Board for inspection",
                    "replacementDemanded" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                movRef,
                mapOf(
                    "assetId" to asset.id,
                    "assetCode" to asset.assetCode,
                    "assetName" to asset.name,
                    "movementType" to MovementType.SEND_TO_CONDEMNATION.name,
                    "fromCustodian" to sourceCustodian.take(60),
                    "toCustodian" to "Condemnation Board",
                    "sectionName" to "Condemnation Board",
                    "quantity" to quantity,
                    "voucherNo" to cleanRefNo,
                    "accessoriesNote" to asset.accessoriesIncluded.take(200),
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun updateCondemnationBoard(
        record: CondemnationRecord,
        asset: AssetItem?,
        newStatus: BoardStatus,
        boardRefNo: String,
        boardRemarks: String,
        replacementDemanded: Boolean
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/condemnations/${record.id}"
        return try {
            val uid = requireUserId()
            require(record.id.isNotBlank()) { "Condemnation ID cannot be blank." }
            require(record.boardStatusEnum != BoardStatus.DISPOSED) {
                "Disposed records are locked in the ledger."
            }

            val condRef = userRoot(uid).collection("condemnations").document(record.id)
            opPath = condRef.path

            val batch = db.batch()
            batch.update(
                condRef,
                mapOf(
                    "boardRefNo" to boardRefNo.trim().take(40),
                    "boardStatus" to newStatus.name,
                    "boardRemarks" to boardRemarks.trim().take(240),
                    "replacementDemanded" to replacementDemanded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // If Condemnation Board retains/repairs the equipment and it wasn't already retained, return qty to Storekeeper
            if (newStatus == BoardStatus.RETAINED &&
                record.boardStatusEnum != BoardStatus.RETAINED &&
                asset != null &&
                asset.condemnedQty >= record.quantity
            ) {
                val assetRef = userRoot(uid).collection("assets").document(asset.id)
                val updatedCondemned = asset.condemnedQty - record.quantity
                val updatedStore = asset.storekeeperQty + record.quantity
                batch.update(
                    assetRef,
                    mapOf(
                        "storekeeperQty" to updatedStore,
                        "condemnedQty" to updatedCondemned,
                        "condition" to AssetCondition.SERVICEABLE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, opPath)
            Result.failure(e)
        }
    }

    suspend fun saveAuthorisationRecord(
        existingId: String?,
        category: AssetCategory,
        itemTitle: String,
        sectionName: String,
        authorisedQty: Long,
        demandQty: Long,
        demandStatus: DemandStatus,
        demandRefNo: String,
        justification: String
    ): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/authorisations"
        return try {
            val uid = requireUserId()
            val cleanTitle = itemTitle.trim().take(80)
            val cleanSection = sectionName.trim().take(60)
            require(cleanTitle.length in 2..80) { "Item title must be 2 to 80 characters." }
            require(cleanSection.length in 2..60) { "Section name must be 2 to 60 characters." }
            require(authorisedQty in 0L..100000L) { "Authorised quantity must be 0 to 100,000." }
            require(demandQty in 0L..100000L) { "Demand quantity must be 0 to 100,000." }

            val col = userRoot(uid).collection("authorisations")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                opPath = docRef.path
                docRef.set(
                    mapOf(
                        "category" to category.name,
                        "itemTitle" to cleanTitle,
                        "sectionName" to cleanSection,
                        "authorisedQty" to authorisedQty,
                        "demandQty" to demandQty,
                        "demandStatus" to demandStatus.name,
                        "demandRefNo" to demandRefNo.trim().take(40),
                        "justification" to justification.trim().take(240),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(existingId)
                opPath = docRef.path
                docRef.update(
                    mapOf(
                        "category" to category.name,
                        "itemTitle" to cleanTitle,
                        "sectionName" to cleanSection,
                        "authorisedQty" to authorisedQty,
                        "demandQty" to demandQty,
                        "demandStatus" to demandStatus.name,
                        "demandRefNo" to demandRefNo.trim().take(40),
                        "justification" to justification.trim().take(240),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, opPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAuthorisationRecord(authId: String): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/authorisations/$authId"
        return try {
            val uid = requireUserId()
            require(authId.isNotBlank()) { "Authorisation ID cannot be blank." }
            val docRef = userRoot(uid).collection("authorisations").document(authId)
            opPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, opPath)
            Result.failure(e)
        }
    }

    suspend fun seedSampleLedger(): Result<Unit> {
        var opPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/assets"
        return try {
            val uid = requireUserId()
            val root = userRoot(uid)
            val batch = db.batch()

            val pcRef = root.collection("assets").document()
            val monRef = root.collection("assets").document()
            val prnRef = root.collection("assets").document()
            val upsRef = root.collection("assets").document()
            val accRef = root.collection("assets").document()

            batch.set(
                pcRef,
                mapOf(
                    "assetCode" to "CMP-WS-101",
                    "name" to "HP ProDesk 400 G9 Desktop",
                    "category" to AssetCategory.COMPUTER.name,
                    "assetType" to AssetType.MAIN_SYSTEM.name,
                    "serialNumber" to "SN-HP400-8812",
                    "specifications" to "Intel Core i7 13th Gen, 16GB DDR4, 512GB NVMe SSD",
                    "accessoriesIncluded" to "Power Cord, USB Keyboard, Optical Mouse, DP Cable",
                    "totalQty" to 12L,
                    "storekeeperQty" to 4L,
                    "edpInchargeQty" to 3L,
                    "distributedQty" to 4L,
                    "condemnedQty" to 1L,
                    "condition" to AssetCondition.SERVICEABLE.name,
                    "voucherNo" to "RV-2026-014",
                    "remarks" to "Primary workstation batch; 1 unit proposed for Condemnation Board",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                monRef,
                mapOf(
                    "assetCode" to "MON-IPS-204",
                    "name" to "Dell 24\" UltraSharp IPS Monitor",
                    "category" to AssetCategory.MONITOR.name,
                    "assetType" to AssetType.PERIPHERAL.name,
                    "serialNumber" to "SN-DL24-4410",
                    "specifications" to "24-inch FHD IPS, HDMI/DP/VGA, Height Adjustable",
                    "accessoriesIncluded" to "Stand, Power Cable, HDMI Cable, DisplayPort Cable",
                    "totalQty" to 14L,
                    "storekeeperQty" to 6L,
                    "edpInchargeQty" to 4L,
                    "distributedQty" to 4L,
                    "condemnedQty" to 0L,
                    "condition" to AssetCondition.SERVICEABLE.name,
                    "voucherNo" to "RV-2026-015",
                    "remarks" to "All display cables verified in Storekeeper custody",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                prnRef,
                mapOf(
                    "assetCode" to "PRN-LJ-302",
                    "name" to "HP LaserJet Pro MFP M428fdn",
                    "category" to AssetCategory.PRINTER.name,
                    "assetType" to AssetType.PERIPHERAL.name,
                    "serialNumber" to "SN-LJ428-3309",
                    "specifications" to "Duplex Monochrome Laser, LAN, ADF Scanner",
                    "accessoriesIncluded" to "Power Cord, USB B-Type Cable, Starter Toner 59A",
                    "totalQty" to 4L,
                    "storekeeperQty" to 1L,
                    "edpInchargeQty" to 1L,
                    "distributedQty" to 2L,
                    "condemnedQty" to 0L,
                    "condition" to AssetCondition.SERVICEABLE.name,
                    "voucherNo" to "RV-2026-018",
                    "remarks" to "2 printers placed in Accounts and Admin sections",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                upsRef,
                mapOf(
                    "assetCode" to "UPS-1KVA-405",
                    "name" to "APC Back-UPS 1100VA Line Interactive",
                    "category" to AssetCategory.UPS.name,
                    "assetType" to AssetType.PERIPHERAL.name,
                    "serialNumber" to "SN-APC11-7721",
                    "specifications" to "1100VA / 660W, 4 Battery Backup Outlets, AVR",
                    "accessoriesIncluded" to "Input Power Lead, User Manual, Warranty Card",
                    "totalQty" to 10L,
                    "storekeeperQty" to 4L,
                    "edpInchargeQty" to 2L,
                    "distributedQty" to 4L,
                    "condemnedQty" to 0L,
                    "condition" to AssetCondition.SERVICEABLE.name,
                    "voucherNo" to "RV-2026-021",
                    "remarks" to "Backup power units for EDP and Accounts",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                accRef,
                mapOf(
                    "assetCode" to "ACC-KBM-512",
                    "name" to "Logitech MK235 Wireless Keyboard & Mouse Kit",
                    "category" to AssetCategory.ACCESSORY.name,
                    "assetType" to AssetType.ACCESSORY.name,
                    "serialNumber" to "BATCH-LOG-26A",
                    "specifications" to "2.4GHz Nano USB Receiver, Spill-resistant, AAA/AA",
                    "accessoriesIncluded" to "USB Nano Receiver, 2x AAA + 1x AA Alkaline Cells",
                    "totalQty" to 25L,
                    "storekeeperQty" to 15L,
                    "edpInchargeQty" to 5L,
                    "distributedQty" to 5L,
                    "condemnedQty" to 0L,
                    "condition" to AssetCondition.SERVICEABLE.name,
                    "voucherNo" to "RV-2026-024",
                    "remarks" to "Accessory spares controlled by Storekeeper",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Movements: Pending EDP Ack + Completed Distributions
            batch.set(
                root.collection("ledgerMovements").document(),
                mapOf(
                    "assetId" to pcRef.id,
                    "assetCode" to "CMP-WS-101",
                    "assetName" to "HP ProDesk 400 G9 Desktop",
                    "movementType" to MovementType.ISSUE_TO_EDP.name,
                    "fromCustodian" to "Storekeeper",
                    "toCustodian" to "Incharge EDP",
                    "sectionName" to "EDP Cell",
                    "quantity" to 3L,
                    "voucherNo" to "IV-EDP-104",
                    "accessoriesNote" to "3x Power Cords, 3x Keyboards, 3x Mice, 3x DP Cables",
                    "acknowledgementStatus" to AckStatus.PENDING_ACK.name,
                    "remarks" to "Awaiting Incharge EDP receipt acknowledgement",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                root.collection("ledgerMovements").document(),
                mapOf(
                    "assetId" to pcRef.id,
                    "assetCode" to "CMP-WS-101",
                    "assetName" to "HP ProDesk 400 G9 Desktop",
                    "movementType" to MovementType.DISTRIBUTE_TO_SECTION.name,
                    "fromCustodian" to "Incharge EDP",
                    "toCustodian" to "Accounts Section",
                    "sectionName" to "Accounts Section",
                    "quantity" to 4L,
                    "voucherNo" to "EDP-SEC-088",
                    "accessoriesNote" to "4x Full Desktop Peripheral Sets",
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to "Installed at Accounts Billing Desks 1-4",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                root.collection("ledgerMovements").document(),
                mapOf(
                    "assetId" to prnRef.id,
                    "assetCode" to "PRN-LJ-302",
                    "assetName" to "HP LaserJet Pro MFP M428fdn",
                    "movementType" to MovementType.DISTRIBUTE_TO_SECTION.name,
                    "fromCustodian" to "Incharge EDP",
                    "toCustodian" to "Admin Section",
                    "sectionName" to "Admin Section",
                    "quantity" to 2L,
                    "voucherNo" to "EDP-SEC-091",
                    "accessoriesNote" to "2x Power Cords, 2x Toner 59A",
                    "acknowledgementStatus" to AckStatus.COMPLETED.name,
                    "remarks" to "Configured on Admin network VLAN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Authorisation vs Holding records
            batch.set(
                root.collection("authorisations").document(),
                mapOf(
                    "category" to AssetCategory.COMPUTER.name,
                    "itemTitle" to "Desktop Workstations (All Sections)",
                    "sectionName" to "All Sections",
                    "authorisedQty" to 15L,
                    "demandQty" to 4L,
                    "demandStatus" to DemandStatus.DEMAND_REQUIRED.name,
                    "demandRefNo" to "DEM-2026-011",
                    "justification" to "3 new desks in Operations + 1 unit condemned BER",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                root.collection("authorisations").document(),
                mapOf(
                    "category" to AssetCategory.PRINTER.name,
                    "itemTitle" to "Multifunction Laser Printers",
                    "sectionName" to "All Sections",
                    "authorisedQty" to 6L,
                    "demandQty" to 2L,
                    "demandStatus" to DemandStatus.DEMAND_RAISED.name,
                    "demandRefNo" to "DEM-2026-012",
                    "justification" to "Required for HR and Records & Registry",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                root.collection("authorisations").document(),
                mapOf(
                    "category" to AssetCategory.UPS.name,
                    "itemTitle" to "1100VA Line-Interactive UPS",
                    "sectionName" to "All Sections",
                    "authorisedQty" to 10L,
                    "demandQty" to 0L,
                    "demandStatus" to DemandStatus.BALANCED.name,
                    "demandRefNo" to "",
                    "justification" to "Meets current section authorisation",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Condemnation Board record
            batch.set(
                root.collection("condemnations").document(),
                mapOf(
                    "assetId" to pcRef.id,
                    "assetCode" to "CMP-WS-101",
                    "assetName" to "HP ProDesk 400 G9 Desktop",
                    "category" to AssetCategory.COMPUTER.name,
                    "quantity" to 1L,
                    "reportedBy" to CustodianRole.INCHARGE_EDP.name,
                    "reason" to "Power surge damaged system board & PSU — Beyond Economical Repair",
                    "boardRefNo" to "CB-2026-007",
                    "boardStatus" to BoardStatus.BOARD_REVIEW.name,
                    "boardRemarks" to "Scheduled for quarterly Condemnation Board inspection",
                    "replacementDemanded" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, opPath)
            Result.failure(e)
        }
    }
}
