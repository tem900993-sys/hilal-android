# مصادر موثقة أثناء إعداد المشروع

تاريخ الفحص: 2026-11-23.

## مستندات الأهلة

- صفحة مواقيت 1447 هـ: https://www.sistani.org/arabic/archive/26930/
- ملف 1447 هـ PDF: https://www.sistani.org/downloads/ahelleh1447h.pdf
- صفحة مواقيت 1448 هـ: https://www.sistani.org/arabic/archive/26961/
- ملف 1448 هـ PDF: https://www.sistani.org/downloads/ahelleh1448hj.pdf
- ملف 1447 هـ الذي تربطه صفحة الأرشيف: https://www.sistani.org/downloads/ahelleh1447hj.pdf — تنزيل الملف بتاريخ 2026-11-23: 31 صفحة، SHA-256 `e1a8f71b4c13e2e512f9b2e13975c7a8d6a3508d03ad148cf248e23608fd1735`.
- يعتمد إصدار التطبيق المبدئي الذي طلبه المستخدم على 1447 هـ، لا 1448 هـ. يعرض PDF 1447 الحوادث الشهرية المطبوعة في الصفحات 7، 9، ...، 29.
- في الصفحة المطبوعة 7 من PDF 1447، يظهر دخول القمر يوم 4 تموز 2025 وخروجه يوم 7 تموز 2024. تمت معاينة الصورة الأصلية وأكدت أن 2024 مطبوعة في المصدر نفسه، لذا تُعرض كما هي مع ملاحظة التعارض ولا تُصحح آلياً.
- عند فحص الصفحتين في 2026-11-23، كانت صفحة 1447 تربط بملف `https://www.sistani.org/downloads/ahelleh1447hj.pdf`، وصفحة 1448 بملف `https://www.sistani.org/downloads/ahelleh1448hj.pdf`. الصفحتان تعرضان تنزيل PDF سنوياً، ولم يظهر رابط JSON أو API للبيانات.
- يصف كلا المستندين الحسابات بأنها توقعات فلكية لأفق مدينة النجف الأشرف، وينصان على أن بدايات الشهور تعتمد على ثبوت رؤية الهلال شرعاً وأن الحسابات لا تمثل رأياً شرعياً. لذلك تسجّل البيانات المهيكلة في التطبيق بوصفها «تاريخ تحرّي/توقع» لا قرار بداية شرعي.
- بصمة SHA-256 للملف المسترجع 1447: `3ec8fcbb7e8f8878d16723a3dee8f079719762033491be8be2ddfb99a6064a19`.
- بصمة SHA-256 للملف المسترجع 1448: `220fae960d4453a7f50e491cdca7443e2a24f4bf041365bf772071d36ad62b08`.
- تمت مراجعة تواريخ `predictedCrescentDate` الأربعة والعشرين في ملف JSON مقابل عبارات التوقع الشهرية في نصّي PDF؛ جميعها مطابقة للتاريخ المسائي المنشور، دون تحويل تاريخ التحري إلى إثبات لبداية الشهر. ظهر في النص المستخرج خطأ إحالة ثانوي يذكر رمضان 1446 داخل قسم 1447، بينما عنوان التوقع وتاريخه لبداية رمضان 1447 واضحان.

## استخراج الوقائع والحوادث من PDF السنوي

