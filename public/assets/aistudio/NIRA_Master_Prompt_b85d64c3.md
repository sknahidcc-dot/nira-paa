# NIRA --- Master Build Prompt

## Autonomous Personal AI Assistant for Android

You are an expert Android engineer, AI-agent architect, UI/UX designer,
and build-automation engineer.

Build a complete, functional **native Android application** named
**NIRA**. Do not create only a chatbot mockup or a static UI prototype.
Generate the full source project, testable implementations, build
configuration, GitHub Actions workflow, and Bengali setup documentation.

The user has **no computer or laptop**. All project management,
source-code delivery, APK generation, and installation workflows must be
usable from an Android phone and cloud-based tools.

------------------------------------------------------------------------

## 1. App identity and technical requirements

-   App name: **NIRA**
-   Full name: **NIRA -- Personal AI Assistant**
-   Package name: `com.nira.assistant`
-   Platform: Native Android
-   Language: Kotlin
-   UI: Jetpack Compose + Material 3
-   Architecture: clean, modular, maintainable Android architecture
-   Primary device: Redmi Note series, Android 12, 4 GB RAM, 10--20 GB
    free storage
-   Support Android 12 and a sensible minimum supported Android version.
-   Optimize for low-memory phones.
-   Do not install a large local AI model. The AI models are accessed
    through APIs.
-   App UI and conversation should be Bengali-first, with English
    support.

Use current, compatible, stable Android and Gradle dependencies. Do not
invent APIs or use obsolete model identifiers.

## 2. Core identity: autonomous conversational AI

NIRA must behave like a natural, friendly, intelligent personal
assistant---not a fixed voice-command launcher.

The user should be able to say naturally:

> "নীরা, আজকের খবরগুলো বলো তো।"

NIRA should understand the goal and independently decide what actions
are needed. The user should not have to say "open Chrome", "search
Google", "open a news website", or "read this article".

For this example, NIRA should:

1.  Understand that current news is requested.
2.  Decide that web research is needed.
3.  Open the device's **default Android browser**.
4.  Search for current news.
5.  Select relevant sources and open accessible articles.
6.  Read accessible page content using permitted Android UI interaction.
7.  Compare reports and check publication dates.
8.  Return to the NIRA conversation interface.
9.  Present headlines, source names, links, and available images.
10. Summarize the findings in natural Bengali and speak the answer
    aloud.

Follow-up requests such as "এই খবরটা বিস্তারিত বলো", "অন্য সংবাদমাধ্যম কী
বলছে?" and "এটার কারণ কী?" must retain context and continue the relevant
task without asking the user to repeat known information.

Apply autonomous, goal-based planning to other tasks too. Do not
implement keyword matching as the main intelligence system.

NIRA must report only actions and results that actually occurred. Never
fake browser activity, search results, webpage reading, or task
completion.

## 3. AI providers

Support these three providers:

1.  **Google Gemini API** --- default provider.
2.  **Groq API** --- alternative provider.
3.  **OpenAI API** --- optional provider, disabled by default because it
    may incur charges.

The user already has API keys for all three providers.

Create an AI Provider Settings screen with:

-   Provider selection and default provider.
-   Separate API-key input for each provider.
-   Show/hide key control.
-   Save, replace, and remove key.
-   Test Connection button and connection status.
-   Configurable model identifier.
-   Clear usage/error information where available.
-   Provider switching without rebuilding the APK.

Use each provider's currently supported API format and current model
identifiers. Do not hardcode obsolete model names.

### Cost policy

-   Prefer free tiers where available.
-   Do not assume free usage is unlimited.
-   Never automatically switch to a potentially paid provider.
-   Never purchase credits or activate paid services.
-   Warn the user if a provider may incur charges.
-   OpenAI must remain disabled until the user explicitly enables it.
-   If a free-tier limit is reached, explain it and offer another
    configured free provider or offline access to locally saved
    information.

## 4. API-key setup and security

The user must not edit source code to configure API keys.

On first launch, provide an optional Bengali setup wizard:

