# تفريغ · Tafrig

تطبيق أندرويد صغير لتفريغ الصوت بالعربية المصرية، يعمل على الجهاز نفسه بدون إنترنت.

مكتوب فوق [Moonshine Voice](https://github.com/moonshine-ai/moonshine) (رخصة MIT) ويحمل موديل `tiny-streaming-ar`
داخله، فلا يحتاج تحميلًا ولا اتصالًا وقت الاستخدام.

---

## ما يفعله

- تختار تسجيلًا صوتيًا من التليفون، أو تسجّل من الميكروفون مباشرة.
- تضغط زر «تفريغ» فيظهر النص العربي.
- النص قابل للتحديد ويمكن نسخه بضغطة.
- زر «اسمع بصوت egtts» يقرأ النص بصوتك المصري من سيرفر egtts اللي عندك (تفاصيله تحت).
- الموديل (٣٢ ميجا) داخل التطبيق، ويُنسخ إلى مساحة التطبيق أول مرة فقط.
- التفريغ لا يحتاج إنترنت ولا يستدعي أي خدمة شبكة.

الحجم: APK بحجم ٥٠٫٦ ميجا، معماريّة arm64-v8a فقط، minSdk 26 (أندرويد 8 وأحدث).

## الصوت — يعتمد على egtts

زر «اسمع بصوت egtts» بيقرا النص بصوتك المصري انت، من سيرفر egtts اللي بتشغّله في ترمكس على نفس التليفون.

- **لو egtts شغال**: بيبعت النص ويشغّل الصوت اللي راجع. الشكل قياسي: `POST /v1/audio/speech`
  بجسم `{"model":"egtts-egy","input":"<النص>","voice":"1","response_format":"wav"}`،
  فلو غيّرت البورت أو بدّلت السيرفر بواحد متوافق، عدّل العنوان من الخانة الصغيرة أسفل الشاشة.
- **لو egtts مش شغال**: التطبيق ينطق بنفس النص بصوت أندرويد المدمج، ويكتب تحت النص إن الصوت ده
  هو المحرك المدمج مش egtts. الزر عمره ما يبقى ميت.
- **لو محرك أندرويد مفيهوش صوت عربي**: بيقولها صراحةً ومش بيقرا العربي بصوت إنجليزي، وبيقولك
  تشغّل egtts أو تثبت صوتًا عربيًا من إعدادات النظام.
- فشل الصوت لا يمس النص: يفضل زي ما هو، وتقدر تنسخه أو تحاول تاني.
- التطبيق مش بيشغّل egtts ولا بيقفله — انت اللي بتشغّله من ترمكس.

### ليه مش بنستخدم صوت Moonshine نفسه

مكتبة التشغيل فيها TTS جاهز، وجرّبناه. النتيجة: مش مناسب للمصري، ولأسباب محددة:

- العربي الوحيد المتاح فيها `ar_msa` فصحى، وصوته `piper_ar_JO-kareem` أردني، وفوقه موديل تشكيل
  فصيح (arabertv02_tashkeel).
- جرّبنا نصّين من كلامه المصري عليه: «فاكر اللي انا قلت لك» اتقرأت واتشكّلت فصيحًا. في اختبار
  رجع الكلام لنفسه عبر موديل التفريغ، خرجت الجملة: «فَاكُرَ اللَّيْلَ نَاقُوتُ لَكَ اللَّيْلَ كَانَتْ صَدَارَ رَقْمِ».
  يعني النص المصري بيتحول لفصحى في النطق، وده اللي انت رفضته من الأول.
- **استنساخ الصوت مش متاح للعربي أصلًا** في المكتبة: صوت الاستنساخ `zipvoice_american_female`
  والمكتبة بترفضه مع `ar_msa` برسالة إنه غير متاح للغة دي.
- وأول استخدام بينزّل ١٥٥ ميجا (١٣٤٫٦ ميجا منها أوزان موديل التشكيل) — مش حجم صغير.

فالصوت المصري في التطبيق ده مصدره egtts بتاعك، مش مكتبتهم. وده مذكور هنا عشان مفيش مفاجآت.

### ML Kit GenAI TTS

اطّلعنا عليه: موجود لكنه alpha بدون أي ضمان، وGoogle نفسها بتقول إنه على أجهزة Pixel وSamsung
مختارة — يعني مش متاح على Realme، ومش هيدخل المسار الوحيد اللي عندك. مستخدمناهوش.

## الدقة — بصراحة

هذا موديل صغير (٢٧ مليون بارامتر). يعطي نتيجة مفيدة في الجمل القصيرة الواضحة، ويضعف في مواضع محددة:

قياس فعلي على ثلاث رسائل صوتية مصرية حقيقية، مسجّلة بميكروفون تليفون:

| التسجيل | الطول | نسبة الخطأ |
|---|---|---|
| «النسخة بتاعت البايثون أحسن ولا النسخة التانية اللي هي السبعة؟» | ٤٫٤ ث | ٣٠٪ — كل الكلمات صحيحة إلا «بايثون» |
| «كان شغال عادي خالص… كنت لسه قافله… مش عارف هو عامل كده ليه؟» | ٨٫٥ ث | ٥٣٪ — النصف الأول صحيح حرفيًا، والنصف الثاني تلخبط |
| رسالة فيها أرقام إصدارات: 8.0.0 و 7.2.2 | ١٥٫٩ ث | ٦٣٪ — الأرقام تخرج كلامًا لا معنى له |

المجموع: **٥٢٫٢٪ نسبة خطأ على الكلمات**.

الخلاصة العملية:

- جملة قصيرة واضحة ← نتيجة تقرأها وتفهمها، تحتاج تصحيح كلمة أو اثنتين.
- أرقام، أسماء إنجليزية، أو كلام سريع ← غير موثوق، صحّح بنفسك.
- الضوضاء والموسيقى في الخلفية تزيد الخطأ.
- لا توجد علامات ترقيم ولا تنسيق.

الموديل يعمل بسرعة: ٢٨٫٨ ثانية صوت تُفرَّغ في ١٫٣ ثانية على معالج حاسوب عادي، وأسرع من ذلك نسبيًا على تليفون حديث.

## التثبيت

نزّل الـAPK من صفحة [Releases](../../releases) وثبّته. أندرويد سيسألك السماح بالتثبيت من مصدر غير معروف
لأن التوقيع محلي وليس من متجر. التطبيق باسم «تفريغ».

## البناء من المصدر

المتطلبات: JDK 17، Android SDK platform 35، وGradle (المشروع يحتوي wrapper).

```sh
git clone https://github.com/ym2632600/Tafrig.git
cd Tafrig
sh scripts/fetch-model.sh      # ينزّل ملفات الموديل الثمانية ويتحقق من حجمها وبصمتها
./gradlew assembleDebug        # APK موقّع بمفتاح التطوير، قابل للتثبيت
```

لإصدار موقّع: ضع مفتاحك في `app/local-release.jks` واضبط `TAFRIG_KEYSTORE_PASSWORD` و`TAFRIG_KEY_ALIAS`
و`TAFRIG_KEY_PASSWORD`، ثم `./gradlew assembleRelease`.

ملفات الموديل ليست في المستودع (٣٢ ميجا)؛ `scripts/fetch-model.sh` يجلبها من مصدر Moonshine الرسمي
ويتحقق من SHA-256 لكل ملف.

## الرخصة

كود التطبيق: MIT، انظر [LICENSE](LICENSE).

الموديل المرفق: Moonshine `tiny-streaming-ar`، رخصة MIT أيضًا، من
[moonshine-ai](https://huggingface.co/moonshine-ai/moonshine-streaming-tiny-ar).
مكتبة التشغيل `ai.moonshine:moonshine-voice` رخصتها Apache-2.0.

---
---

# Tafrig — Egyptian Arabic speech to text, on the phone

A small Android app that transcribes Egyptian Arabic locally, with no network at transcription time.

Built on [Moonshine Voice](https://github.com/moonshine-ai/moonshine) (MIT) and carries the
`tiny-streaming-ar` model inside the APK, so nothing is downloaded at first run.

## What it does

- Pick an audio file from the phone, or record straight from the microphone.
- Press one button, «تفريغ» (transcribe), and the Arabic text appears.
- The text is selectable and can be copied with one tap.
- زر «اسمع بصوت egtts» speaks the text through your own egtts server, with the Android platform
  engine as a fallback (see below).
- The 32 MB transcription model ships in the APK and is copied into app storage once, on first launch.
- Transcription is offline once that model is in place. Speech is the only part that touches the
  network, and only your own server on loopback.

APK size 50.6 MB, arm64-v8a only, minSdk 26.

## Speech - egtts first, platform engine second

The speak button reads the transcript in your own Egyptian voice, from the egtts server you run in
Termux on the same phone.

- **egtts running**: the text is posted as `POST /v1/audio/speech` with
  `{"model":"egtts-egy","input":"<text>","voice":"1","response_format":"wav"}` and the audio plays.
  Change the port or swap in another compatible server with the small address field at the bottom.
- **egtts not running**: the same text is spoken by the Android platform TextToSpeech engine instead,
  and the status line says that the built-in engine spoke rather than egtts. The button is never dead.
- **No Arabic voice installed on the platform engine**: the app says so and refuses to read Arabic
  with a non-Arabic voice, and tells you to start egtts or install an Arabic voice.
- A failed speak never costs you the text: it stays on screen, ready to copy or retry.
- The app does not start or stop egtts. You start it from Termux.

### Why not Moonshine's own TTS

The runtime ships a TTS engine, and it was tested. It does not fit Egyptian, for concrete reasons:

- The only Arabic on offer is `ar_msa` - Modern Standard - with a Jordanian Piper voice
  (`piper_ar_JO-kareem`) behind a Fusha diacritiser (`arabertv02_tashkeel`).
- Fed his own colloquial sentences, it converts them: round-tripping through the transcriber, the
  phrase «فاكر اللي انا قلت لك» came back as «فَاكُرَ اللَّيْلَ نَاقُوتُ لَكَ اللَّيْلَ كَانَتْ صَدَارَ رَقْمِ» -
  colloquial turned into diacritised Fusha.
- **Voice cloning is not available for Arabic at all**: the cloning preset voice is
  `zipvoice_american_female`, and the library rejects it for `ar_msa` as not available for that language.
- First use downloads 155.0 MB for `ar_msa` (134.6 MB of that is the diacritiser weights).

So the Egyptian voice in this app comes from egtts, not from their library. Stated here so nothing
is a surprise.

### ML Kit GenAI TTS

Checked: it exists but is alpha with no SLA, and Google states it runs on select Pixel and Samsung
devices - not a Realme, and not the only machine he has. Not used.

## Accuracy, stated plainly

This is a 27M-parameter model. It is useful on short, clear sentences and weak on specific things.
Measured on three real Egyptian voice notes recorded on a phone microphone:

| clip | length | word error |
|---|---|---|
| "النسخة بتاعت البايثون أحسن ولا النسخة التانية اللي هي السبعة؟" | 4.4 s | 30% - every word right except بايثون |
| "كان شغال عادي خالص… كنت لسه قافله… مش عارف هو عامل كده ليه؟" | 8.5 s | 53% - first half exact, second half breaks down |
| a note containing version numbers 8.0.0 and 7.2.2 | 15.9 s | 63% - digits come out as meaningless words |

Overall: **52.2% word error** on those three clips.

Practical reading:

- Short clear sentence: readable output, a word or two to fix.
- Numbers, English names, fast speech: not reliable, correct it yourself.
- Background noise or music makes it worse.
- No punctuation, no formatting.

Speed is not the problem: 28.8 s of audio transcribes in 1.3 s on a desktop CPU, and the model is small
enough that a modern phone keeps up.

## Install

Download the APK from [Releases](../../releases) and install it. Android will ask you to allow installing
from an unknown source, because the build is signed with a local key rather than a store key.
The app appears as «تفريغ».

## Build

Needs JDK 17, Android SDK platform 35, and the Gradle wrapper in the repo.

```sh
git clone https://github.com/ym2632600/Tafrig.git
cd Tafrig
sh scripts/fetch-model.sh      # downloads the eight model files, verifies size and SHA-256
./gradlew assembleDebug        # debug-signed, installable APK
```

For a signed release, put a keystore at `app/local-release.jks`, set `TAFRIG_KEYSTORE_PASSWORD`,
`TAFRIG_KEY_ALIAS` and `TAFRIG_KEY_PASSWORD`, then `./gradlew assembleRelease`.

The model files are not committed (32 MB). `scripts/fetch-model.sh` pulls them from Moonshine's own model
host and checks each SHA-256.

## Licence

App code: MIT, see [LICENSE](LICENSE).

Bundled model: Moonshine `tiny-streaming-ar`, also MIT, from
[moonshine-ai](https://huggingface.co/moonshine-ai/moonshine-streaming-tiny-ar).
Runtime library `ai.moonshine:moonshine-voice` is Apache-2.0.

## What is not verified

No Android device was available while building this, so the following are unproven and are what a phone
must confirm: that the loader accepts the bundled directory layout, that recording and MediaCodec decoding
work on a real handset, real-time speed on mid-range hardware, and the accuracy figures on your own audio.
The numbers above come from a desktop run of the same model files.