- الصفحة الرئيسية الرسمية: https://www.sistani.org/arabic/ — فُحصت لاكتشاف روابط أرشيف السنوات. لا يظهر مسار JSON/API؛ يتطلب التحديث قراءة رابط الأرشيف ثم رابط PDF.
- تحقق مباشر بتاريخ 2026-11-23 من HTML الرسمي: الصفحة الرئيسية تعرض رابط أرشيفي 1447 (`/arabic/archive/26930/`) و1448 (`/arabic/archive/26961/`)؛ أرشيف 1447 يربط `/downloads/ahelleh1447hj.pdf` وأرشيف 1448 يربط `/downloads/ahelleh1448hj.pdf`. يتعرف محلل الروابط على أحدث سنة 1448، لكن لا يعتمد التطبيق إلا إصدار 1447 المبدئي حتى مراجعة واعتماد المستخدم للتحديث.
- تنسيق أرشيف 1448: https://www.sistani.org/arabic/archive/26961/ — صفحة أرشيف رسمية مرتبطة بملف PDF السنوي.
- مواقيت 1448 PDF: https://www.sistani.org/downloads/ahelleh1448hj.pdf — يتضمن في الصفحات المطبوعة 7، 9، ...، 29 قسماً شهرياً للوقائع التاريخية والحوادث الفلكية؛ وتتضمن الصفحات الأخيرة ظواهر إضافية.
- مكتبة PDFBox Android: https://github.com/TomRoush/PdfBox-Android و https://central.sonatype.com/artifact/com.tom-roush/pdfbox-android — وثائق المشروع تعرض اعتماد Maven `com.tom-roush:pdfbox-android:2.0.27.0` وتهيئة موارد المكتبة قبل التحليل.
- تجربة محلية على ملف 1448 ثم ملف 1447 باستخدام PDFBox 2.0.27: استخراج النص الافتراضي يخلط ترتيب أجزاء العربية. تفعيل `PDFTextStripper.setSortByPosition(true)` حسّن ترتيب الصفوف وترك نصاً مقروءاً غالباً، لكنه لم يزل كل أخطاء ربط/ترميز الحروف. أُضيف اختبار وحدات يمرر النص المستخرج فعلياً من صفحات 1447 الاثنتي عشرة إلى المحلل ويتحقق من الفصل بين قسمي الشهر ومن بيانات التعارض المطبوع في صفحة 7. لا يُعتمد الاستخراج دون معاينة المستخدم، ويجب التحقق من وجود الأقسام الاثني عشر ومن نصٍّ غير فارغ لكل قسم قبل إنشاء مراجعة.
- دليل لغات Google ML Kit Text Recognition: https://developers.google.com/ml-kit/vision/text-recognition/v2/languages — قائمة اللغات المدعومة لا تتضمن العربية؛ لم يُختر كبديل OCR عربي.
- سياسة التنفيذ: لا يُعتمد أي PDF أو نص مستخرج تلقائياً. تُقبل فقط روابط HTTPS من `www.sistani.org`، ويُنزَّل الإصدار الجديد ويُستخرج إلى سجل مراجعة مستقل، مع حفظ بصمة الملف ورابط الصفحة وPDF ورقم الصفحة المطبوعة. يظل الإصدار المعتمد السابق فعالاً حتى موافقة المستخدم؛ أحداث المستخدم محفوظة في جدول مستقل. لا يتوفر جهاز Android أو محاكي في بيئة البناء الحالية، لذلك تم تجميع اختبار Instrumentation الذي يثبت عدم المساس بالأحداث الشخصية لكنه لم يُشغّل على جهاز.

## أدوات Android ونسخ SDK

- صفحة إصدارات Android Studio الرسمية: https://developer.android.com/studio/releases — القناة المستقرة في وقت الفحص تعرض Android Studio Rabbit 2 | 2026.2.2.
- جدول توافق AGP/Gradle/Studio: https://developer.android.com/build/releases/about-agp — AGP 9.3 يحتاج Gradle 9.5.0 على الأقل؛ اختير AGP 9.3.1 مع Gradle 9.5.0 تجنباً لعدم تطابق دعم Kotlin.
- توافق Kotlin Gradle Plugin: https://kotlinlang.org/docs/gradle-configure-project.html — Kotlin 2.4.21 يدعم بالكامل Gradle حتى 9.7.0 وAGP حتى 9.3.1؛ اختير Kotlin 2.4.21.
- سجل Kotlin: https://kotlinlang.org/docs/releases.html — إصدار 2.4.21 مستقر بتاريخ 2026-10-08.
- سياسة Google Play لمستوى API: https://developer.android.com/google/play/requirements/target-sdk — منذ 2026-08-31 يجب أن تستهدف التطبيقات الجديدة والتحديثات Android 16/API 36 أو أعلى. هذا المشروع الشخصي يختار Android 17/API 37 الحالي.
- دعم Kotlin المدمج في AGP 9: https://developer.android.com/build/migrate-to-built-in-kotlin — المشروع يستخدم Kotlin المدمج في AGP ولا يطبّق `org.jetbrains.kotlin.android`. يتطلب Compose compiler plugin توافقاً مع نسخة Kotlin المُدارة.
- إعلان Android الرسمي يؤكد إطلاق Android 17 بتاريخ 2026-06-16 وAPI37: https://android-developers.googleblog.com/2026/06/Android-17.html
- صفحة إعداد Android 17 الرسمية تشرح اختيار compileSdk وtargetSdk 37: https://developer.android.com/about/versions/17/setup-sdk
- يتيح AGP ضبط مستوى API الأساسي وSDK extension أو minor بصورة منفصلة عبر `compileSdk` و`compileSdkMinor`: https://developer.android.com/reference/tools/gradle-api/9.3/com/android/build/api/dsl/CommonExtension — يثبت المشروع API 37.1 بهذه الصيغة لأن إصدارات Compose المختارة تتطلب SDK 37.1.
- AndroidX Compose 1.12 (BOM 2026.08.00) رفع compileSdk إلى API37: https://android-developers.googleblog.com/2026/08/jetpack-compose-august-2026-release.html

