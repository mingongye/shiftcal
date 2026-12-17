package com.shiftcal.app.domain.calendar

import com.shiftcal.app.data.CycleSlot
import com.shiftcal.app.data.CycleTemplate
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import java.time.LocalDate

/** 根据每周模板生成指定时间范围的安排。 */
object CycleGenerator {

    fun rangeEnd(anchor: LocalDate, months: Int): LocalDate =
        anchor.plusMonths(months.coerceIn(1, 12).toLong()).minusDays(1)

    fun generate(
        template: CycleTemplate,
        statuses: List<ShiftStatus>,
        anchor: LocalDate,
        months: Int,
    ): List<Shift> {
        val normalized = template.normalized()
        val statusById = statuses.associateBy { it.id }
        val end = rangeEnd(anchor, months)
        val now = System.currentTimeMillis()
        val result = mutableListOf<Shift>()
        var date = anchor
        while (!date.isAfter(end)) {
            val slot: CycleSlot = normalized.slots[date.dayOfWeek.value - 1]
            val status = slot.statusId?.let { statusById[it] }
            if (status != null) {
                result += Shift(
                    date = date,
                    statusId = status.id,
                    startTime = null,
                    endTime = null,
                    source = ShiftSource.MANUAL,
                    updatedAt = now,
                )
            }
            date = date.plusDays(1)
        }
        return result
    }
}
