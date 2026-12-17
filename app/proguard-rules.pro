# R8 / resource shrinking keeps only what the app actually references.
# Do NOT keep the whole com.shiftcal.app package: that defeats shrinking and
# also prevents R8 from removing unused code from libraries.

# ---- Kotlinx Serialization ----
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod,Signature
-keep,includedescriptorclasses class com.shiftcal.app.**$$serializer { *; }
-keep class * implements kotlinx.serialization.KSerializer { *; }
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers class com.shiftcal.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.shiftcal.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---- Room ----
# Room 通过类名反射创建由 KSP 生成的数据库实现。
-keep class com.shiftcal.app.data.AppDatabase_Impl { *; }
