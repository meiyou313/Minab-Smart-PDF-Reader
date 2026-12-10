package com.minab.smartpdf.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Translate
import androidx.compose.ui.graphics.vector.ImageVector
import com.minab.smartpdf.domain.model.AiAction
import com.minab.smartpdf.domain.model.AiActionCategory
import com.minab.smartpdf.domain.model.AppLanguage

fun actionIcon(name: String): ImageVector = when (name) {
    "Translate" -> Icons.Default.Translate
    "Lightbulb" -> Icons.Default.Lightbulb
    "Psychology" -> Icons.Default.Psychology
    "ChildCare" -> Icons.Default.ChildCare
    "AutoAwesome" -> Icons.Default.AutoAwesome
    "CompareArrows" -> Icons.Default.CompareArrows
    "EditNote" -> Icons.Default.EditNote
    "Calculate" -> Icons.Default.Calculate
    "Functions" -> Icons.Default.Functions
    "Style" -> Icons.Default.Style
    "Quiz" -> Icons.Default.Quiz
    "RecordVoiceOver" -> Icons.Default.RecordVoiceOver
    "AccountTree" -> Icons.Default.AccountTree
    "TableChart" -> Icons.Default.TableChart
    "Summarize" -> Icons.Default.Summarize
    "Gavel" -> Icons.Default.Gavel
    "Public" -> Icons.Default.Public
    "School" -> Icons.Default.School
    else -> Icons.Default.AutoAwesome
}

fun AiAction.localizedTitle(lang: AppLanguage): String = when (lang) {
    AppLanguage.FA -> titleFa.ifBlank { titleEn }
    AppLanguage.AR -> titleAr.ifBlank { titleFa.ifBlank { titleEn } }
    AppLanguage.EN -> titleEn.ifBlank { titleFa }
}

fun AiActionCategory.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.FA -> when (this) {
        AiActionCategory.UNDERSTAND_TRANSLATE -> "درک و ترجمه"
        AiActionCategory.ACTIVE_LEARNING -> "یادگیری فعال و تمرین"
        AiActionCategory.VISUALIZE_STRUCTURE -> "نمودار و ساختار"
        AiActionCategory.CRITICAL_ANALYSIS -> "تحلیل و نقد"
    }
    AppLanguage.AR -> when (this) {
        AiActionCategory.UNDERSTAND_TRANSLATE -> "الفهم والترجمة"
        AiActionCategory.ACTIVE_LEARNING -> "التعلم النشط"
        AiActionCategory.VISUALIZE_STRUCTURE -> "المخططات والهيكلة"
        AiActionCategory.CRITICAL_ANALYSIS -> "التحليل والنقد"
    }
    AppLanguage.EN -> when (this) {
        AiActionCategory.UNDERSTAND_TRANSLATE -> "Understand & Translate"
        AiActionCategory.ACTIVE_LEARNING -> "Active Learning & Math"
        AiActionCategory.VISUALIZE_STRUCTURE -> "Visualize & Structure"
        AiActionCategory.CRITICAL_ANALYSIS -> "Critical Analysis"
    }
}
