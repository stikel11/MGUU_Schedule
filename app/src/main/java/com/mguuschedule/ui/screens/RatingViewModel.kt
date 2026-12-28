package com.mguuschedule.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.mguuschedule.model.AcademicPeriod
import com.mguuschedule.model.ControlPoint
import com.mguuschedule.model.StudentRating
import com.mguuschedule.model.SubjectScore
import com.mguuschedule.repository.AppDatabase
import com.mguuschedule.repository.RatingEntity
import com.mguuschedule.repository.RatingRepository
import com.mguuschedule.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed class RatingUiState {
    object Loading : RatingUiState()
    data class Success(
        val student: StudentRating?,
        val subjects: List<SubjectScore>,
        val studentsList: List<StudentRating>,
        val availableYears: List<AcademicPeriod> = emptyList(),
        val availableSemesters: List<AcademicPeriod> = emptyList()
    ) : RatingUiState()
    data class Error(val message: String) : RatingUiState()
}

class RatingViewModel(
    private val ratingRepository: RatingRepository,
    application: Application
) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val RATING_STALE_TTL_MS = 30 * 60 * 1000L
        private val gson = Gson()
        private val STUDENT_TYPE = object : TypeToken<StudentRating>() {}.type
        private val SUBJECTS_TYPE = object : TypeToken<List<SubjectScore>>() {}.type
        private val STUDENTS_LIST_TYPE = object : TypeToken<List<StudentRating>>() {}.type
        private val PERIODS_TYPE = object : TypeToken<List<AcademicPeriod>>() {}.type
        private val POINTS_MAP_TYPE = object : TypeToken<Map<String, List<ControlPoint>>>() {}.type
    }

    private var hasInitializedLoad = false
    private var lastLoadedGroupId: String? = null
    private var lastLoadedZachetka: String? = null

    private data class ParsedRatingCache(
        val student: StudentRating?,
        val subjects: List<SubjectScore>,
        val studentsList: List<StudentRating>,
        val years: List<AcademicPeriod>,
        val semesters: List<AcademicPeriod>,
        val pointsMap: Map<String, List<ControlPoint>>,
        val resolvedYearId: String?,
        val resolvedSemId: String?
    )

    private fun parseCachedEntity(cachedEntity: RatingEntity, savedZachetka: String): ParsedRatingCache? {
        return runCatching {
            val cachedStudentsList: List<StudentRating> =
                gson.fromJson(cachedEntity.studentsListJson, STUDENTS_LIST_TYPE) ?: emptyList()
            val cachedStudent = if (savedZachetka.isNotBlank() && cachedStudentsList.isNotEmpty()) {
                cachedStudentsList.find { it.zachetka.equals(savedZachetka, ignoreCase = true) }
            } else {
                gson.fromJson(cachedEntity.studentJson, STUDENT_TYPE)
            }
            val cachedSubjects: List<SubjectScore> =
                gson.fromJson(cachedEntity.subjectsJson, SUBJECTS_TYPE) ?: emptyList()
            if (cachedStudent == null && cachedSubjects.isEmpty()) return@runCatching null

            val cachedPointsMap: Map<String, List<ControlPoint>> = runCatching {
                gson.fromJson<Map<String, List<ControlPoint>>>(cachedEntity.controlPointsJson, POINTS_MAP_TYPE)
            }.getOrDefault(emptyMap())
            val cachedYears: List<AcademicPeriod> = runCatching {
                gson.fromJson<List<AcademicPeriod>>(cachedEntity.availableYearsJson, PERIODS_TYPE)
            }.getOrDefault(emptyList())
            val cachedSemesters: List<AcademicPeriod> = runCatching {
                gson.fromJson<List<AcademicPeriod>>(cachedEntity.availableSemestersJson, PERIODS_TYPE)
            }.getOrDefault(emptyList())

            val resolvedYearId = cachedEntity.yearId.ifBlank { null }
            val resolvedSemId = cachedEntity.semId.ifBlank { null }
            val updatedYears = cachedYears.map { it.copy(isSelected = it.id == resolvedYearId) }
            val updatedSemesters = cachedSemesters.map { it.copy(isSelected = it.id == resolvedSemId) }

            ParsedRatingCache(
                student = cachedStudent,
                subjects = cachedSubjects,
                studentsList = cachedStudentsList,
                years = updatedYears,
                semesters = updatedSemesters,
                pointsMap = cachedPointsMap,
                resolvedYearId = resolvedYearId,
                resolvedSemId = resolvedSemId
            )
        }.getOrNull()
    }

    private fun applyParsedCache(parsed: ParsedRatingCache) {
        _subjectControlPoints.value = parsed.pointsMap
        selectedYearId = parsed.resolvedYearId
        selectedSemId = parsed.resolvedSemId
        uiState = RatingUiState.Success(
            student = parsed.student,
            subjects = parsed.subjects,
            studentsList = parsed.studentsList,
            availableYears = parsed.years,
            availableSemesters = parsed.semesters
        )
    }

    private fun cleanupLegacyInstantCache(groupId: String) {
        val legacyKey = "rating_latest_instant_cache_$groupId"
        if (prefs.contains(legacyKey)) {
            prefs.edit().remove(legacyKey).apply()
        }
    }

    private val _scrollToTopTrigger = MutableStateFlow(0)
    val scrollToTopTrigger = _scrollToTopTrigger.asStateFlow()

    fun scrollToTop() {
        _scrollToTopTrigger.value += 1
    }

    var uiState by mutableStateOf<RatingUiState>(RatingUiState.Loading)
        private set

    var isRefreshing by mutableStateOf(false)
        private set

    var refreshStatusText by mutableStateOf("Данные обновлены")
        private set

    var refreshIsError by mutableStateOf(false)
        private set

    var selectedYearId by mutableStateOf<String?>(null)
        private set

    var selectedSemId by mutableStateOf<String?>(null)
        private set

    private val _subjectControlPoints = MutableStateFlow<Map<String, List<ControlPoint>>>(emptyMap())
    val subjectControlPoints: StateFlow<Map<String, List<ControlPoint>>> = _subjectControlPoints.asStateFlow()

    private val _loadingControlPoints = MutableStateFlow<Set<String>>(emptySet())
    val loadingControlPoints: StateFlow<Set<String>> = _loadingControlPoints.asStateFlow()

    /**
     * Ленивая инициализация: сеть и кэш БРС не дёргаются на холодном старте вкладки «Расписание»,
     * а загружаются только при первом открытии вкладки «Рейтинг» или экрана «Учебный план».
     */
    fun ensureLoaded(groupId: String, zachetka: String) {
        if (!hasInitializedLoad) {
            hasInitializedLoad = true
            lastLoadedGroupId = groupId
            lastLoadedZachetka = zachetka
            cleanupLegacyInstantCache(groupId)
            loadRating(forceRefresh = false, yearId = selectedYearId, semId = selectedSemId)
        } else {
            onGroupOrStudentChanged(groupId, zachetka)
        }
    }

    fun onGroupOrStudentChanged(groupId: String, zachetka: String) {
        if (!hasInitializedLoad) {
            lastLoadedGroupId = groupId
            lastLoadedZachetka = zachetka
            return
        }
        if (lastLoadedGroupId == groupId && lastLoadedZachetka == zachetka) return
        val groupChanged = lastLoadedGroupId != null && lastLoadedGroupId != groupId
        lastLoadedGroupId = groupId
        lastLoadedZachetka = zachetka
        if (groupChanged) {
            selectedYearId = null
            selectedSemId = null
            _subjectControlPoints.value = emptyMap()
            uiState = RatingUiState.Loading
            cleanupLegacyInstantCache(groupId)
        }
        loadRating(forceRefresh = false, yearId = selectedYearId, semId = selectedSemId)
    }

    private fun fetchAndPersistControlPointsAsync(
        groupId: String,
        student: StudentRating,
        subjects: List<SubjectScore>,
        students: List<StudentRating>,
        years: List<AcademicPeriod>,
        semesters: List<AcademicPeriod>,
        activeYearId: String,
        activeSemId: String,
        basePointsMap: Map<String, List<ControlPoint>>
    ) {
        val urls = subjects.map { it.detailUrl }.filter { it.isNotBlank() }
        if (urls.isEmpty()) return

        viewModelScope.launch {
            val semaphore = Semaphore(4)
            val fetchedPointsPairs = coroutineScope {
                urls.map { detailUrl ->
                    async {
                        semaphore.withPermit {
                            val pts = runCatching { ratingRepository.parseControlPoints(detailUrl) }
                                .getOrDefault(emptyList())
                            detailUrl to pts
                        }
                    }
                }.awaitAll()
            }

            val updatedPointsMap = basePointsMap.toMutableMap()
            var hasNew = false
            fetchedPointsPairs.forEach { (url, points) ->
                if (points.isNotEmpty()) {
                    updatedPointsMap[url] = points
                    hasNew = true
                }
            }

            if (lastLoadedGroupId == groupId &&
                (selectedYearId.orEmpty() == activeYearId) &&
                (selectedSemId.orEmpty() == activeSemId)
            ) {
                _subjectControlPoints.value = updatedPointsMap
            }

            if (hasNew) {
                val updatedEntity = withContext(Dispatchers.Default) {
                    RatingEntity(
                        groupId = groupId,
                        zachetka = student.zachetka,
                        yearId = activeYearId,
                        semId = activeSemId,
                        studentJson = gson.toJson(student),
                        subjectsJson = gson.toJson(subjects),
                        studentsListJson = gson.toJson(students),
                        availableYearsJson = gson.toJson(years),
                        availableSemestersJson = gson.toJson(semesters),
                        controlPointsJson = gson.toJson(updatedPointsMap),
                        updatedAt = System.currentTimeMillis()
                    )
                }
                ratingRepository.saveCachedRating(updatedEntity)
            }
        }
    }

    fun loadRating(
        forceRefresh: Boolean = false,
        yearId: String? = selectedYearId,
        semId: String? = selectedSemId,
        silentRefresh: Boolean = false
    ) {
        val groupId = prefs.getString("selected_group_id", null)?.trim().orEmpty()
        val groupName = prefs.getString("selected_group_name", null)?.trim().orEmpty()
        val savedZachetka = prefs.getString("selected_zachetka", "") ?: ""

        if (groupId.isEmpty()) {
            uiState = RatingUiState.Error("Группа не выбрана")
            isRefreshing = false
            return
        }

        hasInitializedLoad = true
        lastLoadedGroupId = groupId
        lastLoadedZachetka = savedZachetka

        viewModelScope.launch {
            if (!forceRefresh) {
                // Строгий Cache-First (чтение из Room и парсинг JSON вне Main-потока)
                val cachedEntity = ratingRepository.getCachedOrLatestRating(groupId, savedZachetka, yearId, semId)
                if (cachedEntity != null) {
                    val parsed = withContext(Dispatchers.Default) {
                        parseCachedEntity(cachedEntity, savedZachetka)
                    }
                    if (parsed != null) {
                        applyParsedCache(parsed)
                        isRefreshing = false
                        AppLogger.d("RATING", "Отображен строгий кэш БРС для ${parsed.student?.zachetka}")

                        val isStale = (System.currentTimeMillis() - cachedEntity.updatedAt) > RATING_STALE_TTL_MS
                        val cachedUrl = parsed.student?.detailUrl.orEmpty()
                        val isLegacy = cachedUrl.isNotBlank() && !cachedUrl.startsWith(RatingRepository.RATING_API_BASE)
                        if (isStale || isLegacy) {
                            // Stale-while-revalidate в фоне без спиннера
                            loadRating(forceRefresh = true, yearId = parsed.resolvedYearId, semId = parsed.resolvedSemId, silentRefresh = true)
                        }
                        return@launch
                    }
                }
            }

            if (!silentRefresh) {
                isRefreshing = true
                refreshStatusText = "Данные обновлены"
                refreshIsError = false
            }

            try {
                val groupUrl = ratingRepository.buildGroupUrl(groupId, groupName, yearId, semId)
                AppLogger.d("RATING", "Запрос рейтинга группы: $groupUrl")

                val ratingPage = withTimeoutOrNull(12_000L) {
                    ratingRepository.parseGroupList(groupUrl)
                }

                if (ratingPage == null) {
                    AppLogger.e("RATING", "ТАЙМАУТ СЕТЕВОГО ЗАПРОСА РЕЙТИНГА (12с)")
                    if (!silentRefresh) {
                        refreshStatusText = "Нет сети — показан кэш"
                        refreshIsError = true
                        isRefreshing = false
                    }
                    if (uiState !is RatingUiState.Success) {
                        uiState = RatingUiState.Error("Превышено время ожидания сети")
                    }
                    return@launch
                }

                val students = ratingPage.students
                val activeYearId = yearId ?: ratingPage.availableYears.find { it.isSelected }?.id ?: selectedYearId
                val activeSemId = semId ?: ratingPage.availableSemesters.find { it.isSelected }?.id ?: selectedSemId

                selectedYearId = activeYearId
                selectedSemId = activeSemId

                val previousSuccess = uiState as? RatingUiState.Success

                val years = if (ratingPage.availableYears.isNotEmpty()) {
                    ratingPage.availableYears.map { it.copy(isSelected = it.id == activeYearId) }
                } else {
                    previousSuccess?.availableYears?.map { it.copy(isSelected = it.id == activeYearId) } ?: emptyList()
                }

                val semesters = if (ratingPage.availableSemesters.isNotEmpty()) {
                    ratingPage.availableSemesters.map { it.copy(isSelected = it.id == activeSemId) }
                } else {
                    previousSuccess?.availableSemesters?.map { it.copy(isSelected = it.id == activeSemId) } ?: emptyList()
                }

                if (students.isEmpty()) {
                    if (forceRefresh && previousSuccess?.student != null && yearId == selectedYearId && semId == selectedSemId) {
                        if (!silentRefresh) isRefreshing = false
                        return@launch
                    }
                    if (forceRefresh && (yearId != null || semId != null)) {
                        val fallbackUrl = ratingRepository.buildGroupUrl(groupId, groupName, null, null)
                        val fallbackPage = ratingRepository.parseGroupList(fallbackUrl)
                        if (fallbackPage.students.isNotEmpty()) {
                            val activeFallbackYearId = fallbackPage.availableYears.find { it.isSelected }?.id
                            val activeFallbackSemId = fallbackPage.availableSemesters.find { it.isSelected }?.id
                            selectedYearId = activeFallbackYearId
                            selectedSemId = activeFallbackSemId

                            val fallbackSelectedStudent = if (savedZachetka.isNotBlank()) {
                                fallbackPage.students.find { it.zachetka.equals(savedZachetka, ignoreCase = true) } ?: fallbackPage.students.first()
                            } else {
                                fallbackPage.students.first()
                            }

                            val fallbackSubjects = ratingRepository.parseStudentSubjects(fallbackSelectedStudent.detailUrl)
                            val fallbackCache = ratingRepository.getCachedOrLatestRating(groupId, fallbackSelectedStudent.zachetka, activeFallbackYearId ?: "", activeFallbackSemId ?: "")

                            val fallbackPointsMap = if (fallbackCache != null) {
                                withContext(Dispatchers.Default) {
                                    runCatching {
                                        gson.fromJson<Map<String, List<ControlPoint>>>(fallbackCache.controlPointsJson, POINTS_MAP_TYPE)
                                    }.getOrDefault(emptyMap())
                                }
                            } else emptyMap()

                            _subjectControlPoints.value = fallbackPointsMap

                            val cacheEntity = withContext(Dispatchers.Default) {
                                RatingEntity(
                                    groupId = groupId,
                                    zachetka = fallbackSelectedStudent.zachetka,
                                    yearId = activeFallbackYearId ?: "",
                                    semId = activeFallbackSemId ?: "",
                                    studentJson = gson.toJson(fallbackSelectedStudent),
                                    subjectsJson = gson.toJson(fallbackSubjects),
                                    studentsListJson = gson.toJson(fallbackPage.students),
                                    availableYearsJson = gson.toJson(fallbackPage.availableYears),
                                    availableSemestersJson = gson.toJson(fallbackPage.availableSemesters),
                                    controlPointsJson = gson.toJson(fallbackPointsMap),
                                    updatedAt = System.currentTimeMillis()
                                )
                            }
                            ratingRepository.saveCachedRating(cacheEntity)

                            uiState = RatingUiState.Success(
                                student = fallbackSelectedStudent,
                                subjects = fallbackSubjects,
                                studentsList = fallbackPage.students,
                                availableYears = fallbackPage.availableYears,
                                availableSemesters = fallbackPage.availableSemesters
                            )
                            if (!silentRefresh) isRefreshing = false
                            return@launch
                        }
                    }

                    uiState = RatingUiState.Success(
                        student = null,
                        subjects = emptyList(),
                        studentsList = emptyList(),
                        availableYears = years,
                        availableSemesters = semesters
                    )
                    if (!silentRefresh) isRefreshing = false
                    return@launch
                }

                // Не сохраняем чужую зачётку автоматически в SharedPreferences — только для отображения, пока пользователь сам не выберет её!
                val selectedStudent = if (savedZachetka.isNotBlank()) {
                    students.find { it.zachetka.equals(savedZachetka, ignoreCase = true) } ?: students.first()
                } else {
                    students.first()
                }

                AppLogger.d("RATING", "Запрос рейтинга студента: ${selectedStudent.zachetka} -> ${selectedStudent.detailUrl}")
                val subjects = ratingRepository.parseStudentSubjects(selectedStudent.detailUrl)

                val previousCache = ratingRepository.getCachedOrLatestRating(groupId, selectedStudent.zachetka, activeYearId ?: "", activeSemId ?: "")
                val mergedPointsMap = if (previousCache != null) {
                    withContext(Dispatchers.Default) {
                        runCatching {
                            gson.fromJson<Map<String, List<ControlPoint>>>(previousCache.controlPointsJson, POINTS_MAP_TYPE)
                        }.getOrDefault(emptyMap())
                    }
                } else emptyMap()

                _subjectControlPoints.value = mergedPointsMap

                // Показываем экран БРС СРАЗУ после получения списка дисциплин, не блокируясь на 10-20 запросах КТ!
                uiState = RatingUiState.Success(
                    student = selectedStudent,
                    subjects = subjects,
                    studentsList = students,
                    availableYears = years,
                    availableSemesters = semesters
                )
                if (!silentRefresh) {
                    isRefreshing = false
                }

                val initialEntity = withContext(Dispatchers.Default) {
                    RatingEntity(
                        groupId = groupId,
                        zachetka = selectedStudent.zachetka,
                        yearId = activeYearId ?: "",
                        semId = activeSemId ?: "",
                        studentJson = gson.toJson(selectedStudent),
                        subjectsJson = gson.toJson(subjects),
                        studentsListJson = gson.toJson(students),
                        availableYearsJson = gson.toJson(years),
                        availableSemestersJson = gson.toJson(semesters),
                        controlPointsJson = gson.toJson(mergedPointsMap),
                        updatedAt = System.currentTimeMillis()
                    )
                }
                ratingRepository.saveCachedRating(initialEntity)
                cleanupLegacyInstantCache(groupId)

                // Контрольные точки подгружаются асинхронно с лимитом 4 одновременных запроса
                fetchAndPersistControlPointsAsync(
                    groupId = groupId,
                    student = selectedStudent,
                    subjects = subjects,
                    students = students,
                    years = years,
                    semesters = semesters,
                    activeYearId = activeYearId ?: "",
                    activeSemId = activeSemId ?: "",
                    basePointsMap = mergedPointsMap
                )
            } catch (e: Exception) {
                AppLogger.e("RATING", "Ошибка загрузки рейтинга: ${e.message}", e)
                val previousSuccess = uiState as? RatingUiState.Success
                if (!silentRefresh) {
                    refreshStatusText = "Нет сети — показан кэш"
                    refreshIsError = true
                }
                if (previousSuccess?.student == null) {
                    uiState = RatingUiState.Error(e.message ?: "Ошибка подключения к порталу БРС")
                }
            }

            if (!silentRefresh) {
                isRefreshing = false
            }
        }
    }

    fun selectStudent(student: StudentRating) {
        prefs.edit().putString("selected_zachetka", student.zachetka).apply()
        lastLoadedZachetka = student.zachetka
        loadRating(forceRefresh = false)
    }

    fun selectPeriod(yearId: String, semId: String) {
        selectedYearId = yearId
        selectedSemId = semId
        loadRating(forceRefresh = false, yearId = yearId, semId = semId)
    }

    fun fetchControlPointsForSubject(subject: SubjectScore) {
        val detailUrl = subject.detailUrl
        if (detailUrl.isBlank()) return
        if (_subjectControlPoints.value.containsKey(detailUrl)) return

        viewModelScope.launch {
            _loadingControlPoints.value = _loadingControlPoints.value + detailUrl
            try {
                val points = ratingRepository.parseControlPoints(detailUrl)
                val newMap = _subjectControlPoints.value + (detailUrl to points)
                _subjectControlPoints.value = newMap

                val groupId = prefs.getString("selected_group_id", null)?.trim().orEmpty()
                val zachetka = (uiState as? RatingUiState.Success)?.student?.zachetka
                    ?: prefs.getString("selected_zachetka", "").orEmpty()
                if (groupId.isNotEmpty()) {
                    val cachedEntity = ratingRepository.getCachedOrLatestRating(groupId, zachetka, selectedYearId, selectedSemId)
                    if (cachedEntity != null) {
                        val updatedEntity = withContext(Dispatchers.Default) {
                            cachedEntity.copy(
                                controlPointsJson = gson.toJson(newMap),
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        ratingRepository.saveCachedRating(updatedEntity)
                    }
                }
            } catch (e: Exception) {
                AppLogger.e("RATING", "Ошибка загрузки КТ: ${e.message}")
            } finally {
                _loadingControlPoints.value = _loadingControlPoints.value - detailUrl
            }
        }
    }
}

class RatingViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val database = AppDatabase.getDatabase(application)
        val repo = RatingRepository(database.ratingDao(), application)
        return RatingViewModel(repo, application) as T
    }
}
