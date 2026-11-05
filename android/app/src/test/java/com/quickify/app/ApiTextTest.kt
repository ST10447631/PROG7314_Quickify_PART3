package com.quickify.app

import com.quickify.app.ui.category.categoryNameRes
import com.quickify.app.ui.category.intakeOptionRes
import com.quickify.app.ui.category.intakeQuestionRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiTextTest {

    private val categories = listOf(
        "plumbing", "electrical", "locksmith", "vehicle", "aircon",
        "security", "gas", "handyman", "painting"
    )

    private val questions = listOf(
        "water_flowing", "mains_shut_off", "problem_area", "power_out", "keeps_tripping",
        "burning_smell", "locked_out", "lock_type", "issue", "vehicle_location", "make_model",
        "unit_type", "not_cooling", "leaking", "system_type", "false_triggering", "gas_smell",
        "appliance", "coc_needed", "task_type", "materials_supplied", "area", "approx_size"
    )

    private val options = listOf(
        "Geyser", "Bathroom", "Kitchen", "Outside / garden", "Other", "Front door",
        "Security gate", "Car", "Safe", "Won't start / battery", "Flat tyre", "Out of fuel",
        "Keys locked inside", "At home", "Roadside", "Parking lot", "Split aircon",
        "Fridge / freezer", "Cold room", "Alarm", "Electric fence", "Gate motor", "CCTV",
        "Intercom", "Stove / hob", "Heater", "Braai", "Mounting / hanging", "Furniture assembly",
        "Door / window repair", "General repair", "Interior room", "Exterior wall", "Roof"
    )

    @Test
    fun `every seeded category has its own string`() {
        assertEquals(categories.size, categories.mapNotNull(::categoryNameRes).toSet().size)
    }

    @Test
    fun `every seeded question has its own string`() {
        assertEquals(questions.size, questions.mapNotNull(::intakeQuestionRes).toSet().size)
    }

    @Test
    fun `every seeded option has its own string`() {
        assertEquals(options.size, options.mapNotNull(::intakeOptionRes).toSet().size)
    }

    @Test
    fun `anything the app does not know about falls back to the API text`() {
        assertNull(categoryNameRes("new_category"))
        assertNull(categoryNameRes(null))
        assertNull(intakeQuestionRes("new_question"))
        assertNull(intakeOptionRes("New option"))
    }
}
