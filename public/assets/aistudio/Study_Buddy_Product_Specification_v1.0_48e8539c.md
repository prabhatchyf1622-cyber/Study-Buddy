# Student Study App: Product Documentation

Parts 1–14 · Product requirements and implementation specification · Version 1.0 · MVP budget: ₹0

## 1. Overview

A personal study app for students in Standard 9 and 10. Each student uses it on their own phone to keep track of homework, practice questions every day, prepare for assessments, and keep their notes. The goal is to make these everyday study tasks easier by putting them all in one place.

## 2. The problem

Students in 9th and 10th find it hard to stay on top of four things: completing homework, keeping notes, preparing for assessments, and practising questions daily. This app brings all four together in one simple tool.

## 3. Who it is for

- Students in Standard 9 and 10.
- Used individually: one student, one account.
- Most students use Android phones, so Android is the first platform.

## 4. Key decisions so far

- **Individual app, not a group app.** Nothing a student does is shown to any other student.
- **Private student data.** Account-backed records are stored in Firestore under the student UID. Recovery on another device requires successful linking to a permanent sign-in provider. An unlinked anonymous account and local attachments are not guaranteed to be recoverable if the app is removed or the phone is lost.
- **Native Android app first.**
- **No sign-in screen on first use.** Firebase Anonymous Authentication creates an installation-scoped account. Settings may offer optional Google credential linking to the existing anonymous account. The app must clearly show whether linking succeeded. Until it succeeds, data is not safely recoverable on another device.
- **Works offline for supported cached database records and local-only files.** Firestore queues supported writes for later synchronization. Feature-specific limits and sync states are defined in Part 8.
- **Tool-agnostic documentation.** The documents are written so that any AI coding tool can use them.

* **CBSE and NCERT syllabus.** The app follows a selected CBSE academic-year syllabus for Class 9 and Class 10. The exact academic year and syllabus content must be supplied and verified before release.
* **MVP syllabus source:** a versioned local JSON asset bundled with the app. This guarantees first launch and syllabus browsing without network access. Updating the syllabus requires a reviewed app/content release in v1.0; a future remote content service is deferred.

## 5. Priorities

1. Homework tracking
2. Daily practice questions
3. Assessments and test prep
4. Notes

The extra features (section 6.5) come after these four.

## 6. Features

### 6.1 Homework tracker (priority 1)

- Add homework with subject, description, and due date.
- Reminders before the due date.
- Mark homework as done and see progress.
- Attach a photo of the question or notebook page.
- Organize by subject and a weekly timetable.

* Reminders arrive twice: the evening before the due date and the morning of the due date.

### 6.2 Daily practice questions (priority 2)

- A ready-made question bank organized by subject and chapter.
- Students can add their own questions.
- AI-generated questions are **not included in the ₹0 MVP**. The MVP uses an original, reviewed, bundled question bank.
- A daily practice set contains five questions selected from the available reviewed question bank. The selection rule is specified in Part 12.

* The first content release covers Maths and Science. Other subjects are added only after their questions are authored, checked and packaged. AI-generated content is excluded from v1.0.
* (Proposed) Questions are written originally or generated; NCERT textbook text and exercise questions are not copied, because they are copyrighted.

- All question types are supported from the start: multiple choice, short answers, and long written answers.
- For long answers, the student sees a model answer and self-assesses using a simple rubric. No AI grading or feedback is included in the ₹0 MVP.
- Multiple-choice answers are marked automatically. Short answers use authored accepted variants and documented normalization rules; no semantic AI marking is included.
- All MVP practice uses bundled/cached question content and works offline after initial app setup. No AI feature is present.

### 6.3 Assessments and test prep (priority 3)

- Track exam dates and syllabus.
- Timed mock tests.
- Record marks and see progress over time.
- Revision plan before exams.

### 6.4 Notes (priority 4)

Each student's notes are private and for their own use.

- Typed notes organized by subject and chapter.
- Local photo attachments (stored on-device only; excluded from cloud backup).
- Voice notes are deferred from the first MVP unless local recording, playback, permission, storage, deletion and accessibility tests are completed.
- Search across all notes.

### 6.5 Extra features

- Study streaks and badges.
- Study timer / focus mode.
- Offline use is limited to the explicit support matrix in Part 8. Cloud-backed records synchronize when connectivity returns; local attachments remain on that device.
- Dark mode and themes.

### 6.6 Account

- No sign-in screen; the app creates an account automatically in the background when it first opens.
  - (Proposed) An optional "Back up my data" button in Settings lets a student link a Google account, so their data can be restored if they lose their phone or get a new one.
- Each student can see only their own data.
- (Proposed) Option to delete the account and all data.

* On first setup, the student picks their class (9 or 10) and subjects from the bundled, versioned syllabus.
* (Proposed) The student can add a subject that is not in the list, and can move from Class 9 to Class 10 later without losing their data.

## 7. Out of scope for now

- Sharing, groups, class feeds, chat, or anything where students see each other's activity.
- Teacher or parent accounts.
- (Proposed) iPhone version, possibly later.

## 8. Draft release phases

Proposed order, to be finalized in the build roadmap (Part 5).

1. **Phase 1:** Anonymous account bootstrap, setup, homework tracker, reminders, timetable and dark mode.
2. **Phase 2:** Daily practice with the question bank and students' own questions, streaks.
3. **Phase 3:** Assessments: exam dates, marks, revision plan, mock tests.
4. **Phase 4:** Notes: typed notes, search and optional device-local photo attachments; voice notes deferred.
5. **Phase 5:** Focus timer, additional polish, deletion/export verification and release checks. AI and paid cloud services are outside v1.0.

## 9. Privacy and safety (draft)

- Each student's data is private. Nothing is shared with other students.
- Collect only what is needed: anonymous Firebase UID, chosen class/subjects, and study data. Do not collect a phone number, date of birth, school name, precise location, contacts or advertising identifiers in the MVP.
- Optional photos are stored locally in app-private storage only; no voice notes or cloud file storage are included in v1.0.
- Many users will be school students under 18, so check the current data protection rules for children's data before releasing the app beyond a small test group.

## 10. Costs to plan for

- The ₹0 MVP excludes SMS/phone OTP, server-side AI, Cloud Functions, Firebase Cloud Storage uploads and paid third-party services. Firestore use remains subject to current Spark quotas and Google/Firebase terms; exceeding limits may require stopping use, reducing usage or obtaining adult approval for a future budget. Local files use device storage.

## 11. Open questions

- Check Play Store name availability for "Study Buddy" before release, since it is a common app name.
- (Resolved) Chapters are covered in the textbook's own order, starting from Chapter 1 of Maths and Science.
- (Resolved) You write the first batch of questions yourself to start, with 5 questions in each day's practice set; friends can contribute more once Phase 2 is live.
- **Deferred:** no AI-generated questions are shown in v1.0. All bundled questions must be reviewed before release.
- (By design) Which AI tool builds the app is left open on purpose; Part 6 is written to work with any of them.
- **Resolved for v1.0:** strict ₹0 MVP. Use Firebase Spark-compatible services only (Anonymous Authentication and Firestore within applicable quotas). Do not enable Blaze billing, Cloud Storage, Cloud Functions, paid APIs, or AI. Any future change requires a separately approved budget and revised specification.

## 12. What comes next

- Part 2: Screens and user flows
- Part 3: Tech plan and architecture
- Part 4: Data model and APIs
- Part 5: Build roadmap
- Part 6: AI build guide, ready to hand to any AI tool

## Part 2: Screens and user flows

This part describes every screen in the app and how a student moves between them. The app is organized by subject, not by feature.

### 2.1 Navigation: Subject Shelves

The app has no bottom tab bar. The Home screen is a shelf of subject cards, and each subject opens its own page with that subject's homework, practice, tests, and notes.

- A **Today** strip at the top of Home shows what needs attention now.
- Each subject card shows what is due for that subject.
- A **Quick add** button on Home adds homework or a note without opening a subject first.
- (Proposed) A short first-time tour explains the layout, because it is not the usual tab bar.
- (Proposed) Profile and settings open from an icon at the top of Home.

* Timetable and Progress open from two small icons at the top of Home.

### 2.2 Screen list

