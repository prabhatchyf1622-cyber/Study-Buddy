package com.example.data.model

data class SyllabusCatalog(
    val contentVersion: Int,
    val academicYear: String,
    val board: String,
    val classes: List<ClassSyllabus>
)

data class ClassSyllabus(
    val classLevel: Int,
    val subjects: List<BundledSubject>
)

data class BundledSubject(
    val subjectId: String,
    val subjectName: String,
    val colorKey: String,
    val iconKey: String,
    val chapters: List<BundledChapter>
)

data class BundledChapter(
    val chapterId: String,
    val order: Int,
    val title: String,
    val summary: String
)

enum class QuestionType {
    MCQ, SHORT, LONG;

    companion object {
        fun fromRaw(raw: String?): QuestionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHORT
    }
}

data class QuestionOption(
    val id: String,
    val text: String
)

data class BundledQuestion(
    val id: String,
    val classLevel: Int,
    val subjectId: String,
    val chapterId: String,
    val type: QuestionType,
    val difficulty: String,
    val prompt: String,
    val options: List<QuestionOption> = emptyList(),
    val correctOptionId: String? = null,
    val acceptedAnswers: List<String> = emptyList(),
    val numericAnswer: Double? = null,
    val numericTolerance: Double? = null,
    val modelAnswer: String? = null,
    val rubricPoints: List<String> = emptyList(),
    val explanation: String = "",
    val reviewStatus: String = "approved",
    val isCustom: Boolean = false
)

data class QuestionBankCatalog(
    val contentVersion: Int,
    val board: String,
    val questions: List<BundledQuestion>
)
