package com.quickify.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.quickify.app.data.DocumentFileValidator.Problem
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.VerificationDocumentDto
import com.quickify.app.network.dto.VerificationDocumentType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DocumentUploadOutcome {
    data class Done(val document: VerificationDocumentDto) : DocumentUploadOutcome

    /** Stopped on the phone (or by the API's size cap): the file itself is the problem. */
    data class Invalid(val problem: Problem) : DocumentUploadOutcome

    /** The API refused it for a reason worth showing - wrong category, already uploaded, not a provider. */
    data class Rejected(val message: String?) : DocumentUploadOutcome

    data class Failed(val error: LoadError) : DocumentUploadOutcome
}

@Singleton
class DocumentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: QuickifyApiService
) {
    private val tag = "DocumentRepository"

    /** The caller's documents and their review status. */
    suspend fun getDocuments(): Result<List<VerificationDocumentDto>> = try {
        Result.success(api.getDocuments())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "Loading documents failed", e)
        Result.failure(e)
    }

    /**
     * Validates the picked file, reads it and uploads it. Bad input never throws: every outcome
     * is a value the screen can show. The file is checked before it is read, so a huge file
     * is refused without being loaded.
     */
    suspend fun upload(uri: Uri, type: VerificationDocumentType, categoryId: String?): DocumentUploadOutcome =
        when (val picked = withContext(Dispatchers.IO) { readPicked(uri) }) {
            is Picked.Bad -> {
                Log.w(tag, "Picked file refused before upload: ${picked.problem}")
                DocumentUploadOutcome.Invalid(picked.problem)
            }
            is Picked.Ok -> send(picked, type, categoryId)
        }

    // ---------- Upload ----------

    private suspend fun send(
        file: Picked.Ok,
        type: VerificationDocumentType,
        categoryId: String?
    ): DocumentUploadOutcome = try {
        val filePart = MultipartBody.Part.createFormData(
            "file", file.name, file.bytes.toRequestBody(file.mime.toMediaType())
        )
        val document = api.uploadDocument(
            file = filePart,
            type = type.name.toTextPart(),
            categoryId = categoryId?.takeIf { it.isNotBlank() }?.toTextPart()
        )
        Log.d(tag, "Uploaded ${type.name} as document ${document.id}")
        DocumentUploadOutcome.Done(document)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        Log.e(tag, "Upload of ${type.name} failed with HTTP ${e.code()}", e)
        when (e.code()) {
            // The API's request cap cuts the upload off with no JSON body to read a message from
            413 -> DocumentUploadOutcome.Invalid(Problem.TooLarge)
            in REJECTED_CODES -> DocumentUploadOutcome.Rejected(e.apiMessage())
            else -> DocumentUploadOutcome.Failed(e.toLoadError())
        }
    } catch (e: Exception) {
        Log.e(tag, "Upload of ${type.name} failed", e)
        DocumentUploadOutcome.Failed(e.toLoadError())
    }

    private fun String.toTextPart(): RequestBody = toRequestBody("text/plain".toMediaType())

    // ---------- Reading the picked file ----------

    private sealed interface Picked {
        class Ok(val name: String, val mime: String, val bytes: ByteArray) : Picked
        class Bad(val problem: Problem) : Picked
    }

    private fun readPicked(uri: Uri): Picked {
        val resolver = context.contentResolver
        return try {
            var name: String? = null
            var size: Long? = null
            resolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }

            val fileName = name?.takeIf { it.isNotBlank() } ?: "document"
            val mime = DocumentFileValidator.resolveMimeType(resolver.getType(uri), fileName)
                ?: return Picked.Bad(Problem.UnsupportedType)

            // First check on the reported size, so a huge file is refused before it is read
            DocumentFileValidator.validate(mime, size)?.let { return Picked.Bad(it) }

            val bytes = readCapped(uri) ?: return Picked.Bad(Problem.Unreadable)

            // Second check on the real size, because some pickers report none
            DocumentFileValidator.validate(mime, bytes.size.toLong())?.let { return Picked.Bad(it) }

            Picked.Ok(fileName, mime, bytes)
        } catch (e: Exception) {
            Log.e(tag, "Could not read the picked file", e)
            Picked.Bad(Problem.Unreadable)
        }
    }

    /**
     * Reads at most the size limit plus one byte, so an oversized file is detected
     * without ever filling memory. Null when the file can't be opened.
     */
    private fun readCapped(uri: Uri): ByteArray? {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            val limit = DocumentFileValidator.MAX_BYTES + 1
            var total = 0L
            while (total < limit) {
                val toRead = minOf(buffer.size.toLong(), limit - total).toInt()
                val read = stream.read(buffer, 0, toRead)
                if (read == -1) break
                out.write(buffer, 0, read)
                total += read
            }
            return out.toByteArray()
        }
    }

    private companion object {
        val REJECTED_CODES = setOf(400, 403, 404, 409)
        const val BUFFER_BYTES = 8 * 1024
    }
}