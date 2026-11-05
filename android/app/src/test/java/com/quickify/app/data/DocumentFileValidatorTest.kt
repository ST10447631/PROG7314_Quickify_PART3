package com.quickify.app.data

import com.quickify.app.data.DocumentFileValidator.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentFileValidatorTest {

    private val limit = DocumentFileValidator.MAX_BYTES

    @Test
    fun acceptsPdfJpegAndPng() {
        assertNull(DocumentFileValidator.validate("application/pdf", 1_000L))
        assertNull(DocumentFileValidator.validate("image/jpeg", 1_000L))
        assertNull(DocumentFileValidator.validate("image/png", 1_000L))
    }

    @Test
    fun acceptsAFileExactlyAtTheLimit() {
        assertNull(DocumentFileValidator.validate("image/png", limit))
    }

    @Test
    fun rejectsAFileOneByteOverTheLimit() {
        assertEquals(Problem.TooLarge, DocumentFileValidator.validate("image/png", limit + 1))
    }

    @Test
    fun rejectsAnEmptyFile() {
        assertEquals(Problem.Empty, DocumentFileValidator.validate("application/pdf", 0L))
    }

    @Test
    fun rejectsUnsupportedAndMissingTypes() {
        assertEquals(Problem.UnsupportedType, DocumentFileValidator.validate("text/plain", 1_000L))
        assertEquals(Problem.UnsupportedType, DocumentFileValidator.validate("video/mp4", 1_000L))
        assertEquals(Problem.UnsupportedType, DocumentFileValidator.validate(null, 1_000L))
    }

    @Test
    fun unknownSizeIsAllowedForASupportedType() {
        // Some pickers don't report a size; the repository re-checks after reading the bytes.
        assertNull(DocumentFileValidator.validate("image/jpeg", null))
    }

    @Test
    fun resolveMimeTypeFallsBackToTheExtension() {
        assertEquals("application/pdf", DocumentFileValidator.resolveMimeType("application/octet-stream", "Certificate.PDF"))
        assertEquals("image/jpeg", DocumentFileValidator.resolveMimeType(null, "photo.jpeg"))
        assertNull(DocumentFileValidator.resolveMimeType(null, "notes.txt"))
        assertNull(DocumentFileValidator.resolveMimeType(null, null))
    }

    @Test
    fun resolveMimeTypeNormalisesAndPrefersAReportedType() {
        assertEquals("image/jpeg", DocumentFileValidator.resolveMimeType("image/jpg", "photo.jpg"))
        assertEquals("image/png", DocumentFileValidator.resolveMimeType("image/png", "no-extension"))
        assertEquals("text/plain", DocumentFileValidator.resolveMimeType("text/plain", "scan.jpg"))
    }
}