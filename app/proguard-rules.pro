-keepattributes *Annotation*
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class com.minab.smartpdf.domain.model.** { *; }
-keepclassmembers class com.minab.smartpdf.data.** { *; }
-keepclassmembers class com.minab.smartpdf.pdf.** {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.minab.smartpdf.ui.components.** {
    @android.webkit.JavascriptInterface <methods>;
}
