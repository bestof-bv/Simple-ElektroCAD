package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.BlockType
import kotlinx.serialization.Serializable

/** Intermediate, human-level description of a dwelling: what is in which room. */
@Serializable
data class HouseSpec(
    val rooms: List<RoomSpec> = emptyList(),
    val mainAmpere: Int = 40,
    val threePhase: Boolean = false,
)

@Serializable
data class RoomSpec(val name: String, val items: List<ItemSpec> = emptyList())

@Serializable
data class ItemSpec(val type: BlockType, val count: Int = 1)