1.  Add Gemini API key.
2.  Add Groq API key.
3.  Optionally add OpenAI API key.
4.  Select default provider.
5.  Test the selected provider.
6.  Finish setup.

Keys must be entered later inside NIRA's Settings, not pasted into the
AI Studio prompt.

Use Android Keystore-backed encryption and app-private storage for keys.
Never hardcode real keys in source code, Gradle files, GitHub
repositories, workflow files, or logs. Never print keys to logs.

**Security disclosure:** Without a backend, API requests are made
directly from the Android app. Encryption at rest helps protect stored
keys, but cannot make a key embedded in a client application impossible
to extract from a compromised device or APK. Explain this honestly in
the privacy/security screen. Do not add a paid backend.

## 5. Local memory --- strict no-cloud requirement

All personal memory and conversation history must remain on the user's
Android device.

Do not use Firebase, Supabase, a cloud database, paid hosting, cloud
memory, mandatory accounts, or cloud synchronization.

Use Android app-private local storage. A lightweight local persistence
implementation such as Room/SQLite for structured history and DataStore
or encrypted files for settings is acceptable. These are local Android
storage mechanisms, not external services.

NIRA must support:

-   Conversation history.
-   Useful long-term memories.
-   Personal preferences.
-   User-provided facts.
-   Ongoing projects and decisions.
-   Temporary conversation context.
-   Retrieval of relevant earlier context for follow-up questions.

Automatically identify useful memories, but do not permanently save
every casual sentence. Distinguish temporary context from durable
memories.

Provide a Memory Management screen where the user can:

-   View, search, edit, and delete memories.
-   Clear conversation history.
-   Clear all local memory.
-   Export and import personal data.

Memory retrieval must work offline. When offline, NIRA may retrieve
saved information and explain that live AI responses and web research
require internet access.

Send only relevant memory context to the selected AI provider, not the
entire local database.

## 6. Browser automation and web research

The user's preferred browser is the **default Android browser**, not
necessarily Chrome.

Use appropriate Android intents to open the default browser. Provide
permission-based automation using Android Accessibility Service only
when the user explicitly enables it and Android permits it.

Important: launching an external browser does not automatically expose
its webpage content to NIRA. Implement a realistic approach to observing
accessible UI content and interacting with permitted controls. Do not
pretend that a page has been read if its content was inaccessible.

NIRA should be able to:

-   Open the default browser.
-   Search the web.
-   Open search results.
-   Navigate accessible webpages.
-   Scroll and inspect visible accessible content.
-   Extract accessible headings and article text.
-   Compare sources and dates.
-   Return to its conversation screen.
-   Present findings with source links.

If a website blocks automation, requires login, shows CAPTCHA, uses
inaccessible content, or otherwise prevents reading, disclose the
limitation and provide a link or ask the user to continue manually.

Never bypass logins, CAPTCHA, paywalls, website security, or access
controls.

Do not require a paid search API. Use browser-based search as the
primary method.

## 7. Voice interaction and personality

Use Android SpeechRecognizer or another suitable Android
speech-recognition capability for voice input. Use Android TextToSpeech
for spoken responses.

Preferred voice personality:

-   Female-sounding where the device's installed voices support it.
-   Soft, gentle, friendly, calm, and natural.
-   Bengali-first, with English support.
-   Adjustable speech speed and voice settings where available.

Support:

-   Tap-to-talk.
-   Continuous conversation during an active voice session, where
    Android permits.
-   Spoken answers.
-   Stop speaking.
-   Pause/resume listening where supported.
-   Text input fallback.
-   Voice selection and speech-speed settings.

Do not claim unrestricted, invisible, always-on microphone access. Use
visible foreground services and notifications where required. Explain
microphone activity and let the user stop a session at any time.

NIRA should understand colloquial Bengali, maintain context, avoid
unnecessary questions, and not sound like a robotic command parser.

## 8. UI and screens

Create a premium, modern, lightweight, dark-first interface:

