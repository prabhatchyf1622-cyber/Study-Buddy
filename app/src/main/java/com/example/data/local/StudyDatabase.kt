package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.ai.model.AiChatMessageEntity
import com.example.ai.model.AiChatSessionEntity
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.CustomQuestion
import com.example.data.model.EarnedBadge
import com.example.data.model.ExamEntry
import com.example.data.model.FocusSessionRecord
import com.example.data.model.HomeworkItem
import com.example.data.model.MockAttempt
import com.example.data.model.PracticeSession
import com.example.data.model.StudentSubject
import com.example.data.model.StudyNote
import com.example.data.model.TimetableEntry
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class StudyTypeConverters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        val arr = JSONArray()
        value?.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(arr.optString(i))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromStringMapList(value: List<Map<String, String>>?): String {
        val arr = JSONArray()
        value?.forEach { map ->
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toStringMapList(raw: String?): List<Map<String, String>> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val map = mutableMapOf<String, String>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        map[key] = obj.optString(key)
                    }
                    add(map)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromAnyMapList(value: List<Map<String, Any>>?): String {
        val arr = JSONArray()
        value?.forEach { map ->
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toAnyMapList(raw: String?): List<Map<String, Any>> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val map = mutableMapOf<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val v = obj.opt(key)
                        if (v != null && v != JSONObject.NULL) {
                            map[key] = v
                        }
                    }
                    add(map)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface StudyDao {

    @Query("SELECT * FROM user_profile WHERE id = 'main' LIMIT 1")
    fun observeProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 'main' LIMIT 1")
    suspend fun getProfileOnce(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    @Query("SELECT * FROM subjects WHERE archived = 0 ORDER BY sortOrder ASC")
    fun observeActiveSubjects(): Flow<List<StudentSubject>>

    @Query("SELECT * FROM subjects")
    suspend fun getAllSubjectsOnce(): List<StudentSubject>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(subject: StudentSubject)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubjects(subjects: List<StudentSubject>)

    @Query("UPDATE subjects SET archived = :archived, updatedAtMillis = :updatedAt WHERE subjectId = :subjectId")
    suspend fun setSubjectArchived(subjectId: String, archived: Boolean, updatedAt: Long)

    @Query("SELECT * FROM homework ORDER BY dueDate ASC")
    fun observeHomework(): Flow<List<HomeworkItem>>

    @Query("SELECT * FROM homework WHERE id = :id LIMIT 1")
    suspend fun getHomeworkById(id: String): HomeworkItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomework(item: HomeworkItem)

    @Query("DELETE FROM homework WHERE id = :id")
    suspend fun deleteHomeworkById(id: String)

    @Query("SELECT * FROM timetable_entries ORDER BY dayOfWeek ASC, periodIndex ASC")
    fun observeTimetable(): Flow<List<TimetableEntry>>

    @Query("SELECT * FROM timetable_entries WHERE id = :id LIMIT 1")
    suspend fun getTimetableById(id: String): TimetableEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimetableEntry(entry: TimetableEntry)

    @Query("DELETE FROM timetable_entries WHERE id = :id")
    suspend fun deleteTimetableEntryById(id: String)

    @Query("SELECT * FROM custom_questions ORDER BY createdAtMillis DESC")
    fun observeCustomQuestions(): Flow<List<CustomQuestion>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomQuestion(question: CustomQuestion)

    @Query("DELETE FROM custom_questions WHERE id = :id")
    suspend fun deleteCustomQuestionById(id: String)

    @Query("SELECT * FROM practice_sessions ORDER BY localPracticeDate DESC, completedAtMillis DESC")
    fun observePracticeSessions(): Flow<List<PracticeSession>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPracticeSession(session: PracticeSession)

    @Query("SELECT * FROM exams ORDER BY examDate ASC")
    fun observeExams(): Flow<List<ExamEntry>>

    @Query("SELECT * FROM exams WHERE id = :id LIMIT 1")
    suspend fun getExamById(id: String): ExamEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExam(exam: ExamEntry)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun deleteExamById(id: String)

    @Query("SELECT * FROM mock_attempts ORDER BY completedAtMillis DESC")
    fun observeMockAttempts(): Flow<List<MockAttempt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMockAttempt(attempt: MockAttempt)

    @Query("SELECT * FROM notes ORDER BY updatedAtMillis DESC")
    fun observeNotes(): Flow<List<StudyNote>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): StudyNote?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: StudyNote)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("SELECT * FROM chapter_progress")
    fun observeChapterProgress(): Flow<List<ChapterProgressRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapterProgress(record: ChapterProgressRecord)

    @Query("SELECT * FROM badges")
    fun observeBadges(): Flow<List<EarnedBadge>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBadges(badges: List<EarnedBadge>)

    @Query("SELECT * FROM focus_sessions ORDER BY completedAtMillis DESC")
    fun observeFocusSessions(): Flow<List<FocusSessionRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusSession(record: FocusSessionRecord)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearFocusSessions()

    @Query("DELETE FROM user_profile")
    suspend fun clearProfile()

    @Query("DELETE FROM subjects")
    suspend fun clearSubjects()

    @Query("DELETE FROM homework")
    suspend fun clearHomework()

    @Query("DELETE FROM timetable_entries")
    suspend fun clearTimetable()

    @Query("DELETE FROM custom_questions")
    suspend fun clearCustomQuestions()

    @Query("DELETE FROM practice_sessions")
    suspend fun clearPracticeSessions()

    @Query("DELETE FROM exams")
    suspend fun clearExams()

    @Query("DELETE FROM mock_attempts")
    suspend fun clearMockAttempts()

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Query("DELETE FROM chapter_progress")
    suspend fun clearChapterProgress()

    @Query("DELETE FROM badges")
    suspend fun clearBadges()
}

@Dao
interface AiChatDao {

    @Query("SELECT * FROM ai_chat_sessions WHERE studentId = :studentId ORDER BY isSaved DESC, updatedAtMillis DESC")
    fun observeSessions(studentId: String): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_sessions WHERE id = :sessionId AND studentId = :studentId LIMIT 1")
    suspend fun getSessionById(sessionId: String, studentId: String): AiChatSessionEntity?

    @Query("SELECT * FROM ai_chat_sessions WHERE studentId = :studentId ORDER BY updatedAtMillis DESC LIMIT 1")
    suspend fun getLatestSession(studentId: String): AiChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: AiChatSessionEntity)

    @androidx.room.Update
    suspend fun updateSession(session: AiChatSessionEntity)

    @Query("DELETE FROM ai_chat_sessions WHERE id = :sessionId AND studentId = :studentId")
    suspend fun deleteSession(sessionId: String, studentId: String)

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId AND studentId = :studentId ORDER BY createdAtMillis ASC")
    fun observeMessages(sessionId: String, studentId: String): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId AND studentId = :studentId ORDER BY createdAtMillis ASC")
    suspend fun getMessagesOnce(sessionId: String, studentId: String): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: AiChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages WHERE studentId = :studentId")
    suspend fun clearMessagesForStudent(studentId: String)

    @Query("DELETE FROM ai_chat_sessions WHERE studentId = :studentId")
    suspend fun clearSessionsForStudent(studentId: String)
}

