# Arena AI Agent — وكيل Arena AI للأندرويد

تطبيق أندرويد على هيئة **Claude Code** من الداخل والخارج (عامل برمجة، مشاريع، مكتبة مهارات، إعدادات، أدوات Read/Write/Edit/Bash وبطاقات تفكير)، لكن **العقل المفكّر هو Arena AI** وليس Anthropic.

## ما تم بناؤه

| القسم | ما يحتويه |
|---|---|
| **Arena Agent** | محادثة وكيل مع تفكير معروض، بطاقات أدوات، قائمة أوامر `/`، اقتراحات، وذاكرة محلية. عقل محلي قابل للفحص (`AgentEngine`) بنفس دورة العمل: تحليل ← خطة ← أدوات ← نتيجة. |
| **المشاريع** | إنشاء/حذف/اختيار مشروع نشط يصبح سياقاً لكل مهمة. |
| **مكتبة المهارات** | **44 مهارة** بصيغة `SKILL.md` (frontmatter + prompt + أدوات مسموحة) عبر 9 مجالات: هندسة، أمان، ذكاء اصطناعي، بيانات، منتج، تسويق، مالية، بحث، إدارة، إبداع. بحث + تصنيف + تفعيل/تعطيل + عرض ملف المهارة. |
| **الأصوات الحقيقية** | ستوديو أصوات + محادثة صوتية حية. المحركان: **Fish Audio (S3 Pro / S2)** سحابياً + **أصوات Android TTS** محلياً دون مفتاح، مع استنساخ صوتي بأي `reference_id`. |
| **الإعدادات** | نماذج Arena-1 (Pro/Code/Lite/Voice)، مفتاح Fish Audio ونموذجه، المظهر، اللغة، سلوك الوكيل. |

## الأصوات — لماذا هي حقيقية؟

- **Fish Audio** (`fishaudio/fish-speech`, `fish-audio-python`, `fish-realtime`): نموذج `S3 Pro`/`S2` عبر `POST https://api.fish.audio/v1/tts` مع `reference_id` — نفس النماذج التي تُنتج أصواتاً بشرية واقعية على fish.audio، مع دعم تعدد المتحدثين والاستنساخ الصوتي. أضف مفتاحك من الإعدادات (fish.audio → My Voices → Copy Model Id لأي صوت تملكه).
- **بدون مفتاح**: التطبيق يرجع تلقائياً إلى أصوات الجهاز (Android `TextToSpeech`) حتى لا تتوقف الأصوات أبداً.
- **المحادثة الحية**: ميكروفون ← `SpeechRecognizer` ← عقل Arena AI ← نطق — نفس حلقة الأنظمة الصوتية المفتوحة (voice-chat-ai / dograh) مع ترقية Fish Audio.

## التشغيل والبناء

1. افتح المجلد في **Android Studio** (Hedgehog أو أحدث).
2. انتظر مزامنة Gradle.
3. شغّل على جهاز/محاكي أندرويد 8.0+ (API 26).
4. أو ابنِ APK: `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`

> ملاحظة: أُنتجت هذه النسخة كمشروع مصدري كامل؛ الملف `local.properties` في النسخة المحلية يشير إلى SDK بيئة البناء وقد تحتاج تعديله لمسار SDK جهازك.

## بنية الكود

```
app/src/main/java/ai/arena/agent/
├── MainActivity.kt            # تنقّل سفلي + عارض التنقل
├── data/                      # النماذج، التخزين المحلي، مستودع المهارات
├── engine/AgentEngine.kt      # عقل Arena AI ودورة عمل الوكيل
├── voice/                     # FishAudioService (OkHttp) + VoiceService (TTS/STT)
└── ui/                        # AppViewModel + شاشات Compose الخمس
app/src/main/assets/skills.json  # كتالوج المهارات (44 مهارة)
```

## النسخة التفاعلية للويب

مجلد `web-preview/index.html` (داخل هذا المستودع) — نفس الواجهة والوظائف تعمل في المتصفح (أصوات المتصفح + Fish Audio + تعرف صوتي) للمعاينة الفورية قبل تثبيت APK.

## مصادر مفتوحة استُلهِم منها

Fish Speech / Fish Audio Python / Fish Realtime · مكتبتا claude-skills وclaude-skills-library · voice-chat-ai · dograh · GitHub topics: voice-ai / fish-speech / claude-skills.  
جميع المهارات والأصوات المدمجة في هذا التطبيق أصلية ومكتوبة خصيصاً لخدمة **Arena AI**.

## 🔄 بناء تلقائي عبر GitHub Actions

- عند كل دفع إلى `main` أو Pull Request، يُبنى **Debug APK** تلقائياً
  عبر `.github/workflows/build.yml` ويُرفع كـ **Artifact** لمدة 30 يوماً
  (Actions → run → Artifacts → `ArenaAI-Agent-debug-<sha>`).
- عند دفع وسم إصدار (`git tag v1.0.1 && git push --tags`)، يُبنى
  **Release APK** وينشر كـ GitHub Release عبر `.github/workflows/release.yml`.

## رفع المشروع إلى GitHub

```bash
git remote add origin https://github.com/xnxnx8829-cmyk/ARE.git
git branch -M main
git push -u origin main
```
