package com.example.game.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.game.core.BiomeRegistry
import com.example.game.core.SaveSnapshot

data class ExternalBackupUiState(
    val folderUri: String? = null,
    val folderLabel: String = "",
    val autoMirror: Boolean = true,
    val lastSyncedAtMs: Long = 0L,
    val remoteBackupSummary: BackupSummary? = null,
    val availableBackups: List<BackupSummary> = emptyList(),
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
) {
    val isLinked: Boolean get() = !folderUri.isNullOrBlank()
    val hasBackupFile: Boolean get() = remoteBackupSummary != null || availableBackups.isNotEmpty()
}

/**
 * Manages zero-permission external folder backups using Android's Storage Access Framework (SAF).
 * Each world slot is written to its own isolated `.vcraft` file so saving one world never overwrites
 * another slot's external backup, and all backups survive app uninstall and reinstall.
 */
class ExternalBackupManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "voidcraft_external_backup"
        private const val KEY_TREE_URI = "tree_uri"
        private const val KEY_FOLDER_LABEL = "folder_label"
        private const val KEY_AUTO_MIRROR = "auto_mirror"
        private const val KEY_LAST_SYNCED_AT = "last_synced_at"
        private const val KEY_USED_WORLD_NAMES = "used_world_names"
        internal const val BACKUP_MIME_TYPE = "application/vnd.voidcraft.save"

        internal fun isCandidateBackupFileName(displayName: String?, mimeType: String?): Boolean {
            if (displayName.isNullOrBlank()) return false
            if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) return false
            val lower = displayName.lowercase()
            return lower == WorldBackupCodec.BACKUP_FILE_NAME ||
                lower.startsWith("voidcraft_save") ||
                lower.startsWith("voidcraft_") ||
                lower.endsWith(".vcraft") ||
                lower.endsWith(".vcraft.bin")
        }

        private fun isSameSlotFileName(displayName: String, targetFileName: String): Boolean {
            if (displayName == targetFileName) return true
            val basePrefix = targetFileName.removeSuffix(".vcraft")
            return if (basePrefix == "voidcraft_save") {
                displayName.startsWith("voidcraft_save")
            } else {
                displayName.startsWith("$basePrefix.") || displayName.startsWith("$basePrefix (")
            }
        }
    }

    private data class CandidateDoc(
        val uri: Uri,
        val displayName: String,
        val lastModifiedMs: Long,
    )

    private data class DecodedCandidate(
        val uri: Uri,
        val displayName: String,
        val lastModifiedMs: Long,
        val decoded: DecodedWorldBackup,
    )

    fun initialState(): ExternalBackupUiState {
        val uriStr = prefs.getString(KEY_TREE_URI, null)
        val label = prefs.getString(KEY_FOLDER_LABEL, "") ?: ""
        val autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true)
        val lastSynced = prefs.getLong(KEY_LAST_SYNCED_AT, 0L)
        return ExternalBackupUiState(
            folderUri = uriStr,
            folderLabel = label,
            autoMirror = autoMirror,
            lastSyncedAtMs = lastSynced,
        )
    }

    fun getUsedWorldNames(): Set<String> =
        HashSet(prefs.getStringSet(KEY_USED_WORLD_NAMES, emptySet()) ?: emptySet())

    fun recordUsedWorldName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        val updated = getUsedWorldNames().toMutableSet()
        if (updated.add(cleaned)) {
            prefs.edit { putStringSet(KEY_USED_WORLD_NAMES, updated) }
        }
    }

    fun shouldAutoMirror(): Boolean =
        !prefs.getString(KEY_TREE_URI, null).isNullOrBlank() &&
            prefs.getBoolean(KEY_AUTO_MIRROR, true)

    fun linkFolder(uri: Uri, activeSlotId: String? = null): ExternalBackupUiState {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { appContext.contentResolver.takePersistableUriPermission(uri, flags) }

        val label = resolveFolderLabel(uri)
        prefs.edit {
            putString(KEY_TREE_URI, uri.toString())
            putString(KEY_FOLDER_LABEL, label)
        }
        val all = inspectAllBackupsInTree(uri)
        val primary = pickSummaryForSlot(all, activeSlotId)
        val status = when {
            all.size > 1 -> "Linked \"$label\" — ${all.size} world backups found"
            primary != null -> "Linked \"$label\" — \"${primary.worldName}\" found (${primary.blocksMined} breaks)"
            else -> "Linked \"$label\" — ready for external backups"
        }
        return currentState(
            remoteSummary = primary,
            availableBackups = all,
            statusMessage = status,
        )
    }

    fun unlinkFolder(): ExternalBackupUiState {
        val oldUri = prefs.getString(KEY_TREE_URI, null)
        if (!oldUri.isNullOrBlank()) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { appContext.contentResolver.releasePersistableUriPermission(oldUri.toUri(), flags) }
        }
        prefs.edit {
            remove(KEY_TREE_URI)
            remove(KEY_FOLDER_LABEL)
            putLong(KEY_LAST_SYNCED_AT, 0L)
        }
        return ExternalBackupUiState(
            folderUri = null,
            folderLabel = "",
            autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true),
            lastSyncedAtMs = 0L,
            remoteBackupSummary = null,
            availableBackups = emptyList(),
            statusMessage = "External backup folder unlinked",
        )
    }

    fun setAutoMirror(enabled: Boolean, activeSlotId: String? = null): ExternalBackupUiState {
        prefs.edit { putBoolean(KEY_AUTO_MIRROR, enabled) }
        return refreshState(activeSlotId = activeSlotId, statusMessage = null)
    }

    fun refreshState(
        activeSlotId: String? = null,
        statusMessage: String? = null,
    ): ExternalBackupUiState {
        val uriStr = prefs.getString(KEY_TREE_URI, null)
        val all = uriStr?.let { runCatching { inspectAllBackupsInTree(it.toUri()) }.getOrNull() } ?: emptyList()
        val primary = pickSummaryForSlot(all, activeSlotId)
        return currentState(
            remoteSummary = primary,
            availableBackups = all,
            statusMessage = statusMessage,
        )
    }

    fun currentState(
        remoteSummary: BackupSummary? = null,
        availableBackups: List<BackupSummary> = emptyList(),
        statusMessage: String? = null,
        isBusy: Boolean = false,
    ): ExternalBackupUiState = ExternalBackupUiState(
        folderUri = prefs.getString(KEY_TREE_URI, null),
        folderLabel = prefs.getString(KEY_FOLDER_LABEL, "") ?: "",
        autoMirror = prefs.getBoolean(KEY_AUTO_MIRROR, true),
        lastSyncedAtMs = prefs.getLong(KEY_LAST_SYNCED_AT, 0L),
        remoteBackupSummary = remoteSummary,
        availableBackups = availableBackups,
        statusMessage = statusMessage,
        isBusy = isBusy,
    )

    fun writeBackup(snapshot: SaveSnapshot): Result<BackupSummary> = runCatching {
        val treeUri = prefs.getString(KEY_TREE_URI, null)?.toUri()
            ?: error("No external folder selected")
        val resolver = appContext.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val now = System.currentTimeMillis()
        val encoded = WorldBackupCodec.encode(snapshot, savedAtMs = now)
        val targetFileName = WorldBackupCodec.backupFileNameForSlot(snapshot.meta.slotId)

        val candidates = listDirectBackupCandidates(treeUri, treeDocId)
        val sameSlotCandidates = candidates.filter { isSameSlotFileName(it.displayName, targetFileName) }
        val exactExisting = sameSlotCandidates.firstOrNull { it.displayName == targetFileName }
        val staleSameSlotDuplicates = sameSlotCandidates.filter { it.displayName != targetFileName }

        val targetUri = if (exactExisting != null) {
            val wroteTruncated = runCatching {
                resolver.openOutputStream(exactExisting.uri, "wt")?.use { stream ->
                    stream.write(encoded)
                    stream.flush()
                    true
                } ?: false
            }.getOrDefault(false)

            if (wroteTruncated) {
                exactExisting.uri
            } else {
                runCatching { DocumentsContract.deleteDocument(resolver, exactExisting.uri) }
                createAndWriteNewBackup(resolver, parentDocUri, targetFileName, encoded)
            }
        } else {
            createAndWriteNewBackup(resolver, parentDocUri, targetFileName, encoded)
        }

        // Only remove stale duplicates of THIS slotId; never touch other slots' files.
        for (old in staleSameSlotDuplicates) {
            if (old.uri != targetUri) {
                runCatching { DocumentsContract.deleteDocument(resolver, old.uri) }
            }
        }

        prefs.edit { putLong(KEY_LAST_SYNCED_AT, now) }
        BackupSummary(
            worldMode = snapshot.meta.worldMode,
            blocksMined = snapshot.meta.blocksMined,
            phaseIndex = snapshot.meta.phaseIndex,
            discoveredBiomeCount = BiomeRegistry.discoveredCount(snapshot.meta.discoveredBiomesMask),
            savedAtMs = now,
            slotId = snapshot.meta.slotId,
            worldName = snapshot.meta.worldName,
        )
    }

    private fun createAndWriteNewBackup(
        resolver: android.content.ContentResolver,
        parentDocUri: Uri,
        fileName: String,
        encoded: ByteArray,
    ): Uri {
        val created = DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            BACKUP_MIME_TYPE,
            fileName,
        ) ?: DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            "application/octet-stream",
            fileName,
        ) ?: error("Unable to create backup file in selected folder")

        resolver.openOutputStream(created, "w")?.use { stream ->
            stream.write(encoded)
            stream.flush()
        } ?: error("Unable to open backup output stream")
        return created
    }

    fun readBackup(targetSlotId: String? = null): Result<DecodedWorldBackup> = runCatching {
        val treeUri = prefs.getString(KEY_TREE_URI, null)?.toUri()
            ?: error("No external folder selected")
        val all = listAllBackupsInTree(treeUri)
        val match = if (targetSlotId != null) {
            all.firstOrNull { it.decoded.summary.slotId == targetSlotId }
                ?: error("Backup for slot \"$targetSlotId\" not found in selected folder")
        } else {
            all.firstOrNull()
                ?: error("No ${WorldBackupCodec.BACKUP_FILE_NAME} found in selected folder")
        }
        match.decoded
    }

    fun readAllBackups(): Result<List<DecodedWorldBackup>> = runCatching {
        val treeUri = prefs.getString(KEY_TREE_URI, null)?.toUri()
            ?: error("No external folder selected")
        listAllBackupsInTree(treeUri).map { it.decoded }
    }

    private fun inspectAllBackupsInTree(treeUri: Uri): List<BackupSummary> =
        runCatching { listAllBackupsInTree(treeUri).map { it.decoded.summary } }.getOrDefault(emptyList())

    private fun pickSummaryForSlot(all: List<BackupSummary>, activeSlotId: String?): BackupSummary? {
        if (all.isEmpty()) return null
        if (!activeSlotId.isNullOrBlank()) {
            all.firstOrNull { it.slotId == activeSlotId }?.let { return it }
        }
        return all.first()
    }

    private fun listAllBackupsInTree(treeUri: Uri): List<DecodedCandidate> {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val allCandidates = ArrayList<CandidateDoc>()
        allCandidates.addAll(listDirectBackupCandidates(treeUri, treeDocId))

        val subDirs = listImmediateSubfolders(treeUri, treeDocId)
            .sortedByDescending { (_, name) ->
                val lower = name.lowercase()
                when {
                    lower.contains("voidcraft") -> 2
                    lower.contains("save") || lower.contains("backup") -> 1
                    else -> 0
                }
            }
            .take(12)
        for ((subDocId, _) in subDirs) {
            allCandidates.addAll(listDirectBackupCandidates(treeUri, subDocId))
        }

        if (allCandidates.isEmpty()) return emptyList()

        val bySlotId = LinkedHashMap<String, DecodedCandidate>()
        val sortedDocs = allCandidates.sortedWith(
            compareByDescending<CandidateDoc> { it.lastModifiedMs }
                .thenByDescending { it.displayName.endsWith(".vcraft") },
        )
        for (doc in sortedDocs) {
            val bytes = runCatching {
                appContext.contentResolver.openInputStream(doc.uri)?.use { it.readBytes() }
            }.getOrNull() ?: continue
            val decoded = runCatching { WorldBackupCodec.decode(bytes) }.getOrNull() ?: continue
            val candidate = DecodedCandidate(doc.uri, doc.displayName, doc.lastModifiedMs, decoded)
            val key = decoded.summary.slotId
            val existing = bySlotId[key]
            if (existing == null ||
                candidate.decoded.summary.savedAtMs > existing.decoded.summary.savedAtMs ||
                (candidate.decoded.summary.savedAtMs == existing.decoded.summary.savedAtMs &&
                    candidate.decoded.summary.blocksMined > existing.decoded.summary.blocksMined)
            ) {
                bySlotId[key] = candidate
            }
        }
        return bySlotId.values.sortedWith(
            compareByDescending<DecodedCandidate> { it.decoded.summary.savedAtMs }
                .thenByDescending { it.decoded.summary.blocksMined },
        )
    }

    private fun listDirectBackupCandidates(treeUri: Uri, parentDocId: String): List<CandidateDoc> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val result = ArrayList<CandidateDoc>()
        runCatching {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (idIdx < 0 || nameIdx < 0) return emptyList()
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx) ?: continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (isCandidateBackupFileName(name, mime)) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val lastMod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        result.add(
                            CandidateDoc(
                                uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                                displayName = name,
                                lastModifiedMs = lastMod,
                            ),
                        )
                    }
                }
            }
        }
        return result
    }

    private fun listImmediateSubfolders(treeUri: Uri, parentDocId: String): List<Pair<String, String>> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val dirs = ArrayList<Pair<String, String>>()
        runCatching {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) return emptyList()
                while (cursor.moveToNext()) {
                    if (cursor.getString(mimeIdx) == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: ""
                        dirs.add(docId to name)
                    }
                }
            }
        }
        return dirs
    }

    private fun resolveFolderLabel(treeUri: Uri): String {
        runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            appContext.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val display = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (!display.isNullOrBlank()) return display
                }
            }
            val cleaned = treeDocId.substringAfter(':', treeDocId).trim('/')
            if (cleaned.isNotBlank()) return cleaned
        }
        return treeUri.lastPathSegment?.substringAfter(':', treeUri.lastPathSegment ?: "Saved Folder")
            ?.ifBlank { "Saved Folder" } ?: "Saved Folder"
    }
}