@Database(
    entities = [
        UserProfile::class,
        StudentSubject::class,
        HomeworkItem::class,
        TimetableEntry::class,
        CustomQuestion::class,
        PracticeSession::class,
        ExamEntry::class,
        MockAttempt::class,
        StudyNote::class,
        ChapterProgressRecord::class,
        EarnedBadge::class,
        FocusSessionRecord::class,
        AiChatSessionEntity::class,
        AiChatMessageEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(StudyTypeConverters::class)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao
    abstract fun aiChatDao(): AiChatDao

    companion object {
        @Volatile
        private var INSTANCE: StudyDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_sessions` (
                        `id` TEXT NOT NULL,
                        `studentId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `classLevel` INTEGER NOT NULL,
                        `activeSubjectId` TEXT,
                        `activeSubjectName` TEXT,
                        `activeChapterId` TEXT,
                        `activeChapterTitle` TEXT,
                        `lastTopicSummary` TEXT,
                        `lastIntentKey` TEXT,
                        `pendingClarificationTopic` TEXT,
                        `preferredLanguageCode` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` TEXT NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `studentId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `detectedIntentKey` TEXT NOT NULL,
                        `verificationStatusKey` TEXT NOT NULL,
                        `toolRecordsJson` TEXT NOT NULL,
                        `clarificationOptions` TEXT NOT NULL,
                        `isSamplePlaceholder` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sessionId`) REFERENCES `ai_chat_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_sessionId` ON `ai_chat_messages` (`sessionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_studentId` ON `ai_chat_messages` (`studentId`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `isSaved` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `hasCustomTitle` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `lastMessagePreview` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `messageCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `savedAtMillis` INTEGER")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` TEXT NOT NULL,
                        `subjectId` TEXT NOT NULL,
                        `subjectName` TEXT NOT NULL,
                        `modeKey` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `goalText` TEXT NOT NULL,
                        `completedDate` TEXT NOT NULL,
                        `completedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE `user_profile` SET `themeMode` = 'light' WHERE `themeMode` = 'system'")
            }
        }

        fun getInstance(context: Context): StudyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyDatabase::class.java,
                    "study_buddy.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
