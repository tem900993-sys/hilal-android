package org.hilalcalendar.app.data

import java.time.LocalDate
import org.hilalcalendar.core.HilalRecord

fun HilalRecordEntity.toDomain() = HilalRecord(
    hijriYear = hijriYear,
    monthNumber = monthNumber,
    predictedCrescentDate = LocalDate.parse(predictedCrescentDate),
    estimatedMonthStartDate = LocalDate.parse(estimatedMonthStartDate),
    city = city,
    sourceName = sourceName,
    sourceUrl = sourceUrl,
    note = note,
)

fun HilalRecord.toEntity() = HilalRecordEntity(
    recordKey = key,
    hijriYear = hijriYear,
    monthNumber = monthNumber,
    predictedCrescentDate = predictedCrescentDate.toString(),
    estimatedMonthStartDate = estimatedMonthStartDate.toString(),
    city = city,
    sourceName = sourceName,
    sourceUrl = sourceUrl,
    note = note,
)
