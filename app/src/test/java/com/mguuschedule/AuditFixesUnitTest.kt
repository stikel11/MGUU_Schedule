package com.mguuschedule

import com.google.gson.Gson
import com.mguuschedule.model.AcademicPeriod
import com.mguuschedule.model.ControlPoint
import com.mguuschedule.model.SubjectScore
import com.mguuschedule.model.toLesson
import com.mguuschedule.repository.RatingEntity
import com.mguuschedule.util.ScheduleParser
import com.mguuschedule.util.SearchEngine
import com.mguuschedule.util.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AuditFixesUnitTest {

    private val gson = Gson()

    @Test
    fun parseSchedule_twoSubgroupsAtSameSlot_preservedSeparatelyWithCleanRawSubject() {
        val rawJson = """
            {
              "start_date": "01.09.2026",
              "end_date": "31.12.2026",
              "days": [
                {
                  "date": "2026-10-15",
                  "lessons": [
                    {
                      "couple": "1",
                      "time": "09:00-10:30",
                      "discipline": "Английский язык",
                      "teacher": "Иванова И.И.",
                      "auditorium": "301",
                      "load": "Практика",
                      "subgroup": "1 подгруппа"
                    },
                    {
                      "couple": "1",
                      "time": "09:00-10:30",
                      "discipline": "Английский язык",
                      "teacher": "Петров П.П.",
                      "auditorium": "302",
                      "load": "Практика",
                      "subgroup": "2 подгруппа"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val entities = ScheduleParser.parse(rawJson)
        assertEquals(2, entities.size)

        assertEquals("Английский язык", entities[0].subject)
        assertEquals("1 подгруппа", entities[0].subgroup)
        assertEquals("Английский язык", entities[1].subject)
        assertEquals("2 подгруппа", entities[1].subgroup)

        val lesson1 = entities[0].copy(id = 1).toLesson()
        val lesson2 = entities[1].copy(id = 2).toLesson()
        assertNotNull(lesson1)
        assertNotNull(lesson2)

        assertNotEquals(lesson1!!.lessonKey, lesson2!!.lessonKey)
        assertEquals("Английский язык (1 подгруппа)", lesson1.title)
        assertEquals("Английский язык (2 подгруппа)", lesson2.title)
        assertEquals("Английский язык", lesson1.rawSubject)
        assertEquals("Английский язык", lesson2.rawSubject)
    }

    @Test
    fun computeLessonControlPointsMap_numericYearId_resolvesAutumnAndSpringYearsAndMatchesSubgroup() {
        val rawJson = """
            {
              "days": [
                {
                  "date": "2026-10-15",
                  "lessons": [
                    {
                      "couple": "2",
                      "time": "10:40-12:10",
                      "discipline": "Иностранный язык",
                      "teacher": "Сидорова А.А.",
                      "auditorium": "210",
                      "load": "Практика",
                      "subgroup": "1 подгруппа"
                    }
                  ]
                },
                {
                  "date": "2027-03-20",
                  "lessons": [
                    {
                      "couple": "3",
                      "time": "12:50-14:20",
                      "discipline": "Иностранный язык",
                      "teacher": "Сидорова А.А.",
                      "auditorium": "210",
                      "load": "Семинар",
                      "subgroup": "1 подгруппа"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val lessons = ScheduleParser.parse(rawJson).mapIndexedNotNull { idx, e ->
            e.copy(id = idx + 1L).toLesson()
        }
        assertEquals(2, lessons.size)

        val detailUrl = "https://lk-upm.ru/api/rating/subject?id=123"
        val autumnCp = ControlPoint(pointName = "Тест (практика)", date = "15.10", score = 10)
        val springCp = ControlPoint(pointName = "Доклад (семинар)", date = "20.03", score = 15)

        val ratingEntity = RatingEntity(
            groupId = "000000283",
            zachetka = "123456",
            yearId = "000000033",
            semId = "1",
            studentJson = "{}",
            subjectsJson = gson.toJson(
                listOf(
                    SubjectScore(
                        title = "Иностранный язык",
                        controlType = "Экзамен",
                        module1 = 10f,
                        module2 = 15f,
                        totalScore = 25f,
                        detailUrl = detailUrl
                    )
                )
            ),
            studentsListJson = "[]",
            availableYearsJson = gson.toJson(
                listOf(
                    AcademicPeriod(id = "000000032", title = "2025/2026 учебный год", isSelected = false),
                    AcademicPeriod(id = "000000033", title = "2026/2027 учебный год", isSelected = true)
                )
            ),
            availableSemestersJson = "[]",
            controlPointsJson = gson.toJson(
                mapOf(detailUrl to listOf(autumnCp, springCp))
            ),
            updatedAt = 0L
        )

        val map = SearchEngine.computeLessonControlPointsMap(lessons, ratingEntity)
        val autumnLesson = lessons.first { it.date == LocalDate.of(2026, 10, 15) }
        val springLesson = lessons.first { it.date == LocalDate.of(2027, 3, 20) }

        assertEquals(listOf(autumnCp), map[autumnLesson.lessonKey])
        assertEquals(listOf(autumnCp), map[autumnLesson.legacyLessonKey])
        assertEquals(listOf(springCp), map[springLesson.lessonKey])
        assertEquals(listOf(springCp), map[springLesson.legacyLessonKey])
    }

    @Test
    fun indexLessons_and_isFuzzyMatchWords_handlesTyposAndSubstrings() {
        val rawJson = """
            {
              "days": [
                {
                  "date": "2026-10-15",
                  "lessons": [
                    {
                      "couple": "1",
                      "time": "09:00-10:30",
                      "discipline": "Информационные технологии",
                      "teacher": "Александров Д.В.",
                      "auditorium": "405",
                      "load": "Лекция",
                      "subgroup": ""
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val lessons = ScheduleParser.parse(rawJson).mapIndexedNotNull { i, e -> e.copy(id = i + 1L).toLesson() }
        val indexed = SearchEngine.indexLessons(lessons)
        assertEquals(1, indexed.size)

        assertTrue(SearchEngine.isFuzzyMatchWords("технлогии", indexed[0].titleWords))
        assertTrue(SearchEngine.isFuzzyMatchWords("александов", indexed[0].teacherWords))
        assertFalse(SearchEngine.isFuzzyMatchWords("экономика", indexed[0].titleWords))
    }

    @Test
    fun updateManager_isNewerVersion_comparesNumericSegmentsProperly() {
        assertTrue(UpdateManager.isNewerVersion("0.80 beta", "0.81"))
        assertTrue(UpdateManager.isNewerVersion("0.80", "1.0.0"))
        assertFalse(UpdateManager.isNewerVersion("0.80 beta", "0.80"))
        assertFalse(UpdateManager.isNewerVersion("1.2.0", "1.1.9"))
    }
}