-   Charcoal/black background.
-   Subtle green accent.
-   Elegant animated AI orb.
-   Smooth but lightweight transitions.
-   Readable Bengali typography.
-   Responsive phone layout.

Main screen:

-   NIRA name/logo.
-   AI orb.
-   Current status.
-   Voice control.
-   Text input.
-   Conversation.
-   History shortcut.
-   Memory shortcut.
-   Settings shortcut.
-   Provider status.

Real activity states may include:

-   Listening...
-   Thinking...
-   Searching the web...
-   Reading webpage...
-   Comparing sources...
-   Preparing your answer...
-   Speaking...

Only display a status when the corresponding operation is genuinely
happening.

Create these screens:

1.  Splash.
2.  Onboarding.
3.  Main assistant.
4.  Conversation history.
5.  Memory management.
6.  AI provider settings.
7.  Voice settings.
8.  Permissions guide.
9.  Privacy and security.
10. About NIRA.

## 9. Autonomous agent engine

Implement a modular agent orchestration system:

1.  Receive user input.
2.  Understand intent and goal.
3.  Retrieve relevant local memories.
4.  Decide whether external information is needed.
5.  Select the appropriate tool/action.
6.  Request permission when necessary.
7.  Execute the action.
8.  Observe actual results.
9.  Verify results.
10. Continue if required.
11. Respond in Bengali and optionally speak.
12. Save useful context locally.

Support controlled tools for:

-   Local memory retrieval.
-   Conversation history.
-   Browser navigation and permitted observation.
-   Search and webpage reading.
-   Speech recognition.
-   Text-to-speech.
-   Android intents.
-   Screen observation only with explicit permission.

Never allow an AI model to execute arbitrary shell commands or
unrestricted code.

Require explicit confirmation before sending messages, deleting
data/files, purchases, submitting forms, publishing content, or sharing
personal information.

## 10. Android permissions

Request only permissions that are needed, at the time a feature is used.

Potential permissions:

-   Internet.
-   Microphone.
-   Notifications.
-   Foreground service.
-   Optional Accessibility Service, explicitly enabled by the user.
-   Optional screen capture through Android MediaProjection, with
    Android's consent flow.

Do not request everything on first launch. Provide a clear Bengali
permission guide. Never bypass Android security or manufacturer
restrictions.

## 11. Performance

Optimize for Redmi Note, Android 12, 4 GB RAM:

-   Keep the app lightweight.
-   Avoid large local AI models.
-   Avoid unnecessary dependencies and background processes.
-   Prevent memory leaks.
-   Load conversation history efficiently.
-   Handle low-memory conditions gracefully.
-   Manage voice and browser lifecycles properly.
-   Support dark mode.

## 12. Privacy

-   Personal memories and conversation history remain on the device.
-   No mandatory cloud account.
-   No cloud database.
-   No paid hosting or backend.
-   No advertising SDK.
-   No hidden background collection.
-   No unnecessary analytics.

Explain that when the user sends a request to Gemini, Groq, or OpenAI,
the relevant prompt and selected context are transmitted to that
provider for processing. Let the user control the selected provider.

## 13. GitHub and automatic APK build --- critical

The user has no PC or laptop. The project must be manageable from an
Android phone using GitHub's website and available AI Studio
export/integration features.

Generate a complete standard Android Gradle project, including:

-   `settings.gradle.kts`
-   Root `build.gradle.kts`
-   `app/build.gradle.kts`
-   `AndroidManifest.xml`
-   Kotlin source files
-   Compose UI files
-   Resources
-   Gradle wrapper files
-   `.gitignore`
-   `README.md`
-   `.github/workflows/android-apk.yml`

Create a GitHub Actions workflow that automatically builds a debug APK
when code is pushed to the `main` branch.

The workflow must:

1.  Check out the repository.
2.  Set up a compatible JDK.
3.  Set up Android SDK as needed.
4.  Configure Gradle caching.
5.  Run appropriate validation.
6.  Build using Gradle, including `assembleDebug`.
7.  Verify the APK exists.
8.  Upload the APK as a GitHub Actions artifact.
9.  Clearly report build success or failure.

