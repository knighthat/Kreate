package com.metrolist.innertubex.models.body

import com.metrolist.innertubex.models.Context
import kotlinx.serialization.Serializable

@Serializable
internal data class CreateCommentBody(
    val context: Context,
    val commentText: String,
    val createCommentParams: String,
)
