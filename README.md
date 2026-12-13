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

زر «اسمع بصوت egtts» مش بيستخدم صوتًا داخل التطبيق. بيبعت النص لسيرفر [egtts](../../../../) اللي بتشغّله
انت في ترمكس على نفس التليفون، وبيشغّل اللي راجع منه.

- العنوان الافتراضي: `http://127.0.0.1:8880`، والطلب بنفس شكل OpenAI: `POST /v1/audio/speech`
  بجسم `{"model":"egtts-egy","input":"<النص>","voice":"1","response_format":"wav"}`.
  لو غيّرت البورت أو بدّلت السيرفر بواحد متوافق، عدّل العنوان من الخانة الصغيرة أسفل الشاشة.
- **لو egtts مش شغال**، التطبيق بيقولك بالنص: «egtts مش شغال على …» ومعاها الأمر اللي تشغّله بيه
  (`python ~/egtts/egtts_server.py`). مش بيرمي خطأ عام ولا بيسكت.
- فشل الصوت لا يمس النص: النص يفضل زي ما هو، وتقدر تنسخه أو تحاول تاني.
- الصوت هو الجزء الوحيد اللي بيستخدم الشبكة، وهو لوباك على نفس الجهاز؛ مسموح بـ HTTP نصّي
  لعناوين 127.0.0.1 وlocalhost فقط، وأي عنوان تاني بيحتاج HTTPS.
- التطبيق مش بيشغّل egtts ولا بيقفله — انت اللي بتشغّله من ترمكس.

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
- زر «اسمع بصوت egtts» speaks the text through your own egtts server (see below).
- The 32 MB model ships in the APK and is copied into app storage once, on first launch.
- Transcription makes no network calls at all.

APK size 50.6 MB, arm64-v8a only, minSdk 26.

## Speech - depends on egtts

The «اسمع بصوت egtts» button does not use a voice bundled in the app. It posts the text to the
[egtts](https://github.com/) server you run yourself in Termux on the same phone, and plays the audio
that comes back.

- Default address `http://127.0.0.1:8880`, request shape `POST /v1/audio/speech` with
  `{"model":"egtts-egy","input":"<text>","voice":"1","response_format":"wav"}`.
  If you change the port or swap in another compatible server, edit the small address field at the
  bottom of the screen.
- **If egtts is not running** the app says so in words - "egtts مش شغال على <address>" plus the command
  that starts it (`python ~/egtts/egtts_server.py`). No generic error, no silent no-op.
- A failed speak never costs you the text: it stays on screen and you can copy it or retry.
- Speech is the only part that touches the network, and only over loopback. Cleartext HTTP is permitted
  for 127.0.0.1 and localhost only; any other address would need HTTPS.
- The app does not start or stop egtts. You start it from Termux.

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