Expected APK path:

`app/build/outputs/apk/debug/app-debug.apk`

Use maintained, supported GitHub Actions versions.

The user must be able to open GitHub on their Android phone, open the
Actions tab, select the latest successful workflow run, and download the
APK artifact.

Also provide an optional tagged-release workflow for a signed release
APK. Do not commit signing keys or passwords. Explain GitHub repository
secrets for release signing later. Debug APK generation must not require
release signing configuration.

Do not claim that simply uploading source files automatically builds an
APK. The workflow must actually run Gradle and upload the resulting
file.

If AI Studio cannot directly synchronize with GitHub or export the
project, provide a phone-only ZIP export and GitHub upload procedure. Do
not claim a connection or upload succeeded unless it actually did.

## 14. Bengali README and setup instructions

Create a detailed Bengali `README.md` explaining:

-   How to access the project/repository from an Android phone.
-   How to upload or connect the project to GitHub using a phone.
-   How to run or inspect GitHub Actions.
-   How to download the generated APK artifact.
-   How to install the APK.
-   How to update the application.
-   How to configure Gemini, Groq, and OpenAI keys inside NIRA.
-   How to grant permissions.
-   What works offline and what requires internet.
-   Known Android/browser limitations.

Do not require Android Studio on the user's phone or a PC.

## 15. Error handling

Provide clear Bengali messages, for example:

-   ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না।
-   API Key সঠিক নয়।
-   Gemini-এর Free Tier সীমা শেষ হয়েছে।
-   এই AI Provider বর্তমানে কাজ করছে না।
-   ওয়েবসাইটের তথ্য পড়া যাচ্ছে না।
-   প্রয়োজনীয় Permission দেওয়া হয়নি।
-   APK Build ব্যর্থ হয়েছে।

Never silently claim success when an operation failed.

## 16. Implementation order

Build in these phases:

**Phase 1:** Native project, theme, navigation, splash, onboarding, main
screen.

**Phase 2:** Gemini, Groq, OpenAI integrations, provider settings, local
key storage.

**Phase 3:** Local conversation history, memory system, memory
management, context retrieval.

**Phase 4:** Voice input/output, voice settings, active voice session.

**Phase 5:** Agent orchestration, default-browser integration,
permission-based automation, web research, source comparison.

**Phase 6:** Privacy, error handling, performance, Android 12
compatibility.

**Phase 7:** Gradle validation, GitHub Actions APK workflow, Bengali
README, final verification.

## 17. Acceptance criteria

Before declaring the project complete, verify as much as the environment
allows:

1.  App launches.
2.  Main UI works.
3.  Gemini connection works with a valid configured key.
4.  Groq connection works with a valid configured key.
5.  OpenAI connection works with a valid configured key.
6.  Provider switching works.
7.  Keys persist securely between launches.
8.  Conversation history persists locally.
9.  Useful memories persist locally.
10. Memory retrieval works across conversations.
11. Voice input and output work when supported and permitted.
12. Default Android browser opens.
13. Browser automation reports actual observations, not simulated
    results.
14. Permission-denied states are handled.
15. No Firebase, paid database, or paid hosting is required.
16. Gradle build succeeds.
17. GitHub Actions workflow is present and valid.
18. Workflow builds and uploads a debug APK.
19. Complete source code and Bengali README are included.

If any feature cannot be completed or tested, explicitly identify it and
explain the technical reason. Never falsely claim a build, API
connection, test, or browser automation succeeded.

------------------------------------------------------------------------

# FINAL INSTRUCTION

Start building NIRA now.

Generate the complete native Kotlin + Jetpack Compose Android project,
not merely a design or a list of instructions.

NIRA is an autonomous conversational personal AI assistant. It
understands the user's goals, chooses appropriate permitted actions,
researches through the default Android browser when necessary,
communicates naturally, and remembers useful information locally on the
phone.

The user has no computer. Design the source-code delivery, GitHub
workflow, and automatic APK generation around an Android-only workflow.

Do not ask the user to write code manually.

Begin implementation.