| Screen | Purpose | Key contents |
| --- | --- | --- |
| Account bootstrap | Anonymous account is created automatically | No sign-in screen; show a recoverability notice until Google linking succeeds |
| Setup | Choose class and subjects | Class 9 or 10, subject list from the CBSE syllabus, add your own subject |
| Home | Daily dashboard and subject shelf | Today strip, streak, subject cards, Quick add |
| Subject page | Everything for one subject | Homework, Practice, Tests, Notes, Chapters |
| Homework list | Track homework | Due dates, done tick, photo, reminder |
| Add homework | Create a homework item | Subject, description, due date, reminder, photo |
| Practice | Daily questions | Daily set, question screen, result, own questions; no AI generation |
| Tests | Exams and mock tests | Exam dates, syllabus checklist, timed mock test, marks and progress, revision plan |
| Notes | A subject's notes | Typed notes, local photo attachments if implemented, search, grouped by chapter |
| Timetable | Weekly timetable | Subjects by day and period |
| Progress | Streaks, badges, marks, homework completion | Charts and badge list |
| Focus timer | Study timer | Timer, subject picker |
| Settings | Account and app options | Dark mode and themes, reminders, delete account |

### 2.3 Main flows

- **First time:** Open the app directly (no sign-in screen), choose class, choose subjects, see the short tour, arrive at Home.
- **Add homework:** Home, Quick add, Homework, pick subject, add description, due date, optional photo and reminder, Save. The item appears in the Today strip and on the subject page.
- **Finish homework:** Tick the item as done in the Today strip or on the subject page. Progress updates.
- **Daily practice:** Home, Today's practice, answer the questions, see the results. The streak updates.
- **Prepare for a test:** Subject page, Tests, pick the exam, check the syllabus list and revision plan, take a timed mock test, save the marks.
- **Save a note:** Subject page, Notes, write a note, add a photo, or record a voice note, choose the chapter, Save. Search works across all notes.

### 2.4 Home screen

- The Today strip shows homework due today and soon, today's practice questions, upcoming exams, and the study streak.
- Subject cards show the subject name, an icon, and a short status such as "2 due".
- A dashed Add subject card lets a student add a subject that is not in the list.
- Tapping a subject card opens that subject's page.

### 2.5 Subject page

- Four tiles: Homework, Practice, Tests, and Notes, each with a short status line.
- A Chapters row opens the CBSE chapters for that subject.
- (Proposed) Chapters can be marked as studied, which feeds the revision plan.

* The Focus timer opens from inside a subject page, so it knows which subject the student is studying.

### 2.6 Open questions for screens

- (Resolved) The Progress screen shows the streak first, then marks over time, then homework completion below it.
- (Resolved) Reminders default to 7 PM the evening before and 7 AM the morning of, and a student can change both times in Settings.
- **Superseded:** conflict behavior is defined in Part 8.3; do not rely on an undocumented default last-save-wins assumption.

## Part 3: Tech plan and architecture

The app is a native Android app written in Kotlin with Jetpack Compose, and Firebase is the server behind it.

### 3.1 Technology choices

| Layer | Choice | Why |
| --- | --- | --- |
| App | Kotlin with Jetpack Compose | Google's standard way to build native Android apps |
| Account | Firebase Anonymous Authentication; optional Google credential linking to the existing account | No first-use sign-in screen; no phone OTP. Linking is required for cross-device recovery. |
| Database | Cloud Firestore | Private data for each student; offline storage and sync are built in |
| File storage | Device-local app-private files | Attachments remain on the device; no cloud file upload in the ₹0 MVP |
| Reminders | Notifications scheduled on the phone | (Proposed) Evening-before and morning-of reminders still arrive without internet |
| AI | Not included in v1.0 MVP | No AI SDK, API key, Cloud Function or AI network request |
| Syllabus and question bank | Versioned JSON assets bundled with the app | Works offline; content updates require a reviewed app/content release |
| Look and feel | Material 3 theming in Compose | Dark mode and themes |

### 3.2 How the parts fit together

1. The app creates an anonymous Firebase account automatically on first launch. The UID scopes private Firestore data. Settings may link a Google credential to this same account; until linking succeeds, show a clear warning that recovery on another device is not guaranteed.
2. Everything a student saves is stored under that user id, so it is private to that student.
3. Firestore offline persistence caches supported database records and queues supported writes. The app displays pending/synced/error status. This does not sync local attachments.
4. Optional attachments are stored in app-private local storage. Firestore stores only local attachment metadata/path references. Attachments are not uploaded or restored on another device.
5. There are no AI requests or Cloud Functions in the ₹0 MVP.
6. The syllabus and question bank are shared, read-only data: students can read them but cannot change them.

### 3.3 Security and privacy rules

- Database and storage rules let a student read and write only their own data.
- Students can only read the syllabus and question bank, never edit them.
- No AI key exists in the MVP. Never place secrets in the Android app if a future server-side integration is approved.
- (Proposed) Limit the number of AI requests per student per day to control cost.
- Collect only the anonymous UID and minimum study data required. Do not collect phone numbers in the MVP.

### 3.4 Costs and limits

- Firebase pricing, quotas and eligibility can change. The MVP must not attach a billing account or enable Blaze-only services. Check current Firebase Spark limits before implementation and before each test expansion. If a quota is exhausted, show a safe error and pause cloud writes rather than silently enabling billing.
- If local photo attachments are implemented, resize/compress on-device and enforce a documented file-size limit; no upload occurs.

### 3.5 Build and test setup

- The app is built with Android Studio on a laptop with 8 GB of memory. Android Studio lists 8 GB as its minimum, so the phone emulator will be slow; check the current requirements on the Android developer site.
- (Proposed) Test on a real Android phone whenever possible, and keep other programs closed while building.
- The AI build guide (Part 6) includes the setup steps for Android Studio and Firebase.

* An Android phone is available for testing.

### 3.6 Open tech questions

- (Resolved) Minimum Android version: Android 10 (2019) and newer, since testing covers newer phones.
- (Resolved) A bulk upload file (for example, a spreadsheet exported to JSON) loaded into Firestore, since a separate admin screen is not needed for one person managing the content.

## Part 4: Data model and server functions

**Draft status:** The tables below preserve the original conceptual model for context. The exact v1.0 schema, paths, fields and security requirements are defined in Part 7 and supersede any conflicting names or fields in this part.

This part lists what the app stores and which server functions it calls. It is a first design based on the decisions so far, and field names can be refined during the build. Every student's data sits under their own user id, and shared data is read-only.

### 4.1 Shared data (read-only for students)

| Collection | Holds | Key fields |
| --- | --- | --- |
| syllabus | Subjects and chapters for each class | Class, subject name, icon, chapter list in order |
| questionBank | Approved questions bundled in app assets | See the versioned JSON contract in Part 7; not a student-writable Firestore collection |

Question types are multiple choice, short answer, and long answer.

### 4.2 Student data (private to each student)

All of this sits under the student's own user id.

| Collection | Holds | Key fields |
| --- | --- | --- |
| profile | Student settings | Class, theme, reminder times, created date |
| subjects | The student's chosen subjects | Subject id or custom name, color |
| homework | Homework items | Subject, description, due date, done, photo links, reminder times |
| timetable | Weekly timetable | Day, period, subject |
| customQuestions | Questions the student wrote | Subject, chapter, type, text, answer |
| practiceSessions | Each day's practice | Date, question IDs, answers, deterministic results, self-marks; no AI feedback |
| exams | Exam entries | Subject, date, chapters covered, marks, maximum marks |
| mockTests | Mock test attempts | Subject, questions, time taken, score |
| notes | Typed notes and optional local photos | Subject, chapter, text, local attachment IDs, created/updated dates |
| chapterProgress | Chapters marked as studied | Chapter, studied, date |
| streak | Practice streak | Current length, longest length, last practice date |
| badges | Badges earned | Badge id, date earned |
| (Removed) aiUsage | Not used in v1.0 | AI is excluded |

(Proposed) The anonymous account id, and a linked Google account if the student chooses to back up their data, stays in Firebase Authentication and is not copied into these records.

### 4.3 Server functions

There are no callable backend functions in the ₹0 MVP. Account deletion is performed through the authenticated client flow described in Parts 7 and 13, with careful verification.

| Function | What it does | Notes |
| --- | --- | --- |
| deleteAccount | Deletes the student's Firestore data and Firebase Auth account | Must be implemented and verified online; no Cloud Storage files exist in v1.0 |

