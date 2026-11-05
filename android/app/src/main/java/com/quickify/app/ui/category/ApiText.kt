package com.quickify.app.ui.category

import android.content.Context
import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto

@StringRes
fun categoryNameRes(id: String?): Int? = when (id) {
    "plumbing" -> R.string.api_category_plumbing
    "electrical" -> R.string.api_category_electrical
    "locksmith" -> R.string.api_category_locksmith
    "vehicle" -> R.string.api_category_vehicle
    "aircon" -> R.string.api_category_aircon
    "security" -> R.string.api_category_security
    "gas" -> R.string.api_category_gas
    "handyman" -> R.string.api_category_handyman
    "painting" -> R.string.api_category_painting
    else -> null
}

@StringRes
fun intakeQuestionRes(key: String?): Int? = when (key) {
    "water_flowing" -> R.string.api_question_water_flowing
    "mains_shut_off" -> R.string.api_question_mains_shut_off
    "problem_area" -> R.string.api_question_problem_area
    "power_out" -> R.string.api_question_power_out
    "keeps_tripping" -> R.string.api_question_keeps_tripping
    "burning_smell" -> R.string.api_question_burning_smell
    "locked_out" -> R.string.api_question_locked_out
    "lock_type" -> R.string.api_question_lock_type
    "issue" -> R.string.api_question_issue
    "vehicle_location" -> R.string.api_question_vehicle_location
    "make_model" -> R.string.api_question_make_model
    "unit_type" -> R.string.api_question_unit_type
    "not_cooling" -> R.string.api_question_not_cooling
    "leaking" -> R.string.api_question_leaking
    "system_type" -> R.string.api_question_system_type
    "false_triggering" -> R.string.api_question_false_triggering
    "gas_smell" -> R.string.api_question_gas_smell
    "appliance" -> R.string.api_question_appliance
    "coc_needed" -> R.string.api_question_coc_needed
    "task_type" -> R.string.api_question_task_type
    "materials_supplied" -> R.string.api_question_materials_supplied
    "area" -> R.string.api_question_area
    "approx_size" -> R.string.api_question_approx_size
    else -> null
}

@StringRes
fun intakeOptionRes(option: String?): Int? = when (option) {
    "Geyser" -> R.string.api_option_geyser
    "Bathroom" -> R.string.api_option_bathroom
    "Kitchen" -> R.string.api_option_kitchen
    "Outside / garden" -> R.string.api_option_outside_garden
    "Other" -> R.string.api_option_other
    "Front door" -> R.string.api_option_front_door
    "Security gate" -> R.string.api_option_security_gate
    "Car" -> R.string.api_option_car
    "Safe" -> R.string.api_option_safe
    "Won't start / battery" -> R.string.api_option_wont_start
    "Flat tyre" -> R.string.api_option_flat_tyre
    "Out of fuel" -> R.string.api_option_out_of_fuel
    "Keys locked inside" -> R.string.api_option_keys_locked_inside
    "At home" -> R.string.api_option_at_home
    "Roadside" -> R.string.api_option_roadside
    "Parking lot" -> R.string.api_option_parking_lot
    "Split aircon" -> R.string.api_option_split_aircon
    "Fridge / freezer" -> R.string.api_option_fridge_freezer
    "Cold room" -> R.string.api_option_cold_room
    "Alarm" -> R.string.api_option_alarm
    "Electric fence" -> R.string.api_option_electric_fence
    "Gate motor" -> R.string.api_option_gate_motor
    "CCTV" -> R.string.api_option_cctv
    "Intercom" -> R.string.api_option_intercom
    "Stove / hob" -> R.string.api_option_stove_hob
    "Heater" -> R.string.api_option_heater
    "Braai" -> R.string.api_option_braai
    "Mounting / hanging" -> R.string.api_option_mounting_hanging
    "Furniture assembly" -> R.string.api_option_furniture_assembly
    "Door / window repair" -> R.string.api_option_door_window_repair
    "General repair" -> R.string.api_option_general_repair
    "Interior room" -> R.string.api_option_interior_room
    "Exterior wall" -> R.string.api_option_exterior_wall
    "Roof" -> R.string.api_option_roof
    else -> null
}

fun Context.categoryLabel(id: String?, fallback: String?): String =
    categoryNameRes(id)?.let(::getString) ?: fallback.orEmpty()

fun CategoryDto.label(context: Context): String = context.categoryLabel(id, name)

fun Context.intakeQuestionLabel(key: String?, fallback: String): String =
    intakeQuestionRes(key)?.let(::getString) ?: fallback

fun Context.intakeOptionLabel(option: String): String =
    intakeOptionRes(option)?.let(::getString) ?: option
