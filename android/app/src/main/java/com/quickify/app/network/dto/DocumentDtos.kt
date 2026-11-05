package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * One of the provider's own verification documents (GET/POST /api/v1/provider/documents).
 * The API never returns a file link to the provider, so there is no url field.
 *
 * type, status and the dates stay Strings on purpose: an enum value or date format the app
 * doesn't know yet must not crash parsing. The UI maps them with the enums below.
 */
@Serializable
data class VerificationDocumentDto(
    val id: String,
    val type: String,
    val categoryId: String? = null,
    val fileName: String,
    val status: String,
    val reviewNotes: String? = null,
    val uploadedAt: String,
    val reviewedAt: String? = null,
    val expiresAt: String? = null
)

/** Values the API accepts and returns for a document's type (the enum names are the wire values). */
enum class VerificationDocumentType {
    IdentityDocument,
    ProofOfBusinessAddress,
    TradeCertification,
    PublicLiabilityInsurance;

    companion object {
        fun fromApi(value: String): VerificationDocumentType? = entries.firstOrNull { it.name == value }
    }
}

/** Review state of a document. */
enum class VerificationDocumentStatus {
    Pending,
    Approved,
    Rejected,
    Expired;

    companion object {
        fun fromApi(value: String): VerificationDocumentStatus? = entries.firstOrNull { it.name == value }
    }
}