# ProGuard for the Windows launcher jar: drop what the app never uses (most of the material icons, unused
# Compose code), keep everything that is reached by reflection. No obfuscation, no optimisation: only shrinking.
-dontobfuscate
-dontoptimize
-dontwarn **
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions,RuntimeVisible*

-keep class com.simpleelektrocad.** { *; }

# Claude API client: only the classes the app reaches stay (most of the SDK is other APIs), but all their
# members do, because Jackson maps the models by reflection (classes named only in annotations are kept by ProGuard as well)
-keepclassmembers class com.anthropic.models.** { *; }
-keep class com.anthropic.core.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class kotlin.reflect.** { *; }
-keep class kotlin.Metadata { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.github.victools.** { *; }
-keep class io.swagger.** { *; }
-keep class io.opentelemetry.** { *; }
-keep class org.slf4j.** { *; }
-keep class com.standardwebhooks.** { *; }

# kotlinx.serialization (the project file)
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class ** { *** Companion; }
-keepclasseswithmembers class ** { kotlinx.serialization.KSerializer serializer(...); }

# PDF export (fonts and resources by name), Skia (native callbacks)
-keep class com.lowagie.** { *; }
-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }
-keep class kotlinx.coroutines.swing.** { *; }
-dontnote
