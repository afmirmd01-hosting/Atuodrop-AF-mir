package com.example.data.model

import com.squareup.moshi.Json

/** Error payload returned by Supabase Auth and PostgREST endpoints. */
data class SupabaseErrorDto(
    @Json(name = "error_description") val errorDescription: String? = null,
    val msg: String? = null,
    val message: String? = null,
    val error: String? = null
)
