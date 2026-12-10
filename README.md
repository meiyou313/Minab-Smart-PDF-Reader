# Minab Smart PDF Reader

دستیار مطالعه هوشمند فایل‌های PDF برای اندروید با پشتیبانی کامل از زبان فارسی (RTL)، انگلیسی و عربی.

[![Android CI & Release](https://github.com/meiyou313/Minab-Smart-PDF-Reader/actions/workflows/android-ci-release.yml/badge.svg)](https://github.com/meiyou313/Minab-Smart-PDF-Reader/actions/workflows/android-ci-release.yml)

---

## قابلیت‌های کلیدی (Key Features)

- **مطالعه‌گر حرفه‌ای PDF (مبتنی بر Mozilla PDF.js):**
  - بارگذاری تنبل (Lazy Loading) با استریم بازه‌ای (`HTTP 206 Range`) برای فایل‌های حجیم ۵۰۰+ صفحه
  - انتخاب دقیق متن فارسی (RTL) و انگلیسی (LTR) همراه با دریافت متن پیرامونی (Context)
  - جست‌وجوی تمام‌متن، فهرست مطالب (TOC)، بوکمارک، هایلایت، و حالت‌های نمایش روز / شب هوشمند / سپیا / کنتراست بالا
  - **Region Snip (برش تصویری):** کشیدن کادر روی فرمول‌ها، نمودارها یا صفحات اسکن‌شده و ارسال مستقیم به مدل‌های چندوجهی (Vision)
- **دستیار هوش مصنوعی چندارائه‌دهنده‌ای:**
  - پشتیبانی درجه یک از **Google AI Studio (Gemini)** با کشف خودکار مدل‌ها، پاسخ جریانی (SSE)، Vision، تفکر (Thinking Budget) و چرخش چند کلید
  - پشتیبانی از **OpenAI**، **Anthropic Claude**، **OpenRouter**، **DeepSeek**، **Groq** و سرورهای محلی/سازگار با OpenAI (**Ollama / LM Studio**)
  - تنظیم داخلی **Proxy (HTTP / SOCKS5)** و رمزنگاری امن کلیدها با **Android Keystore**
- **۱۸ اکشن هوشمند + اکشن‌های سفارشی:**
  - ترجمه هوشمند + واژه‌نامه، توضیح سریع، تفسیر عمیق، توضیح برای کودک ۵ ساله، مثال شهودی (۵ سطح دشواری)، تشبیه
  - حل مسئله گام‌به‌گام / طراحی تمرین، کالبدشکافی فرمول، تولید فلش‌کارت (با مرور SM-2 و خروجی Anki)، کوییز تعاملی
  - رسم نمودار **Mermaid** (فلوچارت، نقشه ذهنی) و **Chart.js** + رسم تابع ریاضی، جدول مقایسه، خلاصه طلایی، نقد استدلال و گفت‌وگوی پیوسته
- **رندرگر آفلاین پیشرفته:** نمایش Markdown، فرمول‌های **LaTeX / KaTeX**، کد رنگی، دیاگرام Mermaid و نمودار تعاملی بدون نیاز به دسترسی شبکه
- **تنظیمات جامع:** ۳ زبان رابط (فارسی، انگلیسی، عربی) مجزا از زبان پاسخ AI، فونت **Vazirmatn**، تم‌های روشن/تاریک/AMOLED/سپیا، شخصی‌سازی کامل منوی انتخاب متن، ویرایشگر پرامپت و پشتیبان‌گیری امن

---

## معماری و مستندات

- ارزیابی و مقایسه کامل سه فایل راهنما: [docs/GUIDE_EVALUATION.md](docs/GUIDE_EVALUATION.md)
- تاریخچه تغییرات: [CHANGELOG.md](CHANGELOG.md)

---

## دریافت کلید هوش مصنوعی (Google AI Studio)

1. به [Google AI Studio](https://aistudio.google.com/apikey) بروید و یک API Key بسازید.
2. در برنامه وارد بخش **ارائه‌دهندگان AI** شوید، کلید را در پروفایل Google Gemini وارد کنید و دکمه **دریافت مدل‌ها** و **تست اتصال** را بزنید.
3. در صورت نیاز می‌توانید پراکسی HTTP یا SOCKS5 را مستقیماً در تنظیمات همان بخش وارد کنید.

---

## ساخت خودکار در GitHub Actions

تمام مراحل تهیه منابع وب (PDF.js، KaTeX، Mermaid، Chart.js، Marked، Highlight.js، Vazirmatn)، اجرای تست‌های واحد، ساخت فایل APK و انتشار نسخه در GitHub Releases به‌صورت خودکار در **GitHub Actions** انجام می‌شود:

- Workflow: `.github/workflows/android-ci-release.yml`
- دریافت نسخه بتا از بخش [Releases](https://github.com/meiyou313/Minab-Smart-PDF-Reader/releases)

---

## مجوز کتابخانه‌های متن‌باز (Open-Source Licenses)

- **Mozilla PDF.js** (Apache-2.0)
- **KaTeX, Marked, Mermaid, Chart.js, Highlight.js** (MIT / BSD-3-Clause)
- **Vazirmatn Font** (SIL Open Font License 1.1)
- **Jetpack Compose, Room, DataStore, Hilt, WebKit, OkHttp, Kotlinx Serialization** (Apache-2.0)