### 4.4 Data rules

- A student can read and write only the records under their own user id.
- Only the developer can write to the syllabus and question bank.
- (Proposed) Dates are stored in one standard format and shown in the student's local time.
- (Proposed) Deleting a homework item or note also deletes its photo or voice file.

### 4.5 Open data questions

- (Resolved) Class 9 data is kept, not archived separately; each record already stores which class it belongs to, so a student can look back at old homework and notes.
- **Not applicable in v1.0:** no AI feedback is generated or stored.

## Part 5: Build roadmap

This part splits the work into phases and small tasks, in the order the AI should build them. The homework tracker comes first because it is the top priority.

### 5.1 Ground rules

Parts 7–14 are normative and override earlier draft wording. The ₹0 MVP phase plan is the Phase 0–5 plan below; AI and paid cloud features are not implementation phases for v1.0.

- Build one phase at a time, and test it on the Android phone before starting the next.
- Each task is small enough to give to the AI as one request.
- (Proposed) The app must still run after every task. Never leave it broken between tasks.
- After each phase, let a few friends try the app and write down what confuses them.
- This part refines the draft phases in section 8 of Part 1. Where they differ, follow Part 5.

### 5.2 Phases at a glance

| Phase | Goal | Main features |
| --- | --- | --- |
| 0 | Foundation | Project, Firebase, security rules, navigation skeleton |
| 1 | Account bootstrap and homework | Anonymous Auth, setup, Home, homework tracker, reminders, timetable, dark mode |
| 2 | Daily practice | Bundled question bank, all question types, own questions, streaks |
| 3 | Assessments | Exams, chapters studied, revision plan, marks, mock tests, Progress screen |
| 4 | Notes | Typed notes, search and optional local photos |
| 5 | Focus and release polish | Focus timer, delete account, accessibility, release checks |

### 5.3 Phase 0: Foundation

1. Create the Android project with Kotlin, Jetpack Compose, and Material 3.
2. Create the Firebase project and connect the app to Firebase Authentication and Firestore only.
3. Write and emulator-test owner-scoped Firestore rules for student records. Syllabus and question bank are bundled local content, not Firestore collections.
4. Set up the Subject Shelves navigation with placeholder screens.
5. Turn on offline storage for the database.

**Done when:** the app installs on the Android phone, shows a placeholder Home screen, and the security rules are in place.

### 5.4 Phase 1: Account bootstrap and homework

1. Set up Firebase Anonymous Authentication with no first-use sign-in screen. Implement optional Google credential linking to the existing account and test account-conflict behavior; do not promise recovery until linking is confirmed.
2. Add and validate the Class 9 and Class 10 syllabus framework (subjects and chapters) as versioned bundled JSON assets.
3. Build first-time setup: choose class, choose subjects, and add a subject of your own.
4. Build the Home screen: Today strip, subject cards, Add subject card, and Quick add.
5. Build the subject page with its tiles, with only Homework active for now.
6. Build the homework tracker: add, edit, and delete homework with subject, description, and due date.
7. Add marking homework as done, with a simple progress view.
8. Add reminders: one the evening before and one the morning of the due date.
9. If included, add a photo attachment using Android photo picker/camera and store it locally in app-private storage. No upload or cloud backup.
10. Build the weekly timetable screen.
11. Add dark mode and themes.
12. Add the short first-time tour.

**Done when:** a student can open the app, complete setup, create/edit/complete homework, receive scheduled reminders where Android permits, and use supported records offline. Local photo attachments, if enabled, remain device-only. Linking and sync behavior pass tests.

### 5.5 Phase 2: Daily practice

1. Prepare the first Maths and Science questions in versioned JSON assets, written originally and reviewed; do not copy textbook exercises or passages.
2. Build the Practice screen with a daily set of questions.
3. Support multiple choice, short answer, and long written answer questions.
4. Mark multiple-choice and short answers automatically. For long answers, show the model answer and let the student mark themselves.
5. Let students add their own questions.
6. Save each practice session, update the streak, and add the first badges.

**Done when:** a student can complete five daily questions, see deterministic results, add their own questions and maintain a correctly calculated streak offline.

### 5.6 Phase 3: Assessments

1. Add exams with dates and the chapters they cover.
2. Build the chapter list for each subject, with marking chapters as studied.
3. (Proposed) Build a simple revision plan from the exam date and the chapters not yet studied.
4. Record marks after an exam.
5. Build timed mock tests from the question bank.
6. Build the Progress screen: streak, marks over time, and homework completion.

**Done when:** a student can add an exam, see a revision plan, take a mock test, and see their progress.

### 5.7 Phase 4: Notes

1. Build typed notes by subject and chapter.
2. Add photo notes from the camera or gallery.
3. Voice notes are excluded from the v1.0 MVP. Do not request microphone permission.
4. Add search across all notes.

**Done when:** typed notes save, sync as database records and are searchable. Local photos, if enabled, are searchable by metadata only and do not sync.

### 5.8 Phase 5: Focus, deletion and polish

1. Add the Focus timer inside each subject page.
2. Add the remaining approved badges.
3. Build the delete-account option and verify deletion of the user's Firestore records and Firebase Auth account.
4. Polish loading/error states, slow-network behavior, text size, contrast and accessibility.
5. Complete the privacy/adult-review and supervised-pilot gates in Part 13.

**Done when:** the timer works, deletion is verified, all acceptance tests pass and release gates are approved. AI is not part of this phase.

### 5.9 Open roadmap questions

- (Resolved) A small group of 3 to 5 close friends test after each phase and say what confused them.
- (Resolved) Friends install the app via a direct install file (APK) sent to them, not Google Play.

## Part 6: AI build guide

This part turns Parts 1 to 5 into instructions you can hand to an AI coding tool (Claude Code, Cursor, a chat AI, or any other). Work through it phase by phase, in order.

**Kickoff message:** send this together with the whole document, before anything else.

> I'm building an Android app called Study Buddy. Here is its complete documentation: product requirements, screens, tech plan, data model, build roadmap, and build rules. Please read all of it first. Then begin with Phase 0 from Part 5, section 5.3, using the Phase 0 prompt in Part 6, section 6.4, and follow the rules in section 6.3 throughout. Stop at the end of each phase and wait for me before continuing to the next.

### 6.1 How to use this guide

1. Give the AI tool this whole document first, so it has the full picture: the features, screens, tech plan, data model, and roadmap.
2. Then give it one phase prompt at a time from section 6.4, in order. Do not skip ahead to a later phase before the current one is done and tested.
3. After each phase, build the app, install it on the Android phone, and test it yourself before moving on.
4. If the AI gets something wrong or stuck, tell it plainly what is wrong and ask it to fix that one thing, rather than restarting the whole phase.
5. Keep a copy of the project (for example with Git) so you can undo a change that breaks something.

### 6.2 Setup, before Phase 0

Do these once, before giving the AI the first phase prompt:

1. Install Android Studio on the laptop. Check its current minimum requirements, since 8 GB of memory is close to the limit and the phone emulator may run slowly; the Android phone can be used instead of the emulator.
2. Create a free Google account for Firebase if one is not already available.
3. Create a new Firebase project from the Firebase console.
4. In Firebase Console, enable Anonymous Authentication and Firestore. Configure Google provider only if optional credential linking is being implemented. Do not enable Storage, Cloud Functions or billing.
5. Download the Android Firebase configuration file. Treat it as project configuration, not a secret; never share service-account keys, private credentials or API secrets.
6. Decide the app's package name (for example, a reversed form of a chosen app name) and the minimum Android version to support; both are needed when the AI creates the project.

### 6.3 Rules for the AI

Give these rules to the AI at the start, and remind it if it drifts from them.

- Build only what the current phase asks for. Do not add features from a later phase early.
- Follow the final schema in Part 7 for collection paths and field names. Parts 7–14 override earlier draft tables in Part 4.
- Every cloud-backed student record must be stored under that student's own UID, and hardened rules based on Part 7 must pass emulator tests before any screen writes data.
- Never show one student's data to another student. This app has no sharing, groups, or class feeds.
- AI is excluded from v1.0. Do not add an AI provider key or AI integration. If AI is approved in a future version, secrets must remain server-side and require a separate budget/security design.
- Do not copy NCERT/CBSE textbook text, exercise questions, diagrams or answer keys. Use original, reviewed questions or content with documented permission/licensing.
- Follow the Subject Shelves navigation from Part 2, not a bottom tab bar.
- After finishing a task, say clearly what was built, what was not finished, and anything that needs a decision.
- If a request is unclear or conflicts with an earlier part of the documentation, ask rather than guess.

