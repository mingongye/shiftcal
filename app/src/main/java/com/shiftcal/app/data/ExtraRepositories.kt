package com.shiftcal.app.data

import kotlinx.coroutines.flow.Flow

/** 倒数日/纪念日仓库。 */
class SpecialDateRepository(private val dao: SpecialDateDao) {
    fun observeAll(): Flow<List<SpecialDateEntity>> = dao.observeAll()

    suspend fun getAll(): List<SpecialDateEntity> = dao.getAll()

    suspend fun save(item: SpecialDateEntity) = dao.upsert(item)

    suspend fun delete(item: SpecialDateEntity) = dao.delete(item)

    suspend fun replaceAll(items: List<SpecialDateEntity>) {
        dao.deleteAll()
        if (items.isNotEmpty()) dao.upsertAll(items.map { it.copy(id = 0L) })
    }

    suspend fun merge(items: List<SpecialDateEntity>) {
        val existing = dao.getAll().map { Triple(it.title, it.date, it.kind) }.toMutableSet()
        val fresh = items.filter { existing.add(Triple(it.title, it.date, it.kind)) }
        if (fresh.isNotEmpty()) dao.upsertAll(fresh.map { it.copy(id = 0L) })
    }

    suspend fun deleteAll() = dao.deleteAll()
}

/** 每日备注仓库。 */
class DayNoteRepository(private val dao: DayNoteDao) {
    fun observeByDate(date: java.time.LocalDate): Flow<DayNoteEntity?> = dao.observeByDate(date)

    fun observeRange(start: java.time.LocalDate, end: java.time.LocalDate): Flow<List<DayNoteEntity>> =
        dao.observeRange(start, end)

    fun observeAll(): Flow<List<DayNoteEntity>> =
        dao.observeRange(java.time.LocalDate.of(1900, 1, 1), java.time.LocalDate.of(2999, 12, 31))

    suspend fun getByDate(date: java.time.LocalDate): DayNoteEntity? = dao.getByDate(date)

    suspend fun getAll(): List<DayNoteEntity> = dao.getAll()

    suspend fun save(date: java.time.LocalDate, note: String) {
        if (note.isBlank()) dao.deleteByDate(date) else dao.upsert(
            DayNoteEntity(date = date, note = note.trim())
        )
    }

    suspend fun replaceAll(notes: List<DayNoteEntity>) {
        dao.deleteAll()
        if (notes.isNotEmpty()) dao.upsertAll(notes)
    }

    suspend fun merge(notes: List<DayNoteEntity>) {
        if (notes.isNotEmpty()) dao.upsertAll(notes)
    }

    suspend fun deleteAll() = dao.deleteAll()
}
