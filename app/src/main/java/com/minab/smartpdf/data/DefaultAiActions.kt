package com.minab.smartpdf.data

import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.domain.model.AiModelInfo
import com.minab.smartpdf.domain.model.AiProviderConfig
import com.minab.smartpdf.domain.model.AiProviderType

object DefaultAiActions {

    fun defaultProviders(): List<AiProviderConfig> = listOf(
        AiProviderConfig(
            id = "gemini-default",
            displayName = "Google AI Studio (Gemini)",
            type = AiProviderType.GEMINI,
            baseUrl = "https://generativelanguage.googleapis.com",
            selectedModel = "gemini-2.5-flash",
            fastModel = "gemini-2.5-flash-lite",
            deepModel = "gemini-2.5-pro",
            availableModels = listOf(
                AiModelInfo("gemini-2.5-flash", "Gemini 2.5 Flash", supportsVision = true, supportsThinking = true),
                AiModelInfo("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite", supportsVision = true, supportsThinking = false),
                AiModelInfo("gemini-2.5-pro", "Gemini 2.5 Pro", supportsVision = true, supportsThinking = true)
            ),
            isEnabled = true,
            isDefault = true,
            isFallback = false,
            priorityOrder = 0
        ),
        AiProviderConfig(
            id = "openai-default",
            displayName = "OpenAI",
            type = AiProviderType.OPENAI,
            baseUrl = "https://api.openai.com/v1",
            selectedModel = "gpt-4o-mini",
            fastModel = "gpt-4o-mini",
            deepModel = "gpt-4o",
            availableModels = listOf(
                AiModelInfo("gpt-4o-mini", "GPT-4o Mini", supportsVision = true),
                AiModelInfo("gpt-4o", "GPT-4o", supportsVision = true)
            ),
            isEnabled = false,
            isDefault = false,
            isFallback = true,
            priorityOrder = 1
        ),
        AiProviderConfig(
            id = "anthropic-default",
            displayName = "Anthropic Claude",
            type = AiProviderType.ANTHROPIC,
            baseUrl = "https://api.anthropic.com",
            selectedModel = "claude-3-5-sonnet-latest",
            fastModel = "claude-3-5-haiku-latest",
            deepModel = "claude-3-7-sonnet-latest",
            availableModels = listOf(
                AiModelInfo("claude-3-5-sonnet-latest", "Claude 3.5 Sonnet", supportsVision = true),
                AiModelInfo("claude-3-5-haiku-latest", "Claude 3.5 Haiku", supportsVision = true)
            ),
            isEnabled = false,
            isDefault = false,
            isFallback = false,
            priorityOrder = 2
        ),
        AiProviderConfig(
            id = "openrouter-default",
            displayName = "OpenRouter",
            type = AiProviderType.OPENROUTER,
            baseUrl = "https://openrouter.ai/api/v1",
            selectedModel = "google/gemini-2.5-flash",
            availableModels = listOf(
                AiModelInfo("google/gemini-2.5-flash", "Gemini 2.5 Flash (OR)", supportsVision = true),
                AiModelInfo("deepseek/deepseek-chat", "DeepSeek V3", supportsVision = false)
            ),
            isEnabled = false,
            isDefault = false,
            isFallback = false,
            priorityOrder = 3
        )
    )