### 6.4 Phase prompts

Copy each prompt as it comes up. Each one assumes the AI already has this whole document.

**Phase 0 prompt:**

> Using Part 5, section 5.3 (Phase 0), set up Kotlin, Jetpack Compose and Material 3; connect Firebase Authentication and Firestore only; implement and emulator-test the Firestore rules in Part 7. Do not enable Storage, Cloud Functions or billing. Stop when the app installs and shows a placeholder Home screen.

**Phase 1 prompt:**

> Using Part 5, section 5.4, implement anonymous authentication, optional Google credential linking, bundled syllabus setup, Subject Shelves, homework, best-effort reminders, timetable and dark mode. Attachments, if included, must be local-only. Do not use OTP, Storage, Functions or billing. Follow Parts 7–8.

**Phase 2 prompt:**

> Using Part 5, section 5.5 (Phase 2), load the Maths and Science questions I provide into the question bank, and build the Practice screen supporting multiple choice, short answer, and long written answer questions, with automatic marking for multiple choice and short answers, model answers for long answers, the student's own questions, and the practice streak with badges. Stop at the end of Phase 2 and tell me how to test it.

**Phase 3 prompt:**

> Using Part 5, section 5.6 (Phase 3), build exams with dates and covered chapters, the chapter-studied list, a simple revision plan, recording marks, timed mock tests from the question bank, and the Progress screen. Stop at the end of Phase 3 and tell me how to test it.

**Phase 4 prompt:**

> Using Part 5, section 5.7, build typed notes and search. Optional photos are local-only and must meet Part 8 requirements. Do not implement voice recording or cloud file storage in the ₹0 MVP.

**Phase 5 prompt:**

> Using Part 5, section 5.8, implement the Focus timer, additional badges, verified account/data deletion, data export if approved, and release polish. AI, Cloud Functions, Cloud Storage and billing are explicitly excluded from v1.0.

### 6.5 Reviewing what the AI builds

After each phase, check:

- Does it match the screens and flows in Part 2?
- Does it follow the data model and security rules in Part 4?
- Does each feature behave according to the offline support matrix in Part 8?
- Does one student's data stay completely separate from another's?

### 6.6 Before sharing with friends

- Resolve the open questions left in Parts 1 to 5.
- Do the privacy check for children's data mentioned in Part 1, section 9.
- Install the app on friends' phones via the direct install file (APK).
- Set a small AI usage limit per student per day to control cost.

### 6.7 Open questions for this part

- (Resolved) The whole document is given to the AI tool in one go at the start, as section 6.1 describes.
- (Resolved) The same small group of 3 to 5 friends test each phase; feedback is collected by asking them directly what confused them or didn't work.


---

# Part 7: Final account, database and security specification

This part is normative for v1.0. If any earlier sentence conflicts with Parts 7–14, Parts 7–14 take precedence. The first MVP has a strict ₹0 budget. No billing account may be attached and no Blaze-only product may be enabled.

## 7.1 Fixed v1.0 technology decisions

| Area | Binding decision |
|---|---|
| Platform | Native Android, Kotlin, Jetpack Compose, Material 3 |
| Minimum Android | Android 10 (API 29), subject to build-tool compatibility verification |
| Authentication | Firebase Anonymous Authentication; no first-use sign-in screen |
| Recovery | Optional Google credential linking to the existing anonymous Firebase user; clearly mark unlinked accounts as not recoverable cross-device |
| Database | Cloud Firestore, within current Spark plan quotas and terms |
| Shared syllabus/question content | Versioned JSON bundled in app assets; read-only at runtime |
| Files | Device-local app-private storage only; no Firebase Storage |
| Backend functions | None in v1.0; no Cloud Functions |
| AI | None in v1.0; no model/API provider, key, or AI grading |
| Reminders | Android local notifications/WorkManager or AlarmManager as appropriate; best-effort, respecting Android permission and battery policies |
| Distribution | Supervised internal APK testing only after adult review; Play Store publication is a separate release decision |

## 7.2 Account lifecycle and recovery

1. On first launch, request Firebase Anonymous Authentication. Do not show a sign-in wall.
2. Create the local profile only after authentication returns a UID.
3. All cloud-owned student records are scoped beneath `/users/{uid}/`.
4. Settings shows one of two explicit states: **Not backed up to a Google account** or **Google account linked**. Never use the word “backed up” merely because anonymous sign-in succeeded.
5. When linking is selected, use Firebase's supported credential-linking flow on the current anonymous user; do not sign out and create a new account as a substitute.
6. Handle `credential-already-in-use` by stopping and explaining that the Google identity is attached to another Firebase account. Do not merge or overwrite accounts automatically. A safe migration/recovery procedure requires a separately designed, tested flow.
7. On a new installation, a user can restore only after signing in with the linked provider and verifying the same Firebase UID owns the records. Local-only files do not restore.
8. If authentication is unavailable, show a recoverable error and do not create unscoped cloud data.

**Important limitation:** uninstalling the app, clearing its data, or losing the phone before linking a permanent provider can make an anonymous account inaccessible. This limitation must be shown during setup and in Settings.

## 7.3 Firestore path and schema convention

Use one owner-root per authenticated user:

`/users/{uid}`

Subcollections:

- `/users/{uid}/profile/main`
- `/users/{uid}/subjects/{subjectId}`
- `/users/{uid}/homework/{homeworkId}`
- `/users/{uid}/timetableEntries/{entryId}`
- `/users/{uid}/customQuestions/{questionId}`
- `/users/{uid}/practiceSessions/{sessionId}`
- `/users/{uid}/exams/{examId}`
- `/users/{uid}/mockAttempts/{attemptId}`
- `/users/{uid}/notes/{noteId}`
- `/users/{uid}/chapterProgress/{progressId}`
- `/users/{uid}/badges/{badgeId}`

Do not create a separate collection for streak state in v1.0; derive current and longest streak from completed practice sessions to avoid duplicated inconsistent state. A cached summary may be stored in profile only if it can be rebuilt from sessions.

### Common field conventions

- IDs: stable random UUID strings generated once on the client; never use a list index as a document ID.
- Timestamps: Firestore `Timestamp` for server-backed `createdAt` and `updatedAt`; retain a local event timestamp where needed for offline ordering.
- Dates without a time (exam date, due date): ISO `YYYY-MM-DD` string, interpreted in the device's local timezone for display and reminders.
- Booleans: true/false, never string values.
- Scores: numeric integer values; store `score` and `maxScore` separately.
- Schema version: integer `schemaVersion` on profile and records that may need migration.
- Ownership: `ownerUid` is written from the authenticated UID and must match the path UID. Clients cannot change it after creation.
- Deletion: use a `deletedAt` tombstone only where offline synchronization requires it; otherwise delete the document. Define cleanup tests before shipping.

### Exact MVP fields

