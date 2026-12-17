package com.fitvault.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.CooldownRuleEntity
import com.fitvault.app.data.local.db.OutfitEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.db.WearLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RestoredWardrobeBundle(
    val items: List<ClothingItemEntity> = emptyList(),
    val profile: UserProfileEntity? = null,
    val outfits: List<OutfitEntity> = emptyList(),
    val wearLogs: List<WearLogEntity> = emptyList(),
    val cooldownRules: List<CooldownRuleEntity> = emptyList()
)

object WardrobeBackupHelper {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun exportAndShareZip(
        context: Context,
        items: List<ClothingItemEntity>,
        profile: UserProfileEntity? = null,
        outfits: List<OutfitEntity> = emptyList(),
        wearLogs: List<WearLogEntity> = emptyList(),
        cooldownRules: List<CooldownRuleEntity> = emptyList()
    ): File = withContext(Dispatchers.IO) {
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val outFile = File(backupDir, "crinkle_wardrobe_backup.zip")
        if (outFile.exists()) outFile.delete()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            zos.putNextEntry(ZipEntry("closet_items.json"))
            zos.write(json.encodeToString(items).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            if (profile != null) {
                zos.putNextEntry(ZipEntry("user_profile.json"))
                zos.write(json.encodeToString(profile).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            if (outfits.isNotEmpty()) {
                zos.putNextEntry(ZipEntry("outfits.json"))
                zos.write(json.encodeToString(outfits).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            if (wearLogs.isNotEmpty()) {
                zos.putNextEntry(ZipEntry("wear_logs.json"))
                zos.write(json.encodeToString(wearLogs).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            if (cooldownRules.isNotEmpty()) {
                zos.putNextEntry(ZipEntry("cooldown_rules.json"))
                zos.write(json.encodeToString(cooldownRules).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val addedNames = HashSet<String>()
            fun writeImageEntry(prefix: String, path: String?) {
                if (path.isNullOrBlank()) return
                val imgFile = File(path)
                if (!imgFile.exists() || !imgFile.isFile) return
                val entryName = "$prefix/${imgFile.name}"
                if (addedNames.add(entryName)) {
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(imgFile).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            items.forEach { item ->
                writeImageEntry("images", item.cutoutImagePath)
                writeImageEntry("images", item.originalImagePath)
            }
            profile?.fullBodyImagePaths?.forEach { p -> writeImageEntry("profile_images", p) }
            outfits.forEach { o -> writeImageEntry("tryon_images", o.tryOnImagePath) }
            wearLogs.forEach { w -> writeImageEntry("tryon_images", w.tryOnImagePath) }
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Crinkle Wardrobe Backup (${items.size} items)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Save or Share Crinkle Backup").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }

    suspend fun restoreFromZip(
        context: Context,
        zipUri: Uri,
        cutoutsDir: File,
        originalsDir: File
    ): List<ClothingItemEntity> {
        return restoreFullFromZip(
            context = context,
            zipUri = zipUri,
            cutoutsDir = cutoutsDir,
            originalsDir = originalsDir
        ).items
    }

    suspend fun restoreFullFromZip(
        context: Context,
        zipUri: Uri,
        cutoutsDir: File,
        originalsDir: File,
        profileDir: File? = null,
        tryOnDir: File? = null
    ): RestoredWardrobeBundle = withContext(Dispatchers.IO) {
        cutoutsDir.mkdirs()
        originalsDir.mkdirs()
        profileDir?.mkdirs()
        tryOnDir?.mkdirs()

        var itemsJson: String? = null
        var profileJson: String? = null
        var outfitsJson: String? = null
        var wearLogsJson: String? = null
        var cooldownRulesJson: String? = null

        val restoredWardrobe = HashMap<String, String>()
        val restoredProfileImgs = HashMap<String, String>()
        val restoredTryOnImgs = HashMap<String, String>()

        context.contentResolver.openInputStream(zipUri)?.use { rawIn ->
            ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        when {
                            entry.name == "closet_items.json" -> {
                                itemsJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            entry.name == "user_profile.json" -> {
                                profileJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            entry.name == "outfits.json" -> {
                                outfitsJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            entry.name == "wear_logs.json" -> {
                                wearLogsJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            entry.name == "cooldown_rules.json" -> {
                                cooldownRulesJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            entry.name.startsWith("images/") -> {
                                val fileName = File(entry.name).name
                                val targetDir = if (
                                    fileName.contains("cutout", ignoreCase = true) ||
                                    fileName.endsWith(".webp", ignoreCase = true) ||
                                    fileName.endsWith(".png", ignoreCase = true)
                                ) cutoutsDir else originalsDir
                                val dst = File(targetDir, fileName)
                                FileOutputStream(dst).use { out -> zis.copyTo(out) }
                                restoredWardrobe[fileName] = dst.absolutePath
                            }
                            entry.name.startsWith("profile_images/") && profileDir != null -> {
                                val fileName = File(entry.name).name
                                val dst = File(profileDir, fileName)
                                FileOutputStream(dst).use { out -> zis.copyTo(out) }
                                restoredProfileImgs[fileName] = dst.absolutePath
                            }
                            entry.name.startsWith("tryon_images/") && tryOnDir != null -> {
                                val fileName = File(entry.name).name
                                val dst = File(tryOnDir, fileName)
                                FileOutputStream(dst).use { out -> zis.copyTo(out) }
                                restoredTryOnImgs[fileName] = dst.absolutePath
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val items = itemsJson?.let { raw ->
            runCatching { json.decodeFromString<List<ClothingItemEntity>>(raw) }.getOrDefault(emptyList())
        }.orEmpty().map { item ->
            val cutName = File(item.cutoutImagePath).name
            val origName = File(item.originalImagePath).name
            item.copy(
                cutoutImagePath = restoredWardrobe[cutName] ?: item.cutoutImagePath,
                originalImagePath = restoredWardrobe[origName] ?: item.originalImagePath
            )
        }

        val profile = profileJson?.let { raw ->
            runCatching { json.decodeFromString<UserProfileEntity>(raw) }.getOrNull()
        }?.let { p ->
            p.copy(
                fullBodyImagePaths = p.fullBodyImagePaths.map { orig ->
                    val name = File(orig).name
                    restoredProfileImgs[name] ?: orig
                }
            )
        }

        val outfits = outfitsJson?.let { raw ->
            runCatching { json.decodeFromString<List<OutfitEntity>>(raw) }.getOrDefault(emptyList())
        }.orEmpty().map { o ->
            val oldPath = o.tryOnImagePath
            val mapped = if (!oldPath.isNullOrBlank()) {
                restoredTryOnImgs[File(oldPath).name] ?: oldPath
            } else null
            o.copy(tryOnImagePath = mapped)
        }

        val wearLogs = wearLogsJson?.let { raw ->
            runCatching { json.decodeFromString<List<WearLogEntity>>(raw) }.getOrDefault(emptyList())
        }.orEmpty().map { w ->
            val oldPath = w.tryOnImagePath
            val mapped = if (!oldPath.isNullOrBlank()) {
                restoredTryOnImgs[File(oldPath).name] ?: oldPath
            } else null
            w.copy(tryOnImagePath = mapped)
        }

        val cooldownRules = cooldownRulesJson?.let { raw ->
            runCatching { json.decodeFromString<List<CooldownRuleEntity>>(raw) }.getOrDefault(emptyList())
        }.orEmpty()

        RestoredWardrobeBundle(
            items = items,
            profile = profile,
            outfits = outfits,
            wearLogs = wearLogs,
            cooldownRules = cooldownRules
        )
    }
}
