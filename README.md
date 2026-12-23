<div align="center">

# 📒 دفترچه تلفن · PhoneBook

**دفترچه تلفن فارسی برای ارسال پیامک گروهی — بدون اینترنت، بدون تبلیغ**
**A Persian phone book for bulk-SMS lists — offline, ad-free**

[![Build APK](https://github.com/AbbasJun/KotlinCustomPhonebook/actions/workflows/build-apk.yml/badge.svg)](https://github.com/AbbasJun/KotlinCustomPhonebook/actions/workflows/build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/AbbasJun/KotlinCustomPhonebook?label=release)](https://github.com/AbbasJun/KotlinCustomPhonebook/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)

[⬇️ دانلود / Download](https://github.com/AbbasJun/KotlinCustomPhonebook/releases/latest)

</div>

---

<div dir="rtl" align="right">

# 🇮🇷 فارسی

## معرفی
«دفترچه تلفن» یک اپلیکیشن بومی اندروید (Kotlin + Jetpack Compose) برای مدیریت مخاطبین و ساخت **فهرست شماره‌ها برای سایت‌های ارسال پیامک** است. رابط کاربری کاملاً فارسی و راست‌به‌چپ است و همهٔ اطلاعات فقط روی گوشی شما می‌ماند؛ هیچ دادهٔ شخصی به اینترنت فرستاده نمی‌شود.

## ✨ امکانات

| | |
|---|---|
| 📥 **ورود از فایل** | اکسل (`xlsx` و `xls` قدیمی)، `CSV` و `TXT` |
| 🧭 **نگاشت ستون‌ها** | خودتان مشخص می‌کنید هر ستون چیست (موبایل، نام، فامیل، …). عنوان‌های فارسی و انگلیسی خودکار تشخیص داده می‌شود و آخرین نگاشت به خاطر سپرده می‌شود |
| 📑 **هر برگه یک گروه** | برگه‌های اکسل خودکار به گروه تبدیل می‌شوند |
| 📱 **نرمال‌سازی شماره** | ارقام فارسی/عربی، `+98`، `0098` و صفر افتاده به `09xxxxxxxxx` تبدیل می‌شود؛ شمارهٔ تکراری ادغام و ردیف نامعتبر گزارش می‌شود |
| 👥 **گروه‌بندی** | هر مخاطب در چند گروه؛ جستجوی سریع؛ انتخاب چندتایی؛ **ساخت گروه جدید از افراد انتخاب‌شده**؛ **تقسیم گروه به چند بخش** (به ترتیب یا تصادفی) |
| 📤 **خروجی پیامک** | هر گروه «کامل»، «N نفر اول» یا «N نفر تصادفی»؛ افزودن دستی افراد؛ تیک سه‌حالتهٔ گروه (کامل / نیمه / خالی) مثل ویندوز؛ شمارهٔ تکراری حذف می‌شود |
| 🗂 **قالب خروجی** | `TXT` با جداکنندهٔ Enter یا `,` `;` `\|` — یا `XLSX` (Sheet1، ستون A، ردیف اول عنوان). پیش از ذخیره، نام فایل پرسیده می‌شود |
| 💾 **پشتیبان خودکار هفتگی** | فایل اکسل پشتیبان در پوشهٔ دلخواه (۸ نسخهٔ آخر)؛ قابل ورود دوباره |
| 🔠 **دسترس‌پذیری** | بزرگ‌نمایی متن، تم روشن/تیره |

> فقط شمارهٔ موبایل ایران (`09xxxxxxxxx`) معتبر شمرده می‌شود.

## ⬇️ نصب
1. به صفحهٔ [Releases](https://github.com/AbbasJun/KotlinCustomPhonebook/releases/latest) بروید.
2. فایل مناسب را دانلود کنید:

| فایل | مناسب برای |
|---|---|
| `PhoneBook-<نسخه>-universal.apk` | **همه‌جا — اگر مطمئن نیستید این را بگیرید** |
| `PhoneBook-<نسخه>-arm64-v8a.apk` | بیشتر گوشی‌های امروزی (۶۴ بیتی) |
| `PhoneBook-<نسخه>-armeabi-v7a.apk` | گوشی‌های قدیمی‌تر (۳۲ بیتی) |
| `…-x86_64.apk` / `…-x86.apk` | شبیه‌ساز و دستگاه‌های Intel |

3. فایل را باز کنید و اگر اندروید پرسید، «نصب از منابع ناشناس» را برای همان برنامه (مرورگر/فایل‌منیجر) مجاز کنید.

**به‌روزرسانی خودکار:** برنامهٔ [Obtainium](https://github.com/ImranR98/Obtainium) را نصب و آدرس همین مخزن را به آن بدهید تا Releaseهای جدید را خودکار بگیرد.
همهٔ نسخه‌ها با یک کلید ثابت امضا می‌شوند؛ پس هر نسخه روی قبلی نصب می‌شود و اطلاعات از بین نمی‌رود.

## 🧭 راهنمای سریع
1. **ورود اطلاعات:** مخاطبین ▸ «ورود از فایل» ▸ فایل را انتخاب کنید ▸ برای هر ستون نوعش را مشخص کنید ▸ «شروع ورود اطلاعات».
2. **گروه‌ها:** از تب «گروه‌ها» گروه بسازید، نام بدهید، تقسیم کنید یا حذف کنید.
3. **خروجی:** تب «خروجی پیامک» ▸ گروه‌ها و افراد را انتخاب کنید ▸ قالب فایل را بگذارید ▸ «ساخت لیست شماره‌ها» ▸ ذخیره یا اشتراک‌گذاری ▸ فایل را در سایت پیامک آپلود کنید.
4. **فایل نمونه:** منو ▸ «دریافت فایل نمونهٔ اکسل» برای دیدن قالب پیشنهادی (هر برگه یک گروه).

## 🛠 ساخت از سورس
### روش پیشنهادی: GitHub Actions (بدون Android Studio)
1. مخزن را Fork کنید یا کد را در مخزن خودتان push کنید.
2. یک بار کلید امضا بسازید (**حتماً نگهش دارید؛ با گم‌شدنش دیگر نمی‌توانید نسخهٔ جدید را روی قبلی نصب کنید**):
   ```bash
   keytool -genkeypair -v -keystore phonebook-release.jks -alias phonebook \
     -keyalg RSA -keysize 4096 -validity 36500
   base64 -w0 phonebook-release.jks      # خروجی را کپی کنید
   ```
3. در **Settings ▸ Secrets and variables ▸ Actions** این چهار Secret را بسازید: `KEYSTORE_BASE64`، `KEYSTORE_PASSWORD`، `KEY_ALIAS`، `KEY_PASSWORD`.
4. در **Settings ▸ Actions ▸ General ▸ Workflow permissions** گزینهٔ *Read and write permissions* را فعال کنید.
5. نسخه منتشر کنید:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   شمارهٔ نسخه از نام تگ و `versionCode` از شمارندهٔ اجرا خودکار گرفته می‌شود. APKها در بخش Releases (و Artifacts) ظاهر می‌شوند.

### Android Studio
Android Studio (Ladybug یا جدیدتر) ▸ `File ▸ Open` ▸ Sync ▸ `Build ▸ Build APK(s)`. یا از خط فرمان: `./gradlew assembleDebug` (نیاز به JDK 17).
> اگر Sync در دانلود وابستگی‌ها گیر کرد، معمولاً مشکل دسترسی به `dl.google.com` / `maven.google.com` است؛ از GitHub Actions استفاده کنید یا پروکسی تنظیم کنید.

## 🧱 ساختار پروژه
```
app/src/main/java/ir/phonebook/app/
├─ core/   منطق خالص و قابل‌تست: خواندن xlsx/xls/csv/txt، نوشتن xlsx، نرمال‌سازی شماره، نگاشت ستون‌ها
├─ data/   Room: مخاطب، گروه، عضویت، DAO و Repository
└─ ui/     Jetpack Compose: مخاطبین، گروه‌ها، خروجی پیامک، ویرایش مخاطب، ورود از فایل
app/src/test/   تست‌های واحد هستهٔ برنامه (در CI اجرا می‌شود)
```
فناوری‌ها: Kotlin 2.0 · Jetpack Compose (Material 3) · Room · Coroutines/Flow · بدون هیچ کتابخانهٔ اکسل خارجی (خواندن/نوشتن xlsx و xls داخل برنامه پیاده‌سازی شده است).

## 👨‍💻 توسعه‌دهنده
طراحی و برنامه‌نویسی: **عباس کریمی** — [@AbbasJun](https://github.com/AbbasJun)

## 📄 مجوز
این پروژه تحت مجوز [MIT](LICENSE) منتشر شده است.

</div>

---

# 🇬🇧 English

## About
**PhoneBook** is a native Android app (Kotlin + Jetpack Compose) for managing contacts and building **number lists for bulk-SMS web panels**. The UI is fully Persian (RTL). All data stays on your device — nothing is sent to the internet.

## ✨ Features

| | |
|---|---|
| 📥 **Import** | Excel (`xlsx` and legacy `xls`), `CSV`, `TXT` |
| 🧭 **Column mapping** | You decide what each column means (mobile, first name, …). Persian/English headers are auto-detected and your last mapping is remembered |
| 📑 **One sheet = one group** | Worksheets become groups automatically |
| 📱 **Number normalisation** | Persian/Arabic digits, `+98`, `0098`, missing leading zero → `09xxxxxxxxx`; duplicates are merged and invalid rows are reported |
| 👥 **Groups** | Contacts can belong to several groups; fast search; multi-select; **create a group from selected people**; **split a group into N parts** (in order or random) |
| 📤 **SMS export** | Per group: *all*, *first N* or *random N*; add people manually; Windows-style tri-state group checkbox (all / partial / none); numbers are de-duplicated |
| 🗂 **Output format** | `TXT` separated by newline or `,` `;` `\|` — or `XLSX` (Sheet1, column A, first row is a header). You are asked for the file name before saving |
| 💾 **Weekly auto-backup** | Excel backup into a folder of your choice (last 8 kept); re-importable |
| 🔠 **Accessibility** | Adjustable text size, light/dark theme |

> Only Iranian mobile numbers (`09xxxxxxxxx`) are considered valid.

## ⬇️ Install
1. Open the [Releases](https://github.com/AbbasJun/KotlinCustomPhonebook/releases/latest) page.
2. Download the right APK:

| File | Use for |
|---|---|
| `PhoneBook-<version>-universal.apk` | **Works everywhere — pick this if unsure** |
| `PhoneBook-<version>-arm64-v8a.apk` | Most modern phones (64-bit) |
| `PhoneBook-<version>-armeabi-v7a.apk` | Older 32-bit phones |
| `…-x86_64.apk` / `…-x86.apk` | Emulators and Intel devices |

3. Open the file and, if prompted, allow "install unknown apps" for the app you used to download it.

**Auto-updates:** install [Obtainium](https://github.com/ImranR98/Obtainium) and add this repository's URL; it will fetch new releases automatically.
All releases are signed with the same key, so every version installs over the previous one and keeps your data.

## 🧭 Quick start
1. **Import:** Contacts ▸ *Import from file* ▸ pick a file ▸ choose the meaning of each column ▸ *Start import*.
2. **Groups:** use the *Groups* tab to create, rename, split or delete groups.
3. **Export:** *SMS export* tab ▸ choose groups/people ▸ pick the file format ▸ *Build number list* ▸ save or share ▸ upload the file to your SMS panel.
4. **Sample file:** menu ▸ *Sample Excel file* shows the recommended layout (one sheet per group).

## 🛠 Build from source
### Recommended: GitHub Actions (no Android Studio needed)
1. Fork the repo or push the code to your own repository.
2. Create a signing key once (**keep it safe — if you lose it, new versions can no longer be installed over old ones**):
   ```bash
   keytool -genkeypair -v -keystore phonebook-release.jks -alias phonebook \
     -keyalg RSA -keysize 4096 -validity 36500
   base64 -w0 phonebook-release.jks      # copy the output
   ```
3. Under **Settings ▸ Secrets and variables ▸ Actions** add: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
4. Under **Settings ▸ Actions ▸ General ▸ Workflow permissions** enable *Read and write permissions*.
5. Publish a release:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   The version name comes from the tag and the version code from the run number. APKs appear under Releases (and Artifacts).

### Android Studio
Android Studio (Ladybug or newer) ▸ `File ▸ Open` ▸ Sync ▸ `Build ▸ Build APK(s)`. Or from the command line: `./gradlew assembleDebug` (JDK 17 required).
> If Gradle sync hangs while downloading dependencies, access to `dl.google.com` / `maven.google.com` is usually the cause — use GitHub Actions or configure a proxy.

## 🧱 Project structure
```
app/src/main/java/ir/phonebook/app/
├─ core/   Pure, testable logic: xlsx/xls/csv/txt readers, xlsx writer, number normaliser, column mapping
├─ data/   Room: contact, group, membership, DAO and repository
└─ ui/     Jetpack Compose: contacts, groups, SMS export, contact editor, import wizard
app/src/test/   Unit tests for the core package (run in CI)
```
Tech: Kotlin 2.0 · Jetpack Compose (Material 3) · Room · Coroutines/Flow · no third-party spreadsheet library (xlsx/xls reading and xlsx writing are implemented in-house).

## 👨‍💻 Author
Designed and developed by **Abbas Karimi** — [@AbbasJun](https://github.com/AbbasJun)

## 📄 License
Released under the [MIT License](LICENSE).