| Record | Required fields | Optional fields / notes |
|---|---|---|
| profile/main | `ownerUid`, `schemaVersion`, `classLevel` (9 or 10), `selectedSubjectIds` (array), `theme` (`system/light/dark`), `reminderEveningTime` (`HH:mm`), `reminderMorningTime` (`HH:mm`), `createdAt`, `updatedAt` | `googleLinked` is UI-derived from Firebase Auth provider data; do not trust a client-written field for security |
| subjects/{id} | `ownerUid`, `subjectId`, `displayName`, `isCustom`, `sortOrder`, `createdAt`, `updatedAt` | `colorKey`; built-in subject identity references bundled syllabus ID |
| homework/{id} | `ownerUid`, `subjectId`, `title`, `description`, `dueDate` (`YYYY-MM-DD`), `isDone`, `createdAt`, `updatedAt`, `revision` | `chapterId`, `reminderEnabled`, `localAttachmentIds` (array of local IDs; never cloud URLs) |
| timetableEntries/{id} | `ownerUid`, `dayOfWeek` (1–7), `periodIndex`, `startTime` (`HH:mm`), `endTime` (`HH:mm`), `subjectId`, `createdAt`, `updatedAt` | `roomOrLabel` optional; no school/location tracking |
| customQuestions/{id} | `ownerUid`, `subjectId`, `chapterId`, `questionType` (`MCQ/SHORT/LONG`), `prompt`, `createdAt`, `updatedAt` | `options`, `correctOptionId`, `acceptedAnswers`, `modelAnswer`, `selfAssessmentRubric`; validate required fields by type |
| practiceSessions/{id} | `ownerUid`, `localPracticeDate` (`YYYY-MM-DD`), `questionIds` (array), `answers` (array of structured answer objects), `correctCount`, `questionCount`, `completedAt`, `createdAt` | `selfAssessmentScore`, `sourceVersion`; do not store AI feedback |
| exams/{id} | `ownerUid`, `title`, `subjectId`, `examDate` (`YYYY-MM-DD`), `chapterIds` (array), `createdAt`, `updatedAt` | `score`, `maxScore`, `resultEnteredAt` must be present together when a result is recorded |
| mockAttempts/{id} | `ownerUid`, `subjectId`, `questionIds`, `answers`, `score`, `maxScore`, `startedAt`, `completedAt`, `durationSeconds` | `questionBankVersion`; do not store answer keys in a student-editable attempt |
| notes/{id} | `ownerUid`, `subjectId`, `title`, `bodyText`, `createdAt`, `updatedAt` | `chapterId`, `localAttachmentIds`; voice-note fields are not part of MVP |
| chapterProgress/{id} | `ownerUid`, `subjectId`, `chapterId`, `status` (`notStarted/inProgress/completed`), `updatedAt` | `lastStudiedAt` |
| badges/{id} | `ownerUid`, `badgeId`, `earnedAt` | `sourceSessionId`; award logic is derived and idempotent |

The client must validate all values before writes. Firestore rules must independently enforce authentication, path ownership, immutable ownership, allowed field names/types where practical, and document-size limits. Rules are not a substitute for client validation.

## 7.4 Bundled content format

Store `syllabus.json` and subject question-bank JSON under app assets, each with:

- `contentVersion` (semantic or integer version)
- `academicYear`
- `board` (`CBSE`)
- `classLevel`
- `subjectId`, `subjectName`, and stable `chapterId` values
- question `id`, `subjectId`, `chapterId`, `type`, `difficulty`, `prompt`, `options` where relevant, `correctOptionId` or `acceptedAnswers`, `modelAnswer`, `explanation`, and `reviewStatus`

Only questions with `reviewStatus: "approved"` may appear in student practice. Content must be original or appropriately licensed; do not reproduce textbook questions, passages, diagrams or answer keys. Keep an internal author/source note in the content preparation file.

## 7.5 Firestore security rules — implementation baseline