## إصدارات مكتبات تم التحقق منها عبر مستودع Google Maven

تاريخ الاستعلام: 2026-11-23. نسخ ثابتة، مثبتة صراحةً في `gradle/libs.versions.toml`:

- Compose BOM 2026.11.01: https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/maven-metadata.xml
- Room 2.8.5: https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/maven-metadata.xml
- WorkManager 2.12.0: https://dl.google.com/dl/android/maven2/androidx/work/work-runtime-ktx/maven-metadata.xml
- Navigation Compose 2.10.2: https://dl.google.com/dl/android/maven2/androidx/navigation/navigation-compose/maven-metadata.xml
- Lifecycle Compose 2.11.1: https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-compose/maven-metadata.xml
- Activity Compose 1.13.0: https://dl.google.com/dl/android/maven2/androidx/activity/activity-compose/maven-metadata.xml
- Core KTX 1.19.1: https://dl.google.com/dl/android/maven2/androidx/core/core-ktx/maven-metadata.xml
- DataStore Preferences 1.3.0: https://dl.google.com/dl/android/maven2/androidx/datastore/datastore-preferences/maven-metadata.xml
- SQLite KTX 2.7.1: https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite/maven-metadata.xml
- SQLCipher Android Community Edition 4.20.0 وRoom 2 integration: https://github.com/sqlcipher/sqlcipher-android
- SQLCipher يستخدم قاعدة Room محلية مشفرة؛ مفتاح القاعدة يُنشأ عشوائياً ويُغلّف بمفتاح Android Keystore. لا تُرسل مفاتيح التشفير أو ملفات قاعدة البيانات إلى الخدمة.

## تكامل SQLCipher مع Room

- يشرح المستودع الرسمي إصدار SQLCipher Android وطريقة الربط مع Room 2 عبر `SupportOpenHelperFactory`، ويطلب تحميل المكتبة عبر `System.loadLibrary("sqlcipher")`: https://github.com/sqlcipher/sqlcipher-android
- دليل الترحيل الرسمي من Zetetic يوضح الحزم الجديدة واستبدال `SupportFactory` بـ `SupportOpenHelperFactory` ودور `openHelperFactory(...)` مع Room: https://www.zetetic.net/sqlcipher/sqlcipher-for-android-migration/
- دليل Android الرسمي يوصي بنقل معالجات Room المدعومة من Kapt إلى KSP: https://developer.android.com/build/migrate-to-ksp
- دليل Kotlin الرسمي يعرض KSP 2.3.10 مثالاً مع Kotlin 2.4.21؛ يعتمد المشروع KSP لمعالجة Room بعد أن أظهر Kapt عدم توافق kotlin-metadata 2.4 مع إصدار Room المثبت: https://kotlinlang.org/docs/ksp-quickstart.html
- ملاحظات AGP 9.3 الرسمية تحدد Gradle 9.5.0 وJDK 17 كحد أدنى وتذكر API 37 كأقصى مستوى يدعمه AGP 9.3: https://developer.android.com/build/releases/agp-9-3-0-release-notes
- صفحة أدوات Android الرسمية تصف `sdkmanager` وتخطيط حزم Android SDK: https://developer.android.com/tools
- حزمة `cmdline-tools;latest` الواردة في فهرس Google الرسمي `https://dl.google.com/android/repository/repository2-1.xml` كانت `commandlinetools-linux-16111833_latest.zip` عند الفحص. ملف `android` المضمن ELF x86-64، فيما بيئة البناء الحالية ARM64، لذا لم يمكن تشغيل مدير SDK داخل هذه البيئة حتى باستخدام الحزمة الرسمية الأحدث.


## إحداثيات مراكز المحافظات والتنبيهات المحلية

- بيانات إحداثيات مراكز المحافظات/المدن: [SimpleMaps Iraq Cities Database](https://simplemaps.com/data/iq-cities). تعرض صفحة البيانات أسماء المدن وخطي العرض والطول واسم المحافظة، وتعلن أن مجموعة المدن المجانية مرخصة تحت MIT. استُخدمت إحداثيات مراكز المحافظات المدرجة، وإحداثيات حلبجة للمدخل المحلي المقابل، من دون طلب موقع الجهاز.
- يحسب التطبيق وقت غروب تقريبي من إحداثيات المركز باستخدام معادلات الشمس القياسية، ثم يحوله إلى توقيت `Asia/Baghdad`. هذا وقت تنبيه تقريبي لا يحسب الرؤية ولا يغير توقع التاريخ السنوي المنشور لأفق النجف.
