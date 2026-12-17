package com.fitvault.app.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.OutfitEntity
import java.io.File

object TryOnHandoffHelper {

    fun buildOutfitTryOnPrompt(
        outfit: OutfitEntity,
        items: List<ClothingItemEntity>
    ): String {
        val pieces = items.joinToString("\n") { item ->
            "- ${item.name} (${item.primaryColor} ${item.fit} ${item.subCategory})"
        }
        return """
            Virtual Try-On for "${outfit.title}" (${outfit.occasion}):
            Image 1 is my photo. Keep my exact face, hair, skin tone, body proportions, and natural pose unchanged.
            Dress me realistically in ALL of the attached garment images:
            $pieces
            Styling details: ${outfit.stylingNotes.ifBlank { "Clean, natural drape and realistic lighting." }}
            Generate one crisp full-body photorealistic image.
        """.trimIndent()
    }

    fun buildHairstyleTryOnPrompt(
        hairstyleName: String,
        barberInstructions: String,
        faceShape: String
    ): String {
        return """
            Virtual Hairstyle Try-On:
            Keep my exact face, eyes, nose, jawline, glasses (if any), skin tone, age, and outfit from the attached photo unchanged.
            Change ONLY my hair to: "$hairstyleName" (tailored for my $faceShape face shape).
            Cut details: $barberInstructions
            Generate one natural, realistic portrait photo showing how this exact haircut looks on me.
        """.trimIndent()
    }

    fun copyPromptToClipboard(context: Context, prompt: String, label: String = "Crinkle Try-On Prompt") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, prompt))
    }

    fun openGeminiWeb(context: Context, prompt: String) {
        copyPromptToClipboard(context, prompt)
        Toast.makeText(
            context,
            "Prompt copied! Paste it in Gemini Web & attach your photo.",
            Toast.LENGTH_LONG
        ).show()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open browser.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareToGeminiApp(
        context: Context,
        imagePaths: List<String>,
        prompt: String
    ) {
        copyPromptToClipboard(context, prompt)
        val uris = ArrayList<Uri>()
        imagePaths.distinct().forEach { path ->
            val file = File(path)
            if (file.exists()) {
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()?.let { uris.add(it) }
            }
        }

        if (uris.isEmpty()) {
            openGeminiWeb(context, prompt)
            return
        }

        val shareIntent = Intent().apply {
            if (uris.size == 1) {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_STREAM, uris.first())
            } else {
                action = Intent.ACTION_SEND_MULTIPLE
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            type = "image/*"
            putExtra(Intent.EXTRA_TEXT, prompt)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("Try-On Images", uris.first()).apply {
                for (i in 1 until uris.size) {
                    addItem(ClipData.Item(uris[i]))
                }
            }
        }

        // Prefer Google Gemini Android app if installed; otherwise open chooser cleanly
        val geminiIntent = Intent(shareIntent).setPackage("com.google.android.apps.bard")
        val resolvedGemini = context.packageManager.queryIntentActivities(geminiIntent, 0)
        Toast.makeText(
            context,
            "Prompt copied & images attached! Send in Gemini to generate for free.",
            Toast.LENGTH_LONG
        ).show()

        if (resolvedGemini.isNotEmpty()) {
            runCatching { context.startActivity(geminiIntent) }
                .onFailure {
                    val chooser = Intent.createChooser(shareIntent, "Open with Gemini").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                }
        } else {
            runCatching {
                val chooser = Intent.createChooser(shareIntent, "Share to Gemini").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }.onFailure {
                openGeminiWeb(context, prompt)
            }
        }
    }
}
