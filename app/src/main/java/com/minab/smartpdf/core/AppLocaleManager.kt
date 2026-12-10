package com.minab.smartpdf.core

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.minab.smartpdf.domain.model.AppLanguage

object AppLocaleManager {
    fun applyLanguage(language: AppLanguage) {
        val target = LocaleListCompat.forLanguageTags(language.tag)
        if (AppCompatDelegate.getApplicationLocales() != target) {
            AppCompatDelegate.setApplicationLocales(target)
        }
    }
}
