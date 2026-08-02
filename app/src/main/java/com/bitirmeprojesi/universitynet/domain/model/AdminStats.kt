package com.bitirmeprojesi.universitynet.domain.model

/**
 * Admin paneli istatistikleri — UI modeli (ağ DTO'sundan sade, @SerializedName taşımaz).
 * StatsDto → AdminStats eşlemesi AcademicRepository'de yapılır (ağ şeklini UI'dan ayırır).
 */
data class AdminStats(
    val faculties: Int,
    val departments: Int,
    val courses: Int,
    val enrollments: Int,
    val teacherAssignments: Int,
    val registeredStudents: Int,
    val registeredTeachers: Int,
)