    fun defaultActions(): List<AiAction> = listOf(
        // 1) Understand & Translate
        AiAction(
            id = "smart_translate",
            titleFa = "ترجمه هوشمند",
            titleEn = "Smart Translate",
            titleAr = "ترجمة ذكية",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "Translate",
            isPinned = true,
            sortOrder = 0,
            promptTemplate = """
                Translate the excerpt smoothly and accurately into {{target_language}}.
                After the main translation, include a compact section titled **Glossary / واژه‌نامه اصطلاحات** explaining 2 to 5 key technical or nuanced terms in this exact context.
                Context from page {{page_number}} of "{{book_title}}":
                {{context}}

                Text to translate:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "quick_explain",
            titleFa = "توضیح سریع",
            titleEn = "Quick Explain",
            titleAr = "شرح سريع",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "Lightbulb",
            isPinned = true,
            sortOrder = 1,
            promptTemplate = """
                Explain the selected excerpt clearly and concisely in {{target_language}} at level: {{difficulty}}.
                Focus on the core idea without unnecessary filler.
                Context (page {{page_number}}): {{context}}

                Excerpt:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "deep_dive",
            titleFa = "تفسیر عمیق",
            titleEn = "Deep Dive",
            titleAr = "تحليل معمق",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "Psychology",
            isPinned = false,
            sortOrder = 2,
            promptTemplate = """
                Provide a thorough, structured deep dive in {{target_language}} covering:
                1. Core thesis or mechanism
                2. Hidden assumptions & prerequisites
                3. Technical nuances and connection to the surrounding context
                Page {{page_number}} of "{{book_title}}". Context: {{context}}

                Excerpt:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "eli5",
            titleFa = "توضیح کودک ۵ ساله",
            titleEn = "Explain Like I'm 5",
            titleAr = "شرح مبسط للغاية",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "ChildCare",
            isPinned = false,
            sortOrder = 3,
            promptTemplate = """
                Explain this concept in {{target_language}} as if speaking to a curious 5-year-old child.
                Use a short relatable story or everyday objects, with zero technical jargon.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "intuitive_example",
            titleFa = "مثال شهودی",
            titleEn = "Intuitive Example",
            titleAr = "مثال بديهي",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "AutoAwesome",
            isPinned = true,
            sortOrder = 4,
            promptTemplate = """
                Create a vivid, concrete, intuitive example in {{target_language}} tailored to level: {{difficulty}}.
                Connect the abstract idea to a tangible real-life or numerical scenario, then show step-by-step how the concept maps back to the example.
                Context: {{context}}

                Concept:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "analogy_builder",
            titleFa = "تشبیه و استعاره",
            titleEn = "Analogy Builder",
            titleAr = "تشبيه واستعارة",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "CompareArrows",
            isPinned = false,
            sortOrder = 5,
            promptTemplate = """
                Build 2 memorable analogies in {{target_language}} comparing this concept to familiar everyday systems (e.g., traffic, cooking, architecture, or sports), explaining where the analogy holds and where it breaks down.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "simplify_text",
            titleFa = "ساده‌نویسی",
            titleEn = "Rewrite Simply",
            titleAr = "إعادة صياغة مبسطة",
            category = AiActionCategory.UNDERSTAND_TRANSLATE,
            iconName = "EditNote",
            isPinned = false,
            sortOrder = 6,
            promptTemplate = """
                Rewrite the selected excerpt in clear, plain {{target_language}} at difficulty level {{difficulty}}, preserving all factual accuracy while removing dense phrasing.
                {{selection}}
            """.trimIndent()
        ),

        // 2) Active Learning, Problem Solving & Math
        AiAction(
            id = "problem_solution",
            titleFa = "حل مسئله و تمرین",
            titleEn = "Solve / Practice",
            titleAr = "حل مسألة وتمارين",
            category = AiActionCategory.ACTIVE_LEARNING,
            iconName = "Calculate",
            isPinned = false,
            sortOrder = 7,
            promptTemplate = """
                Examine the excerpt (from page {{page_number}} of "{{book_title}}").
                - If it contains a problem, equation, or exercise: solve it step-by-step in {{target_language}}, explaining the logic behind each step using clean LaTeX math.
                - If it is explanatory theory: design 2 practice problems (one standard, one challenging at level {{difficulty}}) and provide step-by-step solutions inside clearly labeled solution sections.
                Context: {{context}}

                Excerpt:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "formula_breakdown",
            titleFa = "کالبدشکافی فرمول",
            titleEn = "Formula Breakdown",
            titleAr = "تفكيك المعادلة",
            category = AiActionCategory.ACTIVE_LEARNING,
            iconName = "Functions",
            isPinned = false,
            sortOrder = 8,
            promptTemplate = """
                Break down every mathematical formula or technical expression in the excerpt in {{target_language}}:
                1. Rewrite the formula cleanly in LaTeX (${'$'}${'$'}...${'$'}${'$'}).
                2. List each symbol/variable, its meaning, and units.
                3. Explain intuitively what happens when each key variable increases or decreases.
                4. If helpful, include a ```mathplot JSON block for the main 1D relationship.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "flashcard_maker",
            titleFa = "ساخت فلش‌کارت",
            titleEn = "Flashcard Maker",
            titleAr = "إنشاء بطاقات تعليمية",
            category = AiActionCategory.ACTIVE_LEARNING,
            iconName = "Style",
            isPinned = false,
            sortOrder = 9,
            promptTemplate = """
                Extract 3 to 5 high-yield active-recall flashcards in {{target_language}} from this excerpt (page {{page_number}}).
                Format EVERY card strictly using this exact pattern so the app can save them automatically:
                **Q:** <concise question>
                **A:** <clear, atomic answer>

                Excerpt:
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "quick_quiz",
            titleFa = "کوییز سریع",
            titleEn = "Quick Quiz",
            titleAr = "اختبار سريع",
            category = AiActionCategory.ACTIVE_LEARNING,
            iconName = "Quiz",
            isPinned = false,
            sortOrder = 10,
            promptTemplate = """
                Create 3 multiple-choice questions (A, B, C, D) in {{target_language}} at difficulty {{difficulty}} based on the excerpt.
                Put the answer key and brief explanations for why each distractor is wrong at the bottom under **Answer Key / پاسخنامه**.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "feynman_coach",
            titleFa = "روش فاینمن / سقراطی",
            titleEn = "Socratic & Feynman",
            titleAr = "طريقة فاينمان",
            category = AiActionCategory.ACTIVE_LEARNING,
            iconName = "RecordVoiceOver",
            isPinned = false,
            sortOrder = 11,
            promptTemplate = """
                Act as a Socratic & Feynman tutor in {{target_language}}.
                Do NOT give a full lecture. Instead:
                1. Summarize the core question this excerpt answers in 1 sentence.
                2. Ask the reader 2 probing questions to test if they truly grasp why it works, and invite them to explain it back in the follow-up chat.
                {{selection}}
            """.trimIndent()
        ),

        // 3) Visualize & Structure
        AiAction(
            id = "smart_diagram",
            titleFa = "نمودار و دیاگرام",
            titleEn = "Smart Diagram & Chart",
            titleAr = "رسم تخطيطي ومخطط",
            category = AiActionCategory.VISUALIZE_STRUCTURE,
            iconName = "AccountTree",
            isPinned = false,
            sortOrder = 12,
            promptTemplate = """
                Choose the best visual representation for this excerpt and explain it briefly in {{target_language}}:
                - For processes, hierarchies, or concept maps: output a valid fenced ```mermaid block (`flowchart TD` or `mindmap`). Quote labels with special characters like `A["Label (detail)"]`.
                - For quantitative/comparative numbers: output a fenced ```chartjs block with valid JSON (`type`, `data`, `options`).
                - For mathematical functions y = f(x): output a fenced ```mathplot block with JSON `{"expression":"...","xMin":-10,"xMax":10,"label":"f(x)"}`.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "comparison_table",
            titleFa = "جدول مقایسه",
            titleEn = "Comparison Table",
            titleAr = "جدول مقارنة",
            category = AiActionCategory.VISUALIZE_STRUCTURE,
            iconName = "TableChart",
            isPinned = false,
            sortOrder = 13,
            promptTemplate = """
                Organize the concepts, methods, or items discussed in the excerpt into a clean Markdown comparison table in {{target_language}} (with columns such as Criterion, Advantages, Limitations, Use Case), followed by a 2-sentence takeaway.
                Context: {{context}}

                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "key_takeaways",
            titleFa = "خلاصه طلایی",
            titleEn = "Key Takeaways",
            titleAr = "أهم النقاط",
            category = AiActionCategory.VISUALIZE_STRUCTURE,
            iconName = "Summarize",
            isPinned = false,
            sortOrder = 14,
            promptTemplate = """
                Extract the 3 to 6 most essential takeaways from this excerpt in {{target_language}}, formatted as crisp scannable bullet points with bold lead-ins.
                {{selection}}
            """.trimIndent()
        ),

        // 4) Critical Analysis
        AiAction(
            id = "critical_review",
            titleFa = "نقد و دیدگاه مخالف",
            titleEn = "Critical Review",
            titleAr = "نقد ورأي مخالف",
            category = AiActionCategory.CRITICAL_ANALYSIS,
            iconName = "Gavel",
            isPinned = false,
            sortOrder = 15,
            promptTemplate = """
                Critically evaluate the argument or claim in {{target_language}}:
                1. Logical strength & evidence quality
                2. Potential blind spots, edge cases, or limitations
                3. Plausible counter-arguments or alternative perspectives
                Context: {{context}}

                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "real_world_uses",
            titleFa = "کاربرد دنیای واقعی",
            titleEn = "Real-World Uses",
            titleAr = "تطبيقات واقعية",
            category = AiActionCategory.CRITICAL_ANALYSIS,
            iconName = "Public",
            isPinned = false,
            sortOrder = 16,
            promptTemplate = """
                Give 3 concrete real-world applications of this concept in industry, engineering, daily life, or modern research, written clearly in {{target_language}}.
                {{selection}}
            """.trimIndent()
        ),
        AiAction(
            id = "prerequisites",
            titleFa = "پیش‌نیازهای درک متن",
            titleEn = "Prerequisites",
            titleAr = "المتطلبات الأساسية",
            category = AiActionCategory.CRITICAL_ANALYSIS,
            iconName = "School",
            isPinned = false,
            sortOrder = 17,
            promptTemplate = """
                Identify what foundational concepts a reader needs to know before fully understanding this excerpt, and give a concise mini-refresher for each prerequisite in {{target_language}}.
                {{selection}}
            """.trimIndent()
        )
    )
}