The following is a baseline pattern, not a substitute for emulator tests or security review. Apply equivalent owner checks to every student-data subcollection. Deny all unmatched paths. Do not use broad authenticated-user read/write rules.

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function signedIn() {
      return request.auth != null;
    }
    function isOwner(uid) {
      return signedIn() && request.auth.uid == uid;
    }
    match /users/{uid} {
      allow read: if isOwner(uid);
      allow create: if isOwner(uid)
        && request.resource.data.ownerUid == uid;
      allow update: if isOwner(uid)
        && resource.data.ownerUid == uid
        && request.resource.data.ownerUid == uid;
      allow delete: if isOwner(uid);

      match /{collection}/{docId} {
        allow read: if isOwner(uid)
          && resource.data.ownerUid == uid;
        allow create: if isOwner(uid)
          && request.resource.data.ownerUid == uid;
        allow update: if isOwner(uid)
          && resource.data.ownerUid == uid
          && request.resource.data.ownerUid == uid;
        allow delete: if isOwner(uid)
          && resource.data.ownerUid == uid;
      }
    }
    // No other path is allowed by default.
  }
}
```

Before release, tighten this baseline with per-collection field allowlists, required-field/type checks, immutable fields, valid enum/range checks, and tests for malformed writes. The generic subcollection match above is a starting point only; a developer must not treat it as the final hardened ruleset.

## 7.6 Indexes and query constraints

Create indexes only when Firestore reports they are required by actual queries. Expected query patterns include:

- homework ordered by `dueDate`, filtered by `isDone` as needed;
- practice sessions ordered by `localPracticeDate` descending;
- exams ordered by `examDate`;
- notes filtered by `subjectId`, ordered by `updatedAt` descending.

Document each deployed composite index in `firestore.indexes.json`. Do not add speculative indexes without a query requiring them.

---

# Part 8: Offline, synchronization, files and notifications

## 8.1 Offline support matrix

| Feature | Offline behavior in v1.0 | Important limitation |
|---|---|---|
| First launch/account creation | Requires network for Firebase anonymous sign-in | If unavailable, show retry state; do not claim cloud account exists |
| Existing signed-in session | App can open with cached Firebase auth state | Auth expiry/revocation may require network reauthentication |
| Syllabus and chapters | Fully offline from bundled JSON | Content updates require app/content update |
| Question bank and practice | Offline from bundled approved questions | New questions require app/content update |
| Homework | Read/write cached Firestore data | Pending writes sync later; show pending state |
| Timetable | Cached read/write; sync later | Conflicts need deterministic resolution |
| Exams and marks | Cached read/write; sync later | Pending state visible |
| Typed notes | Cached read/write; sync later | Search covers locally available notes |
| Local photos | Local only, if feature is implemented | Not synced, not restored, not included in Firestore backup |
| Voice notes | Not included | No microphone permission in MVP |
| Google linking/account recovery | Online only | Must show clear progress/success/failure |
| Delete account/data | Requires network to complete cloud deletion | If offline, queue no false success; explain deletion is pending and retry |
| Local reminders | Scheduled on device | Android may delay/suppress delivery due to permissions, Doze or OEM policies |
| Focus timer | Fully offline | Timer state is local; no cross-device session sync |

## 8.2 Sync states and user interface

Every cloud-backed create/update/delete must expose one of: `Saved on this device`, `Waiting to sync`, `Synced`, or `Sync failed — tap to retry`. Do not show “Saved” as synonymous with “Synced”. Provide a small sync status in Settings and on records with pending changes.

- Keep Firestore offline persistence enabled using the supported Android SDK behavior.
- Avoid writing the same logical record under multiple IDs during retries; generate the ID before the first write and reuse it.
- Retry transient failures with bounded exponential backoff; do not spin or drain battery.
- Preserve the local pending write if a transient network error occurs.
- Show a useful error for permission denied, quota exceeded, authentication required and unavailable network.
- Do not silently switch to a different Firebase project or enable billing when quota is reached.

## 8.3 Conflict handling

The “last save wins” default is not an adequate product rule by itself. Use this v1.0 behavior:

1. Each editable record has `updatedAt` and monotonically increasing local `revision` where practical.
2. Firestore's server timestamp is authoritative for cloud update time; local timestamp is used to order offline edits before acknowledgement.
3. If two devices edit the same record while offline, the later server-accepted write may replace the earlier one. The UI must show the resulting `updatedAt` and avoid claiming conflict-free multi-device collaboration.
4. For the first MVP, recommend one active device per student. Do not implement a complex merge engine.
5. Never merge arrays by blind concatenation; use stable IDs for answer entries and attachments.
6. Test two-device conflict behavior before claiming multi-device editing support.

## 8.4 Local attachment rules

- Attachments are optional and may be deferred entirely if implementation time or privacy review is insufficient.
- Use Android's system Photo Picker for gallery selection where supported; request camera permission only if in-app capture is implemented.
- Copy selected media into app-private storage if the app needs durable access; do not retain broad media-library permissions.
- Apply a maximum size and image dimension policy; show a clear error if exceeded.
- Store only local attachment IDs/relative app-private references in the student's record. Never store arbitrary user-supplied filesystem paths as trusted paths.
- Delete the local file when the owning homework/note is deleted, after confirming the user action.
- Explain that local attachments are lost when app data is cleared/uninstalled and are not restored through Google account linking.
- Do not implement voice recording in v1.0.

## 8.5 Reminders

- Default reminders: 7:00 PM on the day before due date and 7:00 AM on the due date; user can change these times or disable reminders.
- Schedule only for future due dates. When a due date/time changes, cancel old work and schedule new work using a stable unique work/request ID.
- When homework is completed or deleted, cancel its pending reminders.
- Ask for notification permission at a contextually appropriate time on Android versions that require it; if denied, explain reminders are disabled and keep the app usable.
- Account for timezone changes and daylight-saving changes using local date/time semantics.
- Do not guarantee exact delivery; Android power management and OEM settings can delay notifications.
- If a reminder time has passed when a record syncs, do not send a stale notification.

---

# Part 9: Screen-by-screen UI and interaction specification

## 9.1 Global design rules

- Material 3 components, responsive Compose layouts, accessible touch targets, scalable text and system dark/light theme support.
- No bottom navigation bar. Use the Subject Shelves home architecture.
- Every screen must have loading, empty, error and offline/pending states where relevant.
- Destructive actions require confirmation and a clear explanation.
- Do not use colour alone to communicate status; pair it with text/icon semantics.
- Support Android system back navigation consistently.
- Preserve unsaved text when navigating away accidentally; warn before discarding.

## 9.2 Screen specifications

| Screen | Required content | Actions and validation | States |
|---|---|---|---|
| First launch/bootstrap | App name, short purpose, account creation progress; no sign-in form | Create anonymous Firebase session; retry if network unavailable | Loading, success, network error |
| Setup | Class 9/10 selector; bundled subject list; selected-subject count | Require class and at least one subject; allow custom subject with non-empty trimmed name and duplicate check | Loading bundled content, validation error |
| Optional recovery | Explain anonymous-account limitation; “Link Google account” action | Link credential to current UID; handle cancellation/conflict; never silently create a second account | Not linked, linking, linked, conflict, failed |
| Home | Today strip, practice entry, streak summary, subject cards, Quick Add, timetable/progress/settings shortcuts | Quick Add homework/note; subject tap opens subject page | First-use empty state, due today, upcoming, offline/pending |
| Subject page | Subject title; Homework, Practice, Tests, Notes tiles; chapter list; focus timer shortcut | Open selected feature; chapter status update | Empty module states, subject not found |
| Homework list | Overdue/today/upcoming/completed groupings; subject filter | Add/edit/complete/delete; sort by due date | Empty, filtered-empty, loading, sync status |
| Add/edit homework | Title, description, subject, due date, reminder toggle, optional local photo | Title and subject required; due date valid; attachment optional and local-only | Validation errors, saving, pending sync, failure |
| Daily practice | Five questions, progress indicator, question type label | Select/enter answer; prevent accidental duplicate submission; allow leave confirmation | No approved questions, in progress, completed |
| Question result | Correct/total, answer review, explanations, model answers; long-answer self-rating | Save session once; retry must not duplicate session | Saving, saved, retry |
| Own question editor | Subject, chapter, type, prompt, options/answer fields as required | Validate type-specific fields; mark personal question | Validation, saved, empty list |
| Tests/exams | Exam list, date, covered chapters, marks entry | Validate max marks > 0 and score between 0 and max | No exams, upcoming, completed |
| Revision plan | Ordered chapters based on exam date and incomplete status | Recompute when exam/chapter state changes; allow manual completion | No exam, no chapters, plan available |
| Mock test | Instructions, timer, question navigation, submit confirmation | Persist start/end and answers; score only from approved answer keys | Loading, active, paused/backgrounded, submitted |
| Notes | Search, list grouped by subject/chapter, create note | Search title/body text locally; create/edit/delete | Empty, no results, offline, pending sync |
| Timetable | Weekday/period grid and entry editor | Validate day, period, start < end; prevent or warn about overlaps | Empty timetable, overlap warning |
| Progress | Current/longest practice streak, marks over time, homework completion | Derived from source records; explain metric range | No data, partial data, chart available |
| Focus timer | Subject, duration preset, start/pause/resume/reset | Timer must handle app backgrounding using monotonic time | Idle, running, paused, completed |
| Settings | Theme, reminder times, notification status, account recovery state, privacy notice, export/delete entry points | Confirm destructive actions; show app/content version | Offline, linked/unlinked, deletion pending |

## 9.3 Navigation rules

- Home → Subject → module → detail/editor.
- Quick Add from Home opens a chooser for Homework or Note, then the same editor used in the subject module.
- Timetable, Progress and Settings are opened from Home header shortcuts and remain reachable via back navigation.
- After save, return to the originating list/detail and show a concise saved/sync state.
- Deep links are not required in v1.0.

## 9.4 Accessibility and localization

- Provide content descriptions for meaningful icons; hide decorative icons from accessibility services.
- Ensure interactive controls have accessible labels and adequate touch target size.
- Respect Android font scaling; avoid fixed-height text containers that clip larger fonts.
- Maintain sufficient text/background contrast in light and dark themes.
- Use string resources for all visible text; do not hard-code UI strings in composables.
- English is the initial UI language. Structure resources so Hindi can be added later; Hindi localization is not a v1.0 blocker unless required for the pilot.

---

# Part 10: Business logic and feature algorithms

All algorithms in this part must be deterministic, unit-tested and independent of network availability unless explicitly stated.

## 10.1 Daily practice set

- Target size: five questions per local calendar day.
- Candidate questions must be approved, match the student's selected class/subject and available chapter scope, and not be retired.
- Prefer questions not answered recently; if insufficient unseen questions exist, allow repeats in a deterministic rotation.
- Keep a stable ordered list of question IDs for the session once generated; reopening the session must not reshuffle it.
- If fewer than five approved questions exist, show the available number and a content-gap message; never fabricate questions.

## 10.2 Marking rules

- MCQ: compare selected option ID with the authored correct option ID.
- Short answer: trim leading/trailing whitespace, normalize Unicode, collapse repeated whitespace, and apply case-insensitive comparison only where the answer is not case-sensitive. Compare against authored accepted variants. Do not remove meaningful punctuation, units, signs, decimal points or mathematical operators.
- Numeric answers: parse only when the question declares numeric answer type and accepted tolerance; use a question-authored absolute/relative tolerance. Do not guess tolerance.
- Long answer: show the model answer and a simple rubric (e.g. key points checklist); student self-assesses. The self-assessment is not represented as an objectively machine-marked score.
- Every question's answer key must be reviewed before publication.

## 10.3 Streak calculation

- A practice day counts when the student completes at least one full daily practice session (or the defined five-question set if all five are available). Decide and use one rule consistently; v1.0 rule: session is complete only when all questions in that session are submitted.
- Use the device's local calendar date captured at session completion (`localPracticeDate`).
- Current streak: consecutive local dates ending today; if no session today, allow yesterday to remain current until the current day ends; after a full missed local day, current streak becomes zero.
- Longest streak: maximum consecutive completed practice dates in the stored history.
- Multiple sessions on one date count as one practice day.
- Unit tests must cover month/year boundaries, leap day, timezone changes, duplicate sessions and missed days.

## 10.4 Badges

Initial badges only:
- First completed practice session.
- Three-day streak.
- Seven-day streak.
- Ten completed sessions.

Award idempotently: the same badge ID can be earned only once per user. Badge awarding is derived from saved sessions; retrying a save must not create duplicates. Avoid rewards that pressure students to study when unwell or at the expense of sleep.

## 10.5 Homework progress

- Completion rate = completed homework / total homework in the selected date range.
- If denominator is zero, show “No homework recorded” rather than 0%.
- Overdue = not completed and due date earlier than current local date.
- Due today = not completed and due date equals current local date.
- Upcoming = not completed and due date later than current local date.
- Completed items remain visible in the Completed group and are excluded from overdue counts.

## 10.6 Revision plan

- Input: exam date, covered chapter IDs, chapter progress states, current local date.
- Exclude completed chapters by default but allow the student to include them for revision.
- Distribute remaining chapters across available days before the exam as evenly as possible, prioritizing not-started chapters before in-progress chapters.
- If the exam is today/past or no days remain, show a clear message and list remaining chapters without pretending a feasible schedule exists.
- This is a suggested plan, not an adaptive AI tutor. Students can edit chapter status; the plan recomputes deterministically.

## 10.7 Mock test scoring and timer

- Select only approved questions for the chosen subject/class and any chosen chapter filters.
- Snapshot question IDs, question wording version and answer choices at attempt start so later content updates do not alter an in-progress attempt.
- Score only submitted answers. Unanswered questions count as incorrect for the score, but display separately as unanswered.
- Store `maxScore` and `score`; never divide by zero.
- Use elapsed monotonic time for the timer while the app is active/backgrounded; persist start time and remaining duration so process recreation can recover state. On expiry, auto-submit once after confirmation behavior has been specified and tested.

## 10.8 Focus timer

- Presets: 15, 25 and 45 minutes; allow a custom duration within a safe practical range (5–90 minutes).
- Timer uses monotonic elapsed time, not repeated decrement ticks as the source of truth.
- Pause/resume/reset behavior must be explicit. Completing a timer does not automatically claim study activity unless the student confirms completion.
- No cloud write is required for timer operation. Optional summary can be stored as a local-only event in v1.0.

---

# Part 11: Technical implementation contracts

## 11.1 Suggested Android architecture

Use a simple, maintainable layered architecture:

- `ui/`: Compose screens, reusable components and navigation.
- `domain/`: use cases and pure business rules (streaks, marking, revision plan, scoring).
- `data/`: repository interfaces and implementations.
- `data/local/`: Room or DataStore only where local structured persistence/preferences are needed; avoid duplicating Firestore's offline cache without a clear reason.
- `data/remote/`: Firebase Auth and Firestore adapters.
- `content/`: bundled syllabus/question-bank JSON parsing and validation.
- `notifications/`: reminder scheduling/cancellation.
- `files/`: optional local attachment handling.

Use ViewModels for screen state and coroutines/Flow for asynchronous operations. Composables should render state and dispatch events; do not put Firebase calls or business calculations directly in composables.

## 11.2 Repository contracts

Define interfaces before wiring screens:

- `AuthRepository`: `ensureAnonymousSession()`, `linkGoogleCredential()`, `getCurrentUid()`, `getLinkedProviders()`, `signOut()` only where a safe account flow exists.
- `ProfileRepository`: `observeProfile()`, `createOrUpdateProfile()`, `updatePreferences()`.
- `HomeworkRepository`: `observeHomework(filters)`, `createHomework()`, `updateHomework()`, `completeHomework()`, `deleteHomework()`.
- `PracticeRepository`: `getDailyQuestionSet(date)`, `savePracticeSession()`, `observeSessions(range)`, `saveCustomQuestion()`.
- `ExamRepository`: CRUD exam, record result, observe exams.
- `NotesRepository`: CRUD typed notes, search notes.
- `ContentRepository`: load bundled syllabus and approved question data by content version.
- `ReminderScheduler`: schedule, reschedule and cancel a homework reminder pair.

Use typed result/error models; do not return raw exception strings to UI.

## 11.3 Error contract

Map errors into stable categories: `NetworkUnavailable`, `Unauthenticated`, `PermissionDenied`, `QuotaExceeded`, `ValidationError`, `Conflict`, `NotFound`, `StorageUnavailable`, and `Unknown`. Each category must have a user-facing message and retry guidance where applicable. Never log passwords, credentials, student note text, question responses or attachment contents.

## 11.4 Configuration and secrets

- Commit no service-account JSON, private keys, keystores, signing passwords or personal credentials.
- Firebase Android configuration is project metadata but should still be managed carefully; security is enforced by Auth and Firestore rules, not by hiding the config file.
- Keep debug and release Firebase projects separate if a production project is later created.
- Use local `local.properties`/environment configuration for developer-specific paths; never commit secrets.
- Add `.gitignore` for build outputs, local config, keystores and generated files.

## 11.5 Build quality

- Use Gradle version catalog for dependency versions.
- Pin compatible stable dependency versions; do not use dynamic `+` versions.
- Keep Kotlin, Compose compiler/plugin, Android Gradle Plugin and Firebase BOM versions mutually compatible.
- Enable lint/static analysis and formatting checks where practical.
- Build a debug APK after each meaningful task; install on the physical Android phone for acceptance tests.

---

# Part 12: Testing and acceptance specification

A feature is not “done” because code compiles. It is done only when its acceptance checks pass on a real Android device and relevant automated tests pass.

## 12.1 Required test layers

1. Unit tests: validation, marking, streaks, revision plan, scoring, date/time handling and timer calculations.
2. Compose/UI tests: navigation, form validation, empty/error states, accessibility labels and critical user flows.
3. Firebase Emulator Suite tests: Auth/Firestore rules, cross-user access denial, malformed data, ownership immutability and deletion behavior.
4. Integration tests: offline write then reconnect, account linking, reminder scheduling, process recreation and content parsing.
5. Manual device tests: Android 10+ supported device, dark mode, font scaling, notification permission, app background/foreground, low storage and network loss.

## 12.2 Minimum acceptance cases

| ID | Scenario | Expected result |
|---|---|---|
| AUTH-01 | Fresh install with network | Anonymous account created; no sign-in screen |
| AUTH-02 | Fresh install without network | Clear retry screen; no false success or unowned cloud data |
| AUTH-03 | Link Google successfully | Same Firebase UID remains; Settings shows linked |
| AUTH-04 | Google credential already in use | Safe error; no silent account replacement/merge |
| AUTH-05 | Unlinked account warning | User is told data may be unrecoverable after uninstall/device loss |
| SEC-01 | User A reads User B path | Denied by rules |
| SEC-02 | User A writes User B path | Denied by rules |
| SEC-03 | User changes ownerUid | Denied by rules |
| SEC-04 | Unauthenticated database access | Denied |
| SEC-05 | Unknown collection/path | Denied |
| DATA-01 | Create homework then retry save | One logical record only; no duplicate ID |
| DATA-02 | Invalid due date/title/subject | Client blocks save and explains validation |
| OFF-01 | Create homework offline after session established | Pending state shown; record syncs once online |
| OFF-02 | App closes before sync | Pending write behavior verified after relaunch |
| OFF-03 | Firestore quota exceeded | Clear error; no billing activation or data-loss claim |
| FILE-01 | Add local photo (if feature enabled) | File opens; no cloud upload; limitation disclosed |
| FILE-02 | Delete record with attachment | Confirmation then record/file cleanup; failure is surfaced |
| REM-01 | Due date tomorrow | Evening-before and morning reminders scheduled as configured |
| REM-02 | Complete/delete homework | Pending reminders cancelled |
| REM-03 | Notification permission denied | App remains usable; reminder status explained |
| PRACT-01 | Five-question session | Stable five IDs; result saved once |
| PRACT-02 | Short answer accepted variant | Correct according to authored variants and normalization |
| PRACT-03 | Long answer | Model answer and self-rating shown; no AI grade claimed |
| STREAK-01 | Complete sessions on consecutive dates | Current/longest streak correct |
| STREAK-02 | Duplicate sessions same date | Streak counts one day |
| EXAM-01 | Score greater than maximum | Rejected |
| REV-01 | Exam date is past | No impossible future plan; remaining chapters shown |
| MOCK-01 | Timer expires | Attempt submits once; score is reproducible |
| NOTE-01 | Search typed note | Matching note returned; empty result state works |
| UI-01 | Large system font | Text remains readable; no clipped critical controls |
| UI-02 | Dark mode | Text and controls remain legible |
| DEL-01 | Delete account online | Cloud data deletion is verified; user receives truthful result |
| DEL-02 | Delete account offline | No false success; pending state and retry guidance shown |

## 12.3 Phase gates

A phase gate requires: build succeeds, automated tests pass, manual checklist passes, no known critical/high severity defect remains, data migration (if any) is tested, and the developer provides a short change log. The owner explicitly approves moving to the next phase.

---

# Part 13: Privacy, child safety, budget and release controls

## 13.1 ₹0 budget guardrails

The v1.0 MVP must remain within a strict ₹0 spend:

- Firebase Spark-compatible Anonymous Authentication and Firestore only, within current no-cost quotas and terms.
- No billing account attached; no Blaze plan.
- No Cloud Storage, Cloud Functions, paid AI APIs, analytics paid tiers, SMS OTP, paid domains, paid hosting or paid SDKs.
- No advertisements, tracking SDKs or data monetization.
- Local-only attachments, if included; otherwise omit attachments to reduce risk and scope.
- If a quota, policy or product change would require payment, pause the affected cloud feature and obtain a new decision. Do not incur charges automatically.

“₹0” is a budget target, not a guarantee that a third-party provider will preserve free quotas forever. Re-check official pricing/terms before every external pilot and release.

## 13.2 Data minimization and student safety

- Users may be minors. Do not launch to other students until a responsible adult has reviewed the data flow, consent/notice requirements, account recovery, deletion, distribution and applicable Indian child-data requirements.
- Collect no date of birth, phone number, school, address, contacts, precise location, microphone data or advertising identifier in the MVP unless a later documented necessity and lawful basis is reviewed.
- No public profiles, chat, social feed, student-to-student sharing or leaderboards.
- Avoid manipulative streak language, public ranking or notifications that pressure students to sacrifice sleep or wellbeing.
- Provide a clear privacy notice describing data collected, Firebase processing, retention, local-only files, account recovery limitations and deletion.
- Provide a working route to contact the responsible adult/project owner in the privacy notice before any external pilot.

## 13.3 Deletion and export

- Settings must offer a clear delete-account/data request.
- Deletion requires online confirmation and must delete all documents under the UID and then delete the Firebase Auth user, following a tested sequence. If one step fails, show incomplete status and retry path; do not claim full deletion.
- Because no Cloud Storage is used, there are no cloud attachment objects to delete. Local attachments are removed as part of local app data cleanup.
- A local JSON export may be offered only if it is implemented with a clear warning that exported files are unencrypted unless the user protects them. Do not add export as a UI promise before it exists.
- Define retention and backup behavior with the responsible adult before pilot; deletion from active Firestore documents does not necessarily mean instant removal from provider backups/logs.

## 13.4 Release gates

Do not distribute beyond the developer's own test device until all are true:

1. Firestore rules pass emulator tests, including cross-user denial.
2. Account linking and its failure cases pass.
3. Privacy notice and responsible adult contact route are present.
4. Adult review of applicable child-data and consent obligations is complete.
5. No secrets or debug credentials are in the APK/repository.
6. All phase acceptance tests pass on the target device.
7. Data deletion has been verified end-to-end.
8. App name/package name and distribution method are reviewed.
9. A rollback/backup plan for source code and content assets exists.
10. ₹0 budget guardrails are confirmed and no billing account is attached.

This document is a product/engineering specification, not legal advice or a certification of compliance.

---

# Part 14: Final decisions, traceability and handoff

## 14.1 Decisions fixed for v1.0

| Decision | Final position |
|---|---|
| Product | Individual study companion for Class 9 and 10 |
| Platform | Android first; Kotlin + Compose |
| Navigation | Subject Shelves; no bottom tab bar |
| Authentication | Anonymous Firebase account; optional Google credential linking |
| Phone OTP | Excluded |
| Budget | Strict ₹0 MVP; no billing account/Blaze |
| Cloud database | Firestore within Spark quotas |
| Syllabus/question bank | Bundled, versioned, reviewed JSON |
| AI features | Excluded from v1.0 |
| Cloud file storage | Excluded from v1.0 |
| Attachments | Optional local-only photos; may be deferred |
| Voice notes | Excluded from v1.0 |
| Offline | Only features in Part 8 matrix are promised offline |
| Sharing/social | Excluded |
| Teacher/parent accounts | Excluded |
| iOS | Excluded |
| Pilot | Supervised internal APK only after release gates |

## 14.2 Deferred backlog (not MVP blockers)

- AI-generated questions and semantic answer review, only after a separate budget, privacy and provider review.
- Cloud photo/voice storage, only after adult approval of billing and retention/security design.
- Voice notes and transcription.
- Remote syllabus/content management portal.
- iOS version.
- Teacher/parent accounts, collaboration or sharing (requires a new product/privacy design).
- Advanced adaptive revision recommendations.
- Hindi UI localization, if not required for initial pilot.

Deferred items must not appear as active MVP requirements or be built ahead of approved phases.

## 14.3 Traceability rule

Every user-facing requirement must map to:

`Requirement ID → Screen/flow → Data record/field → Repository/use case → Test case → Release phase`

Use stable IDs such as `REQ-HW-001`, `REQ-PRACT-001`, `REQ-SEC-001`, `REQ-OFF-001`, and `REQ-PRIV-001`. If a requirement has no test case, it is not accepted as complete. If a test has no requirement, either link it to a non-functional quality goal or remove it.

## 14.4 Final handoff checklist

Before calling the *documentation* complete:

- [ ] Product owner accepts the fixed MVP scope and ₹0 exclusions.
- [ ] Class 9/10 syllabus and initial question content are supplied and reviewed.
- [ ] Exact package name and app display name are chosen.
- [ ] Google linking is either implemented as specified or explicitly deferred with a visible account-loss warning.
- [ ] The developer confirms the final Firestore schema and hardened rules against this specification.
- [ ] Every screen and feature has a test case.
- [ ] Any omitted optional local-photo feature is removed from prompts and UI requirements consistently.
- [ ] Privacy notice and responsible adult owner/contact are supplied before external pilot.
- [ ] No unresolved MVP-critical product decision remains.

The specification is a complete development handoff only after these owner-supplied content and release decisions are confirmed. It does not mean the application has been implemented, tested or legally approved.

---

# Appendix A: Master AI coding-agent instructions

Give the agent this entire document. The following rules override any contradictory generic instruction in a coding tool:

1. Treat Parts 7–14 as authoritative if any earlier text conflicts.
2. Keep the MVP strictly ₹0. Never enable Firebase Blaze, Cloud Storage, Cloud Functions, paid APIs, paid hosting or billing. Stop and ask if a feature appears to require them.
3. Do not implement AI features, phone OTP, voice recording, social features, teacher/parent accounts or iOS in v1.0.
4. Use Anonymous Firebase Authentication and Firestore only. Optional Google linking must preserve the existing anonymous UID.
5. Keep syllabus and approved questions in versioned bundled JSON. Do not invent content or publish unreviewed questions.
6. Use the exact owner-scoped Firestore paths and field contracts in Part 7. Never weaken security rules to make a test pass.
7. Implement and test Firestore rules with the Firebase Emulator Suite before any real student data is used.
8. Follow the offline support matrix. Never claim a local photo is backed up or synced.
9. Implement one phase at a time. Keep the app compiling after each task. Do not proceed past a phase gate without approval.
10. Write unit, UI, emulator and integration tests as specified in Part 12. Report test commands and actual results; never claim a test passed if it was not run.
11. Do not put credentials, private keys, keystores or service-account files in source control or the APK.
12. Ask before changing a product decision, data schema, dependency architecture or MVP scope. Record approved changes in a decision log and update affected tests.
13. At the end of each task, report: files changed, behavior implemented, tests run and results, known defects, deferred work, and whether the build is currently successful.

## Appendix B: Phase prompts

**Phase 0 — Foundation**

> Implement the Android project using Kotlin, Jetpack Compose and Material 3. Configure Firebase Anonymous Authentication and Firestore only. Do not enable billing, Cloud Storage or Cloud Functions. Add the app architecture, navigation skeleton, bundled content loader and emulator-based Firestore security-rule tests from Parts 7 and 11–12. Produce a successful debug build and test instructions. Stop for approval.

**Phase 1 — Account, setup and homework**

> Implement anonymous account bootstrap, setup for Class 9/10, subject selection, optional Google credential linking to the same UID, Home Subject Shelves, subject page, homework CRUD, local reminders, timetable and themes. Local photo attachments are optional and device-only. Follow Parts 7–9 and the acceptance tests. Do not use OTP, Cloud Storage, Functions or billing. Stop for approval.

**Phase 2 — Daily practice**

> Load only approved bundled Maths and Science questions. Implement five-question daily practice, MCQ and accepted-variant short-answer marking, long-answer model answer/self-assessment, custom questions, sessions, streaks and initial badges. Follow Part 10 exactly. No AI. Add unit/UI tests and stop for approval.

**Phase 3 — Assessments**

> Implement exam dates, covered chapters, chapter progress, deterministic revision plans, marks, timed mock tests and Progress screen. Follow Part 10 and acceptance tests. Stop for approval.

**Phase 4 — Notes**

> Implement typed notes, subject/chapter organization and search. Optional local photo attachment may be implemented only if Part 8 requirements are satisfied. Do not implement voice notes or cloud file storage. Stop for approval.

**Phase 5 — Focus, deletion and release polish**

> Implement Focus timer, remaining approved badges, account/data deletion, sync/error/loading states, accessibility and release checklist. No AI, Cloud Functions, Cloud Storage or billing. Run all acceptance tests and report failures honestly. Do not distribute to other students until Part 13 release gates are approved.
