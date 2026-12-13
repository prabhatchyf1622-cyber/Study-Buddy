package com.example.data.content

import android.content.Context
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.BundledSubject
import com.example.data.model.ClassSyllabus
import com.example.data.model.QuestionBankCatalog
import com.example.data.model.QuestionOption
import com.example.data.model.QuestionType
import com.example.data.model.SyllabusCatalog
import org.json.JSONObject

class ContentRepository(private val context: Context) {

    @Volatile
    private var cachedSyllabus: SyllabusCatalog? = null

    @Volatile
    private var cachedQuestionBank: QuestionBankCatalog? = null

    fun loadSyllabus(): SyllabusCatalog {
        cachedSyllabus?.let { return it }
        val jsonText = context.assets.open("syllabus.json").bufferedReader().use { it.readText() }
        val parsed = parseSyllabusJson(jsonText)
        cachedSyllabus = parsed
        return parsed
    }

    fun loadApprovedQuestionBank(): QuestionBankCatalog {
        cachedQuestionBank?.let { return it }
        val jsonText = context.assets.open("question_bank.json").bufferedReader().use { it.readText() }
        val parsed = parseQuestionBankJson(jsonText)
        cachedQuestionBank = parsed
        return parsed
    }

    fun getSubjectsForClass(classLevel: Int): List<BundledSubject> =
        loadSyllabus().classes.firstOrNull { it.classLevel == classLevel }?.subjects.orEmpty()

    fun getChaptersForSubject(subjectId: String): List<BundledChapter> =
        loadSyllabus().classes
            .flatMap { it.subjects }
            .firstOrNull { it.subjectId == subjectId }
            ?.chapters
            .orEmpty()

    fun getApprovedQuestionsForSubject(subjectId: String): List<BundledQuestion> =
        loadApprovedQuestionBank().questions.filter {
            it.reviewStatus == "approved" && it.subjectId == subjectId
        }

    fun getApprovedQuestionsForSubjects(subjectIds: Set<String>): List<BundledQuestion> =
        loadApprovedQuestionBank().questions.filter {
            it.reviewStatus == "approved" && it.subjectId in subjectIds
        }

    companion object {
        fun parseSyllabusJson(jsonText: String): SyllabusCatalog {
            val root = JSONObject(jsonText)
            val classesArray = root.getJSONArray("classes")
            val classes = buildList {
                for (i in 0 until classesArray.length()) {
                    val classObj = classesArray.getJSONObject(i)
                    val classLevel = classObj.getInt("classLevel")
                    val subjectsArray = classObj.getJSONArray("subjects")
                    val subjects = buildList {
                        for (j in 0 until subjectsArray.length()) {
                            val subObj = subjectsArray.getJSONObject(j)
                            val chaptersArray = subObj.getJSONArray("chapters")
                            val chapters = buildList {
                                for (k in 0 until chaptersArray.length()) {
                                    val chObj = chaptersArray.getJSONObject(k)
                                    add(
                                        BundledChapter(
                                            chapterId = chObj.getString("chapterId"),
                                            order = chObj.getInt("order"),
                                            title = chObj.getString("title"),
                                            summary = chObj.optString("summary", "")
                                        )
                                    )
                                }
                            }.sortedBy { it.order }
                            add(
                                BundledSubject(
                                    subjectId = subObj.getString("subjectId"),
                                    subjectName = subObj.getString("subjectName"),
                                    colorKey = subObj.optString("colorKey", "cobalt"),
                                    iconKey = subObj.optString("iconKey", "book"),
                                    chapters = chapters
                                )
                            )
                        }
                    }
                    add(ClassSyllabus(classLevel = classLevel, subjects = subjects))
                }
            }
            return SyllabusCatalog(
                contentVersion = root.getInt("contentVersion"),
                academicYear = root.getString("academicYear"),
                board = root.getString("board"),
                classes = classes
            )
        }

        fun parseQuestionBankJson(jsonText: String): QuestionBankCatalog {
            val root = JSONObject(jsonText)
            val questionsArray = root.getJSONArray("questions")
            val questions = buildList {
                for (i in 0 until questionsArray.length()) {
                    val qObj = questionsArray.getJSONObject(i)
                    val reviewStatus = qObj.optString("reviewStatus", "draft")
                    if (reviewStatus != "approved") continue

                    val optionsList = buildList {
                        val arr = qObj.optJSONArray("options")
                        if (arr != null) {
                            for (o in 0 until arr.length()) {
                                val opt = arr.getJSONObject(o)
                                add(QuestionOption(id = opt.getString("id"), text = opt.getString("text")))
                            }
                        }
                    }
                    val acceptedList = buildList {
                        val arr = qObj.optJSONArray("acceptedAnswers")
                        if (arr != null) {
                            for (a in 0 until arr.length()) add(arr.getString(a))
                        }
                    }
                    val rubricList = buildList {
                        val arr = qObj.optJSONArray("rubricPoints")
                        if (arr != null) {
                            for (r in 0 until arr.length()) add(arr.getString(r))
                        }
                    }
                    add(
                        BundledQuestion(
                            id = qObj.getString("id"),
                            classLevel = qObj.getInt("classLevel"),
                            subjectId = qObj.getString("subjectId"),
                            chapterId = qObj.getString("chapterId"),
                            type = QuestionType.fromRaw(qObj.getString("type")),
                            difficulty = qObj.optString("difficulty", "medium"),
                            prompt = qObj.getString("prompt"),
                            options = optionsList,
                            correctOptionId = qObj.optString("correctOptionId").takeIf { it.isNotBlank() },
                            acceptedAnswers = acceptedList,
                            numericAnswer = if (qObj.has("numericAnswer") && !qObj.isNull("numericAnswer")) {
                                qObj.getDouble("numericAnswer")
                            } else null,
                            numericTolerance = if (qObj.has("numericTolerance") && !qObj.isNull("numericTolerance")) {
                                qObj.getDouble("numericTolerance")
                            } else null,
                            modelAnswer = qObj.optString("modelAnswer").takeIf { it.isNotBlank() },
                            rubricPoints = rubricList,
                            explanation = qObj.optString("explanation", ""),
                            reviewStatus = reviewStatus,
                            isCustom = false
                        )
                    )
                }
            }
            return QuestionBankCatalog(
                contentVersion = root.getInt("contentVersion"),
                board = root.getString("board"),
                questions = questions
            )
        }
    }
}
