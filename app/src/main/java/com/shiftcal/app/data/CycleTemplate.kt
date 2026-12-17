package com.shiftcal.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 周循环中的一天。statusId 为 null 表示该天不设置状态。 */
@Serializable
data class CycleSlot(
    val statusId: String? = null,
)

private fun defaultWeekSlots(): List<CycleSlot> = listOf(
    CycleSlot("WORK"),
    CycleSlot("WORK"),
    CycleSlot("WORK"),
    CycleSlot("WORK"),
    CycleSlot("WORK"),
    CycleSlot("REST"),
    CycleSlot("REST"),
)

@Serializable
data class CycleTemplate(
    /** 兼容旧模板字段；新模板固定为 7 天（周一至周日）。 */
    val length: Int = 7,
    val slots: List<CycleSlot> = defaultWeekSlots(),
) {
    fun normalized(): CycleTemplate {
        val source = slots.take(length.coerceIn(1, 60)).ifEmpty { defaultWeekSlots() }
        val weekly = if (length == 7 && source.size == 7) {
            source
        } else {
            List(7) { index -> source[index % source.size] }
        }
        return copy(length = 7, slots = weekly)
    }
}

/** 循环模板的本地持久化编解码。 */
object CycleTemplateCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun decode(text: String?): CycleTemplate =
        text?.let { runCatching { json.decodeFromString(CycleTemplate.serializer(), it) }.getOrNull() }
            ?.normalized() ?: CycleTemplate()

    fun encode(template: CycleTemplate): String =
        json.encodeToString(CycleTemplate.serializer(), template.normalized())
}
